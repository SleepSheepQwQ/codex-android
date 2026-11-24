package dev.codex.ui.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.ModelInfo

/**
 * 设置面板。纯静态布局：无动画、无 ModalBottomSheet、无 AnimatedVisibility。
 * 遮罩点击关闭；面板贴底、顶部圆角 24dp、内容可垂直滚动，最高占屏 80%。
 */
@Composable
fun SettingsSheet(
    visible: Boolean,
    models: List<ModelInfo>,
    currentModel: String?,
    onModel: (ModelInfo) -> Unit,
    efforts: List<String>,
    effort: String?,
    onEffort: (String) -> Unit,
    usageText: String?,
    statusText: String,
    connected: Boolean,
    onNewThread: () -> Unit,
    onClose: () -> Unit,
) {
    if (!visible) return

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelMaxHeight = maxHeight * 0.8f
        val scrimInteraction = remember { MutableInteractionSource() }

        // 遮罩
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onClose,
                ),
        )

        // 贴底面板
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = panelMaxHeight)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(Tokens.Surface)
                .pointerInput(Unit) { detectTapGestures { } }
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(Tokens.ScreenPadding),
        ) {
            // 标题行
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "设置",
                    color = Tokens.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                val closeInteraction = remember { MutableInteractionSource() }
                Text(
                    text = "关闭",
                    color = Tokens.TextSecondary,
                    fontSize = Tokens.FontSmall,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                            onClick = onClose,
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }

            // 状态行
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (connected) "● 已连接" else "● 离线",
                    color = if (connected) Tokens.Success else Tokens.Danger,
                    fontSize = Tokens.FontSmall,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusText,
                    color = Tokens.TextTertiary,
                    fontSize = Tokens.FontMeta,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            // 模型
            Spacer(Modifier.height(18.dp))
            SectionLabel("模型")
            Spacer(Modifier.height(6.dp))
            if (models.isEmpty()) {
                EmptyLine()
            } else {
                models.forEach { model ->
                    ModelRow(
                        model = model,
                        selected = model.id == currentModel,
                        onClick = { onModel(model) },
                    )
                }
            }

            // 推理强度
            Spacer(Modifier.height(18.dp))
            SectionLabel("推理强度")
            Spacer(Modifier.height(8.dp))
            if (efforts.isEmpty()) {
                EmptyLine()
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    efforts.forEach { item ->
                        EffortChip(
                            label = item,
                            selected = item == effort,
                            onClick = { onEffort(item) },
                        )
                    }
                }
            }

            // 用量
            Spacer(Modifier.height(18.dp))
            SectionLabel("用量")
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Tokens.RadiusRow))
                    .background(Tokens.SurfaceHigh)
                    .padding(
                        horizontal = Tokens.CardPaddingH,
                        vertical = Tokens.CardPaddingV,
                    ),
            ) {
                Text(
                    text = usageText ?: "暂无",
                    color = if (usageText == null) Tokens.TextTertiary else Tokens.TextSecondary,
                    fontSize = Tokens.FontMeta,
                    fontFamily = FontFamily.Monospace,
                )
            }

            // 新建会话
            Spacer(Modifier.height(18.dp))
            SheetButton(text = "新建会话", onClick = onNewThread)
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = Tokens.TextTertiary,
        fontSize = Tokens.FontMeta,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun EmptyLine() {
    Text(
        text = "暂无",
        color = Tokens.TextTertiary,
        fontSize = Tokens.FontSmall,
    )
}

@Composable
private fun ModelRow(
    model: ModelInfo,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) Tokens.Accent else Color.Transparent),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = model.label,
                color = if (selected) Tokens.Accent else Tokens.TextPrimary,
                fontSize = Tokens.FontSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = model.id,
                color = Tokens.TextTertiary,
                fontSize = Tokens.FontMeta,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EffortChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(if (selected) Tokens.Accent else Tokens.SurfaceHigh)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Tokens.Bg else Tokens.TextSecondary,
            fontSize = Tokens.FontSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun SheetButton(
    text: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(Tokens.RadiusRow))
            .background(Tokens.SurfaceHigh)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = Tokens.TextPrimary,
            fontSize = Tokens.FontBody,
            fontWeight = FontWeight.Medium,
        )
    }
}
