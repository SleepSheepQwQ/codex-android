package dev.codex.ui.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.SideTask
import dev.codex.ui.ThreadInfo
import dev.codex.ui.ui.canvas.panel
import dev.codex.ui.ui.canvas.ruleTop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 侧栏（手机抽屉），取值逐条照 codex-webui 的 style.css：
 *
 *   .sidebar          width:min(275px,100vw-32px) / background:var(--app-sidebar) #202020
 *   .sidebar-top      display:flex;gap:8px;padding:8px 8px 0
 *   .sidebar-product  height:32px;padding:0 8px;font-size:17px;line-height:24px;font-weight:600
 *   .sidebar-row      height:30px;gap:8px;padding:0 8px;border-radius:10px;font-size:14px;color:var(--app-text)
 *   .thread-group     height:30px;padding:0 8px;font-size:11px;font-weight:500;color:var(--faint)
 *   .thread-item      height:30px;gap:8px;padding:0 8px 0 32px;border-radius:10px;color:var(--app-text-secondary)
 *   .thread-item.active  background:var(--app-selection) / color:var(--app-text)
 *   .thread-name      font-size:14px;line-height:20px
 *   .thread-meta      font-size:10px;color:var(--faint)
 *   .thread-list      padding:0 8px 8px
 *   .sidebar-footer   padding:0 8px + 1px 顶线 + 46px 行
 *
 * 数据与回调签名不变（thread/list、thread/delete 调用点仍在 ChatViewModel）。
 */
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
    if (!visible) return
    var pendingDelete by remember { mutableStateOf<ThreadInfo?>(null) }
    BackHandler { onClose() }

    // .sidebar @media(max-width:720px){width:min(275px,calc(100vw - 32px))}
    val screenW = LocalConfiguration.current.screenWidthDp.dp
    val drawerW = minOf(275.dp, (screenW - 32.dp).coerceAtLeast(0.dp))
    val dismissSource = remember { MutableInteractionSource() }
    val swallowSource = remember { MutableInteractionSource() }

    Box(Modifier.fillMaxSize()) {
        // 抽屉外点击关闭（CSS 手机抽屉不画遮罩，只靠阴影分层）
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = dismissSource,
                    indication = null,
                    onClick = onClose,
                ),
        ) { }

        Column(
            Modifier
                .fillMaxHeight()
                .width(drawerW)
                // .sidebar{top:46px;bottom:0}（本站 topbar 为 Tokens.TopbarH）
                .padding(top = Tokens.TopbarH)
                // box-shadow:15px 0 35px rgba(0,0,0,.35)
                .shadow(elevation = 16.dp)
                // background:var(--app-sidebar)，用 canvas 填充，不用 Material Surface
                .panel(Tokens.Sidebar, Color.Transparent)
                // 抽屉内部吃掉点击：点空白处不应该穿透到遮罩把自己关掉
                .clickable(
                    interactionSource = swallowSource,
                    indication = null,
                    onClick = {},
                )
                .navigationBarsPadding(),
        ) {
            // .sidebar-top{gap:8px;padding:8px 8px 0}
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // .sidebar-product
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Codex",
                        color = Tokens.Text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                // .sidebar-row（.new-task，14px / var(--app-text)）
                SidebarRow(text = "新建会话", icon = Icons.Filled.Add, onClick = onNew)
            }

            // .thread-list{flex:1;overflow:auto;padding:0 8px 8px}
            // .sidebar-scroll{padding:16px 8px 8px}; .sidebar-project-group{gap:1px}
            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                item(key = "group:threads") { ThreadGroupLabel("会话") }

                if (threads.isEmpty()) {
                    // .list-state{padding:24px 12px;color:var(--faint);text-align:center}
                    item(key = "state:empty") {
                        Text(
                            "还没有历史会话。发一条消息就会自动建一个。",
                            color = Tokens.Faint,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 24.dp),
                        )
                    }
                } else {
                    items(threads, key = { it.id }) { thread ->
                        ThreadRow(
                            thread = thread,
                            selected = thread.id == currentId,
                            loading = thread.id == loadingId,
                            onOpen = { onOpen(thread.id) },
                            onDelete = { pendingDelete = thread },
                        )
                    }
                }

                if (sideTasks.isNotEmpty()) {
                    item(key = "group:side") { ThreadGroupLabel("Side tasks") }
                    items(sideTasks, key = { "side:${it.threadId}" }) { task ->
                        SideTaskRow(task = task, onOpen = { onOpenSide(task.threadId) })
                    }
                }
            }

            // .sidebar-footer{padding:0 8px;border-top:.5px solid mix(--app-border 70%)}
            // .sidebar-footer-row{height:46px;display:flex;align-items:center}
            Column(Modifier.fillMaxWidth().ruleTop(Tokens.Border)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // .account-button{height:30px;gap:8px;padding:0 8px;border-radius:10px;font-size:13px;color:var(--app-text)}
                    SidebarRow(text = "关闭", icon = Icons.Filled.Close, fontSize = 13.sp, onClick = onClose)
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除会话？", color = Tokens.Text) },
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

/** .sidebar-row：30dp / 0-8 padding / gap 8 / radius 10 / 14sp / var(--app-text)。 */
@Composable
private fun SidebarRow(
    text: String,
    icon: ImageVector,
    fontSize: TextUnit = 14.sp,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(Tokens.RowH)
            .clip(RoundedCornerShape(Tokens.RadiusSidebarRow))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Tokens.Text,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text,
            color = Tokens.Text,
            fontSize = fontSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** .thread-group：30dp / 0-8 padding / 11sp / 500 / var(--faint)。 */
@Composable
private fun ThreadGroupLabel(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(Tokens.RowH)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            color = Tokens.Faint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** .thread-item：30dp / padding 0 8 0 32 / radius 10；active 背景 --app-selection。 */
@Composable
private fun ThreadRow(
    thread: ThreadInfo,
    selected: Boolean,
    loading: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(Tokens.RowH)
            .clip(RoundedCornerShape(Tokens.RadiusSidebarRow))
            .panel(
                if (selected) Tokens.SurfaceHover else Color.Transparent,
                Color.Transparent,
            )
            .clickable(onClick = onOpen)
            .padding(start = 32.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // .thread-name{font-size:14px;line-height:20px}
        Text(
            thread.title,
            color = if (selected) Tokens.Text else Tokens.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        // .thread-meta{font-size:10px;color:var(--faint)}
        Row(
            Modifier.padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val time = relativeTime(thread.updatedAt)
            if (time.isNotEmpty()) {
                Text(time, color = Tokens.Faint, fontSize = 10.sp, maxLines = 1)
            }
            if (loading) {
                Text("载入中", color = Tokens.Faint, fontSize = 10.sp, maxLines = 1)
            }
        }
        // .thread-delete{width:22px;height:22px;border-radius:6px;color:var(--app-text-secondary);icon 14px}
        // hover 才显形；触屏没有 hover，常显
        Box(
            Modifier
                .padding(start = 4.dp)
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "删除会话",
                tint = Tokens.TextSecondary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** 子任务行：沿用 .thread-item 的几何，右端放 10sp 的 meta。 */
@Composable
private fun SideTaskRow(task: SideTask, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(Tokens.RowH)
            .clip(RoundedCornerShape(Tokens.RadiusSidebarRow))
            .clickable(onClick = onOpen)
            .padding(start = 32.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            task.title,
            color = Tokens.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        val meta = task.status.ifBlank { task.subtitle }
        if (meta.isNotBlank()) {
            Text(
                meta,
                color = Tokens.Faint,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .widthIn(max = 96.dp),
            )
        }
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
