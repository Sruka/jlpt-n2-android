package com.runatsu.jlptn2practice.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// MARK: - 类别 A–F（与 iOS CategoryInfo 一致）

data class CategoryInfo(
    val letter: String,
    val chineseName: String,
    val japaneseName: String,
) {
    companion object {
        val all = listOf(
            CategoryInfo("A", "文法·句子排序", "文法・並べ替え"),
            CategoryInfo("B", "词汇·用法与近义", "語彙"),
            CategoryInfo("C", "文法·敬语授受接续", "文法・敬語"),
            CategoryInfo("D", "短篇阅读", "読解・短文"),
            CategoryInfo("E", "长篇阅读·作者观点", "読解・長文"),
            CategoryInfo("F", "信息检索", "情報検索"),
        )

        fun forGroup(letter: String): CategoryInfo =
            all.firstOrNull { it.letter == letter } ?: CategoryInfo(letter, "练习", "")
    }
}

// MARK: - 题目

data class Question(
    val id: String,
    val group: String,
    val groupName: String,
    val setDate: String,
    val stem: String,
    val options: List<String>,
    val correctIndex: Int,
    val answerText: String,
    val explanation: String,
    /** 难度系数（1.0–2.0），题库里有就读，没有就是 null（估分时按分组兜底）。 */
    val difficulty: Double?,
    val passage: String?,
    val question: String?,
    val instruction: String?,
    val format: String?,
    val sourceFile: String?,
) {
    val category: CategoryInfo get() = CategoryInfo.forGroup(group)

    /**
     * 展示用题干：与 iOS displayStem 同一逻辑——去掉题干里与 passage /
     * instruction 重复的部分，只留真正的问题句，避免同一段文字出现两次。
     * 注意：stem 字段上的高亮/划线偏移以这份展示文本为准。
     */
    val displayStem: String
        get() {
            var text = stem.trim()
            val ins = instruction
            if (!ins.isNullOrEmpty() && text.startsWith(ins)) {
                text = text.substring(ins.length).trim()
            }
            val p = passage
            if (p.isNullOrEmpty()) return text
            if (text == p) return ""
            if (text.startsWith(p)) return text.substring(p.length).trim()
            val quoted = "「$p」"
            val idx = text.indexOf(quoted)
            if (idx >= 0) return text.substring(idx + quoted.length).trim()
            return text
        }

    companion object {
        fun fromJson(o: JSONObject): Question = Question(
            id = o.optString("id"),
            group = o.optString("group"),
            groupName = o.optString("groupName"),
            setDate = o.optString("setDate"),
            stem = o.optString("stem"),
            options = o.optJSONArray("options")?.toStringList() ?: emptyList(),
            correctIndex = o.optInt("correctIndex", -1),
            answerText = o.optString("answerText"),
            explanation = o.optString("explanation"),
            difficulty = if (o.has("difficulty")) {
                o.optDouble("difficulty").takeIf { !it.isNaN() }
            } else {
                null
            },
            passage = o.optString("passage").ifEmpty { null },
            question = o.optString("question").ifEmpty { null },
            instruction = o.optString("instruction").ifEmpty { null },
            format = o.optString("format").ifEmpty { null },
            sourceFile = o.optString("sourceFile").ifEmpty { null },
        )
    }
}

private fun JSONArray.toStringList(): List<String> =
    (0 until length()).map { optString(it) }

// MARK: - 一套题 / 题库

data class DailySet(val setDate: String, val questions: List<Question>) {
    /** 这套题覆盖的两个类别，例如 ["A", "B"]。 */
    val groups: List<String>
        get() {
            val seen = mutableListOf<String>()
            for (q in questions) if (q.group !in seen) seen.add(q.group)
            return seen
        }
}

data class BankMeta(val title: String?, val sets: Int?, val totalQuestions: Int?)

class QuestionBank(val meta: BankMeta?, val questions: List<Question>) {
    /** 按 setDate 分组，日期升序。 */
    val sets: List<DailySet>

    /** 按 id 查题；重复 id 时保留第一个，不会崩溃（重复 id 本身由 BankValidator 拦住）。 */
    val questionByID: Map<String, Question>

    init {
        val grouped = questions.groupBy { it.setDate }
        sets = grouped.keys.sorted().map { date ->
            DailySet(date, (grouped[date] ?: emptyList()).sortedBy { it.id })
        }
        val map = LinkedHashMap<String, Question>()
        for (q in questions) map.putIfAbsent(q.id, q)
        questionByID = map
    }

