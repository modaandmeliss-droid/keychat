package dev.keychat.net

import kotlinx.serialization.json.putJsonObject
import dev.keychat.data.Message
import dev.keychat.data.ProviderConfig
import dev.keychat.data.Role
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class OpenAiClient(private val http: OkHttpClient, private val json: Json) : LlmClient {

    override fun stream(config: ProviderConfig, system: String, history: List<Message>, tools: Boolean): Flow<String> {
        val body = buildJsonObject {
            put("model", config.model)
            put("stream", true)
            putJsonArray("messages") {
                if (system.isNotBlank()) {
                    addJsonObject {
                        put("role", "system")
                        put("content", system)
                    }
                }
                for (message in history) {
                    addJsonObject {
                        put("role", if (message.role == Role.USER) "user" else "assistant")
                        val binary = message.files.filterNot { it.isText }
                        if (binary.isEmpty()) put("content", message.prompt)
                        else putJsonArray("content") {
                            addJsonObject { put("type", "text"); put("text", message.prompt) }
                            for (file in binary) addJsonObject {
                                val url = "data:${file.mime};base64,${file.data}"
                                if (file.mime.startsWith("image/")) {
                                    put("type", "image_url")
                                    putJsonObject("image_url") { put("url", url) }
                                } else {
                                    put("type", "file")
                                    putJsonObject("file") { put("filename", file.name); put("file_data", url) }
                                }
                            }
                        }
                    }
                }
            }
        }
        val request = authorized(config, "/chat/completions")
            .header("Accept", "text/event-stream")
            .post(body.toString().toRequestBody(JSON_BODY))
            .build()

        return http.sseFlow(request, json) { event ->
            event["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("delta")?.jsonObject
                ?.get("content")?.jsonPrimitive?.contentOrNull
        }
    }

    override suspend fun models(config: ProviderConfig): List<String> {
        val text = http.fetchText(authorized(config, "/models").build(), json)
        return json.parseToJsonElement(text).jsonObject["data"]?.jsonArray.orEmpty()
            .mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
            .sorted()
    }

    private fun authorized(config: ProviderConfig, path: String): Request.Builder {
        val builder = Request.Builder().url(config.baseUrl.trimEnd('/') + path)
        if (config.apiKey.isNotBlank()) builder.header("Authorization", "Bearer ${config.apiKey}")
        return builder
    }
}
