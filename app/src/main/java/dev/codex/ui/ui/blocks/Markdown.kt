package dev.codex.ui.ui.blocks

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import dev.codex.ui.ui.canvas.ruleEnd
import dev.codex.ui.ui.canvas.ruleBottom
import dev.codex.ui.ui.webui.roundFrame
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.Rule
import dev.codex.ui.ui.canvas.panel
import java.io.File

/**
 * 按 codex-webui 的渲染管线对齐（public/rendering.js）：
 * 它用 `marked.parse(text, {gfm:true, breaks:true})`，产出标准 GFM 块。
 * 这里按 marked 的块级类型一一映射，不自己发明结构：
 *
 *   块级：code fence / heading(1-6) / ul / ol / blockquote / hr / paragraph
 *   行内：code / strong / em / del / link
 *
 * 图片按 WebUI 的 standalone image block 渲染；KaTeX 仍降级为纯文本。
 *
 * 垂直间距全部照抄 style.css 的 margin（px → dp 1:1），并按 CSS 的
 * margin collapsing 折叠相邻块（取两者较大值）：
 *   p          margin: 0 0 11px          (.6875rem)
 *   pre        margin-block: 14px
 *   h1..h6     margin: 20px 0 10px
 *   blockquote margin: 0 0 8px
 *   hr         margin: 28px 0            (+ hr + * { margin-top: 0 })
 *   ul/ol      margin: 0                 (li + li { margin-top: 8px })
 */
private sealed interface MdBlock {
    data class Paragraph(val text: String) : MdBlock
    data class Code(val lang: String, val body: String) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class ListItem(val ordered: Boolean, val number: Int, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data object Rule : MdBlock
    data class Table(val header: List<String>, val rows: List<List<String>>) : MdBlock
    data class Image(val alt: String, val source: String) : MdBlock
}

private val headingLine = Regex("""^(#{1,6})\s+(.*)$""")
private val ulLine = Regex("""^(\s*)[-*+]\s+(.*)$""")
private val olLine = Regex("""^(\s*)(\d+)[.)]\s+(.*)$""")
private val hrLine = Regex("""^\s{0,3}([-*_])\1{2,}\s*$""")
private val quoteLine = Regex("""^\s*>\s?(.*)$""")
private val imageToken = Regex("""!\[([^\]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)""")
private val codexFileCitation = Regex(""":codex-file-citation\{([^}\r\n]*)}""", RegexOption.IGNORE_CASE)
private val citationPathAttribute = Regex("""\bpath\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s}]+))""")
private val localFileReference = Regex("""^((?:/|~/|\./|\.\./|[A-Za-z]:[\\/])[^?#]*?)(?::(\d+)(?:-(\d+))?)?$""")

/* ---------- CSS margin 表（px → dp，1:1） ---------- */

private fun MdBlock.marginTop(): Dp = when (this) {
    is MdBlock.Paragraph -> 0.dp      // .message-text p { margin: 0 0 .6875rem }
    is MdBlock.Code -> 14.dp          // .message-text pre { margin-block: 14px }
    is MdBlock.Heading -> 20.dp       // h* { margin: 20px 0 10px }
    is MdBlock.ListItem -> 0.dp       // ul/ol { margin: 0 }
    is MdBlock.Quote -> 0.dp          // blockquote { margin: 0 0 8px }
    is MdBlock.Table -> 14.dp         // table { margin: .7em 0 }
    is MdBlock.Image -> 14.dp
    MdBlock.Rule -> 28.dp             // hr { margin: 28px 0 }
}

private fun MdBlock.marginBottom(): Dp = when (this) {
    is MdBlock.Paragraph -> 11.dp
    is MdBlock.Code -> 14.dp
    is MdBlock.Heading -> 10.dp
    is MdBlock.ListItem -> 0.dp
    is MdBlock.Quote -> 8.dp
    is MdBlock.Table -> 14.dp
    is MdBlock.Image -> 14.dp
    MdBlock.Rule -> 0.dp
}

/**
 * CSS 相邻 margin 会折叠成 max(a,b)；`hr + *` 额外把下一个块的 margin-top 归零。
 * `li + li` 是同级选择器，固定 8px，不参与折叠。
 */
private fun withMargins(blocks: List<MdBlock>): List<Pair<MdBlock, Dp>> {
    val out = ArrayList<Pair<MdBlock, Dp>>(blocks.size)
    for (i in blocks.indices) {
        val cur = blocks[i]
        val top = when {
            i == 0 -> 0.dp                                   // > *:first-child { margin-top: 0 }
            blocks[i - 1] is MdBlock.Rule -> 0.dp            // .message-text hr + *
            cur is MdBlock.ListItem && blocks[i - 1] is MdBlock.ListItem -> 8.dp   // li + li
            // > p:has(+ul), > p:has(+ol) { margin-bottom: .625rem }
            cur is MdBlock.ListItem && blocks[i - 1] is MdBlock.Paragraph -> 10.dp
            // > ul + p, > ol + p { margin-top: 1rem }
            cur is MdBlock.Paragraph && blocks[i - 1] is MdBlock.ListItem -> 16.dp
            else -> maxOf(blocks[i - 1].marginBottom(), cur.marginTop())
        }
        out += cur to top
    }
    return out
}


private val tableSep = Regex("^\\|?[\\s:|-]+\\|?$")

private fun splitTableRow(line: String): List<String> =
    line.trim().trim('|').split('|').map { it.trim() }

private fun expandFileCitations(source: String): String =
    codexFileCitation.replace(source) { match ->
        val attributes = match.groupValues[1]
        val path = citationPathAttribute.find(attributes)
            ?.groupValues
            ?.drop(1)
            ?.firstOrNull { it.isNotBlank() }
            .orEmpty()
        if (path.isBlank()) {
            match.value
        } else {
            val label = path.substringAfterLast('/').ifBlank { path }
            "[$label]($path)"
        }
    }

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

