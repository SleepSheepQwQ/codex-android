package dev.codex.ui.ui

import androidx.compose.foundation.background
import dev.codex.ui.ui.canvas.ruleBottom
import dev.codex.ui.ui.canvas.ruleTop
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.codex.ui.Block
import dev.codex.ui.ChatViewModel
import dev.codex.ui.UiState
import dev.codex.ui.ui.blocks.AgentText
import dev.codex.ui.ui.blocks.ApprovalCard
import dev.codex.ui.ui.blocks.ThinkCard
import dev.codex.ui.ui.blocks.ToolCard
import dev.codex.ui.ui.blocks.UserBubble

@Composable
fun ChatScreen(vm: ChatViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    var input by remember { mutableStateOf("") }
    var settingsOpen by remember { mutableStateOf(false) }
    var threadsOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // activity-group 分组 + webui 的 .turn-final-slot：
    // 非 commentary 的 agent 消息永远排在流里所有活动之后，commentary 留在原位。
    val rows = remember(state.blocks) {
        val grouped = groupRows(state.blocks)
        val finals = grouped
            .filterIsInstance<StreamRow.One>()
            .filter { (it.block as? Block.Agent)?.commentary == false }
        if (finals.isEmpty()) grouped else grouped.filterNot { it in finals } + finals
    }

    // 只做必要的跟随：结构变化或最后一块文本增长时贴底，scrollToItem 无动画。
    val tail = state.blocks.lastOrNull()
    LaunchedEffect(
        state.blocks.size,
        tail?.key,
        (tail as? Block.Agent)?.text?.length,
        (tail as? Block.Think)?.text?.length,
    ) {
        if (rows.isNotEmpty()) {
            listState.scrollToItem(rows.lastIndex)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                state = state,
                onThreads = { threadsOpen = true },
                onMenu = { settingsOpen = true },
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = Tokens.ConversationPadH,
                    end = Tokens.ConversationPadH,
                    top = Tokens.ConversationPadTop,
                    bottom = Tokens.ConversationPadBottom,
                ),
                verticalArrangement = Arrangement.spacedBy(Tokens.BlockGap),
            ) {
                if (state.blocks.isEmpty()) {
                    item {
                        EmptyState(
                            connected = state.connected,
                            onPick = { input = it },
                        )
                    }
                }
                items(rows, key = { rowKey(it) }) { row ->
                    when (row) {
                        is StreamRow.One -> when (val block = row.block) {
                            is Block.User -> UserBubble(block)
                            is Block.Agent -> AgentText(block)
                            is Block.Think -> ThinkCard(block)
                            is Block.Tool -> ToolCard(block)
                            is Block.Ask -> ApprovalCard(
                                block = block,
                                onDecision = { id, decision -> vm.respond(id, decision) },
                                onAnswer = { id, answers -> vm.answer(id, answers) },
                            )
                        }
                        is StreamRow.Tools -> ToolsGroup(row.items, row.key)
                    }
                }
            }

            state.error?.let { message ->
                Text(
                    message,
                    color = Tokens.Danger,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.clearError() }
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                )
            }

            ComposerChips(
                models = state.models,
                currentModelLabel = state.modelLabel,
                onModelClick = { settingsOpen = true },
                efforts = state.efforts,
                effort = state.effort,
                onEffortClick = { settingsOpen = true },
            )

            ChatComposer(
                value = input,
                onValueChange = { input = it },
                busy = state.busy,
                onSend = {
                    val text = input.trim()
                    if (text.isNotEmpty()) {
                        vm.send(text)
                        input = ""
                    }
                },
                onStop = { vm.stop() },
            )
        }

        ModelMenuSheet(
            visible = settingsOpen,
            models = state.models,
            currentModel = state.model,
            currentModelLabel = state.modelLabel,
            efforts = state.efforts,
            effort = state.effort,
            permission = state.permission,
            usageText = state.usage,
            statusText = state.status,
            connected = state.connected,
            onModel = { vm.chooseModel(it) },
            onEffort = { vm.chooseEffort(it) },
            onPermission = { vm.choosePermission(it) },
            onClose = { settingsOpen = false },
        )

        ThreadsSheet(
            visible = threadsOpen,
            threads = state.threads,
            currentId = state.threadId,
            loadingId = state.loadingThread,
            onOpen = { id ->
                vm.openThread(id)
                threadsOpen = false
            },
            onNew = {
                vm.newThread()
                threadsOpen = false
            },
            onDelete = { id -> vm.deleteThread(id) },
            sideTasks = state.sideTasks,
            onOpenSide = { id ->
                vm.openThread(id)
                threadsOpen = false
            },
            onClose = { threadsOpen = false },
        )
    }
}

