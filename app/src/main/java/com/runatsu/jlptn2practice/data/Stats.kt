package com.runatsu.jlptn2practice.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// MARK: - 统计（与 iOS PracticeStats 同一逻辑，由已存答案实时算出）

data class CategoryStat(val answered: Int, val correct: Int)

data class PracticeStats(
    val totalAnswered: Int,
    val totalCorrect: Int,
    /** 累计练习天数 */
    val answeredDays: Int,
    /** 连续练习天数（终点为今天或昨天） */
    val streakDays: Int,
    val perCategory: Map<String, CategoryStat>,
) {
    val accuracy: Double
        get() = if (totalAnswered == 0) 0.0 else totalCorrect.toDouble() / totalAnswered

    companion object {
        fun compute(answers: List<AnswerEntity>, bank: QuestionBank): PracticeStats {
            val zone = ZoneId.systemDefault()
            val dayFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
            val dayStrings = answers.map {
                Instant.ofEpochMilli(it.answeredAt).atZone(zone).toLocalDate().format(dayFmt)
            }.toSet()

            // 连续天数：从今天（或昨天，若今天还没练）往回数。
            var streak = 0
            var cursor = LocalDate.now(zone)
            if (dayFmt.format(cursor) !in dayStrings) cursor = cursor.minusDays(1)
            while (dayFmt.format(cursor) in dayStrings) {
                streak++
                cursor = cursor.minusDays(1)
            }

            val per = mutableMapOf<String, CategoryStat>()
            for (answer in answers) {
                val question = bank.questionByID[answer.questionId] ?: continue
                val cur = per[question.group] ?: CategoryStat(0, 0)
                per[question.group] = CategoryStat(
                    answered = cur.answered + 1,
                    correct = cur.correct + if (answer.isCorrect) 1 else 0,
                )
            }

            return PracticeStats(
                totalAnswered = answers.size,
                totalCorrect = answers.count { it.isCorrect },
                answeredDays = dayStrings.size,
                streakDays = streak,
                perCategory = per,
            )
        }
    }
}

// MARK: - 备份导出 / 导入（JSON 文件，手动备份用）
// 与 iOS BackupFile 同一结构（schemaVersion / exportedAt / answers / marks），
// 两端备份文件可以互认。导入时只补缺失的记录，绝不覆盖本机已有数据。

object BackupIO {
    private const val SCHEMA_VERSION = 1

    fun export(answers: List<AnswerEntity>, marks: List<MarkEntity>): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAt", Instant.now().toString())
        val ansArr = JSONArray()
        for (a in answers) {
            ansArr.put(
                JSONObject()
                    .put("questionID", a.questionId)
                    .put("selectedIndex", a.selectedIndex)
                    .put("isCorrect", a.isCorrect)
                    .put("answeredDate", Instant.ofEpochMilli(a.answeredAt).toString())
                    .put("setDate", a.setDate),
            )
        }
        root.put("answers", ansArr)
        val markArr = JSONArray()
        for (m in marks) {
            markArr.put(
                JSONObject()
                    .put("questionID", m.questionId)
                    .put("field", m.field)
                    .put("start", m.start)
                    .put("end", m.end)
                    .put("kind", m.kind),
            )
        }
        root.put("marks", markArr)
        return root.toString(2)
    }

    data class ParsedBackup(
        val answers: List<AnswerEntity>,
        val marks: List<MarkEntity>,
    )

    /** 解析备份文件；格式不对返回 null。 */
    fun parse(text: String): ParsedBackup? = try {
        val root = JSONObject(text)
        val answers = mutableListOf<AnswerEntity>()
        val ansArr = root.optJSONArray("answers") ?: JSONArray()
        for (i in 0 until ansArr.length()) {
            val o = ansArr.getJSONObject(i)
            val answeredAt = try {
                Instant.parse(o.optString("answeredDate")).toEpochMilli()
            } catch (e: Exception) {
                System.currentTimeMillis()
            }
            answers.add(
                AnswerEntity(
                    questionId = o.optString("questionID"),
                    selectedIndex = o.optInt("selectedIndex"),
                    isCorrect = o.optBoolean("isCorrect"),
                    answeredAt = answeredAt,
                    setDate = o.optString("setDate"),
                ),
            )
        }
        val marks = mutableListOf<MarkEntity>()
        val markArr = root.optJSONArray("marks") ?: JSONArray()
        for (i in 0 until markArr.length()) {
            val o = markArr.getJSONObject(i)
            val kind = o.optString("kind")
            if (kind != "highlight" && kind != "underline") continue
            marks.add(
                MarkEntity(
                    questionId = o.optString("questionID"),
                    field = o.optString("field"),
                    start = o.optInt("start"),
                    end = o.optInt("end"),
                    kind = kind,
                    selectedText = null,
                ),
            )
        }
        ParsedBackup(answers, marks)
    } catch (e: Exception) {
        null
    }
}
