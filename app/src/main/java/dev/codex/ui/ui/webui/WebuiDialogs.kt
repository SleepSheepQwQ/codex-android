package dev.codex.ui.ui.webui

import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.ruleBottom
import dev.codex.ui.ui.canvas.ruleTop

/**
 * codex-webui 的三个浮层，逐节点复刻 index.html / style.css：
 *
 *   1. <dialog class="folder-dialog">      项目选择（.folder-card / .folder-head / .folder-path-row /
 *                                          .folder-list / .folder-item / .folder-actions）
 *   2. <div class="toast">                 底部提示（fixed bottom:132px，淡入 + 上移 12px）
 *   3. <dialog class="settings-dialog">    设置壳（.settings-nav 232 + .settings-content）
 *
 * 只做结构与样式；没有业务回调的参数一律渲染成静态控件（如 .folder-go 的“前往”）。
 *
 * 无法映射的 CSS：
 *   - backdrop-filter: blur()/blur(3px) —— Compose 没有“模糊背后内容”的对应物，
 *     Modifier.blur 模糊的是自身内容，只会画一层遮罩色。
 *   - box-shadow: 0 24px 80px / 0 14px 35px —— 不加阴影，保持平面（与现有 WebuiApp 一致）。
 *   - transition:.18s —— 仅 toast 用 tween(180) 复刻；其余控件无 CSS transition。
 *   - letter-spacing/text-transform:uppercase —— 中文无大小写，只保留 letter-spacing。
 */

/* ---------- 颜色：style.css 字面量（没有对应 --app-* 令牌的） ---------- */

private val FolderBg = Color(0xFF222222)         // .folder-dialog {background:#222}
private val FolderPathBg = Color(0xFF191919)     // .folder-path-row input {background:#191919}
private val FolderPathFocus = Color(0xFF666666)  // .folder-path-row input:focus {border-color:#666}
private val FolderItemIcon = Color(0xFFBCBCB7)   // .folder-item .icon-slot {color:#bcbcb7}
private val DialogScrim = Color(0x9E000000)      // .folder-dialog::backdrop {background:rgba(0,0,0,.62)}
private val ToastBg = Tokens.Panel                  // .toast{background:var(--app-panel)}（后段覆盖）
private val SettingsBg = Color(0xFF191919)       // .settings-dialog {background:#191919}
private val PrimaryButtonBg = Color(0xFFECECEC)  // .folder-go,.folder-confirm {background:#ececec}
private val PrimaryButtonFg = Color(0xFF171717)  // .folder-go,.folder-confirm {color:#171717}

/** codex-icons.js 里 Svg 对象（WebuiIcon.kt）尚未收录的节点，原样抄来，避免改别的文件。 */
private object Glyph {
    const val chevronLeft = """<path d="m15 18-6-6 6-6"/>"""
    const val file = """<path d="M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z"/><path d="M14 2v4a2 2 0 0 0 2 2h4"/>"""
    const val monitor = """<rect width="20" height="14" x="2" y="3" rx="2"/><line x1="8" x2="16" y1="21" y2="21"/><line x1="12" x2="12" y1="17" y2="21"/>"""
    const val userRound = """<circle cx="12" cy="8" r="5"/><path d="M20 21a8 8 0 0 0-16 0"/>"""
    const val globe = """<circle cx="12" cy="12" r="10"/><path d="M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20"/><path d="M2 12h20"/>"""
    const val gitBranch = """<line x1="6" x2="6" y1="3" y2="15"/><circle cx="18" cy="6" r="3"/><circle cx="6" cy="18" r="3"/><path d="M18 9a9 9 0 0 1-9 9"/>"""
    const val list = """<path d="M3 12h.01"/><path d="M3 18h.01"/><path d="M3 6h.01"/><path d="M8 12h13"/><path d="M8 18h13"/><path d="M8 6h13"/>"""
}

/* ==========================================================================================
 * 1. 项目选择对话框
 *
 * <dialog class="folder-dialog">
 *   <form class="folder-card">
 *     <div class="folder-head"><div><strong>Project</strong><span>Choose where…</span></div><button class="icon-button">x</button></div>
 *     <div class="folder-path-row"><button class="icon-button">arrowUp</button><input><button class="folder-go">Go</button></div>
 *     <div class="folder-list">… .folder-item …</div>
 *     <div class="folder-actions"><span>…</span><button class="folder-cancel">Cancel</button><button class="folder-confirm">Use this folder</button></div>
 *   </form>
 * </dialog>
 * ========================================================================================== */

