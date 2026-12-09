package dev.codex.ui.ui.webui

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/** Minimal runtime strings for the user-selectable system / zh / en modes. */
internal class WebuiStrings(private val english: Boolean) {
    fun tr(zh: String, en: String): String = if (english) en else zh

    val newTask: String get() = tr("新任务", "New task")
    val newChat: String get() = tr("新对话", "New chat")
    val projects: String get() = tr("项目", "Projects")
    val tasks: String get() = tr("任务", "Tasks")
    val searchChats: String get() = tr("搜索对话", "Search chats")
    val closeSearch: String get() = tr("关闭搜索", "Close search")
    val noMatchingChats: String get() = tr("没有匹配的对话", "No matching chats")
    val noChats: String get() = tr("没有对话", "No chats")
    val connecting: String get() = tr("正在连接 Codex…", "Connecting to Codex…")
    val profile: String get() = tr("个人资料", "Profile")
    val usage: String get() = tr("用量", "Usage")
    val settings: String get() = tr("设置", "Settings")
    val keyboardShortcuts: String get() = tr("键盘快捷键", "Keyboard shortcuts")
    val help: String get() = tr("帮助", "Help")
    val logout: String get() = tr("退出登录", "Log out")
    val connected: String get() = tr("已连接", "Connected")
    val localWorkspace: String get() = tr("本地工作区", "Local workspace")
    val deleteChat: String get() = tr("删除对话？", "Delete chat?")
    val delete: String get() = tr("删除", "Delete")
    val cancel: String get() = tr("取消", "Cancel")
    val emptyConversation: String get() = tr("我能帮你做些什么？", "What can I help you with?")
    val processing: String get() = tr("处理过程", "Worked for")
    val thinking: String get() = tr("思考中", "Thinking")
    val thinkingProcess: String get() = tr("思考过程", "Thought process")
    val generatingReasoning: String get() = tr("正在生成推理…", "Generating reasoning…")
    val generatingImage: String get() = tr("正在生成图片…", "Generating image…")
    val readingImage: String get() = tr("正在读取图片…", "Loading image…")
    val success: String get() = tr("成功", "Success")
    val failed: String get() = tr("失败", "Failed")
    val autoWrap: String get() = tr("自动换行", "Wrap")
    val noWrap: String get() = tr("不换行", "No wrap")
    val reviewReason: String get() = tr("原因", "Reason")
    val plannerPrompt: String get() = tr("描述你希望 Codex 规划的任务", "Describe what you want Codex to plan")
    val composerPrompt: String get() = tr("交给 Codex 处理", "Do anything")
    val typeToSearchFiles: String get() = tr("输入以搜索文件", "Type to search for files")
    val noCommands: String get() = tr("没有命令", "No commands")
    val chooseProject: String get() = tr("选择项目", "Choose project")
    val chooseProjectDesc: String get() = tr("选择项目以提及文件", "Select a project to mention files")
    val searchingFiles: String get() = tr("正在搜索文件…", "Searching files…")
    val noFilesOrTasks: String get() = tr("没有找到文件或任务", "No files or tasks found")
    val slashCommandMenu: String get() = tr("斜杠命令菜单", "Slash command menu")
    val mentionMenu: String get() = tr("提及菜单", "Mention menu")
    val planMode: String get() = tr("Plan mode", "Plan mode")
    val reasoning: String get() = tr("思考强度", "Reasoning")
    val permissions: String get() = tr("权限", "Permissions")
    val model: String get() = tr("模型", "Model")
    val requestApproval: String get() = tr("请求审批", "Ask for approval")
    val approveForMe: String get() = tr("代我审批", "Approve for me")
    val fullAccess: String get() = tr("完全访问权限", "Full access")
    val turnOnFullAccess: String get() = tr("开启完全访问权限？", "Turn on Full access?")
    val fullAccessDescription: String get() = tr(
        "Codex 将能够在无需你许可的情况下运行命令、使用互联网，并在这台电脑任意位置创建和编辑文件。",
        "Codex will be able to run commands, use the internet, and create and edit files anywhere on this computer without your permission.",
    )
    val filesFolders: String get() = tr("文件与文件夹", "Files and folders")
    val filesFoldersDesc: String get() = tr("在这台电脑任意位置读取、创建、修改、上传或删除文件", "Read, create, modify, upload, or delete files anywhere on this computer")
    val terminalCommands: String get() = tr("终端命令", "Terminal commands")
    val terminalCommandsDesc: String get() = tr("运行命令、安装软件并更改系统设置", "Run commands, install software, and change system settings")
    val internetApps: String get() = tr("互联网与已连接应用", "Internet and connected apps")
    val internetAppsDesc: String get() = tr("访问网站、发送数据并使用已启用的插件", "Access websites, send data, and use enabled plugins")
    val confirm: String get() = tr("确认", "Confirm")
    val backToApp: String get() = tr("返回应用", "Back to app")
    val searchSettings: String get() = tr("搜索设置", "Search settings")
    val noMatchingSettings: String get() = tr("没有匹配的设置", "No matching settings")
    val general: String get() = tr("通用", "General")
    val appearance: String get() = tr("外观", "Appearance")
    val configuration: String get() = tr("配置", "Configuration")
    val account: String get() = tr("账号", "Account")
    val username: String get() = tr("用户名", "Username")
    val avatar: String get() = tr("头像", "Avatar")
    val plan: String get() = tr("方案", "Plan")
    val endpoint: String get() = tr("端点", "Endpoint")
    val refreshAccount: String get() = tr("刷新账户", "Refresh account")
    val sessionStorage: String get() = tr("会话存储", "Session storage")
    val location: String get() = tr("位置", "Location")
    val session: String get() = tr("会话", "Session")
    val send: String get() = tr("发送", "Send")
    val newline: String get() = tr("换行", "New line")
    val stop: String get() = tr("停止", "Stop")
    val panels: String get() = tr("面板", "Panels")
    val toggleSidebar: String get() = tr("切换侧栏", "Toggle sidebar")
    val toggleTerminal: String get() = tr("切换终端", "Toggle terminal")
    val permissionSection: String get() = tr("权限", "Permissions")
    val showFullAccess: String get() = tr("在 Composer 中显示完全访问", "Show Full access in the composer")
    val showAutoReview: String get() = tr("在 Composer 中显示“代我审批”", "Show Approve for me in the composer")
    val currentPermission: String get() = tr("当前审批模式", "Current approval mode")
    val currentProject: String get() = tr("当前项目", "Current project")
    val notifications: String get() = tr("通知", "Notifications")
    val taskNotifications: String get() = tr("任务通知", "Task notifications")
    val notifyOnComplete: String get() = tr("任务完成时发送系统通知", "Notify when a task completes")
    val language: String get() = tr("语言", "Language")
    val interfaceLanguage: String get() = tr("界面语言", "Interface language")
    val followSystem: String get() = tr("跟随系统", "System default")
    val simplifiedChinese: String get() = tr("简体中文", "Simplified Chinese")
    val englishLabel: String get() = "English"
    val theme: String get() = tr("主题", "Theme")
    val system: String get() = tr("跟随系统", "System")
    val uiScale: String get() = tr("界面缩放", "Interface scale")
    val default: String get() = tr("默认", "Default")
    val webSearch: String get() = tr("Web 搜索", "Web search")
    val automatic: String get() = tr("自动", "Automatic")

