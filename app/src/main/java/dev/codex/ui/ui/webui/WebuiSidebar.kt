package dev.codex.ui.ui.webui

import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.ThreadInfo
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.ruleEnd
import dev.codex.ui.ui.canvas.ruleTop

/**
 * index.html 的 <aside class="sidebar">，逐节点复刻：
 *
 *   .sidebar-top
 *     .sidebar-mode-row > .sidebar-product("Codex") + .sidebar-toolbar-button(search)
 *     .sidebar-search-panel (hidden) > .sidebar-search-field + .sidebar-search-close
 *     .sidebar-row.new-task > + "New chat" <kbd>
 *   .sidebar-scroll { padding:16px 8px 8px }
 *     .sidebar-row.projects-button > folder + "Projects"
 *     .thread-list > .thread-group / .thread-item > .thread-name / .list-state
 *   .sidebar-footer { height:46px }
 *     .account-menu (absolute bottom:44) > identity / rows / status / logout
 *     .sidebar-footer-row > .account-button + .sidebar-help-button
 *     .sidebar-help-menu
 */

private val SidebarBg = Color(0xFF202020)

@Composable
fun WebuiSidebar(
    threads: List<ThreadInfo>,
    currentThreadId: String?,
    connected: Boolean,
    statusText: String,
    onNewTask: () -> Unit,
    onSelectThread: (String) -> Unit,
    onDeleteThread: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenProjects: () -> Unit = onRefresh,
    onSettings: () -> Unit = {},
    onUsage: () -> Unit = {},
    accountName: String = "本地连接",
    accountInitials: String = "?",
    accountPlan: String = "",
    accountCanLogout: Boolean = false,
    onLogout: () -> Unit = {},
    onAction: (String) -> Unit = {},
) {
    val strings = LocalWebuiStrings.current
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var accountOpen by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ThreadInfo?>(null) }
    val searchFocus = remember { FocusRequester() }
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("codex_ui_state", Context.MODE_PRIVATE)
    }
    val expandedProjects = remember {
        mutableStateMapOf<String, Boolean>().apply {
            preferences.all.forEach { (key, value) ->
                if (key.startsWith("project_expanded_") && value is Boolean) {
                    put(key.removePrefix("project_expanded_"), value)
                }
            }
        }
    }
    val currentThreadCwd = remember(threads, currentThreadId) {
        threads.firstOrNull { it.id == currentThreadId }?.cwd
    }

    val filtered = remember(threads, query) {
        if (query.isBlank()) threads
        // renderThreads()：匹配 title 或 cwd
        else threads.filter { it.title.contains(query, ignoreCase = true) || (it.cwd ?: "").contains(query, true) }
    }

    LaunchedEffect(searchOpen) {
        if (searchOpen) searchFocus.requestFocus()
    }

    Box(
        Modifier
            .fillMaxHeight()
            .width(275.dp)
            .background(SidebarBg)
            .ruleEnd(Tokens.Border)
    ) {
        Column(Modifier.fillMaxSize()) {
            // ---------- .sidebar-top{display:flex;flex-direction:column;gap:2px;padding:8px} ----------
            Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // .sidebar-mode-row{height:32px;margin-left:8px;gap:4px}
                Row(
                    Modifier.fillMaxWidth().height(32.dp).padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // .sidebar-product{height:32px;gap:4px;margin-left:-8px;padding:0 8px;border-radius:12px}
                    Row(
                        Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAction("Codex mode") }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "Codex",
                            color = Tokens.Text,
                            fontSize = 17.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        WebuiIcon(Svg.chevronDown, Tokens.Muted, 10.dp)
                    }
                    Spacer(Modifier.weight(1f))
                    // .sidebar-toolbar-button{margin-left:auto} 32x32, icon 16
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .semantics {
                                contentDescription = if (searchOpen) strings.closeSearch else strings.searchChats
                                role = Role.Button
                            }
                            .clickable(role = Role.Button) {
                                searchOpen = !searchOpen
                                if (searchOpen) {
                                    accountOpen = false
                                    helpOpen = false
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        WebuiIcon(Svg.search, Tokens.TextApp, 16.dp)
                    }
                }

                // .sidebar-search-panel{height:40px;padding:4px;border:1px solid border-default;border-radius:12px}
                if (searchOpen) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .roundFrame(Tokens.BorderStrong, 12.dp)
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // .sidebar-search-field{height:30px;gap:7px;padding:0 7px}
                        Row(
                            Modifier.weight(1f).height(30.dp).padding(horizontal = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            WebuiIcon(Svg.search, Tokens.TextAppTertiary, 15.dp)
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(searchFocus)
                                    .onPreviewKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                                            searchOpen = false
                                            query = ""
                                            true
                                        } else {
                                            false
                                        }
                                    },
                                textStyle = TextStyle(color = Tokens.Text, fontSize = 14.sp),
                                cursorBrush = SolidColor(Tokens.Text),
                                decorationBox = { inner ->
                                    if (query.isEmpty()) {
                                        Text(strings.searchChats, color = Tokens.TextAppTertiary, fontSize = 14.sp)
                                    }
                                    inner()
                                },
                            )
                        }
                        // .sidebar-search-close{28x28;border-radius:8px} icon 14
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .semantics {
                                    contentDescription = strings.closeSearch
                                    role = Role.Button
                                }
                                .clickable(role = Role.Button) {
                                    searchOpen = false
                                    query = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            WebuiIcon(Svg.x, Tokens.TextAppTertiary, 14.dp)
                        }
                    }
                }

                // .sidebar-row.new-task{height:30px;gap:8px;padding:0 8px;border-radius:10px}
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onNewTask)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WebuiIcon(Svg.plus, Tokens.Text, 16.dp)
                    Text(strings.newChat, color = Tokens.Text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("⌘K", color = Tokens.Faint, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }

            // ---------- .sidebar-scroll{flex:1;padding:16px 8px 8px} ----------
            Column(Modifier.weight(1f).fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 8.dp)) {
                // .sidebar-row.projects-button{height:30px;gap:8px;padding:0 8px;border-radius:10px}
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            accountOpen = false
                            helpOpen = false
                            onOpenProjects()
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WebuiIcon(Svg.folderOpen, Tokens.Muted, 16.dp)
                    Text(strings.projects, color = Tokens.Text, fontSize = 13.sp)
                }

                Spacer(Modifier.height(4.dp))

                // .thread-list{padding:0;flex:1} + .sidebar-project-group
                if (filtered.isEmpty()) {
                    // .list-state{padding:24px 12px;color:faint;text-align:center}
                    Text(
                        when {
                            query.isNotBlank() -> strings.noMatchingChats
                            connected -> strings.noChats
                            else -> strings.connecting
                        },
                        color = Tokens.Faint,
                        fontSize = 13.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 12.dp),
                    )
                } else {
                    LazyColumn(Modifier.fillMaxWidth()) {
                        // 与 renderThreads() 一致：按 cwd 分组，当前项目优先，其余按最近活动排序
                        val groups = filtered.groupBy { projectKey(it.cwd) }
                        val currentKey = projectKey(currentThreadCwd)
                        val ordered = groups.entries.sortedWith(
                            compareByDescending<Map.Entry<String, List<ThreadInfo>>> { it.key == currentKey }
                                .thenByDescending { it.value.maxOfOrNull { thread -> thread.updatedAt } ?: 0L }
                        )
                        ordered.forEach { (key, list) ->
                            val active = list.any { it.id == currentThreadId }
                            val expanded = query.isNotBlank() ||
                                (expandedProjects[key] ?: (active || key == currentKey))
                            item(key = "proj-" + key) {
                                ProjectRow(
                                    name = projectName(key, strings.tasks),
                                    expanded = expanded,
                                    onToggle = {
                                        val next = !expanded
                                        expandedProjects[key] = next
                                        preferences.edit()
                                            .putBoolean("project_expanded_$key", next)
                                            .apply()
                                    },
                                )
                            }
                            if (expanded) {
                                items(list, key = { it.id }) { thread ->
                                    ThreadItem(
                                        thread = thread,
                                        selected = thread.id == currentThreadId,
                                        onClick = { onSelectThread(thread.id) },
                                        onDelete = { pendingDelete = thread },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---------- .sidebar-footer{padding:0 8px} ----------
            Box(Modifier.fillMaxWidth().ruleTop(Tokens.Border).padding(horizontal = 8.dp)) {
                Column {
                    // .sidebar-footer-row{height:46px;gap:2px}
                    Row(
                        Modifier.fillMaxWidth().height(46.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        // .account-button{height:30px;gap:8px;padding:0 8px;border-radius:10px}
                        Row(
                            Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    accountOpen = !accountOpen
                                    if (accountOpen) helpOpen = false
                                }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // .account-avatar{20x20;border-radius:50%} + .account-initials
                            Box(
                                Modifier.size(20.dp).background(Color(0x24A577FF), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(accountInitials, color = Color(0xFFBDA2FF), fontSize = 10.sp, lineHeight = 10.sp)
                            }
                            Text(
                                accountName,
                                color = Tokens.Text,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        // .sidebar-help-button{32x32;border-radius:10px} icon 20
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .semantics {
                                    contentDescription = strings.help
                                    role = Role.Button
                                }
                                .clickable(role = Role.Button) {
                                    helpOpen = !helpOpen
                                    if (helpOpen) accountOpen = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            WebuiIcon(Svg.circleHelp, Tokens.TextApp, 20.dp)
                        }
                    }

                    // .account-menu{left:8;right:8;bottom:44;padding:6;border:1px solid border-default;border-radius:11px;background:panel}
                    if (accountOpen) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .roundFrame(Tokens.BorderStrong, 11.dp)
                                .background(Tokens.Panel)
                                .padding(6.dp)
                        ) {
                            // .account-menu-identity{display:grid;gap:9px;padding:7px} avatar 30
                            Row(
                                Modifier.fillMaxWidth().padding(7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                Box(
                                    Modifier.size(30.dp).background(Color(0x24A577FF), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(accountInitials, color = Color(0xFFBDA2FF), fontSize = 12.sp)
                                }
                                Column {
                                    Text(accountName, color = Tokens.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        accountPlan.ifBlank { strings.localWorkspace },
                                        color = Tokens.TextAppTertiary,
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                            AccountSeparator()
                            AccountRow(Svg.search, strings.profile) { accountOpen = false; onSettings() }
                            AccountRow(Svg.info, strings.usage) { accountOpen = false; onUsage() }
                            AccountRow(Svg.wrench, strings.settings) { accountOpen = false; onSettings() }
                            AccountRow(Svg.command, strings.keyboardShortcuts) {
                                accountOpen = false
                                onAction(strings.tr(
                                    "外接键盘：Ctrl/⌘+K 新对话，Ctrl/⌘+B 侧栏，Ctrl/⌘+J 底栏",
                                    "Keyboard: Ctrl/⌘+K new task, Ctrl/⌘+B sidebar, Ctrl/⌘+J bottom panel",
                                ))
                            }
                            AccountSeparator()
                            // .account-menu-status{height:28px;gap:8px;padding:0 8px;font-size:10px}
                            Row(
                                Modifier.fillMaxWidth().height(28.dp).padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    Modifier.size(6.dp).background(
                                        if (connected) Tokens.Success else Tokens.Warning,
                                        CircleShape,
                                    )
                                )
                                Text(if (connected) strings.connected else statusText, color = Tokens.TextAppTertiary, fontSize = 10.sp)
                            }
                            if (accountCanLogout) {
                                AccountSeparator()
                                AccountRow(Svg.x, strings.logout) {
                                    accountOpen = false
                                    onLogout()
                                }
                            }
                        }
                    }

                    // .sidebar-help-menu{width:210px;padding:6px;border-radius:11px}
                    if (helpOpen) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .roundFrame(Tokens.BorderStrong, 11.dp)
                                .background(Tokens.Panel)
                                .padding(6.dp)
                        ) {
                            AccountRow(Svg.wrench, strings.settings) { helpOpen = false; onSettings() }
                            AccountRow(Svg.command, strings.keyboardShortcuts) {
                                helpOpen = false
                                onAction(strings.tr(
                                    "外接键盘：Ctrl/⌘+K 新对话，Ctrl/⌘+B 侧栏，Ctrl/⌘+J 底栏",
                                    "Keyboard: Ctrl/⌘+K new task, Ctrl/⌘+B sidebar, Ctrl/⌘+J bottom panel",
                                ))
                            }
                            AccountRow(Svg.circleHelp, strings.help) {
                                helpOpen = false
                                onAction(strings.tr("帮助文档见 codex-webui 仓库", "See the codex-webui repository for help"))
                            }
                        }
                    }
                }
            }
        }

        pendingDelete?.let { thread ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text(strings.deleteChat) },
                text = {
                    Text(strings.tr(
                        "“${thread.title}”及其子任务将被永久删除。",
                        "\"${thread.title}\" and its side tasks will be permanently deleted.",
                    ))
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingDelete = null
                            onDeleteThread(thread.id)
                        }
                    ) {
                        Text(strings.delete)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) {
                        Text(strings.cancel)
                    }
                },
            )
        }
    }
}

@Composable
private fun AccountSeparator() {
    // .account-menu-separator{height:1px;margin:4px 2px;background:border-default}
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .height(1.dp)
            .background(Tokens.BorderStrong)
    )
}

@Composable
private fun AccountRow(svg: String, label: String, onClick: () -> Unit) {
    // .account-menu-row{height:32px;gap:9px;padding:0 8px;border-radius:7px;font-size:12px;color:text-secondary}
    Row(
        Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        WebuiIcon(svg, Tokens.TextApp, 15.dp)
        Text(label, color = Tokens.TextApp, fontSize = 12.sp)
    }
}

/** .thread-item{height:30px;gap:8px;padding:0 8px 0 32px;border-radius:10px;font-size:14px} */
@Composable
private fun ThreadItem(
    thread: ThreadInfo,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Tokens.Selection else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 32.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // .thread-name{font-size:14px;line-height:20px}
        Text(
            thread.title,
            color = if (selected) Tokens.Text else Tokens.TextApp,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        // .thread-delete{22x22;border-radius:6px;color:text-secondary} icon 14
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .semantics {
                    contentDescription = "删除 ${thread.title}"
                    role = Role.Button
                }
                .clickable(role = Role.Button, onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            WebuiIcon(Svg.x, Tokens.TextApp, 14.dp)
        }
    }
}

/** sidebarProjectKey(thread)：cwd 末段；无 cwd 归到 __tasks__ */
private fun projectKey(cwd: String?): String {
    return cwd?.trimEnd('/')?.ifBlank { null } ?: "__tasks__"
}

private fun projectName(key: String, tasksLabel: String): String =
    if (key == "__tasks__") tasksLabel else key.substringAfterLast('/').ifBlank { key }

/** .sidebar-project-row{height:30px;gap:8px;padding:0 8px;border-radius:10px;font-size:14px} */
@Composable
private fun ProjectRow(name: String, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WebuiIcon(Svg.folderOpen, Tokens.TextApp, 16.dp)
        Text(
            name,
            color = Tokens.Text,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        // .sidebar-project-chevron{12px;opacity:.65} 展开时 rotate 90°
        Box(Modifier.size(12.dp), contentAlignment = Alignment.Center) {
            Row {
                WebuiIcon(
                    if (expanded) Svg.chevronDown else Svg.chevronRight,
                    Tokens.TextApp,
                    11.dp,
                )
            }
        }
    }
}