@Composable
fun WebuiFolderDialog(
    visible: Boolean,
    currentPath: String,
    entries: List<String>,
    error: String? = null,
    onPick: (String) -> Unit,
    onPickProjectless: () -> Unit = {},
    onClose: () -> Unit,
    onNavigate: (String) -> Unit = {},
) {
    if (!visible) return
    val strings = LocalWebuiStrings.current

    // 选中项与地址栏输入都以 currentPath 归零：换目录后不保留旧选择。
    var selected by remember(currentPath) {
        mutableStateOf(currentPath.trimEnd('/').ifBlank { "/" })
    }
    var pathText by remember(currentPath) { mutableStateOf(currentPath) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        ClearDialogDim()

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(DialogScrim) // ::backdrop
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        ) {
            // .folder-dialog {width:min(620px,calc(100vw - 28px)); max-height:min(650px,calc(100vh - 28px)); margin:auto}
            val panelWidth = minOf(620.dp, (maxWidth - 28.dp).coerceAtLeast(0.dp))
            val panelHeight = minOf(650.dp, (maxHeight - 28.dp).coerceAtLeast(0.dp))
            // .folder-card {min-height:430px}：head≈61 + path≈52 + actions≈52 + list padding 14 = 179，
            // 每个 .folder-item ≈ 8+8 padding + 18 图标 = 34。
            val naturalHeight = 179.dp + 34.dp * entries.size
            val contentHeight = naturalHeight.coerceIn(minOf(430.dp, panelHeight), panelHeight)

            Box(
                Modifier.fillMaxSize().padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                // .folder-dialog {border:1px solid var(--border-strong); border-radius:14px; background:#222}
                Column(
                    Modifier
                        .width(panelWidth)
                        .height(contentHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(FolderBg)
                        .roundFrame(Tokens.BorderStrong, 14.dp)
                        .pointerInput(Unit) { detectTapGestures { } }, // 面板吞掉点击，不触发遮罩关闭
                ) {
                    // ---------- .folder-head {padding:14px 14px 12px 17px; border-bottom:1px solid var(--border)} ----------
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .ruleBottom(Tokens.Border)
                            .padding(start = 17.dp, top = 14.dp, end = 14.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            // .folder-head strong {font-size:14px}
                            Text(strings.projects, color = Tokens.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            // .folder-head span {color:var(--faint); font-size:10.5px}
                            Text(strings.chooseTaskLocation, color = Tokens.Faint, fontSize = 10.5.sp)
                        }
                        DialogIconButton(Svg.x, onClick = onClose)
                    }

                    FolderItemRow(
                        label = strings.noProject,
                        selected = false,
                        onClick = onPickProjectless,
                    )

                    // ---------- .folder-path-row {gap:6px; padding:10px 12px; border-bottom:1px solid var(--border)} ----------
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .ruleBottom(Tokens.Border)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DialogIconButton(Svg.arrowUp, onClick = { onNavigate(parentPath(pathText)) })
                        FolderPathField(
                            value = pathText,
                            onValueChange = { pathText = it },
                            modifier = Modifier.weight(1f),
                        )
                        // .folder-go {height:32px; padding:0 12px; radius:7; background:#ececec; color:#171717}
                        FlatButton(strings.go, primary = true, onClick = { onNavigate(pathText) })
                    }

                    // ---------- .folder-list {flex:1; overflow:auto; padding:7px} ----------
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (error != null || entries.isEmpty()) {
                            // .list-state {padding:24px 12px; color:var(--faint); text-align:center}
                            Text(
                                error ?: strings.tr("没有子文件夹", "No subfolders"),
                                color = Tokens.Faint,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp),
                            )
                        } else {
                            LazyColumn(Modifier.fillMaxSize().padding(7.dp)) {
                                items(entries) { entry ->
                                    val path = childPath(currentPath, entry)
                                    FolderItemRow(
                                        label = entryLabel(entry),
                                        selected = path == selected,
                                        onClick = { selected = path },
                                    )
                                }
                            }
                        }
                    }

                    // ---------- .folder-actions {gap:7px; padding:10px 12px; border-top:1px solid var(--border)} ----------
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .ruleTop(Tokens.Border)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        // .folder-actions>span {flex:1; color:var(--faint); font:10px var(--mono)}
                        Text(
                            selected ?: strings.noFolderSelected,
                            color = Tokens.Faint,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        // .folder-cancel {border:1px solid var(--border); color:var(--muted)}
                        FlatButton(strings.cancel, primary = false, onClick = onClose)
                        // .folder-confirm:disabled {opacity:.35}
                        FlatButton(
                            strings.useThisFolder,
                            primary = true,
                            enabled = selected != null && error == null,
                            onClick = { selected?.let(onPick) },
                        )
                    }
                }
            }
        }
    }
}

