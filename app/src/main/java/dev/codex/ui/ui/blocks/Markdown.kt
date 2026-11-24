package dev.codex.ui.ui.blocks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.ui.Tokens

/**
 * 按 codex-webui 的渲染管线对齐（public/rendering.js）：
 * 它用 `marked.parse(text, {gfm:true, breaks:true})`，产出标准 GFM 块。
 * 这里按 marked 的块级类型一一映射，不自己发明结构：
 *
 *   块级：code fence / heading(1-6) / ul / ol / blockquote / hr / paragraph
 *   行内：code / strong / em / del / link
 *
 * 不支持的（表格、图片、KaTeX）降级为纯文本，与 marked 的 tag 白名单一致。
 */
private sealed interface MdBlock {
    data class Paragraph(val text: String) : MdBlock
    data class Code(val lang: String, val body: String) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class ListItem(val ordered: Boolean, val number: Int, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data object Rule : MdBlock
}

private val headingLine = Regex("^(#{1,6})\\s+(.*)$")
private val ulLine = Regex("^(\\s*)[-*+]\\s+(.*)$")
private val olLine = Regex("^(\\s*)(\\d+)[.)]\\s+(.*)$")
private val hrLine = Regex("^\\s{0,3}([-*_])\\1{2,}\\s*$")
private val quoteLine = Regex("^\\s*>\\s?(.*)$")

private fun parseBlocks(raw: String): List<MdBlock> {
    val out = mutableListOf<MdBlock>()
    val lines = raw.replace("\r\n", "\n").split('\n')
    val para = StringBuilder()
    var i = 0

    fun flushPara() {
        if (para.isNotBlank()) out += MdBlock.Paragraph(para.toString().trimEnd())
        para.clear()
    }

    while (i < lines.size) {
        val line = lines[i]

        // 围栏代码
        if (line.trimStart().startsWith("```")) {
            flushPara()
            val lang = line.trim().removePrefix("```").trim()
            val body = StringBuilder()
            i++
            var closed = false
            while (i < lines.size) {
                if (lines[i].trimStart().startsWith("```")) {
                    closed = true
                    i++
                    break
                }
                body.appendLine(lines[i])
                i++
            }
            // 流式时未闭合：仍按代码块渲染（marked 同样会输出 pre）
            out += MdBlock.Code(lang, body.toString().trimEnd('\n'))
            if (!closed) break
            continue
        }

        if (line.isBlank()) {
            flushPara()
            i++
            continue
        }

        val heading = headingLine.find(line)
        if (heading != null) {
            flushPara()
            out += MdBlock.Heading(heading.groupValues[1].length, heading.groupValues[2])
            i++
            continue
        }

        if (hrLine.matches(line)) {
            flushPara()
            out += MdBlock.Rule
            i++
            continue
        }

        val ul = ulLine.find(line)
        if (ul != null) {
            flushPara()
            out += MdBlock.ListItem(ordered = false, number = 0, text = ul.groupValues[2])
            i++
            continue
        }

        val ol = olLine.find(line)
        if (ol != null) {
            flushPara()
            out += MdBlock.ListItem(
                ordered = true,
                number = ol.groupValues[2].toIntOrNull() ?: 1,
                text = ol.groupValues[3],
            )
            i++
            continue
        }

        val quote = quoteLine.find(line)
        if (quote != null) {
            flushPara()
            out += MdBlock.Quote(quote.groupValues[1])
            i++
            continue
        }

        if (para.isNotEmpty()) para.append('\n')
        para.append(line)
        i++
    }
    flushPara()
    return out
}

@Composable
fun MarkdownBody(text: String) {
    val blocks = remember(text) { parseBlocks(text) }
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (block in blocks) {
            when (block) {
                is MdBlock.Paragraph -> Text(
                    text = inline(block.text),
                    color = Tokens.TextPrimary,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    modifier = Modifier.fillMaxWidth(),
                )

                is MdBlock.Code -> CodeFence(block)

                is MdBlock.Heading -> Text(
                    text = inline(block.text),
                    color = Tokens.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = when (block.level) {
                        1 -> 21.sp
                        2 -> 19.sp
                        3 -> 17.sp
                        else -> 16.sp
                    },
                    lineHeight = 28.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )

                is MdBlock.ListItem -> Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp),
                ) {
                    Text(
                        if (block.ordered) "${block.number}." else "•",
                        color = Tokens.TextSecondary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier.width(22.dp),
                    )
                    Text(
                        text = inline(block.text),
                        color = Tokens.TextPrimary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is MdBlock.Quote -> Row(
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(vertical = 2.dp),
                ) {
                    Box(
                        Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(Tokens.HairlineStrong)
                    )
                    Text(
                        text = inline(block.text),
                        color = Tokens.TextSecondary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp),
                    )
                }

                MdBlock.Rule -> HorizontalDivider(color = Tokens.Hairline)
            }
        }
    }
}

@Composable
private fun CodeFence(block: MdBlock.Code) {
    Surface(
        color = Color(0xFF131316),
        shape = RoundedCornerShape(Tokens.RadiusCard),
        border = BorderStroke(1.dp, Tokens.HairlineStrong),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            if (block.lang.isNotBlank()) {
                Text(
                    block.lang,
                    color = Tokens.TextTertiary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 14.dp, top = 8.dp),
                )
            }
            Text(
                text = block.body.ifBlank { " " },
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
}

/** 行内：`code` / **strong** / *em* / ~~del~~ / [text](url)。 */
private fun inline(raw: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < raw.length) {
        val c = raw[i]

        if (c == '`') {
            val end = raw.indexOf('`', i + 1)
            if (end > i) {
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = Tokens.SurfaceHigh,
                        color = Tokens.Accent,
                        fontSize = 14.sp,
                    )
                )
                append(raw.substring(i + 1, end))
                pop()
                i = end + 1
                continue
            }
        }

        if (c == '*' && i + 1 < raw.length && raw[i + 1] == '*') {
            val end = raw.indexOf("**", i + 2)
            if (end > i) {
                pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                append(raw.substring(i + 2, end))
                pop()
                i = end + 2
                continue
            }
        }

        if (c == '~' && i + 1 < raw.length && raw[i + 1] == '~') {
            val end = raw.indexOf("~~", i + 2)
            if (end > i) {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                append(raw.substring(i + 2, end))
                pop()
                i = end + 2
                continue
            }
        }

        if (c == '*') {
            val end = raw.indexOf('*', i + 1)
            if (end > i + 1) {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(raw.substring(i + 1, end))
                pop()
                i = end + 1
                continue
            }
        }

        if (c == '[') {
            val close = raw.indexOf(']', i + 1)
            if (close > i && close + 1 < raw.length && raw[close + 1] == '(') {
                val urlEnd = raw.indexOf(')', close + 2)
                if (urlEnd > close) {
                    val label = raw.substring(i + 1, close)
                    pushStyle(
                        SpanStyle(
                            color = Color(0xFF9BB9E5),
                            textDecoration = TextDecoration.Underline,
                        )
                    )
                    append(label)
                    pop()
                    i = urlEnd + 1
                    continue
                }
            }
        }

        append(c)
        i++
    }
}
