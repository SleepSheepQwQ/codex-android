package dev.codex.ui.ui.webui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.Block
import dev.codex.ui.codex.RequestId
import dev.codex.ui.codex.int
import dev.codex.ui.codex.obj
import dev.codex.ui.codex.str
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.blocks.MarkdownBody
import dev.codex.ui.ui.blocks.MarkdownImage
import dev.codex.ui.ui.canvas.divider
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 1:1 复刻 app.js 的 turn 结构（native timeline）：
 *
 *   <div class="turn">                                  margin-bottom:16px
 *     <div class="user-turn"><div class="user-message">
 *     <div class="assistant-turn native-turn-timeline"> flex column; gap 0
 *       <div class="assistant-body">
 *         <div class="turn-event-stream">                gap:16px
 *           <div class="activity-group">                 .activity-item 20px / 16px 列
 *           <div class="assistant-response assistant-commentary">
 *         <div class="worked-for-divider">               有活动且有最终答复才显示
 *         <div class="turn-final-slot">                  非 commentary 的答复
 *           <div class="assistant-response">
 */

private sealed interface StreamRow {
    data class One(val block: Block) : StreamRow
    data class Activity(val key: String, val items: List<Block.Tool>) : StreamRow
}

private data class TurnGroups(
    val user: Block.User?,
    val stream: List<StreamRow>,
    val final: Block.Agent?,
    /** 稳定的业务 key：flush() 只保留非空轮，取首轮 block 的 key（block key 全流唯一）。 */
    val key: String,
)

private fun buildTurns(blocks: List<Block>): List<TurnGroups> {
    val out = mutableListOf<TurnGroups>()
    var user: Block.User? = null
    var stream = mutableListOf<Block>()
    var final: Block.Agent? = null

    fun flush() {
        if (user == null && stream.isEmpty() && final == null) return
        val turnKey = user?.key ?: final?.key ?: groupStream(stream).firstOrNull()?.let { row ->
            when (row) {
                is StreamRow.One -> row.block.key
                is StreamRow.Activity -> row.key
            }
        } ?: "turn-${out.size}"
        out += TurnGroups(user, groupStream(stream), final, turnKey)
        user = null
        stream = mutableListOf()
        final = null
    }

    for (b in blocks) {
        when (b) {
            is Block.User -> {
                flush()
                user = b
            }
            is Block.Agent -> {
                // placeAgentMessage：commentary 留在 stream，否则进 final-slot
                if (b.commentary) stream += b else final = b
            }
            else -> stream += b
        }
    }
    flush()
    return out
}

/** .activity-group：连续工具合并；单条不建组（.single） */
private fun groupStream(blocks: List<Block>): List<StreamRow> {
    val out = mutableListOf<StreamRow>()
    val run = mutableListOf<Block.Tool>()
    fun flush() {
        if (run.isEmpty()) return
        if (run.size == 1) out += StreamRow.One(run[0])
        else out += StreamRow.Activity("act-" + run.first().key, run.toList())
        run.clear()
    }
    for (b in blocks) {
        if (b is Block.Tool) run += b else { flush(); out += StreamRow.One(b) }
    }
    flush()
    return out
}