/** .icon-button {32x32; border-radius:8px; color:var(--muted)} + .icon-slot>svg {16px} */
@Composable
private fun DialogIconButton(
    svg: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        WebuiIcon(svg, Tokens.Muted, 16.dp)
    }
}

/**
 * .folder-path-row input {height:32px; padding:0 9px; border:1px solid var(--border);
 * radius:7px; background:#191919; font:11px var(--mono)}
 * :focus {border-color:#666}
 */
@Composable
private fun FolderPathField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(FolderPathBg)
            .roundFrame(if (focused) FolderPathFocus else Tokens.Border, 7.dp),
        singleLine = true,
        interactionSource = interaction,
        textStyle = TextStyle(
            color = Tokens.Text,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
        ),
        cursorBrush = SolidColor(Tokens.Text),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxSize().padding(horizontal = 9.dp),
                contentAlignment = Alignment.CenterStart,
            ) { inner() }
        },
    )
}

/** .folder-item {gap:9px; padding:8px 9px; border-radius:7px} + .selected {background:#303030} */
@Composable
private fun FolderItemRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) Tokens.SurfaceHover else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        WebuiIcon(Glyph.file, FolderItemIcon, 16.dp) // .folder-item .icon-slot {color:#bcbcb7}
        Text(
            label,
            color = Tokens.Text,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace, // .folder-item span:last-child {font:11px var(--mono)}
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * .folder-go,.folder-confirm,.folder-cancel {height:32px; padding:0 12px; border-radius:7px}
 * .folder-go,.folder-confirm {background:#ececec; color:#171717}
 * .folder-cancel {border:1px solid var(--border); color:var(--muted)}
 */
@Composable
private fun FlatButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Box(
        Modifier
            .height(32.dp)
            .alpha(if (enabled) 1f else 0.35f) // .folder-confirm:disabled{opacity:.35}
            .clip(RoundedCornerShape(7.dp))
            .then(if (primary) Modifier.background(PrimaryButtonBg) else Modifier.roundFrame(Tokens.Border, 7.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (primary) PrimaryButtonFg else Tokens.Muted,
            fontSize = 13.sp, // button {font:inherit} → body 13px
            maxLines = 1,
        )
    }
}

/* ==========================================================================================
 * 2. Toast
 *
 * <div class="toast" id="toast"></div>
 * .toast {position:fixed; left:50%; bottom:132px; padding:8px 12px; border:1px solid var(--border-strong);
 *         border-radius:8px; background:#303030; font-size:11px; transform:translate(-50%,12px); opacity:0;
 *         transition:.18s; pointer-events:none}
 * .toast.show {opacity:1; transform:translate(-50%,0)}
 *
 * 用法：叠在 fillMaxSize 的 Box 最上层（fixed 定位的等价物）。自身没有 pointerInput，
 * 不拦截触摸；text 变 null 时播放 180ms 淡出，再彻底消失。
 * ========================================================================================== */

@Composable
fun WebuiToast(text: String?, modifier: Modifier = Modifier) {
    // 退出动画期间 text 已经是 null，用 lastText 兜住内容。
    var lastText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(text) { if (text != null) lastText = text }
    val shown = text ?: lastText ?: return

    val risePx = with(LocalDensity.current) { 12.dp.roundToPx() } // transform:translate(…,12px)

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = text != null,
            modifier = Modifier.padding(bottom = 132.dp), // bottom:132px
            enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { risePx },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { risePx },
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ToastBg)
                    .roundFrame(Tokens.BorderStrong, 8.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(shown, color = Tokens.Text, fontSize = 11.sp)
            }
        }
    }
}

