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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.runatsu.jlptn2practice.data.AnswerEntity
import com.runatsu.jlptn2practice.data.DailySet
import com.runatsu.jlptn2practice.ui.theme.BottomNavClearance
import com.runatsu.jlptn2practice.ui.theme.IosGreen
import com.runatsu.jlptn2practice.ui.theme.glassLargeTopAppBarColors
import com.runatsu.jlptn2practice.util.DateUtils
import kotlinx.coroutines.launch

/**
 * 真题页：套卷列表（按考试日期倒序，最新在前），点进一套用现有
 * 练习流程（PracticeScreen）做完整卷；做完用 ResultsScreen 显示结果
 * （含按难度系数的估分）。答题记录与每日练习共用同一套机制
 * （答案按 questionID 存，PP- 开头的 id 不会与每日题冲突）。
 * 答案为非官方参考答案（见页脚说明）；真题无逐题解析，
 * 卡片不显示解析区（QuestionCard 已按 explanation 为空时隐藏）。
 * 与 iOS PastPapersView 同一布局与文案。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastPapersScreen(
    viewModel: AppViewModel,
    onPractice: (String) -> Unit,
    onResults: (String) -> Unit,
) {
    val papersBank by viewModel.papersBank.collectAsState()
    val papersState by viewModel.papersState.collectAsState()
    val answers by viewModel.answers.collectAsState()
    val scope = rememberCoroutineScope()

    // 套卷按考试日期倒序（最新在前）。
    val sessions = papersBank.sets.sortedByDescending { it.setDate }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text("真题") },
                colors = glassLargeTopAppBarColors(),
            )
        },
    ) { padding ->
        when {
            sessions.isEmpty() && papersState == PapersState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(bottom = BottomNavClearance),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "正在加载真题…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            sessions.isEmpty() && papersState == PapersState.Failed -> {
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
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "真题加载失败",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "请检查网络后重试",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { scope.launch { viewModel.refreshPapersNow() } },
                            modifier = Modifier.padding(top = 8.dp),
                        ) { Text("重试") }
                    }
                }
            }
            sessions.isEmpty() -> {
                // 空状态（与 iOS ContentUnavailableView 同一文案）。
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
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "还没有真题",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "真题正在导入，稍后再来看看。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(bottom = BottomNavClearance),
                ) {
                    items(sessions, key = { it.setDate }) { set ->
                        SessionRow(
                            set = set,
                            answers = answers,
                            onPractice = onPractice,
                            onResults = onResults,
                        )
                        HorizontalDivider()
                    }
                    item {
                        Text(
                            text = "共 ${papersBank.sets.size} 套 · ${papersBank.questions.size} 题\n答案为非官方参考答案，仅供参考；真题暂无逐题解析。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
        }
    }
}

// MARK: - 套卷行

@Composable
private fun SessionRow(
    set: DailySet,
    answers: Map<String, AnswerEntity>,
    onPractice: (String) -> Unit,
    onResults: (String) -> Unit,
) {
    val answered = set.questions.count { answers[it.id] != null }
    val total = set.questions.size
    val done = answered == total && total > 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                // 没做完的点开直接继续做，做完的点开看结果。
                if (done) onResults(set.setDate) else onPractice(set.setDate)
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = DateUtils.displaySetMonth(set.setDate),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "$total 题 · " + when {
                    done -> "已完成"
                    answered == 0 -> "未开始"
                    else -> "已答 $answered / $total 题"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (done) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = IosGreen,
            )
        } else {
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
