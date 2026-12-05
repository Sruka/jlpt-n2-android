package com.runatsu.jlptn2practice.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class BankSource(val label: String) {
    /** 打包进 App 的 assets/Questions/（manifest + 各周文件）。 */
    BUNDLED("内置题库"),

    /** 上次成功拉取后缓存在 filesDir 的远程题库。 */
    CACHED("远程题库（上次更新）"),

    /** 本次启动刚拉取到的远程题库。 */
    REMOTE("远程题库（已更新）"),
}

/** 手动同步的结果（供“我的”页的同步按钮显示）。 */
sealed class SyncResult {
    /** 拉到了新题库并已应用。 */
    data class Updated(val sets: Int, val questions: Int) : SyncResult()

    /** 远程题库与当前一致，无需更新。 */
    object Unchanged : SyncResult()

    /** 全部源都失败 / 校验失败 / 题库缩水。 */
    object Failed : SyncResult()
}

/** 一次远程拉取的结果。 */
sealed class SyncOutcome {
    /** 已应用（拉到了新题库，或与当前一致）。 */
    data class Applied(val bank: QuestionBank, val result: SyncResult) : SyncOutcome()

    /** 拉取失败（全部源都失败 / 校验失败 / 题库缩水）。 */
    object Failed : SyncOutcome()
}

/**
 * 题库加载：内置 → 缓存的远程题库 → 启动 / 回到前台时异步拉取远程题库。
 * 题库按周拆分：先拉 Questions/manifest.json，再并行拉各周文件合并成一个题库
 * （与 iOS BankStore 同一逻辑，两端共用同一份 manifest 与周文件）。
 * 拉取失败或无网时静默兜底，不阻塞界面、不弹提示；
 * 拉取成功且校验通过后更新题库，首页今日题集自动刷新。
 */
class BankRepository(private val context: Context) {

    companion object {
        /** 远程题库清单地址（按序尝试）：GitHub raw 直链，失败时试 jsDelivr 镜像。 */
        val REMOTE_MANIFEST_URLS = listOf(
            "https://raw.githubusercontent.com/Sruka/jlpt-n2-ios/main/Questions/manifest.json",
            "https://cdn.jsdelivr.net/gh/Sruka/jlpt-n2-ios@main/Questions/manifest.json",
        )
        const val CACHE_FILE = "questions-remote.json"
        private const val PREFS = "jlpt_n2"
        private const val KEY_LAST_ATTEMPT = "bank.lastAttempt"
        private const val KEY_REMOTE_PENDING = "bank.remoteApplyPending"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 10_000

        /** 每周题库文件的地址：manifest 在 Questions/ 下，文件路径相对它解析。 */
        fun weeklyFileURL(manifestUrl: String, relativePath: String): URL =
            URL(URL(manifestUrl), relativePath)
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val cacheFile: File get() = File(context.filesDir, CACHE_FILE)

    /** 内置题库：读 assets/Questions/ 的 manifest + 各周文件，合并后返回。 */
    fun loadBundled(): QuestionBank? {
        return try {
            val manifestText = context.assets.open("Questions/manifest.json")
                .bufferedReader().use { it.readText() }
            val manifest = BankManifest.parse(manifestText) ?: return null
            if (manifest.files.isEmpty()) return null
            val allQuestions = manifest.files.flatMap { file ->
                val text = context.assets.open("Questions/$file")
                    .bufferedReader().use { it.readText() }
                QuestionBank.parse(text).questions
            }
            if (allQuestions.isEmpty()) return null
            QuestionBank(QuestionBank.mergedMeta(allQuestions), allQuestions)
        } catch (e: Exception) {
            null
        }
    }

    fun loadCached(): QuestionBank? = try {
        if (!cacheFile.exists()) null
        else QuestionBank.parse(cacheFile.readText()).takeIf { BankValidator.isValid(it) }
    } catch (e: Exception) {
        null
    }

    /**
     * 拉取远程题库：先拉 manifest，再并行拉各周文件合并。
     * 按 REMOTE_MANIFEST_URLS 的顺序逐个尝试（GitHub raw → jsDelivr），
     * 某源 manifest 失败 / 任一周文件失败 / 解析失败时换下一个源；
     * 校验失败或题库缩水时直接停下（返回 Failed，不再试下一个源）。
     */
    suspend fun fetchRemote(currentSets: Int): SyncOutcome = withContext(Dispatchers.IO) {
        val cachedBytes: ByteArray? = try {
            if (cacheFile.exists()) cacheFile.readBytes() else null
        } catch (e: Exception) {
            null
        }
        for (manifestUrl in REMOTE_MANIFEST_URLS) {
            try {
                val merged = fetchRemoteBank(manifestUrl)
                if (!BankValidator.isValid(merged)) return@withContext SyncOutcome.Failed
                if (merged.sets.size < currentSets) return@withContext SyncOutcome.Failed // 误推送导致题库变少时拒绝
                // 缓存存合并后的题库（编码后写 questions-remote.json）；
                // 与缓存字节一致即为“已是最新”（含题目修正后题数不变的情况）。
                val encoded = merged.encodeSorted().toByteArray(Charsets.UTF_8)
                val unchanged = cachedBytes?.contentEquals(encoded) == true
                try {
                    cacheFile.writeBytes(encoded)
                } catch (e: Exception) {
                    // 缓存写失败不影响使用
                }
                val result = if (unchanged) {
                    SyncResult.Unchanged
                } else {
                    SyncResult.Updated(merged.sets.size, merged.questions.size)
                }
                return@withContext SyncOutcome.Applied(merged, result)
            } catch (e: Exception) {
                continue // 该源失败：换下一个源；都失败则静默兜底
            }
        }
        SyncOutcome.Failed
    }

    /**
     * 从一个 manifest 源拉取并合并全部周文件（任一文件失败即整体失败，抛异常）。
     */
    private suspend fun fetchRemoteBank(manifestUrl: String): QuestionBank {
        val manifestText = fetchText(manifestUrl)
        val manifest = BankManifest.parse(manifestText)
            ?: throw IllegalStateException("manifest 解析失败：$manifestUrl")
        if (manifest.files.isEmpty()) {
            throw IllegalStateException("manifest 为空：$manifestUrl")
        }
        val allQuestions = coroutineScope {
            manifest.files.map { file ->
                async(Dispatchers.IO) {
                    val url = weeklyFileURL(manifestUrl, file)
                    QuestionBank.parse(fetchText(url.toString())).questions
                }
            }.awaitAll().flatten()
        }
        return QuestionBank(QuestionBank.mergedMeta(allQuestions), allQuestions)
    }

    /** GET 一个文本文件：非 2xx 或网络失败时抛异常（由调用方换下一个源）。 */
    private fun fetchText(urlString: String): String {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${conn.responseCode}：$urlString")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }

    /** 上次尝试拉取远程题库的时间（用于前台刷新节流）。 */
    var lastAttempt: Long
        get() = prefs.getLong(KEY_LAST_ATTEMPT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_ATTEMPT, value).apply()

    /**
     * 崩溃循环断路器：应用远程题库后若没撑到“健康”就退出，
     * 下次启动丢弃缓存，避免坏题库导致每次启动都崩。
     */
    var remoteApplyPending: Boolean
        get() = prefs.getBoolean(KEY_REMOTE_PENDING, false)
        set(value) = prefs.edit().putBoolean(KEY_REMOTE_PENDING, value).apply()
}
