package dev.codex.ui.ui.blocks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.Block
import dev.codex.ui.ui.Tokens
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 消息块渲染组件（Hermes-Relay 暗色风格）。
 *
 * 性能约定：本文件零动画 —— 不使用任何 Compose 动画 API（属性动画、
 * 可见性动画、列表项动画）；展开收起只用本地 remember 状态 + if。
 * 助手正文不做 Markdown 解析，直接渲染纯文本。
 */

private val UserBubbleGradient = Brush.linearGradient(
    colors = listOf(Tokens.Accent, Tokens.AccentViolet),
)

/** 用户消息：右对齐渐变气泡，尾部右下角收窄。 */
@Composable
fun UserBubble(block: Block.User) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = Tokens.RadiusBubble,
                        topEnd = Tokens.RadiusBubble,
                        bottomEnd = Tokens.RadiusBubbleTail,
                        bottomStart = Tokens.RadiusBubble,
                    )
                )
                .background(UserBubbleGradient)
                .padding(horizontal = Tokens.ScreenPadding, vertical = Tokens.CardPaddingV),
        ) {
            Text(
                text = block.text,
                color = Tokens.Bg,
                fontSize = Tokens.FontBody,
                lineHeight = Tokens.FontBodyLine,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** 助手消息：左对齐无气泡，全文纯文本渲染。 */
@Composable
fun AgentText(block: Block.Agent) {
    if (block.text.isEmpty()) {
        if (block.streaming) {
            Text("…", color = Tokens.TextTertiary, fontSize = Tokens.FontBody)
        }
        return
    }
    val nodes = remember(block.key, block.text) { parseMarkdown(block.text) }
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        nodes.forEach { node ->
            when (node) {
                is MdNode.Prose -> if (node.text.isNotBlank()) {
                    Text(
                        text = prose(node.text),
                        color = Tokens.TextPrimary,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                is MdNode.Code -> CodeBlock(node.body)
            }
        }
        if (block.streaming) {
            Text("▍", color = Tokens.TextTertiary, fontSize = 12.sp)
        }
    }
}

/** markdown 的最小可用分块：围栏代码单独成块，其余走行内样式。 */
private sealed interface MdNode {
    data class Prose(val text: String) : MdNode
    data class Code(val body: String) : MdNode
}

private val headingRe = Regex("^(#{1,3})\\s+")

private fun parseMarkdown(raw: String): List<MdNode> {
    val out = mutableListOf<MdNode>()
    val sb = StringBuilder()
    var i = 0
    while (i < raw.length) {
        if (raw.startsWith("```", i)) {
            if (sb.isNotEmpty()) {
                out += MdNode.Prose(sb.toString())
                sb.clear()
            }
            val lineEnd = raw.indexOf('\n', i + 3)
            val bodyStart = if (lineEnd > 0) lineEnd + 1 else i + 3
            val close = raw.indexOf("```", bodyStart)
            if (close < 0) {
                // 流式过程中代码块尚未闭合：其余内容都按代码显示
                out += MdNode.Code(raw.substring(bodyStart))
                return out
            }
            out += MdNode.Code(raw.substring(bodyStart, close).trimEnd('\n'))
            i = close + 3
            while (i < raw.length && raw[i] == '\n') i++
            continue
        }
        sb.append(raw[i])
        i++
    }
    if (sb.isNotEmpty()) out += MdNode.Prose(sb.toString())
    return out
}

private fun prose(raw: String): AnnotatedString = buildAnnotatedString {
    val lines = raw.split('\n')
    lines.forEachIndexed { index, line ->
        if (index > 0) append('\n')
        val heading = headingRe.find(line)
        if (heading != null) {
            val level = heading.groupValues[1].length
            pushStyle(
                SpanStyle(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (level == 1) 20.sp else 18.sp,
                )
            )
            appendInline(line.substring(heading.value.length))
            pop()
        } else {
            appendInline(line)
        }
    }
}

private fun AnnotatedString.Builder.appendInline(line: String) {
    var i = 0
    while (i < line.length) {
        val c = line[i]
        if (c == '`') {
            val end = line.indexOf('`', i + 1)
            if (end > i) {
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = Tokens.SurfaceHigh,
                        color = Tokens.Accent,
                        fontSize = 14.sp,
                    )
                )
                append(line.substring(i + 1, end))
                pop()
                i = end + 1
                continue
            }
        }
        if (c == '*' && i + 1 < line.length && line[i + 1] == '*') {
            val end = line.indexOf("**", i + 2)
            if (end > i) {
                pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                append(line.substring(i + 2, end))
                pop()
                i = end + 2
                continue
            }
        }
        append(c)
        i++
    }
}

@Composable
private fun CodeBlock(body: String) {
    Surface(
        // 比页面底色略亮（webui 用 #111 对 #141414 页面），否则代码块和正文糊在一起
        color = Color(0xFF131316),
        shape = RoundedCornerShape(Tokens.RadiusCard),
        border = BorderStroke(1.dp, Tokens.HairlineStrong),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = body.ifBlank { " " },
            fontFamily = FontFamily.Monospace,
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
            color = Color(0xFFD7D7D2),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

/** 思考卡片：等宽标题栏点击展开，正文最多 40 行。 */
@Composable
fun ThinkCard(block: Block.Think) {
    var open by remember(block.key) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(Tokens.RadiusCard),
        color = Tokens.Surface,
        border = BorderStroke(1.dp, Tokens.Hairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = Tokens.CardPaddingH,
                vertical = Tokens.CardPaddingV,
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { open = !open },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(
                    modifier = Modifier
                        .size(width = 3.dp, height = 14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Tokens.AccentViolet)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (block.streaming) {
                        "思考中…"
                    } else {
                        "已思考 · ${block.text.length} 字"
                    },
                    color = Tokens.TextSecondary,
                    fontSize = Tokens.FontMeta,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (open) "−" else "+",
                    color = Tokens.TextTertiary,
                    fontSize = Tokens.FontMeta,
                    fontFamily = FontFamily.Monospace,
                )
            }

            if (open) {
                Text(
                    text = block.text.ifEmpty { "…" },
                    color = Tokens.TextSecondary,
                    fontSize = Tokens.FontSmall,
                    lineHeight = Tokens.FontSmallLine,
                    fontStyle = FontStyle.Italic,
                    maxLines = 40,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, start = 11.dp),
                )
            }
        }
    }
}

