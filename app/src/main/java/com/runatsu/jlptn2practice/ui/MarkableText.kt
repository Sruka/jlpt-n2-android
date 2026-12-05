package com.runatsu.jlptn2practice.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.Selection
import android.text.Spannable
import android.text.SpannableString
import android.text.style.BackgroundColorSpan
import android.util.AttributeSet
import android.util.TypedValue
import android.view.ActionMode
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.runatsu.jlptn2practice.R
import com.runatsu.jlptn2practice.data.MarkKind
import com.runatsu.jlptn2practice.data.TextMark
import com.runatsu.jlptn2practice.ui.theme.highlightColor
import android.view.GestureDetector
import kotlin.math.max

/**
 * 可标记文本（Compose 包装）：AndroidView 包一个原生 TextView。
 *
 * 与 iOS MarkableTextView 同一行为：
 * - 长按选词/选句（原生选词手柄），弹出浮动工具栏：高亮 / 划线 / Moji辞書 / ✕；
 * - 长按已标记的文字：按 iOS 1.0.2 的规则——选区完全落在单个标记内时给
 *   “改成划线/改成高亮 + 取消标记”，选区横跨多个标记或只盖住一部分时给“取消标记”；
 * - 点一下已标记的文字（光标，无选区）：同样弹出改样式 / 取消；
 * - 系统复制/粘贴菜单一律屏蔽；
 * - 标记按 UTF-16 字符偏移保存，同种重叠合并，高亮（黄底）与划线（红线）可叠加。
 *
 * Android 与 iOS 的实现差异：
 * - 选词工具栏用系统浮动 ActionMode（customSelectionActionModeCallback），
 *   不用自绘浮动条；点按标记的工具栏用 PopupWindow；
 * - Android 的 UnderlineSpan 画出的线与文字同色，画不出红线，所以红线不在
 *   span 里画，改在 TextView.onDraw 里按 Layout 的行信息逐行画（可正确换行）；
 * - 选词手势是长按（iOS 是双击选词）；提示文案已相应改成“长按”。
 */
@Composable
fun MarkableText(
    text: String,
    marks: List<TextMark>,
    interactive: Boolean,
    bold: Boolean,
    onMarksChanged: (List<TextMark>) -> Unit,
    onOpenMoji: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    // 弹出工具栏的底色/分隔线直接取当前（动态）配色的 surface/outline，
    // 系统切深色时自动跟着变，不写死浅色白底/深色灰底。
    val surfaceColor = MaterialTheme.colorScheme.surface.toArgb()
    val outlineColor = MaterialTheme.colorScheme.outline.toArgb()
    val isNight = isSystemInDarkTheme()
    AndroidView(
        factory = { ctx -> MarkableTextView(ctx) },
        update = { view ->
            view.setContent(
                text = text,
                marks = marks,
                interactive = interactive,
                bold = bold,
                textColor = textColor,
                surfaceColor = surfaceColor,
                outlineColor = outlineColor,
                isNight = isNight,
                onMarksChanged = onMarksChanged,
                onOpenMoji = onOpenMoji,
            )
        },
        modifier = modifier.fillMaxWidth(),
    )
}

class MarkableTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : TextView(context, attrs) {

    private var onMarksChanged: ((List<TextMark>) -> Unit)? = null
    private var onOpenMoji: ((String) -> Unit)? = null

    private var interactive: Boolean = true
    private var isNight: Boolean = false
    private var surfaceColor: Int = Color.WHITE
    private var outlineColor: Int = 0xFFC6C6C8.toInt()

    private var currentText: String = ""
    private var currentMarks: List<TextMark> = emptyList()
    private var lastSignature: String = ""

    /** 渲染用红色划线的范围（display 偏移，[start, end)）。 */
    private var underlineRanges: List<Pair<Int, Int>> = emptyList()

    private var actionMode: ActionMode? = null
    private var markPopup: PopupWindow? = null

    /** 本次选择菜单对应的标记（重建菜单时快照，供点菜单项时使用）。 */
    private var pendingMenuTargets: List<TextMark> = emptyList()
    private var pendingMenuSingle: TextMark? = null