    companion object {
        val empty = QuestionBank(null, emptyList())

        /** 合并各周文件时合成的 meta：标题固定，套数与总题数按实际算出（与 iOS mergedMeta 一致）。 */
        fun mergedMeta(questions: List<Question>): BankMeta =
            BankMeta(
                title = "JLPT N2 每日练习题库",
                sets = questions.map { it.setDate }.toSet().size,
                totalQuestions = questions.size,
            )

        fun parse(jsonText: String): QuestionBank {
            val root = JSONObject(jsonText)
            val metaObj = root.optJSONObject("meta")
            val meta = metaObj?.let {
                BankMeta(
                    title = it.optString("title").ifEmpty { null },
                    sets = if (it.has("sets")) it.optInt("sets") else null,
                    totalQuestions = if (it.has("totalQuestions")) it.optInt("totalQuestions") else null,
                )
            }
            val arr = root.optJSONArray("questions") ?: JSONArray()
            val qs = (0 until arr.length()).map { Question.fromJson(arr.getJSONObject(it)) }
            return QuestionBank(meta, qs)
        }
    }
}

// MARK: - 题库清单（manifest）与合并编码

/** 题库清单：各周文件的相对路径（相对 Questions/），按时间顺序（与 iOS BankManifest 一致）。 */
data class BankManifest(val version: Int?, val files: List<String>) {
    companion object {
        fun parse(jsonText: String): BankManifest? = try {
            val root = JSONObject(jsonText)
            BankManifest(
                version = if (root.has("version")) root.optInt("version") else null,
                files = root.optJSONArray("files")?.toStringList() ?: emptyList(),
            )
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 把合并后的题库编码为 JSON（键按字母序，格式固定，与 iOS JSONEncoder .sortedKeys 一致）。
 * 缓存用：缓存存合并后编码的字节；手动同步时拿它与缓存字节比对，判断“已是最新”。
 * 只编码 meta 与 questions（sets / questionByID 是解码时算出的派生值）。
 */
fun QuestionBank.encodeSorted(): String {
    val root = JSONObject()
    meta?.let { root.put("meta", it.toJson()) }
    val arr = JSONArray()
    for (q in questions) arr.put(q.toJson())
    root.put("questions", arr)
    return SortedJson.stringify(root)
}

private fun BankMeta.toJson(): JSONObject {
    val o = JSONObject()
    title?.let { o.put("title", it) }
    sets?.let { o.put("sets", it) }
    totalQuestions?.let { o.put("totalQuestions", it) }
    return o
}

/** 编码时省略为 null 的可选字段（与 Swift Codable 的 encodeIfPresent 一致）。 */
private fun Question.toJson(): JSONObject {
    val o = JSONObject()
    o.put("id", id)
    o.put("group", group)
    o.put("groupName", groupName)
    o.put("setDate", setDate)
    o.put("stem", stem)
    val opts = JSONArray()
    for (opt in options) opts.put(opt)
    o.put("options", opts)
    o.put("correctIndex", correctIndex)
    o.put("answerText", answerText)
    o.put("explanation", explanation)
    difficulty?.let { o.put("difficulty", it) }
    passage?.let { o.put("passage", it) }
    question?.let { o.put("question", it) }
    instruction?.let { o.put("instruction", it) }
    format?.let { o.put("format", it) }
    sourceFile?.let { o.put("sourceFile", it) }
    return o
}

/** 确定性 JSON 序列化：对象键按字母序，数组保序；只用于缓存比对。 */
object SortedJson {
    fun stringify(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> {
            val keys = value.keys().asSequence().toList().sorted()
            val parts = keys.map { k -> JSONObject.quote(k) + ":" + stringify(value.opt(k)) }
            "{" + parts.joinToString(",") + "}"
        }
        is JSONArray -> {
            val parts = (0 until value.length()).map { stringify(value.opt(it)) }
            "[" + parts.joinToString(",") + "]"
        }
        is String -> JSONObject.quote(value)
        is Number, is Boolean -> value.toString()
        else -> JSONObject.quote(value.toString())
    }
}

// MARK: - 题库校验（与 iOS BankValidator 同一规则）

object BankValidator {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun isValid(bank: QuestionBank): Boolean {
        if (bank.meta == null || bank.questions.isEmpty()) return false
        val seen = HashSet<String>()
        for (q in bank.questions) {
            if (!seen.add(q.id)) return false
            if (q.id.isEmpty()) return false
            if (q.group !in setOf("A", "B", "C", "D", "E", "F")) return false
            if (q.groupName.isEmpty() || q.stem.isEmpty() || q.answerText.isEmpty() ||
                q.explanation.isEmpty() || q.setDate.isEmpty()
            ) return false
            if (q.options.size != 4) return false
            if (q.correctIndex !in 0..3) return false
            if (q.options[q.correctIndex].trim() != q.answerText.trim()) return false
            try {
                LocalDate.parse(q.setDate, dateFormatter)
            } catch (e: Exception) {
                return false
            }
        }
        if (bank.sets.isEmpty()) return false
        return bank.sets.all { it.questions.size == 10 }
    }
}

// MARK: - 真题校验（与 iOS PastPaperValidator 同一规则）
//
// 与 BankValidator 不同——真题解析为空、每套 68–73 题。
// 要求：meta 存在；questions 非空；每题 id 唯一且非空、group 在 A–F、
// groupName / 题干 / 答案文本 / setDate 非空、options 恰好 4 项、
// correctIndex 在范围内、answerText 与 options[correctIndex] 一致（去空白后）、
// difficulty 存在且在 1.0–2.0、setDate 能解析；
// 至少能分出 1 套，每套至少 1 题；
// meta 的 sets / totalQuestions 若存在，须与实际套数 / 题数一致。
// 解析（explanation）不校验——真题解析全部为空，绝不能要求非空。
object PastPaperValidator {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun isValid(bank: QuestionBank): Boolean {
        if (bank.meta == null || bank.questions.isEmpty()) return false
        val seen = HashSet<String>()
        for (q in bank.questions) {
            if (!seen.add(q.id)) return false
            if (q.id.isEmpty()) return false
            if (q.group !in setOf("A", "B", "C", "D", "E", "F")) return false
            if (q.groupName.isEmpty() || q.stem.isEmpty() || q.answerText.isEmpty() ||
                q.setDate.isEmpty()
            ) return false
            if (q.options.size != 4) return false
            if (q.correctIndex !in 0..3) return false
            if (q.options[q.correctIndex].trim() != q.answerText.trim()) return false
            val difficulty = q.difficulty ?: return false
            if (difficulty !in 1.0..2.0) return false
            try {
                LocalDate.parse(q.setDate, dateFormatter)
            } catch (e: Exception) {
                return false
            }
        }
        bank.meta?.let { meta ->
            if (meta.sets != null && meta.sets != bank.sets.size) return false
            if (meta.totalQuestions != null && meta.totalQuestions != bank.questions.size) {
                return false
            }
        }
        if (bank.sets.isEmpty()) return false
        return bank.sets.all { it.questions.isNotEmpty() } // 每套至少 1 题
    }
}

// MARK: - 今日题集选择（与 iOS TodayPicker 同一逻辑）

/**
 * 按日期选，不再用取模（取模会在题库日期缺口时整体错位）。
 * 优先：setDate == 今天；其次：补做——日期早于今天、且还没做完的最早一套；
 * 都没有：返回 null（题库没有今天的新题）。
 */
object TodayPicker {
    fun pick(sets: List<DailySet>, answeredIDs: Set<String>, todayKey: String): DailySet? {
        sets.firstOrNull { it.setDate == todayKey }?.let { return it }
        return sets.firstOrNull { set ->
            set.setDate < todayKey && !set.questions.all { answeredIDs.contains(it.id) }
        }
    }
}

// MARK: - 标记

enum class MarkKind(val raw: String) {
    HIGHLIGHT("highlight"),
    UNDERLINE("underline");

    companion object {
        fun fromRaw(raw: String): MarkKind =
            if (raw == "underline") UNDERLINE else HIGHLIGHT
    }
}

/**
 * 标记的值类型（UI 层用）。起止为 UTF-16 字符偏移——Kotlin String 的
 * length / substring 同样按 UTF-16 计，与 iOS NSString 的偏移完全对应。
 */
data class TextMark(
    val start: Int,
    val end: Int,
    val kind: MarkKind,
    /** 标记时选中的原文片段（可选），用于题文改动后的重新定位。 */
    val selectedText: String? = null,
) {
    companion object {
        /**
         * 把新标记并入已有列表：同种重叠（含相邻）合并成一段；不同种保留叠加。
         * 与 iOS TextMark.merging 同一规则。
         */
        fun merging(newMark: TextMark, into: List<TextMark>): List<TextMark> {
            var merged = newMark
            val kept = mutableListOf<TextMark>()
            for (mark in into) {
                if (mark.kind == newMark.kind &&
                    mark.start <= merged.end && mark.end >= merged.start
                ) {
                    merged = TextMark(
                        start = minOf(mark.start, merged.start),
                        end = maxOf(mark.end, merged.end),
                        kind = merged.kind,
                        selectedText = merged.selectedText,
                    )
                    if (merged.start < newMark.start || merged.end > newMark.end) {
                        merged = merged.copy(selectedText = null)
                    }
                } else {
                    kept.add(mark)
                }
            }
            kept.add(merged)
            return kept.sortedBy { it.start }
        }

        /**
         * 渲染用标记：若标记存了 selectedText，先校验该偏移处的文字是否一致；
         * 不一致就在全文里搜索这段文字重新定位，找不到则隐藏该标记。
         * 旧记录（selectedText 为 null）保持按偏移渲染。
         * 返回 (原始标记, 渲染用标记)：点选改样式 / 取消时仍按原始标记操作。
         * 与 iOS resolvedMarks 同一规则。
         */
        fun resolved(marks: List<TextMark>, text: String): List<Pair<TextMark, TextMark>> {
            return marks.mapNotNull { mark ->
                val selected = mark.selectedText
                if (selected.isNullOrEmpty()) return@mapNotNull mark to mark
                val len = mark.end - mark.start
                if (mark.start >= 0 && len > 0 && mark.end <= text.length &&
                    text.substring(mark.start, mark.end) == selected
                ) {
                    return@mapNotNull mark to mark
                }
                val found = text.indexOf(selected)
                if (found < 0) return@mapNotNull null
                mark to TextMark(found, found + selected.length, mark.kind, selected)
            }
        }
    }
}
