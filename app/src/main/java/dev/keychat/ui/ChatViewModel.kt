package dev.keychat.ui

import dev.keychat.data.tr
import dev.keychat.data.Attachment
import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.keychat.data.Chat
import dev.keychat.data.ChatStore
import dev.keychat.data.Message
import dev.keychat.data.ProviderConfig
import dev.keychat.data.ProviderType
import dev.keychat.data.Role
import dev.keychat.data.SettingsStore
import dev.keychat.net.llmClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ChatUiState(
    val chats: List<Chat> = emptyList(),
    val activeId: String? = null,
    val streaming: Boolean = false,
    val error: String? = null,
    val activeType: ProviderType = ProviderType.GEMINI,
    val configs: Map<ProviderType, ProviderConfig> = ProviderType.entries.associateWith {
        ProviderConfig(it, it.defaultBaseUrl, it.defaultModel, "")
    },
    val systemPrompt: String = "",
) {
    val active: Chat? get() = chats.firstOrNull { it.id == activeId }
    val config: ProviderConfig get() = configs.getValue(activeType)
}

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.MINUTES)
        .build()
    private val chatStore = ChatStore(app, json)
    private val settings = SettingsStore(app)

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()
    private var generation: Job? = null
    private var lastError: String? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val chats = chatStore.loadAll()
            val configs = ProviderType.entries.associateWith(settings::config)
            val type = settings.activeType
            val system = settings.systemPrompt
            _state.update { it.copy(chats = chats, configs = configs, activeType = type, systemPrompt = system) }
        }
    }

    fun send(text: String, files: List<Attachment>, tools: Boolean): Boolean {
        val prompt = text.trim()
        val current = _state.value
        if ((prompt.isEmpty() && files.isEmpty()) || current.streaming) return false
        val config = current.config
        if (config.keyMissing) {
            _state.update { it.copy(error = tr("Додайте API-ключ у налаштуваннях")) }
            return false
        }

        val now = System.currentTimeMillis()
        val base = current.active ?: Chat(
            id = UUID.randomUUID().toString(),
            title = prompt.ifEmpty { files.first().name }.lineSequence().first().take(40),
            updatedAt = now,
        )
        val history = base.messages + Message(Role.USER, prompt, files)
        val chat = base.copy(messages = history + Message(Role.MODEL, ""), updatedAt = now)

        _state.update {
            it.copy(
                chats = listOf(chat) + it.chats.filterNot { c -> c.id == chat.id },
                activeId = chat.id,
                streaming = true,
                error = null,
            )
        }
        generation = viewModelScope.launch { generate(chat.id, history, config, current.systemPrompt, tools) }
        return true
    }

    fun stop() {
        generation?.cancel()
    }

    fun newChat() {
        stop()
        _state.update { it.copy(activeId = null, error = null) }
    }

    fun openChat(id: String) {
        stop()
        _state.update { it.copy(activeId = id, error = null) }
    }

    fun deleteChat(id: String) {
        if (_state.value.activeId == id) stop()
        _state.update { s ->
            s.copy(chats = s.chats.filterNot { it.id == id }, activeId = s.activeId.takeIf { it != id })
        }
        viewModelScope.launch(Dispatchers.IO) { chatStore.delete(id) }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun saveSettings(type: ProviderType, configs: Map<ProviderType, ProviderConfig>, system: String) {
        val cleaned = configs.mapValues { (kind, config) ->
            config.copy(
                baseUrl = config.baseUrl.trim().ifEmpty { kind.defaultBaseUrl },
                model = config.model.trim(),
                apiKey = config.apiKey.trim(),
            )
        }
        val prompt = system.trim()
        _state.update { it.copy(activeType = type, configs = cleaned, systemPrompt = prompt) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                cleaned.values.forEach(settings::save)
                settings.activeType = type
                settings.systemPrompt = prompt
            }.onFailure { e ->
                _state.update { it.copy(error = (tr("Не вдалося зберегти налаштування") + ": ${e.message}")) }
            }
        }
    }

    suspend fun loadModels(config: ProviderConfig): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching { llmClient(config.type, http, json).models(config.copy(baseUrl = config.baseUrl.trim().ifEmpty { config.type.defaultBaseUrl }, apiKey = config.apiKey.trim())) }
        }

    private suspend fun generate(chatId: String, history: List<Message>, config: ProviderConfig, system: String, tools: Boolean) {
        val reply = StringBuilder()
        var lastPush = 0L
        try {
            llmClient(config.type, http, json).stream(config, listOf(system, FILES_HINT, appInfo(config, tools)).joinToString("\n\n").trim(), history, tools).collect { chunk ->
                reply.append(chunk)
                val now = SystemClock.elapsedRealtime()
                if (now - lastPush >= PUSH_INTERVAL_MS) {
                    lastPush = now
                    setReply(chatId, reply.toString())
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastError = e.message ?: e.javaClass.simpleName
            _state.update { it.copy(error = e.message ?: e.javaClass.simpleName) }
        } finally {
            withContext(NonCancellable) {
                remember(reply.toString())
                finish(chatId, reply.toString())
            }
        }
    }

    private fun appInfo(config: ProviderConfig, tools: Boolean): String {
        val gemini = config.type == ProviderType.GEMINI
        val online = when {
            gemini && tools -> "Google Search, URL reading and code execution are ON."
            gemini -> "Web search, URL reading and code execution are OFF; the user can turn them on with the chip above the message field."
            else -> "Web search, URL reading and code execution are not available with this provider."
        }
        return "You run inside the Multi AI Android app. The user can attach text, ZIP, image and PDF files. $online " +
            "The app cannot generate images, video or audio yet. " +
            "To remember a durable fact across chats, only when the user asks, output a fenced block that starts with ```memory. " +
            "Diagnostics: provider ${config.type.name}, model ${config.model}, last API error: ${lastError?.take(300) ?: "none"}."
    }

    /** Пам'ять дописується в системний промпт, тож її видно й можна стерти у «Профілі». */
    private suspend fun remember(reply: String) {
        val facts = Regex("(?m)^```memory[^\\n]*\\n([\\s\\S]*?)^```").findAll(reply)
            .map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        if (facts.isEmpty()) return
        _state.update { it.copy(systemPrompt = (it.systemPrompt + "\n" + facts).trim().takeLast(4000)) }
        withContext(Dispatchers.IO) { runCatching { settings.systemPrompt = _state.value.systemPrompt } }
    }

    private fun setReply(chatId: String, text: String) {
        _state.update { s ->
            s.copy(chats = s.chats.map { chat ->
                if (chat.id == chatId) chat.copy(messages = chat.messages.dropLast(1) + Message(Role.MODEL, text)) else chat
            })
        }
    }

    // Порожню відповідь не зберігаємо: Gemini відхиляє порожні репліки в історії
    private suspend fun finish(chatId: String, reply: String) {
        var saved: Chat? = null
        _state.update { s ->
            val chats = s.chats.map { chat ->
                if (chat.id != chatId) {
                    chat
                } else {
                    val kept = chat.messages.dropLast(1)
                    chat.copy(messages = if (reply.isEmpty()) kept else kept + Message(Role.MODEL, reply))
                        .also { saved = it }
                }
            }
            s.copy(chats = chats, streaming = false)
        }
        saved?.let { withContext(Dispatchers.IO) { chatStore.save(it) } }
    }

    private companion object {
        const val PUSH_INTERVAL_MS = 50L
        const val FILES_HINT = "This app can save your files and pack them into a ZIP for the user. " +
            "When you give files, put each one in its own fenced code block whose first line is " +
            "```language relative/path.ext. Do not say that you cannot create files or ZIP archives."
    }
}
