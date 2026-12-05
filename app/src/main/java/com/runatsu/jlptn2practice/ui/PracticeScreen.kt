package com.runatsu.jlptn2practice.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.runatsu.jlptn2practice.data.DailySet
import com.runatsu.jlptn2practice.data.Moji
import com.runatsu.jlptn2practice.ui.theme.BottomNavClearance
import com.runatsu.jlptn2practice.ui.theme.ButtonCorner
import com.runatsu.jlptn2practice.ui.theme.GlassBarCorner
import com.runatsu.jlptn2practice.ui.theme.PracticeScrollClearance
import com.runatsu.jlptn2practice.ui.theme.glassBarStyle
import com.runatsu.jlptn2practice.ui.theme.glassBorder
import com.runatsu.jlptn2practice.ui.theme.glassCenterTopAppBarColors
import com.runatsu.jlptn2practice.util.DateUtils
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * 练习页：一次一题。进入时跳到第一道未作答的题。
 * 顶部进度（已答 x/N 题 + %）；底部导航：上一题 / 下一题，
 * 最后一题为「看结果」（全部答完才可用）。
 * 每日 10 道题与真题整套（68–73 道）共用同一页。
 * 与 iOS PracticeView 同一布局；iOS 的 Liquid Glass 底栏在安卓用
 * 带圆角 + 轻微阴影的 Material 表面代替。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(
    viewModel: AppViewModel,
    set: DailySet,
    onShowResults: () -> Unit,
) {
    val answers by viewModel.answers.collectAsState()
    val marks by viewModel.marks.collectAsState()
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val answeredCount = set.questions.count { answers[it.id] != null }
    val allAnswered = answeredCount == set.questions.size

    var currentIndex by remember(set.setDate) { mutableIntStateOf(0) }
    // 进入时跳到第一道未作答的题：Room 的答案流先给空值、随后才给真实数据，
    // 所以等答案真正到齐后再跳一次（只跳一次，且只在用户还没手动翻页时跳）。
    var jumpDone by remember(set.setDate) { mutableStateOf(false) }
    LaunchedEffect(answers) {
        if (!jumpDone && answers.isNotEmpty()) {
            jumpDone = true
            val target = set.questions.indexOfFirst { answers[it.id] == null }
                .takeIf { it >= 0 } ?: 0
            if (target != 0 && currentIndex == 0) currentIndex = target
        }
    }
    // 切题时滚回顶部。
    LaunchedEffect(currentIndex) { scrollState.scrollTo(0) }

    val question = set.questions.getOrNull(currentIndex)

    // 本页自己的 HazeState：题目滚动区是模糊源，底部导航栏是玻璃面。
    val hazeState = remember { HazeState() }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(DateUtils.displaySetDate(set.setDate)) },
                colors = glassCenterTopAppBarColors(),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
            ) {
                // MARK: - 顶部进度
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row {
                        Text(
                            text = "已答 $answeredCount / ${set.questions.size} 题",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "${(answeredCount.toDouble() / maxOf(set.questions.size, 1) * 100).toInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = answeredCount.toFloat() / maxOf(set.questions.size, 1),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // MARK: - 题目（底部留空给两层玻璃栏：练习底栏 + 底部导航栏）
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp, bottom = PracticeScrollClearance),
                ) {
                    if (question != null) {
                        QuestionCard(
                            question = question,
                            index = currentIndex + 1,
                            total = set.questions.size,
                            answer = answers[question.id],
                            stemMarks = viewModel.marksFor(question.id, "stem"),
                            passageMarks = viewModel.marksFor(question.id, "passage"),
                            interactive = true,
                            onAnswer = { selected -> viewModel.saveAnswer(question, selected) },
                            onMarksChanged = { field, newMarks ->
                                viewModel.saveMarks(question.id, field, newMarks)
                            },
                            onOpenMoji = { word -> Moji.openWord(context, word) },
                            modifier = Modifier,
                        )
                    }
                }
            }

            // MARK: - 底部导航（悬浮玻璃栏，与 iOS 的 .glassEffect 底栏对应；
            // 垫在底部导航栏上方，背后是滚动的题目、实时模糊）
            Surface(
                shape = RoundedCornerShape(GlassBarCorner),
                color = Color.Transparent,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = BottomNavClearance)
                    .clip(RoundedCornerShape(GlassBarCorner))
                    .hazeEffect(state = hazeState, style = glassBarStyle())
                    .border(glassBorder(), RoundedCornerShape(GlassBarCorner)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        onClick = { if (currentIndex > 0) currentIndex -= 1 },
                        enabled = currentIndex > 0,
                    ) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = null)
                        Text("上一题")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (currentIndex == set.questions.size - 1) {
                        Button(
                            onClick = onShowResults,
                            enabled = allAnswered,
                            shape = RoundedCornerShape(ButtonCorner),
                        ) { Text("看结果") }
                    } else {
                        OutlinedButton(
                            onClick = {
                                if (currentIndex < set.questions.size - 1) currentIndex += 1
                            },
                            shape = RoundedCornerShape(ButtonCorner),
                        ) {
                            Text("下一题")
                            Icon(Icons.Filled.ChevronRight, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}
