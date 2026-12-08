package dev.codex.ui.ui.webui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.minHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import dev.codex.ui.ui.Tokens

/** 一条自动补全候选，对应 web 的 `.autocomplete-item`。 */
data class AutocompleteItem(
    val id: String,
    val source: String,
    val title: String,
    val description: String,
    val icon: String,
    val path: String = "",
    val threadId: String = "",
    val requiresThread: Boolean = false,
)

/** 光标前的匹配片段，对应 web 的 `getComposerAutocomplete`。 */
data class AutocompleteMatch(
    val type: String,
    val query: String,
    val start: Int,
    val end: Int,
)

/** 替换后的文本与光标，对应 web 的 `applyComposerSuggestion`。 */
data class AppliedSuggestion(
    val text: String,
    val cursor: Int,
)

/** 光标位置：web 按光标取前缀；移动端按尾取（等价于光标在末尾）。 */
fun matchAutocomplete(text: String): AutocompleteMatch? {
    val before = text.trimStart()
    val slash = Regex("^\/([^\s\/]*)\$").matchEntire(before)
    if (slash != null) {
        val start = text.length - before.length
        return AutocompleteMatch("slash", slash.groupValues[1], start, text.length)
    }
    val mention = Regex("(?:^|\\s)@([^\\s@]*)\$").matchEntire(before)
    if (mention != null) {
        val start = text.length - before.length + before.lastIndexOf('@')
        return AutocompleteMatch("mention", mention.groupValues[1], start, text.length)
    }
    return null
}

fun applySuggestion(text: String, match: AutocompleteMatch, replacement: String): AppliedSuggestion {
    if (match.start < 0 || match.end < match.start) return AppliedSuggestion(text, text.length)
    val before = text.substring(0, match.start)
    val after = text.substring(match.end)
    val needsSpace = after.isEmpty() || !Regex("^\\s").matches(after)
    val inserted = replacement + if (needsSpace) " " else ""
    return AppliedSuggestion(before + inserted + after, before.length + inserted.length)
}

/** web 的斜杠命令目录（app.js:359）；requiresThread 的命令仅当前有任务时显示。 */
fun slashCommandCatalog(threadsActive: Boolean): List<AutocompleteItem> = listOf(
    AutocompleteItem("model", "command", "Model", "选择模型与思考强度", "wrench"),
    AutocompleteItem("plan", "command", "Plan mode", "开启 Plan mode", "list"),
    AutocompleteItem("project", "command", "Project", "为新任务选择项目", "folderOpen"),
    AutocompleteItem("reasoning", "command", "Reasoning", "选择思考强度", "wrench"),
    AutocompleteItem("init", "command", "Init", "创建包含 Codex 指令的 AGENTS.md 文件", "file"),
    AutocompleteItem("mcp", "command", "MCP", "查看 MCP 服务器状态", "wrench"),
    AutocompleteItem("compact", "command", "Compact", "压缩当前任务的上下文", "list", requiresThread = true),
    AutocompleteItem("status", "command", "Status", "查看任务 ID、上下文用量与速率限制", "info", requiresThread = true),
).filter { !it.requiresThread || threadsActive }

/** web 的 mention 候选：文件 + 任务。 */
fun mentionCandidates(
    query: String,
    threads: List<ThreadInfo>,
    files: List<FileSearchItem>,
    chooseProject: Boolean,
): List<AutocompleteItem> {
    val q = query.trim().lowercase()
    val tasks = if (q.isEmpty()) emptyList()
    else threads.filter { titleOf(it).lowercase().contains(q) }.take(5).map { t ->
        AutocompleteItem("task:${t.id}", "task", titleOf(t), "任务 · ${shortPath(t.cwd)}", "messageSquare", threadId = t.id)
    }
    if (q.isEmpty()) {
        return if (chooseProject) {
            listOf(AutocompleteItem("choose-project", "action", "选择项目", "选择项目以提及文件", "folderOpen")) + tasks
        } else tasks
    }
    val filesCandidates = files.map { f ->
        val parts = f.path.split('/')
        AutocompleteItem("${f.kind}:${f.path}", f.kind, parts.last(), if (parts.size > 1) parts.dropLast(1).joinToString("/") else (if (f.kind == "folder") "Folder" else "File"), if (f.kind == "folder") "folderOpen" else "file", path = f.path)
    }
    return filesCandidates + tasks
}

private fun titleOf(t: ThreadInfo): String =
    (t.title.ifBlank { "Untitled task" }).replace(Regex("\\s+"), " ").trim().take(110)

private fun shortPath(path: String?): String = path ?: ""

/** 文件搜索结果（web 的 `/api/files/search` 返回项）。 */
data class FileSearchItem(
    val kind: String,
    val path: String,
)

/** `.composer-autocomplete` 浮层。 */
@Composable
fun ComposerAutocomplete(
    match: AutocompleteMatch?,
    items: List<AutocompleteItem>,
    message: String,
    selected: Int,
    onSelected: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (match == null) return
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Tokens.Panel)
            .padding(6.dp),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (items.isEmpty()) {
                AutocompleteEmptyRow(
                    message.ifBlank {
                        if (match.type == "mention") "输入以搜索文件" else "没有命令"
                    },
                )
            } else {
                items.forEachIndexed { index, item ->
                    AutocompleteRow(
                        item = item,
                        selected = index == selected,
                        onClick = { onSelected(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AutocompleteRow(
    item: AutocompleteItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .minHeight(48.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) Tokens.Hover else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        WebuiIcon(item.icon, Tokens.TextSecondary, 16.dp)
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                color = Tokens.Text,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                item.description,
                color = Tokens.TextAppTertiary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AutocompleteEmptyRow(message: String, modifier: Modifier = Modifier) {
    Text(
        message,
        color = Tokens.TextAppTertiary,
        fontSize = 12.sp,
        modifier = modifier.padding(horizontal = 10.dp, vertical = 12.dp),
    )
}
