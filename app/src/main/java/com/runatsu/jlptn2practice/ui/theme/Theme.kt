package com.runatsu.jlptn2practice.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.runatsu.jlptn2practice.R

/**
 * 日文字体：Klee One（Google Fonts，OFL 协议，教科书体）。
 * 所有日文内容（文章 passage、题干 stem、4 个选项 option）都用该字体——
 * 题干用 SemiBold，其余用 Regular；中文界面文字（标题、按钮、解析、说明等）
 * 保持系统字体。字体文件在 res/font/（约 17 MB，两档字重）。
 */
val KleeOneRegular = FontFamily(Font(R.font.klee_one_regular))
val KleeOneSemiBold = FontFamily(Font(R.font.klee_one_semibold))

// iOS 系统语义色（反馈、强调色等，不随壁纸变）。
val IosGreen = Color(0xFF34C759)
val IosRed = Color(0xFFFF3B30)
val IosOrange = Color(0xFFFF9500)

/**
 * 按钮圆角：与 iOS .bordered / .borderedProminent 按钮一致（12dp）。
 * M3 的 Button/OutlinedButton 默认是全圆角胶囊（CornerFull），和 iOS 不一样，
 * 所以各页的按钮要显式传 shape = RoundedCornerShape(ButtonCorner)。
 */
val ButtonCorner: Dp = 12.dp

/**
 * 弹窗/菜单圆角：与 iOS 系统弹窗（UIAlertController 约 12-13）一致。
 * M3 的 AlertDialog 默认 28dp、DropdownMenu 默认 4dp，都和 iOS 不一样，
 * 所以要显式传 shape = RoundedCornerShape(DialogCorner)。
 */
val DialogCorner: Dp = 12.dp

/**
 * 高亮底色：iOS systemYellow（#FFCC00）加透明度。
 * 浅色与深色都是 35%——与 iOS 1.0.3 完全一致（iOS 把深色从 45% 降到
 * 35%，保证深色下白色文字可读）。
 */
fun highlightColor(isNight: Boolean): Int =
    Color(0x59FFCC00).toArgb()

// 兜底配色（Android 12 以下没有动态取色时用）：与 iOS 系统色对应。
private val LightColors = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    background = Color(0xFFF2F2F7), // systemGroupedBackground
    onBackground = Color.Black,
    surface = Color.White, // secondarySystemGroupedBackground（卡片底）
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF2F2F7), // systemGray6（文章框底）
    onSurfaceVariant = Color(0xFF6B6B70), // secondary label
    outline = Color(0xFFC6C6C8), // separator
    error = IosRed,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF0A84FF), // 深色下用更亮的强调色
    onPrimary = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF1C1C1E),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1C1C1E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    outline = Color(0xFF38383A),
    error = Color(0xFFFF453A),
)

/**
 * 深色模式跟随系统，无手动切换开关。
 * Android 12+ 用 Material 3 动态配色（按壁纸取色，系统切深色时自动变深色）；
 * Android 12 以下用上面与 iOS 对应的固定浅/深两套配色兜底。
 * 界面一律用 MaterialTheme.colorScheme 里的颜色，不写死浅色背景/黑色文字。
 */
@Composable
fun JLPTN2Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
