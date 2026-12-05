package com.runatsu.jlptn2practice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.runatsu.jlptn2practice.data.DailySet
import com.runatsu.jlptn2practice.data.Moji
import com.runatsu.jlptn2practice.data.ScoreEstimator
import com.runatsu.jlptn2practice.ui.theme.BottomNavClearance
import com.runatsu.jlptn2practice.ui.theme.ButtonCorner
import com.runatsu.jlptn2practice.ui.theme.GlassCard
import com.runatsu.jlptn2practice.ui.theme.IosGreen
import com.runatsu.jlptn2practice.ui.theme.glassCenterTopAppBarColors

/**
 * 结果页：答对 X / N 题与正确率；全对显示「全对，漂亮。」；
 * 下方是错题回顾（错题的完整卡片，只读，不可再答）。
 * 与 iOS ResultsView 同一布局与文案。
 * returnLabel：返回按钮文案，每日练习默认“回到今日页”，真题传入“回到真题”。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    viewModel: AppViewModel,
    set: DailySet,
    onBackToHome: () -> Unit,
    returnLabel: String = "回到今日页",
) {
    val answers by viewModel.answers.collectAsState()
    val context = LocalContext.current

    val correctCount = set.questions.count { answers[it.id]?.isCorrect == true }
    val correctIDs = set.questions
        .filter { answers[it.id]?.isCorrect == true }
        .map { it.id }
        .toSet()
    val estimatedScore = ScoreEstimator.estimatedScore(set.questions, correctIDs)
    val wrongQuestions = set.questions.filter { answers[it.id]?.isCorrect == false }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("练习结果") },
                colors = glassCenterTopAppBarColors(),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .padding(bottom = BottomNavClearance),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 玻璃卡片：半透明表面 + 细边框。
            GlassCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "估分 $estimatedScore",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "答对 $correctCount / ${set.questions.size} 题 · 正确率 ${(correctCount.toDouble() / maxOf(set.questions.size, 1) * 100).toInt()}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "按 JLPT 换算思路估算：难题分值高、易题分值低，\n仅供参考，不是官方分数。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                    )
                    if (correctCount == set.questions.size && set.questions.isNotEmpty()) {
                        Text(
                            text = "全对，漂亮。",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = IosGreen,
                        )
                    }
                }
            }

            Button(
                onClick = onBackToHome,
                shape = RoundedCornerShape(ButtonCorner),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(returnLabel) }

            if (wrongQuestions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "错题回顾 (${wrongQuestions.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    wrongQuestions.forEach { question ->
                        val index = set.questions.indexOfFirst { it.id == question.id }
                        QuestionCard(
                            question = question,
                            index = index + 1,
                            total = set.questions.size,
                            answer = answers[question.id],
                            stemMarks = viewModel.marksFor(question.id, "stem"),
                            passageMarks = viewModel.marksFor(question.id, "passage"),
                            interactive = false,
                            onOpenMoji = { word -> Moji.openWord(context, word) },
                        )
                    }
                }
            }
        }
    }
}
