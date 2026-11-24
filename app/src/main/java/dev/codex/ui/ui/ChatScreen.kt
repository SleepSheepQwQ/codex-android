package dev.codex.ui.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.codex.ui.Block
import dev.codex.ui.ChatViewModel
import dev.codex.ui.ModelInfo
import dev.codex.ui.UiState
import dev.codex.ui.codex.obj
import dev.codex.ui.codex.str

private val AccentGradient = Brush.linearGradient(listOf(Color(0xFF2B4CFF), Color(0xFF6A3CFF)))
private val ThinkLeft = Color(0xFFA78BFA)

@Composable
fun ChatScreen(vm: ChatViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(state.blocks.size, state.busy) {
        if (state.blocks.isNotEmpty()) {
            listState.animateScrollToItem(state.blocks.lastIndex)
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(state, vm)

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(state.blocks, key = { it.key }) { block ->
                BlockView(block, vm)
            }
        }

        if (state.error != null) {
            Text(
                state.error ?: "",
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.5.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.clearError() }
                    .padding(horizontal = 18.dp, vertical = 6.dp),
            )
        }

        Composer(
            value = input,
            onValueChange = { input = it },
            busy = state.busy,
            onSend = {
                if (state.busy && input.isBlank()) vm.stop() else {
                    vm.send(input)
                    input = ""
                }
            },
        )
    }
}

@Composable
private fun TopBar(state: UiState, vm: ChatViewModel) {
    var modelMenu by remember { mutableStateOf(false) }
    var effortMenu by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    when {
                        !state.connected -> Color(0xFFFF5D6C)
                        state.busy -> Color(0xFF7C9CFF)
                        else -> Color(0xFF35D07F)
                    }
                )
        )
        Spacer(Modifier.width(8.dp))
        Text(
            state.status,
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Box {
            Pill(state.modelLabel, onClick = { modelMenu = true })
            DropdownMenu(modelMenu, onDismissRequest = { modelMenu = false }) {
                state.models.forEach { model ->
                    DropdownMenuItem(
                        text = { Text(model.label) },
                        onClick = {
                            vm.chooseModel(model)
                            modelMenu = false
                        },
                    )
                }
                if (state.models.isEmpty()) {
                    DropdownMenuItem(text = { Text("未读到模型列表") }, onClick = { modelMenu = false })
                }
            }
        }

        if (state.efforts.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Box {
                Pill(state.effort ?: "effort", onClick = { effortMenu = true })
                DropdownMenu(effortMenu, onDismissRequest = { effortMenu = false }) {
                    state.efforts.forEach { effort ->
                        DropdownMenuItem(
                            text = { Text(effort) },
                            onClick = {
                                vm.chooseEffort(effort)
                                effortMenu = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Pill(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun BlockView(block: Block, vm: ChatViewModel) {
    when (block) {
        is Block.User -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier
                    .widthIn(max = 300.dp)
                    .clip(RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp))
                    .background(AccentGradient)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(block.text, color = Color.White, fontSize = 15.sp)
            }
        }

        is Block.Agent -> Text(
            block.text.ifBlank { "…" },
            fontSize = 15.sp,
            lineHeight = 23.sp,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth(),
        )

        is Block.Think -> ThinkCard(block)

        is Block.Tool -> ToolCard(block)

        is Block.Ask -> AskCard(block, vm)
    }
}

@Composable
private fun ThinkCard(block: Block.Think) {
    var open by remember(block.key) { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(0.dp, 10.dp, 10.dp, 0.dp))
            .background(Color(0x12A78BFA))
            .padding(start = 10.dp, top = 8.dp, end = 12.dp, bottom = 8.dp)
    ) {
        Row(Modifier.clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(3.dp, 14.dp)
                    .background(ThinkLeft, RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.width(7.dp))
            Text(
                if (block.streaming) "思考中…" else "已思考 · ${block.text.length} 字",
                fontSize = 12.5.sp,
                color = ThinkLeft,
            )
        }
        AnimatedVisibility(open) {
            Text(
                block.text.ifBlank { "…" },
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, start = 10.dp),
            )
        }
    }
}

@Composable
private fun ToolCard(block: Block.Tool) {
    var open by remember(block.key) { mutableStateOf(false) }
    val ok = block.status == "completed" || block.status == "succeeded"
    val failed = block.status == "failed" || block.status == "declined"
    val tint = when {
        failed -> Color(0xFFFF5D6C)
        ok -> Color(0xFF35D07F)
        else -> Color(0xFF7C9CFF)
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = block.output != null) { open = !open }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Spacer(Modifier.width(8.dp))
            Text(block.title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(block.status, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (block.detail.isNotBlank()) {
            Text(
                block.detail,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (open) 20 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 5.dp),
            )
        }
        if (open && block.output != null) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline)
            Text(
                block.output,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 40,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AskCard(block: Block.Ask, vm: ChatViewModel) {
    val isApproval = block.method.contains("requestApproval")
    val command = remember(block.key) {
        block.params.str("command")
            ?: block.params.obj("item")?.str("command")
            ?: block.params.toString().take(600)
    }
    var answers by remember(block.key) { mutableStateOf(mapOf<String, String>()) }
    var typing by remember(block.key) { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0x14F5A524))
            .padding(13.dp)
    ) {
        Text(
            if (isApproval) "需要你确认" else "需要你回答",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFFBBF24),
        )

        if (isApproval) {
            Text(
                command,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 12,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (!block.done) {
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x2922C55E),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { vm.respond(block.requestId, "accept") },
                    ) { Text("允许", Modifier.padding(vertical = 9.dp), fontSize = 13.sp, color = Color(0xFF7DF0B0), fontWeight = FontWeight.SemiBold) }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x1FFF5D6C),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { vm.respond(block.requestId, "decline") },
                    ) { Text("拒绝", Modifier.padding(vertical = 9.dp), fontSize = 13.sp, color = Color(0xFFFF9AA4), fontWeight = FontWeight.SemiBold) }
                }
            }
        } else {
            Text(
                block.params.obj("questions")?.toString()?.take(400) ?: "",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            TextField(
                value = typing,
                onValueChange = { typing = it },
                placeholder = { Text("输入回答…") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0x2922C55E),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clickable {
                        val first = block.params.obj("questions")?.get("id")?.toString()?.trim('"') ?: "answer"
                        answers = answers + (first to typing)
                        vm.answer(block.requestId, answers)
                    },
            ) { Text("提交", Modifier.padding(horizontal = 18.dp, vertical = 8.dp), fontSize = 13.sp, color = Color(0xFF7DF0B0)) }
        }

        if (block.done) {
            Text("✓ 已处理", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun Composer(value: String, onValueChange: (String) -> Unit, busy: Boolean, onSend: () -> Unit) {
    Surface(color = Color.Transparent) {
        Row(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            TextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text("问点什么…", fontSize = 15.sp) },
                shape = RoundedCornerShape(22.dp),
                maxLines = 6,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            val enabled = busy || value.isNotBlank()
            Box(
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        if (busy) Brush.linearGradient(listOf(Color(0xFFFF6B6B), Color(0xFFD64545)))
                        else AccentGradient
                    )
                    .clickable(enabled = enabled, onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (busy) Icons.Filled.Stop else Icons.Filled.ArrowUpward,
                    contentDescription = if (busy) "停止" else "发送",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