@Composable
fun WebuiConversation(
    blocks: List<Block>,
    connected: Boolean = true,
    cwd: String = "",
    onDecision: (RequestId, String) -> Unit = { _, _ -> },
    onOpenReview: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalWebuiStrings.current
    val turns = remember(blocks) { buildTurns(blocks) }
    val listState = rememberLazyListState()

    LaunchedEffect(turns.size, turns.lastOrNull()?.final?.key) {
        if (turns.isNotEmpty()) listState.scrollToItem(turns.lastIndex)
    }

    if (blocks.isEmpty()) {
        // .empty-state{height:100%;place-items:center} h1{22px;610;line-height:1.2}
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    strings.emptyConversation,
                    color = Tokens.TextStrong,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!connected) {
                    Text(
                        strings.tr("无法连接 Codex 后端，请确认 app-server 已在运行。", "Can't reach the Codex backend. Make sure the app-server is running."),
                        color = Tokens.Faint,
                        fontSize = 13.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(start = 13.dp, end = 13.dp, top = 22.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), // .turn margin-bottom 16
    ) {
        items(turns, key = { it.key }) { turn ->
            TurnView(turn, cwd, onDecision, onOpenReview)
        }
    }
}

@Composable
private fun TurnView(turn: TurnGroups, cwd: String, onDecision: (RequestId, String) -> Unit, onOpenReview: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth()) {
        turn.user?.let { UserMessage(it) }

        // .assistant-turn.native-turn-timeline{display:flex;flex-direction:column;gap:0}
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = if (turn.user != null) 16.dp else 0.dp)
        ) {
            // .turn-event-stream{gap:16px}
            turn.stream.forEachIndexed { index, row ->
                if (index > 0) Spacer(Modifier.height(16.dp))
                when (row) {
                    is StreamRow.One -> when (val b = row.block) {
                        is Block.Agent -> Commentary(b, cwd)
                        is Block.Think -> ReasoningRow(b, cwd)
                        is Block.Tool -> ToolRow(b)
                        is Block.Media -> MediaRow(b, cwd)
                        is Block.Ask -> ApprovalCard(b, onDecision, onOpenReview)
                        is Block.User -> Unit
                    }
                    is StreamRow.Activity -> ActivityGroup(row)
                }
            }

            // .worked-for-divider{padding:16px 0;gap:8px;13px/20px;color:text-secondary}
            if (turn.stream.isNotEmpty() && turn.final != null) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.fillMaxWidth().height(1.dp).divider(Tokens.BorderStrong))
                    Text(LocalWebuiStrings.current.processing, color = Tokens.TextSecondary, fontSize = 13.sp, lineHeight = 20.sp)
                }
            }

            // .turn-final-slot
            turn.final?.let { FinalMessage(it, cwd) }
        }
    }
}

/** .user-message{max-width:90%;padding:8px 12px;border:0;border-radius:16px;background:color-mix(text 5%)} */
@Composable
private fun UserMessage(block: Block.User) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // 最终值（文件末尾非媒体规则覆盖了 @media 里的 90%）：
        // .user-message{max-width:77%;padding:8px 12px;border:0;border-radius:16px}
        val maxW = maxWidth * 0.77f
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                block.text,
                color = Tokens.Text,
                fontSize = 13.sp,
                lineHeight = 21.sp,
                modifier = Modifier
                    .widthIn(max = maxW)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Tokens.UserBubbleBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

/** .assistant-response.assistant-commentary：留在流里 */
@Composable
private fun Commentary(block: Block.Agent, cwd: String) {
    MarkdownBody(block.text, cwd = cwd)
}

/** .assistant-response（final-slot） */
@Composable
private fun FinalMessage(block: Block.Agent, cwd: String) {
    MarkdownBody(block.text, cwd = cwd)
}

/* ---------------------------------------------------------------------------
 * activity 行
 * ------------------------------------------------------------------------- */

private const val TITLE_COMMAND = "已运行命令"
private const val TITLE_FILE_EDIT = "已编辑文件"
private const val TITLE_WEB_SEARCH = "已搜索网页"

/** summarizeActivity() 的 failed 集合：failed/declined/errored/interrupted/cancelled/canceled */
private val FailedStatuses = setOf("failed", "declined", "errored", "interrupted", "cancelled", "canceled")

/** .activity-motion 的图标按 title 选（codex-icons 里已有的 SVG）。 */
private fun activityIcon(title: String): String = when (title) {
    TITLE_FILE_EDIT -> Svg.fileDiff
    TITLE_WEB_SEARCH -> Svg.search
    TITLE_COMMAND -> Svg.terminal
    else -> Svg.wrench
}

/**
 * 推理是独立可展开卡片，而不是普通活动行：
 * 生成期间也能展开，正文随 delta 流式更新，完成后保留展开状态。
 */
@Composable
private fun ReasoningRow(block: Block.Think, cwd: String) {
    var open by remember(block.key) { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(Tokens.Fog)
            .border(1.dp, Tokens.BorderStrong, RoundedCornerShape(9.dp)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp), contentAlignment = Alignment.Center) {
                Text(
                    "●",
                    color = if (block.streaming) Tokens.Success else Tokens.Muted,
                    fontSize = 7.sp,
                    lineHeight = 7.sp,
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                if (block.streaming) LocalWebuiStrings.current.thinking else LocalWebuiStrings.current.thinkingProcess,
                color = if (block.streaming) Tokens.Text else Tokens.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.weight(1f))
            WebuiIcon(
                if (open) Svg.chevronDown else Svg.chevronRight,
                Tokens.Faint,
                13.dp,
            )
        }

        if (open) {
            val text = block.text
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
            ) {
                if (text.isBlank()) {
                    Text(
                        LocalWebuiStrings.current.generatingReasoning,
                        color = Tokens.Faint,
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                    )
                } else {
                    MarkdownBody(text, cwd = cwd)
                }
            }
        }
    }
}

