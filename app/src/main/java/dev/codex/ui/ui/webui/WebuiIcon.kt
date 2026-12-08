package dev.codex.ui.ui.webui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp

/**
 * 用 codex-webui/codex-icons.js 里的 SVG 原样绘制图标。
 * 规格来自 style.css：svg{fill:none;stroke:currentColor;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round}
 * viewBox 24x24。
 */

data class SvgEl(val tag: String, val attrs: Map<String, String>)

private val tagRe = Regex("""<(\w+)([^>]*?)/?>""")
private val attrRe = Regex("""([\w-]+)="([^"]*)"""")

private fun parseSvg(svg: String): List<SvgEl> =
    tagRe.findAll(svg).map { m ->
        SvgEl(
            m.groupValues[1],
            attrRe.findAll(m.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2] },
        )
    }.toList()

@Composable
fun WebuiIcon(
    svg: String,
    tint: Color,
    sizeDp: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(sizeDp)) {
        val k = this.size.width / 24f
        val stroke = 1.8f * k
        val style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        parseSvg(svg).forEach { el ->
            val a = el.attrs
            when (el.tag) {
                "rect" -> {
                    val x = (a["x"]?.toFloatOrNull() ?: 0f) * k
                    val y = (a["y"]?.toFloatOrNull() ?: 0f) * k
                    val w = (a["width"]?.toFloatOrNull() ?: 0f) * k
                    val h = (a["height"]?.toFloatOrNull() ?: 0f) * k
                    val r = (a["rx"]?.toFloatOrNull() ?: 0f) * k
                    if (a["fill"] == "currentColor") {
                        drawRoundRect(tint, Offset(x, y), Size(w, h), CornerRadius(r))
                    } else {
                        drawRoundRect(
                            tint,
                            Offset(x + stroke / 2f, y + stroke / 2f),
                            Size(w - stroke, h - stroke),
                            CornerRadius(maxOf(r - stroke / 2f, 0f)),
                            style = style,
                        )
                    }
                }
                "circle" -> {
                    val cx = (a["cx"]?.toFloatOrNull() ?: 0f) * k
                    val cy = (a["cy"]?.toFloatOrNull() ?: 0f) * k
                    val r = (a["r"]?.toFloatOrNull() ?: 0f) * k
                    drawCircle(tint, radius = r - stroke / 2f, center = Offset(cx, cy), style = style)
                }
                "line" -> drawLine(
                    tint,
                    Offset((a["x1"]?.toFloatOrNull() ?: 0f) * k, (a["y1"]?.toFloatOrNull() ?: 0f) * k),
                    Offset((a["x2"]?.toFloatOrNull() ?: 0f) * k, (a["y2"]?.toFloatOrNull() ?: 0f) * k),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                "polyline" -> {
                    val pts = (a["points"] ?: "").trim().split(Regex("\\s+")).mapNotNull {
                        val p = it.split(",")
                        if (p.size == 2) Offset(p[0].toFloatOrNull()?.times(k) ?: 0f, p[1].toFloatOrNull()?.times(k) ?: 0f) else null
                    }
                    if (pts.size >= 2) {
                        val path = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            pts.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(path, tint, style = style)
                    }
                }
                "path" -> {
                    val d = a["d"] ?: return@forEach
                    withTransform({ scale(k, k, pivot = Offset.Zero) }) {
                        drawPath(PathParser().parsePathString(d).toPath(), tint, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
    }
}

/** codex-icons.js 里的原样数据。 */
object Svg {
    const val panelLeft = """<rect width="18" height="18" x="3" y="3" rx="2"/><path d="M9 3v18"/>"""
    const val panelBottom = """<rect width="18" height="18" x="3" y="3" rx="2"/><path d="M3 15h18"/>"""
    const val info = """<circle cx="12" cy="12" r="10"/><path d="M12 16v-4"/><path d="M12 8h.01"/>"""
    const val panelRight = """<rect width="18" height="18" x="3" y="3" rx="2"/><path d="M15 3v18"/>"""
    const val plus = """<path d="M5 12h14"/><path d="M12 5v14"/>"""
    const val search = """<circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/>"""
    const val folderOpen = """<path d="m6 14 1.5-2.9A2 2 0 0 1 9.24 10H20a2 2 0 0 1 1.94 2.5l-1.54 6a2 2 0 0 1-1.95 1.5H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H18a2 2 0 0 1 2 2v2"/>"""
    const val chevronDown = """<path d="m6 9 6 6 6-6"/>"""
    const val chevronRight = """<path d="m9 18 6-6-6-6"/>"""
    const val arrowUp = """<path d="m5 12 7-7 7 7"/><path d="M12 19V5"/>"""
    const val mic = """<path d="M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3Z"/><path d="M19 10v2a7 7 0 0 1-14 0v-2"/><line x1="12" x2="12" y1="19" y2="22"/>"""
    const val shield = """<path d="M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z"/>"""
    const val x = """<path d="M18 6 6 18"/><path d="m6 6 12 12"/>"""
    const val square = """<rect width="12" height="12" x="6" y="6" rx="1" fill="currentColor" stroke="none"/>"""
    const val circleHelp = """<circle cx="12" cy="12" r="10"/><path d="M9.09 9a3 3 0 1 1 5.83 1c0 2-3 3-3 3"/><path d="M12 17h.01"/>"""
    const val wrench = """<path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/>"""
    const val command = """<path d="M18 9a3 3 0 1 0-3-3v12a3 3 0 1 0 3-3H6a3 3 0 1 0 3 3V6a3 3 0 1 0-3 3Z"/>"""
    const val terminal = """<polyline points="4 17 10 11 4 5"/><line x1="12" x2="20" y1="19" y2="19"/>"""
    const val fileDiff = """<path d="M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z"/><path d="M9 10h6"/><path d="M12 13V7"/><path d="M9 17h6"/>"""
    const val messageSquare = """<path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>"""
    const val file = """<path d="M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z"/><path d="M14 2v4a2 2 0 0 0 2 2h4"/>"""
    const val list = """<path d="M3 12h.01"/><path d="M3 18h.01"/><path d="M3 6h.01"/><path d="M8 12h13"/><path d="M8 18h13"/><path d="M8 6h13"/>"""
    const val globe = """<circle cx="12" cy="12" r="10"/><path d="M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20"/><path d="M2 12h20"/>"""
    const val triangleAlert = """<path d="m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3"/><path d="M12 9v4"/><path d="M12 17h.01"/>"""
}
