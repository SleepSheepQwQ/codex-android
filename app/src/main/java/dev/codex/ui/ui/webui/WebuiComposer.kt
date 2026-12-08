package dev.codex.ui.ui.webui

import kotlin.math.roundToInt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import dev.codex.ui.ModelInfo
import dev.codex.ui.ThreadInfo
import dev.codex.ui.ui.Tokens

/**
 * 1:1 复刻 index.html:90-123 的 `.composer-dock > form.composer`：
 *
 *   .composer-dock                     padding:8px（手机断点）
 *     form.composer                    1px var(--app-border-default); radius 18; bg #242424
 *       [.composer-autocomplete]       hidden —— 无候选时不渲染
 *       [.composer-context-tray]       hidden —— 无附件时不渲染
 *       textarea#prompt                min-height 54; padding 13/14/7/14; 14px/1.45
 *         └ placeholder "Do anything" → 「交给 Codex 处理」
 *       .composer-footer               min-height 43; gap 6; padding 4/7/7/7
 *         .composer-left               gap 3
 *           .add-control               30x30; radius 8; 1px 描边; plus 16
 *           .composer-project-control  height 30; radius 8; padding 0 5; folderOpen 14 + 名字 + chevron 12
 *           .permission-picker         shield 14 + 「请求审批」+ chevron 12
 *             └ .permission-menu       width 296; radius 12; bg #292929; padding 6
 *           .model-picker              modelLabel + effortLabel(mono 10) + chevron 12
 *             └ .model-menu            width 310; radius 12; bg #292929; padding 6; max-height 55vh
 *                 Reasoning / Permission / Model 三段，.model-option 选中 #353535 + ✓
 *         .composer-right              gap 3; margin-left:auto
 *           .context-usage             12x12 圆环（无用量数据 → 不渲染，等价 [hidden]）
 *           .dictation-control         30x30; mic 16
 *           .send-button               32x32; radius 9; bg #ECECEC; icon #171717；busy → square
 *
 * 图标全部走 [WebuiIcon] + [Svg]（codex-icons.js 原数据），不使用 Material Icons。
 * 对外状态全部由调用方持有（input / busy / modelLabel / effort / permission …），本组件只负责渲染与回调。
 */
