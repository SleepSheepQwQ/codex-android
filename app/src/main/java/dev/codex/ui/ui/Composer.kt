package dev.codex.ui.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.ModelInfo
import dev.codex.ui.ui.canvas.panel

/*
 * 底部输入区 —— 视觉逐值对齐 cwx/public/style.css（移动端 max-width:720px）：
 *   .composer-dock / .composer / .composer textarea / .composer-footer
 *   .utility-button / .select-button / .send-button / .composer-caption
 *
 * 性能约束：
 *  - 零动画：不使用任何动画 API、过渡容器或无限循环效果；
 *  - 无渐变 Brush、无 Material Surface，容器用 drawBehind 的 panel() 单次绘制；
 *  - 箭头/方块/加号/小三角全部用 Canvas 现画，不引图标资源。
 */

/** .composer-caption{color:#626262} —— CSS 硬编码色，不经令牌。 */
private val CaptionColor = Color(0xFF626262)

/** .send-button{background:#ececec;color:#171717}。 */
private val SendIcon = Color(0xFF171717)

/** .composer{border-radius:18px}。 */
private val ComposerShape = RoundedCornerShape(Tokens.RadiusComposer)

/** .utility-button / .select-button{border-radius:8px}。 */
private val ButtonShape = RoundedCornerShape(Tokens.RadiusButton)

/** .send-button{border-radius:9px}。 */
private val SendShape = RoundedCornerShape(9.dp)

/**
 * 输入区 dock：[composer 容器（输入框 + footer）] + caption。
 *
 * @param value 输入文本
 * @param onValueChange 文本变更
 * @param busy 正在生成（true 时右侧按钮变为停止）
 * @param onSend 发送
 * @param onStop 中断当前回合
 * @param onAttach 附件/工具入口
 */
@Composable
fun ChatComposer(
    value: String,
    onValueChange: (String) -> Unit,
    busy: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttach: () -> Unit = {},
) {
    // 空文本且不在运行时，发送键视觉变暗且不可点（避免空消息）。
    val canSend = busy || value.isNotBlank()

    // .composer-dock @media(max-width:720px):
    //   padding:8px max(8px,env(safe-area-inset-*)); border-top:0（后才覆盖）; background:var(--bg)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .background(Tokens.Bg)
            .padding(8.dp),
    ) {
        // .composer{border:1px solid var(--app-border-default);border-radius:18px;background:#242424}
        // 填色走 Draw.kt 的 panel()；1dp 圆角描边另用 border()：panel() 的直角描边在 radius 18dp
        // 下会被 clip 啃掉四个圆角，只在直边留线。
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ComposerShape)
                .panel(Tokens.Surface, Color.Transparent, Tokens.Stroke)
                .border(Tokens.Stroke, Tokens.BorderStrong, ComposerShape),
        ) {
            ComposerField(value = value, onValueChange = onValueChange)
            ComposerFooter(
                busy = busy,
                canSend = canSend,
                onAttach = onAttach,
                onSend = onSend,
                onStop = onStop,
            )
        }

        // .composer-caption{text-align:center;margin-top:6px;color:#626262;font-size:9px}
        Text(
            text = "Codex 可能会出错，请核对重要信息",
            color = CaptionColor,
            fontSize = Tokens.FontCaption,
            lineHeight = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
        )
    }
}

/** .composer textarea：min-height:54px; padding:13px 14px 7px; font-size:14px; line-height:1.45; color:var(--app-text)。 */
@Composable
private fun ComposerField(value: String, onValueChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Tokens.ComposerMinH)
            .padding(start = 14.dp, top = 13.dp, end = 14.dp, bottom = 7.dp),
        textStyle = TextStyle(
            fontSize = Tokens.FontComposer,
            lineHeight = Tokens.LineComposer,
            color = Tokens.Text,
        ),
        // caret-color 跟随文字色（CSS 未单独指定）。
        cursorBrush = SolidColor(Tokens.Text),
        maxLines = 6,
        decorationBox = { innerTextField ->
            Box {
                if (value.isEmpty()) {
                    // .composer textarea::placeholder{color:var(--app-text-tertiary)}
                    Text(
                        text = "交给 Codex 处理",
                        color = Tokens.Faint,
                        fontSize = Tokens.FontComposer,
                        lineHeight = Tokens.LineComposer,
                    )
                }
                innerTextField()
            }
        },
    )
}

/** .composer-footer{min-height:43px;align-items:center;gap:6px;padding:4px 7px 7px}。 */
@Composable
private fun ComposerFooter(
    busy: Boolean,
    canSend: Boolean,
    onAttach: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Tokens.ComposerFooterH)
            .padding(start = 7.dp, top = 4.dp, end = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // .composer-left：附件入口
        UtilityButton(onClick = onAttach)
        // .composer-right{margin-left:auto}
        Spacer(Modifier.weight(1f))
        SendButton(busy = busy, enabled = canSend, onSend = onSend, onStop = onStop)
    }
}

/** .utility-button{height:30px;gap:5px;padding:0 8px;border-radius:8px;color:var(--muted);font-size:10.5px}（仅图标形态）。 */
@Composable
private fun UtilityButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(Tokens.ButtonH)
            .clip(ButtonShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // .utility-button .icon-slot{width:16px;height:16px}，内部 svg 14px
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) { PlusGlyph() }
    }
}

