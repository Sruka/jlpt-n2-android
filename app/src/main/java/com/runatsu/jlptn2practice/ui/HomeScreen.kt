package com.runatsu.jlptn2practice.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.runatsu.jlptn2practice.data.AnswerEntity
import com.runatsu.jlptn2practice.data.CategoryInfo
import com.runatsu.jlptn2practice.data.DailySet
import com.runatsu.jlptn2practice.data.PracticeStats
import com.runatsu.jlptn2practice.ui.theme.BottomNavClearance
import com.runatsu.jlptn2practice.ui.theme.ButtonCorner
import com.runatsu.jlptn2practice.ui.theme.DialogCorner
import com.runatsu.jlptn2practice.ui.theme.GlassCard
import com.runatsu.jlptn2practice.ui.theme.IosGreen
import com.runatsu.jlptn2practice.ui.theme.IosOrange
import com.runatsu.jlptn2practice.ui.theme.IosRed
import com.runatsu.jlptn2practice.ui.theme.glassLargeTopAppBarColors
import com.runatsu.jlptn2practice.ui.theme.glassSurfaceColor
import com.runatsu.jlptn2practice.ui.theme.glassSurfaceVariantColor
import com.runatsu.jlptn2practice.util.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 今日页：今日卡片（日期、题数、类别、进度、开始/继续/查看结果按钮）、
 * 统计条（连续/累计天数、总正确率、各类别正确率）、日历打卡（见 MonthCalendar.kt）。
 * 右上角菜单：导出 / 导入备份（JSON，见 BackupIO；用系统文件选择器）。
 * 与 iOS HomeView 同一布局与文案。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: AppViewModel,
    onPractice: (String) -> Unit,
    onResults: (String) -> Unit,
    onHistory: (String) -> Unit,
    onGoMistakes: () -> Unit,
) {
    val bank by viewModel.bank.collectAsState()
    val bankSource by viewModel.bankSource.collectAsState()
    val answers by viewModel.answers.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 断路器：撑过 3 秒没崩就算“健康”，清除远程应用标记（与 iOS .task 同义）。
    LaunchedEffect(Unit) {
        delay(3000)
        viewModel.markHealthy()
    }

    val todaySet = viewModel.todaySet()

    var showMenu by remember { mutableStateOf(false) }
    var backupMessage by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(viewModel.exportBackupJson().toByteArray(Charsets.UTF_8))
            }
            backupMessage = "备份已导出。"
        } catch (e: Exception) {
            backupMessage = "导出失败：${e.message}"
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: ""
                val result = viewModel.importBackupJson(text)
                backupMessage = result.fold(
                    onSuccess = { added -> "导入完成，新增 $added 条答案记录。" },
                    onFailure = { e -> "导入失败：${e.message}" },
                )
            } catch (e: Exception) {
                backupMessage = "导入失败：${e.message}"
            }
        }
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text("今日") },
                colors = glassLargeTopAppBarColors(),
                actions = {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "备份")
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        shape = RoundedCornerShape(DialogCorner),
                    ) {
                        DropdownMenuItem(
                            text = { Text("导出备份") },
                            onClick = {
                                showMenu = false
                                exportLauncher.launch(defaultBackupFilename())
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("导入备份") },
                            onClick = {
                                showMenu = false
                                importLauncher.launch(arrayOf("application/json"))
                            },
                        )
                    }
                },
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
            TodayCard(
                todaySet = todaySet,
                bankEmpty = bank.sets.isEmpty(),
                latestSetDate = bank.sets.lastOrNull()?.setDate ?: "",
                answers = answers,
                onPractice = onPractice,
                onResults = onResults,
                onGoMistakes = onGoMistakes,
            )
            if (stats.totalAnswered > 0) {
                StatsBlock(stats = stats)
            }
            MonthCalendar(
                sets = bank.sets,
                answers = answers,
                onSelect = { setDate ->
                    // 没做完的点开直接补做，做完的点开看只读回顾（与 iOS 一致）。
                    val set = bank.sets.firstOrNull { it.setDate == setDate } ?: return@MonthCalendar
                    val answered = set.questions.count { answers[it.id] != null }
                    if (answered < set.questions.size) onPractice(setDate) else onHistory(setDate)
                },
            )
            Text(
                text = "题库共 ${bank.sets.size} 套 · ${bank.questions.size} 题 · 来源：${bankSource.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }

    backupMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { backupMessage = null },
            shape = RoundedCornerShape(DialogCorner),
            containerColor = glassSurfaceColor(),
            title = { Text("备份") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { backupMessage = null }) { Text("好") }
            },
        )
    }
}

