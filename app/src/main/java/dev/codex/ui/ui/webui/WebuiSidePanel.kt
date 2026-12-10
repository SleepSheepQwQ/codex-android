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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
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
internal fun WebuiSidePanel(
    visible: Boolean,
    changeCount: Int,
    reviewDiff: String? = null,
    sideTasks: List<SideTask> = emptyList(),
    onUndoPatch: () -> Unit = {},
    onClose: () -> Unit,
    onOpenSideTask: (String) -> Unit = {},
    onOpenFiles: () -> Unit = {},
    onAction: (String) -> Unit,
    initialTab: String = "launcher",
) {
    val strings = LocalWebuiStrings.current
    if (!visible) return

    var tab by remember(initialTab) { mutableStateOf(initialTab) }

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
                SidePanelTab(strings.newTab, active = tab == "launcher") { tab = "launcher" }
                if (changeCount > 0) {
                    SidePanelTab(strings.review, count = changeCount, active = tab == "review") { tab = "review" }
                }
                if (sideTasks.isNotEmpty()) {
                    SidePanelTab(
                        strings.sideTasksTab,
                        count = sideTasks.size,
                        active = tab == "side-tasks",
                    ) { tab = "side-tasks" }
                }
                if (tab == "browser") {
                    SidePanelTab(strings.browserTab, active = true) { tab = "browser" }
                } else if (tab == "terminal") {
                    SidePanelTab(strings.terminalTab, active = true) { tab = "terminal" }
                } else if (tab == "files") {
                    SidePanelTab(strings.filesTab, active = true) { tab = "files" }
                }
            }
            // .side-panel-tools{gap:1px}
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                Box(
                    Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                        .semantics {
                            contentDescription = strings.newTab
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
                            contentDescription = strings.closeSidePanel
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
            else -> if (reviewDiff.isNullOrBlank()) ReviewEmpty() else ReviewBody(changeCount, reviewDiff, onUndoPatch)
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
    val strings = LocalWebuiStrings.current
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 576.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LauncherAction(Svg.fileDiff, strings.review, onShowReview)
            LauncherAction(Svg.terminal, strings.terminalTab, onShowTerminal)
            LauncherAction(Svg.globe, strings.browserTab, onShowBrowser)
            LauncherAction(Svg.folderOpen, strings.filesTab, onShowFiles)
            if (sideTaskCount > 0) {
                LauncherAction(Svg.messageSquare, strings.sideTaskCount(sideTaskCount), onShowSideTasks)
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
    val strings = LocalWebuiStrings.current
    Column(
        Modifier.fillMaxHeight().padding(24.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Column(Modifier.widthIn(max = 280.dp)) {
            WebuiIcon(Svg.fileDiff, Tokens.TextApp, 24.dp)
            Spacer(Modifier.height(12.dp))
            Text(strings.noChangesToReview, color = Tokens.Text, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                strings.noChangesDesc,
                color = Tokens.TextApp,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun ReviewBody(changeCount: Int, diff: String, onUndoPatch: () -> Unit) {
    val strings = LocalWebuiStrings.current
    val context = LocalContext.current
    val files = remember(diff) { parseDiffFiles(diff) }
    var mode by remember {
        mutableStateOf(ReviewPrefs.loadMode(context))
    }
    var wrap by remember {
        mutableStateOf(ReviewPrefs.loadWrap(context))
    }
    var expandedAll by remember {
        mutableStateOf(ReviewPrefs.loadExpanded(context))
    }
    var expanded by remember(files) {
        mutableStateOf(files.map { ReviewPrefs.loadExpanded(context) })
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        // .change-summary：文件数 + 换行/分屏/展开/撤销
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.fileCount(changeCount), color = Tokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            // .review-stats：总增删行数（+N −M）
            val totalAdd = files.sumOf { it.lines.count { l -> l.kind == "add" } }
            val totalDel = files.sumOf { it.lines.count { l -> l.kind == "del" } }
            if (totalAdd > 0 || totalDel > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (totalAdd > 0) {
                        Text("+$totalAdd", color = Tokens.Success, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    if (totalDel > 0) {
                        Text("-$totalDel", color = Tokens.Danger, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
            ReviewToolButton(if (mode == "split") strings.unified else strings.split) {
                mode = if (mode == "split") "unified" else "split"
                ReviewPrefs.saveMode(context, mode)
            }
            ReviewToolButton(if (wrap) strings.wrapOn else strings.wrapOff) {
                wrap = !wrap
                ReviewPrefs.saveWrap(context, wrap)
            }
            ReviewToolButton(if (expandedAll) strings.collapseAll else strings.expandAll) {
                expandedAll = !expandedAll
                expanded = files.map { expandedAll }
                ReviewPrefs.saveExpanded(context, expandedAll)
            }
            ReviewToolButton(strings.undo) { onUndoPatch() }
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            files.forEachIndexed { index, file ->
                val open = expanded.getOrElse(index) { true }
                DiffFile(
                    file = file,
                    open = open,
                    mode = mode,
                    wrap = wrap,
                    onToggle = {
                        expanded = expanded.mapIndexed { i, v -> if (i == index) !v else v }
                    },
                )
            }
            if (files.isEmpty()) {
                Text(strings.noChangesToReview2, color = Tokens.TextAppTertiary, fontSize = 12.sp)
            }
        }
    }
}

/** web 的 reviewPreferences（localStorage 持久化）。 */
private object ReviewPrefs {
    private fun prefs(context: android.content.Context) =
        context.getSharedPreferences("codex_review_prefs", android.content.Context.MODE_PRIVATE)

    fun loadMode(context: android.content.Context): String =
        prefs(context).getString("mode", "unified") ?: "unified"

    fun loadWrap(context: android.content.Context): Boolean =
        prefs(context).getBoolean("wrap", false)

    fun loadExpanded(context: android.content.Context): Boolean =
        prefs(context).getBoolean("expanded", true)

    fun saveMode(context: android.content.Context, mode: String) {
        prefs(context).edit().putString("mode", mode).apply()
    }

    fun saveWrap(context: android.content.Context, wrap: Boolean) {
        prefs(context).edit().putBoolean("wrap", wrap).apply()
    }

    fun saveExpanded(context: android.content.Context, expanded: Boolean) {
        prefs(context).edit().putBoolean("expanded", expanded).apply()
    }
}

/** .change-summary 的小工具按钮（10px，胶囊）。 */
@Composable
private fun ReviewToolButton(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = Tokens.TextSecondary,
        fontSize = 10.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
    )
}

/** 单个文件的 diff 区块（可折叠，统一/分屏）。 */
@Composable
private fun DiffFile(
    file: DiffFileData,
    open: Boolean,
    mode: String,
    wrap: Boolean,
    onToggle: () -> Unit,
) {
    val additions = file.lines.count { it.kind == "add" }
    val deletions = file.lines.count { it.kind == "del" }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(7.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (open) "▾" else "▸", color = Tokens.Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.width(6.dp))
            Text(
                file.path,
                color = Tokens.Text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (additions > 0 || deletions > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (additions > 0) {
                        Text("+$additions", color = Tokens.Success, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    if (deletions > 0) {
                        Text("-$deletions", color = Tokens.Danger, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
        if (open) {
            if (mode == "split") {
                SplitDiff(file.lines)
            } else {
                UnifiedDiff(file.lines, wrap)
            }
        }
    }
}

/** 统一 diff：每行带背景色。 */
@Composable
private fun UnifiedDiff(lines: List<DiffLine>, wrap: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Tokens.Bg)
            .padding(vertical = 6.dp),
    ) {
        lines.forEach { line ->
            val background = when {
                line.kind == "add" -> Color(0x1F3FB950)
                line.kind == "del" -> Color(0x1FEF5350)
                line.kind == "meta" -> Tokens.Hover
                else -> Color.Transparent
            }
            // .review-line：22px sign 列（+/- 符号带色块）+ code 列
            Row(
                Modifier.fillMaxWidth().background(background).padding(vertical = 1.dp),
            ) {
                Box(
                    Modifier
                        .width(22.dp)
                        .fillMaxHeight()
                        .background(background),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        when (line.kind) {
                            "add" -> "+"
                            "del" -> "-"
                            else -> " "
                        },
                        color = when (line.kind) {
                            "add" -> Tokens.Success
                            "del" -> Tokens.Danger
                            "meta" -> Tokens.TextStrong
                            else -> Tokens.Muted
                        },
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Text(
                    line.text.ifEmpty { " " },
                    color = when (line.kind) {
                        "add" -> Tokens.Success
                        "del" -> Tokens.Danger
                        "meta" -> Tokens.TextStrong
                        else -> Tokens.Text
                    },
                    fontSize = 10.5.sp,
                    lineHeight = 17.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = if (wrap) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
            }
        }
    }
}

/** 分屏 diff：左旧右新，按行对齐。 */
@Composable
private fun SplitDiff(lines: List<DiffLine>) {
    val left = lines.filter { it.kind == "del" || it.kind == "ctx" || it.kind == "meta" }
    val right = lines.filter { it.kind == "add" || it.kind == "ctx" || it.kind == "meta" }
    val max = maxOf(left.size, right.size)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Tokens.Bg)
            .padding(vertical = 6.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            DiffColumn(left, max, Tokens.Danger, Modifier.weight(1f))
            Box(Modifier.width(1.dp).fillMaxHeight().background(Tokens.Border))
            DiffColumn(right, max, Tokens.Success, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DiffColumn(
    lines: List<DiffLine>,
    max: Int,
    accent: Color,
    modifier: Modifier,
) {
    Column(modifier) {
        repeat(max) { index ->
            val line = lines.getOrNull(index)
            val text = line?.text ?: ""
            val bg = when (line?.kind) {
                "add" -> Color(0x1F3FB950)
                "del" -> Color(0x1FEF5350)
                "meta" -> Tokens.Hover
                else -> Color.Transparent
            }
            Text(
                text.ifEmpty { " " },
                color = when (line?.kind) {
                    "add" -> Tokens.Success
                    "del" -> Tokens.Danger
                    "meta" -> Tokens.TextStrong
                    else -> Tokens.Text
                },
                fontSize = 10.5.sp,
                lineHeight = 17.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth().background(bg).padding(horizontal = 8.dp, vertical = 1.dp),
            )
        }
    }
}

/** 解析 unified diff 为按文件分组的行。 */
private data class DiffFileData(
    val path: String,
    val lines: List<DiffLine>,
)

private data class DiffLine(
    val kind: String,
    val text: String,
)

private fun parseDiffFiles(diff: String): List<DiffFileData> {
    val lines = diff.replace("\r\n", "\n").lineSequence().map { it }.toList()
    val files = mutableListOf<DiffFileData>()
    var current: MutableList<DiffLine>? = null
    var path = ""
    for (raw in lines) {
        when {
            raw.startsWith("diff --git ") -> {
                if (current != null) files += DiffFileData(path, current)
                current = mutableListOf()
                path = raw.substringAfter(" b/").ifBlank { raw.substringAfter(" b/") }.ifBlank { "变更" }
            }
            raw.startsWith("+++ ") -> {
                val p = raw.removePrefix("+++ b/").removePrefix("+++ ").trim()
                if (p.isNotBlank() && path == "变更") path = p
            }
            raw.startsWith("--- ") -> Unit
            raw.startsWith("@@") -> {
                current?.add(DiffLine("meta", raw))
            }
            raw.startsWith("+") && !raw.startsWith("+++") -> current?.add(DiffLine("add", raw))
            raw.startsWith("-") && !raw.startsWith("---") -> current?.add(DiffLine("del", raw))
            raw.isNotBlank() -> current?.add(DiffLine("ctx", raw))
        }
    }
    if (current != null) files += DiffFileData(path, current)
    return files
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
