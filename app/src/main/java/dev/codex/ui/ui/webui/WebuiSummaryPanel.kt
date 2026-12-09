package dev.codex.ui.ui.webui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.codex.ui.ui.webui.LocalWebuiStrings
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.ruleBottom

/**
 * index.html 的 <aside class="summary-panel">，逐节点复刻：
 *
 *   .summary-panel{width:var(--right-panel-w);border-left:1px;background:var(--app-panel)}
 *     手机：position:fixed;inset:46px 0 0（整体覆盖）
 *   .summary-panel-toolbar{height:40px;padding:0 8px 0 14px;border-bottom:1px;strong 12px/500}
 *   .summary-panel-scroll{padding:12px}
 *     .summary-section{padding:0 0 12px;margin-bottom:12px;border-bottom:1px}
 *       .summary-section-title{min-height:28px;padding:0 2px 7px;14px/20px;500}
 *       .summary-row{min-height:32px;gap:8px;padding:6px 8px;border-radius:6px;12px}
 *       .summary-empty{padding:6px 8px;12px;color:tertiary}
 */
@Composable
internal fun WebuiSummaryPanel(
    visible: Boolean,
    workspace: String?,
    branch: String?,
    modelLabel: String,
    effortLabel: String,
    permissionLabel: String,
    usageText: String?,
    sideTaskCount: Int = 0,
    onClose: () -> Unit,
    strings: WebuiStrings = LocalWebuiStrings.current,
) {
    if (!visible) return

    Column(
        Modifier
            .fillMaxSize()
            .background(Tokens.Panel)
    ) {
        // .summary-panel-toolbar{height:40px;padding:0 8px 0 14px;border-bottom:1px}
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(start = 14.dp, end = 8.dp)
                .ruleBottom(Tokens.Border),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                strings.summary,
                color = Tokens.Text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            // .icon-button.small{28x28;radius:8}
            Box(
                Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                WebuiIcon(Svg.x, Tokens.Muted, 14.dp)
            }
        }

        // .summary-panel-scroll{padding:12px}
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            SummarySection("环境") {
                SummaryRow(Svg.folderOpen, workspace ?: "—")
                SummaryRow(Svg.terminal, branch ?: strings.localWorkspace)
            }
            SummarySection("会话") {
                SummaryRow(Svg.info, strings.modelRow(modelLabel))
                SummaryRow(Svg.wrench, strings.effortRow(effortLabel))
                SummaryRow(Svg.shield, strings.approvalRow(permissionLabel))
                SummaryRow(Svg.terminal, usageText ?: strings.noUsage)
            }
            SummarySection("电脑操作") {
                Text(
                    strings.noComputerUse,
                    color = Tokens.TextAppTertiary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
            SummarySection("来源") {
                Text(
                    strings.noSources,
                    color = Tokens.TextAppTertiary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
            SummarySection("侧任务") {
                Text(
                    if (sideTaskCount > 0) "$sideTaskCount${strings.sideTaskSuffix}" else strings.noSideTasks,
                    color = Tokens.TextApp,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
            SummarySection("计划任务") {
                Text(
                    strings.noPlannedTasks,
                    color = Tokens.TextAppTertiary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** .summary-section{padding:0 0 12px;margin-bottom:12px;border-bottom:1px} */
@Composable
private fun SummarySection(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .ruleBottom(Tokens.Border)
            .padding(bottom = 12.dp)
    ) {
        // .summary-section-title{min-height:28px;padding:0 2px 7px;14px/20px;500}
        Text(
            title,
            color = Tokens.Text,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp)
                .padding(start = 2.dp, end = 2.dp, bottom = 7.dp),
        )
        content()
    }
}

/** .summary-row{min-height:32px;gap:8px;padding:6px 8px;border-radius:6px;12px} */
@Composable
private fun SummaryRow(svg: String, label: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WebuiIcon(svg, Tokens.TextApp, 15.dp)
        Text(
            label,
            color = Tokens.TextApp,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
