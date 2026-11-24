package dev.codex.ui.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.ModelInfo

/*
 * 底部输入区（Chatbox 移动端布局）。
 *
 * 性能约束：
 *  - 零动画：不使用任何动画 API、过渡容器或无限循环效果；
 *  - 两个渐变 Brush 是文件级常量，重组时不再重复分配；
 *  - 不新增依赖，箭头/方块/下拉小三角全部用 Canvas 现画，不引图标资源。
 */

/** 发送：淡蓝 → 紫，渐变与品牌强调一致。 */
private val SendGradient = Brush.linearGradient(listOf(Tokens.Accent, Tokens.AccentViolet))

/** 运行中：Danger 红的危险渐变停止键。 */
private val StopGradient = Brush.linearGradient(listOf(Tokens.Danger, Tokens.Danger.copy(alpha = 0.78f)))

/**
 * 输入框一行：[+] [TextField 占满剩余宽度] [发送/停止]。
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = Tokens.ScreenPadding, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        // [+] 圆形小按钮
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Tokens.SurfaceHigh)
                .border(1.dp, Tokens.Hairline, CircleShape)
                .clickable(onClick = onAttach),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "+",
                color = Tokens.TextSecondary,
                fontSize = 20.sp,
                lineHeight = 20.sp,
            )
        }

        Spacer(Modifier.width(8.dp))

        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text("问点什么…", color = Tokens.TextTertiary, fontSize = 15.sp)
            },
            textStyle = TextStyle(fontSize = Tokens.FontBody, color = Tokens.TextPrimary),
            shape = RoundedCornerShape(Tokens.RadiusField),
            maxLines = 6,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Tokens.Surface,
                unfocusedContainerColor = Tokens.Surface,
                disabledContainerColor = Tokens.Surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                cursorColor = Tokens.Accent,
                focusedTextColor = Tokens.TextPrimary,
                unfocusedTextColor = Tokens.TextPrimary,
                disabledTextColor = Tokens.TextSecondary,
                focusedPlaceholderColor = Tokens.TextTertiary,
                unfocusedPlaceholderColor = Tokens.TextTertiary,
                disabledPlaceholderColor = Tokens.TextTertiary,
            ),
        )

        Spacer(Modifier.width(8.dp))

        // 发送 / 停止：同一个圆形按钮，按 busy 切换图形与回调。
        Box(
            modifier = Modifier
                .size(40.dp)
                .alpha(if (canSend) 1f else 0.45f)
                .clip(CircleShape)
                .background(if (busy) StopGradient else SendGradient)
                .clickable(enabled = canSend) { if (busy) onStop() else onSend() },
            contentAlignment = Alignment.Center,
        ) {
            if (busy) StopGlyph() else SendGlyph()
        }
    }
}

/** 输入框上方一排小 chip：[模型名] [推理强度]。 */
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
    val effortLabel = effort ?: efforts.firstOrNull()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Tokens.ScreenPadding, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ComposerChip(label = modelLabel, onClick = onModelClick)
        if (effortLabel != null) {
            ComposerChip(label = effortLabel, onClick = onEffortClick)
        }
    }
}

/** 单个 pill chip：SurfaceHigh 底 + 全圆角 + 小下拉箭头（Canvas 画，不依赖字体）。 */
@Composable
private fun ComposerChip(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .widthIn(max = 200.dp)
            .clip(RoundedCornerShape(Tokens.RadiusChip))
            .background(Tokens.SurfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Tokens.TextSecondary,
            fontSize = Tokens.FontMeta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(4.dp))
        ChipChevron()
    }
}

/** 向上箭头（发送）。 */
@Composable
private fun SendGlyph() {
    Canvas(Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.14f
        val cx = w / 2f
        // 竖杆
        drawLine(
            color = Color.White,
            start = Offset(cx, h * 0.82f),
            end = Offset(cx, h * 0.22f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // 左翼 / 右翼
        drawLine(
            color = Color.White,
            start = Offset(cx - w * 0.30f, h * 0.50f),
            end = Offset(cx, h * 0.22f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White,
            start = Offset(cx + w * 0.30f, h * 0.50f),
            end = Offset(cx, h * 0.22f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 方块（停止）。 */
@Composable
private fun StopGlyph() {
    Canvas(Modifier.size(14.dp)) {
        val side = size.minDimension * 0.78f
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(left, top),
            size = Size(side, side),
            cornerRadius = CornerRadius(side * 0.22f),
        )
    }
}

/** chip 右侧的小 V 形箭头，纯线条，不依赖字体字形。 */
@Composable
private fun ChipChevron() {
    Canvas(Modifier.size(8.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.4.dp.toPx()
        drawLine(
            color = Tokens.TextTertiary,
            start = Offset(w * 0.15f, h * 0.36f),
            end = Offset(w * 0.50f, h * 0.68f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Tokens.TextTertiary,
            start = Offset(w * 0.50f, h * 0.68f),
            end = Offset(w * 0.85f, h * 0.36f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
