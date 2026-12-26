package dev.keychat.data

import kotlinx.serialization.Serializable

@Serializable
enum class Role { USER, MODEL }

@Serializable
data class Message(val role: Role, val text: String, val files: List<Attachment> = emptyList()) {
    /** Текст разом із вмістом текстових файлів, як його бачить модель. */
    val prompt: String get() = files.filter { it.isText }
        .joinToString("") { "Файл ${it.name}:\n${it.data}\n\n" } + text
}

@Serializable
data class Chat(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val messages: List<Message> = emptyList(),
)

enum class ProviderType(val label: String, val defaultBaseUrl: String, val defaultModel: String) {
    GEMINI("Gemini", "https://generativelanguage.googleapis.com/v1beta", "gemini-2.5-flash"),
    OPENAI("OpenAI-сумісний", "https://api.openai.com/v1", "gpt-4o-mini"),
}

data class ProviderConfig(
    val type: ProviderType,
    val baseUrl: String,
    val model: String,
    val apiKey: String,
) {
    // Ключ обов'язковий лише для офіційних адрес; власний сервер може працювати без нього
    val keyMissing: Boolean get() = apiKey.isBlank() && baseUrl == type.defaultBaseUrl
}