    fun permissionLabel(id: String): String = when (id) {
        "guardian-approvals" -> approveForMe
        "full-access" -> fullAccess
        else -> requestApproval
    }

    fun permissionDescription(id: String): String = when (id) {
        "guardian-approvals" -> tr(
            "仅在检测到可能不安全的操作时请求许可",
            "Only ask when an action appears potentially unsafe",
        )
        "full-access" -> tr(
            "所有文件、命令与网络操作完全放行",
            "Allow all file, command and network operations",
        )
        else -> tr(
            "编辑工作区外的文件或使用互联网前始终请求许可",
            "Always ask before editing outside the workspace or using the network",
        )
    }

    fun reasoningLabel(value: String): String = when (value.lowercase()) {
        "none" -> tr("无", "None")
        "minimal" -> tr("最低", "Minimal")
        "low" -> tr("低", "Low")
        "medium" -> tr("中", "Medium")
        "high" -> tr("高", "High")
        "xhigh" -> tr("极高", "Extra high")
        "max" -> tr("最大", "Max")
        "ultra" -> tr("超高", "Ultra")
        else -> value
    }

    fun settingsTitle(page: String): String = when (page) {
        "general-settings" -> general
        "appearance" -> appearance
        "agent" -> configuration
        "profile" -> profile
        "keyboard-shortcuts" -> keyboardShortcuts
        "usage" -> usage
        "notifications" -> notifications
        "plugins-settings" -> tr("插件", "Plugins")
        "skills-settings" -> tr("技能", "Skills")
        "browser-use" -> tr("浏览器", "Browser")
        "computer-use" -> tr("电脑操作", "Computer use")
        "connections" -> tr("连接", "Connections")
        "cloud-settings" -> tr("云端偏好设置", "Cloud preferences")
        "cloud-environments" -> tr("云端环境", "Cloud environments")
        "code-review" -> tr("代码审阅", "Code review")
        "git-settings" -> "Git"
        "hooks-settings" -> tr("钩子", "Hooks")
        "worktrees" -> tr("工作树", "Worktrees")
        "data-controls" -> tr("已归档的对话", "Archived chats")
        else -> settings
    }

    fun settingsGroup(title: String): String = when (title) {
        "个人" -> tr("个人", "Personal")
        "集成" -> tr("集成", "Integrations")
        "编程" -> tr("编程", "Development")
        "已归档" -> tr("已归档", "Archived")
        else -> title
    }