/** 工具调用卡片：状态点 + 标题 + 等宽状态，可展开查看等宽输出。 */
@Composable
fun ToolCard(block: Block.Tool) {
    var open by remember(block.key) { mutableStateOf(false) }

    val status = block.status.lowercase()
    val tint = when (status) {
        "completed", "succeeded" -> Tokens.Success
        "failed", "declined" -> Tokens.Danger
        else -> Tokens.Accent
    }
    val canExpand = !block.output.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(Tokens.RadiusCard),
        color = Tokens.Surface,
        border = BorderStroke(1.dp, Tokens.Hairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = canExpand) { open = !open }
                .padding(
                    horizontal = Tokens.CardPaddingH,
                    vertical = Tokens.CardPaddingV,
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(tint)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = block.title,
                    color = Tokens.TextPrimary,
                    fontSize = Tokens.FontSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = block.status,
                    color = tint,
                    fontSize = Tokens.FontMeta,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )
            }

            if (block.detail.isNotBlank()) {
                Text(
                    text = block.detail,
                    color = Tokens.TextTertiary,
                    fontSize = Tokens.FontMeta,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 5.dp),
                )
            }

            if (open && canExpand) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 9.dp),
                    thickness = 1.dp,
                    color = Tokens.Hairline,
                )
                Text(
                    text = block.output.orEmpty(),
                    color = Tokens.TextSecondary,
                    fontSize = Tokens.FontMeta,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 40,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * 审批 / 提问卡片。
 * - requestApproval：显示命令或参数摘要，允许 / 拒绝两个回调。
 * - requestUserInput：显示问题 + 输入框，提交回调 (questionId -> 文本)。
 */
@Composable
fun ApprovalCard(
    block: Block.Ask,
    onDecision: (Int, String) -> Unit,
    onAnswer: (Int, Map<String, String>) -> Unit,
) {
    val isQuestion = block.method.contains("requestUserInput")
    val isFileChange = block.method.contains("fileChange")
    var answer by remember(block.key) { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(Tokens.RadiusCard),
        color = Tokens.Surface,
        border = BorderStroke(1.dp, Tokens.Warning.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = Tokens.CardPaddingH,
                vertical = Tokens.CardPaddingV,
            )
        ) {
            Text(
                text = when {
                    isQuestion -> "需要你回答"
                    isFileChange -> "要修改文件，确认吗？"
                    else -> "需要你确认"
                },
                color = Tokens.Warning,
                fontSize = Tokens.FontTitle,
                fontWeight = FontWeight.SemiBold,
            )

            if (isQuestion) {
                Text(
                    text = questionText(block.params),
                    color = Tokens.TextPrimary,
                    fontSize = Tokens.FontSmall,
                    lineHeight = Tokens.FontSmallLine,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )

                if (!block.done) {
                    TextField(
                        value = answer,
                        onValueChange = { answer = it },
                        placeholder = {
                            Text(
                                text = "输入回答…",
                                color = Tokens.TextTertiary,
                                fontSize = Tokens.FontSmall,
                            )
                        },
                        shape = RoundedCornerShape(Tokens.RadiusField),
                        maxLines = 4,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Tokens.SurfaceHigh,
                            unfocusedContainerColor = Tokens.SurfaceHigh,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = Tokens.Accent,
                            focusedTextColor = Tokens.TextPrimary,
                            unfocusedTextColor = Tokens.TextPrimary,
                            focusedPlaceholderColor = Tokens.TextTertiary,
                            unfocusedPlaceholderColor = Tokens.TextTertiary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    )
                    ActionButton(
                        label = "提交",
                        tint = Tokens.Success,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        enabled = answer.isNotBlank(),
                        onClick = {
                            onAnswer(
                                block.requestId,
                                mapOf(questionId(block.params) to answer.trim()),
                            )
                        },
                    )
                }
            } else {
                Text(
                    text = approvalText(block.params),
                    color = Tokens.TextSecondary,
                    fontSize = Tokens.FontMeta,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 10,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )

                if (!block.done) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ActionButton(
                            label = "允许",
                            tint = Tokens.Success,
                            modifier = Modifier.weight(1f),
                            onClick = { onDecision(block.requestId, "accept") },
                        )
                        ActionButton(
                            label = "拒绝",
                            tint = Tokens.Danger,
                            modifier = Modifier.weight(1f),
                            onClick = { onDecision(block.requestId, "decline") },
                        )
                    }
                }
            }

            if (block.done) {
                Text(
                    text = "✓ 已处理",
                    color = Tokens.TextSecondary,
                    fontSize = Tokens.FontMeta,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

/** 卡片内的扁平按钮，无高度动画。 */
@Composable
private fun ActionButton(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(Tokens.RadiusChip)
    Surface(
        shape = shape,
        color = if (enabled) tint.copy(alpha = 0.14f) else Tokens.SurfaceHigh,
        border = BorderStroke(
            1.dp,
            if (enabled) tint.copy(alpha = 0.45f) else Tokens.Hairline,
        ),
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (enabled) tint else Tokens.TextTertiary,
            fontSize = Tokens.FontSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
        )
    }
}

// ---- params 取值辅助（只读，避免依赖具体服务端字段细节） ----

private fun JsonObject.strField(key: String): String? =
    (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" }

/** requestUserInput 的 questions 既可能是数组也可能是单个对象。 */
private fun askQuestion(params: JsonObject): JsonObject? = when (val questions = params["questions"]) {
    is JsonArray -> questions.firstOrNull() as? JsonObject
    is JsonObject -> questions
    else -> null
}

private fun questionText(params: JsonObject): String {
    val question = askQuestion(params)
    return question?.strField("question")
        ?: question?.strField("text")
        ?: question?.strField("header")
        ?: params.toString().take(600)
}

private fun questionId(params: JsonObject): String =
    askQuestion(params)?.strField("id") ?: "answer"

private fun approvalText(params: JsonObject): String =
    params.strField("command")
        ?: (params["item"] as? JsonObject)?.strField("command")
        ?: params.toString().take(600)