@Composable
private fun ToolRow(block: Block.Tool) {
    if (block.title == TITLE_FILE_EDIT) FileChangeCard(block) else ActivityToolRow(block)
}

@Composable
private fun MediaRow(block: Block.Media, cwd: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, top = 4.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (block.source.isNotBlank()) {
            MarkdownImage(
                source = block.source,
                alt = block.title,
                cwd = cwd,
            )
        } else if (block.error == null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Tokens.Fog),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (block.status.lowercase() in setOf("running", "inprogress", "generating")) {
                        LocalWebuiStrings.current.generatingImage
                    } else {
                        LocalWebuiStrings.current.readingImage
                    },
                    color = Tokens.Faint,
                    fontSize = 12.sp,
                )
            }
        }
        block.error?.let {
            Text(
                it,
                color = Tokens.Danger,
                fontSize = 11.sp,
                lineHeight = 17.sp,
            )
        }
        if (block.detail.isNotBlank()) {
            Text(
                block.detail,
                color = Tokens.Faint,
                fontSize = 10.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun ActivityToolRow(block: Block.Tool) {
    val failed = block.status.lowercase() in FailedStatuses
    val output = block.output?.trim().orEmpty()
    // .activity-item.command-activity 点开才显示 .activity-output.command-shell-wrap
    val expandable = block.title == TITLE_COMMAND && output.isNotEmpty()
    var open by remember(block.key) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        ActivityLine(
            dot = "•",
            tint = if (failed) Tokens.Danger else Tokens.Success,
            icon = activityIcon(block.title),
            name = block.title,
            detail = block.detail,
            result = if (failed) "×" else "✓",
            failed = failed,
            onClick = if (expandable) ({ open = !open }) else null,
        )
        if (expandable && open) CommandShell(block.detail, output, failed)
    }
}

@Composable
private fun ActivityLine(
    dot: String,
    tint: Color,
    icon: String?,
    name: String,
    detail: String,
    result: String,
    failed: Boolean,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))   // .activity-item{border-radius:7px}
            .then(if (onClick != null) Modifier.clickable { onClick?.invoke() } else Modifier)
            .padding(top = 4.dp)
            .heightIn(min = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(16.dp), contentAlignment = Alignment.Center) {
            Text(dot, color = tint, fontSize = 10.sp, lineHeight = 20.sp, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.width(4.dp))
        // .activity-motion{width:20px;height:20px;display:grid;place-items:center;flex:0 0 20px}
        if (icon != null) {
            Box(Modifier.width(20.dp).height(20.dp), contentAlignment = Alignment.Center) {
                WebuiIcon(icon, tint = tint, sizeDp = 16.dp)
            }
            Spacer(Modifier.width(4.dp))
        }
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                name,
                color = Tokens.TextSecondary,
                fontSize = 10.5.sp,
                lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotBlank()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    detail,
                    color = Tokens.Faint,
                    fontSize = 9.5.sp,
                    lineHeight = 20.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // .activity-result{display:grid;place-items:center;font-size:12px}
        Box(Modifier.width(18.dp), contentAlignment = Alignment.CenterEnd) {
            if (result.isNotEmpty()) {
                Text(
                    result,
                    color = if (failed) Tokens.Danger else Tokens.Success,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

/* ---------------------------------------------------------------------------
 * .activity-output.command-shell-wrap + .command-shell
 * ------------------------------------------------------------------------- */

/** .command-shell{border:1px solid color-mix(text 12%);border-radius:8px;background:color-mix(text 6%,main)} */
@Composable
private fun CommandShell(command: String, output: String, failed: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            // .activity-output{margin:4px 0 6px 24px}
            .padding(start = 24.dp, top = 4.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ShellBg)
            .border(1.dp, ShellBorder, RoundedCornerShape(8.dp)),
    ) {
        // .command-shell-command{padding:8px 32px 0 8px;font:12px/18px mono} code{-webkit-line-clamp:2}
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 32.dp)) {
            Text(
                "$",
                color = Tokens.Faint,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.width(6.dp)) // margin-right:1ch
            Text(
                command,
                color = Tokens.Faint,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // .command-shell-output{max-height:144px;overflow:auto} pre{padding:8px;font:600 12px/18px mono}
        Box(Modifier.fillMaxWidth().heightIn(max = 144.dp).verticalScroll(rememberScrollState())) {
            Text(
                output,
                color = Tokens.Text,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(8.dp),
            )
        }
        // .command-shell-footer{min-height:7px;justify-content:flex-end;padding:2px 10px 4px;font-size:13px}
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (failed) LocalWebuiStrings.current.failed else LocalWebuiStrings.current.success,
                color = Tokens.Faint,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
        }
    }
}

/* ---------------------------------------------------------------------------
 * .file-change-card（fileChange item 折叠成一张卡）
 * ------------------------------------------------------------------------- */

private val FileHeadBg = Color(0xFF202020)
private val DiffAddBg = Color(0x1F3FB950)
private val DiffDeleteBg = Color(0x1FEF5350)

private data class ReviewLine(
    val type: String,
    val text: String,
)

private data class ReviewHunk(
    val header: String,
    val lines: List<ReviewLine>,
)

private data class ReviewFile(
    val path: String,
    val linesAdded: Int,
    val linesDeleted: Int,
    val hunks: List<ReviewHunk>,
)

private data class ReviewDiff(
    val files: List<ReviewFile>,
) {
    val linesAdded: Int get() = files.sumOf { it.linesAdded }
    val linesDeleted: Int get() = files.sumOf { it.linesDeleted }
    val hasChanges: Boolean get() = files.any { it.hunks.isNotEmpty() } &&
        (linesAdded > 0 || linesDeleted > 0)
}

private fun cleanDiffPath(value: String): String =
    value.substringBefore('\t').trim().removePrefix("a/").removePrefix("b/")

private fun parseUnifiedDiff(raw: String): ReviewDiff {
    val files = mutableListOf<ReviewFile>()
    var currentFile: ReviewFile? = null
    var currentHunk: ReviewHunk? = null
    val gitHeader = Regex("""^diff --git a/(.+) b/(.+)$""")

    fun flushHunk() {
        val file = currentFile ?: return
        val hunk = currentHunk ?: return
        val index = files.indexOf(file)
        if (index >= 0) files[index] = file.copy(hunks = file.hunks + hunk)
        currentFile = files[index]
        currentHunk = null
    }

    fun flushFile() {
        flushHunk()
        currentFile = null
    }

    raw.replace("\r\n", "\n").split('\n').forEach { line ->
        val git = gitHeader.matchEntire(line)
        if (git != null) {
            flushFile()
            val file = ReviewFile(
                path = git.groupValues[2],
                linesAdded = 0,
                linesDeleted = 0,
                hunks = emptyList(),
            )
            currentFile = file
            files += file
            return@forEach
        }
        if (currentFile == null && line.startsWith("+++ ")) {
            val file = ReviewFile(
                path = cleanDiffPath(line.removePrefix("+++ ")),
                linesAdded = 0,
                linesDeleted = 0,
                hunks = emptyList(),
            )
            currentFile = file
            files += file
        }
        val file = currentFile ?: return@forEach
        when {
            line.startsWith("+++ ") -> {
                val path = cleanDiffPath(line.removePrefix("+++ "))
                if (path.isNotBlank() && path != "/dev/null") {
                    val index = files.indexOf(file)
                    if (index >= 0) {
                        files[index] = file.copy(path = path)
                        currentFile = files[index]
                    }
                }
            }
            line.startsWith("@@") -> {
                flushHunk()
                currentHunk = ReviewHunk(line, emptyList())
            }
            currentHunk != null -> {
                val type = when {
                    line.startsWith("+") -> "add"
                    line.startsWith("-") -> "delete"
                    line.startsWith("\\ No newline") -> "meta"
                    else -> "context"
                }
                val text = if (type == "add" || type == "delete" || type == "context") {
                    line.drop(1)
                } else {
                    line
                }
                currentHunk?.let { hunk ->
                    currentHunk = hunk.copy(lines = hunk.lines + ReviewLine(type, text))
                }
                when (type) {
                    "add" -> currentFile?.let { file ->
                        val index = files.indexOf(file)
                        files[index] = file.copy(linesAdded = file.linesAdded + 1)
                        currentFile = files[index]
                    }
                    "delete" -> currentFile?.let { file ->
                        val index = files.indexOf(file)
                        files[index] = file.copy(linesDeleted = file.linesDeleted + 1)
                        currentFile = files[index]
                    }
                }
            }
        }
    }
    flushFile()
    return ReviewDiff(files.filter { it.hunks.isNotEmpty() })
}

private fun reviewDiffFor(block: Block.Tool): ReviewDiff? {
    val output = block.output.orEmpty()
    if (!output.contains("@@")) return null
    val hasHeader = output.lineSequence().any {
        it.startsWith("diff --git ") || it.startsWith("+++ ")
    }
    val raw = if (hasHeader) {
        output
    } else {
        val path = block.detail.substringBefore(',').trim()
        if (path.isBlank()) return null
        "diff --git a/$path b/$path\n--- a/$path\n+++ b/$path\n$output"
    }
    return parseUnifiedDiff(raw).takeIf { it.hasChanges }
}

/** .file-change-card{margin-top:11px;border:1px solid var(--border);border-radius:9px} */
@Composable
private fun FileChangeCard(block: Block.Tool) {
    val review = remember(block.output, block.detail) { reviewDiffFor(block) }
    val stats = review?.let { it.linesAdded to it.linesDeleted } ?: diffStats(block.output)
    var open by remember(block.key) { mutableStateOf(false) }
    val expandable = review != null
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 11.dp)
            .clip(RoundedCornerShape(9.dp))
            .border(1.dp, Tokens.Border, RoundedCornerShape(9.dp)),
    ) {
        // .file-change-head{height:34px;gap:8px;padding:0 10px;background:#202020;font:10.5px mono}
        Row(
            Modifier
                .fillMaxWidth()
                .height(34.dp)
                .background(FileHeadBg)
                .then(if (expandable) Modifier.clickable { open = !open } else Modifier)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                block.title,
                color = Tokens.Faint,
                fontSize = 10.5.sp,
                lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
            )
            if (block.detail.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    block.detail,
                    color = Tokens.Text,
                    fontSize = 10.5.sp,
                    lineHeight = 20.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (stats != null) {
                Text(
                    "+${stats.first}",
                    color = Tokens.Success,
                    fontSize = 10.5.sp,
                    lineHeight = 20.sp,
                    fontFamily = FontFamily.Monospace,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "−${stats.second}",
                    color = Tokens.Danger,
                    fontSize = 10.5.sp,
                    lineHeight = 20.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            if (expandable) {
                Spacer(Modifier.width(6.dp))
                WebuiIcon(
                    if (open) Svg.chevronDown else Svg.chevronRight,
                    Tokens.Faint,
                    12.dp,
                )
            }
        }
        if (open && review != null) ReviewDiffBody(review)
    }
}

@Composable
private fun ReviewDiffBody(review: ReviewDiff) {
    var wrap by remember(review) { mutableStateOf(false) }
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Tokens.Fog)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${review.files.size} 个文件",
                color = Tokens.Muted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (wrap) LocalWebuiStrings.current.noWrap else LocalWebuiStrings.current.autoWrap,
                color = Tokens.TextSecondary,
                fontSize = 10.sp,
                modifier = Modifier.clickable { wrap = !wrap }.padding(4.dp),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(vertical)
                .then(if (wrap) Modifier else Modifier.horizontalScroll(horizontal)),
        ) {
            review.files.forEach { file ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(FileHeadBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        file.path,
                        color = Tokens.Text,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = if (wrap) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "+${file.linesAdded}",
                        color = Tokens.Success,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "−${file.linesDeleted}",
                        color = Tokens.Danger,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                file.hunks.forEach { hunk ->
                    Text(
                        hunk.header,
                        color = Tokens.Faint,
                        fontSize = 10.sp,
                        lineHeight = 18.sp,
                        fontFamily = FontFamily.Monospace,
                        softWrap = wrap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Tokens.Hover)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                    hunk.lines.forEach { line -> DiffLine(line, wrap) }
                }
            }
        }
    }
}

