package dev.codex.ui.ui.webui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.Block
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.blocks.MarkdownBody
import dev.codex.ui.ui.canvas.divider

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
)

private fun buildTurns(blocks: List<Block>): List<TurnGroups> {
    val out = mutableListOf<TurnGroups>()
    var user: Block.User? = null
    var stream = mutableListOf<Block>()
    var final: Block.Agent? = null

    fun flush() {
        if (user == null && stream.isEmpty() && final == null) return
        out += TurnGroups(user, groupStream(stream), final)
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
    connected: Boolean,
    modifier: Modifier = Modifier,
) {
    val turns = remember(blocks) { buildTurns(blocks) }
    val listState = rememberLazyListState()

    LaunchedEffect(turns.size, turns.lastOrNull()?.final?.key) {
        if (turns.isNotEmpty()) listState.scrollToItem(turns.lastIndex)
    }

    if (blocks.isEmpty()) {
        // .empty-state{height:100%;place-items:center} h1{22px;610;line-height:1.2}
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "我能帮你做些什么？",
                color = Tokens.TextStrong,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(start = 13.dp, end = 13.dp, top = 22.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), // .turn margin-bottom 16
    ) {
        items(turns, key = { it.user?.key ?: it.final?.key ?: it.hashCode().toString() }) { turn ->
            TurnView(turn)
        }
    }
}

@Composable
private fun TurnView(turn: TurnGroups) {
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
                        is Block.Agent -> Commentary(b)
                        is Block.Think -> ReasoningRow(b)
                        is Block.Tool -> ToolRow(b)
                        is Block.Ask -> ApprovalCard(b)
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
                    Text("处理过程", color = Tokens.TextSecondary, fontSize = 13.sp, lineHeight = 20.sp)
                }
            }

            // .turn-final-slot
            turn.final?.let { FinalMessage(it) }
        }
    }
}

/** .user-message{max-width:90%;padding:8px 12px;border:0;border-radius:16px;background:color-mix(text 5%)} */
@Composable
private fun UserMessage(block: Block.User) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Text(
            block.text,
            color = Tokens.Text,
            fontSize = 13.sp,
            lineHeight = 21.sp,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Tokens.UserBubbleBg)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

/** .assistant-response.assistant-commentary：留在流里 */
@Composable
private fun Commentary(block: Block.Agent) {
    MarkdownBody(block.text)
}

/** .assistant-response（final-slot） */
@Composable
private fun FinalMessage(block: Block.Agent) {
    MarkdownBody(block.text)
}

/** .activity-item{grid-template-columns:16px minmax(0,1fr) 18px;min-height:20px;column-gap:4px;padding:0} */
@Composable
private fun ReasoningRow(block: Block.Think) {
    ActivityLine(
        dot = "•",
        tint = if (block.streaming) Tokens.Muted else Tokens.Success,
        name = if (block.streaming) "思考中" else "已思考",
        detail = "",
        result = if (block.streaming) "" else "✓",
        failed = false,
    )
}

@Composable
private fun ToolRow(block: Block.Tool) {
    val failed = block.status.lowercase() in setOf("failed", "declined")
    ActivityLine(
        dot = "•",
        tint = if (failed) Tokens.Danger else Tokens.Success,
        name = block.title,
        detail = block.detail,
        result = if (failed) "×" else "✓",
        failed = failed,
    )
}

@Composable
private fun ActivityLine(
    dot: String,
    tint: Color,
    name: String,
    detail: String,
    result: String,
    failed: Boolean,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .heightIn(min = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(16.dp), contentAlignment = Alignment.Center) {
            Text(dot, color = tint, fontSize = 10.sp, lineHeight = 20.sp, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.width(4.dp))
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
    val commands = items.count { it.title == "已运行命令" }
    val edits = items.count { it.title == "已编辑文件" }
    val web = items.count { it.title == "已搜索网页" }
    val parts = buildList {
        if (edits > 0) add(if (edits == 1) "已编辑 1 个文件" else "已编辑文件")
        if (commands > 0) add(if (commands == 1) "已运行 1 条命令" else "已运行命令")
        if (web > 0) add("已搜索网页")
    }
    return if (parts.isEmpty()) "已完成" else parts.joinToString(" · ")
}

/** .approval-card{border-radius:24px;background:var(--surface)} */
@Composable
private fun ApprovalCard(block: Block.Ask) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Tokens.Surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("需要审批", color = Tokens.TextStrong, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(
            block.method,
            color = Tokens.Faint,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(Tokens.SurfaceHigh)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("请求审批", color = Tokens.Muted, fontSize = 12.sp)
            }
        }
    }
}