        val images = imageToken.findAll(line).toList()
        if (images.isNotEmpty()) {
            flushPara()
            var cursor = 0
            images.forEach { match ->
                val before = line.substring(cursor, match.range.first).trim()
                if (before.isNotEmpty()) out += MdBlock.Paragraph(before)
                out += MdBlock.Image(
                    alt = match.groupValues[1],
                    source = match.groupValues[2],
                )
                cursor = match.range.last + 1
            }
            val after = line.substring(cursor).trim()
            if (after.isNotEmpty()) para.append(after)
            i++
            continue
        }

        // GFM 表格：| a | b |  +  | --- | --- |
        if (line.trimStart().startsWith("|") && i + 1 < lines.size && tableSep.matches(lines[i + 1].trim())) {
            flushPara()
            val header = splitTableRow(line)
            val rows = mutableListOf<List<String>>()
            i += 2
            while (i < lines.size && lines[i].trimStart().startsWith("|")) {
                rows += splitTableRow(lines[i])
                i++
            }
            out += MdBlock.Table(header, rows)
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
fun MarkdownBody(text: String, cwd: String = "") {
    val blocks = remember(text) { parseBlocks(expandFileCitations(text)) }
    val rows = remember(blocks) { withMargins(blocks) }

    Column(Modifier.fillMaxWidth()) {
        for ((block, top) in rows) {
            if (top > 0.dp) Spacer(Modifier.height(top))
            when (block) {
                is MdBlock.Paragraph -> Text(
                    text = inline(block.text, cwd),
                    color = Tokens.Text,
                    fontSize = Tokens.FontBody,
                    lineHeight = Tokens.LineBody,
                    modifier = Modifier.fillMaxWidth(),
                )

                is MdBlock.Code -> CodeFence(block)

                is MdBlock.Table -> TableBlock(block, cwd)

                is MdBlock.Image -> MarkdownImage(block.source, block.alt, cwd = cwd)

                is MdBlock.Heading -> Text(
                    text = inline(block.text, cwd),
                    color = Tokens.Text,
                    fontWeight = FontWeight.SemiBold, // font-weight: 600
                    fontSize = when (block.level) {
                        1 -> 24.sp                    // h1 { font-size: 24px }
                        2 -> 20.sp                    // h2 { font-size: 20px }
                        3, 4 -> 17.sp                 // h3,h4 { font-size: 17px }
                        else -> 15.sp                 // h5,h6 { font-size: 15px }
                    },
                    lineHeight = when (block.level) {
                        1 -> 30.sp                    // line-height: 1.25
                        2 -> 25.sp
                        3, 4 -> 22.sp                 // h3,h4 { line-height: 22px }
                        else -> 20.sp                 // h5,h6 { line-height: 20px }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                is MdBlock.ListItem -> Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = if (block.ordered) "${block.number}." else "•",
                        color = Tokens.Text,
                        fontSize = Tokens.FontBody,
                        lineHeight = Tokens.LineBody,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.End,
                        // ul/ol { padding-inline-start: 1.3125rem } = 21px
                        modifier = Modifier
                            .width(21.dp)
                            .padding(end = 5.dp),
                    )
                    Text(
                        text = inline(block.text, cwd),
                        color = Tokens.Text,
                        fontSize = Tokens.FontBody,
                        lineHeight = Tokens.LineBody,
                        // li { padding-inline-start: .125rem } = 2px
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 2.dp),
                    )
                }

                is MdBlock.Quote -> Row(
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        // blockquote { padding: 8px 0 8px 24px }
                        .padding(vertical = 8.dp),
                ) {
                    Box(
                        Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(Tokens.BorderStrong),
                    )
                    Spacer(Modifier.width(20.dp)) // 24px padding-left 扣掉 4px 竖条
                    Text(
                        text = inline(block.text, cwd),
                        color = Tokens.Text,
                        fontSize = Tokens.FontBody,
                        lineHeight = Tokens.LineQuote, // line-height: 24px
                        modifier = Modifier.weight(1f),
                    )
                }

                MdBlock.Rule -> Rule(color = Tokens.BorderStrong)
            }
        }
    }
}

/**
 * .message-text pre:
 *   padding: 12px 14px; border: 1px solid var(--border); border-radius: 9px; background: #111
 *   pre code: font: 12px/20px var(--mono); color: inherit
 * webui 不在代码块上渲染语言标签（rendering.js 只写 class="language-x"），这里也不画。
 */

/** .message-text table{width:100%;border-collapse:collapse;font-size:12px} th,td{padding:6px 8px;border:1px solid var(--border)} th{background:#242424} */
@Composable
private fun TableBlock(block: MdBlock.Table, cwd: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .roundFrame(Tokens.Border, 0.dp)
    ) {
        TableRow(block.header, header = true, columns = block.header.size, cwd = cwd)
        block.rows.forEach { cells ->
            TableRow(cells, header = false, columns = block.header.size, cwd = cwd)
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, header: Boolean, columns: Int, cwd: String) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        for (c in 0 until columns) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (header) Tokens.Surface else Color.Transparent)
                    // th,td{border:1px solid var(--border)} —— 单元格右边线 + 底线
                    .ruleEnd(Tokens.Border)
                    .ruleBottom(Tokens.Border)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    inline(cells.getOrNull(c) ?: "", cwd),
                    color = Tokens.Text,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun CodeFence(block: MdBlock.Code) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Tokens.RadiusCode))
            .panel(Tokens.CodeBg, Tokens.Border)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = block.body.ifBlank { " " },
            fontFamily = FontFamily.Monospace,
            fontSize = Tokens.FontCode,     // 12sp
            lineHeight = Tokens.LineCode,   // 20sp
            color = Tokens.Text,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
    }
}