@Composable
private fun DiffLine(line: ReviewLine, wrap: Boolean) {
    val background = when (line.type) {
        "add" -> DiffAddBg
        "delete" -> DiffDeleteBg
        else -> Color.Transparent
    }
    val marker = when (line.type) {
        "add" -> "+"
        "delete" -> "−"
        "meta" -> "\\"
        else -> " "
    }
    Row(
        Modifier.fillMaxWidth().background(background).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            marker,
            color = when (line.type) {
                "add" -> Tokens.Success
                "delete" -> Tokens.Danger
                else -> Tokens.Faint
            },
            fontSize = 10.5.sp,
            lineHeight = 18.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(16.dp),
        )
        Text(
            line.text.ifEmpty { " " },
            color = Tokens.Text,
            fontSize = 10.5.sp,
            lineHeight = 18.sp,
            fontFamily = FontFamily.Monospace,
            softWrap = wrap,
            modifier = if (wrap) Modifier.fillMaxWidth() else Modifier,
        )
    }
}

/** 从 block.output 里读 `+N -M`；读不到就不显示统计。 */
private fun diffStats(output: String?): Pair<Int, Int>? {
    if (output.isNullOrBlank()) return null
    val m = Regex("""\+(\d+)\s*[-−](\d+)""").find(output) ?: return null
    val add = m.groupValues[1].toIntOrNull() ?: return null
    val del = m.groupValues[2].toIntOrNull() ?: return null
    return add to del
}