@Composable
fun WebuiComposer(
    input: String,
    onInput: (String) -> Unit,
    placeholder: String = "交给 Codex 处理",
    busy: Boolean,
    modelLabel: String,
    effortLabel: String,
    permissionLabel: String,
    models: List<ModelInfo>,
    permission: String,
    effort: String?,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onPickModel: (ModelInfo) -> Unit,
    onPickEffort: (String) -> Unit,
    onPickPermission: (String) -> Unit,
    projectLabel: String = "Tasks",
    showProject: Boolean = true,
    usagePercent: Float? = null,
    autoReviewVisible: Boolean = true,
    fullAccessVisible: Boolean = true,
    onAdd: () -> Unit = {},
    onProject: () -> Unit = {},
    onMic: () -> Unit = {},
    onSlashCommand: (String) -> Unit = {},
    threads: List<ThreadInfo> = emptyList(),
    currentThreadId: String? = null,
    cwd: String = "",
    searchFiles: suspend (String, String) -> List<FileSearchItem> = { _, _ -> emptyList() },
    onOpenThread: (String) -> Unit = {},
    onOpenFolder: () -> Unit = {},
    onOpenProjectless: () -> Unit = {},
    onCompact: () -> Unit = {},
    onStatus: () -> Unit = {},
    onMcpStatus: () -> Unit = {},
    modelMenuTrigger: Int = 0,
    onModelMenuConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalWebuiStrings.current
    // 一次只开一个菜单（web 上 permission/model 也互斥）
    var openMenu by remember { mutableStateOf(ComposerMenu.None) }

    val fieldInteraction = remember { MutableInteractionSource() }
    val focused by fieldInteraction.collectIsFocusedAsState()

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    // @media(max-width:720px){.utility-button span:not(.icon-slot),#effortSelect{display:none}
    //   .model-trigger{width:42px;padding:0}.model-trigger>span:first-child{display:none}
    //   .workspace-button #workspaceName{max-width:76px}}
    val compact = screenWidth < 720.dp
    // 最终值：.permission-menu{width:auto} / .model-menu{width:224px}；小屏时按窗口收窄
    val permissionMenuWidth = minOf(224.dp, screenWidth - 16.dp)
    val modelMenuWidth = minOf(224.dp, screenWidth - 16.dp)
    // base: max-height:min(420px,70vh)；手机断点：max-height:55vh
    val menuMaxHeight = minOf(420.dp, screenHeight * 0.55f)

    // ---------- 自动补全（web 的 .composer-autocomplete） ----------
    var autocompleteMatch by remember(input) { mutableStateOf(matchAutocomplete(input)) }
    var autocompleteItems by remember { mutableStateOf<List<AutocompleteItem>>(emptyList()) }
    var autocompleteSelected by remember { mutableStateOf(0) }
    var autocompleteMessage by remember { mutableStateOf("") }
    var mentions by remember { mutableStateOf<List<AutocompleteItem>>(emptyList()) }
    var searchRequest by remember { mutableStateOf(0) }
    var formTopLeft by remember { mutableStateOf<IntOffset?>(null) }
    var modelMenuTrigger by remember { mutableStateOf(0) }
    LaunchedEffect(modelMenuTrigger) {
        if (modelMenuTrigger > 0) {
            modelMenuTrigger = 0
            openMenu = ComposerMenu.Model
        }
    }
    LaunchedEffect(input, cwd, currentThreadId) {
        val match = matchAutocomplete(input)
        autocompleteMatch = match
        if (match == null) {
            autocompleteItems = emptyList()
            autocompleteMessage = ""
            return@LaunchedEffect
        }
        autocompleteSelected = 0
        when (match.type) {
            "slash" -> {
                val q = match.query.lowercase()
                autocompleteItems = slashCommandCatalog(currentThreadId != null)
                    .filter { it.id.contains(q) || it.title.lowercase().contains(q) }
                autocompleteMessage = ""
            }
            "mention" -> {
                val query = match.query.trim()
                if (query.isEmpty()) {
                    autocompleteItems = if (currentThreadId == null) {
                        listOf(AutocompleteItem("choose-project", "action", "选择项目", "选择项目以提及文件", "folderOpen"))
                    } else emptyList()
                    autocompleteMessage = if (currentThreadId == null) "" else strings.typeToSearchFiles
                    return@LaunchedEffect
                }
                val request = ++searchRequest
                autocompleteItems = emptyList()
                autocompleteMessage = strings.searchingFiles
                val files = runCatching { searchFiles(cwd, query) }.getOrDefault(emptyList())
                if (request != searchRequest) return@LaunchedEffect
                autocompleteItems = mentionCandidates(query, threads, files, currentThreadId == null)
                autocompleteMessage = if (autocompleteItems.isEmpty()) strings.noFilesOrTasks else ""
            }
        }
    }

    fun applyAutocomplete(index: Int) {
        val match = autocompleteMatch ?: return
        val item = autocompleteItems.getOrNull(index) ?: return
        when (item.source) {
            "action" -> {
                if (item.id == "choose-project") onOpenFolder()
                autocompleteMatch = null
                autocompleteItems = emptyList()
            }
            "file", "folder" -> {
                val applied = applySuggestion(input, match, "@${item.path}")
                onInput(applied.text)
                if (mentions.none { it.id == item.id }) {
                    mentions = mentions + item
                }
                autocompleteMatch = null
                autocompleteItems = emptyList()
            }
            "task" -> {
                val applied = applySuggestion(input, match, "@${item.title}")
                onInput(applied.text)
                if (mentions.none { it.id == item.id }) {
                    mentions = mentions + item
                }
                autocompleteMatch = null
                autocompleteItems = emptyList()
                onOpenThread(item.threadId)
            }
            else -> {
                when (item.id) {
                    "init" -> {
                        val applied = applySuggestion(input, match, "/init")
                        onInput(applied.text)
                        autocompleteMatch = null
                        autocompleteItems = emptyList()
                    }
                    "plan" -> {
                        onInput("")
                        autocompleteMatch = null
                        autocompleteItems = emptyList()
                        onSlashCommand("plan")
                    }
                    "model", "reasoning" -> {
                        onInput("")
                        autocompleteMatch = null
                        autocompleteItems = emptyList()
                        modelMenuTrigger++
                    }
                    "project" -> {
                        onInput("")
                        autocompleteMatch = null
                        autocompleteItems = emptyList()
                        onOpenFolder()
                    }
                    "mcp" -> {
                        onInput("")
                        autocompleteMatch = null
                        autocompleteItems = emptyList()
                        onMcpStatus()
                    }
                    "compact" -> {
                        onInput("")
                        autocompleteMatch = null
                        autocompleteItems = emptyList()
                        onCompact()
                    }
                    "status" -> {
                        onInput("")
                        autocompleteMatch = null
                        autocompleteItems = emptyList()
                        onStatus()
                    }
                }
            }
        }
    }

    val currentModel = models.firstOrNull { it.label == modelLabel }
    val effortOptions = currentModel?.efforts?.takeIf { it.isNotEmpty() }
        ?: listOf("low", "high", "max")
    val visiblePermissionModes = remember(autoReviewVisible, fullAccessVisible, strings) {
        PermissionModes.filter { mode ->
            (mode.id != "guardian-approvals" || autoReviewVisible) &&
                (mode.id != "full-access" || fullAccessVisible)
        }.map { mode ->
            mode.copy(
                label = strings.permissionLabel(mode.id),
                description = strings.permissionDescription(mode.id),
            )
        }
    }

    fun submitInput() {
        val command = input.trim()
            .lowercase()
            .takeIf { it.startsWith("/") && !it.contains(' ') }
            ?.removePrefix("/")
        when (command) {
            "model", "reasoning" -> {
                openMenu = ComposerMenu.Model
                onInput("")
            }
            "project" -> {
                onInput("")
                onProject()
            }
            "init" -> {
                onInput("")
            }
            "plan", "mcp", "compact", "status" -> {
                onInput("")
                onSlashCommand(command)
            }
            else -> onSend()
        }
    }

    fun handleSubmit() {
        if (busy && input.isBlank()) onStop() else submitInput()
    }

    // ---------- .composer-dock { padding:8px }（safe-area / IME 由外层负责） ----------
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Tokens.Bg)
            .padding(8.dp),
    ) {
        // ---------- form.composer ----------
        Column(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { formTopLeft = IntOffset(it.positionInWindow().x.roundToInt(), it.positionInWindow().y.roundToInt()) }
                .clip(RoundedCornerShape(Tokens.RadiusComposer))
                .background(ComposerBg)
                .roundFrame(
                    color = if (focused) ComposerFocusBorder else Tokens.BorderStrong,
                    radius = Tokens.RadiusComposer,
                ),
        ) {
            // ---------- textarea#prompt ----------
            BasicTextField(
                value = input,
                onValueChange = onInput,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Tokens.ComposerMinH, max = 190.dp)
                    .onPreviewKeyEvent { event ->
                        if (
                            event.type == KeyEventType.KeyDown &&
                            event.key == Key.Enter &&
                            !event.isShiftPressed
                        ) {
                            handleSubmit()
                            true
                        } else {
                            false
                        }
                    }
                    .padding(start = 14.dp, end = 14.dp, top = 15.dp, bottom = 9.dp),
                textStyle = TextStyle(
                    color = Tokens.Text,
                    fontSize = Tokens.FontComposer,
                    lineHeight = Tokens.LineComposer,
                ),
                cursorBrush = SolidColor(Tokens.Text),
                interactionSource = fieldInteraction,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { handleSubmit() }),
                singleLine = false,
                maxLines = Int.MAX_VALUE,
                decorationBox = { innerTextField ->
                    Box(Modifier.fillMaxWidth()) {
                        if (input.isEmpty()) {
                            // ::placeholder { color: var(--app-text-tertiary) }
                            Text(
                                text = placeholder,
                                color = Tokens.Faint,
                                fontSize = Tokens.FontComposer,
                                lineHeight = Tokens.LineComposer,
                            )
                        }
                        innerTextField()
                    }
                },
            )

            // ---------- .composer-context-tray（@提及的 chips） ----------
            if (mentions.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    mentions.forEach { mention ->
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(Tokens.Hover)
                                .clickable {
                                    mentions = mentions.filterNot { it.id == mention.id }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            WebuiIcon(mention.icon, Tokens.TextSecondary, 14.dp)
                            Text(
                                mention.title,
                                color = Tokens.Text,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text("×", color = Tokens.TextAppTertiary, fontSize = 13.sp)
                        }
                    }
                }
            }

            // ---------- .composer-autocomplete（浮在输入框上方） ----------
            if (autocompleteMatch != null && (autocompleteItems.isNotEmpty() || autocompleteMessage.isNotBlank())) {
                Popup(
                    popupPositionProvider = AutocompleteAbove(formTopLeft),
                    onDismissRequest = { autocompleteMatch = null },
                    properties = PopupProperties(focusable = true),
                ) {
                    ComposerAutocomplete(
                        match = autocompleteMatch,
                        items = autocompleteItems,
                        message = autocompleteMessage,
                        selected = autocompleteSelected,
                        onSelected = { applyAutocomplete(it) },
                        onDismiss = { autocompleteMatch = null },
                    )
                }
            }

            // ---------- .composer-footer ----------
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Tokens.ComposerFooterH)
                    .padding(start = 7.dp, end = 7.dp, top = 3.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // ---------- .composer-left ----------
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    // .composer-circle-button{width:28px;height:28px;border-radius:50%}
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onAdd),
                        contentAlignment = Alignment.Center,
                    ) {
                        // .composer-circle-button{color:var(--app-text-secondary)}
                        WebuiIcon(Svg.plus, Tokens.TextApp, 16.dp)
                    }

                    if (showProject) {
                        // .composer-text-button.composer-project-control { max-width:190; padding:0 5 }
                        Box(Modifier.weight(1f, fill = false)) {
                            ComposerTextButton(
                                icon = Svg.folderOpen,
                                label = projectLabel,
                                chevron = true,
                                expanded = false,
                                labelMax = if (compact) 76.dp else 190.dp,
                                padStart = 5.dp,
                                padEnd = 5.dp,
                                onClick = onProject,
                            )
                        }
                    }

                    // .permission-picker
                    PermissionPicker(
                        open = openMenu == ComposerMenu.Permission,
                        label = if (compact) "" else permissionLabel.ifBlank { strings.requestApproval },
                        current = permission,
                        modes = visiblePermissionModes,
                        width = permissionMenuWidth,
                        maxHeight = menuMaxHeight,
                        onToggle = {
                            openMenu = if (openMenu == ComposerMenu.Permission) ComposerMenu.None else ComposerMenu.Permission
                        },
                        onDismiss = { openMenu = ComposerMenu.None },
                        onPickPermission = onPickPermission,
                    )

                    // .model-picker.composer-model-control
                    ModelPicker(
                        modifier = Modifier.weight(1f, fill = false),
                        open = openMenu == ComposerMenu.Model,
                        modelLabel = if (compact) "" else modelLabel,
                        effortLabel = if (compact) "" else effortLabel,
                        models = models,
                        effort = effort,
                        effortOptions = effortOptions,
                        permission = permission,
                        permissionModes = visiblePermissionModes,
                        width = modelMenuWidth,
                        maxHeight = menuMaxHeight,
                        onToggle = {
                            openMenu = if (openMenu == ComposerMenu.Model) ComposerMenu.None else ComposerMenu.Model
                        },
                        onDismiss = { openMenu = ComposerMenu.None },
                        onPickModel = onPickModel,
                        onPickEffort = onPickEffort,
                        onPickPermission = onPickPermission,
                    )
                }

                // ---------- .composer-right ----------
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    // .context-usage（12x12 圆环；无百分比 → [hidden]）
                    if (usagePercent != null) ContextUsage(percent = usagePercent)

                    // .composer-circle-button.dictation-control { border:0 }
                    Box(
                        Modifier
                            .size(Tokens.ButtonH)
                            .clip(RoundedCornerShape(Tokens.RadiusButton))
                            .clickable(onClick = onMic),
                        contentAlignment = Alignment.Center,
                    ) {
                        WebuiIcon(Svg.mic, Tokens.TextApp, 16.dp)
                    }

                    // .send-button { margin-left:3px }
                    Spacer(Modifier.width(3.dp))
                    SendButton(
                        busy = busy,
                        enabled = busy || input.isNotBlank(),
                        onSend = { handleSubmit() },
                        onStop = onStop,
                    )
                }
            }
        }
    }
}