/* ==========================================================================================
 * 3. 设置对话框（壳）
 *
 * <dialog class="settings-dialog">
 *   <div class="settings-card">
 *     <aside class="settings-nav">
 *       <button class="settings-nav-back">‹ Back to app</button>
 *       <div class="settings-nav-scroll">
 *         <section class="settings-nav-group"><h2>Personal</h2><button class="active">…</button>…</section>
 *         …
 *       </div>
 *     </aside>
 *     <main class="settings-content">
 *       <section class="settings-page">
 *         <div class="settings-section-title">Permissions</div>
 *         <div class="settings-row">…</div>
 *         <div class="settings-section-title settings-section-spaced">Notifications</div>
 *       </section>
 *     </main>
 *   </div>
 * </dialog>
 * ========================================================================================== */

@Composable
fun WebuiSettingsDialog(
    visible: Boolean,
    modelLabel: String,
    effortLabel: String,
    permissionLabel: String,
    projectValue: String = "Tasks",
    autoReviewEnabled: Boolean = true,
    fullAccessEnabled: Boolean = true,
    taskNotifyEnabled: Boolean = true,
    language: String = "system",
    accountName: String = "本地连接",
    accountInitials: String = "?",
    accountPlan: String = "",
    accountCanLogout: Boolean = false,
    onAutoReviewChanged: (Boolean) -> Unit = {},
    onFullAccessChanged: (Boolean) -> Unit = {},
    onTaskNotifyChanged: (Boolean) -> Unit = {},
    onLanguageChanged: (String) -> Unit = {},
    onAccountRefresh: () -> Unit = {},
    onLogout: () -> Unit = {},
    onClose: () -> Unit,
) {
    if (!visible) return

    var page by remember { mutableStateOf("general-settings") }
    var mobilePageOpen by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false, // .settings-dialog::backdrop {background:transparent}
            usePlatformDefaultWidth = false,
        ),
    ) {
        ClearDialogDim()

        // 最终 CSS：.settings-dialog{width:100vw;height:calc(100dvh - 46px);margin:0;padding:0;border:0;border-radius:0;background:var(--app-panel)}
        // 手机：.settings-card{display:block} + .settings-nav{display:none}
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val showNav = maxWidth >= 480.dp

            Box(Modifier.fillMaxSize().background(SettingsBg)) {
                if (showNav) {
                    Row(Modifier.fillMaxSize()) {
                        SettingsNav(
                            modifier = Modifier.width(232.dp).fillMaxHeight(),
                            active = page,
                            onActive = { page = it },
                            onClose = onClose,
                        )
                        SettingsContent(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            page = page,
                            showBack = false,
                            modelLabel = modelLabel,
                            effortLabel = effortLabel,
                            permissionLabel = permissionLabel,
                            projectValue = projectValue,
                            autoReviewEnabled = autoReviewEnabled,
                            fullAccessEnabled = fullAccessEnabled,
                            taskNotifyEnabled = taskNotifyEnabled,
                            language = language,
                            accountName = accountName,
                            accountInitials = accountInitials,
                            accountPlan = accountPlan,
                            accountCanLogout = accountCanLogout,
                            onAutoReviewChanged = onAutoReviewChanged,
                            onFullAccessChanged = onFullAccessChanged,
                            onTaskNotifyChanged = onTaskNotifyChanged,
                            onLanguageChanged = onLanguageChanged,
                            onAccountRefresh = onAccountRefresh,
                            onLogout = onLogout,
                            onBack = {},
                            onClose = onClose,
                        )
                    }
                } else if (mobilePageOpen) {
                    SettingsContent(
                        modifier = Modifier.fillMaxSize(),
                        page = page,
                        showBack = true,
                        modelLabel = modelLabel,
                        effortLabel = effortLabel,
                        permissionLabel = permissionLabel,
                        projectValue = projectValue,
                        autoReviewEnabled = autoReviewEnabled,
                        fullAccessEnabled = fullAccessEnabled,
                        taskNotifyEnabled = taskNotifyEnabled,
                        language = language,
                        accountName = accountName,
                        accountInitials = accountInitials,
                        accountPlan = accountPlan,
                        accountCanLogout = accountCanLogout,
                        onAutoReviewChanged = onAutoReviewChanged,
                        onFullAccessChanged = onFullAccessChanged,
                        onTaskNotifyChanged = onTaskNotifyChanged,
                        onLanguageChanged = onLanguageChanged,
                        onAccountRefresh = onAccountRefresh,
                        onLogout = onLogout,
                        onBack = { mobilePageOpen = false },
                        onClose = onClose,
                    )
                } else {
                    SettingsNav(
                        modifier = Modifier.fillMaxSize(),
                        active = page,
                        onActive = {
                            page = it
                            mobilePageOpen = true
                        },
                        onClose = onClose,
                    )
                }
            }
        }
    }
}