    val chooseTaskLocation: String get() = tr("选择新任务的工作位置。", "Choose the working location for the new task.")
    val noProject: String get() = tr("不使用项目（Tasks）", "No project (Tasks)")
    val go: String get() = tr("前往", "Go")
    val noFolderSelected: String get() = tr("尚未选择文件夹", "No folder selected")
    val useThisFolder: String get() = tr("使用此文件夹", "Use this folder")

    val enterUrlToBrowse: String get() = tr("输入网址开始浏览", "Enter a URL to browse")
    val openExternallyFailed: String get() = tr("无法用外部应用打开", "Could not open in an external app")
    val openOriginal: String get() = tr("打开原图", "Open original")
    val imageLoadError: String get() = tr("图片无法加载。", "Image could not be loaded.")
    val loading: String get() = tr("加载中…", "Loading…")
    val loaded: String get() = tr("已加载", "Loaded")
    val pageLoadFailed: String get() = tr("页面加载失败", "Page failed to load")
    val unknownError: String get() = tr("未知错误", "Unknown error")
    val unsupportedLink: String get() = tr("不支持此链接类型", "Unsupported link type")
    val invalidUrl: String get() = tr("无效网址，只支持 http/https", "Invalid URL, only http/https supported")
    val back: String get() = tr("后退", "Back")
    val forward: String get() = tr("前进", "Forward")
    val open: String get() = tr("打开", "Open")
    val refresh: String get() = tr("刷新", "Refresh")
    val externalOpen: String get() = tr("外部打开", "Open externally")
    val enterUrl: String get() = tr("输入网址", "Enter URL")

    val terminal: String get() = tr("终端", "Terminal")
    val browser: String get() = tr("浏览器", "Browser")
    val files: String get() = tr("文件", "Files")
    val terminalUnavailable: String get() = tr("终端未连接（App 无法在本机创建 PTY）。", "Terminal not connected (the app cannot create a PTY here).")
    val chooseFolder: String get() = tr("选择或切换项目文件夹。", "Choose or switch the project folder.")
    val selectFolder: String get() = tr("选择项目文件夹", "Select project folder")

    val newTab: String get() = tr("新标签页", "New tab")
    val review: String get() = tr("审查", "Review")
    val sideTasksTab: String get() = tr("侧任务", "Side tasks")
    val browserTab: String get() = tr("浏览器", "Browser")
    val terminalTab: String get() = tr("终端", "Terminal")
    val filesTab: String get() = tr("文件", "Files")
    val closeSidePanel: String get() = tr("关闭侧面板", "Close side panel")
    fun sideTaskCount(n: Int): String = tr("侧任务 ($n)", "Side tasks ($n)")
    val noChangesToReview: String get() = tr("没有可审阅的变更", "No changes to review")
    val noChangesDesc: String get() = tr("Codex 修改文件后，这里会列出每个文件的 diff。", "When Codex edits files, each file's diff shows here.")
    fun fileCount(count: Int): String = tr("$count 个文件", "$count files")
    val unified: String get() = tr("统一", "Unified")
    val split: String get() = tr("分屏", "Split")
    val wrapOn: String get() = tr("取消换行", "No wrap")
    val wrapOff: String get() = tr("自动换行", "Wrap")
    val collapseAll: String get() = tr("全部折叠", "Collapse all")
    val expandAll: String get() = tr("全部展开", "Expand all")
    val undo: String get() = tr("撤销", "Undo")
    val noChangesToReview2: String get() = tr("没有可审阅的变更。", "No changes to review.")

    val summary: String get() = tr("摘要", "Summary")
    fun summarySection(title: String): String = when (title) {
        "环境" -> tr("环境", "Environment")
        "会话" -> tr("会话", "Session")
        "电脑操作" -> tr("电脑操作", "Computer use")
        "来源" -> tr("来源", "Sources")
        "侧任务" -> tr("侧任务", "Side tasks")
        "计划任务" -> tr("计划任务", "Planned tasks")
        else -> title
    }
    val noUsage: String get() = tr("暂无用量", "No usage")
    val noComputerUse: String get() = tr("没有电脑操作活动。", "No computer-use activity.")
    val noSources: String get() = tr("没有来源。", "No sources.")
    val noSideTasks: String get() = tr("没有侧任务", "No side tasks")
    val sideTaskSuffix: String get() = tr(" 个侧任务", " side tasks")
    val noPlannedTasks: String get() = tr("当前没有计划任务。", "No planned tasks right now.")
    fun modelRow(label: String): String = tr("模型：$label", "Model: $label")
    fun effortRow(label: String): String = tr("思考强度：$label", "Effort: $label")
    fun approvalRow(label: String): String = tr("审批：$label", "Approval: $label")

    fun languageLabel(value: String): String = when (value) {
        "zh-CN" -> simplifiedChinese
        "en" -> englishLabel
        else -> followSystem
    }
}

internal fun webuiStrings(setting: String): WebuiStrings {
    val english = when (setting) {
        "en" -> true
        "zh-CN" -> false
        else -> !Locale.getDefault().language.startsWith("zh")
    }
    return WebuiStrings(english)
}

internal val LocalWebuiStrings = staticCompositionLocalOf { webuiStrings("zh-CN") }
