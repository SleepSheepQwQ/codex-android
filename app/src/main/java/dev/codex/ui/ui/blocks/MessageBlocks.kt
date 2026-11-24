package dev.codex.ui.ui.blocks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.Block
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.frame
import dev.codex.ui.ui.canvas.panel
import dev.codex.ui.ui.canvas.ruleTop
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 消息块渲染组件 —— 全部数值直接取自 codex-webui/public/style.css（px → dp/sp 1:1）。
 *
 * 性能约定：本文件零动画 —— 不使用任何 Compose 动画 API（属性动画、
 * 可见性动画、列表项动画）；展开收起只用本地 remember 状态 + if。
 *
 * 结构约定：
 *   ToolCard      = .activity-group.single（单条活动，组头隐藏）
 *   ActivityGroup = .activity-group（多条活动，34dp 组头 + 条目列表）
 *   FileChangeCard= .file-change-card（34dp 头部 #202020 + 可选 diff 正文）
 *   ThinkCard     = .activity-item.reasoning-activity（单行 10.5sp 等宽标题 + 140dp 展开区）
 */

/** .user-message：右对齐、无边框、90%（移动端）宽上限、16dp 圆角、--app-text 5% 底。 */
@Composable
fun UserBubble(block: Block.User) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
        Text(
            text = block.text,
            color = Tokens.Text,
            fontSize = Tokens.FontBody,      // 13sp
            lineHeight = Tokens.LineBody,    // calc(13px + 8px) = 21sp
            modifier = Modifier
                .widthIn(max = maxWidth * 0.9f)                 // @media(max-width:720px){max-width:90%}
                .background(
                    Tokens.UserBubbleBg,                        // color-mix(--app-text 5%, transparent)
                    RoundedCornerShape(Tokens.RadiusUserBubble), // border-radius: 16px
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),  // padding: 8px 12px
        )
    }
}

@Composable
fun AgentText(block: Block.Agent) {
    if (block.text.isEmpty()) {
        if (block.streaming) {
            Text("…", color = Tokens.Faint, fontSize = Tokens.FontBody, lineHeight = Tokens.LineBody)
        }
        return
    }
    Column(Modifier.fillMaxWidth()) {
        // 完整 GFM 渲染在 Markdown.kt，与 codex-webui 的 marked(gfm,breaks) 对齐
        MarkdownBody(block.text)
        if (block.streaming) {
            Text("▍", color = Tokens.Muted, fontSize = Tokens.FontBody, lineHeight = Tokens.LineBody)
        }
    }
}

/**
 * 思考块（.activity-item.reasoning-activity + .activity-output.reasoning-output）：
 * 单行 10.5sp 等宽标题（--faint），展开区为正文色 13sp/21sp，max-height 140px。
 */
@Composable
fun ThinkCard(block: Block.Think) {
    var open by remember(block.key) { mutableStateOf(false) }
    val label = if (block.streaming) {
        "思考中…"
    } else {
        if (block.text.isBlank()) "已思考" else "已思考 · ${block.text.length} 字"
    }

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 20.dp)   // .activity-item { min-height: 20px; padding: 0 }
                .clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // .activity-reasoning-chevron：14x14，--app-text-tertiary
            Text(
                text = if (open) "▾" else "▸",
                color = Tokens.Faint,
                fontSize = 10.sp,
                lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.width(14.dp),
            )
            Spacer(Modifier.width(4.dp))   // gap: 4px
            Text(
                text = label,
                color = Tokens.Faint,
                fontSize = Tokens.FontMeta,     // 10.5sp
                lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        if (open) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 6.dp)   // margin: 2px 0 6px
                    .heightIn(max = 140.dp)                // max-height: 140px
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = block.text.ifEmpty { "…" },
                    color = Tokens.Text,
                    fontSize = Tokens.FontBody,    // 13sp
                    lineHeight = Tokens.LineBody,  // 21sp
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * 单条活动（.activity-group.single）：组头隐藏，只有条目本身 [+ 命令输出]。
 * 文件变更类工具走 .file-change-card 的结构。
 */
