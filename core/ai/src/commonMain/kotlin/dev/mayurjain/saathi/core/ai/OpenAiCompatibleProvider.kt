package dev.mayurjain.saathi.core.ai

import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Any server that speaks the `/chat/completions` streaming format:
 * Ollama and LM Studio on your laptop, OpenRouter, Groq, OpenAI and others.
 */
class OpenAiCompatibleProvider(private val client: HttpClient) : ChatProvider {

    override fun stream(request: ChatRequest): Flow<StreamEvent> {
        val config = request.config
        return client.sseStream(
            kind = config.kind,
            model = config.model,
            url = "${config.baseUrl.trimSlash()}/chat/completions",
            build = {
                if (config.apiKey.isNotBlank()) bearerAuth(config.apiKey)
                contentType(ContentType.Application.Json)
                setBody(requestBody(request).toString())
            },
            onEvent = ::parseEvent,
        )
    }

    internal fun requestBody(request: ChatRequest): JsonObject = buildJsonObject {
        put("model", request.config.model)
        put("stream", true)
        putJsonArray("messages") {
            request.systemPrompt?.takeIf { it.isNotBlank() }?.let { prompt ->
                addJsonObject {
                    put("role", "system")
                    put("content", prompt)
                }
            }
            for (turn in request.turns) addJsonObject {
                put("role", if (turn.role == Role.User) "user" else "assistant")
                put("content", turn.text)
            }
        }
    }

    internal fun parseEvent(event: SseEvent): List<StreamEvent> {
        if (event.data.trim() == "[DONE]") return listOf(StreamEvent.Done(StopReason.Complete))
        val json = runCatching { AiJson.parseToJsonElement(event.data).jsonObject }.getOrNull()
            ?: return emptyList()
        json["error"]?.let { throw AiError.Server(500, extractErrorMessage(event.data)) }

        val choice = json["choices"]?.jsonArray?.firstOrNull()?.jsonObject ?: return emptyList()
        val events = mutableListOf<StreamEvent>()
        val text = runCatching { choice["delta"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull }.getOrNull()
        if (!text.isNullOrEmpty()) events += StreamEvent.Delta(text)
        when (runCatching { choice["finish_reason"]?.jsonPrimitive?.contentOrNull }.getOrNull()) {
            "length" -> events += StreamEvent.Done(StopReason.MaxTokens)
            "content_filter" -> events += StreamEvent.Done(StopReason.Refused)
            else -> Unit // "stop" is followed by [DONE]
        }
        return events
    }
}