/* ---------------------------------------------------------------------------
 * .approval-card
 * ------------------------------------------------------------------------- */

private val ApprovalCommandFg = Color(0xFFD5D5D0)
private val ApprovalPrimaryFg = Color(0xFF171717)
private val ShellBorder = Color(0x1FF2F2F2) // color-mix(--app-text 12%, transparent)
private val ShellBg = Color(0x0FF2F2F2)     // color-mix(--app-text 6%, var(--app-main))

/** buildApprovalModel() 的 Kotlin 版：identity/title/subtitle/command/按钮文案。 */
private data class ApprovalView(
    val identity: String,
    val icon: String,
    val title: String,
    val subtitle: String? = null,
    val reason: String? = null,
    val command: String? = null,
    val permissions: List<Pair<String, String>> = emptyList(),
    val primary: String = "允许一次",
    val primaryDecision: String = "accept",
    val deny: String = "拒绝",
    val denyDecision: String = "decline",
    val scoped: String? = null,
    val scopedDecision: String = "acceptForSession",
    val leading: String? = null,
    val leadingDecision: String = "applyNetworkPolicyAmendment",
    val isFileChange: Boolean = false,
)

private fun approvalView(block: Block.Ask, strings: WebuiStrings): ApprovalView {
    val p = block.params
    val reason = p.str("reason")?.takeIf { it.isNotBlank() }
    val tool = p.str("tool")?.takeIf { it.isNotBlank() }
    val method = block.method

    return when {
        method.endsWith("fileChange/requestApproval") -> {
            val count = p.int("fileCount") ?: 1
            ApprovalView(
                identity = strings.tr("Codex 请求编辑", "Codex requests an edit"),
                icon = Svg.fileDiff,
                title = if (count == 1) {
                    strings.tr("允许 Codex 编辑这个文件？", "Allow Codex to edit this file?")
                } else {
                    strings.tr("允许 Codex 编辑这 $count 个文件？", "Allow Codex to edit these $count files?")
                },
                subtitle = p.str("grantRoot")?.takeIf { it.isNotBlank() } ?: tool,
                reason = reason,
                primary = strings.tr("允许一次", "Allow once"),
                deny = strings.tr("拒绝", "Deny"),
                scoped = if (p.hasDecision("acceptForSession")) {
                    strings.tr("允许所有编辑", "Allow all edits")
                } else {
                    null
                },
                scopedDecision = "acceptForSession",
                isFileChange = true,
            )
        }

        method.endsWith("permissions/requestApproval") -> ApprovalView(
            identity = strings.tr("Codex 请求权限", "Codex requests permissions"),
            icon = Svg.shield,
            title = strings.tr("允许 Codex 使用这些权限？", "Allow Codex to use these permissions?"),
            subtitle = reason ?: tool,
            primary = strings.tr("允许一次", "Allow once"),
            deny = strings.tr("拒绝", "Deny"),
            permissions = permissionRows(p.obj("permissions")),
            scoped = strings.tr("允许本次会话", "Allow for this session"),
            scopedDecision = "acceptForSession",
        )

        else -> {
            val host = networkHost(p)
            ApprovalView(
                identity = strings.tr("Codex 请求执行", "Codex requests execution"),
                icon = if (host != null) Svg.shield else Svg.terminal,
                title = if (host != null) {
                    strings.tr("允许 Codex 连接到 $host？", "Allow Codex to connect to $host?")
                } else {
                    strings.tr("允许 Codex 运行这条命令？", "Allow Codex to run this command?")
                },
                subtitle = if (host != null) {
                    strings.tr("$host 不在当前网络白名单中", "$host is not in the current network allowlist")
                } else {
                    p.str("cwd")?.takeIf { it.isNotBlank() } ?: tool
                },
                reason = reason,
                command = commandText(p) ?: tool,
                primary = strings.tr("允许一次", "Allow once"),
                deny = strings.tr("拒绝", "Deny"),
                scoped = when {
                    p["proposedExecpolicyAmendment"] is JsonArray &&
                        p.hasDecision("acceptWithExecpolicyAmendment") ->
                            strings.tr("允许类似命令", "Allow similar commands")
                    p.hasDecision("acceptForSession") ->
                        strings.tr("允许本次会话", "Allow for this session")
                    else -> null
                },
                scopedDecision = if (
                    p["proposedExecpolicyAmendment"] is JsonArray &&
                    p.hasDecision("acceptWithExecpolicyAmendment")
                ) {
                    "acceptWithExecpolicyAmendment"
                } else {
                    "acceptForSession"
                },
                leading = if (
                    host != null &&
                    p["proposedNetworkPolicyAmendments"] is JsonArray &&
                    p.hasDecision("applyNetworkPolicyAmendment")
                ) {
                    strings.tr("始终允许 $host", "Always allow $host")
                } else {
                    null
                },
                leadingDecision = "applyNetworkPolicyAmendment",
            )
        }
    }
}

