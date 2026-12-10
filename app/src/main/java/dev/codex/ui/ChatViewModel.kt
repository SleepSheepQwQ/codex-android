package dev.codex.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.codex.ui.codex.CodexClient
import dev.codex.ui.codex.CodexEvent
import dev.codex.ui.codex.RequestId
import dev.codex.ui.ui.webui.FileSearchItem
import dev.codex.ui.ui.webui.webuiStrings
import dev.codex.ui.codex.int
import dev.codex.ui.codex.obj
import dev.codex.ui.codex.str
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File

data class ModelInfo(
    val id: String,
    val label: String,
    val efforts: List<String>,
    val defaultEffort: String?,
    /** 按模型 id 前缀推断 provider（model/list 不返回 provider）。 */
    val provider: String = inferProvider(id),
)

private fun inferProvider(modelId: String): String = when {
    modelId.startsWith("kimi") -> "kimi"
    modelId.startsWith("deepseek") -> "deepseek"
    else -> "tianyi"
}

/** 一条历史会话（来自 thread/list）。 */
data class ThreadInfo(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val model: String?,
    val cwd: String? = null,
)

/**
 * 子任务卡片，对应 codex-webui 的 state.sideTasks：
 *   collabAgentToolCall → receiverThreadIds[] + prompt/model/agentsStates[tid].status
 *   subAgentActivity    → agentThreadId + agentPath + status
 * 点开就是 openThread(子线程 id)。
 */
data class SideTask(
    val threadId: String,
    val title: String,
    val subtitle: String,
    val status: String,
)

/**
 * 权限档位，照 codex-webui 的 permissionModes（app.js）：
 *   default            approvalPolicy=on-request, approvalsReviewer=user,        sandbox=workspace-write
 *   guardian-approvals approvalPolicy=on-request, approvalsReviewer=auto_review,  sandbox=workspace-write
 *   full-access        approvalPolicy=never,      approvalsReviewer=user,        sandbox=danger-full-access
 */
data class PermissionMode(
    val id: String,
    val label: String,
    val description: String,
    val approvalPolicy: String,
    val approvalsReviewer: String,
    val sandbox: String,
)

val PermissionModes = listOf(
    PermissionMode(
        id = "default",
        label = "Ask for approval",
        description = "编辑文件或联网前先询问",
        approvalPolicy = "on-request",
        approvalsReviewer = "user",
        sandbox = "workspace-write",
    ),
    PermissionMode(
        id = "guardian-approvals",
        label = "Approve for me",
        description = "只对可能不安全的操作询问",
        approvalPolicy = "on-request",
        approvalsReviewer = "auto_review",
        sandbox = "workspace-write",
    ),
    PermissionMode(
        id = "full-access",
        label = "Full access",
        description = "所有文件、命令与网络操作完全放行",
        approvalPolicy = "never",
        approvalsReviewer = "user",
        sandbox = "danger-full-access",
    ),
)

sealed interface Block {
    val key: String

    data class User(override val key: String, val text: String) : Block
    data class Agent(
        override val key: String,
        val text: String,
        val streaming: Boolean = false,
        val commentary: Boolean = false,
    ) : Block
    data class Think(
        override val key: String,
        val summary: List<String> = emptyList(),
        val content: List<String> = emptyList(),
        val streaming: Boolean = false,
    ) : Block {
        val text: String
            get() = summary.filter { it.isNotBlank() }.joinToString("\n")
                .ifBlank { content.filter { it.isNotBlank() }.joinToString("\n") }
    }
    data class Tool(
        override val key: String,
        val title: String,
        val detail: String,
        val status: String,
        val output: String?,
    ) : Block
    data class Media(
        override val key: String,
        val source: String,
        val title: String,
        val detail: String,
        val status: String,
        val error: String?,
    ) : Block

    data class Ask(
        override val key: String,
        val requestId: RequestId,
        val method: String,
        val params: JsonObject,
        val done: Boolean = false,
    ) : Block
}