@Composable
private fun TopBar(state: UiState, onThreads: () -> Unit, onMenu: () -> Unit) {
    // .topbar{height:46px;border-bottom:1px solid var(--app-border)} + 手机 padding-left:14px
    Row(
        Modifier
            .fillMaxWidth()
            .height(Tokens.TopbarH)
            .background(Tokens.Bg)
            .ruleBottom(Tokens.Border),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(Tokens.IconButton)
                .clip(RoundedCornerShape(Tokens.RadiusButton))
                .clickable(onClick = onThreads),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.List,
                contentDescription = "会话列表",
                tint = Tokens.Muted,
                modifier = Modifier.size(18.dp),
            )
        }
        Box(
            Modifier
                .padding(start = 4.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(
                    when {
                        !state.connected -> Tokens.Danger
                        state.busy -> Tokens.Warning
                        else -> Tokens.Success
                    }
                )
        )
        Spacer(Modifier.width(8.dp))
        Column(
            Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            // index.html: <span id="threadTitle">New task</span><span id="threadPath"></span>
            Text(
                state.threads.firstOrNull { it.id == state.threadId }?.title?.takeIf { it.isNotBlank() && it != "null" } ?: "新任务",
                color = Tokens.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                state.cwd?.substringAfterLast('/') ?: "",
                color = Tokens.Faint,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .size(Tokens.IconButton)
                .clip(RoundedCornerShape(Tokens.RadiusButton))
                .clickable(onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.MoreHoriz,
                contentDescription = "设置",
                tint = Tokens.Muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun EmptyState(connected: Boolean, onPick: (String) -> Unit) {
    // webui .empty-state：只有 logo + h1，没有副标题、没有示例
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "我能帮你做些什么？",
            color = Tokens.TextStrong,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ToolsGroup(items: List<Block.Tool>, groupKey: String) {
    // 最终 CSS（native timeline 段）：
    // .activity-group{margin-top:0;border-top:0;color:var(--app-text-secondary)}
    // .activity-summary{min-height:20px;gap:4px;padding:0;font-size:13px;line-height:20px}
    // .activity-group.single .activity-summary{display:none}
    var open by remember(groupKey) { mutableStateOf(items.size == 1) }
    val running = items.any { it.status == "running" || it.status == "inProgress" }

    Column(Modifier.fillMaxWidth()) {
        if (items.size > 1) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 20.dp)
                    .clickable { open = !open },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (running) Tokens.Warning else Tokens.Success)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    summaryOf(items),
                    color = Tokens.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (open) "▾" else "▸",
                    color = Tokens.Faint,
                    fontSize = 10.sp,
                )
            }
        }
        if (open) {
            Column(Modifier.padding(top = 4.dp)) {
                items.forEach { ToolCard(it) }
            }
        }
    }
}

private fun summaryOf(items: List<Block.Tool>): String {
    // codex-surfaces.js completedActivitySummary + i18n.js 中文
    val commands = items.count { it.title == "已运行命令" }
    val edits = items.count { it.title == "已编辑文件" }
    val web = items.count { it.title == "已搜索网页" }
    val failed = items.any { it.status.lowercase() == "failed" || it.status.lowercase() == "declined" }
    val parts = buildList {
        if (edits > 0) add(if (edits == 1) "已编辑 1 个文件" else "已编辑文件")
        if (commands > 0) add(if (commands == 1) "已运行 1 条命令" else "已运行命令")
        if (web > 0) add("已搜索网页")
    }
    if (parts.isEmpty() && failed) return "操作失败"
    return if (parts.isEmpty()) "已完成" else parts.joinToString(" · ")
}


/** 渲染行：单个块，或连续多个工具块合并成一组（对应 webui 的 activity-group）。 */
private sealed interface StreamRow {
    data class One(val block: Block) : StreamRow
    data class Tools(val key: String, val items: List<Block.Tool>) : StreamRow
}

private fun rowKey(row: StreamRow): String = when (row) {
    is StreamRow.One -> row.block.key
    is StreamRow.Tools -> row.key
}

private fun groupRows(blocks: List<Block>): List<StreamRow> {
    val out = mutableListOf<StreamRow>()
    val run = mutableListOf<Block.Tool>()
    fun flush() {
        if (run.isEmpty()) return
        if (run.size == 1) {
            out += StreamRow.One(run[0])
        } else {
            out += StreamRow.Tools("group-" + run.first().key, run.toList())
        }
        run.clear()
    }
    for (block in blocks) {
        if (block is Block.Tool) run += block else { flush(); out += StreamRow.One(block) }
    }
    flush()
    return out
}
