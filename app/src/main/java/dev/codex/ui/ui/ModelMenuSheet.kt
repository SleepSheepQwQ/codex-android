package dev.codex.ui.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.codex.ui.ModelInfo
import dev.codex.ui.PermissionModes
import dev.codex.ui.ui.canvas.panel

/**
 * 模型菜单，取值逐条照 codex-webui 的 style.css：
 *
 *   .model-menu         border:1px solid var(--app-border-default);border-radius:12px;
 *                       background:#292929;padding:6px;max-height:55vh（手机）
 *   .model-menu-title-row  height:28px;padding:0 7px
 *   .model-menu-title      font-size:11px;font-weight:500;color:var(--app-text-tertiary)
 *   .model-menu-back       24×24;border-radius:6px;color:var(--app-text-secondary);icon 15px
 *   .model-menu-separator  1px;margin:5px 3px;background:var(--app-border-default)
 *   .model-option       gap:10px;padding:9px 10px;border-radius:8px
 *   .model-option:hover/.selected  background:#353535
 *   .model-option strong   font-size:12px;font-weight:600;color:var(--app-text-strong)
 *   .model-option small    font-size:10px;color:var(--faint)
 *   .model-check           color:var(--app-success)
 *
 * 层级不变：main（Reasoning → Permission → Model ›）→ models（返回箭头 + 列表）。
 * 数据与回调签名不变。
 */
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
    BackHandler { if (view == "models") view = "main" else onClose() }
    val dismissSource = remember { MutableInteractionSource() }
    val swallowSource = remember { MutableInteractionSource() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // @media(max-width:720px){.model-menu{max-height:55vh}}
        val menuMaxHeight = maxHeight * 0.55f

        // 菜单外点击关闭
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = dismissSource,
                    indication = null,
                    onClick = onClose,
                ),
        ) { }

        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                .heightIn(max = menuMaxHeight)
                .roundPanel(MenuBg, Tokens.BorderStrong, Tokens.RadiusSheet)
                // 面板内部吃掉点击，避免点在 padding 上把自己的菜单关掉
                .clickable(
                    interactionSource = swallowSource,
                    indication = null,
                    onClick = {},
                )
                .padding(6.dp)
                .verticalScroll(rememberScrollState()),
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
    MenuTitle("Reasoning")

    if (efforts.isEmpty()) {
        Text(
            "该模型没有推理强度选项",
            color = Tokens.Faint,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
    efforts.forEach { value ->
        MenuOption(
            title = value,
            detail = null,
            selected = value == effort,
            onClick = { onEffort(value) },
        )
    }

    MenuSeparator()
    MenuTitle("Permission")

    // 权限档位：与 webui 的 permissionModes 一一对应，映射到 approvalPolicy / approvalsReviewer / sandbox
    PermissionModes.forEach { mode ->
        MenuOption(
            title = mode.label,
            detail = mode.description,
            selected = mode.id == permission,
            onClick = { onPermission(mode.id) },
        )
    }

    MenuSeparator()

    // 「Model 当前值 ›」入口（跳 models 视图）
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onOpenModels)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Model",
            color = Tokens.TextStrong,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Text(
            currentModelLabel,
            color = Tokens.Faint,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Tokens.Faint,
            modifier = Modifier.size(14.dp),
        )
    }

    MenuSeparator()
    StatusRow(statusText = statusText, usageText = usageText, connected = connected)
}

@Composable
private fun ModelsView(
    models: List<ModelInfo>,
    currentModel: String?,
    onBack: () -> Unit,
    onModel: (ModelInfo) -> Unit,
) {
    // .model-menu-title-row{height:28px;padding:0 7px} + .model-menu-back
    Row(
        Modifier
            .fillMaxWidth()
            .height(28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = Tokens.TextSecondary,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            "Model",
            color = Tokens.Faint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 2.dp),
        )
    }

    if (models.isEmpty()) {
        Text(
            "未读到模型列表",
            color = Tokens.Faint,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
        )
        return
    }

    models.forEach { model ->
        MenuOption(
            title = model.label,
            detail = model.id,
            selected = model.id == currentModel,
            onClick = { onModel(model) },
        )
    }
}

/** .model-option：gap 10 / padding 9 10 / radius 8；选中底 #353535。 */
@Composable
private fun MenuOption(
    title: String,
    detail: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .panel(if (selected) OptionBg else Color.Transparent, Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = Tokens.TextStrong,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!detail.isNullOrBlank()) {
                Text(
                    detail,
                    color = Tokens.Faint,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = Tokens.Success,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** .model-menu-title：28dp 行 / padding 0 7 / 11sp 500 / var(--app-text-tertiary)。 */
@Composable
private fun MenuTitle(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            color = Tokens.Faint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** .model-menu-separator：1px / margin 5px 3px / var(--app-border-default)。 */
@Composable
private fun MenuSeparator() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 3.dp, vertical = 5.dp)
            .height(1.dp)
            .background(Tokens.BorderStrong),
    )
}

/** 底部状态行：.context-label 9.5px mono / var(--faint) + 6dp 状态点。 */
@Composable
private fun StatusRow(statusText: String, usageText: String?, connected: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (connected) Tokens.Success else Tokens.Danger),
        )
        Text(
            statusText,
            color = Tokens.Faint,
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp),
        )
        if (!usageText.isNullOrBlank()) {
            Text(usageText, color = Tokens.Faint, fontSize = 9.5.sp, maxLines = 1)
        }
    }
}

/* .model-menu 的实色（Tokens 里没有，CSS 原值直接写在这里） */
private val MenuBg = Color(0xFF292929)    // .model-menu background:#292929
private val OptionBg = Color(0xFF353535)  // .model-option:hover/.selected background:#353535

/**
 * 圆角面板：Draw.kt 的 panel() 只描直角矩形，圆角容器（12dp 菜单 / 8dp 选项）用它就会露出直角边，
 * 这里按 radius 画圆角填充 + 圆角描边。仍是 drawBehind 的 canvas 绘制，不引入 Material Surface。
 */
private fun Modifier.roundPanel(
    bg: Color,
    line: Color,
    radius: Dp,
    width: Dp = 1.dp,
): Modifier = drawBehind {
    val r = radius.toPx()
    drawRoundRect(color = bg, cornerRadius = CornerRadius(r))
    val w = width.toPx()
    drawRoundRect(
        color = line,
        topLeft = Offset(w / 2f, w / 2f),
        size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius((r - w / 2f).coerceAtLeast(0f)),
        style = Stroke(w),
    )
}
