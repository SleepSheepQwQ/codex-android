package dev.codex.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.codex.ui.codex.CodexClient
import dev.codex.ui.codex.CodexEvent
import dev.codex.ui.codex.int
import dev.codex.ui.codex.obj
import dev.codex.ui.codex.str
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class ModelInfo(
    val id: String,
    val label: String,
    val efforts: List<String>,
    val defaultEffort: String?,
)

sealed interface Block {
    val key: String

    data class User(override val key: String, val text: String) : Block
    data class Agent(override val key: String, val text: String, val streaming: Boolean = false) : Block
    data class Think(override val key: String, val text: String, val streaming: Boolean = false) : Block
    data class Tool(
        override val key: String,
        val title: String,
        val detail: String,
        val status: String,
        val output: String?,
    ) : Block

    data class Ask(
        override val key: String,
        val requestId: Int,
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
    val threadId: String? = null,
    val turnId: String? = null,
    val blocks: List<Block> = emptyList(),
    val error: String? = null,
    val usage: String? = null,
) {
    val busy: Boolean get() = turnId != null
}

class ChatViewModel : ViewModel() {
    private val client = CodexClient("ws://127.0.0.1:8765")
    private val sendMutex = Mutex()
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var localSeq = 0

    init {
        client.connect(viewModelScope)
        viewModelScope.launch {
            client.events.collect { event -> onEvent(event) }
        }
        viewModelScope.launch {
            // give the socket a moment, then handshake
            kotlinx.coroutines.delay(400)
            boot()
        }
    }

    private fun update(block: (UiState) -> UiState) {
        _state.value = block(_state.value)
    }

    private suspend fun boot() {
        try {
            client.call(
                "initialize",
                buildJsonObject {
                    put("clientInfo", buildJsonObject {
                        put("name", "codex-android")
                        put("version", "0.1.0")
                    })
                    put("capabilities", buildJsonObject { })
                }
            )
            val list = client.call("model/list")
            val models = parseModels(list)
            val chosen = models.firstOrNull { it.id == _state.value.model } ?: models.firstOrNull()
            update {
                it.copy(
                    models = models,
                    model = chosen?.id,
                    modelLabel = chosen?.label ?: "model",
                    efforts = chosen?.efforts ?: emptyList(),
                    effort = chosen?.defaultEffort ?: chosen?.efforts?.firstOrNull(),
                )
            }
        } catch (e: Exception) {
            update { it.copy(error = "初始化失败：${e.message}") }
        }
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
            is CodexEvent.Link -> update {
                when (event.state) {
                    "open" -> it.copy(connected = true, status = "空闲")
                    "down" -> it.copy(connected = false, status = "连接断开，重连中…")
                    else -> it.copy(connected = false, status = "已断开")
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
                update { it.copy(blocks = it.blocks + block) }
            }
        }
    }

