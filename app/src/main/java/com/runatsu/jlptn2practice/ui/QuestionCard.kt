package com.runatsu.jlptn2practice.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.runatsu.jlptn2practice.data.AnswerEntity
import com.runatsu.jlptn2practice.data.Question
import com.runatsu.jlptn2practice.data.TextMark
import com.runatsu.jlptn2practice.ui.theme.GlassCard
import com.runatsu.jlptn2practice.ui.theme.IosGreen
import com.runatsu.jlptn2practice.ui.theme.IosRed
import com.runatsu.jlptn2practice.ui.theme.KleeOneRegular
import com.runatsu.jlptn2practice.ui.theme.glassBorder
import com.runatsu.jlptn2practice.ui.theme.glassSurfaceColor
import com.runatsu.jlptn2practice.ui.theme.glassSurfaceVariantColor

/**
 * 一道题的完整卡片：标题、文章（灰框）、题干（可标记）、4 个选项、反馈与解析。
 * 与 iOS QuestionCardView 同一布局：练习模式可作答、可标记；回顾模式只读（标记照常显示）。
 * 文章框直接整段铺开，不做容器内滑动（iOS 1.0.2 的修法），外层滚动负责滚动。
 */
@Composable
fun QuestionCard(
    question: Question,
    index: Int, // 本套内第几题（1-based）
    total: Int,
    answer: AnswerEntity?,
    stemMarks: List<TextMark>,
    passageMarks: List<TextMark>,
    interactive: Boolean = true,
    onAnswer: ((Int) -> Unit)? = null,
    onMarksChanged: (String, List<TextMark>) -> Unit = { _, _ -> },
    onOpenMoji: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val category = question.category
    // 玻璃卡片：半透明表面 + 细边框（卡片随内容滚动，背后无内容可模糊，不用 Haze）。
    GlassCard(
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // MARK: - 标题
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "第 $index 题",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = " ${category.chineseName}（${category.japaneseName}）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "$index / $total",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // MARK: - 导入语
            if (!question.instruction.isNullOrEmpty()) {
                Text(
                    text = question.instruction,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // MARK: - 文章（灰框，可标记，直接铺开）
            if (!question.passage.isNullOrEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = glassSurfaceVariantColor(),
                    border = glassBorder(),
                ) {
                    MarkableText(
                        text = question.passage,
                        marks = passageMarks,
                        interactive = interactive,
                        bold = false,
                        onMarksChanged = { marks -> onMarksChanged("passage", marks) },
                        onOpenMoji = onOpenMoji,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // MARK: - 题干（粗体，可标记）
            if (question.displayStem.isNotEmpty()) {
                MarkableText(
                    text = question.displayStem,
                    marks = stemMarks,
                    interactive = interactive,
                    bold = true,
                    onMarksChanged = { marks -> onMarksChanged("stem", marks) },
                    onOpenMoji = onOpenMoji,
                )
            }

            // MARK: - 选项
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                question.options.forEachIndexed { offset, option ->
                    OptionRow(
                        index = offset,
                        text = option,
                        answer = answer,
                        isCorrectOption = offset == question.correctIndex,
                        enabled = answer == null && interactive,
                        onClick = { onAnswer?.invoke(offset) },
                    )
                }
            }

            // MARK: - 反馈与解析
            if (answer != null) {
                val correct = answer.isCorrect
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (correct) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                        contentDescription = null,
                        tint = if (correct) IosGreen else IosRed,
                    )
                    Text(
                        text = if (correct) {
                            "○ 答对了"
                        } else {
                            "× 答错了，正确答案是第 ${question.correctIndex + 1} 项"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (correct) IosGreen else IosRed,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
                // 解析：真题 explanation 全部为空时不显示解析区
                // （与 iOS QuestionCardView 一致；每日题解析非空，不受影响）。
                if (question.explanation.isNotBlank()) {
                    Column {
                        Text(
                            text = "解析",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = question.explanation,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // MARK: - 提示
            Text(
                text = if (interactive) {
                    "长按选中文字可以加黄色高亮或红色划线，也可以在 Moji辞書中打开选中的词；点一下已标记的文字可以改样式或取消。"
                } else {
                    "黄色高亮与红色划线为你的标记。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun OptionRow(
    index: Int,
    text: String,
    answer: AnswerEntity?,
    isCorrectOption: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val isAnswered = answer != null
    val isSelected = answer?.selectedIndex == index

    val background: Color = when {
        !isAnswered -> glassSurfaceColor()
        isCorrectOption -> IosGreen.copy(alpha = 0.15f)
        isSelected -> IosRed.copy(alpha = 0.12f)
        else -> glassSurfaceColor()
    }
    val border: Color = when {
        !isAnswered -> MaterialTheme.colorScheme.outline
        isCorrectOption -> IosGreen
        isSelected -> IosRed
        else -> MaterialTheme.colorScheme.outline
    }
    val circleBackground: Color = when {
        isAnswered && isCorrectOption -> IosGreen
        isAnswered && isSelected -> IosRed
        else -> glassSurfaceVariantColor()
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = background,
        border = BorderStroke(1.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(circleBackground, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isAnswered && (isCorrectOption || isSelected)) {
                        Color.White
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
            // 日文选项用 Klee One 教科书体（Regular）。
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = KleeOneRegular,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            )
            if (isAnswered && isCorrectOption) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = IosGreen,
                )
            } else if (isAnswered && isSelected) {
                Icon(
                    imageVector = Icons.Filled.Cancel,
                    contentDescription = null,
                    tint = IosRed,
                )
            }
        }
    }
}