/** .settings-nav {border-right:1px solid var(--app-border-default); background:var(--app-sidebar)} */
@Composable
private fun SettingsNav(
    modifier: Modifier,
    active: String,
    onActive: (String) -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalWebuiStrings.current
    var searchQuery by remember { mutableStateOf("") }
    val localizedGroups = SettingsNavGroups.map { (title, items) ->
        strings.settingsGroup(title) to items.map { it.copy(label = strings.settingsTitle(it.id)) }
    }
    val filteredGroups = localizedGroups.mapNotNull { (title, items) ->
        val filtered = items.filter {
            searchQuery.isBlank() || it.label.contains(searchQuery, ignoreCase = true)
        }
        if (filtered.isEmpty()) null else title to filtered
    }

    Column(
        modifier
            .background(Tokens.Sidebar)
            .drawBehind {
                val w = 1.dp.toPx()
                drawLine(
                    Tokens.BorderStrong,
                    Offset(size.width - w / 2f, 0f),
                    Offset(size.width - w / 2f, size.height),
                    strokeWidth = w,
                )
            },
    ) {
        // .settings-nav {padding:0 12px 14px}；.settings-nav-toolbar-spacer 是页面 topbar 的占位，浮层里不需要。
        Column(
            Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 14.dp, top = 14.dp),
        ) {
            // .settings-nav-back {height:32px; gap:8px; margin-bottom:10px; padding:0 8px; radius:7px; font-size:12px}
            SettingsNavRow(
                svg = Glyph.chevronLeft,
                label = strings.backToApp,
                active = false,
                iconSize = 14.dp,
                gap = 8.dp,
                padH = 8.dp,
                onClick = onClose,
            )
            Spacer(Modifier.height(10.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .roundFrame(Tokens.BorderStrong, 10.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                WebuiIcon(Svg.search, Tokens.Faint, 14.dp)
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = TextStyle(color = Tokens.Text, fontSize = 12.sp),
                    cursorBrush = SolidColor(Tokens.Text),
                    decorationBox = { inner ->
                        if (searchQuery.isEmpty()) {
                            Text(strings.searchSettings, color = Tokens.Faint, fontSize = 12.sp)
                        }
                        inner()
                    },
                )
                if (searchQuery.isNotEmpty()) {
                    Box(
                        Modifier.size(24.dp).clickable { searchQuery = "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        WebuiIcon(Svg.x, Tokens.Faint, 13.dp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            filteredGroups.forEach { (title, items) ->
                // .settings-nav-group {gap:2px; margin-bottom:14px}
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // .settings-nav-group h2 {padding:0 8px 5px; color:var(--app-text-tertiary); font-size:10px;
                    //                          font-weight:600; letter-spacing:.04em; text-transform:uppercase}
                    Text(
                        title,
                        color = Tokens.Faint,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.42.sp,
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 5.dp),
                    )
                    items.forEach { item ->
                        SettingsNavRow(
                            svg = item.svg,
                            label = item.label,
                            active = item.id == active,
                            onClick = { onActive(item.id) },
                        )
                    }
                }
            }
            if (filteredGroups.isEmpty()) {
                Text(
                    strings.noMatchingSettings,
                    color = Tokens.Faint,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** .settings-nav-scroll button {height:31px; gap:9px; padding:0 9px; radius:7px; font-size:12px} */
@Composable
private fun SettingsNavRow(
    svg: String,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    iconSize: Dp = 15.dp,
    gap: Dp = 9.dp,
    padH: Dp = 9.dp,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .then(if (active) Modifier.background(Tokens.Hover) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = padH),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        WebuiIcon(svg, if (active) Tokens.Text else Tokens.Muted, iconSize)
        Text(
            label,
            color = if (active) Tokens.Text else Tokens.Muted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** .settings-content {min-width:0; overflow:auto; background:var(--app-panel)} + .settings-page */
@Composable
private fun SettingsContent(
    modifier: Modifier,
    page: String,
    showBack: Boolean,
    modelLabel: String,
    effortLabel: String,
    permissionLabel: String,
    projectValue: String,
    autoReviewEnabled: Boolean,
    fullAccessEnabled: Boolean,
    taskNotifyEnabled: Boolean,
    language: String,
    accountName: String,
    accountInitials: String,
    accountPlan: String,
    accountCanLogout: Boolean,
    onAutoReviewChanged: (Boolean) -> Unit,
    onFullAccessChanged: (Boolean) -> Unit,
    onTaskNotifyChanged: (Boolean) -> Unit,
    onLanguageChanged: (String) -> Unit,
    onAccountRefresh: () -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalWebuiStrings.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        // .settings-page {width:min(768px,100%); padding:38px 42px 48px}；≤720px 时 padding:28px 20px 36px
        val padH = if (maxWidth < 720.dp) 20.dp else 42.dp
        val padTop = if (maxWidth < 720.dp) 28.dp else 38.dp
        val padBottom = if (maxWidth < 720.dp) 36.dp else 48.dp

        Column(
            Modifier
                .widthIn(max = 768.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(start = padH, end = padH, top = padTop, bottom = padBottom),
        ) {
            // .settings-page-heading {min-height:34px; display:flex; align-items:center; margin-bottom:26px}
            // .settings-mobile-back {display:none} → ≤480px 时显示，替代被隐藏的左导航
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 34.dp)
                    .padding(bottom = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBack) {
                    DialogIconButton(Glyph.chevronLeft, onClick = onBack)
                    Spacer(Modifier.width(8.dp))
                }
                // .settings-page-heading h1 {font-size:22px; line-height:28px; font-weight:500}
                Text(
                    strings.settingsTitle(page),
                    color = Tokens.Text,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            when (page) {
                "profile" -> {
                    SettingsSectionTitle(strings.account)
                    SettingsValueRow(strings.username, accountName)
                    SettingsValueRow(strings.avatar, accountInitials)
                    SettingsValueRow(strings.plan, accountPlan.ifBlank { "API key" })
                    SettingsValueRow(strings.endpoint, "ws://127.0.0.1:8765")
                    SettingsActionRow(strings.refreshAccount, destructive = false, onClick = onAccountRefresh)
                    if (accountCanLogout) {
                        SettingsActionRow(strings.logout, destructive = true, onClick = onLogout)
                    }
                    SettingsSectionTitle(strings.sessionStorage, spaced = true)
                    SettingsValueRow(strings.location, "~/.codex/sessions")
                }
                "keyboard-shortcuts" -> {
                    SettingsSectionTitle(strings.session)
                    ShortcutRow(strings.newChat, "⌘K")
                    ShortcutRow(strings.send, "Enter")
                    ShortcutRow(strings.newline, "Shift+Enter")
                    ShortcutRow(strings.stop, "Esc")
                    SettingsSectionTitle(strings.panels, spaced = true)
                    ShortcutRow(strings.toggleSidebar, "⌘B")
                    ShortcutRow(strings.toggleTerminal, "⌘J")
                }
                "general-settings" -> {
                    SettingsSectionTitle(strings.permissionSection)
                    SettingsToggleRow(
                        label = strings.approveForMe,
                        description = strings.showAutoReview,
                        checked = autoReviewEnabled,
                        onCheckedChange = onAutoReviewChanged,
                    )
                    SettingsToggleRow(
                        label = strings.fullAccess,
                        description = strings.showFullAccess,
                        checked = fullAccessEnabled,
                        onCheckedChange = onFullAccessChanged,
                    )
                    SettingsValueRow(strings.currentPermission, permissionLabel)
                    SettingsValueRow(strings.currentProject, projectValue)
                    SettingsSectionTitle(strings.notifications, spaced = true)
                    SettingsToggleRow(
                        label = strings.taskNotifications,
                        description = strings.notifyOnComplete,
                        checked = taskNotifyEnabled,
                        onCheckedChange = onTaskNotifyChanged,
                    )
                    SettingsSectionTitle(strings.appearance, spaced = true)
                    SettingsChoiceRow(
                        label = strings.language,
                        description = strings.interfaceLanguage,
                        value = strings.languageLabel(language),
                        onClick = {
                            val values = listOf("system", "zh-CN", "en")
                            val next = values[(values.indexOf(language).coerceAtLeast(0) + 1) % values.size]
                            onLanguageChanged(next)
                        },
                    )
                }
                "agent" -> {
                    SettingsValueRow(strings.model, modelLabel)
                    SettingsValueRow(strings.reasoning, effortLabel)
                    SettingsValueRow(strings.permissions, permissionLabel)
                    SettingsValueRow(strings.webSearch, strings.automatic)
                }
                "appearance" -> {
                    SettingsValueRow(strings.theme, strings.system)
                    SettingsValueRow(strings.language, strings.languageLabel(language))
                    SettingsValueRow(strings.uiScale, strings.default)
                }
                else -> {
                    settingsReadonlyRows(page).forEach { (label, value) ->
                        SettingsValueRow(label, value)
                    }
                }
            }
        }
    }
}

/**
 * .settings-section-title
 * .settings-section-spaced {margin-top:28px}
 */
@Composable
private fun SettingsSectionTitle(
    text: String,
    spaced: Boolean = false,
) {
    Text(
        text,
        color = Tokens.Faint,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.44.sp,
        modifier = Modifier.padding(top = if (spaced) 30.dp else 2.dp, bottom = 8.dp), // 28 + 2
    )
}

/**
 * .settings-row {display:flex; justify-content:space-between; gap:18px; padding:10px 0;
 *                border-bottom:1px solid var(--app-border-default); font-size:12px}
 * 任务给定高度 44dp（CSS 原 min-height:58px）。
 * .settings-row:not(.settings-toggle-row)>span:last-child {max-width:45%; …; color:var(--app-text-secondary)}
 */
@Composable
private fun SettingsValueRow(
    label: String,
    value: String,
) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)          // .settings-row{min-height:58px}
            .padding(vertical = 10.dp)      // .settings-row{padding:10px 0}
            .ruleBottom(Tokens.BorderStrong),
    ) {
        val valueMax = maxWidth * 0.45f
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                label,
                color = Tokens.Text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium, // .settings-row strong {font-weight:560}
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                value,
                color = Tokens.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = valueMax),
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    label: String,
    destructive: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
            .ruleBottom(Tokens.BorderStrong),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = if (destructive) Tokens.Warning else Tokens.Text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        WebuiIcon(Svg.chevronDown, Tokens.Faint, 13.dp)
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp)
            .ruleBottom(Tokens.BorderStrong),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = Tokens.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(description, color = Tokens.Faint, fontSize = 10.5.sp, lineHeight = 15.sp)
        }
        Box(
            Modifier
                .width(34.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (checked) Tokens.SendButtonBg else Tokens.Fog)
                .then(if (checked) Modifier else Modifier.roundFrame(Tokens.BorderStrong, 999.dp))
                .padding(2.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .size(16.dp)
                    .background(
                        if (checked) PrimaryButtonFg else Tokens.Muted,
                        RoundedCornerShape(999.dp),
                    )
            )
        }
    }
}

@Composable
private fun SettingsChoiceRow(
    label: String,
    description: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
            .ruleBottom(Tokens.BorderStrong),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = Tokens.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(description, color = Tokens.Faint, fontSize = 10.5.sp)
        }
        Text(value, color = Tokens.TextApp, fontSize = 12.sp)
    }
}

