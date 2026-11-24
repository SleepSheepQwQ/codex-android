package dev.codex.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.codex.ui.codex.CodexClient
import dev.codex.ui.codex.CodexEvent
import dev.codex.ui.codex.obj
import dev.codex.ui.codex.str
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class WebuiAccount(
    val name: String = "设置",
    val initials: String = "?",
    val plan: String = "",
    val type: String = "unknown",
    val canLogout: Boolean = false,
    val error: String? = null,
)

/**
 * Keeps profile information independent from conversation state. The app-server
 * already supports multiple initialized clients, and account/read is read-only.
 */
class WebuiAccountViewModel(application: Application) : AndroidViewModel(application) {
    private val client = CodexClient("ws://127.0.0.1:8765")
    private val initializeMutex = Mutex()
    private var initialized = false
    private var loading = false
    private val _account = MutableStateFlow(WebuiAccount())
    val account: StateFlow<WebuiAccount> = _account.asStateFlow()

    init {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            client.events.collect { event ->
                when (event) {
                    is CodexEvent.Link -> {
                        if (event.state == "open") {
                            initialized = false
                            ensureInitialized()
                        } else {
                            initialized = false
                        }
                    }
                    is CodexEvent.Note -> {
                        if (event.method == "account/updated" && initialized) {
                            loadAccount()
                        }
                    }
                    is CodexEvent.Ask -> Unit
                }
            }
        }
        client.connect(viewModelScope)
    }

    fun refresh() {
        viewModelScope.launch { runCatching { ensureInitialized() } }
    }

    fun logout() {
        viewModelScope.launch {
            runCatching {
                ensureInitialized()
                client.call("account/logout", JsonObject(emptyMap()), 15_000)
                loadAccount()
            }.onFailure {
                _account.value = _account.value.copy(error = it.message ?: "退出登录失败")
            }
        }
    }

    fun clearError() {
        if (_account.value.error != null) {
            _account.value = _account.value.copy(error = null)
        }
    }

    private suspend fun ensureInitialized() {
        if (initialized || loading) return
        initializeMutex.withLock {
            if (initialized) return
            client.call(
                "initialize",
                buildJsonObject {
                    put("clientInfo", buildJsonObject {
                        put("name", "codex-android")
                        put("title", "Codex")
                        put("version", "0.1.0")
                    })
                    put("capabilities", buildJsonObject { put("experimentalApi", true) })
                },
            )
            runCatching { client.notify("initialized") }
            initialized = true
            loadAccount()
        }
    }

    private suspend fun loadAccount() {
        loading = true
        try {
            val result = client.call("account/read", JsonObject(emptyMap()), 15_000)
            _account.value = parseAccount(result)
        } catch (e: Exception) {
            _account.value = WebuiAccount(error = "读取账户失败：${e.message}")
        } finally {
            loading = false
        }
    }

    private fun parseAccount(result: JsonObject): WebuiAccount {
        val account = result.obj("account")
            ?: return WebuiAccount(
                name = if (result["requiresOpenaiAuth"]?.toString() == "true") "未登录" else "本地连接",
                initials = "?",
                plan = "API key" ,
                type = "apiKey",
            )
        val type = account.str("type") ?: "unknown"
        val email = account.str("email")
        val name = when (type) {
            "chatgpt" -> email?.substringBefore('@')?.takeIf { it.isNotBlank() } ?: "ChatGPT"
            "amazonBedrock" -> "Amazon Bedrock"
            "gcp" -> "Google Cloud"
            "apiKey" -> "API key"
            else -> email?.substringBefore('@') ?: "本地连接"
        }
        val rawPlan = account.str("planType")?.replace('_', ' ')
            ?.split(' ')
            ?.joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
            .orEmpty()
        val initials = name
            .split(Regex("\\s+"))
            .mapNotNull { it.firstOrNull()?.toString() }
            .joinToString("")
            .take(2)
            .ifBlank { "?" }
            .uppercase()
        return WebuiAccount(
            name = name,
            initials = initials,
            plan = if (rawPlan.isBlank()) "" else "$rawPlan plan",
            type = type,
            canLogout = type == "chatgpt",
        )
    }

    override fun onCleared() {
        client.close()
        super.onCleared()
    }
}