@Composable
fun ToolCard(block: Block.Tool) {
    var open by remember(block.key) { mutableStateOf(false) }

    if (block.title == FILE_CHANGE_TITLE) {
        FileChangeCard(
            title = block.title,
            detail = block.detail,
            status = block.status,
            output = block.output,
            modifier = Modifier,
            expanded = open,
            onToggle = { open = !open },
        )
        return
    }

    Column(Modifier.fillMaxWidth()) {
        ActivityRow(
            block = block,
            expanded = open,
            onToggle = { open = !open },
        )
        if (open && !block.output.isNullOrBlank()) {
            ActivityOutput(block.output)
        }
    }
}

/**
 * 连续工具调用的折叠组（.activity-group）：
 *   margin-top: 11px; border-top: 1px solid --border
 *   .activity-summary: height 34px; font-size 11px; color --muted
 *   .activity-items: padding 2px 0 5px
 */
@Composable
fun ActivityGroup(items: List<Block.Tool>, groupKey: String) {
    var open by remember(groupKey) { mutableStateOf(false) }
    var expandedItem by remember(groupKey) { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 11.dp)
            .ruleTop(Tokens.Border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Tokens.ActivityH)   // 34dp
                .clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = activitySummary(items),
                color = Tokens.Muted,
                fontSize = Tokens.FontTitle,   // 11sp
                lineHeight = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (open) "收起" else "${items.size} 步",
                color = Tokens.Faint,
                fontSize = Tokens.FontMeta,    // 10.5sp
                lineHeight = 20.sp,
            )
        }

        if (open) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 5.dp),
            ) {
                for (item in items) {
                    ActivityRow(
                        block = item,
                        expanded = expandedItem == item.key,
                        onToggle = {
                            expandedItem = if (expandedItem == item.key) null else item.key
                        },
                    )
                }
            }
        }
    }
}

/**
 * 文件变更卡（.file-change-card）：
 *   margin-top: 11px; border: 1px --border; border-radius: 9px
 *   .file-change-head: height 34px; padding 0 10px; background #202020; font 10.5px mono
 *   diff 正文（.file-change-output-item pre）：padding 8px 10px; border-top 1px; font 11px/17px mono
 */