data class UiState(
    val connected: Boolean = false,
    val status: String = "连接中…",
    val models: List<ModelInfo> = emptyList(),
    val model: String? = null,
    val modelLabel: String = "model",
    val efforts: List<String> = emptyList(),
    val effort: String? = null,
    val effortLabel: String = "",
    val input: String = "",
    val threadId: String? = null,
    val turnId: String? = null,
    val blocks: List<Block> = emptyList(),
    val error: String? = null,
    val usage: String? = null,
    val usagePercent: Float? = null,
    val threads: List<ThreadInfo> = emptyList(),
    val loadingThread: String? = null,
    val permission: String = "default",
    val cwd: String? = null,
    val projectless: Boolean = false,
    val sideTasks: List<SideTask> = emptyList(),
) {
    val busy: Boolean get() = turnId != null
}

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val client = CodexClient("ws://127.0.0.1:8765")
    private val sendMutex = Mutex()
    private val preferences = application.getSharedPreferences(
        "codex_ui_state",
        Context.MODE_PRIVATE,
    )
    private val initialPermission = preferences
        .getString("permission_mode", "default")
        ?.takeIf { saved -> PermissionModes.any { it.id == saved } }
        ?: "default"
    private val initialModel = preferences.getString("model_id", null)
    private val initialEffort = preferences.getString("effort", null)
    private val initialProjectless = preferences.getBoolean("projectless", false)
    private val initialCwd = preferences.getString("project_cwd", null)
    private val _state = MutableStateFlow(
        UiState(
            permission = initialPermission,
            model = initialModel,
            modelLabel = initialModel ?: "model",
            effort = initialEffort,
            cwd = if (initialProjectless) null else initialCwd,
            projectless = initialProjectless,
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var localSeq = 0
    private var booted = false
    private var openThreadGeneration = 0
    private var loadedThreadId: String? = null
    private var threadListSyncJob: Job? = null
    private val completedTurnIds = LinkedHashSet<String>()
    private var activeSyncGeneration = 0
    private var activeSyncJob: Job? = null
    private var activeSyncSignature = ""

    init {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            client.events.collect { event -> onEvent(event) }
        }
        client.connect(viewModelScope)
        viewModelScope.launch {
            // 先给 socket 一点时间；若失败，Link("open") 会再触发一次 boot
            kotlinx.coroutines.delay(400)
            if (!booted) {
                booted = true
                boot()
            }
        }
    }

    private fun update(block: (UiState) -> UiState) {
        _state.value = block(_state.value)
    }

    private suspend fun boot() {
        try {
            client.call(
                "initialize",
                // 与 server.ts 的 initialize 完全一致：experimentalApi 必须为 true
                buildJsonObject {
                    put("clientInfo", buildJsonObject {
                        put("name", "codex-android")
                        put("title", "Codex")
                        put("version", "0.1.0")
                    })
                    put("capabilities", buildJsonObject { put("experimentalApi", true) })
                }
            )
            // server.ts: initialize 之后必须发 initialized 通知（无 id，不等回复）
            if (!client.notify("initialized")) {
                throw IllegalStateException("initialized 通知发送失败")
            }
            val list = client.call("model/list")
            val models = parseModels(list)
            val chosen = models.firstOrNull { it.id == _state.value.model } ?: models.firstOrNull()
            val chosenEfforts = chosen?.efforts ?: emptyList()
            val chosenEffort = _state.value.effort
                ?.takeIf { it in chosenEfforts }
                ?: chosen?.defaultEffort
                ?: chosenEfforts.firstOrNull()
            update {
                it.copy(
                    models = models,
                    model = chosen?.id,
                    modelLabel = chosen?.label ?: "model",
                    efforts = chosenEfforts,
                    effort = chosenEffort,
                    effortLabel = effortLabelFor(chosenEffort),
                    status = "空闲",
                )
            }
            chosen?.id?.let { preferences.edit().putString("model_id", it).apply() }
            chosenEffort?.let { preferences.edit().putString("effort", it).apply() }
        } catch (e: Exception) {
            booted = false
            update { it.copy(error = "初始化失败：${e.message}") }
        }
        runCatching {
            val recoveryGeneration = openThreadGeneration
            refreshThreads()
            if (recoveryGeneration != openThreadGeneration) return@runCatching
            val listedThreads = _state.value.threads
            val persistedThreadId = preferences.getString("active_thread_id", null)
            val currentThreadId = _state.value.threadId
                ?: persistedThreadId?.takeIf { saved -> listedThreads.any { it.id == saved } }
            if (currentThreadId != null) {
                clearPendingDeltas()
                resetActiveThreadSync()
                update {
                    it.copy(
                        threadId = currentThreadId,
                        turnId = null,
                        blocks = emptyList(),
                        loadingThread = currentThreadId,
                        status = "加载中…",
                    )
                }
                val resumed = client.call("thread/resume", recentResumeParams(currentThreadId), 25000)
                if (recoveryGeneration != openThreadGeneration) return@runCatching
                val resumedThread = resumed.obj("thread")
                val resumedCwd = resumedThread?.str("cwd")
                    ?: resumed.str("cwd")
                    ?: (resumedThread?.get("environments") as? JsonArray)
                        ?.firstOrNull()
                        ?.let { it as? JsonObject }
                        ?.str("cwd")
                update {
                    it.copy(
                        cwd = resumedCwd ?: it.cwd,
                        projectless = resumedCwd == null,
                        status = "空闲",
                    )
                }
                runCatching { syncThreadSettings(currentThreadId) }
                val page = resumed.obj("initialTurnsPage")
                val turns = page?.get("data") as? JsonArray
                turns?.let { addTurns(it, newestFirst = true) }
                applyTurnRuntime(turns?.firstOrNull() as? JsonObject)
                update { it.copy(loadingThread = null) }
                preferences.edit().putString("active_thread_id", currentThreadId).apply()
                loadedThreadId = currentThreadId
                startActiveThreadSync(currentThreadId)
            } else {
                preferences.edit().remove("active_thread_id").apply()
                // WebUI 在没有记住的活动线程时停留在新任务页，不自动打开最近线程。
            }
        }.onFailure { e ->
            update {
                it.copy(
                    loadingThread = null,
                    error = "恢复会话失败：${e.message}",
                )
            }
        }
        startThreadListPolling()
    }

    private fun parseModels(result: JsonObject): List<ModelInfo> {
        val data = result["data"] as? JsonArray ?: return emptyList()
        return data.mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val id = o.str("id") ?: o.str("model") ?: return@mapNotNull null
            val efforts = (o["supportedReasoningEfforts"] as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.mapNotNull { it.str("reasoningEffort") }
                ?: emptyList()
            ModelInfo(
                id = id,
                label = o.str("displayName") ?: id,
                efforts = efforts,
                defaultEffort = o.str("defaultReasoningEffort"),
            )
        }
    }

    private fun onEvent(event: CodexEvent) {
        when (event) {
            is CodexEvent.Link -> {
                update {
                    when (event.state) {
                        "open" -> it.copy(connected = true, status = "初始化中…")
                        "down", "closed" -> {
                            booted = false
                            it.copy(connected = false, status = "连接断开，重连中…")
                        }
                        else -> {
                            booted = false
                            it.copy(connected = false, status = "已断开")
                        }
                    }
                }
                // 重连成功时如果上次 boot 失败（后端起得比 App 晚），补一次握手
                if (event.state == "open" && !booted) {
                    booted = true
                    viewModelScope.launch { boot() }
                }
            }

            is CodexEvent.Note -> onNote(event.method, event.params)

            is CodexEvent.Ask -> {
                val block = Block.Ask(
                    key = "ask-${event.id}",
                    requestId = event.id,
                    method = event.method,
                    params = event.params,
                )
                // Full access is an app-wide invariant. Respond before filtering
                // by thread so background and loaded conversations never block.
                if (_state.value.permission == "full-access" &&
                    event.method in SupportedApprovalMethods &&
                    autoAccept(block)
                ) {
                    return
                }
                if (event.method !in SupportedApprovalMethods) {
                    client.respondError(
                        event.id,
                        buildJsonObject {
                            put("code", -32601)
                            put("message", "Unsupported request")
                        },
                    )
                    return
                }
                if (!eventMatchesActiveThread(event.params)) return
                update { it.copy(blocks = it.blocks + block) }
            }
        }
    }

    private fun autoAccept(block: Block.Ask): Boolean {
        val decision = if (block.method == "mcpServer/elicitation/request") "accept" else "acceptForSession"
        return client.respond(block.requestId, approvalResult(block, decision))
    }

    private fun onNote(method: String, params: JsonObject) {
        when (method) {
            "thread/started" -> {
                val thread = params.obj("thread") ?: return
                val id = thread.str("id") ?: return
                val title = thread.str("name")
                    ?.takeIf { it.isNotBlank() }
                    ?: thread.str("preview")?.takeIf { it.isNotBlank() }
                    ?: "(空会话)"
                update { state ->
                    if (state.threads.any { it.id == id }) {
                        state
                    } else {
                        state.copy(
                            threads = listOf(
                                ThreadInfo(
                                    id = id,
                                    title = title.replace('\n', ' ').trim().take(90),
                                    updatedAt = thread.str("updatedAt")?.toLongOrNull() ?: 0L,
                                    model = thread.str("model"),
                                    cwd = thread.str("cwd"),
                                )
                            ) + state.threads
                        )
                    }
                }
                return
            }

            "thread/name/updated" -> {
                val id = params.str("threadId") ?: return
                val name = params.str("name") ?: return
                update { state ->
                    state.copy(
                        threads = state.threads.map { thread ->
                            if (thread.id == id) thread.copy(title = name) else thread
                        }
                    )
                }
                return
            }
        }

        if (!eventMatchesActiveThread(params)) return
        when (method) {
            "turn/started" -> {
                val id = params.obj("turn")?.str("id")
                if (id != null && id !in completedTurnIds) {
                    update { it.copy(turnId = id, status = "思考中…") }
                }
                _state.value.threadId?.let(::startActiveThreadSync)
            }

            "turn/completed" -> {
                flushDeltas()
                val turn = params.obj("turn")
                val completedTurnId = turn?.str("id")
                val items = turn?.get("items") as? JsonArray
                items?.forEach { element ->
                    val item = element as? JsonObject ?: return@forEach
                    addItem(item, completed = true)
                }
                if (completedTurnId != null) {
                    completedTurnIds += completedTurnId
                    if (completedTurnIds.size > 100) {
                        completedTurnIds.remove(completedTurnIds.first())
                    }
                }
                update { state ->
                    if (state.turnId != null && completedTurnId != null && state.turnId != completedTurnId) {
                        state
                    } else {
                        state.copy(
                            turnId = null,
                            status = "空闲",
                            blocks = state.blocks.map { block ->
                                when (block) {
                                    // turn 结束即所有工具结束：服务端未显式发完成事件时收尾，避免永久转圈
                                    is Block.Tool -> if (block.status == "running") block.copy(status = "completed") else block
                                    is Block.Think -> block.copy(streaming = false)
                                    else -> block
                                }
                            },
                        )
                    }
                }
                viewModelScope.launch { runCatching { refreshThreads() } }
            }

            "thread/tokenUsage/updated" -> {
                val total = params.obj("tokenUsage")?.obj("total")
                val tokens = total?.int("totalTokens")
                val usageObj = params.obj("tokenUsage")
                val window = usageObj?.int("modelContextWindow")
                val lastTokens = usageObj?.obj("last")?.int("totalTokens")
                val percent = if (window != null && window > 0 && lastTokens != null) {
                    (lastTokens.toFloat() / window.toFloat()).coerceIn(0f, 1f)
                } else null
                if (tokens != null) {
                    val cached = total.int("cachedInputTokens") ?: 0
                    val out = total.int("outputTokens") ?: 0
                    update {
                        it.copy(
                            usage = "总 $tokens tokens · 缓存 $cached · 输出 $out",
                            usagePercent = percent,
                        )
                    }
                }
            }

            "item/started" -> {
                val item = params.obj("item") ?: return
                addItem(item)
            }

            "item/completed" -> {
                val item = params.obj("item") ?: return
                addItem(item, completed = true)
            }

            "item/agentMessage/delta" -> {
                val id = params.str("itemId") ?: return
                val delta = params.str("delta") ?: return
                queueDelta(id, delta)
            }

            "item/reasoning/textDelta" -> {
                val id = params.str("itemId") ?: return
                val delta = params.str("delta") ?: return
                queueReasoningDelta(id, ReasoningField.Content, params.int("contentIndex") ?: 0, delta)
            }

            "item/reasoning/summaryPartAdded" -> {
                val id = params.str("itemId") ?: return
                ensureReasoningItem(id)
            }

            "item/reasoning/summaryTextDelta" -> {
                val id = params.str("itemId") ?: return
                val delta = params.str("delta") ?: return
                queueReasoningDelta(id, ReasoningField.Summary, params.int("summaryIndex") ?: 0, delta)
            }

            "item/commandExecution/outputDelta",
            "item/fileChange/outputDelta" -> {
                val id = params.str("itemId") ?: return
                appendToolOutput(id, params.str("delta") ?: return)
            }

            "item/fileChange/patchUpdated" -> {
                val id = params.str("itemId") ?: return
                val changes = params["changes"] as? JsonArray ?: return
                val paths = changes
                    .mapNotNull { (it as? JsonObject)?.str("path") }
                    .joinToString(", ")
                val patch = changesPatch(changes)
                mutate(id) { block ->
                    if (block is Block.Tool) {
                        block.copy(
                            detail = paths.ifBlank { block.detail },
                            output = patch.ifBlank { block.output },
                        )
                    } else {
                        block
                    }
                }
            }

            "turn/diff/updated" -> {
                val turnId = params.str("turnId") ?: return
                val diff = params.str("diff")?.takeIf { it.isNotBlank() } ?: return
                val key = "turn-diff-$turnId"
                val block = Block.Tool(
                    key = key,
                    title = "本轮变更",
                    detail = diffPaths(diff),
                    status = "completed",
                    output = diff,
                )
                if (_state.value.blocks.any { it.key == key }) {
                    mutate(key) { current ->
                        if (current is Block.Tool) {
                            current.copy(detail = block.detail, output = diff)
                        } else {
                            current
                        }
                    }
                } else {
                    update { it.copy(blocks = it.blocks + block) }
                }
            }

            "thread/status/changed" -> {
                update {
                    it.copy(status = params.obj("status")?.str("type") ?: params.str("status") ?: it.status)
                }
            }

            "error" -> {
                val message = params.obj("error")?.str("message")
                    ?: params.str("message")
                    ?: "Codex 错误"
                update { it.copy(error = message) }
            }
        }
    }

    private fun appendToolOutput(itemId: String, delta: String) {
        if (delta.isEmpty()) return
        mutate(itemId) { block ->
            if (block is Block.Tool) {
                block.copy(output = block.output.orEmpty() + delta, status = "running")
            } else {
                block
            }
        }
    }

    private fun changesPatch(changes: JsonArray): String =
        changes.mapNotNull { element ->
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

    private fun diffPaths(diff: String): String =
        diff.lineSequence()
            .mapNotNull { line ->
                when {
                    line.startsWith("+++ ") -> line.removePrefix("+++ ").removePrefix("b/")
                    line.startsWith("diff --git ") -> line.substringAfterLast(" b/")
                    else -> null
                }?.substringBefore('\t')?.takeIf { it.isNotBlank() && it != "/dev/null" }
            }
            .distinct()
            .joinToString(", ")

    /**
     * app-server 会同时推送其他后台线程和 side task 的通知。
     * 只有当前 conversation 的 threadId 才能更新可见消息、turn 和 token usage。
     */
    private fun eventMatchesActiveThread(params: JsonObject): Boolean {
        val eventThreadId = params.str("threadId")
            ?: params.obj("thread")?.str("id")
            ?: return true
        // On the new-task screen there is no conversation that can own a
        // thread-scoped event. Letting these through causes background work to
        // appear in the fresh composer before the user has opened a task.
        val activeThreadId = _state.value.threadId ?: return false
        return eventThreadId == activeThreadId
    }

    private fun addTurns(turns: JsonArray, newestFirst: Boolean) {
        val parsed = turns.mapNotNull { it as? JsonObject }
        val chronological = if (newestFirst) parsed.asReversed() else parsed
        chronological.forEach(::addTurnItems)
    }

    private fun addTurnItems(turn: JsonObject) {
        val inProgress = turn.str("status") == "inProgress"
        (turn["items"] as? JsonArray)?.forEach { element ->
            val item = element as? JsonObject ?: return@forEach
            addItem(item, completed = !inProgress)
        }
    }

    private fun applyTurnRuntime(turn: JsonObject?) {
        if (turn == null) return
        val id = turn.str("id") ?: return
        if (turn.str("status") == "inProgress") {
            update { it.copy(turnId = id, status = "思考中…") }
        } else {
            update { state ->
                if (state.turnId == null || state.turnId == id) {
                    state.copy(
                        turnId = null,
                        status = "空闲",
                        blocks = state.blocks.map { block ->
                            if (block is Block.Think) block.copy(streaming = false) else block
                        },
                    )
                } else {
                    state
                }
            }
        }
    }

    private suspend fun latestTurn(threadId: String): JsonObject? {
        val live = runCatching {
            client.call(
                "host/thread/live",
                buildJsonObject { put("threadId", threadId) },
                5000,
            )
        }.getOrNull()
        val liveActive = (live?.get("active") as? JsonPrimitive)?.content == "true"
        if (liveActive) live?.obj("turn")?.let { return it }

        val page = runCatching {
            client.call(
                "thread/turns/list",
                buildJsonObject {
                    put("threadId", threadId)
                    put("limit", 1)
                    put("sortDirection", "desc")
                    put("itemsView", "full")
                },
                15000,
            )
        }.getOrNull() ?: return null
        return (page["data"] as? JsonArray)?.firstOrNull() as? JsonObject
    }

    private suspend fun syncActiveThreadOnce(threadId: String, generation: Int): Boolean {
        val turn = latestTurn(threadId) ?: return false
        if (generation != activeSyncGeneration || _state.value.threadId != threadId) return false

        val signature = turn.toString()
        if (signature != activeSyncSignature) {
            flushDeltas()
            activeSyncSignature = signature
            addTurnItems(turn)
        }
        applyTurnRuntime(turn)
        return turn.str("status") == "inProgress"
    }

    private fun startActiveThreadSync(threadId: String) {
        val generation = ++activeSyncGeneration
        activeSyncJob?.cancel()
        activeSyncSignature = ""
        activeSyncJob = viewModelScope.launch {
            while (isActive) {
                if (generation != activeSyncGeneration || _state.value.threadId != threadId) {
                    return@launch
                }
                val running = runCatching {
                    syncActiveThreadOnce(threadId, generation)
                }.getOrDefault(false)
                delay(if (running) 800L else 2400L)
            }
        }
    }

    private fun resetActiveThreadSync() {
        activeSyncGeneration++
        activeSyncJob?.cancel()
        activeSyncJob = null
        activeSyncSignature = ""
    }

    // ---- 流式节流 ----------------------------------------------------------
    // codex 每生成一个 token 就发一条 delta。逐条写进 StateFlow 会让 LazyColumn
    // 每 token 重组一次（手机上肉眼可见地掉帧），所以这里按 60ms 合并成一批。
    private val deltaBuffer = LinkedHashMap<String, StringBuilder>()
    private enum class ReasoningField { Summary, Content }
    private data class ReasoningDeltaKey(
        val itemId: String,
        val field: ReasoningField,
        val index: Int,
    )
    private val reasoningDeltaBuffer = LinkedHashMap<ReasoningDeltaKey, StringBuilder>()
    private var deltaFlushJob: kotlinx.coroutines.Job? = null

    private fun queueDelta(itemId: String, delta: String) {
        deltaBuffer.getOrPut(itemId) { StringBuilder() }.append(delta)
        scheduleDeltaFlush()
    }

    private fun queueReasoningDelta(itemId: String, field: ReasoningField, index: Int, delta: String) {
        ensureReasoningItem(itemId)
        reasoningDeltaBuffer.getOrPut(ReasoningDeltaKey(itemId, field, index)) { StringBuilder() }.append(delta)
        scheduleDeltaFlush()
    }

    private fun ensureReasoningItem(itemId: String) {
        if (_state.value.blocks.none { it.key == itemId }) {
            update {
                it.copy(blocks = it.blocks + Block.Think(key = itemId, streaming = true))
            }
        }
    }

    private fun scheduleDeltaFlush() {
        if (deltaFlushJob == null) {
            deltaFlushJob = viewModelScope.launch {
                kotlinx.coroutines.delay(60)
                flushDeltas()
                deltaFlushJob = null
            }
        }
    }

    private fun flushDeltas() {
        if (deltaBuffer.isEmpty() && reasoningDeltaBuffer.isEmpty()) return
        val snapshot = deltaBuffer.mapValues { it.value.toString() }
        val reasoningSnapshot = reasoningDeltaBuffer.entries.groupBy(
            keySelector = { it.key.itemId },
            valueTransform = { it.key to it.value.toString() },
        )
        deltaBuffer.clear()
        reasoningDeltaBuffer.clear()

        val blocks = _state.value.blocks
        val next = blocks.toMutableList()
        var changed = false
        for (i in next.indices) {
            when (val b = next[i]) {
                is Block.Agent -> {
                    val add = snapshot[b.key] ?: continue
                    next[i] = b.copy(text = b.text + add, streaming = true)
                    changed = true
                }
                is Block.Think -> {
                    val updates = reasoningSnapshot[b.key] ?: continue
                    val summary = b.summary.toMutableList()
                    val content = b.content.toMutableList()
                    for ((key, add) in updates) {
                        val target = if (key.field == ReasoningField.Summary) summary else content
                        while (target.size <= key.index) target += ""
                        target[key.index] = target[key.index] + add
                    }
                    next[i] = b.copy(summary = summary, content = content, streaming = true)
                    changed = true
                }
                else -> {}
            }
        }
        if (changed) update { it.copy(blocks = next) }
    }

    private fun clearPendingDeltas() {
        deltaFlushJob?.cancel()
        deltaFlushJob = null
        deltaBuffer.clear()
        reasoningDeltaBuffer.clear()
    }

    private fun mutate(key: String, transform: (Block) -> Block) {
        val blocks = _state.value.blocks
        val index = blocks.indexOfFirst { it.key == key }
        if (index < 0) return
        val next = blocks.toMutableList()
        next[index] = transform(next[index])
        update { it.copy(blocks = next) }
    }

    private fun addItem(item: JsonObject, completed: Boolean = false) {
        val id = item.str("id") ?: return
        // 完成帧携带完整文本，会覆盖已累积的内容；此时必须丢弃尚未 flush 的 delta，
        // 否则同一段尾巴会被追加第二次（截图上"…TASK-2.7.8.md 吗？"出现两遍）。
        if (completed) {
            deltaBuffer.remove(id)
            reasoningDeltaBuffer.keys
                .filter { it.itemId == id }
                .forEach { reasoningDeltaBuffer.remove(it) }
        }
        val type = item.str("type") ?: return
        val existing = _state.value.blocks.firstOrNull { it.key == id }

        when (type) {
            "userMessage" -> {
                if (existing != null) return
                val text = contentText(item)
                // 服务端回显的 userMessage 与本地乐观气泡是同一条：复用本地块，换成服务端 id。
                val localIndex = _state.value.blocks.indexOfFirst {
                    it is Block.User && it.key.startsWith("local-") && it.text.trim() == text.trim()
                }
                if (localIndex >= 0) {
                    val next = _state.value.blocks.toMutableList()
                    next[localIndex] = Block.User(id, text)
                    update { it.copy(blocks = next) }
                    return
                }
                update { it.copy(blocks = it.blocks + Block.User(id, text)) }
            }

            "reasoning" -> {
                val summary = reasoningParts(item["summary"])
                val content = reasoningParts(item["content"])
                if (existing is Block.Think) {
                    if (completed || summary.isNotEmpty() || content.isNotEmpty()) {
                        mutate(id) {
                            (it as Block.Think).copy(
                                summary = summary.ifEmpty { it.summary },
                                content = content.ifEmpty { it.content },
                                streaming = !completed,
                            )
                        }
                    }
                } else if (existing == null) {
                    update {
                        it.copy(
                            blocks = it.blocks + Block.Think(
                                key = id,
                                summary = summary,
                                content = content,
                                streaming = !completed,
                            )
                        )
                    }
                }
            }

            "agentMessage" -> {
                val text = item.str("text") ?: ""
                val commentary = item.str("phase") == "commentary"
                if (existing is Block.Agent) {
                    mutate(id) {
                        (it as Block.Agent).copy(
                            text = text.ifBlank { it.text },
                            streaming = !completed,
                            commentary = commentary,
                        )
                    }
                } else if (existing == null) {
                    update {
                        it.copy(
                            blocks = it.blocks + Block.Agent(
                                key = id,
                                text = text,
                                streaming = !completed,
                                commentary = commentary,
                            )
                        )
                    }
                }
            }

            "collabAgentToolCall" -> {
                val prompt = item.str("prompt") ?: ""
                val model = item.str("model") ?: ""
                val states = item["agentsStates"] as? JsonObject
                (item["receiverThreadIds"] as? JsonArray)?.forEach { idElement ->
                    val tid = (idElement as? JsonPrimitive)?.content ?: return@forEach
                    val state = states?.obj(tid)
                    upsertSideTask(
                        SideTask(
                            threadId = tid,
                            title = model.ifBlank { "侧任务" },
                            subtitle = (state?.str("message") ?: prompt).take(120),
                            status = state?.str("status") ?: "running",
                        )
                    )
                }
            }

            "subAgentActivity" -> {
                val tid = item.str("agentThreadId") ?: return
                upsertSideTask(
                    SideTask(
                        threadId = tid,
                        title = item.str("agentPath")?.takeIf { it.isNotBlank() } ?: "子代理",
                        subtitle = item.str("message") ?: "",
                        status = item.str("status") ?: "running",
                    )
                )
            }

            "imageView" -> {
                val path = item.str("path") ?: return
                val localPath = localImagePath(path)
                val cachedSource = (existing as? Block.Media)
                    ?.source
                    ?.takeIf { it.startsWith("data:", ignoreCase = true) }
                val media = Block.Media(
                    key = id,
                    source = cachedSource ?: if (localPath == null) path else "",
                    title = "查看图片",
                    detail = path,
                    status = "completed",
                    error = null,
                )
                if (existing is Block.Media) {
                    mutate(id) { media }
                } else {
                    update { it.copy(blocks = it.blocks + media) }
                }
                if (localPath != null && cachedSource == null) hydrateLocalImage(id, localPath)
            }

            "imageGeneration" -> {
                val failure = item.obj("failure")
                val status = when {
                    failure != null -> "failed"
                    else -> item.str("status") ?: if (completed) "completed" else "running"
                }
                val fileId = item.str("fileId")?.takeIf { it.isNotBlank() }
                val savedPath = item.str("savedPath")?.takeIf { it.isNotBlank() }
                val source = savedPath
                    ?: item.str("path")?.takeIf { it.isNotBlank() }
                    ?: if (fileId == null) imageResultSource(item.str("result")) else null
                val localPath = source?.let(::localImagePath)
                val cachedSource = (existing as? Block.Media)
                    ?.source
                    ?.takeIf { it.startsWith("data:", ignoreCase = true) }
                val error = when {
                    failure != null -> imageGenerationFailure(failure)
                    status.lowercase() in setOf("failed", "errored") ->
                        "图片生成失败"
                    status.lowercase() == "completed" && source.isNullOrBlank() ->
                        if (fileId != null) {
                            "图片已保存为附件，但当前连接无法读取 fileId"
                        } else {
                            "图片生成完成，但没有返回可显示的文件"
                        }
                    else -> null
                }
                val media = Block.Media(
                    key = id,
                    source = cachedSource ?: if (localPath == null) source.orEmpty() else "",
                    title = if (error == null) "生成图片" else "图片生成失败",
                    detail = item.str("revisedPrompt").orEmpty(),
                    status = status,
                    error = error,
                )
                if (existing is Block.Media) {
                    mutate(id) { media }
                } else {
                    update { it.copy(blocks = it.blocks + media) }
                }
                if (localPath != null && cachedSource == null) hydrateLocalImage(id, localPath)
                (item["inputImages"] as? JsonArray)?.forEachIndexed { index, element ->
                    val input = element as? JsonObject ?: return@forEachIndexed
                    val path = input.str("path") ?: return@forEachIndexed
                    val key = "$id-input-$index"
                    val localInputPath = localImagePath(path)
                    val cachedInput = _state.value.blocks
                        .firstOrNull { it.key == key }
                        ?.let { it as? Block.Media }
                        ?.source
                        ?.takeIf { it.startsWith("data:", ignoreCase = true) }
                    val inputMedia = Block.Media(
                        key = key,
                        source = cachedInput ?: if (localInputPath == null) path else "",
                        title = "参考图片",
                        detail = path,
                        status = "completed",
                        error = null,
                    )
                    if (_state.value.blocks.any { it.key == key }) {
                        mutate(key) { inputMedia }
                    } else {
                        update { it.copy(blocks = it.blocks + inputMedia) }
                    }
                    if (localInputPath != null && cachedInput == null) {
                        hydrateLocalImage(key, localInputPath)
                    }
                }
            }

            else -> {
                val title = toolTitle(type, item)
                if (title == null) return
                val detail = toolDetail(type, item)
                val status = item.str("status") ?: if (completed) "completed" else "running"
                val output = item.str("aggregatedOutput")
                    ?: item.str("output")
                    ?: item.str("stdout")
                    ?: if (type == "fileChange") {
                        (item["changes"] as? JsonArray)?.let(::changesPatch)
                    } else {
                        null
                    }
                if (existing is Block.Tool) {
                    mutate(id) {
                        (it as Block.Tool).copy(
                            status = status,
                            detail = detail.ifBlank { it.detail },
                            output = output ?: it.output,
                        )
                    }
                } else {
                    update {
                        it.copy(
                            blocks = it.blocks + Block.Tool(
                                key = id,
                                title = title,
                                detail = detail,
                                status = status,
                                output = output,
                            )
                        )
                    }
                }
            }
        }
    }

    private fun reasoningParts(element: JsonElement?): List<String> = when (element) {
        is JsonArray -> element.map(::reasoningPartText)
        is JsonObject -> listOf(reasoningPartText(element))
        is JsonPrimitive -> listOf(element.content)
        else -> emptyList()
    }

    private fun reasoningPartText(element: JsonElement): String = when (element) {
        is JsonPrimitive -> element.content
        is JsonObject -> element.str("text") ?: element.str("content") ?: element.str("value") ?: ""
        else -> ""
    }

    /** 子任务按 threadId 去重更新（webui 的 state.sideTasks 语义）。 */
    private fun upsertSideTask(task: SideTask) {
        val list = _state.value.sideTasks
        val index = list.indexOfFirst { it.threadId == task.threadId }
        val next = if (index >= 0) {
            list.toMutableList().also { it[index] = task }
        } else {
            list + task
        }
        update { it.copy(sideTasks = next) }
    }

    private fun contentText(item: JsonObject): String {
        val content = item["content"] as? JsonArray ?: return ""
        return content.joinToString("") { element ->
            if (element is JsonObject) element.str("text") ?: "" else (element as? JsonPrimitive)?.content ?: ""
        }
    }

    private fun imageResultSource(result: String?): String? {
        val value = result?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (
            value.startsWith("data:", ignoreCase = true) ||
            value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("file://", ignoreCase = true) ||
            value.startsWith("content://", ignoreCase = true)
        ) {
            return value
        }
        val mime = when {
            value.startsWith("/9j/") -> "image/jpeg"
            value.startsWith("R0lGOD") -> "image/gif"
            value.startsWith("UklGR") -> "image/webp"
            else -> "image/png"
        }
        return "data:$mime;base64,$value"
    }

    private fun imageGenerationFailure(failure: JsonObject): String {
        val type = failure.str("type") ?: "unknown"
        return when (type) {
            "usageLimitExceeded" -> {
                val limit = failure.str("limitId")?.takeIf { it.isNotBlank() }
                if (limit == null) "图片生成额度已用完" else "图片生成额度已用完（$limit）"
            }
            else -> "图片生成失败：$type"
        }
    }

    private fun localImagePath(source: String): String? {
        val value = source.trim()
        if (
            value.startsWith("data:", ignoreCase = true) ||
            value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("content://", ignoreCase = true)
        ) {
            return null
        }
        val withoutScheme = when {
            value.startsWith("file://", ignoreCase = true) ->
                Uri.parse(value).path ?: return null
            else -> value.removePrefix("sandbox:").removePrefix("file:")
        }
        val cwd = _state.value.cwd
        return when {
            withoutScheme.startsWith("/") -> withoutScheme
            withoutScheme.startsWith("~/") ->
                "/data/data/com.termux/files/home/" + withoutScheme.removePrefix("~/")
            cwd != null -> File(cwd, withoutScheme).path
            else -> null
        }
    }

    private fun hydrateLocalImage(key: String, path: String) {
        viewModelScope.launch {
            runCatching {
                client.call(
                    "fs/readFile",
                    buildJsonObject { put("path", path) },
                    30000,
                ).str("dataBase64") ?: error("app-server 没有返回图片内容")
            }.onSuccess { data ->
                if (data.length > 28 * 1024 * 1024) {
                    mutate(key) { block ->
                        if (block is Block.Media) {
                            block.copy(error = "图片超过 20 MB")
                        } else {
                            block
                        }
                    }
                    return@onSuccess
                }
                val mime = when (path.substringAfterLast('.', "").lowercase()) {
                    "jpg", "jpeg" -> "image/jpeg"
                    "gif" -> "image/gif"
                    "webp" -> "image/webp"
                    "bmp" -> "image/bmp"
                    else -> "image/png"
                }
                mutate(key) { block ->
                    if (block is Block.Media) {
                        block.copy(source = "data:$mime;base64,$data", error = null)
                    } else {
                        block
                    }
                }
            }.onFailure { error ->
                mutate(key) { block ->
                    if (block is Block.Media) {
                        block.copy(error = "无法读取本地图片：${error.message ?: "未知错误"}")
                    } else {
                        block
                    }
                }
            }
        }
    }

    private fun toolTitle(type: String, item: JsonObject): String? = when (type) {
        "commandExecution" -> "已运行命令"
        "fileChange" -> "已编辑文件"
        "mcpToolCall" -> item.str("tool") ?: "已完成"
        "webSearch" -> "已搜索网页"
        "todoList" -> "已完成"
        else -> null
    }

    private fun toolDetail(type: String, item: JsonObject): String = when (type) {
        "commandExecution" -> item.str("command") ?: item.str("commandLine") ?: ""
        "fileChange" -> (item["changes"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.str("path") }
            ?.joinToString(", ")
            ?: ""
        "webSearch" -> item.str("query") ?: ""
        else -> ""
    }

    fun setInput(text: String) {
        update { it.copy(input = text) }
    }

    fun send(text: String) {
        android.util.Log.d("CodexDBG", "send model=${_state.value.model} threadId=${_state.value.threadId}")
        runCatching { java.io.File("/storage/emulated/0/Android/data/dev.codex.ui/files/dbg.txt").writeText("send model=${_state.value.model} threadId=${_state.value.threadId}\n") }
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        // 防双击：上一次提交还在飞行中就丢弃这一次，否则会同时 thread/start + turn/start 两条。
        if (!sendMutex.tryLock()) return

        val generation = openThreadGeneration
        val optimisticKey = "local-${++localSeq}"
        update {
            it.copy(
                blocks = it.blocks + Block.User(optimisticKey, trimmed),
                input = "",
                error = null,
            )
        }

        viewModelScope.launch {
            try {
                if (generation != openThreadGeneration) {
                    update { state ->
                        state.copy(blocks = state.blocks.filterNot { it.key == optimisticKey })
                    }
                    return@launch
                }
                var threadId = _state.value.threadId
                if (threadId == null) threadId = startThread(generation)
                if (generation != openThreadGeneration) return@launch
                val turnId = _state.value.turnId

                if (turnId != null) {
                    try {
                        client.call(
                            "turn/steer",
                            buildJsonObject {
                                put("threadId", threadId)
                                put("expectedTurnId", turnId)
                                put("input", inputArray(trimmed))
                            }
                        )
                        if (generation != openThreadGeneration) return@launch
                        _state.value.threadId?.let(::startActiveThreadSync)
                        return@launch
                    } catch (e: Exception) {
                        val msg = e.message ?: ""
                        if (!msg.contains("no active turn", true) && !msg.contains("not found", true)) throw e
                    }
                }

                val result = client.call(
                    "turn/start",
                    buildJsonObject {
                        put("threadId", threadId)
                        put("input", inputArray(trimmed))
                        _state.value.model?.let { put("model", it) }
                        _state.value.model?.let { put("modelProvider", inferProvider(it)) }
                        _state.value.effort?.let { put("effort", it) }
                        // 与 webui 一致：turn 级策略随每条消息下发
                        val mode = permissionMode()
                        put("permissions", JsonNull)
                        put("approvalPolicy", mode.approvalPolicy)
                        put("approvalsReviewer", mode.approvalsReviewer)
                        put("sandboxPolicy", sandboxPolicyJson(mode.sandbox, _state.value.cwd))
                        _state.value.cwd?.let { put("cwd", it) }
                    }
                )
                val newTurn = result.obj("turn")?.str("id")
                if (
                    generation == openThreadGeneration &&
                    newTurn != null &&
                    newTurn !in completedTurnIds
                ) {
                    update { it.copy(turnId = newTurn) }
                }
                _state.value.threadId?.let(::startActiveThreadSync)
            } catch (e: Exception) {
                if (generation == openThreadGeneration) {
                    update { state ->
                        state.copy(
                            blocks = state.blocks.filterNot { it.key == optimisticKey },
                            input = state.input.ifBlank { trimmed },
                            error = e.message ?: "发送失败",
                        )
                    }
                }
            } finally {
                sendMutex.unlock()
            }
        }
    }

    private suspend fun startThread(generation: Int): String {
        val mode = permissionMode()
        android.util.Log.d("CodexDBG", "startThread model=${_state.value.model} provider=${_state.value.model?.let { inferProvider(it) }}")
        runCatching { java.io.File("/storage/emulated/0/Android/data/dev.codex.ui/files/dbg.txt").writeText("startThread model=${_state.value.model} provider=${_state.value.model?.let { inferProvider(it) }}\n") }
        val result = client.call(
            "thread/start",
            buildJsonObject {
                _state.value.model?.let { put("model", it) }
                _state.value.model?.let { put("modelProvider", inferProvider(it)) }
                // 与 webui 的 permissionThreadPolicy 一致：thread/start 用字符串 sandbox
                put("approvalPolicy", mode.approvalPolicy)
                put("approvalsReviewer", mode.approvalsReviewer)
                put("sandbox", mode.sandbox)
                _state.value.cwd?.let { put("cwd", it) }
                put("sessionStartSource", "startup")
            }
        )
        val thread = result.obj("thread")
        val id = thread?.str("id") ?: throw IllegalStateException("thread/start 无 id")
        val cwd = (thread["environments"] as? JsonArray)
            ?.firstOrNull()
            ?.let { it as? JsonObject }
            ?.str("cwd")
        if (generation == openThreadGeneration) {
            preferences.edit().putString("active_thread_id", id).apply()
            loadedThreadId = id
            update { it.copy(threadId = id, cwd = cwd ?: it.cwd) }
        }
        return id
    }

    private fun permissionMode(): PermissionMode =
        PermissionModes.firstOrNull { it.id == _state.value.permission } ?: PermissionModes.first()

    private fun effortLabelFor(effort: String?): String {
        if (effort.isNullOrBlank()) return ""
        val language = preferences.getString("language", "system") ?: "system"
        return webuiStrings(language).reasoningLabel(effort)
    }

    private companion object {
        val SupportedApprovalMethods = setOf(
            "item/commandExecution/requestApproval",
            "item/fileChange/requestApproval",
            "item/permissions/requestApproval",
            "execCommandApproval",
            "applyPatchApproval",
            "mcpServer/elicitation/request",
        )
    }

    /** 与 webui 的 permissionTurnPolicy 一致：turn/start 用 sandboxPolicy 对象。 */
    private fun sandboxPolicyJson(sandbox: String, cwd: String?): JsonObject =
        if (sandbox == "danger-full-access") {
            buildJsonObject { put("type", "dangerFullAccess") }
        } else {
            buildJsonObject {
                put("type", "workspaceWrite")
                put(
                    "writableRoots",
                    buildJsonArray { if (!cwd.isNullOrBlank()) add(JsonPrimitive(cwd)) }
                )
                put("networkAccess", false)
                put("excludeTmpdirEnvVar", false)
                put("excludeSlashTmp", false)
            }
        }

    private fun inputArray(text: String): JsonArray = buildJsonArray {
        add(buildJsonObject {
            put("type", "text")
            put("text", text)
        })
    }

    fun stop() {
        val turnId = _state.value.turnId ?: return
        val threadId = _state.value.threadId ?: return
        val generation = openThreadGeneration
        viewModelScope.launch {
            try {
                client.call(
                    "turn/interrupt",
                    buildJsonObject {
                        put("threadId", threadId)
                        put("turnId", turnId)
                    }
                )
                if (
                    generation == openThreadGeneration &&
                    _state.value.threadId == threadId &&
                    _state.value.turnId == turnId
                ) {
                    update { it.copy(turnId = null, status = "已中断") }
                }
            } catch (e: Exception) {
                val message = e.message.orEmpty()
                if (message.contains("no active turn", ignoreCase = true)) {
                    if (generation == openThreadGeneration && _state.value.threadId == threadId) {
                        update { it.copy(turnId = null, status = "空闲") }
                    }
                } else if (generation == openThreadGeneration && _state.value.threadId == threadId) {
                    update { it.copy(error = "中断失败：${e.message}") }
                }
            }
        }
    }

    fun compactThread() {
        val threadId = _state.value.threadId ?: run {
            update { it.copy(error = "请先打开一个任务再压缩上下文") }
            return
        }
        val key = "compact-${++localSeq}"
        update {
            it.copy(
                blocks = it.blocks + Block.Tool(
                    key = key,
                    title = "压缩上下文",
                    detail = threadId,
                    status = "running",
                    output = null,
                )
            )
        }
        viewModelScope.launch {
            runCatching {
                client.call(
                    "thread/compact/start",
                    buildJsonObject { put("threadId", threadId) },
                    120_000,
                )
            }.onSuccess {
                mutate(key) {
                    if (it is Block.Tool) {
                        it.copy(status = "completed", output = "上下文压缩完成")
                    } else {
                        it
                    }
                }
            }.onFailure { error ->
                mutate(key) {
                    if (it is Block.Tool) {
                        it.copy(status = "failed", output = error.message ?: "上下文压缩失败")
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun showMcpStatus() {
        val threadId = _state.value.threadId
        val key = "mcp-status-${++localSeq}"
        update {
            it.copy(
                blocks = it.blocks + Block.Tool(
                    key = key,
                    title = "MCP 状态",
                    detail = "",
                    status = "running",
                    output = null,
                )
            )
        }
        viewModelScope.launch {
            runCatching {
                client.call(
                    "mcpServerStatus/list",
                    buildJsonObject {
                        threadId?.let { put("threadId", it) }
                        put("limit", 50)
                        put("detail", "toolsAndAuthOnly")
                    },
                    30_000,
                )
            }.onSuccess { result ->
                val servers = result["data"] as? JsonArray
                val summary = servers
                    ?.mapNotNull { it as? JsonObject }
                    ?.joinToString("\n") { server ->
                        val name = server.str("name") ?: "MCP"
                        val auth = server["authStatus"]?.toString() ?: "unknown"
                        val runtime = server["runtimeStatus"]?.toString() ?: "unknown"
                        "$name · auth=$auth · runtime=$runtime"
                    }
                    .orEmpty()
                    .ifBlank { "没有配置 MCP server" }
                mutate(key) {
                    if (it is Block.Tool) {
                        it.copy(
                            detail = "${servers?.size ?: 0} 个 server",
                            status = "completed",
                            output = summary,
                        )
                    } else {
                        it
                    }
                }
            }.onFailure { error ->
                mutate(key) {
                    if (it is Block.Tool) {
                        it.copy(status = "failed", output = error.message ?: "读取 MCP 状态失败")
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun showTaskStatus() {
        val thread = _state.value.threadId
        if (thread == null) {
            update { it.copy(error = "当前没有活动任务") }
            return
        }
        val details = buildString {
            append("任务 ID：").append(thread)
            _state.value.usage?.let { append("\n").append(it) }
            _state.value.usagePercent?.let {
                append("\n上下文：").append((it * 100).toInt()).append('%')
            }
        }
        update { it.copy(error = details) }
    }

    fun listDirectories(path: String, onResult: (Result<List<String>>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                client.call(
                    "fs/readDirectory",
                    buildJsonObject { put("path", path) },
                    15_000,
                )["entries"]
                    ?.let { it as? JsonArray }
                    ?.mapNotNull { it as? JsonObject }
                    ?.filter { (it["isDirectory"] as? JsonPrimitive)?.content == "true" }
                    ?.mapNotNull { it.str("fileName") }
                    ?.sorted()
                    ?: emptyList()
            }
            onResult(result)
        }
    }

    /** web 的 `/api/files/search`：在 cwd 下递归搜索文件/目录名，含 query 即命中，限 30 条。 */
    suspend fun searchFiles(cwd: String, query: String): List<FileSearchItem> {
        return try {
        if (cwd.isBlank() || query.isBlank()) return emptyList()
        val q = query.lowercase()
        val results = mutableListOf<FileSearchItem>()
        val seenDirs = mutableSetOf<String>()
        suspend fun walk(dir: String, depth: Int) {
            if (depth > 3 || results.size >= 30 || !seenDirs.add(dir)) return
            val entries = client.call(
                "fs/readDirectory",
                buildJsonObject { put("path", dir) },
                15_000,
            )["entries"]?.let { it as? JsonArray }
                ?.mapNotNull { it as? JsonObject }
                ?: emptyList()
            for (entry in entries) {
                val name = entry.str("fileName") ?: continue
                val isDir = (entry["isDirectory"] as? JsonPrimitive)?.content == "true"
                if (name.lowercase().contains(q)) {
                    val path = if (dir.endsWith("/")) "$dir$name" else "$dir/$name"
                    results += FileSearchItem(if (isDir) "folder" else "file", path)
                    if (results.size >= 30) return
                }
                if (isDir && name.firstOrNull() != '.') {
                    walk(if (dir.endsWith("/")) "$dir$name" else "$dir/$name", depth + 1)
                }
            }
        }
        walk(cwd, 0)
            results
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun chooseModel(model: ModelInfo) {
        val effort = model.defaultEffort ?: model.efforts.firstOrNull()
        preferences.edit()
            .putString("model_id", model.id)
            .putString("effort", effort)
            .apply()
        // provider 在 thread 创建时锁定，换模型必须开新 thread，
        // 否则旧 thread 仍走旧 provider（turn/start 改不了）。
        val modelChanged = _state.value.model != model.id && _state.value.threadId != null
        android.util.Log.d("CodexDBG", "chooseModel to=${model.id} was=${_state.value.model} threadId=${_state.value.threadId} changed=$modelChanged")
        runCatching { java.io.File("/storage/emulated/0/Android/data/dev.codex.ui/files/dbg.txt").writeText("chooseModel to=${model.id} was=${_state.value.model} threadId=${_state.value.threadId} changed=$modelChanged\n") }
        update {
            it.copy(
                model = model.id,
                modelLabel = model.label,
                efforts = model.efforts,
                effort = effort,
                effortLabel = effortLabelFor(effort),
                threadId = if (modelChanged) null else it.threadId,
                blocks = if (modelChanged) emptyList() else it.blocks,
                turnId = if (modelChanged) null else it.turnId,
                usage = if (modelChanged) null else it.usage,
                sideTasks = if (modelChanged) emptyList() else it.sideTasks,
            )
        }
    }

    fun chooseEffort(effort: String) {
        preferences.edit().putString("effort", effort).apply()
        update { it.copy(effort = effort, effortLabel = effortLabelFor(effort)) }
    }

    fun choosePermission(id: String) {
        if (PermissionModes.none { it.id == id }) return
        preferences.edit().putString("permission_mode", id).apply()
        update { it.copy(permission = id) }
        if (id == "full-access") {
            _state.value.blocks
                .filterIsInstance<Block.Ask>()
                .filterNot { it.done }
                .forEach { ask ->
                    if (autoAccept(ask)) markAskDone(ask.requestId)
                }
        }
        val currentThreadId = _state.value.threadId ?: return
        viewModelScope.launch {
            runCatching {
                syncThreadSettings(currentThreadId)
            }
        }
    }

    /** 开一个新 thread：清空消息流，下一次发送会自动 thread/start。 */
    fun newThread() {
        clearPendingDeltas()
        resetActiveThreadSync()
        openThreadGeneration++
        loadedThreadId = null
        preferences.edit().remove("active_thread_id").apply()
        update {
            it.copy(
                threadId = null,
                turnId = null,
                blocks = emptyList(),
                input = "",
                status = "空闲",
                usage = null,
                loadingThread = null,
                sideTasks = emptyList(),
                error = null,
            )
        }
    }

    /** 拉取最近会话列表。参数与 codex-webui 一致：按最近活动排序。 */
    private suspend fun refreshThreads() {
        val result = client.call(
            "thread/list",
            buildJsonObject {
                put("limit", 50)
                put("sortKey", "recency_at")
                put("sortDirection", "desc")
            },
            15000,
        )
        val data = result["data"] as? JsonArray ?: return
        val list = data.mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val id = o.str("id") ?: return@mapNotNull null
            val rawTitle = o.str("name")?.takeIf { it.isNotBlank() }
                ?: o.str("preview")?.takeIf { it.isNotBlank() }
                ?: "(空会话)"
            ThreadInfo(
                id = id,
                title = rawTitle.replace('\n', ' ').trim().take(90),
                updatedAt = o.str("updatedAt")?.toLongOrNull() ?: 0L,
                model = o.str("model"),
                cwd = o.str("cwd"),
            )
        }.sortedByDescending { it.updatedAt }
        update { it.copy(threads = list) }
    }

    /** 打开历史会话：resume 时只引导最近 20 轮，避免全量历史阻塞手机 UI。 */
    fun openThread(id: String) {
        if (id == loadedThreadId && id == _state.value.threadId) return
        val generation = ++openThreadGeneration
        loadedThreadId = null
        clearPendingDeltas()
        resetActiveThreadSync()
        viewModelScope.launch {
            // Install the destination thread id before the RPC starts. Events
            // from the previously open conversation can no longer reach the
            // new block list while the resume request is in flight.
            update {
                it.copy(
                    blocks = emptyList(),
                    threadId = id,
                    turnId = null,
                    usage = null,
                    loadingThread = id,
                    status = "加载中…",
                    error = null,
                )
            }
            preferences.edit().putString("active_thread_id", id).apply()
            try {
                val result = client.call("thread/resume", recentResumeParams(id), 25000)
                if (generation != openThreadGeneration) return@launch
                val thread = result.obj("thread")
                val threadCwd = thread?.str("cwd")
                    ?: result.str("cwd")
                    ?: (thread?.get("environments") as? JsonArray)
                        ?.firstOrNull()
                        ?.let { it as? JsonObject }
                        ?.str("cwd")
                update {
                    it.copy(
                        cwd = threadCwd ?: it.cwd,
                        projectless = threadCwd == null,
                    )
                }
                runCatching { syncThreadSettings(id) }
                if (generation != openThreadGeneration) return@launch
                val page = result.obj("initialTurnsPage")
                    ?: runCatching {
                        client.call(
                            "thread/turns/list",
                            buildJsonObject {
                                put("threadId", id)
                                put("limit", 20)
                                put("sortDirection", "desc")
                                put("itemsView", "full")
                            },
                            25000,
                        )
                    }.getOrNull()
                if (generation != openThreadGeneration || _state.value.threadId != id) {
                    return@launch
                }
                val turns = page?.get("data") as? JsonArray
                turns?.let { addTurns(it, newestFirst = true) }
                val latest = turns?.firstOrNull() as? JsonObject
                if (latest != null) {
                    applyTurnRuntime(latest)
                } else {
                    update { it.copy(status = "空闲") }
                }
                loadedThreadId = id
                startActiveThreadSync(id)
                runCatching { refreshThreads() }
            } catch (e: Exception) {
                if (generation == openThreadGeneration) {
                    update { it.copy(error = "打开会话失败：${e.message}") }
                }
            } finally {
                if (generation == openThreadGeneration) {
                    update { it.copy(loadingThread = null) }
                }
            }
        }
    }

    fun refreshThreadList() {
        viewModelScope.launch { runCatching { refreshThreads() } }
    }

    /** WebUI refreshes thread summaries while visible so background tasks settle. */
    private fun startThreadListPolling() {
        if (threadListSyncJob?.isActive == true) return
        threadListSyncJob = viewModelScope.launch {
            while (isActive) {
                delay(5000)
                runCatching { refreshThreads() }
            }
        }
    }

    /** 删除会话（thread/delete）。删的是当前会话时清空消息区。 */
    fun deleteThread(id: String) {
        viewModelScope.launch {
            try {
                client.call("thread/delete", buildJsonObject { put("threadId", id) }, 15000)
                if (_state.value.threadId == id) {
                    clearPendingDeltas()
                    resetActiveThreadSync()
                    openThreadGeneration++
                    loadedThreadId = null
                    preferences.edit().remove("active_thread_id").apply()
                    update {
                        it.copy(threadId = null, turnId = null, blocks = emptyList(), status = "空闲")
                    }
                }
                refreshThreads()
            } catch (e: Exception) {
                update { it.copy(error = "删除失败：${e.message}") }
            }
        }
    }

    fun respond(requestId: RequestId, decision: String): Boolean {
        val ask = _state.value.blocks.firstOrNull {
            it is Block.Ask && it.requestId == requestId
        } as? Block.Ask
        val result = if (ask == null) {
            buildJsonObject { put("decision", decision) }
        } else {
            approvalResult(ask, decision)
        }
        if (!client.respond(requestId, result)) {
            update { it.copy(error = "审批发送失败，请重试") }
            return false
        }
        markAskDone(requestId)
        return true
    }

    private fun approvalResult(ask: Block.Ask, decision: String): JsonObject {
        val params = ask.params
        if (ask.method == "mcpServer/elicitation/request") {
            val action = when (decision) {
                "accept", "acceptForSession" -> "accept"
                "cancel" -> "cancel"
                else -> "decline"
            }
            return buildJsonObject {
                put("action", action)
                if (action == "accept") {
                    val mode = params.str("mode").orEmpty()
                    put(
                        "content",
                        if (mode == "form" || mode.endsWith("/form") || mode == "openaiForm") {
                            JsonObject(emptyMap())
                        } else {
                            JsonNull
                        },
                    )
                } else {
                    put("content", JsonNull)
                }
                put("_meta", JsonNull)
            }
        }

        if (ask.method.endsWith("permissions/requestApproval")) {
            val permissions = if (decision == "decline") {
                JsonObject(emptyMap())
            } else {
                params.obj("permissions") ?: JsonObject(emptyMap())
            }
            return buildJsonObject {
                put("permissions", permissions)
                put("scope", if (decision == "acceptForSession") "session" else "turn")
                put("strictAutoReview", false)
            }
        }

        if (decision == "acceptWithExecpolicyAmendment") {
            val amendment = params["proposedExecpolicyAmendment"] as? JsonArray
            if (amendment != null) {
                return buildJsonObject {
                    put("decision", buildJsonObject {
                        put("acceptWithExecpolicyAmendment", buildJsonObject {
                            put("execpolicy_amendment", amendment)
                        })
                    })
                }
            }
        }

        if (decision == "applyNetworkPolicyAmendment") {
            val amendments = params["proposedNetworkPolicyAmendments"] as? JsonArray
            val amendment = amendments
                ?.mapNotNull { it as? JsonObject }
                ?.firstOrNull { it.str("action") == "allow" }
                ?: amendments?.firstOrNull() as? JsonObject
            if (amendment != null) {
                return buildJsonObject {
                    put("decision", buildJsonObject {
                        put("applyNetworkPolicyAmendment", buildJsonObject {
                            put("network_policy_amendment", amendment)
                        })
                    })
                }
            }
        }

        val legacy = ask.method == "execCommandApproval" ||
            ask.method == "applyPatchApproval"
        val wireDecision = if (!legacy) {
            decision
        } else {
            when (decision) {
                "accept" -> "approved"
                "acceptForSession" -> "approved_for_session"
                "decline" -> "denied"
                "cancel" -> "abort"
                else -> decision
            }
        }
        return buildJsonObject { put("decision", wireDecision) }
    }

    fun answer(requestId: RequestId, answers: Map<String, String>) {
        val payload = buildJsonObject {
            put("answers", buildJsonObject {
                answers.forEach { (questionId, value) ->
                    put(questionId, buildJsonObject {
                        put("answers", buildJsonArray { add(JsonPrimitive(value)) })
                    })
                }
            })
        }
        if (client.respond(requestId, payload)) markAskDone(requestId)
    }

    private fun markAskDone(requestId: RequestId) {
        val blocks = _state.value.blocks
        val index = blocks.indexOfFirst { it is Block.Ask && it.requestId == requestId }
        if (index < 0) return
        val next = blocks.toMutableList()
        val ask = next[index] as Block.Ask
        next[index] = ask.copy(done = true)
        update { it.copy(blocks = next) }
    }

    /** 设置新会话的工作目录（下一次 thread/start / turn/start 生效）。 */
    fun setCwd(path: String) {
        if (path.isBlank()) return
        preferences.edit()
            .putString("project_cwd", path)
            .putBoolean("projectless", false)
            .apply()
        update { it.copy(cwd = path, projectless = false) }
    }

    fun setProjectless() {
        preferences.edit()
            .remove("project_cwd")
            .putBoolean("projectless", true)
            .apply()
        update { it.copy(cwd = null, projectless = true) }
    }

    private fun recentResumeParams(threadId: String): JsonObject =
        buildJsonObject {
            put("threadId", threadId)
            put("excludeTurns", true)
            put(
                "initialTurnsPage",
                buildJsonObject {
                    put("limit", 20)
                    put("sortDirection", "desc")
                    put("itemsView", "full")
                },
            )
        }

    /**
     * thread/resume ignores policy overrides when app-server already has the
     * thread loaded. Update the live thread explicitly so switching back to an
     * older conversation applies the same permission mode as a fresh one.
     */
    private suspend fun syncThreadSettings(threadId: String) {
        val mode = permissionMode()
        client.call(
            "thread/settings/update",
            buildJsonObject {
                put("threadId", threadId)
                put("approvalPolicy", mode.approvalPolicy)
                put("approvalsReviewer", mode.approvalsReviewer)
                put("sandboxPolicy", sandboxPolicyJson(mode.sandbox, _state.value.cwd))
            },
            15000,
        )
    }

    fun clearError() {
        update { it.copy(error = null) }
    }

    override fun onCleared() {
        client.close()
        super.onCleared()
    }
}
