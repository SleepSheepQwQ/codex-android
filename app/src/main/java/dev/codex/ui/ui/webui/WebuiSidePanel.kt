package dev.codex.ui.ui.webui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.SideTask
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.ruleBottom

/**
 * index.html 的 <aside class="side-panel">：
 *
 *   .side-panel{display:flex;flex-direction:column;background:var(--app-panel)}
 *     手机：position:fixed;inset:46px 0 0;width:auto（整屏覆盖）
 *   .side-panel-toolbar{height:40px;padding:0 8px 0 10px;border-bottom:1px}
 *     .side-panel-tabs{gap:2px;flex:1}
 *       .side-panel-tab{height:30px;max-width:220px;gap:5px;padding:0 9px;radius:7px;12px}
 *     .side-panel-tools{gap:1px;margin-left:auto}
 *   .side-panel-launcher{padding:8px}
 *     .side-panel-launcher-list{gap:4px}
 *       .side-panel-launcher-action{min-height:40px;gap:8px;padding:8px 10px;radius:6px;13px;bg fog}
 */
@Composable
fun WebuiSidePanel(
    visible: Boolean,
    changeCount: Int,
    reviewDiff: String? = null,
    sideTasks: List<SideTask> = emptyList(),
    onClose: () -> Unit,
    onOpenSideTask: (String) -> Unit = {},
    onOpenFiles: () -> Unit = {},
    onAction: (String) -> Unit,
) {
    if (!visible) return

    var tab by remember { mutableStateOf("launcher") }

    Column(
        Modifier
            .fillMaxSize()
            .background(Tokens.Panel)
    ) {
        // .side-panel-toolbar
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(start = 10.dp, end = 8.dp)
                .ruleBottom(Tokens.Border),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SidePanelTab("新标签页", active = tab == "launcher") { tab = "launcher" }
                if (changeCount > 0) {
                    SidePanelTab("审查", count = changeCount, active = tab == "review") { tab = "review" }
                }
                if (sideTasks.isNotEmpty()) {
                    SidePanelTab(
                        "侧任务",
                        count = sideTasks.size,
                        active = tab == "side-tasks",
                    ) { tab = "side-tasks" }
                }
                if (tab == "browser") {
                    SidePanelTab("浏览器", active = true) { tab = "browser" }
                } else if (tab == "terminal") {
                    SidePanelTab("终端", active = true) { tab = "terminal" }
                } else if (tab == "files") {
                    SidePanelTab("文件", active = true) { tab = "files" }
                }
            }
            // .side-panel-tools{gap:1px}
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                Box(
                    Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                        .semantics {
                            contentDescription = "新标签页"
                            role = Role.Button
                        }
                        .clickable(role = Role.Button) { tab = "launcher" },
                    contentAlignment = Alignment.Center,
                ) { WebuiIcon(Svg.plus, Tokens.Muted, 14.dp) }
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .semantics {
                            contentDescription = "关闭侧面板"
                            role = Role.Button
                        }
                        .clickable(role = Role.Button, onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { WebuiIcon(Svg.x, Tokens.Muted, 14.dp) }
            }
        }

        when (tab) {
            "launcher" -> Launcher(
                sideTaskCount = sideTasks.size,
                onShowSideTasks = { tab = "side-tasks" },
                onShowReview = { tab = "review" },
                onShowTerminal = { tab = "terminal" },
                onShowBrowser = { tab = "browser" },
                onShowFiles = { tab = "files" },
                onAction = onAction,
            )
            "side-tasks" -> SideTaskList(sideTasks, onOpenSideTask)
            "browser" -> WebuiBrowserPane()
            "terminal" -> TerminalUnavailable()
            "files" -> FilesUtility(onOpenFiles)
            else -> if (reviewDiff.isNullOrBlank()) ReviewEmpty() else ReviewBody(changeCount, reviewDiff)
        }
    }
}

/** .side-panel-tab{height:30px;gap:5px;padding:0 9px;border-radius:7px;font-size:12px} */
@Composable
private fun SidePanelTab(label: String, count: Int = 0, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) Tokens.Hover else Tokens.Fog)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            label,
            color = if (active) Tokens.Text else Tokens.TextApp,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count > 0) {
            Text("$count", color = Tokens.TextAppTertiary, fontSize = 12.sp)
        }
    }
}