private fun defaultBackupFilename(): String =
    "JLPT-N2-备份-${DateUtils.todayKey()}.json"

// MARK: - 今日卡片

@Composable
private fun TodayCard(
    todaySet: DailySet?,
    bankEmpty: Boolean,
    latestSetDate: String,
    answers: Map<String, AnswerEntity>,
    onPractice: (String) -> Unit,
    onResults: (String) -> Unit,
    onGoMistakes: () -> Unit,
) {
    // 玻璃卡片：半透明表面 + 细边框。
    GlassCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = DateUtils.formatDisplayDate(LocalDate.now()),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            if (todaySet != null) {
                val answered = todaySet.questions.count { answers[it.id] != null }
                Text(
                    text = "今天共 ${todaySet.questions.size} 题",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = categoryLine(todaySet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = answered.toFloat() / maxOf(todaySet.questions.size, 1),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "已答 $answered / ${todaySet.questions.size} 题",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        if (answered < todaySet.questions.size) {
                            onPractice(todaySet.setDate)
                        } else {
                            onResults(todaySet.setDate)
                        }
                    },
                    shape = RoundedCornerShape(ButtonCorner),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(buttonTitle(answered, todaySet.questions.size))
                }
            } else if (!bankEmpty) {
                Text(
                    text = "今天没有新题（题库更新到 ${DateUtils.shortMonthDay(latestSetDate)}）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onGoMistakes,
                    shape = RoundedCornerShape(ButtonCorner),
                ) { Text("去复习错题") }
            } else {
                Text(
                    text = "题库暂无题目，请稍后再试。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun buttonTitle(answered: Int, total: Int): String = when {
    answered == 0 -> "开始练习"
    answered < total -> "继续练习"
    else -> "查看结果与错题"
}

private fun categoryLine(set: DailySet): String =
    set.groups.joinToString(" · ") { letter ->
        val info = CategoryInfo.forGroup(letter)
        "$letter ${info.chineseName}"
    }

// MARK: - 统计

@Composable
private fun StatsBlock(stats: PracticeStats) {
    // 玻璃卡片：半透明表面 + 细边框。
    GlassCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row {
                StatCell(value = "${stats.streakDays}", label = "连续练习（天）", modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.size(8.dp))
                StatCell(value = "${stats.answeredDays}", label = "累计练习（天）", modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.size(8.dp))
                StatCell(value = "${(stats.accuracy * 100).toInt()}%", label = "总正确率", modifier = Modifier.weight(1f))
            }
            androidx.compose.material3.HorizontalDivider()
            CategoryInfo.all.forEach { info ->
                CategoryRow(info, stats)
            }
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CategoryRow(info: CategoryInfo, stats: PracticeStats) {
    val stat = stats.perCategory[info.letter]
    val answered = stat?.answered ?: 0
    val correct = stat?.correct ?: 0
    val accuracy = if (answered == 0) 0.0 else correct.toDouble() / answered
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = glassSurfaceVariantColor(),
            modifier = Modifier.size(28.dp),
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                Text(
                    text = info.letter,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = info.chineseName, style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(
                progress = accuracy.toFloat(),
                modifier = Modifier.fillMaxWidth(),
                color = when {
                    accuracy >= 0.8 -> IosGreen
                    accuracy >= 0.5 -> IosOrange
                    else -> IosRed
                },
            )
        }
        Text(
            text = if (answered == 0) "未练" else "${(accuracy * 100).toInt()}% · ${answered}题",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// MARK: - 历史记录（日历打卡，见 MonthCalendar.kt）