/**
 * 行内：`code` / **strong** / *em* / ~~del~~ / [text](url)。
 *
 * CSS .message-text code 是 12px 等宽 + padding 1px 6px + radius 6px。
 * Compose 的 AnnotatedString 只能给 span 上色/换字体，画不出 span 级的内边距与圆角，
 * 这里保留字号（12sp）与底色（--app-hover），内边距/圆角由外层排版近似（见交付说明）。
 */
private fun inline(raw: String, cwd: String = ""): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < raw.length) {
        val c = raw[i]

        if (c == '`') {
            val end = raw.indexOf('`', i + 1)
            if (end > i) {
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = Tokens.Hover,
                        color = Tokens.Text,
                        fontSize = Tokens.FontCode, // font-size: .92em ≈ 12px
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
                // <strong> 的浏览器默认值是 bolder → 700
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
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
                    val url = raw.substring(close + 2, urlEnd).trim()
                    val resolvedUrl = localFileUrl(url, cwd) ?: url
                    // .message-text a { color: var(--app-link); text-decoration: none }
                    // 可点击：LinkAnnotation 由 Compose 交给系统打开
                    pushLink(
                        LinkAnnotation.Url(
                            url = resolvedUrl,
                            styles = TextLinkStyles(style = SpanStyle(color = Tokens.Link)),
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

private fun localFileUrl(value: String, cwd: String): String? {
    var normalized = value.trim().removePrefix("sandbox:")
    if (normalized.startsWith("file://", ignoreCase = true)) return normalized
    normalized = normalized.removePrefix("file:")
    val match = localFileReference.matchEntire(normalized) ?: return null
    val path = match.groupValues[1]
        .replace("~", System.getProperty("user.home").orEmpty())
    val resolved = if (File(path).isAbsolute || cwd.isBlank()) {
        path
    } else {
        File(cwd, path).path
    }
    return "file://" + resolved.replace(" ", "%20")
}
