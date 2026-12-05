package com.runatsu.jlptn2practice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.runatsu.jlptn2practice.data.AnswerEntity
import com.runatsu.jlptn2practice.data.DailySet
import com.runatsu.jlptn2practice.ui.theme.IosGreen
import com.runatsu.jlptn2practice.ui.theme.IosOrange
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * 日历打卡：按月显示哪天练了、哪天没练，点某天看那天的题目。
 * 替代了原来越拉越长的历史记录列表，与 iOS MonthCalendarView 一致。
 * 圆点：绿色 = 当天 10 题全做完，琥珀色 = 做了一部分；没圆点 = 当天没做。
 * 没有题目的日子（休息日 / 题库还没出到那天 / 未来）显示为灰色，不可点。
 * 用 LazyVerticalGrid（7 列固定）实现，不用第三方日历库；
 * 外层首页已是纵向滚动，日历本身不滚动（userScrollEnabled = false），
 * 高度按当月周数固定，避免嵌套滚动量测问题。
 */
@Composable
fun MonthCalendar(
    sets: List<DailySet>,
    answers: Map<String, AnswerEntity>,
    onSelect: (String) -> Unit,
) {
    val setsByDate = remember(sets) { sets.associateBy { it.setDate } }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now()

    // 星期头按系统语言环境的首日排序（如中文周一、美国周日）。
    val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val weekdayOrder = (0..6).map { firstDayOfWeek.plus(it.toLong()) }

    val monthTitle = remember(visibleMonth) {
        visibleMonth.format(DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA))
    }

    // 当月的日历格子：null 为空白格（补齐到整周）。
    val cells: List<LocalDate?> = remember(visibleMonth) {
        val firstOfMonth = visibleMonth.atDay(1)
        val leadingBlanks =
            (firstOfMonth.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        buildList {
            repeat(leadingBlanks) { add(null) }
            for (day in 1..visibleMonth.lengthOfMonth()) add(visibleMonth.atDay(day))
            while (size % 7 != 0) add(null)
        }
    }
    val weekRows = cells.size / 7

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 月份切换
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) {
                    Icon(
                        Icons.Filled.ChevronLeft,
                        contentDescription = "上月",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) {
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = "下月",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (visibleMonth != YearMonth.now()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(onClick = { visibleMonth = YearMonth.now() }) {
                        Text("回到本月", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            // 星期头
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayOrder.forEach { day ->
                    Text(
                        text = day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            // 日期格
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier
                    .fillMaxWidth()
                    .height((weekRows * 48).dp),
                userScrollEnabled = false,
            ) {
                items(cells) { date ->
                    if (date == null) {
                        Box(modifier = Modifier.height(48.dp))
                    } else {
                        val key = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                        val set = setsByDate[key]
                        DayCell(
                            date = date,
                            set = set,
                            answered = set?.questions?.count { answers[it.id] != null } ?: 0,
                            isToday = date == today,
                            onSelect = onSelect,
                        )
                    }
                }
            }
            // 图例
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LegendDot(IosGreen)
                Text(
                    text = "做完了",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LegendDot(IosOrange)
                Text(
                    text = "做了一部分",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "点某天看那天的题目",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private enum class DayStatus { NONE, PARTIAL, COMPLETE }

@Composable
private fun DayCell(
    date: LocalDate,
    set: DailySet?,
    answered: Int,
    isToday: Boolean,
    onSelect: (String) -> Unit,
) {
    val status = when {
        set == null || answered == 0 -> DayStatus.NONE
        answered < set.questions.size -> DayStatus.PARTIAL
        else -> DayStatus.COMPLETE
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(enabled = set != null) { set?.let { onSelect(it.setDate) } },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(
                    if (isToday) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    } else {
                        Color.Transparent
                    },
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${date.dayOfMonth}",
                style = MaterialTheme.typography.bodyLarge,
                color = if (set == null) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(
                    when (status) {
                        DayStatus.COMPLETE -> IosGreen
                        DayStatus.PARTIAL -> IosOrange
                        DayStatus.NONE -> Color.Transparent
                    },
                    CircleShape,
                ),
        )
    }
}

@Composable
private fun LegendDot(color: Color) {
    Box(
        modifier = Modifier
            .size(6.dp)
            .background(color, CircleShape),
    )
}