/**
 * .send-button{width:32px;height:32px;border-radius:9px;background:#ececec;color:#171717;margin-left:3px}
 * .send-button:disabled{opacity:.35}
 * busy 时同底色换成停止方块（CSS 只切图标，不换底色）。
 */
@Composable
private fun SendButton(
    busy: Boolean,
    enabled: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(Tokens.SendButton)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(SendShape)
            .background(Tokens.SendButtonBg)
            .clickable(enabled = enabled) { if (busy) onStop() else onSend() },
        contentAlignment = Alignment.Center,
    ) {
        if (busy) StopGlyph() else SendGlyph()
    }
}

/** 输入框上方一排 chip：[模型名] [推理强度]。 */
@Composable
fun ComposerChips(
    models: List<ModelInfo>,
    currentModelLabel: String,
    onModelClick: () -> Unit,
    efforts: List<String>,
    effort: String?,
    onEffortClick: () -> Unit,
) {
    // 模型列表还没读到时，先退回列表首项或占位名，避免出现空 chip。
    val modelLabel = currentModelLabel.ifBlank {
        models.firstOrNull()?.label ?: "model"
    }
    // @media(max-width:720px){#effortSelect{display:none}} —— 手机端 effort 不渲染文字，只留图标。
    val hasEffort = (effort ?: efforts.firstOrNull()) != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, top = 6.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectButton(label = modelLabel, onClick = onModelClick)
        if (hasEffort) {
            SelectButton(label = null, onClick = onEffortClick)
        }
    }
}

/**
 * .select-button{height:30px;max-width:150px;border-radius:8px;padding:0 25px 0 8px;
 *               background:#242424;color:var(--muted);font-size:10.5px}
 * @media(max-width:720px){max-width:115px}；右侧 25dp 是给下拉三角预留的空位。
 */
@Composable
private fun SelectButton(label: String?, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .widthIn(max = 115.dp)
            .height(Tokens.ButtonH)
            .clip(ButtonShape)
            .background(Tokens.Surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = 8.dp, end = 25.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (label != null) {
                Text(
                    text = label,
                    color = Tokens.Muted,
                    fontSize = Tokens.FontMeta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) { EffortGlyph() }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp),
        ) {
            Chevron()
        }
    }
}

/** 加号（附件）。14dp 内容对齐 .utility-button .icon-slot>svg。 */
@Composable
private fun PlusGlyph() {
    Canvas(Modifier.size(14.dp)) {
        val stroke = 1.5.dp.toPx()
        val c = size.width / 2f
        drawLine(
            color = Tokens.Muted,
            start = Offset(c, size.height * 0.16f),
            end = Offset(c, size.height * 0.84f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Tokens.Muted,
            start = Offset(size.width * 0.16f, c),
            end = Offset(size.width * 0.84f, c),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 向上箭头（发送）。16dp，对齐 .send-button .icon-slot>svg。 */
@Composable
private fun SendGlyph() {
    Canvas(Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()
        val cx = w / 2f
        // 竖杆
        drawLine(
            color = SendIcon,
            start = Offset(cx, h * 0.86f),
            end = Offset(cx, h * 0.16f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // 左翼 / 右翼
        drawLine(
            color = SendIcon,
            start = Offset(cx - w * 0.32f, h * 0.44f),
            end = Offset(cx, h * 0.16f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = SendIcon,
            start = Offset(cx + w * 0.32f, h * 0.44f),
            end = Offset(cx, h * 0.16f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 方块（停止）。18dp，对齐 [data-submit-mode=stop] 的 18px 图标。 */
@Composable
private fun StopGlyph() {
    Canvas(Modifier.size(18.dp)) {
        val side = size.minDimension * 0.55f
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        drawRoundRect(
            color = SendIcon,
            topLeft = Offset(left, top),
            size = Size(side, side),
            cornerRadius = CornerRadius(side * 0.22f),
        )
    }
}

/** 推理强度的三根递增竖条（手机端替代被隐藏的文字）。 */
@Composable
private fun EffortGlyph() {
    Canvas(Modifier.size(14.dp)) {
        val stroke = 1.5.dp.toPx()
        val xs = floatArrayOf(size.width * 0.24f, size.width * 0.50f, size.width * 0.76f)
        val tops = floatArrayOf(size.height * 0.52f, size.height * 0.34f, size.height * 0.16f)
        for (i in xs.indices) {
            drawLine(
                color = Tokens.Muted,
                start = Offset(xs[i], tops[i]),
                end = Offset(xs[i], size.height * 0.86f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** 下拉小 V 形箭头（10dp，颜色 var(--faint)）。 */
@Composable
private fun Chevron() {
    Canvas(Modifier.size(10.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.4.dp.toPx()
        drawLine(
            color = Tokens.Faint,
            start = Offset(w * 0.20f, h * 0.38f),
            end = Offset(w * 0.50f, h * 0.64f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Tokens.Faint,
            start = Offset(w * 0.50f, h * 0.64f),
            end = Offset(w * 0.80f, h * 0.38f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
