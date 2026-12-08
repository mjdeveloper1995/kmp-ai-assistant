package dev.mayurjain.saathi.core.ai

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.preparePost
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.readLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.channelFlow
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal val AiJson = Json { ignoreUnknownKeys = true }

/**
 * POSTs a request and turns the Server-Sent Events response into [StreamEvent]s.
 * [onEvent] returns what to emit for each SSE event, or throws an [AiError].
 * A [StreamEvent.Done] from [onEvent] ends the stream early.
 *
 * This is a channelFlow, not a plain flow: Ktor may run the `execute` block in
 * another coroutine (it does on Kotlin/Native), and a plain flow would then fail
 * with a flow invariant violation.
 */
internal fun HttpClient.sseStream(
    kind: ProviderKind,
    model: String,
    url: String,
    build: HttpRequestBuilder.() -> Unit,
    onEvent: (SseEvent) -> List<StreamEvent>,
): Flow<StreamEvent> = channelFlow {
    try {
        preparePost(url, build).execute { response ->
            if (!response.status.isSuccess()) throw response.toAiError(kind, model)
            val channel = response.bodyAsChannel()
            val parser = SseParser()
            while (true) {
                val line = channel.readLine() ?: break
                val event = parser.feed(line) ?: continue
                if (emitAll(onEvent(event))) return@execute
            }
            parser.finish()?.let { if (emitAll(onEvent(it))) return@execute }
            // Stream ended without an explicit stop: treat what we have as complete.
            send(StreamEvent.Done(StopReason.Complete))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: AiError) {
        throw e
    } catch (e: HttpRequestTimeoutException) {
        throw AiError.Offline(e)
    } catch (e: IOException) {
        throw AiError.Offline(e)
    }
}

/** Emits events; returns true once a Done has been emitted. */
private suspend fun ProducerScope<StreamEvent>.emitAll(events: List<StreamEvent>): Boolean {
    for (event in events) {
        send(event)
        if (event is StreamEvent.Done) return true
    }
    return false
}

internal suspend fun HttpResponse.toAiError(kind: ProviderKind, model: String): AiError {
    val body = runCatching { bodyAsText() }.getOrNull()
    val detail = body?.let(::extractErrorMessage)
    return when (status.value) {
        401, 403 -> AiError.InvalidKey(kind)
        404 -> AiError.ModelNotFound(model)
        429 -> AiError.RateLimited(headers[HttpHeaders.RetryAfter]?.trim()?.toLongOrNull())
        else -> AiError.Server(status.value, detail)
    }
}

/** Pulls `error.message` (or a top-level `message`) out of a JSON or JSON-array error body. */
internal fun extractErrorMessage(body: String): String? = runCatching {
    val element = AiJson.parseToJsonElement(body)
    val obj = when (element) {
        is JsonObject -> element
        else -> (element as kotlinx.serialization.json.JsonArray).first().jsonObject
    }
    val error = obj["error"]
    when (error) {
        is JsonObject -> error["message"]?.jsonPrimitive?.contentOrNull
        null -> obj["message"]?.jsonPrimitive?.contentOrNull
        else -> error.jsonPrimitive.contentOrNull
    }
}.getOrNull()?.takeIf { it.isNotBlank() }

internal fun String.trimSlash() = trimEnd('/')
