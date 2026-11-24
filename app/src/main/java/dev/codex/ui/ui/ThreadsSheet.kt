package dev.codex.ui.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.ThreadInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 会话列表面板。交互对齐 codex-webui 的 thread 列表：
 * 顶部新建、下面是按最近活动排序的历史会话，当前会话左侧有高亮条。
 */
@Composable
fun ThreadsSheet(
    visible: Boolean,
    threads: List<ThreadInfo>,
    currentId: String?,
    loadingId: String?,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    onClose: () -> Unit,
) {
    if (!visible) return

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelMaxHeight = maxHeight * 0.82f

        // 遮罩
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .clickable(
                    interactionSource = remember0(),
                    indication = null,
                    onClick = onClose,
                )
        )

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = panelMaxHeight)
                .clip(RoundedCornerShape(topStart = Tokens.RadiusSheet, topEnd = Tokens.RadiusSheet))
                .background(Tokens.Surface)
                .padding(horizontal = Tokens.ScreenPadding, vertical = 8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "会话",
                    color = Tokens.TextPrimary,
                    fontSize = Tokens.FontTitle,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onNew) {
                    Icon(Icons.Filled.Add, contentDescription = "新建会话", tint = Tokens.TextSecondary)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Tokens.TextSecondary)
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (threads.isEmpty()) {
                    Text(
                        "还没有历史会话。发一条消息就会自动建一个。",
                        color = Tokens.TextTertiary,
                        fontSize = Tokens.FontSmall,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }

                threads.forEach { thread ->
                    val selected = thread.id == currentId
                    val loading = thread.id == loadingId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Tokens.RadiusCard))
                            .background(if (selected) Tokens.SurfaceHigh else Color.Transparent)
                            .clickable { onOpen(thread.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(width = 3.dp, height = 28.dp)
                                .background(if (selected) Tokens.Accent else Color.Transparent)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                thread.title,
                                color = if (selected) Tokens.TextPrimary else Tokens.TextSecondary,
                                fontSize = Tokens.FontBody,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row {
                                Text(
                                    relativeTime(thread.updatedAt),
                                    color = Tokens.TextTertiary,
                                    fontSize = Tokens.FontMeta,
                                )
                                if (thread.model != null) {
                                    Text(
                                        "  ·  ${thread.model}",
                                        color = Tokens.TextTertiary,
                                        fontSize = Tokens.FontMeta,
                                    )
                                }
                            }
                        }
                        if (loading) {
                            Text("载入…", color = Tokens.Accent, fontSize = Tokens.FontMeta)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun remember0(): MutableInteractionSource =
    androidx.compose.runtime.remember { MutableInteractionSource() }

private fun relativeTime(epochSeconds: Long): String {
    if (epochSeconds <= 0) return ""
    val now = System.currentTimeMillis()
    val ms = epochSeconds * 1000
    val diff = now - ms
    return when {
        diff < 60_000 -> "刚刚"
        diff < 3_600_000 -> "${diff / 60_000} 分钟前"
        diff < 86_400_000 -> "${diff / 3_600_000} 小时前"
        diff < 7 * 86_400_000L -> "${diff / 86_400_000} 天前"
        else -> SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
    }
}
