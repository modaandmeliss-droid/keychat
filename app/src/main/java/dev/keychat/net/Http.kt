package dev.keychat.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request

class ApiException(message: String) : Exception(message)

internal val JSON_BODY = "application/json; charset=utf-8".toMediaType()

internal fun Json.errorText(code: Int, body: String): String {
    val message = runCatching {
        parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
    }.getOrNull()
    return "HTTP $code: ${message ?: body.take(300)}"
}

internal suspend fun OkHttpClient.fetchText(request: Request, json: Json): String =
    withContext(Dispatchers.IO) {
        newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(json.errorText(response.code, text))
            text
        }
    }

// Читає SSE-потік рядок за рядком; extract витягує шматок тексту з кожної події
internal fun OkHttpClient.sseFlow(
    request: Request,
    json: Json,
    extract: (JsonObject) -> String?,
): Flow<String> = flow {
    val call = newCall(request)
    val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { call.cancel() }
    try {
        call.execute().use { response ->
            if (!response.isSuccessful) {
                throw ApiException(json.errorText(response.code, response.body?.string().orEmpty()))
            }
            val source = response.body?.source() ?: return@use
            while (true) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val payload = line.substring(5).trim()
                if (payload == "[DONE]") break
                val event = runCatching { json.parseToJsonElement(payload).jsonObject }.getOrNull() ?: continue
                extract(event)?.takeIf { it.isNotEmpty() }?.let { emit(it) }
            }
        }
    } finally {
        cancelHandle?.dispose()
    }
}.flowOn(Dispatchers.IO)