/* ---------- 公共小件 ---------- */

/** Compose Dialog 自带 window 遮罩；关掉它，遮罩色由调用方自己画（settings 要求透明）。 */
@Composable
private fun ClearDialogDim() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window?.setDimAmount(0f)
        onDispose { }
    }
}

/** 子目录项：绝对路径原样用，否则拼到当前目录后。 */
private fun childPath(base: String, entry: String): String {
    val trimmed = entry.trimEnd('/')
    if (trimmed.isEmpty()) return base.trimEnd('/')
    if (trimmed.startsWith("/")) return trimmed
    val root = base.trimEnd('/')
    return if (root.isEmpty() || root == "/") "/$trimmed" else "$root/$trimmed"
}

/** .folder-item 的文本只有名字，路径型 entry 取最后一段。 */
private fun entryLabel(entry: String): String =
    entry.trimEnd('/').substringAfterLast('/').ifEmpty { entry }

private data class SettingsNavItem(
    val id: String,
    val label: String,
    val svg: String,
)

/** index.html 的 .settings-nav-group，全部静态（点击只切高亮，不换内容）。 */
private val SettingsNavGroups: List<Pair<String, List<SettingsNavItem>>> = listOf(
    "个人" to listOf(
        SettingsNavItem("general-settings", "通用", Svg.wrench),
        SettingsNavItem("appearance", "外观", Glyph.monitor),
        SettingsNavItem("agent", "配置", Svg.terminal),
        SettingsNavItem("profile", "个人资料", Glyph.userRound),
        SettingsNavItem("keyboard-shortcuts", "键盘快捷键", Svg.command),
    ),
    "集成" to listOf(
        SettingsNavItem("plugins-settings", "插件", Svg.wrench),
        SettingsNavItem("skills-settings", "技能", Glyph.file),
        SettingsNavItem("browser-use", "浏览器", Glyph.globe),
        SettingsNavItem("computer-use", "电脑操作", Glyph.monitor),
    ),
    "编程" to listOf(
        SettingsNavItem("connections", "连接", Glyph.monitor),
        SettingsNavItem("cloud-settings", "云端偏好设置", Glyph.globe),
        SettingsNavItem("cloud-environments", "云端环境", Glyph.globe),
        SettingsNavItem("code-review", "代码审阅", Svg.fileDiff),
        SettingsNavItem("git-settings", "Git", Glyph.gitBranch),
        SettingsNavItem("hooks-settings", "钩子", Svg.wrench),
        SettingsNavItem("worktrees", "工作树", Glyph.list),
    ),
    "已归档" to listOf(
        SettingsNavItem("data-controls", "已归档的对话", Glyph.list),
    ),
)

