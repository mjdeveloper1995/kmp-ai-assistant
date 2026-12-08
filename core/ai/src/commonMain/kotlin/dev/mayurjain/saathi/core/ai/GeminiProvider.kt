package dev.mayurjain.saathi.core.ai

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject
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

/**
 * Google Gemini via `streamGenerateContent?alt=sse`.
 * https://ai.google.dev/api/generate-content
 */
class GeminiProvider(private val client: HttpClient) : ChatProvider {

    override fun stream(request: ChatRequest): Flow<StreamEvent> {
        val config = request.config
        if (config.apiKey.isBlank()) throw AiError.MissingKey(config.kind)
        val model = config.model.removePrefix("models/").encodeURLPathPart()
        return client.sseStream(
            kind = config.kind,
            model = config.model,
            url = "${config.baseUrl.trimSlash()}/v1beta/models/$model:streamGenerateContent?alt=sse",
            build = {
                header("x-goog-api-key", config.apiKey)
                contentType(ContentType.Application.Json)
                setBody(requestBody(request).toString())
            },
            onEvent = ::parseEvent,
        )
    }

    internal fun requestBody(request: ChatRequest): JsonObject = buildJsonObject {
        request.systemPrompt?.takeIf { it.isNotBlank() }?.let { prompt ->
            putJsonObject("systemInstruction") {
                putJsonArray("parts") { addJsonObject { put("text", prompt) } }
            }
        }
        putJsonArray("contents") {
            for (turn in request.turns) addJsonObject {
                put("role", if (turn.role == Role.User) "user" else "model")
                putJsonArray("parts") { addJsonObject { put("text", turn.text) } }
            }
        }
        putJsonObject("generationConfig") { put("maxOutputTokens", request.maxTokens) }
    }

    internal fun parseEvent(event: SseEvent): List<StreamEvent> {
        val json = runCatching { AiJson.parseToJsonElement(event.data).jsonObject }.getOrNull()
            ?: return emptyList()
        json["error"]?.let { throw AiError.Server(500, extractErrorMessage(event.data)) }

        val blocked = json["promptFeedback"]?.jsonObject?.get("blockReason")?.jsonPrimitive?.contentOrNull
        if (blocked != null) return listOf(StreamEvent.Done(StopReason.Refused))

        val candidate = json["candidates"]?.jsonArray?.firstOrNull()?.jsonObject ?: return emptyList()
        val events = mutableListOf<StreamEvent>()
        candidate["content"]?.jsonObject?.get("parts")?.jsonArray?.forEach { part ->
            val obj = part.jsonObject
            if (obj["thought"]?.jsonPrimitive?.booleanOrNull == true) return@forEach
            val text = obj["text"]?.jsonPrimitive?.contentOrNull
            if (!text.isNullOrEmpty()) events += StreamEvent.Delta(text)
        }
        when (candidate["finishReason"]?.jsonPrimitive?.contentOrNull) {
            null, "FINISH_REASON_UNSPECIFIED" -> Unit
            "STOP" -> events += StreamEvent.Done(StopReason.Complete)
            "MAX_TOKENS" -> events += StreamEvent.Done(StopReason.MaxTokens)
            else -> events += StreamEvent.Done(StopReason.Refused) // SAFETY, RECITATION, BLOCKLIST...
        }
        return events
    }
}
