package dev.codex.ui.ui.webui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.ModelInfo
import dev.codex.ui.ui.Block
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.ruleBottom
import dev.codex.ui.ui.canvas.ruleTop

/**
 * 1:1 复刻 index.html 的 .app-shell：
 *
 *   <div id="app" class="app-shell">     grid: 275px | 1fr | 0
 *     <header class="topbar">            grid: 1fr | auto (手机)
 *     <aside class="sidebar">            fixed 抽屉 (手机)
 *     <main class="conversation-shell">
 *       <section class="conversation">
 *       <div class="composer-dock"><form class="composer">
 */

private val SidebarBg = Color(0xFF202020)
private val MenuBg = Color(0xFF292929)

@Composable
fun WebuiApp(
    blocks: List<Block>,
    connected: Boolean,
    busy: Boolean,
    status: String,
    threadTitle: String,
    threadPath: String,
    modelLabel: String,
    effortLabel: String,
    permissionLabel: String,
    models: List<ModelInfo>,
    input: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onNewTask: () -> Unit,
    onPickModel: (ModelInfo) -> Unit,
    onPickEffort: (String) -> Unit,
    onPickPermission: (String) -> Unit,
    onOpenThreads: () -> Unit,
) {
    var sidebarOpen by remember { mutableStateOf(false) }
    var permissionMenu by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Tokens.Bg)) {
        Column(Modifier.fillMaxSize()) {
            // ---------- .topbar { height:46px; grid-template-columns: minmax(0,1fr) auto } ----------
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(Tokens.TopbarH)
                    .background(Tokens.Bg)
                    .ruleBottom(Tokens.Border),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // .thread-heading { padding-left:14px; gap:10px; font-weight:580 }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 14.dp, end = 8.dp)
                ) {
                    Text(
                        threadTitle,
                        color = Tokens.Text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (threadPath.isNotBlank()) {
                        Text(
                            threadPath,
                            color = Tokens.Faint,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // .top-actions { gap:2px; padding:0 6px } + .icon-button{32x32;radius:8}
                Row(
                    Modifier.padding(end = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TopAction(Icons.AutoMirrored.Filled.List, "Toggle sidebar") {
                        sidebarOpen = !sidebarOpen
                    }
                    TopAction(Icons.Filled.MoreVert, "Toggle terminal panel") { }
                    TopAction(Icons.Filled.Info, "Toggle summary") { }
                    TopAction(Icons.Filled.Close, "Toggle side panel") { }
                }
            }

            // ---------- .conversation ----------
            Box(Modifier.weight(1f)) {
                WebuiConversation(
                    blocks = blocks,
                    connected = connected,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // ---------- .composer-dock { padding:8px } ----------
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Tokens.Bg)
                    .padding(8.dp)
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                ComposerCard(
                    input = input,
                    onInput = onInput,
                    busy = busy,
                    modelLabel = modelLabel,
                    effortLabel = effortLabel,
                    permissionLabel = permissionLabel,
                    permissionOpen = permissionMenu,
                    onTogglePermission = { permissionMenu = !permissionMenu },
                    onSend = if (busy) onStop else onSend,
                    onPickPermission = { permissionMenu = false; onPickPermission(it) },
                )
            }
        }

        // ---------- .sidebar (手机: fixed 抽屉) ----------
        if (sidebarOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable { sidebarOpen = false }
            )
            SidebarDrawer(
                connected = connected,
                status = status,
                onNewTask = { sidebarOpen = false; onNewTask() },
                onOpenThreads = { sidebarOpen = false; onOpenThreads() },
                onClose = { sidebarOpen = false },
            )
        }
    }
}

@Composable
private fun TopAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = Tokens.Muted, modifier = Modifier.size(16.dp))
    }
}

/** 圆角 1dp 描边（Canvas 绘制；Compose 的 border 不能和 clip 共用同一边）。 */
private fun Modifier.roundFrame(color: Color, radius: Dp): Modifier = drawBehind {
    val w = 1.dp.toPx()
    drawRoundRect(
        color = color,
        size = Size(size.width - w, size.height - w),
        topLeft = Offset(w / 2f, w / 2f),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(w),
    )
}

