package dev.codex.ui.ui.canvas

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 结构化的绘制原语：所有视觉元素都走 Canvas 描边，不用 Material 的 border/Divider。
 *
 * 只画三样东西：矩形框（frame）、单边线（rule*）、网格（grid）。
 * 线宽固定 1px，颜色由 Tokens.Line / LineStrong 给。
 */

/** 矩形描边（不填充）。代替 Modifier.border。 */
fun Modifier.frame(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    val w = width.toPx()
    drawRect(
        color = color,
        size = Size(size.width - w, size.height - w),
        topLeft = Offset(w / 2f, w / 2f),
        style = Stroke(width = w),
    )
}

/** 填充 + 描边，一次绘制（卡片、气泡、chip）。 */
fun Modifier.panel(bg: Color, line: Color, width: Dp = 1.dp): Modifier = drawBehind {
    drawRect(color = bg)
    val w = width.toPx()
    drawRect(
        color = line,
        size = Size(size.width - w, size.height - w),
        topLeft = Offset(w / 2f, w / 2f),
        style = Stroke(width = w),
    )
}

/** 底部单线。 */
fun Modifier.ruleBottom(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    val w = width.toPx()
    val y = size.height - w / 2f
    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = w)
}

/** 顶部单线。 */
fun Modifier.ruleTop(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    val w = width.toPx()
    drawLine(color, Offset(0f, w / 2f), Offset(size.width, w / 2f), strokeWidth = w)
}

/** 左侧竖线（引用、用户消息标记）。 */
fun Modifier.ruleStart(color: Color, width: Dp, inset: Dp = 0.dp): Modifier = drawBehind {
    val w = width.toPx()
    val i = inset.toPx()
    drawLine(
        color,
        Offset(w / 2f, i),
        Offset(w / 2f, size.height - i),
        strokeWidth = w,
    )
}

/** 水平分隔线（代替 HorizontalDivider）。 */
fun Modifier.divider(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    val w = width.toPx()
    drawLine(color, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = w)
}

/** 4dp 方格网（空态/背景用，可选）。 */
fun Modifier.grid(color: Color, step: Dp = 16.dp, width: Dp = 1.dp): Modifier = drawBehind {
    val s = step.toPx()
    val w = width.toPx()
    var x = 0f
    while (x <= size.width) {
        drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = w)
        x += s
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = w)
        y += s
    }
}

/** 分隔线组件（Canvas 绘制），代替 Material 的 HorizontalDivider。 */
@Composable
fun Rule(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF222222),
    thickness: Dp = 1.dp,
) {
    Box(modifier.fillMaxWidth().height(thickness).divider(color, thickness))
}

/** 右侧单线（.sidebar{border-right:1px solid var(--app-border)}）。 */
fun Modifier.ruleEnd(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    val w = width.toPx()
    val x = size.width - w / 2f
    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = w)
}
