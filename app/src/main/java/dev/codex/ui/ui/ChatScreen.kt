package dev.codex.ui.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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

    // 只做必要的跟随：结构变化或最后一块文本增长时贴底，scrollToItem 无动画。
    val tail = state.blocks.lastOrNull()
    LaunchedEffect(
        state.blocks.size,
        tail?.key,
        (tail as? Block.Agent)?.text?.length,
        (tail as? Block.Think)?.text?.length,
    ) {
        if (state.blocks.isNotEmpty()) {
            listState.scrollToItem(state.blocks.lastIndex)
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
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
                items(state.blocks, key = { it.key }) { block ->
                    when (block) {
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
                }
            }

            state.error?.let { message ->
                Text(
                    message,
                    color = Tokens.Danger,
                    fontSize = 12.5.sp,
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
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onThreads) {
            Icon(
                Icons.AutoMirrored.Filled.List,
                contentDescription = "会话列表",
                tint = Tokens.TextSecondary,
            )
        }
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    when {
                        !state.connected -> Tokens.Danger
                        state.busy -> Tokens.Accent
                        else -> Tokens.Success
                    }
                )
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Codex",
                color = Tokens.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                state.status,
                color = Tokens.TextSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onMenu) {
            Icon(
                Icons.Filled.MoreHoriz,
                contentDescription = "设置",
                tint = Tokens.TextSecondary,
            )
        }
    }
}

@Composable
private fun EmptyState(connected: Boolean, onPick: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Codex", color = Tokens.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Text(
            if (connected) "已连接到本机 codex" else "未连接后端",
            color = if (connected) Tokens.TextSecondary else Tokens.Danger,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (!connected) {
            Text(
                "在 Termux 里运行：\ncodex app-server --listen ws://127.0.0.1:8765",
                color = Tokens.TextTertiary,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp, start = 24.dp, end = 24.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
        listOf("看看这个项目的结构", "跑一遍测试并修掉失败", "解释最近的改动").forEach { text ->
            Text(
                text,
                color = Tokens.Accent,
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable { onPick(text) }
                    .padding(vertical = 8.dp),
            )
        }
    }
}