/** .side-panel-launcher{padding:8px} + 动作列表 */
@Composable
private fun Launcher(
    sideTaskCount: Int,
    onShowSideTasks: () -> Unit,
    onShowReview: () -> Unit,
    onShowTerminal: () -> Unit,
    onShowBrowser: () -> Unit,
    onShowFiles: () -> Unit,
    onAction: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 576.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LauncherAction(Svg.fileDiff, "审查", onShowReview)
            LauncherAction(Svg.terminal, "终端", onShowTerminal)
            LauncherAction(Svg.search, "浏览器", onShowBrowser)
            LauncherAction(Svg.folderOpen, "文件", onShowFiles)
            if (sideTaskCount > 0) {
                LauncherAction(Svg.messageSquare, "侧任务 ($sideTaskCount)", onShowSideTasks)
            }
        }
    }
}

@Composable
private fun SideTaskList(
    tasks: List<SideTask>,
    onOpen: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tasks.forEach { task ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(Tokens.Fog)
                    .clickable { onOpen(task.threadId) }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                WebuiIcon(Svg.messageSquare, Tokens.TextApp, 16.dp)
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        task.title,
                        color = Tokens.Text,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (task.subtitle.isNotBlank()) {
                        Text(
                            task.subtitle,
                            color = Tokens.Faint,
                            fontSize = 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    task.status,
                    color = if (task.status in setOf("failed", "errored", "interrupted")) {
                        Tokens.Danger
                    } else {
                        Tokens.TextAppTertiary
                    },
                    fontSize = 9.5.sp,
                )
            }
        }
    }
}

/** .side-panel-launcher-action{min-height:40px;gap:8px;padding:8px 10px;border-radius:6px;font-size:13px} */
@Composable
private fun LauncherAction(svg: String, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Tokens.Fog)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WebuiIcon(svg, Tokens.TextApp, 16.dp)
        Text(label, color = Tokens.Text, fontSize = 13.sp)
    }
}

@Composable
private fun ReviewEmpty() {
    Column(
        Modifier.fillMaxHeight().padding(24.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Column(Modifier.widthIn(max = 280.dp)) {
            WebuiIcon(Svg.fileDiff, Tokens.TextApp, 24.dp)
            Spacer(Modifier.height(12.dp))
            Text("没有可审阅的变更", color = Tokens.Text, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Codex 修改文件后，这里会列出每个文件的 diff。",
                color = Tokens.TextApp,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun ReviewBody(changeCount: Int, diff: String) {
    val horizontal = rememberScrollState()
    var wrap by remember(diff) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "$changeCount 个文件",
                color = Tokens.Muted,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (wrap) "不换行" else "自动换行",
                color = Tokens.TextSecondary,
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { wrap = !wrap }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(horizontal)
                .background(Tokens.Bg)
                .padding(vertical = 6.dp),
        ) {
            diff.replace("\r\n", "\n").lineSequence().forEach { line ->
                val background = when {
                    line.startsWith("+") && !line.startsWith("+++") -> Color(0x1F3FB950)
                    line.startsWith("-") && !line.startsWith("---") -> Color(0x1FEF5350)
                    line.startsWith("diff --git ") || line.startsWith("@@") -> Tokens.Hover
                    else -> Color.Transparent
                }
                Text(
                    text = line.ifEmpty { " " },
                    color = when {
                        line.startsWith("+") && !line.startsWith("+++") -> Tokens.Success
                        line.startsWith("-") && !line.startsWith("---") -> Tokens.Danger
                        line.startsWith("diff --git ") -> Tokens.TextStrong
                        else -> Tokens.Text
                    },
                    fontSize = 10.5.sp,
                    lineHeight = 17.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    softWrap = wrap,
                    modifier = (if (wrap) Modifier.fillMaxWidth() else Modifier)
                        .background(background)
                        .padding(horizontal = 8.dp, vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun TerminalUnavailable() {
    Column(Modifier.fillMaxSize().padding(10.dp)) {
        Text(
            "终端未连接",
            color = Tokens.Text,
            fontSize = 12.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "原生 App 当前未连接 Termux PTY 服务。",
            color = Tokens.Faint,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun FilesUtility(onOpenFiles: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Column(Modifier.widthIn(max = 280.dp)) {
            WebuiIcon(Svg.folderOpen, Tokens.TextApp, 24.dp)
            Spacer(Modifier.height(12.dp))
            Text("文件", color = Tokens.Text, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "选择或切换本地项目文件夹。",
                color = Tokens.TextApp,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .height(30.dp)
                    .roundFrame(Tokens.BorderStrong, 7.dp)
                    .background(Tokens.Fog)
                    .clickable(onClick = onOpenFiles)
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("选择项目文件夹", color = Tokens.Text, fontSize = 12.sp)
            }
        }
    }
}
