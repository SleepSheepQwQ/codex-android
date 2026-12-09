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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    var view by remember { mutableStateOf("launcher") }
    val strings = LocalWebuiStrings.current
    val tabLabel = when (view) {
        "terminal" -> strings.terminal
        "browser" -> strings.browser
        "files" -> strings.files
        else -> strings.newTab
    }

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
                    .clickable { view = "launcher" }
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(tabLabel, color = Tokens.Text, fontSize = 12.sp)
            }
            Box(Modifier.weight(1f))
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { WebuiIcon(Svg.x, Tokens.Muted, 14.dp) }
        }

        when (view) {
            "launcher" -> Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomAction(Svg.terminal, strings.terminal, Modifier.weight(1f)) { view = "terminal" }
                BottomAction(Svg.search, strings.browser, Modifier.weight(1f)) { view = "browser" }
                BottomAction(Svg.folderOpen, strings.files, Modifier.weight(1f)) { view = "files" }
            }
            "browser" -> WebuiBrowserPane(Modifier.weight(1f))
            "terminal" -> BottomTerminal(Modifier.weight(1f))
            "files" -> BottomFiles(Modifier.weight(1f), onOpenFiles)
        }
    }
}

@Composable
private fun BottomTerminal(modifier: Modifier) {
    val strings = LocalWebuiStrings.current
    Column(modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text(
            strings.terminalUnavailable,
            color = Tokens.Faint,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BottomFiles(modifier: Modifier, onOpenFiles: () -> Unit) {
    val strings = LocalWebuiStrings.current
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(strings.files, color = Tokens.Text, fontSize = 13.sp)
        Text(
            strings.chooseFolder,
            color = Tokens.Faint,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        Box(
            Modifier
                .padding(top = 8.dp)
                .height(30.dp)
                .roundFrame(Tokens.BorderStrong, 7.dp)
                .background(Tokens.Fog)
                .clickable(onClick = onOpenFiles)
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(strings.selectFolder, color = Tokens.Text, fontSize = 12.sp)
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
