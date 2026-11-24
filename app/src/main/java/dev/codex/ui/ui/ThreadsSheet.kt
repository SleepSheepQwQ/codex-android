package dev.codex.ui.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.codex.ui.SideTask
import dev.codex.ui.ThreadInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 会话列表。容器与选择控件照 hermes-relay 的 ConnectionSwitcherSheet：
 * ModalBottomSheet + RadioButton + 点击即切换即关，底部一个「新建会话」按钮。
 * 列表数据来自 thread/list（sortKey=recency_at），与 codex-webui 的线程切换一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadsSheet(
    visible: Boolean,
    threads: List<ThreadInfo>,
    currentId: String?,
    loadingId: String?,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    onDelete: (String) -> Unit,
    sideTasks: List<SideTask>,
    onOpenSide: (String) -> Unit,
    onClose: () -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<ThreadInfo?>(null) }
    if (!visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            if (sideTasks.isNotEmpty()) {
                Text(
                    "Side tasks",
                    color = Tokens.TextSecondary,
                    fontSize = Tokens.FontSmall,
                    modifier = Modifier.padding(start = 24.dp, top = 4.dp, bottom = 4.dp),
                )
                sideTasks.forEach { task ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSide(task.threadId) }
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                task.title,
                                color = Tokens.TextPrimary,
                                fontSize = Tokens.FontSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                task.subtitle.ifBlank { task.threadId },
                                color = Tokens.TextTertiary,
                                fontSize = Tokens.FontMeta,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            task.status,
                            color = when {
                                task.status.contains("fail") || task.status.contains("error") -> Tokens.Danger
                                task.status.contains("run") || task.status.contains("progress") -> Tokens.Accent
                                else -> Tokens.Success
                            },
                            fontSize = Tokens.FontMeta,
                        )
                    }
                }
                HorizontalDivider(color = Tokens.Hairline, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "会话",
                    color = Tokens.TextPrimary,
                    fontSize = Tokens.FontTitle,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onNew) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("新建", modifier = Modifier.padding(start = 4.dp))
                }
            }

            HorizontalDivider(color = Tokens.Hairline, modifier = Modifier.padding(horizontal = 16.dp))

            if (threads.isEmpty()) {
                Text(
                    "还没有历史会话。发一条消息就会自动建一个。",
                    color = Tokens.TextTertiary,
                    fontSize = Tokens.FontSmall,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(threads, key = { it.id }) { thread ->
                        val selected = thread.id == currentId
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(thread.id) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected, onClick = { onOpen(thread.id) })
                            Column(Modifier.padding(start = 6.dp)) {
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
                                    thread.model?.let {
                                        Text(
                                            "  ·  $it",
                                            color = Tokens.TextTertiary,
                                            fontSize = Tokens.FontMeta,
                                        )
                                    }
                                    if (thread.id == loadingId) {
                                        Text(
                                            "  ·  载入中…",
                                            color = Tokens.Accent,
                                            fontSize = Tokens.FontMeta,
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { pendingDelete = thread }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "删除会话",
                                    tint = Tokens.TextTertiary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除会话？", color = Tokens.TextPrimary) },
            text = { Text(target.title, color = Tokens.TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(target.id)
                    pendingDelete = null
                }) { Text("删除", color = Tokens.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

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