@Composable
fun FileChangeCard(
    title: String,
    detail: String,
    status: String,
    output: String?,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    onToggle: () -> Unit = {},
) {
    val failed = isFailure(status)
    val canExpand = !output.isNullOrBlank()

    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 11.dp)
            .clip(RoundedCornerShape(Tokens.RadiusCard))   // 9dp
            .frame(Tokens.Border)
            // border-box：1dp 描边占内容区内侧，头部底色不能盖住上边框
            .padding(1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Tokens.ActivityH)                  // 34dp
                .background(Tokens.Sidebar)                // #202020
                .clickable(enabled = canExpand, onClick = onToggle)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = Tokens.Text,                       // .file-change-head strong
                fontSize = Tokens.FontMeta,                // 10.5sp
                lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.W500,              // font-weight: 550
                maxLines = 1,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = detail,
                color = Tokens.Muted,
                fontSize = Tokens.FontMeta,
                lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (failed) "×" else "✓",
                color = if (failed) Tokens.Danger else Tokens.Success,
                fontSize = 12.sp,
                lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace,
            )
        }

        if (expanded && canExpand) {
            Text(
                text = output.orEmpty(),
                color = Tokens.Text,
                fontSize = 11.sp,
                lineHeight = 17.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .ruleTop(Tokens.BorderStrong)          // border-top: 1px --app-border-default
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

/* ---------- 活动条目（.activity-item） ---------- */

/**
 * .activity-item:
 *   grid-template-columns: 20px minmax(0,1fr) 18px; column-gap: 8px
 *   min-height: 34px; padding: 5px 7px; border-radius: 7px
 *   .activity-name: font 10.5px mono --text
 *   .activity-detail: font 9.5px mono --faint（与 name 同一行）
 */
@Composable
private fun ActivityRow(
    block: Block.Tool,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val failed = isFailure(block.status)
    val settled = isSuccess(block.status)
    val tint = when {
        failed -> Tokens.Danger
        settled -> Tokens.Success
        else -> Tokens.Muted
    }
    val canExpand = !block.output.isNullOrBlank()

    val copy = buildAnnotatedString {
        append(block.title)                     // .activity-name：--app-text
        if (block.detail.isNotBlank()) {
            append("  ")
            pushStyle(
                SpanStyle(
                    color = Tokens.Faint,       // .activity-detail：--faint
                    fontSize = Tokens.FontTiny, // 9.5sp
                )
            )
            append(block.detail)
            pop()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Tokens.ActivityH)   // 34dp
            .clip(RoundedCornerShape(Tokens.RadiusRow))  // 7dp
            .clickable(enabled = canExpand, onClick = onToggle)
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 第 1 列：20dp 状态/展开位（webui 放 .activity-motion 图标，这里用字形代替）
        Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) {
            Text(
                text = when {
                    canExpand && expanded -> "▾"
                    canExpand -> "▸"
                    else -> "•"
                },
                color = tint,
                fontSize = 11.sp,
                lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        Spacer(Modifier.width(8.dp))
        // 第 2 列：name + detail（1fr）
        Text(
            text = copy,
            color = Tokens.Text,
            fontSize = Tokens.FontMeta,     // 10.5sp
            lineHeight = 20.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        // 第 3 列：18dp 结果位（.activity-result）
        Box(Modifier.width(18.dp), contentAlignment = Alignment.CenterEnd) {
            Text(
                text = when {
                    failed -> "×"
                    settled -> "✓"
                    else -> ""
                },
                color = tint,
                fontSize = 12.sp,
                lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.End,
            )
        }
    }
}

/**
 * .activity-output:
 *   margin: 0 7px 7px 35px; padding: 9px; border-radius: 7px; border: 1px --border
 *   background: #111; font: 10.5px/1.55 var(--mono); max-height: 220px
 */
@Composable
private fun ActivityOutput(output: String) {
    Text(
        text = output,
        color = Tokens.Text,
        fontSize = Tokens.FontMeta,          // 10.5sp
        lineHeight = 16.275.sp,              // 10.5 * 1.55
        fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 35.dp, end = 7.dp, bottom = 7.dp)
            .clip(RoundedCornerShape(Tokens.RadiusRow))  // 7dp
            .panel(Tokens.CodeBg, Tokens.Border)         // #111 + 1dp --border
            .heightIn(max = 220.dp)                      // max-height: 220px（含 padding）
            .padding(9.dp)
            .verticalScroll(rememberScrollState()),
    )
}

private const val FILE_CHANGE_TITLE = "编辑文件"

private fun isFailure(status: String): Boolean {
    val s = status.lowercase()
    return s == "failed" || s == "declined" || s == "error"
}

private fun isSuccess(status: String): Boolean {
    val s = status.lowercase()
    return s == "completed" || s == "succeeded" || s == "done"
}

/** 组头聚合文案（webui 的 activity-summary 文案由 activity 聚合器生成，这里按工具类型计数）。 */
private fun activitySummary(items: List<Block.Tool>): String {
    val shells = items.count { it.title == "Shell" }
    val edits = items.count { it.title == FILE_CHANGE_TITLE }
    val others = items.size - shells - edits
    val parts = buildList {
        if (shells > 0) add("运行 $shells 条命令")
        if (edits > 0) add("编辑 $edits 个文件")
        if (others > 0) add("$others 个操作")
    }
    return if (parts.isEmpty()) "工具调用" else parts.joinToString(" · ")
}

/* ---------- 审批 / 提问卡片（结构沿用，数值未纳入本次 CSS 对齐范围） ---------- */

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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .panel(Tokens.Surface, Tokens.Warning.copy(alpha = 0.35f)),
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
                    color = Tokens.Text,
                    fontSize = Tokens.FontBody,
                    lineHeight = Tokens.LineBody,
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
                                color = Tokens.Faint,
                                fontSize = Tokens.FontBody,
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
                            focusedTextColor = Tokens.Text,
                            unfocusedTextColor = Tokens.Text,
                            focusedPlaceholderColor = Tokens.Faint,
                            unfocusedPlaceholderColor = Tokens.Faint,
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
                    color = Tokens.Muted,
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
                    color = Tokens.Muted,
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
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(Tokens.RadiusChip))
            .panel(
                if (enabled) tint.copy(alpha = 0.14f) else Tokens.SurfaceHigh,
                if (enabled) tint.copy(alpha = 0.45f) else Tokens.Border,
            )
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (enabled) tint else Tokens.Faint,
            fontSize = Tokens.FontBody,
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
