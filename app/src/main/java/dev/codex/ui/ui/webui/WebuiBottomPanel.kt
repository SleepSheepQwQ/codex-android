package dev.codex.ui.ui.webui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.ruleBottom
import dev.codex.ui.ui.canvas.ruleTop

/**
 * index.html 的 <section class="bottom-panel">：
 *
 *   .bottom-panel{grid-row:3;border-top:1px solid var(--app-border);background:var(--app-main)}
 *   高度：--bottom-panel-h = min(34vh, 300px)
 *   .bottom-panel-tabs{height:36px;padding:0 8px;border-bottom:1px}
 *     .bottom-panel-tab{height:34px;padding:0 9px;12px}
 *   .bottom-panel-launcher{width:min(100%,420px);display:grid;grid-template-columns:repeat(3,1fr);gap:8px;padding:12px}
 *   .terminal-host{padding:8px 10px;font:12px/1.35 mono}
 */
@Composable
fun WebuiBottomPanel(
    height: Dp,
    onClose: () -> Unit,
    onOpenFiles: () -> Unit = {},
    onAction: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .height(height)
            .background(Tokens.Bg)
            .ruleTop(Tokens.Border)
    ) {
        // .bottom-panel-tabs
        Row(
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 8.dp)
                .ruleBottom(Tokens.Border),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Tokens.Hover)
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("新标签页", color = Tokens.Text, fontSize = 12.sp)
            }
            Box(Modifier.weight(1f))
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { WebuiIcon(Svg.x, Tokens.Muted, 14.dp) }
        }

        // .bottom-panel-launcher（3 列）
        Row(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomAction(Svg.terminal, "终端", Modifier.weight(1f)) { onAction("终端需要 Termux 侧 PTY 支持") }
            BottomAction(Svg.search, "浏览器", Modifier.weight(1f)) { onAction("内置浏览器需要 WebView") }
            BottomAction(Svg.folderOpen, "文件", Modifier.weight(1f), onOpenFiles)
        }

        // .terminal-host{min-height:0;flex:1;padding:8px 10px;font:12px/1.35 mono}
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                "终端未连接（App 无法在本机创建 PTY）。",
                color = Tokens.Faint,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BottomAction(
    svg: String,
    label: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WebuiIcon(svg, Tokens.TextApp, 16.dp)
        Text(label, color = Tokens.Text, fontSize = 13.sp)
    }
}
