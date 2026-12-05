package com.runatsu.jlptn2practice.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * 真题加载：内置 → 缓存的远程真题 → 启动 / 回到前台时异步拉取远程真题。
 * 与 BankRepository 同构，但校验用 PastPaperValidator：
 * 真题解析全部为空、每套 68–73 题，不适用每日题库的
 * “解析非空 / 每套 10 题”规则，绝对不要复用 BankValidator。
 * 缓存与每日题库分开存（pastpapers-remote.json）。
 * 拉取失败或无网时静默兜底，不阻塞界面、不弹提示；
 * 拉取成功且校验通过后更新题库，真题列表自动刷新。
 * 与 iOS PastPapersStore 同一逻辑。
 */
class PastPapersRepository(private val context: Context) {

    companion object {
        /** 远程真题地址（按序尝试）：GitHub raw 直链，失败时试 jsDelivr 镜像。 */
        val REMOTE_PASTPAPERS_URLS = listOf(
            "https://raw.githubusercontent.com/Sruka/jlpt-n2-ios/main/Questions/pastpapers.json",
            "https://cdn.jsdelivr.net/gh/Sruka/jlpt-n2-ios@main/Questions/pastpapers.json",
        )
        const val CACHE_FILE = "pastpapers-remote.json"
        private const val PREFS = "jlpt_n2"
        private const val KEY_LAST_ATTEMPT = "papers.lastAttempt"
        /** 15 秒超时（真题单文件约 1.8 MB，比周文件大，与 iOS 一致）。 */
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 15_000
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val cacheFile: File get() = File(context.filesDir, CACHE_FILE)

    /** 内置真题：读 assets/Questions/pastpapers.json。 */
    fun loadBundled(): QuestionBank? = try {
        val text = context.assets.open("Questions/pastpapers.json")
            .bufferedReader().use { it.readText() }
        QuestionBank.parse(text).takeIf { PastPaperValidator.isValid(it) }
    } catch (e: Exception) {
        null
    }

    fun loadCached(): QuestionBank? = try {
        if (!cacheFile.exists()) null
        else QuestionBank.parse(cacheFile.readText()).takeIf { PastPaperValidator.isValid(it) }
    } catch (e: Exception) {
        null
    }

    /**
     * 拉取远程真题：单文件 pastpapers.json。
     * 按 REMOTE_PASTPAPERS_URLS 的顺序逐个尝试（GitHub raw → jsDelivr），
     * 某源失败 / 解析失败时换下一个源；
     * 校验失败或套卷变少时直接停下（返回 Failed，不再试下一个源）。
     */
    suspend fun fetchRemote(currentSets: Int): SyncOutcome = withContext(Dispatchers.IO) {
        val cachedBytes: ByteArray? = try {
            if (cacheFile.exists()) cacheFile.readBytes() else null
        } catch (e: Exception) {
            null
        }
        for (url in REMOTE_PASTPAPERS_URLS) {
            try {
                val remote = QuestionBank.parse(fetchText(url))
                if (!PastPaperValidator.isValid(remote)) return@withContext SyncOutcome.Failed
                if (remote.sets.size < currentSets) return@withContext SyncOutcome.Failed // 误推送导致套卷变少时拒绝
                // 缓存存拉到的真题（编码后写 pastpapers-remote.json）；
                // 与缓存字节一致即为“已是最新”。
                val encoded = remote.encodeSorted().toByteArray(Charsets.UTF_8)
                val unchanged = cachedBytes?.contentEquals(encoded) == true
                try {
                    cacheFile.writeBytes(encoded)
                } catch (e: Exception) {
                    // 缓存写失败不影响使用
                }
                val result = if (unchanged) {
                    SyncResult.Unchanged
                } else {
                    SyncResult.Updated(remote.sets.size, remote.questions.size)
                }
                return@withContext SyncOutcome.Applied(remote, result)
            } catch (e: Exception) {
                continue // 该源失败：换下一个源；都失败则静默兜底
            }
        }
        SyncOutcome.Failed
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

    /** 上次尝试拉取远程真题的时间（用于前台刷新节流）。 */
    var lastAttempt: Long
        get() = prefs.getLong(KEY_LAST_ATTEMPT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_ATTEMPT, value).apply()
}