/** .approval-card{border-radius:24px;background:var(--surface);border:0} */
@Composable
private fun ApprovalCard(block: Block.Ask, onDecision: (RequestId, String) -> Unit, onOpenReview: () -> Unit = {}) {
    if (block.done) return
    val strings = LocalWebuiStrings.current
    var menuOpen by remember(block.key) { mutableStateOf(false) }
    val view = remember(block.key, block.params, strings) { approvalView(block, strings) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Tokens.Surface),
    ) {
        // .approval-content{gap:8px;padding:16px 16px 12px}
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // .approval-identity{gap:8px;font-size:11px;line-height:20px;color:var(--muted)}
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WebuiIcon(view.icon, tint = Tokens.Muted, sizeDp = 16.dp)
                Text(
                    view.identity,
                    color = Tokens.Muted,
                    fontSize = 11.sp,
                    lineHeight = 20.sp,
                )
            }
            // .approval-title{13px/20px;600;color:text-strong}
            Text(
                view.title,
                color = Tokens.TextStrong,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            // .approval-subtitle{font:10.5px/1.45 mono;color:var(--faint)}
            view.subtitle?.let {
                Text(
                    it,
                    color = Tokens.Faint,
                    fontSize = 10.5.sp,
                    lineHeight = 15.2.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            // .approval-reason{gap:4px;padding-top:2px} span{10px faint} p{11.5px/1.5 muted}
            view.reason?.let {
                Column(
                    Modifier.padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(LocalWebuiStrings.current.reviewReason, color = Tokens.Faint, fontSize = 10.sp)
                    Text(it, color = Tokens.Muted, fontSize = 11.5.sp, lineHeight = 17.sp)
                }
            }
        }

        // web 的 .approval-review-link：fileChange 审批可直达审查面板
        if (view.isFileChange) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    strings.tr("查看 diff 审查", "Review diff"),
                    color = Tokens.TextApp,
                    fontSize = 11.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onOpenReview() }
                        .padding(vertical = 4.dp),
                )
            }
        }

        // .approval-command{padding:0 12px} code{padding:8px;border-radius:6px;background:#151515;
        //   font:600 12px/1.55 mono;color:#d5d5d0;max-height:3lh;-webkit-line-clamp:3}
        view.command?.let {
            Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Tokens.CommandBg)
                        .padding(8.dp),
                ) {
                    Text(
                        it,
                        color = ApprovalCommandFg,
                        fontSize = 12.sp,
                        lineHeight = 18.6.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // .permission-row{grid 70px 1fr;gap:8px;padding:5px 16px;10.5px muted} code{10px/1.5 mono text}
        view.permissions.forEach { (label, value) ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    label,
                    color = Tokens.Muted,
                    fontSize = 10.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.width(70.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    value,
                    color = Tokens.Text,
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // .approval-actions{gap:8px;padding:8px 16px 16px} .approval-actions-main{margin-left:auto;gap:8px}
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            view.leading?.let {
                ApprovalButton(it, faint = true) {
                    onDecision(block.requestId, view.leadingDecision)
                }
            }
            Spacer(Modifier.weight(1f))
            // .approval-split{display:flex}：主按钮 + .approval-menu-toggle（28px，左侧 1px 分隔）
            Row(Modifier.clip(CircleShape)) {
                ApprovalButton(view.primary, primary = true) {
                    onDecision(block.requestId, view.primaryDecision)
                }
                if (view.scoped != null) {
                    Box(
                        Modifier
                            .height(28.dp)
                            .width(28.dp)
                            .background(Tokens.SendButtonBg)
                            .clickable { menuOpen = !menuOpen },
                        contentAlignment = Alignment.Center,
                    ) {
                        WebuiIcon(Svg.chevronDown, ApprovalPrimaryFg, 14.dp)
                    }
                }
            }
            ApprovalButton(view.deny) {
                onDecision(block.requestId, view.denyDecision)
            }
        }

        // .approval-menu{right:0;bottom:38px;min-width:190px;padding:5px;radius:10px;bg:#292929}
        if (menuOpen) {
            view.scoped?.let { scoped ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        Modifier
                            .roundFrame(Tokens.BorderStrong, 10.dp)
                            .background(Color(0xFF292929))
                            .padding(5.dp)
                    ) {
                        Text(
                            scoped,
                            color = Tokens.Text,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clickable {
                                    menuOpen = false
                                    onDecision(block.requestId, view.scopedDecision)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** .approval-actions button{height:28px;padding:0 8px;border:1px solid var(--border-strong);radius 9999;12px/18px} */
@Composable
private fun ApprovalButton(label: String, primary: Boolean = false, faint: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .height(28.dp)
            .clip(CircleShape)
            .background(if (primary) Tokens.SendButtonBg else Color.Transparent)
            .border(1.dp, if (primary) Tokens.SendButtonBg else Tokens.BorderStrong, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                primary -> ApprovalPrimaryFg
                faint -> Tokens.Faint
                else -> Tokens.Text
            },
            fontSize = 12.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/* ---------------------------------------------------------------------------
 * params 取值
 * ------------------------------------------------------------------------- */

private fun commandText(p: JsonObject): String? {
    p.str("command")?.takeIf { it.isNotBlank() }?.let { return it }
    p.str("commandLine")?.takeIf { it.isNotBlank() }?.let { return it }
    val actions = p["commandActions"] as? JsonArray ?: return null
    val joined = actions
        .filterIsInstance<JsonObject>()
        .mapNotNull { it.str("command")?.takeIf(String::isNotBlank) }
        .joinToString("\n")
    return joined.ifBlank { null }
}

private fun networkHost(p: JsonObject): String? {
    p.obj("networkApprovalContext")?.str("host")?.takeIf { it.isNotBlank() }?.let { return it }
    val amendments = p["proposedNetworkPolicyAmendments"] as? JsonArray ?: return null
    return amendments
        .filterIsInstance<JsonObject>()
        .mapNotNull { it.str("host")?.takeIf(String::isNotBlank) }
        .firstOrNull()
}

private fun permissionRows(permissions: JsonObject?): List<Pair<String, String>> {
    if (permissions == null) return emptyList()
    val rows = mutableListOf<Pair<String, String>>()
    if (permissions.obj("network")?.boolOrNull("enabled") == true) rows += "网络" to "允许网络访问"
    val fs = permissions.obj("fileSystem")
    fs?.strArray("read")?.filter { it.isNotBlank() }?.forEach { rows += "读取" to it }
    fs?.strArray("write")?.filter { it.isNotBlank() }?.forEach { rows += "写入" to it }
    return rows
}

private fun JsonObject.strArray(key: String): List<String> =
    (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content } ?: emptyList()

private fun JsonObject.boolOrNull(key: String): Boolean? =
    (this[key] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()

/** availableDecisions 里是否含某个决策（字符串，或 {decisionName: {...}} 形态）。 */
private fun JsonObject.hasDecision(name: String): Boolean {
    // 与 Web UI 一致：服务端未提供 availableDecisions 时不施加额外限制。
    val list = this["availableDecisions"] as? JsonArray ?: return true
    return list.any { el ->
        when (el) {
            is JsonPrimitive -> el.content == name
            is JsonObject -> el.containsKey(name)
            else -> false
        }
    }
}

/** .activity-group：多条折叠；.single 隐藏组头 */
@Composable
private fun ActivityGroup(row: StreamRow.Activity) {
    var open by remember(row.key) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 20.dp)
                .clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(16.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (open) "▾" else "▸",
                    color = Tokens.Muted,
                    fontSize = 10.sp,
                    lineHeight = 20.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                summaryOf(row.items),
                color = Tokens.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (open) row.items.forEach { ToolRow(it) }
    }
}

private fun summaryOf(items: List<Block.Tool>): String {
    val commands = items.count { it.title == TITLE_COMMAND }
    val edits = items.count { it.title == TITLE_FILE_EDIT }
    val web = items.count { it.title == TITLE_WEB_SEARCH }
    val parts = buildList {
        if (edits > 0) add(if (edits == 1) "已编辑 1 个文件" else "已编辑文件")
        if (commands > 0) add(if (commands == 1) "已运行 1 条命令" else "已运行命令")
        if (web > 0) add("已搜索网页")
    }
    return if (parts.isEmpty()) "已完成" else parts.joinToString(" · ")
}