/** .sidebar { width:min(275px, 100vw-32px); background:#202020; top:46px } */
@Composable
private fun SidebarDrawer(
    connected: Boolean,
    status: String,
    onNewTask: () -> Unit,
    onOpenThreads: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxHeight()
            .width(275.dp)
            .background(SidebarBg)
            .ruleBottom(Tokens.Border),
    ) {
        // .sidebar-top { gap:2px; padding:8px }
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // .sidebar-product { 17px/600 + chevron }
            Row(
                Modifier.fillMaxWidth().height(30.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Codex", color = Tokens.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Tokens.Faint,
                    modifier = Modifier.size(14.dp),
                )
            }
            // .sidebar-row.new-task { height:30; gap:8; padding:0 8; radius:10 }
            SidebarRow(icon = { Icon(Icons.Filled.Add, null, tint = Tokens.Text, modifier = Modifier.size(16.dp)) },
                label = "新对话",
                onClick = onNewTask)
        }

        // .sidebar-scroll
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            SidebarRow(
                icon = { Icon(Icons.AutoMirrored.Filled.List, null, tint = Tokens.Muted, modifier = Modifier.size(16.dp)) },
                label = "项目",
                onClick = onOpenThreads,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (connected) "已连接 Codex" else "正在连接 Codex…",
                color = Tokens.Faint,
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
            )
        }

        // .sidebar-footer { padding:0 8px } + 顶部 1px
        Column(Modifier.fillMaxWidth().ruleTop(Tokens.Border).padding(8.dp)) {
            Row(
                Modifier.fillMaxWidth().height(30.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(20.dp).background(Color(0x24A577FF), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("?", color = Color(0xFFBDA2FF), fontSize = 10.sp)
                }
                Spacer(Modifier.width(8.dp))
                Text("设置", color = Tokens.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(6.dp).background(
                        if (connected) Tokens.Success else Tokens.Warning,
                        CircleShape,
                    )
                )
            }
        }
    }
}

@Composable
private fun SidebarRow(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        icon()
        Text(label, color = Tokens.Text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** .composer { border:1px solid var(--app-border-default); border-radius:18px; background:#242424 } */
@Composable
private fun ComposerCard(
    input: String,
    onInput: (String) -> Unit,
    busy: Boolean,
    modelLabel: String,
    effortLabel: String,
    permissionLabel: String,
    permissionOpen: Boolean,
    onTogglePermission: () -> Unit,
    onSend: () -> Unit,
    onPickPermission: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Tokens.Surface)
            .roundFrame(Tokens.BorderStrong, 18.dp)
    ) {
        // textarea { min-height:54px; padding:13px 14px 7px; font-size:14px; line-height:1.45 }
        BasicTextField(
            value = input,
            onValueChange = onInput,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 13.dp, bottom = 7.dp),
            textStyle = TextStyle(
                color = Tokens.Text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
            cursorBrush = SolidColor(Tokens.Text),
            maxLines = 6,
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                    if (input.isEmpty()) {
                        Text("交给 Codex 处理", color = Tokens.Faint, fontSize = 14.sp)
                    }
                    inner()
                }
            },
        )

        // .composer-footer { min-height:43px; gap:6px; padding:4px 7px 7px }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 43.dp)
                .padding(start = 7.dp, end = 7.dp, top = 4.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // .composer-circle-button (add)
            CircleButton(Icons.Filled.Add, "Attach files and folders") { }

            // .composer-text-button (project)
            TextChip(icon = Icons.AutoMirrored.Filled.List, label = "codex-webui") { }

            // .composer-text-button.approval-control (permission)
            Box {
                TextChip(
                    icon = Icons.Filled.Info,
                    label = permissionLabel,
                    onClick = onTogglePermission,
                )
                if (permissionOpen) {
                    Column(
                        Modifier
                            .width(220.dp)
                            .background(MenuBg)
                            .roundFrame(Tokens.BorderStrong, 12.dp)
                            .padding(6.dp)
                    ) {
                        listOf(
                            "请求审批" to "ask",
                            "代我审批" to "guardian",
                            "完全访问权限" to "full",
                        ).forEach { (label, id) ->
                            Text(
                                label,
                                color = Tokens.Text,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPickPermission(id) }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            // .composer-text-button.model-trigger { model + effort + chevron }
            Row(
                Modifier
                    .height(30.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    modelLabel,
                    color = Tokens.Muted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 100.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(effortLabel, color = Tokens.Faint, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Tokens.Faint,
                    modifier = Modifier.size(14.dp),
                )
            }

            Spacer(Modifier.weight(1f))

            // .composer-right: mic + send
            CircleButton(Icons.Filled.Mic, "Start dictation") { }
            // .send-button { 32x32; radius:9; background:#ececec; color:#171717 }
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Tokens.SendButtonBg)
                    .clickable(onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.ArrowUpward,
                    contentDescription = if (busy) "Stop" else "Send message",
                    tint = Color(0xFF171717),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun CircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit,
) {
    // .composer-circle-button { 30x30; radius 8 }
    Box(
        Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = Tokens.Muted, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun TextChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    // .composer-text-button { height:30; gap:5; padding:0 8; radius:8; font:10.5 }
    Row(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Tokens.Muted, modifier = Modifier.size(14.dp))
        Text(
            label,
            color = Tokens.Muted,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 96.dp),
        )
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = Tokens.Faint,
            modifier = Modifier.size(12.dp),
        )
    }
}