/* ================================ 弹层 ================================ */

private enum class ComposerMenu { None, Permission, Model }

/** `.permission-picker` / `.model-picker` 的弹层：底边贴着触发按钮上方 36px（CSS bottom:36px），左侧对齐。 */
private class MenuAbove(
    private val gapPx: Int,
    private val marginPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = maxOf(marginPx, windowSize.width - popupContentSize.width - marginPx)
        val x = anchorBounds.left.coerceIn(marginPx, maxX)
        val y = (anchorBounds.bottom - popupContentSize.height - gapPx).coerceAtLeast(marginPx)
        return IntOffset(x, y)
    }
}

/** .permission-menu { width:296; padding:6; radius:12; border:1px var(--app-border-default); background:#292929 } */
@Composable
private fun PermissionPicker(
    open: Boolean,
    label: String,
    current: String,
    modes: List<PermissionModeUi>,
    width: Dp,
    maxHeight: Dp,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onPickPermission: (String) -> Unit,
) {
    val density = LocalDensity.current
    val gapPx = with(density) { 36.dp.roundToPx() }
    val marginPx = with(density) { 8.dp.roundToPx() }
    val provider = remember(gapPx, marginPx) { MenuAbove(gapPx, marginPx) }

    Box {
        ComposerTextButton(
            icon = Svg.shield,
            label = label,
            chevron = true,
            expanded = open,
            padStart = 6.dp,
            onClick = onToggle,
        )
        if (open) {
            Popup(
                popupPositionProvider = provider,
                onDismissRequest = onDismiss,
                properties = PopupProperties(focusable = true),
            ) {
                Column(
                    Modifier
                        .width(width)
                        .heightIn(max = maxHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MenuBg)
                        .roundFrame(Tokens.BorderStrong, 12.dp)
                        .padding(6.dp),
                ) {
                    // .permission-options { overflow:auto }
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        modes.forEach { mode ->
                            PermissionOption(
                                mode = mode,
                                selected = mode.id == current,
                                onClick = {
                                    onDismiss()
                                    onPickPermission(mode.id)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** .permission-option { grid: 22px | 1fr | 18px; gap:8; padding:9; radius:8 } */
@Composable
private fun PermissionOption(
    mode: PermissionModeUi,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // .permission-option-icon { 18x18; margin-top:1px } → 列宽 22
        Box(Modifier.size(22.dp), contentAlignment = Alignment.TopStart) {
            WebuiIcon(mode.icon, Tokens.Muted, 16.dp)
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                mode.label,
                color = Tokens.Text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium, // css font-weight:560
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                mode.description,
                color = Tokens.Faint,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
        }
        Box(Modifier.size(18.dp), contentAlignment = Alignment.TopStart) {
            if (selected) WebuiIcon(SvgCheck, Tokens.Text, 15.dp)
        }
    }
}

/** .model-picker > .model-trigger + .model-menu（Reasoning / Permission / Model 三段） */
@Composable
private fun ModelPicker(
    modifier: Modifier = Modifier,
    open: Boolean,
    modelLabel: String,
    effortLabel: String,
    models: List<ModelInfo>,
    effort: String?,
    effortOptions: List<String>,
    permission: String,
    permissionModes: List<PermissionModeUi>,
    width: Dp,
    maxHeight: Dp,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onPickModel: (ModelInfo) -> Unit,
    onPickEffort: (String) -> Unit,
    onPickPermission: (String) -> Unit,
) {
    val strings = LocalWebuiStrings.current
    val density = LocalDensity.current
    val gapPx = with(density) { 36.dp.roundToPx() }
    val marginPx = with(density) { 8.dp.roundToPx() }
    val provider = remember(gapPx, marginPx) { MenuAbove(gapPx, marginPx) }

    Box(modifier) {
        // .model-trigger { min-width:112; max-width:160; padding:0 7 0 9; gap:5 }
        Row(
            Modifier
                .height(Tokens.ButtonH)
                .widthIn(min = 112.dp)
                .clip(RoundedCornerShape(Tokens.RadiusButton))
                .background(if (open) Tokens.Hover else Color.Transparent)
                .clickable(onClick = onToggle)
                .padding(start = 9.dp, end = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            // #modelLabel { max-width:150; overflow:hidden; text-overflow:ellipsis }
            Text(
                modelLabel,
                modifier = Modifier.weight(1f, fill = false),
                color = Tokens.Muted,
                fontSize = Tokens.FontMeta, // 10.5
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // #effortLabel { font:10px var(--mono) }
            Text(
                effortLabel,
                color = Tokens.Muted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
            )
            WebuiIcon(Svg.chevronDown, Tokens.Faint, 12.dp)
        }

        if (open) {
            Popup(
                popupPositionProvider = provider,
                onDismissRequest = onDismiss,
                properties = PopupProperties(focusable = true),
            ) {
                Column(
                    Modifier
                        .width(width)
                        .heightIn(max = maxHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MenuBg)
                        .roundFrame(Tokens.BorderStrong, 12.dp)
                        .padding(6.dp),
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        // ---------- Reasoning ----------
                        MenuTitle(strings.reasoning)
                        effortOptions.forEach { value ->
                            ModelOptionRow(
                                title = strings.reasoningLabel(value),
                                selected = value == effort,
                                onClick = {
                                    onDismiss()
                                    onPickEffort(value)
                                },
                            )
                        }

                        MenuSeparator()

                        // ---------- Permission ----------
                        MenuTitle(strings.permissions)
                        permissionModes.forEach { mode ->
                            ModelOptionRow(
                                title = mode.label,
                                selected = mode.id == permission,
                                onClick = {
                                    onDismiss()
                                    onPickPermission(mode.id)
                                },
                            )
                        }

                        MenuSeparator()

                        // ---------- Model ----------
                        MenuTitle(strings.model)
                        models.forEach { model ->
                            ModelOptionRow(
                                title = model.label,
                                selected = model.label == modelLabel,
                                onClick = {
                                    onDismiss()
                                    onPickModel(model)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** .model-menu-title-row { height:28; padding:0 7 } + .model-menu-title { 11px; weight:500; tertiary } */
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
            fontSize = Tokens.FontTitle, // 11
            fontWeight = FontWeight.Medium,
        )
    }
}

/** .model-menu-separator { height:1px; margin:5px 3px; background:var(--app-border-default) } */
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

/** .model-option { padding:9px 10px; radius:8; gap:10 } + selected { background:#353535; ✓ } */
@Composable
private fun ModelOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MenuSelected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = Tokens.TextStrong, // .model-option strong { color: var(--text-strong) }
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold, // css font-weight:590
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            if (selected) WebuiIcon(SvgCheck, Tokens.Success, 15.dp) // .model-check { color: var(--success) }
        }
    }
}

/* ================================ 右侧 ================================ */

/**
 * .context-usage { width:18; height:28; svg 12x12; track opacity:.16; progress stroke-width:2; rotate(-90deg) }
 * 没有上下文用量数据时按 [hidden] 处理（手机断点 CSS 本身也是 display:none）。
 */
@Composable
private fun ContextUsage(percent: Float) {
    if (percent <= 0f) return

    Box(
        Modifier.size(width = 18.dp, height = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(12.dp)) {
            val strokeWidth = 2.dp.toPx()
            val radius = (size.minDimension - strokeWidth) / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(
                color = Tokens.Faint.copy(alpha = 0.16f),
                radius = radius,
                center = center,
                style = Stroke(width = strokeWidth),
            )
            drawArc(
                color = Tokens.Faint,
                startAngle = -90f,
                sweepAngle = 360f * percent.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
    }
}

/** .send-button { 32x32; radius:9; background:#ECECEC; color:#171717; :disabled{opacity:.35} } */
@Composable
private fun SendButton(
    busy: Boolean,
    enabled: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    Box(
        Modifier
            .size(Tokens.SendButton)
            .clip(CircleShape)   // .send-button{border-radius:50%}（后段覆盖）
            .background(Color(0xFFF2F2F2))  // background:var(--app-text)
            .alpha(if (enabled) 1f else 0.35f)
            .clickable(enabled = enabled) { if (busy) onStop() else onSend() },
        contentAlignment = Alignment.Center,
    ) {
        WebuiIcon(
            svg = if (busy) Svg.square else Svg.arrowUp,
            tint = SendIconTint,
            sizeDp = if (busy) 18.dp else 16.dp, // [data-submit-mode=stop] svg{18px}
        )
    }
}

/* ================================ 文字按钮 ================================ */

/**
 * .composer-text-button { height:30; gap:5; padding:0 8; radius:8; color:var(--app-text-secondary) }
 * [aria-expanded=true] { background:var(--app-hover) }
 */
@Composable
private fun ComposerTextButton(
    icon: String?,
    label: String,
    chevron: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    labelMax: Dp = Dp.Infinity,
    padStart: Dp = 7.dp,
    padEnd: Dp = 7.dp,
) {
    // 后段覆盖：.composer-text-button{height:28px;gap:5px;padding:0 7px;border-radius:7px;font-size:12px;line-height:18px}
    Row(
        Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (expanded) Tokens.Hover else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = padStart, end = padEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            WebuiIcon(icon, Tokens.TextApp, 14.dp)
        }
        Text(
            label,
            modifier = Modifier.widthIn(max = labelMax).weight(1f, fill = false),
            color = Tokens.TextApp,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (chevron) {
            WebuiIcon(Svg.chevronDown, Tokens.Faint, 12.dp)
        }
    }
}

/* ================================ 数据 / 常量 ================================ */

private val ComposerBg = Tokens.Surface        // .composer background:#242424
private val MenuBg = Color(0xFF292929)         // .permission-menu / .model-menu
private val MenuSelected = Color(0xFF353535)   // .model-option.selected
private val SendIconTint = Color(0xFF181818)  // color: var(--app-main)   // .send-button color
private val ComposerFocusBorder = Color(0xFF60605D) // .composer:focus-within border-color

/** codex-icons.js 的 `check`（object Svg 里还没有）。 */
private const val SvgCheck = """<path d="M20 6 9 17l-5-5"/>"""

/** app.js permissionModes + i18n.js 中文描述。 */
private data class PermissionModeUi(
    val id: String,
    val label: String,
    val description: String,
    val icon: String,
)

private val PermissionModes = listOf(
    PermissionModeUi(
        id = "default",
        label = "请求审批",
        description = "编辑工作区外的文件或使用互联网前始终请求许可",
        icon = Svg.shield,
    ),
    PermissionModeUi(
        id = "guardian-approvals",
        label = "代我审批",
        description = "仅在检测到可能不安全的操作时请求许可",
        icon = Svg.shield,
    ),
    PermissionModeUi(
        id = "full-access",
        label = "完全访问权限",
        description = "所有文件、命令与网络操作完全放行",
        icon = Svg.terminal,
    ),
)


/** 自动补全浮层定位：贴在 form.composer 上方 8px（web 的 bottom:calc(100% + 8px)）。 */
private class AutocompleteAbove(
    private val anchor: IntOffset?,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupSize: IntSize,
    ): IntOffset {
        val top = anchor ?: return IntOffset(0, 0)
        val y = (top.y - popupSize.height - 8).coerceAtLeast(0)
        return IntOffset(top.x.coerceAtLeast(0), y)
    }
}