    private val underlinePaint = Paint().apply {
        color = Color.rgb(255, 59, 48) // iOS systemRed
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * resources.displayMetrics.density
        isAntiAlias = true
    }

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                handleTap(e)
                return false
            }
        },
    )

    // 选词工具栏回调：必须在 init 之前声明，init 里 customSelectionActionModeCallback
    // 引用它（Kotlin 不允许 init 块引用之后才声明的属性）。
    private val selectionCallback = object : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            actionMode = mode
            rebuildSelectionMenu(menu)
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
            menu.clear()
            rebuildSelectionMenu(menu)
            return true
        }

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            return handleSelectionMenuItem(item.itemId, mode)
        }

        override fun onDestroyActionMode(mode: ActionMode) {
            if (actionMode == mode) actionMode = null
        }
    }

    init {
        setTextIsSelectable(true)
        isFocusableInTouchMode = true
        includeFontPadding = false
        setPadding(0, 0, 0, 0)
        isVerticalScrollBarEnabled = false
        customSelectionActionModeCallback = selectionCallback
        // 屏蔽插入点（光标）菜单：点一下只处理标记，不弹系统菜单。
        customInsertionActionModeCallback = object : ActionMode.Callback {
            override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean = false
            override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean = false
            override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean = false
            override fun onDestroyActionMode(mode: ActionMode?) {}
        }
    }

    // MARK: - 内容应用

    fun setContent(
        text: String,
        marks: List<TextMark>,
        interactive: Boolean,
        bold: Boolean,
        textColor: Int,
        surfaceColor: Int,
        outlineColor: Int,
        isNight: Boolean,
        onMarksChanged: (List<TextMark>) -> Unit,
        onOpenMoji: (String) -> Unit,
    ) {
        this.surfaceColor = surfaceColor
        this.outlineColor = outlineColor
        this.onMarksChanged = onMarksChanged
        this.onOpenMoji = onOpenMoji
        this.interactive = interactive
        this.isNight = isNight
        setTextIsSelectable(interactive)

        // 日文用 Klee One 教科书体：题干 SemiBold，其余 Regular。
        // 中文界面文字不在这里渲染（那是 Compose Text，走系统字体）。
        typeface = kleeTypeface(context, bold)
            ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        setTextColor(textColor)

        val signature = listOf(
            text,
            marks.joinToString(",") { "${it.start}-${it.end}-${it.kind.raw}" },
            bold.toString(),
            textColor.toString(),
            isNight.toString(),
        ).joinToString("|")
        if (signature == lastSignature) return
        lastSignature = signature
        currentText = text
        currentMarks = marks
        applyCurrentAttributes()
    }

    private fun applyCurrentAttributes() {
        val selStart = selectionStart
        val selEnd = selectionEnd
        val resolved = TextMark.resolved(currentMarks, currentText)
        underlineRanges = resolved
            .filter { it.second.kind == MarkKind.UNDERLINE }
            .map { it.second.start to it.second.end }
        val spannable = SpannableString(currentText)
        val hlColor = highlightColor(isNight)
        for ((_, display) in resolved) {
            if (display.kind == MarkKind.HIGHLIGHT) {
                spannable.setSpan(
                    BackgroundColorSpan(hlColor),
                    display.start,
                    display.end,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
        }
        setText(spannable)
        if (selStart >= 0 && selEnd >= selStart && selEnd <= currentText.length) {
            (text as? Spannable)?.let { Selection.setSelection(it, selStart, selEnd) }
        }
        invalidate()
    }

    // MARK: - 红色划线（onDraw 里按行画，可正确换行）

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val layout = layout ?: return
        if (underlineRanges.isEmpty() || currentText.isEmpty()) return
        val density = resources.displayMetrics.density
        val yOffset = 2f * density
        val xBase = totalPaddingLeft.toFloat()
        val yBase = totalPaddingTop.toFloat()
        for ((start, end) in underlineRanges) {
            val s = start.coerceIn(0, currentText.length)
            val e = end.coerceIn(0, currentText.length)
            if (s >= e) continue
            val firstLine = layout.getLineForOffset(s)
            val lastLine = layout.getLineForOffset(e - 1)
            for (line in firstLine..lastLine) {
                val x0 = if (line == firstLine) {
                    layout.getPrimaryHorizontal(s)
                } else {
                    layout.getLineLeft(line)
                }
                val x1 = if (e >= layout.getLineEnd(line)) {
                    layout.getLineRight(line)
                } else {
                    layout.getPrimaryHorizontal(e)
                }
                val y = layout.getLineBaseline(line) + yOffset
                canvas.drawLine(xBase + x0, yBase + y, xBase + x1, yBase + y, underlinePaint)
            }
        }
    }

    // MARK: - 触摸与选区

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        if (selStart >= 0 && selEnd > selStart) {
            // 出现选区时关掉点按弹出的标记工具栏，并刷新选择菜单。
            dismissMarkPopup()
            actionMode?.invalidate()
        }
    }

    override fun onDetachedFromWindow() {
        dismissMarkPopup()
        super.onDetachedFromWindow()
    }

    /** 点一下：落在已有标记上就弹出改样式 / 取消。 */
    private fun handleTap(e: MotionEvent) {
        if (!interactive) return
        val offset = getOffsetForPosition(e.x, e.y)
        if (offset < 0 || offset > currentText.length) return
        val pair = TextMark.resolved(currentMarks, currentText)
            .firstOrNull { offset >= it.second.start && offset < it.second.end }
            ?: return
        showMarkPopup(pair.first, e.x, e.y)
    }

    // MARK: - 选词工具栏（系统浮动 ActionMode）

    /**
     * 选择菜单内容，与 iOS 1.0.2 的 showSelectionToolbar 完全相同的规则：
     * - 选区没碰到标记：高亮 / 划线 / Moji辞書；
     * - 选区完全落在单个标记内：改成划线（或改成高亮）/ 取消标记 / Moji辞書；
     * - 选区横跨多个标记或只盖住一部分：取消标记（删掉所有相交的标记）/ Moji辞書。
     */
    private fun rebuildSelectionMenu(menu: Menu) {
        val selStart = selectionStart
        val selEnd = selectionEnd
        if (selStart < 0 || selEnd <= selStart) return
        val overlapped = TextMark.resolved(currentMarks, currentText).filter {
            it.second.start < selEnd && it.second.end > selStart
        }
        pendingMenuTargets = overlapped.map { it.first }
        pendingMenuSingle = null
        if (overlapped.isEmpty()) {
            menu.add(0, MENU_HIGHLIGHT, 0, "高亮")
            menu.add(0, MENU_UNDERLINE, 0, "划线")
            menu.add(0, MENU_MOJI, 0, "Moji辞書")
            return
        }
        if (overlapped.size == 1) {
            val pair = overlapped[0]
            if (selStart >= pair.second.start && selEnd <= pair.second.end) {
                pendingMenuSingle = pair.first
                val toggleTitle =
                    if (pair.first.kind == MarkKind.HIGHLIGHT) "改成划线" else "改成高亮"
                menu.add(0, MENU_TOGGLE, 0, toggleTitle)
                menu.add(0, MENU_CANCEL, 0, "取消标记")
                menu.add(0, MENU_MOJI, 0, "Moji辞書")
                return
            }
        }
        menu.add(0, MENU_CANCEL, 0, "取消标记")
        menu.add(0, MENU_MOJI, 0, "Moji辞書")
    }

    private fun handleSelectionMenuItem(itemId: Int, mode: ActionMode): Boolean {
        val selStart = selectionStart
        val selEnd = selectionEnd
        when (itemId) {
            MENU_HIGHLIGHT -> {
                if (selEnd > selStart) applyMark(MarkKind.HIGHLIGHT, selStart, selEnd)
                finishSelectionMode(mode, selEnd)
                return true
            }
            MENU_UNDERLINE -> {
                if (selEnd > selStart) applyMark(MarkKind.UNDERLINE, selStart, selEnd)
                finishSelectionMode(mode, selEnd)
                return true
            }
            MENU_TOGGLE -> {
                pendingMenuSingle?.let { toggleMarkKind(it) }
                finishSelectionMode(mode, selEnd)
                return true
            }
            MENU_CANCEL -> {
                if (pendingMenuTargets.isNotEmpty()) removeMarks(pendingMenuTargets)
                finishSelectionMode(mode, selEnd)
                return true
            }
            MENU_MOJI -> {
                if (selEnd > selStart) {
                    val word = currentText.substring(selStart, selEnd).trim()
                    if (word.isNotEmpty()) onOpenMoji?.invoke(word)
                }
                finishSelectionMode(mode, selEnd)
                return true
            }
        }
        return false
    }

    /** 收起选区并交出焦点（与 iOS dismissToolbarAndSelection 一致）。 */
    private fun finishSelectionMode(mode: ActionMode, caret: Int) {
        mode.finish()
        if (caret in 0..currentText.length) {
            (text as? Spannable)?.let { Selection.setSelection(it, caret, caret) }
        }
        clearFocus()
    }

    // MARK: - 点按标记的浮动工具栏（PopupWindow）

    private fun showMarkPopup(mark: TextMark, tapX: Float, tapY: Float) {
        dismissMarkPopup()
        val toggleTitle = if (mark.kind == MarkKind.HIGHLIGHT) "改成划线" else "改成高亮"
        val content = buildToolbarView(
            listOf(
                toggleTitle to { toggleMarkKind(mark); dismissMarkPopup() },
                "取消标记" to { removeMark(mark); dismissMarkPopup() },
                "✕" to { dismissMarkPopup() },
            ),
        )
        val density = resources.displayMetrics.density
        content.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val w = content.measuredWidth
        val h = content.measuredHeight
        val margin = (8 * density).toInt()
        val gap = (8 * density).toInt()
        // 横向：以点按位置为中心，夹在视图内。
        var xOff = (tapX - w / 2).toInt()
        xOff = xOff.coerceIn(margin, max(margin, width - w - margin))
        // 纵向：优先放在点按位置上方；上方空间不足放下方。
        val popupTop = if (tapY - h - gap >= 0) (tapY - h - gap).toInt() else (tapY + gap).toInt()
        // showAsDropDown 的 yOff 以锚点（本视图）底部为基准。
        val yOff = popupTop - height
        val popup = PopupWindow(content, w, h, true)
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.isOutsideTouchable = true
        popup.elevation = 8 * density
        popup.setOnDismissListener { if (markPopup == popup) markPopup = null }
        popup.showAsDropDown(this, xOff, yOff, Gravity.START)
        markPopup = popup
    }

    private fun dismissMarkPopup() {
        markPopup?.dismiss()
        markPopup = null
    }

    private fun buildToolbarView(buttons: List<Pair<String, () -> Unit>>): View {
        val density = resources.displayMetrics.density
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 12 * density
                // 底色/描边直接用当前（动态）配色的 surface/outline，
                // 系统切深色时自动跟着变，不写死浅色白底/深色灰底。
                setColor(surfaceColor)
                setStroke(
                    max(1, (0.5f * density).toInt()),
                    outlineColor,
                )
            }
            val hp = (4 * density).toInt()
            val vp = (2 * density).toInt()
            setPadding(hp, vp, hp, vp)
        }
        buttons.forEachIndexed { index, (title, action) ->
            if (index > 0) {
                val divider = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        max(1, (0.5f * density).toInt()),
                        (24 * density).toInt(),
                    ).apply {
                        val m = (2 * density).toInt()
                        setMargins(m, 0, m, 0)
                    }
                    setBackgroundColor(outlineColor)
                }
                row.addView(divider)
            }
            val tv = TextView(context).apply {
                text = title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTypeface(Typeface.DEFAULT_BOLD)
                setTextColor(if (isNight) Color.rgb(10, 132, 255) else Color.rgb(0, 122, 255))
                gravity = Gravity.CENTER
                val hp = (10 * density).toInt()
                val vp = (8 * density).toInt()
                setPadding(hp, vp, hp, vp)
                setOnClickListener { action() }
            }
            row.addView(tv)
        }
        return row
    }

    // MARK: - 标记操作

    private fun applyMark(kind: MarkKind, start: Int, end: Int) {
        val selectedText = currentText.substring(start, end)
        val newMark = TextMark(start, end, kind, selectedText)
        updateMarks(TextMark.merging(newMark, currentMarks))
    }

    private fun toggleMarkKind(mark: TextMark) {
        val others = currentMarks.filter { it != mark }
        val changed = TextMark(
            start = mark.start,
            end = mark.end,
            kind = if (mark.kind == MarkKind.HIGHLIGHT) MarkKind.UNDERLINE else MarkKind.HIGHLIGHT,
            selectedText = mark.selectedText,
        )
        updateMarks(TextMark.merging(changed, others))
    }

    private fun removeMark(mark: TextMark) {
        updateMarks(currentMarks.filter { it != mark })
    }

    private fun removeMarks(marks: List<TextMark>) {
        updateMarks(currentMarks.filter { it !in marks })
    }

    private fun updateMarks(newMarks: List<TextMark>) {
        currentMarks = newMarks
        lastSignature = "" // 强制重新渲染
        onMarksChanged?.invoke(newMarks)
        applyCurrentAttributes()
    }

    companion object {
        private const val MENU_HIGHLIGHT = 1
        private const val MENU_UNDERLINE = 2
        private const val MENU_MOJI = 3
        private const val MENU_TOGGLE = 4
        private const val MENU_CANCEL = 5

        private var regularTypeface: Typeface? = null
        private var semiBoldTypeface: Typeface? = null

        /** Klee One 教科书体（只加载一次）。拿不到时回退系统粗体/常规。 */
        fun kleeTypeface(context: Context, bold: Boolean): Typeface? {
            return try {
                if (bold) {
                    if (semiBoldTypeface == null) {
                        semiBoldTypeface =
                            ResourcesCompat.getFont(context, R.font.klee_one_semibold)
                    }
                    semiBoldTypeface
                } else {
                    if (regularTypeface == null) {
                        regularTypeface =
                            ResourcesCompat.getFont(context, R.font.klee_one_regular)
                    }
                    regularTypeface
                }
            } catch (e: Exception) {
                null
            }
        }
    }
}