/** 地址栏「上箭头」：去掉最后一段（根目录保持不动）。 */
private fun parentPath(path: String): String {
    val trimmed = path.trimEnd('/')
    if (trimmed.isEmpty()) return "/"
    val idx = trimmed.lastIndexOf('/')
    return if (idx <= 0) "/" else trimmed.substring(0, idx)
}

private fun settingsReadonlyRows(page: String): List<Pair<String, String>> = when (page) {
    "plugins-settings" -> listOf("已安装插件" to "无", "插件来源" to "未配置")
    "skills-settings" -> listOf("已安装技能" to "未配置")
    "browser-use" -> listOf("浏览器访问" to "未配置", "网络访问" to "继承权限设置")
    "computer-use" -> listOf("电脑操作" to "未配置")
    "connections" -> listOf("已连接服务" to "无")
    "cloud-settings" -> listOf("Diff 视图" to "统一", "分支格式" to "默认")
    "cloud-environments" -> listOf("云端环境" to "无")
    "code-review" -> listOf("审阅说明" to "未配置")
    "git-settings" -> listOf("Git 集成" to "系统默认")
    "hooks-settings" -> listOf("已配置 Hook" to "无")
    "worktrees" -> listOf("Worktree 行为" to "默认")
    "data-controls" -> listOf("已归档对话" to "无")
    else -> listOf("页面" to page)
}

