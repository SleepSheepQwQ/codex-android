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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

/**
 * 1:1 复刻 .conversation 的结构：
 *
 *   <section class="conversation">            padding:22px 13px 18px (手机)
 *     <div class="empty-state"><h1>What can I help?</h1></div>
 *     <div class="turn">                      margin-bottom:16px
 *       <div class="user-turn"><div class="user-message">
 *       <div class="assistant-body">
 *         <div class="turn-event-stream">      gap:16px
 *           <div class="activity-group">      .activity-item 20px 高、16px 列、gap 4
 *           <div class="assistant-response assistant-commentary">
 *         <div class="turn-final-slot">       非 commentary 的最终答复固定在这里
 *           <div class="assistant-response">
 */

private sealed interface StreamRow {
    data class One(val block: Block) : StreamRow
    data class Activity(val key: String, val items: List<Block.Tool>) : StreamRow
}

private fun buildRows(blocks: List<Block>): List<StreamRow> {
    val out = mutableListOf<StreamRow>()
    val run = mutableListOf<Block.Tool>()
    fun flush() {
        if (run.isEmpty()) return
        if (run.size == 1) out += StreamRow.One(run[0])
        else out += StreamRow.Activity("act-" + run.first().key, run.toList())
        run.clear()
    }
    for (b in blocks) {
        // .single 是单条：不建组，直接一行
        if (b is Block.Tool) run += b else { flush(); out += StreamRow.One(b) }
    }
    flush()
    // .turn-final-slot：非 commentary 的 agent 消息永远排最后
    val finals = out.filterIsInstance<StreamRow.One>()
        .filter { (it.block as? Block.Agent)?.commentary == false }
    return if (finals.isEmpty()) out else out.filterNot { it in finals } + finals
}

@Composable
fun WebuiConversation(
    blocks: List<Block>,
    connected: Boolean,
    modifier: Modifier = Modifier,
) {
    val rows = remember(blocks) { buildRows(blocks) }
    val listState = rememberLazyListState()

    LaunchedEffect(rows.size, (rows.lastOrNull() as? StreamRow.One)?.block?.key) {
        if (rows.isNotEmpty()) listState.scrollToItem(rows.lastIndex)
    }

    if (blocks.isEmpty()) {
        // .empty-state{height:100%;display:flex;place-items:center} + h1{22px;610}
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
        contentPadding = PaddingValues(
            start = 13.dp,
            end = 13.dp,
            top = 22.dp,
            bottom = 18.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(rows, key = { keyOf(it) }) { row ->
            when (row) {
                is StreamRow.One -> when (val block = row.block) {
                    is Block.User -> UserMessage(block)
                    is Block.Agent -> AgentMessage(block)
                    is Block.Think -> ReasoningRow(block)
                    is Block.Tool -> ToolRow(block)
                    is Block.Ask -> ApprovalCard(block)
                }
                is StreamRow.Activity -> ActivityGroup(row)
            }
        }
    }
}

private fun keyOf(row: StreamRow): String = when (row) {
    is StreamRow.One -> row.block.key
    is StreamRow.Activity -> row.key
}

/** .user-turn{display:flex;justify-content:flex-end} > .user-message{max-width:90%;padding:8px 12px;border:0;border-radius:16px;background:color-mix(text 5%)} */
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

/** .message-text{font-size:13px;line-height:21px;color:var(--app-text)} */
@Composable
private fun AgentMessage(block: Block.Agent) {
    Text(
        block.text,
        color = Tokens.Text,
        fontSize = 13.sp,
        lineHeight = 21.sp,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** .activity-item{grid-template-columns:16px 1fr;min-height:20px;gap:4px;padding:0;margin-top:4px} */
@Composable
private fun ReasoningRow(block: Block.Think) {
    ActivityLine(
        dot = if (block.streaming) "•" else "•",
        tint = if (block.streaming) Tokens.Muted else Tokens.Success,
        name = if (block.streaming) "思考中" else "已思考",
        detail = "",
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
    )
}

@Composable
private fun ActivityLine(
    dot: String,
    tint: Color,
    name: String,
    detail: String,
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
    }
}

/** .activity-group：多条的折叠；.single 隐藏组头 */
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
        if (open) {
            row.items.forEach { ToolRow(it) }
        }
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

/** .approval-card{border-radius:24px;background:var(--surface)} + .approval-actions 按钮 28px */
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
            Text(
                "请求审批",
                color = Tokens.Muted,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Tokens.SurfaceHigh)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}
