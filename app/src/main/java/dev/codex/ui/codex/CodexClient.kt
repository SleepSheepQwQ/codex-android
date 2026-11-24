package dev.codex.ui.codex

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** app-server RequestId accepts either a JSON string or an int64. */
sealed interface RequestId {
    data class Numeric(val value: Long) : RequestId
    data class Textual(val value: String) : RequestId

    fun toJson(): JsonElement = when (this) {
        is Numeric -> JsonPrimitive(value)
        is Textual -> JsonPrimitive(value)
    }

    companion object {
        fun parse(element: JsonElement?): RequestId? {
            val primitive = element as? JsonPrimitive ?: return null
            if (primitive is JsonNull) return null
            if (primitive.isString) return Textual(primitive.content)
            return primitive.longOrNull?.let(::Numeric)
        }
    }
}

/** Raw events from `codex app-server`: notifications, server->client asks, link state. */
sealed class CodexEvent {
    data class Note(val method: String, val params: JsonObject) : CodexEvent()
    data class Ask(val id: RequestId, val method: String, val params: JsonObject) : CodexEvent()
    data class Link(val state: String) : CodexEvent()
}

fun JsonObject.str(key: String): String? =
    runCatching {
        val el = this[key]
        if (el == null || el is JsonNull) null else el.jsonPrimitive.content
    }.getOrNull()

fun JsonObject.int(key: String): Int? =
    runCatching {
        val el = this[key]
        if (el == null || el is JsonNull) null else el.jsonPrimitive.intOrNull
    }.getOrNull()

fun JsonObject.obj(key: String): JsonObject? =
    runCatching { this[key]?.jsonObject }.getOrNull()

class CodexClient(private val url: String) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    private var reconnectJob: Job? = null
    @Volatile
    private var closing = false
    private val seq = AtomicInteger()
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<JsonObject>>()
    private val _events = MutableSharedFlow<CodexEvent>(
        extraBufferCapacity = 1024,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<CodexEvent> = _events.asSharedFlow()

    @Volatile
    var connected: Boolean = false
        private set

    @Synchronized
    fun connect(scope: CoroutineScope) {
        if (closing || socket != null) return
        reconnectJob?.cancel()
        reconnectJob = null
        val request = Request.Builder().url(url).build()
        lateinit var webSocket: WebSocket
        webSocket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (closing || socket !== webSocket) return
                connected = true
                _events.tryEmit(CodexEvent.Link("open"))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (socket === webSocket) handle(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (socket !== webSocket) return
                socket = null
                connected = false
                failPending("连接断开")
                _events.tryEmit(CodexEvent.Link("down"))
                scheduleReconnect(scope)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (socket !== webSocket) return
                socket = null
                connected = false
                failPending("连接已关闭")
                _events.tryEmit(CodexEvent.Link("down"))
                scheduleReconnect(scope)
            }
        })
        socket = webSocket
    }

    @Synchronized
    private fun scheduleReconnect(scope: CoroutineScope) {
        if (closing || reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            delay(1500)
            synchronized(this@CodexClient) { reconnectJob = null }
            connect(scope)
        }
    }

    private fun failPending(message: String) {
        val snapshot = pending.values.toList()
        pending.clear()
        snapshot.forEach { it.completeExceptionally(IllegalStateException(message)) }
    }

    private fun handle(text: String) {
        val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
        val requestId = RequestId.parse(obj["id"])
        val method = obj.str("method")
        val params = obj.obj("params") ?: JsonObject(emptyMap())

        if (requestId != null && method == null) {
            val responseId = (requestId as? RequestId.Numeric)?.value ?: return
            if (responseId !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) return
            val deferred = pending.remove(responseId.toInt()) ?: return
            val error = obj["error"]
            if (error != null && error !is JsonNull) {
                val message = (error as? JsonObject)?.str("message")
                    ?: error.toString().take(300)
                deferred.completeExceptionally(IllegalStateException(message))
            } else {
                deferred.complete(obj.obj("result") ?: JsonObject(emptyMap()))
            }
            return
        }
        if (requestId != null && method != null) {
            _events.tryEmit(CodexEvent.Ask(requestId, method, params))
            return
        }
        if (method != null) {
            _events.tryEmit(CodexEvent.Note(method, params))
        }
    }

    /** 纯通知（不带 id、不等 response），对齐 server.ts 的 sendRaw({method,params})。 */
    fun notify(method: String, params: JsonObject = JsonObject(emptyMap())): Boolean {
        val ws = socket ?: return false
        val sent = ws.send(
            JsonObject(
                mapOf(
                    "method" to JsonPrimitive(method),
                    "params" to params,
                )
            ).toString()
        )
        return connected && sent
    }

    suspend fun call(
        method: String,
        params: JsonObject = JsonObject(emptyMap()),
        timeoutMs: Long = 30_000,
    ): JsonObject {
        val ws = socket ?: throw IllegalStateException("未连接")
        if (!connected) throw IllegalStateException("未连接")

        val id = seq.incrementAndGet()
        val deferred = CompletableDeferred<JsonObject>()
        pending[id] = deferred
        if (!ws.send(build(id, method, params).toString())) {
            pending.remove(id)
            deferred.completeExceptionally(IllegalStateException("发送失败"))
        }
        return try {
            withTimeout(timeoutMs) { deferred.await() }
        } finally {
            pending.remove(id)
        }
    }

    fun respond(id: RequestId, result: JsonObject): Boolean {
        // 与 codex-webui/server.ts 的 sendRaw({ id, result }) 保持一致：
        // codex app-server 接受不带 jsonrpc 字段的 response。
        val sent = socket?.send(
            JsonObject(
                mapOf(
                    "id" to id.toJson(),
                    "result" to result,
                )
            ).toString()
        ) == true
        return connected && sent
    }

    fun respondError(id: RequestId, error: JsonObject): Boolean {
        val sent = socket?.send(
            JsonObject(
                mapOf(
                    "id" to id.toJson(),
                    "error" to error,
                )
            ).toString()
        ) == true
        return connected && sent
    }

    fun close() {
        closing = true
        reconnectJob?.cancel()
        reconnectJob = null
        socket?.close(1000, null)
        socket = null
        connected = false
        failPending("连接已关闭")
    }

    // 与 codex-webui/server.ts 的 sendRaw({ id, method, params }) 完全一致：
    // 不带 jsonrpc 字段。
    private fun build(id: Int, method: String, params: JsonObject): JsonObject =
        JsonObject(
            mapOf(
                "id" to JsonPrimitive(id),
                "method" to JsonPrimitive(method),
                "params" to params,
            )
        )
}
