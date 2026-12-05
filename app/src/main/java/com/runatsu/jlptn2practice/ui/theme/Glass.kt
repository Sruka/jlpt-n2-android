package com.runatsu.jlptn2practice.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.materials.CupertinoMaterials
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi

/**
 * 液态玻璃（Liquid Glass）视觉层：与 iOS 版统一。
 *
 * iOS 用 iOS 26 的 Liquid Glass（半透明磨砂 + 背后实时模糊 + 圆角 + 细边框）。
 * 安卓没有原生 Liquid Glass，用 Haze 1.5.2 实现同样的效果（Telegram 安卓版
 * 也是这个路子：半透明表面 + 背后模糊）。
 *
 * 两类表面，分开处理：
 * - 真正浮在滚动内容之上的表面（底部导航栏、练习页底栏）：用 Haze 做背后模糊
 *  （hazeSource 标在滚动内容上，hazeEffect 标在浮动的栏上），配
 *   CupertinoMaterials（取自苹果 iOS 18 Figma 的值，最贴近 iOS）。
 * - 卡片与顶栏：背后没有滚动内容可模糊（卡片随内容一起滚、顶栏在 Scaffold 里
 *   不与内容重叠），Haze 模糊不到东西还白白耗性能；所以只做半透明表面 +
 *   细边框的玻璃质感——这正是 iOS 玻璃在纯色背景上的样子。
 *
 * 颜色一律从 MaterialTheme.colorScheme 取、不写死白/黑，所以浅色/深色模式
 * （含 Android 12+ 动态取色）都自动适配；文字仍用 onSurface，清晰度不受影响。
 */

// MARK: - 尺寸

/**
 * 底部导航栏占用的底部空间：导航栏本身 80dp + 底部悬浮边距 12dp + 8dp 余量。
 * 各页滚动内容的底部 padding 用这个值，避免最后一项被悬浮导航栏盖住。
 */
val BottomNavClearance: Dp = 100.dp

/**
 * 练习页题目滚动区的底部留白：底部导航栏（100dp）+ 练习底栏（约 64dp）+ 12dp 间隙。
 * 练习底栏本身用 BottomNavClearance 垫在导航栏上方。
 */
val PracticeScrollClearance: Dp = 176.dp

/** 玻璃卡片圆角（与 iOS 卡片一致）。 */
val GlassCardCorner: Dp = 16.dp

/** 练习页底栏圆角（与 iOS PracticeView 的 glassEffect 圆角一致）。 */
val GlassBarCorner: Dp = 20.dp

/**
 * 底部导航栏（悬浮药丸）圆角：真胶囊，半径 = 栏高的一半。
 * M3 NavigationBar 默认高 80dp，所以是 40.dp，与 iOS 26 的 Liquid Glass
 * 悬浮 TabBar（胶囊）一致。之前 28.dp 不是真胶囊。
 */
val GlassNavBarCorner: Dp = 40.dp

// MARK: - 颜色（半透明表面 + 细边框）

/** 玻璃表面：surface 加 72% 不透明度，透出背后底色。 */
@Composable
fun glassSurfaceColor(): Color =
    MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)

/** 玻璃内框（文章框、选项圆圈）：surfaceVariant 加 60% 不透明度。 */
@Composable
fun glassSurfaceVariantColor(): Color =
    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.60f)

/** 玻璃边缘细线：前景色 10% 透明度，浅色下是深色细线、深色下是白色细线。 */
@Composable
fun glassBorderColor(): Color =
    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)

/** 玻璃边框（1dp 细线）。 */
@Composable
fun glassBorder(): BorderStroke = BorderStroke(1.dp, glassBorderColor())

// MARK: - Haze 模糊样式（浮在内容之上的栏用）

/**
 * 底部导航栏样式：Cupertino ultraThin（最透，iOS TabBar 的质感），
 * 模糊半径 24dp（预设自带），深浅色自动适配。
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun glassNavBarStyle(): HazeStyle = CupertinoMaterials.ultraThin()

/**
 * 练习页底栏样式：Cupertino thin（比 ultraThin 稍不透，按钮文字更易读）。
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun glassBarStyle(): HazeStyle = CupertinoMaterials.thin()

// MARK: - 顶栏颜色（半透明，不做模糊——见文件头说明）

/** LargeTopAppBar 用玻璃表面色（滚动时也一样，保持玻璃质感）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassLargeTopAppBarColors(): TopAppBarColors =
    TopAppBarDefaults.largeTopAppBarColors(
        containerColor = glassSurfaceColor(),
        scrolledContainerColor = glassSurfaceColor(),
    )

/** CenterAlignedTopAppBar 用玻璃表面色。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassCenterTopAppBarColors(): TopAppBarColors =
    TopAppBarDefaults.centerAlignedTopAppBarColors(
        containerColor = glassSurfaceColor(),
        scrolledContainerColor = glassSurfaceColor(),
    )

// MARK: - 玻璃卡片

/**
 * 玻璃卡片：半透明表面 + 1dp 细边框 + 16dp 圆角。
 * 直接替代原来 `Surface(shape = 16.dp, color = colorScheme.surface)` 的卡片，
 * 里面的 Column/Row 原样保留。
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(GlassCardCorner),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = glassSurfaceColor(),
        border = glassBorder(),
        content = content,
    )
}
