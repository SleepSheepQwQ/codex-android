package dev.codex.ui.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.codex.ui.ModelInfo
import dev.codex.ui.PermissionModes

/**
 * 模型菜单。层级关系照 codex-webui 的 model menu，容器与选择控件照 hermes-relay 的
 * ConnectionSwitcherSheet（ModalBottomSheet + RadioButton + 点击即提交即关）。
 *
 *   main   标题「Reasoning」→ 推理强度逐行（radio）→ 分隔线 → 「Model 当前值 ›」
 *   models 标题「Model」+ 返回箭头 → 模型列表（名称 / id / radio）
 *
 * 只有需要浏览长列表的模型才下沉到第二层；推理强度因为只有 3–6 项，平铺在首层。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelMenuSheet(
    visible: Boolean,
    models: List<ModelInfo>,
    currentModel: String?,
    currentModelLabel: String,
    efforts: List<String>,
    effort: String?,
    permission: String,
    usageText: String?,
    statusText: String,
    connected: Boolean,
    onModel: (ModelInfo) -> Unit,
    onEffort: (String) -> Unit,
    onPermission: (String) -> Unit,
    onClose: () -> Unit,
) {
    if (!visible) return
    var view by remember { mutableStateOf("main") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            if (view == "main") {
                MainView(
                    efforts = efforts,
                    effort = effort,
                    permission = permission,
                    currentModelLabel = currentModelLabel,
                    usageText = usageText,
                    statusText = statusText,
                    connected = connected,
                    onEffort = { onEffort(it); onClose() },
                    onPermission = { onPermission(it); onClose() },
                    onOpenModels = { view = "models" },
                )
            } else {
                ModelsView(
                    models = models,
                    currentModel = currentModel,
                    onBack = { view = "main" },
                    onModel = { onModel(it); onClose() },
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MainView(
    efforts: List<String>,
    effort: String?,
    permission: String,
    currentModelLabel: String,
    usageText: String?,
    statusText: String,
    connected: Boolean,
    onEffort: (String) -> Unit,
    onPermission: (String) -> Unit,
    onOpenModels: () -> Unit,
) {
    SheetTitle("Reasoning")

    if (efforts.isEmpty()) {
        Text(
            "该模型没有推理强度选项",
            color = Tokens.TextTertiary,
            fontSize = Tokens.FontSmall,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
    }
    efforts.forEach { value ->
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onEffort(value) }
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = value == effort, onClick = { onEffort(value) })
            Text(
                value,
                color = Tokens.TextPrimary,
                fontSize = Tokens.FontBody,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }

    HorizontalDivider(
        color = Tokens.Hairline,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )

    // 权限档位：与 webui 的 permissionModes 一一对应，映射到 approvalPolicy / approvalsReviewer / sandbox
    Text(
        "Permission",
        color = Tokens.TextSecondary,
        fontSize = Tokens.FontSmall,
        modifier = Modifier.padding(start = 24.dp, top = 4.dp, bottom = 2.dp),
    )
    PermissionModes.forEach { mode ->
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onPermission(mode.id) }
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = mode.id == permission, onClick = { onPermission(mode.id) })
            Column(Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp)) {
                Text(mode.label, color = Tokens.TextPrimary, fontSize = Tokens.FontBody)
                Text(mode.description, color = Tokens.TextTertiary, fontSize = Tokens.FontMeta)
            }
        }
    }

    HorizontalDivider(
        color = Tokens.Hairline,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )

    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenModels)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Model", color = Tokens.TextPrimary, fontSize = Tokens.FontBody, modifier = Modifier.weight(1f))
        Text(
            currentModelLabel,
            color = Tokens.TextSecondary,
            fontSize = Tokens.FontSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Tokens.TextTertiary,
            modifier = Modifier.padding(start = 4.dp),
        )
    }

    HorizontalDivider(color = Tokens.Hairline, modifier = Modifier.padding(horizontal = 16.dp))

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .padding(end = 6.dp)
                .height(6.dp)
                .width(6.dp)
                .clip(CircleShape)
                .background(if (connected) Tokens.Success else Tokens.Danger)
        )
        Text(statusText, color = Tokens.TextSecondary, fontSize = Tokens.FontMeta)
        Spacer(Modifier.weight(1f))
        if (!usageText.isNullOrBlank()) {
            Text(usageText, color = Tokens.TextTertiary, fontSize = Tokens.FontMeta)
        }
    }
}

@Composable
private fun ModelsView(
    models: List<ModelInfo>,
    currentModel: String?,
    onBack: () -> Unit,
    onModel: (ModelInfo) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = Tokens.TextSecondary,
            )
        }
        Text(
            "Model",
            color = Tokens.TextPrimary,
            fontSize = Tokens.FontTitle,
            fontWeight = FontWeight.SemiBold,
        )
    }

    if (models.isEmpty()) {
        Text(
            "未读到模型列表",
            color = Tokens.TextTertiary,
            fontSize = Tokens.FontSmall,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
        return
    }

    LazyColumn(Modifier.fillMaxWidth()) {
        items(models, key = { it.id }) { model ->
            val selected = model.id == currentModel
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onModel(model) }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = { onModel(model) })
                Column(Modifier.padding(start = 8.dp)) {
                    Text(
                        model.label,
                        color = Tokens.TextPrimary,
                        fontSize = Tokens.FontBody,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        model.id,
                        color = Tokens.TextTertiary,
                        fontSize = Tokens.FontMeta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text,
        color = Tokens.TextPrimary,
        fontSize = Tokens.FontTitle,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp),
    )
}
