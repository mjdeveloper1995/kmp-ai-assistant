package dev.mayurjain.saathi.core.ai

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Claude via the Messages API with `stream: true`.
 * https://platform.claude.com/docs/en/build-with-claude/streaming
 */
class AnthropicProvider(private val client: HttpClient) : ChatProvider {

    override fun stream(request: ChatRequest): Flow<StreamEvent> {
        val config = request.config
        if (config.apiKey.isBlank()) throw AiError.MissingKey(config.kind)
        val fallbacks = supportsServerFallbacks(config.model)
        return client.sseStream(
            kind = config.kind,
            model = config.model,
            url = "${config.baseUrl.trimSlash()}/v1/messages",
            build = {
                header("x-api-key", config.apiKey)
                header("anthropic-version", API_VERSION)
                if (fallbacks) header("anthropic-beta", FALLBACK_BETA)
                contentType(ContentType.Application.Json)
                setBody(requestBody(request, fallbacks).toString())
            },
            onEvent = ::parseEvent,
        )
    }

    internal fun requestBody(request: ChatRequest, fallbacks: Boolean): JsonObject = buildJsonObject {
        put("model", request.config.model)
        put("max_tokens", request.maxTokens)
        put("stream", true)
        request.systemPrompt?.takeIf { it.isNotBlank() }?.let { put("system", it) }
        // If a refusal hits on the chosen model, let the API retry on the right fallback for us.
        if (fallbacks) put("fallbacks", "default")
        putJsonArray("messages") {
            for (turn in request.turns) addJsonObject {
                put("role", if (turn.role == Role.User) "user" else "assistant")
                put("content", turn.text)
            }
        }
    }

    internal fun parseEvent(event: SseEvent): List<StreamEvent> {
        val json = runCatching { AiJson.parseToJsonElement(event.data).jsonObject }.getOrNull()
            ?: return emptyList()
        return when (json["type"]?.jsonPrimitive?.contentOrNull) {
            "content_block_delta" -> {
                val delta = json["delta"]?.jsonObject ?: return emptyList()
                // Only visible text; thinking deltas are not shown in a chat bubble.
                if (delta["type"]?.jsonPrimitive?.contentOrNull != "text_delta") return emptyList()
                val text = delta["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (text.isEmpty()) emptyList() else listOf(StreamEvent.Delta(text))
            }
            "message_delta" -> {
                when (json["delta"]?.jsonObject?.get("stop_reason")?.jsonPrimitive?.contentOrNull) {
                    "max_tokens" -> listOf(StreamEvent.Done(StopReason.MaxTokens))
                    "refusal" -> listOf(StreamEvent.Done(StopReason.Refused))
                    else -> emptyList()
                }
            }
            "message_stop" -> listOf(StreamEvent.Done(StopReason.Complete))
            "error" -> {
                val error = json["error"]?.jsonObject
                val type = error?.get("type")?.jsonPrimitive?.contentOrNull
                val message = error?.get("message")?.jsonPrimitive?.contentOrNull
                throw when (type) {
                    "rate_limit_error" -> AiError.RateLimited(null)
                    "overloaded_error" -> AiError.Server(529, message ?: "Claude is overloaded, try again in a moment")
                    else -> AiError.Server(500, message)
                }
            }
            else -> emptyList() // message_start, content_block_start/stop, ping
        }
    }

    companion object {
        const val API_VERSION = "2026-10-21"
        const val FALLBACK_BETA = "server-side-fallback-2026-07-01"

        /** Server-side refusal fallbacks exist on the current Opus, Sonnet and Fable models only. */
        internal fun supportsServerFallbacks(model: String): Boolean =
            model == "claude-sonnet-5-5" || model.startsWith("claude-opus-5") || model.startsWith("claude-fable-5")
    }
}