    private fun onNote(method: String, params: JsonObject) {
        when (method) {
            "turn/started" -> {
                val id = params.obj("turn")?.str("id")
                update { it.copy(turnId = id, status = "思考中…") }
            }

            "turn/completed" -> {
                flushDeltas()
                update { it.copy(turnId = null, status = "空闲") }
            }

            "thread/started" -> {
                val id = params.obj("thread")?.str("id")
                if (id != null) update { it.copy(threadId = id) }
            }

            "thread/tokenUsage/updated" -> {
                val total = params.obj("tokenUsage")?.obj("total")
                val tokens = total?.int("totalTokens")
                if (tokens != null) {
                    val cached = total.int("cachedInputTokens") ?: 0
                    val out = total.int("outputTokens") ?: 0
                    update { it.copy(usage = "总 $tokens tokens · 缓存 $cached · 输出 $out") }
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
                queueDelta(id, delta)
            }
        }
    }

    // ---- 流式节流 ----------------------------------------------------------
    // codex 每生成一个 token 就发一条 delta。逐条写进 StateFlow 会让 LazyColumn
    // 每 token 重组一次（手机上肉眼可见地掉帧），所以这里按 60ms 合并成一批。
    private val deltaBuffer = LinkedHashMap<String, StringBuilder>()
    private var deltaFlushJob: kotlinx.coroutines.Job? = null

    private fun queueDelta(itemId: String, delta: String) {
        deltaBuffer.getOrPut(itemId) { StringBuilder() }.append(delta)
        if (deltaFlushJob == null) {
            deltaFlushJob = viewModelScope.launch {
                kotlinx.coroutines.delay(60)
                flushDeltas()
                deltaFlushJob = null
            }
        }
    }

    private fun flushDeltas() {
        if (deltaBuffer.isEmpty()) return
        val snapshot = deltaBuffer.mapValues { it.value.toString() }
        deltaBuffer.clear()

        val blocks = _state.value.blocks
        val next = blocks.toMutableList()
        var changed = false
        for (i in next.indices) {
            val add = snapshot[next[i].key] ?: continue
            when (val b = next[i]) {
                is Block.Agent -> {
                    next[i] = b.copy(text = b.text + add, streaming = true)
                    changed = true
                }
                is Block.Think -> {
                    next[i] = b.copy(text = b.text + add, streaming = true)
                    changed = true
                }
                else -> {}
            }
        }
        if (changed) update { it.copy(blocks = next) }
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
        val type = item.str("type") ?: return
        val existing = _state.value.blocks.firstOrNull { it.key == id }

        when (type) {
            "userMessage" -> {
                if (existing != null) return
                val text = contentText(item)
                update { it.copy(blocks = it.blocks + Block.User(id, text)) }
            }

            "reasoning" -> {
                if (existing is Block.Think) {
                    val merged = (item["content"] as? JsonArray)?.joinToString("\n") { c ->
                        if (c is JsonPrimitive) c.content else ""
                    } ?: ""
                    if (completed && merged.isNotBlank()) {
                        mutate(id) { (it as Block.Think).copy(text = merged, streaming = false) }
                    }
                } else if (existing == null) {
                    update { it.copy(blocks = it.blocks + Block.Think(id, "", streaming = !completed)) }
                }
            }

            "agentMessage" -> {
                val text = item.str("text") ?: ""
                if (existing is Block.Agent) {
                    mutate(id) { (it as Block.Agent).copy(text = text.ifBlank { it.text }, streaming = !completed) }
                } else if (existing == null) {
                    update { it.copy(blocks = it.blocks + Block.Agent(id, text, streaming = !completed)) }
                }
            }

            else -> {
                val title = toolTitle(type, item)
                if (title == null) return
                val detail = toolDetail(type, item)
                val status = item.str("status") ?: if (completed) "completed" else "running"
                val output = item.str("aggregatedOutput") ?: item.str("output") ?: item.str("stdout")
                if (existing is Block.Tool) {
                    mutate(id) { (it as Block.Tool).copy(status = status, output = output ?: it.output) }
                } else {
                    update { it.copy(blocks = it.blocks + Block.Tool(id, title, detail, status, output)) }
                }
            }
        }
    }

    private fun contentText(item: JsonObject): String {
        val content = item["content"] as? JsonArray ?: return ""
        return content.joinToString("") { element ->
            if (element is JsonObject) element.str("text") ?: "" else (element as? JsonPrimitive)?.content ?: ""
        }
    }

    private fun toolTitle(type: String, item: JsonObject): String? = when (type) {
        "commandExecution" -> "Shell"
        "fileChange" -> "编辑文件"
        "mcpToolCall" -> item.str("tool") ?: "MCP 工具"
        "webSearch" -> "网页搜索"
        "todoList" -> "任务清单"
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

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        // 防双击：上一次提交还在飞行中就丢弃这一次，否则会同时 thread/start + turn/start 两条。
        if (!sendMutex.tryLock()) return

        val optimisticKey = "local-${++localSeq}"
        update {
            it.copy(
                blocks = it.blocks + Block.User(optimisticKey, trimmed),
                error = null,
            )
        }

        viewModelScope.launch {
            try {
                var threadId = _state.value.threadId
                if (threadId == null) threadId = startThread()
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
                        _state.value.effort?.let { put("effort", it) }
                    }
                )
                val newTurn = result.obj("turn")?.str("id")
                if (newTurn != null) update { it.copy(turnId = newTurn) }
            } catch (e: Exception) {
                update { it.copy(error = e.message ?: "发送失败") }
            } finally {
                sendMutex.unlock()
            }
        }
    }

    private suspend fun startThread(): String {
        val result = client.call(
            "thread/start",
            buildJsonObject {
                _state.value.model?.let { put("model", it) }
            }
        )
        val id = result.obj("thread")?.str("id") ?: throw IllegalStateException("thread/start 无 id")
        update { it.copy(threadId = id) }
        return id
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
        viewModelScope.launch {
            try {
                client.call(
                    "turn/interrupt",
                    buildJsonObject {
                        put("threadId", threadId)
                        put("turnId", turnId)
                    }
                )
            } catch (e: Exception) {
                update { it.copy(error = "中断失败：${e.message}") }
            } finally {
                update { it.copy(turnId = null, status = "已中断") }
            }
        }
    }

    fun chooseModel(model: ModelInfo) {
        update {
            it.copy(
                model = model.id,
                modelLabel = model.label,
                efforts = model.efforts,
                effort = model.defaultEffort ?: model.efforts.firstOrNull(),
            )
        }
    }

    fun chooseEffort(effort: String) {
        update { it.copy(effort = effort) }
    }

    /** 开一个新 thread：清空消息流，下一次发送会自动 thread/start。 */
    fun newThread() {
        update {
            it.copy(
                threadId = null,
                turnId = null,
                blocks = emptyList(),
                status = "空闲",
                usage = null,
                error = null,
            )
        }
    }

    fun respond(requestId: Int, decision: String) {
        client.respond(requestId, buildJsonObject { put("decision", decision) })
        markAskDone(requestId)
    }

    fun answer(requestId: Int, answers: Map<String, String>) {
        val payload = buildJsonObject {
            put("answers", buildJsonObject {
                answers.forEach { (questionId, value) ->
                    put(questionId, buildJsonObject {
                        put("answers", buildJsonArray { add(JsonPrimitive(value)) })
                    })
                }
            })
        }
        client.respond(requestId, payload)
        markAskDone(requestId)
    }

    private fun markAskDone(requestId: Int) {
        val blocks = _state.value.blocks
        val index = blocks.indexOfFirst { it is Block.Ask && it.requestId == requestId }
        if (index < 0) return
        val next = blocks.toMutableList()
        val ask = next[index] as Block.Ask
        next[index] = ask.copy(done = true)
        update { it.copy(blocks = next) }
    }

    fun clearError() {
        update { it.copy(error = null) }
    }

    override fun onCleared() {
        client.close()
        super.onCleared()
    }
}
