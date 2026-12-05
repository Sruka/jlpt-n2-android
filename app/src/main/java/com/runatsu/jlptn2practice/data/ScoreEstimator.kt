package com.runatsu.jlptn2practice.data

import kotlin.math.roundToInt

// ScoreEstimator.kt
// 每日练习完成后的百分制估分。
//
// 参考 JLPT 的评分思路：官方用的是尺度得点（按题目难度与区分度换算，
// 换算表不公开），答对难题比答对易题得分高。这里用一个透明的近似：
// 每道题在题库里自带一个难度系数 difficulty（1.0–2.0），估分 = 答对
// 题目的系数之和 / 全部题目的系数之和 × 100，四舍五入。
//
// 难度系数由题库生成规则定（iOS 仓库 scripts/assign_difficulty.py，
// 见 docs/questions-schema.md）：基础分按分组题型（A 1.5、B 1.0、
// C 1.2、D 1.2、E 1.5、F 1.0），再按题型特征加分（B 拟声拟态词 +0.3、
// C 敬语题 +0.2、E 按文章长度 +0.0–0.3、F 多条件 +0.2），上限 2.0。
// 题库里没有 difficulty 的旧题，按分组基础分兜底。
//
// 注意：这只是估算，不是 JLPT 官方分数。每日 10 题样本小，
// 估分波动大，仅供参考。
// 与 iOS 1.1.1 的 ScoreEstimator 同一规则。

object ScoreEstimator {
    /** 某分组的基础分（difficulty 缺失时的兜底，与 iOS weight(forGroup:) 一致）。 */
    fun weightOf(group: String): Double = when (group) {
        "A", "E" -> 1.5
        "C", "D" -> 1.2
        else -> 1.0
    }

    /** 某题的分值系数：优先用题库里的 difficulty，缺失时按分组兜底。 */
    fun coefficientOf(question: Question): Double =
        question.difficulty ?: weightOf(question.group)

    /** 百分制估分（0–100）。correctIDs 为答对题目的 id 集合。 */
    fun estimatedScore(questions: List<Question>, correctIDs: Set<String>): Int {
        val total = questions.sumOf { coefficientOf(it) }
        if (total <= 0.0) return 0
        val earned = questions.filter { it.id in correctIDs }.sumOf { coefficientOf(it) }
        return (earned / total * 100).roundToInt().coerceIn(0, 100)
    }
}
