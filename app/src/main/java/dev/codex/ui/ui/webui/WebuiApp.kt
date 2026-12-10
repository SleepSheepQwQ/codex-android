package dev.codex.ui.ui.webui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.codex.ui.ModelInfo
import dev.codex.ui.Block
import dev.codex.ui.WebuiNotifications
import dev.codex.ui.codex.RequestId
import dev.codex.ui.codex.obj
import dev.codex.ui.codex.str
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.ruleBottom
import dev.codex.ui.ui.webui.FileSearchItem
import dev.codex.ui.ui.canvas.ruleTop

/**
 * 1:1 复刻 index.html 的 .app-shell：
 *
 *   <div id="app" class="app-shell">     grid: 275px | 1fr | 0
 *     <header class="topbar">            grid: 1fr | auto (手机)
 *     <aside class="sidebar">            fixed 抽屉 (手机)
 *     <main class="conversation-shell">
 *       <section class="conversation">
 *       <div class="composer-dock"><form class="composer">
 */

private val SidebarBg = Color(0xFF202020)
private val MenuBg = Color(0xFF292929)

@Composable
fun WebuiApp(
    blocks: List<Block>,
    connected: Boolean,
    busy: Boolean,
    status: String,
    threadTitle: String,
    threadPath: String,
    modelLabel: String,
    currentModelId: String? = null,
    effortLabel: String,
    permissionLabel: String,
    models: List<ModelInfo>,
    input: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onNewTask: () -> Unit,
    onCompact: () -> Unit = {},
    onMcpStatus: () -> Unit = {},
    onTaskStatus: () -> Unit = {},
    onPickModel: (ModelInfo) -> Unit,
    onPickEffort: (String) -> Unit,
    onPickPermission: (String) -> Unit,
    onOpenThreads: () -> Unit,
    onDecision: (RequestId, String) -> Boolean = { _, _ -> false },
    onFolderPicked: (String) -> Unit = {},
    onProjectlessPicked: () -> Unit = {},
    onListFolders: (String, (Result<List<String>>) -> Unit) -> Unit = { _, _ -> },
    searchFiles: suspend (String, String) -> List<FileSearchItem> = { _, _ -> emptyList() },
    projectLabel: String = "Tasks",
    permission: String = "ask",
    effort: String? = null,
    usagePercent: Float? = null,
    usageText: String? = null,
    threads: List<dev.codex.ui.ThreadInfo> = emptyList(),
    sideTasks: List<dev.codex.ui.SideTask> = emptyList(),
    currentThreadId: String? = null,
    onSelectThread: (String) -> Unit = {},
    onDeleteThread: (String) -> Unit = {},
    accountName: String = "设置",
    accountInitials: String = "?",
    accountPlan: String = "",
    accountCanLogout: Boolean = false,
    accountError: String? = null,
    onAccountRefresh: () -> Unit = {},
    onLogout: () -> Unit = {},
    onAccountErrorShown: () -> Unit = {},
    error: String? = null,
    onErrorShown: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("codex_ui_state", android.content.Context.MODE_PRIVATE)
    }
    var sidebarOpen by remember { mutableStateOf(false) }
    var summaryOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var sidePanelOpen by remember { mutableStateOf(false) }
    var bottomPanelOpen by remember { mutableStateOf(false) }
    var folderOpen by remember { mutableStateOf(false) }
    var fullAccessConfirm by remember { mutableStateOf(false) }
    var reviewInitialTab by remember { mutableStateOf<String?>(null) }
    var planMode by remember { mutableStateOf(false) }
    var toastText by remember { mutableStateOf<String?>(null) }
    var autoReviewEnabled by remember {
        mutableStateOf(preferences.getBoolean("permission_auto_review_visible", true))
    }
    var fullAccessEnabled by remember {
        mutableStateOf(preferences.getBoolean("permission_full_access_visible", true))
    }
    var taskNotifyEnabled by remember {
        mutableStateOf(preferences.getBoolean("task_notify_enabled", true))
    }
    var language by remember {
        mutableStateOf(preferences.getString("language", "system") ?: "system")
    }
    val strings = remember(language) { webuiStrings(language) }
    var wasBusy by remember { mutableStateOf(false) }
    var appVisible by remember { mutableStateOf(true) }
    val reviewDiff = remember(blocks) {
        blocks.asReversed().firstOrNull { block -> reviewDiffFor(block) != null }?.let { reviewDiffFor(it) }
    }
    val reviewFileCount = remember(reviewDiff) {
        reviewDiff?.lineSequence()
            ?.count { it.startsWith("diff --git ") }
            ?.takeIf { it > 0 }
            ?: reviewDiff?.lineSequence()?.count { it.startsWith("+++ ") }
            ?: 0
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> appVisible = true
                Lifecycle.Event.ON_STOP -> appVisible = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        appVisible = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            taskNotifyEnabled = false
            preferences.edit().putBoolean("task_notify_enabled", false).apply()
        }
    }

    LaunchedEffect(Unit) {
        WebuiNotifications.createChannel(context)
        if (taskNotifyEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(busy, taskNotifyEnabled, appVisible, threadTitle) {
        if (busy) {
            wasBusy = true
        } else if (wasBusy) {
            wasBusy = false
            if (taskNotifyEnabled && !appVisible) {
                WebuiNotifications.showTaskCompleted(context, threadTitle)
            }
        }
    }

    LaunchedEffect(error) {
        if (error != null) {
            toastText = error
            onErrorShown()
        }
    }
    LaunchedEffect(accountError) {
        if (accountError != null) {
            toastText = accountError
            onAccountErrorShown()
        }
    }

    fun closeTopLayer(): Boolean = when {
        settingsOpen -> { settingsOpen = false; true }
        folderOpen -> { folderOpen = false; true }
        sidebarOpen -> { sidebarOpen = false; true }
        sidePanelOpen -> { sidePanelOpen = false; true }
        summaryOpen -> { summaryOpen = false; true }
        bottomPanelOpen -> { bottomPanelOpen = false; true }
        else -> false
    }

    fun openSidebar() {
        sidebarOpen = true
        summaryOpen = false
        sidePanelOpen = false
    }

    fun openSummary() {
        summaryOpen = true
        sidePanelOpen = false
        sidebarOpen = false
    }

    fun openSidePanel() {
        sidePanelOpen = true
        summaryOpen = false
        sidebarOpen = false
        bottomPanelOpen = false
    }

    fun toggleBottomPanel() {
        bottomPanelOpen = !bottomPanelOpen
        if (bottomPanelOpen) sidePanelOpen = false
    }

    BackHandler(enabled = settingsOpen || folderOpen || sidebarOpen || sidePanelOpen || summaryOpen || bottomPanelOpen) {
        closeTopLayer()
    }

    // 项目目录由 app-server 读取，避免 Android App 沙盒看不到 Termux home。
    fun normalizeFolderPath(value: String): String {
        val trimmed = value.trim()
        return when {
            trimmed == "~" -> "/data/data/com.termux/files/home"
            trimmed.startsWith("~/") ->
                "/data/data/com.termux/files/home/" + trimmed.removePrefix("~/")
            trimmed.isBlank() -> "/data/data/com.termux/files/home"
            else -> trimmed
        }
    }
    var folderPath by remember(threadPath) {
        mutableStateOf(
            normalizeFolderPath(
                threadPath.ifBlank { "/data/data/com.termux/files/home" }
            )
        )
    }
    var folderEntries by remember { mutableStateOf<List<String>>(emptyList()) }
    var folderError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(folderOpen, folderPath) {
        if (!folderOpen) return@LaunchedEffect
        val requested = folderPath
        folderError = null
        onListFolders(requested) { result ->
            if (folderPath != requested) return@onListFolders
            result.onSuccess { folderEntries = it }
                .onFailure {
                    folderEntries = emptyList()
                    folderError = it.message ?: "无法读取文件夹"
                }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment ?: uri.toString()
            toastText = strings.tr("已选择：$name", "Selected: $name")
        }
    }
    // 语音输入走系统识别界面（RecognizerIntent），不申请 RECORD_AUDIO
    val voicePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { spoken -> onInput(if (input.isBlank()) spoken else input + " " + spoken) }
    }

    CompositionLocalProvider(LocalWebuiStrings provides strings) {
        Box(
            Modifier
            .fillMaxSize()
            .background(Tokens.Bg)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (event.key == Key.Escape) return@onPreviewKeyEvent closeTopLayer()
                if (event.isCtrlPressed || event.isMetaPressed) {
                    when (event.key) {
                        Key.K -> {
                            closeTopLayer()
                            planMode = false
                            onNewTask()
                            true
                        }
                        Key.B -> {
                            if (sidebarOpen) sidebarOpen = false else openSidebar()
                            true
                        }
                        Key.J -> {
                            toggleBottomPanel()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
        ) {
        Column(Modifier.fillMaxSize()) {
            // ---------- .topbar { height:46px; grid-template-columns: minmax(0,1fr) auto } ----------
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(Tokens.TopbarH)
                    .background(Tokens.Bg)
                    .ruleBottom(Tokens.Border),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // .thread-heading { padding-left:14px; gap:10px; font-weight:580 }
                // .thread-heading{padding:0 18px} + @media(max-width:720px){padding-left:14px}
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 14.dp, end = 18.dp)
                ) {
                    Text(
                        if (currentThreadId == null) strings.newTask else threadTitle,
                        color = Tokens.Text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (threadPath.isNotBlank()) {
                        Text(
                            threadPath,
                            color = Tokens.Faint,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // .top-actions { gap:2px; padding:0 6px } + .icon-button{32x32;radius:8}
                Row(
                    // .top-actions{gap:2px;padding:0 6px}
                    Modifier.padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TopAction(
                        svg = Svg.panelLeft,
                        desc = "Toggle sidebar",
                        pressed = sidebarOpen,
                    ) {
                        if (sidebarOpen) sidebarOpen = false else openSidebar()
                    }
                    TopAction(
                        svg = Svg.panelBottom,
                        desc = "Toggle terminal panel",
                        pressed = bottomPanelOpen,
                    ) { toggleBottomPanel() }
                    TopAction(
                        svg = Svg.info,
                        desc = "Toggle summary",
                        pressed = summaryOpen,
                    ) {
                        if (summaryOpen) summaryOpen = false else openSummary()
                    }
                    TopAction(
                        svg = Svg.panelRight,
                        desc = "Toggle side panel",
                        pressed = sidePanelOpen,
                    ) {
                        if (sidePanelOpen) sidePanelOpen = false else openSidePanel()
                    }
                }
            }

            // ---------- .conversation ----------
            Box(Modifier.weight(1f)) {
                WebuiConversation(
                    blocks = blocks,
                    connected = connected,
                    cwd = threadPath,
                    onDecision = { id, d ->
                        if (!onDecision(id, d)) toastText = "审批发送失败，请重试"
                    },
                    onOpenReview = {
                        sidePanelOpen = true
                        reviewInitialTab = "review"
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // ---------- .bottom-panel（grid row 3，高度 min(34vh,300px)） ----------
            if (bottomPanelOpen) {
                val screenH = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
                WebuiBottomPanel(
                    height = minOf(screenH * 0.34f, 300.dp),
                    onClose = { bottomPanelOpen = false },
                    onOpenFiles = { folderOpen = true },
                    onAction = { toastText = it },
                )
            }

            // ---------- .composer-dock { padding:8px } ----------
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Tokens.Bg)
                    .padding(8.dp)
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                WebuiComposer(
                    input = input,
                    onInput = onInput,
                    placeholder = if (planMode) strings.plannerPrompt else strings.composerPrompt,
                    busy = busy,
                    modelLabel = modelLabel,
                    currentModelId = currentModelId,
                    effortLabel = effortLabel,
                    permissionLabel = if (planMode) strings.planMode else strings.permissionLabel(permission),
                    models = models,
                    permission = permission,
                    effort = effort,
                    onSend = onSend,
                    onStop = onStop,
                    onPickModel = onPickModel,
                    onPickEffort = onPickEffort,
                    onPickPermission = { id ->
                        when {
                            id == "guardian-approvals" && !autoReviewEnabled ->
                                toastText = strings.tr("“代我审批”已在设置中隐藏", "Approve for me is hidden in Settings")
                            id == "full-access" && !fullAccessEnabled ->
                                toastText = strings.tr("“完全访问权限”已在设置中隐藏", "Full access is hidden in Settings")
                            id == "full-access" && fullAccessEnabled ->
                                fullAccessConfirm = true
                            else -> onPickPermission(id)
                        }
                    },
                    threads = threads,
                    currentThreadId = currentThreadId,
                    cwd = threadPath,
                    searchFiles = searchFiles,
                    onOpenThread = { id -> onSelectThread(id) },
                    onOpenFolder = { folderOpen = true },
                    onOpenProjectless = onProjectlessPicked,
                    onCompact = onCompact,
                    onStatus = onTaskStatus,
                    onMcpStatus = onMcpStatus,
                    projectLabel = projectLabel,
                    showProject = currentThreadId == null,
                    usagePercent = usagePercent,
                    autoReviewVisible = autoReviewEnabled,
                    fullAccessVisible = fullAccessEnabled,
                    onAdd = {
                        toastText = strings.tr(
                            "附件需要原生桌面附件桥。",
                            "File attachments require the native desktop attachment bridge.",
                        )
                    },
                    onProject = { folderOpen = true },
                    onSlashCommand = { command ->
                        toastText = when (command) {
                            "status" -> {
                                onTaskStatus()
                                null
                            }
                            "plan" -> {
                                planMode = !planMode
                                if (planMode) strings.tr("已开启 Plan mode", "Plan mode on") else strings.tr("已关闭 Plan mode", "Plan mode off")
                            }
                            "mcp" -> {
                                onMcpStatus()
                                strings.tr("正在读取 MCP 状态…", "Loading MCP status…")
                            }
                            "compact" -> {
                                onCompact()
                                strings.tr("正在压缩上下文…", "Compacting context…")
                            }
                            else -> strings.tr("命令 /$command 暂不可用", "Command /$command is unavailable")
                        }
                    },
                    onMic = {
                        runCatching {
                            voicePicker.launch(
                                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                                }
                            )
                        }.onFailure { toastText = strings.tr("设备没有语音识别服务", "No speech recognition service is available") }
                    },
                )
            }
        }

        // 手机端固定浮层都从 topbar 下方开始（CSS: inset:46px 0 0）。
        val overlayModifier = Modifier
            .fillMaxSize()
            .padding(top = Tokens.TopbarH)

        // ---------- .summary-panel / .side-panel (同一时刻只显示一个) ----------
        Box(overlayModifier) {
            WebuiSummaryPanel(
                visible = summaryOpen,
                workspace = threadPath.substringAfterLast('/').ifBlank { null },
                branch = null,
                modelLabel = modelLabel,
                effortLabel = effortLabel,
                permissionLabel = strings.permissionLabel(permission),
                usageText = usageText,
                sideTaskCount = sideTasks.size,
                onClose = { summaryOpen = false },
            )
            WebuiSidePanel(
                visible = sidePanelOpen,
                changeCount = reviewFileCount,
                reviewDiff = reviewDiff,
                sideTasks = sideTasks,
                onClose = {
                    sidePanelOpen = false
                    reviewInitialTab = null
                },
                onOpenSideTask = { id ->
                    sidePanelOpen = false
                    onSelectThread(id)
                },
                onOpenFiles = { folderOpen = true },
                onUndoPatch = {
                    toastText = strings.tr("撤销暂不支持（app-server 未暴露接口）", "Undo is not supported by app-server")
                },
                initialTab = reviewInitialTab ?: "launcher",
                onAction = { toastText = it },
            )
        }

        // ---------- .sidebar (手机: fixed 抽屉) ----------
        if (sidebarOpen) {
            Box(
                overlayModifier
                    .background(Color(0x66000000))
                    .clickable { sidebarOpen = false }
            )
            Box(overlayModifier) {
                WebuiSidebar(
                    threads = threads,
                    currentThreadId = currentThreadId,
                    connected = connected,
                    statusText = status,
                    onNewTask = {
                        sidebarOpen = false
                        planMode = false
                        onNewTask()
                    },
                    onSelectThread = { sidebarOpen = false; onSelectThread(it) },
                    onDeleteThread = onDeleteThread,
                    onRefresh = onOpenThreads,
                    onSettings = {
                        sidebarOpen = false
                        settingsOpen = true
                    },
                    onOpenProjects = { folderOpen = true },
                    onUsage = {
                        sidebarOpen = false
                        sidePanelOpen = false
                        summaryOpen = true
                    },
                    accountName = accountName,
                    accountInitials = accountInitials,
                    accountPlan = accountPlan,
                    accountCanLogout = accountCanLogout,
                    onLogout = onLogout,
                    onAction = { toastText = it },
                )
            }
        }

        // 对话框不依赖任何抽屉的可见状态。
        if (fullAccessConfirm) {
            FullAccessConfirmDialog(
                onConfirm = {
                    fullAccessConfirm = false
                    onPickPermission("full-access")
                },
                onDismiss = { fullAccessConfirm = false },
            )
        }
        WebuiSettingsDialog(
            visible = settingsOpen,
            modelLabel = modelLabel,
            effortLabel = effortLabel,
            permissionLabel = strings.permissionLabel(permission),
            projectValue = projectLabel,
            autoReviewEnabled = autoReviewEnabled,
            fullAccessEnabled = fullAccessEnabled,
            taskNotifyEnabled = taskNotifyEnabled &&
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    WebuiNotifications.permissionGranted(context)),
            language = language,
            accountName = accountName,
            accountInitials = accountInitials,
            accountPlan = accountPlan,
            accountCanLogout = accountCanLogout,
            onAutoReviewChanged = { enabled ->
                autoReviewEnabled = enabled
                preferences.edit().putBoolean("permission_auto_review_visible", enabled).apply()
                if (!enabled && permission == "guardian-approvals") {
                    onPickPermission("default")
                }
            },
            onFullAccessChanged = { enabled ->
                fullAccessEnabled = enabled
                preferences.edit().putBoolean("permission_full_access_visible", enabled).apply()
                if (!enabled && permission == "full-access") {
                    onPickPermission("default")
                }
            },
            onTaskNotifyChanged = { enabled ->
                taskNotifyEnabled = enabled
                preferences.edit().putBoolean("task_notify_enabled", enabled).apply()
                if (enabled) {
                    WebuiNotifications.createChannel(context)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            },
            onLanguageChanged = { next ->
                language = next
                preferences.edit().putString("language", next).apply()
            },
            onAccountRefresh = onAccountRefresh,
            onLogout = onLogout,
            onClose = { settingsOpen = false },
        )
        WebuiFolderDialog(
            visible = folderOpen,
            currentPath = folderPath,
            entries = folderEntries,
            error = folderError,
            onPick = { picked ->
                onFolderPicked(picked)
                planMode = false
                onNewTask()
                toastText = strings.tr("工作目录：$picked", "Working directory: $picked")
                folderOpen = false
            },
            onPickProjectless = {
                onProjectlessPicked()
                planMode = false
                onNewTask()
                toastText = strings.tr("新任务不使用项目", "The new task will not use a project")
                folderOpen = false
            },
            onClose = { folderOpen = false },
            onNavigate = { folderPath = normalizeFolderPath(it) },
        )

        // toast 必须是根 Box 的最后一个 child，才能盖住所有浮层。
        WebuiToast(text = toastText)
        LaunchedEffect(toastText) {
            if (toastText != null) {
                kotlinx.coroutines.delay(2200)
                toastText = null
            }
        }
    }
    }
}

@Composable
private fun TopAction(
    svg: String,
    desc: String,
    pressed: Boolean = false,
    onClick: () -> Unit,
) {
    // .icon-button{width:32px;height:32px;border-radius:8px} + .icon-slot>svg{16px}
    Box(
        Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) Tokens.Hover else Color.Transparent)
            .semantics {
                contentDescription = desc
                role = Role.Button
            }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        WebuiIcon(svg, Tokens.Muted, 16.dp)
    }
}

/** 圆角 1dp 描边（Canvas 绘制；Compose 的 border 不能和 clip 共用同一边）。 */
internal fun Modifier.roundFrame(color: Color, radius: Dp): Modifier = drawBehind {
    val w = 1.dp.toPx()
    drawRoundRect(
        color = color,
        size = Size(size.width - w, size.height - w),
        topLeft = Offset(w / 2f, w / 2f),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(w),
    )
}


/** 取一个 block 里可审阅的 diff：Tool 的 turn-diff 输出，或 fileChange 审批的 changes。 */
private fun reviewDiffFor(block: Block): String? = when (block) {
    is Block.Tool -> {
        val output = block.output.orEmpty()
        if (output.contains("diff --git ") || output.contains("\n@@")) output else null
    }
    is Block.Ask -> if (block.method.endsWith("fileChange/requestApproval") ||
        block.params.obj("changes") != null
    ) {
        approvalChangesDiff(block.params)
    } else null
    else -> null
}

/** 从 fileChange 审批的 params.changes 拼出统一 diff（供审阅面板）。 */
private fun approvalChangesDiff(params: JsonObject): String {
    val changes = params["changes"] as? JsonArray ?: return ""
    return changes.mapNotNull { element ->
        val change = element as? JsonObject ?: return@mapNotNull null
        val path = change.str("path") ?: return@mapNotNull null
        val diff = change.str("diff").orEmpty()
        when {
            diff.startsWith("diff --git ") -> diff
            diff.startsWith("@@") ->
                "diff --git a/$path b/$path\n--- a/$path\n+++ b/$path\n$diff"
            diff.isBlank() -> ""
            else -> diff
        }
    }.filter { it.isNotBlank() }.joinToString("\n")
}