/** .shortcut-row{height:42px;display:flex;justify-content:space-between;border-bottom:1px solid border-default;12px} */
@Composable
private fun ShortcutRow(label: String, keys: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(42.dp)
            .ruleBottom(Tokens.BorderStrong),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Tokens.Text, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .roundFrame(Tokens.BorderStrong, 5.dp)
                .background(Tokens.Fog)
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Text(keys, color = Tokens.TextApp, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

/** web 的 #fullAccessDialog：开启完全访问前的风险确认。 */
@Composable
fun FullAccessConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalWebuiStrings.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(20.dp)
                .clickable(onClick = onDismiss),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Tokens.Surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WebuiIcon(Svg.triangleAlert, Tokens.Danger, 20.dp)
                    Text(
                        strings.turnOnFullAccess,
                        color = Tokens.TextStrong,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    strings.fullAccessDescription,
                    color = Tokens.Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FullAccessRiskRow(Svg.file, strings.filesFolders, strings.filesFoldersDesc)
                    FullAccessRiskRow(Svg.terminal, strings.terminalCommands, strings.terminalCommandsDesc)
                    FullAccessRiskRow(Svg.globe, strings.internetApps, strings.internetAppsDesc)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(strings.cancel, color = Tokens.Text, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onConfirm)
                            .background(Tokens.Danger)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(strings.confirm, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullAccessRiskRow(icon: String, title: String, description: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WebuiIcon(icon, Tokens.Muted, 16.dp)
        Column(Modifier.weight(1f)) {
            Text(title, color = Tokens.TextStrong, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(description, color = Tokens.TextAppTertiary, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}
