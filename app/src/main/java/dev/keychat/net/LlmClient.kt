package dev.keychat.net

import dev.keychat.data.Message
import dev.keychat.data.ProviderConfig
import dev.keychat.data.ProviderType
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

interface LlmClient {
    fun stream(config: ProviderConfig, system: String, history: List<Message>, tools: Boolean): Flow<String>
    suspend fun models(config: ProviderConfig): List<String>
}

fun llmClient(type: ProviderType, http: OkHttpClient, json: Json): LlmClient = when (type) {
    ProviderType.GEMINI -> GeminiClient(http, json)
    ProviderType.OPENAI -> OpenAiClient(http, json)
}
