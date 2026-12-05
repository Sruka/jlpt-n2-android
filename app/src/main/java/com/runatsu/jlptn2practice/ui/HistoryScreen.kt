package com.runatsu.jlptn2practice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import com.runatsu.jlptn2practice.data.DailySet
import com.runatsu.jlptn2practice.data.Moji
import com.runatsu.jlptn2practice.data.ScoreEstimator
import com.runatsu.jlptn2practice.ui.theme.BottomNavClearance
import com.runatsu.jlptn2practice.ui.theme.GlassCard
import com.runatsu.jlptn2practice.ui.theme.glassCenterTopAppBarColors
import com.runatsu.jlptn2practice.util.DateUtils

/**
 * 历史详情：某一套的 10 道题按顺序完整展示（只读，含答案与解析；
 * 未作答的题不显示解析，下方标注「未作答」）。
 * 与 iOS HistoryDetailView 同一布局与文案。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: AppViewModel,
    set: DailySet,
) {
    val answers by viewModel.answers.collectAsState()
    val context = LocalContext.current
    val answeredCount = set.questions.count { answers[it.id] != null }
    // 只有整套做完才显示估分；未做完的套卷不显示。
    val isComplete = set.questions.isNotEmpty() && answeredCount == set.questions.size

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text("${DateUtils.shortMonthDay(set.setDate)} · $answeredCount/${set.questions.size} 题")
                },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (isComplete) {
                val correctCount = set.questions.count { answers[it.id]?.isCorrect == true }
                val correctIDs = set.questions
                    .filter { answers[it.id]?.isCorrect == true }
                    .map { it.id }
                    .toSet()
                val estimatedScore = ScoreEstimator.estimatedScore(set.questions, correctIDs)
                // 玻璃卡片：半透明表面 + 细边框。
                GlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "估分 $estimatedScore",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "答对 $correctCount/${set.questions.size} 题",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            set.questions.forEachIndexed { offset, question ->
                val answer = answers[question.id]
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuestionCard(
                        question = question,
                        index = offset + 1,
                        total = set.questions.size,
                        answer = answer,
                        stemMarks = viewModel.marksFor(question.id, "stem"),
                        passageMarks = viewModel.marksFor(question.id, "passage"),
                        interactive = false,
                        onOpenMoji = { word -> Moji.openWord(context, word) },
                    )
                    if (answer == null) {
                        Text(
                            text = "未作答",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
