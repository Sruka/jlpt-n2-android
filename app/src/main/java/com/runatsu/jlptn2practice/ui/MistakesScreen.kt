package com.runatsu.jlptn2practice.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.runatsu.jlptn2practice.data.AnswerEntity
import com.runatsu.jlptn2practice.data.Moji
import com.runatsu.jlptn2practice.data.Question
import com.runatsu.jlptn2practice.ui.theme.BottomNavClearance
import com.runatsu.jlptn2practice.ui.theme.glassCenterTopAppBarColors
import com.runatsu.jlptn2practice.ui.theme.glassLargeTopAppBarColors
import com.runatsu.jlptn2practice.util.DateUtils
import java.time.Instant
import java.time.ZoneId

/**
 * 错题页：所有答错过的题，最新在前；点开看完整卡片（只读，含解析与标记）。
 * 与 iOS MistakesView / MistakeDetailView 同一布局与文案。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MistakesScreen(
    viewModel: AppViewModel,
    onDetail: (String) -> Unit,
) {
    val bank by viewModel.bank.collectAsState()
    val answers by viewModel.answers.collectAsState()

    val wrongItems = answers.values
        .filter { !it.isCorrect }
        .sortedByDescending { it.answeredAt }
        .mapNotNull { answer ->
            bank.questionByID[answer.questionId]?.let { question -> question to answer }
        }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text("错题") },
                colors = glassLargeTopAppBarColors(),
            )
        },
    ) { padding ->
        if (wrongItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(bottom = BottomNavClearance),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "暂无错题",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "答错的题目会出现在这里，方便随时回顾。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = BottomNavClearance),
            ) {
                items(wrongItems, key = { (question, _) -> question.id }) { (question, answer) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDetail(question.id) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row {
                                Text(
                                    text = "${question.group} ${question.category.chineseName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                androidx.compose.foundation.layout.Spacer(
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = answeredDateText(answer.answeredAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = question.displayStem,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

private fun answeredDateText(answeredAtMillis: Long): String {
    val date = Instant.ofEpochMilli(answeredAtMillis)
        .atZone(ZoneId.systemDefault()).toLocalDate()
    return DateUtils.formatMonthDay(date)
}

/** 错题详情：完整卡片，只读，含解析与标记。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MistakeDetailScreen(
    viewModel: AppViewModel,
    question: Question,
    answer: AnswerEntity,
) {
    val context = LocalContext.current
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("错题详情") },
                colors = glassCenterTopAppBarColors(),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = BottomNavClearance),
        ) {
            QuestionCard(
                question = question,
                index = 1,
                total = 1,
                answer = answer,
                stemMarks = viewModel.marksFor(question.id, "stem"),
                passageMarks = viewModel.marksFor(question.id, "passage"),
                interactive = false,
                onOpenMoji = { word -> Moji.openWord(context, word) },
            )
        }
    }
}
