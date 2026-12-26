package dev.keychat.net

import dev.keychat.data.Message
import dev.keychat.data.ProviderConfig
import dev.keychat.data.Role
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class GeminiClient(private val http: OkHttpClient, private val json: Json) : LlmClient {

    override fun stream(config: ProviderConfig, system: String, history: List<Message>, tools: Boolean): Flow<String> {
        val body = buildJsonObject {
            if (system.isNotBlank()) {
                putJsonObject("systemInstruction") {
                    putJsonArray("parts") { addJsonObject { put("text", system) } }
                }
            }
            if (tools) putJsonArray("tools") {
                addJsonObject { putJsonObject("google_search") {} }
                addJsonObject { putJsonObject("code_execution") {} }
                addJsonObject { putJsonObject("url_context") {} }
            }
            putJsonArray("contents") {
                for (message in history) {
                    addJsonObject {
                        put("role", if (message.role == Role.USER) "user" else "model")
                        putJsonArray("parts") {
                            for (file in message.files.filterNot { it.isText }) addJsonObject {
                                putJsonObject("inlineData") { put("mimeType", file.mime); put("data", file.data) }
                            }
                            if (message.prompt.isNotEmpty()) addJsonObject { put("text", message.prompt) }
                        }
                    }
                }
            }
        }
        val request = Request.Builder()
            .url("${config.baseUrl.trimEnd('/')}/models/${config.model.removePrefix("models/")}:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", config.apiKey)
            .header("Accept", "text/event-stream")
            .post(body.toString().toRequestBody(JSON_BODY))
            .build()

        return http.sseFlow(request, json) { event ->
            event["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray
                ?.filter { it.jsonObject["thought"]?.jsonPrimitive?.booleanOrNull != true }
                ?.joinToString("") { element ->
                    val part = element.jsonObject
                    val code = part["executableCode"]?.jsonObject?.get("code")?.jsonPrimitive?.contentOrNull
                    val output = part["codeExecutionResult"]?.jsonObject?.get("output")?.jsonPrimitive?.contentOrNull
                    when {
                        code != null -> "\n```python\n$code\n```\n"
                        output != null -> "\n```\n$output\n```\n"
                        else -> part["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    }
                }
        }
    }

    override suspend fun models(config: ProviderConfig): List<String> {
        val request = Request.Builder()
            .url("${config.baseUrl.trimEnd('/')}/models?pageSize=1000")
            .header("x-goog-api-key", config.apiKey)
            .build()
        val text = http.fetchText(request, json)
        return json.parseToJsonElement(text).jsonObject["models"]?.jsonArray.orEmpty()
            .map { it.jsonObject }
            .filter { model ->
                model["supportedGenerationMethods"]?.jsonArray
                    ?.any { it.jsonPrimitive.content == "generateContent" } == true
            }
            .mapNotNull { it["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/") }
    }
}
