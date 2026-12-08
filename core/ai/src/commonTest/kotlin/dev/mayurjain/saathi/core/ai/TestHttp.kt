package dev.mayurjain.saathi.core.ai

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** A MockEngine-backed client that records every request it gets. */
class RecordingClient(
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
) {
    val requests = mutableListOf<HttpRequestData>()
    val client = createAiHttpClient(
        MockEngine { request ->
            requests += request
            handler(request)
        },
    )
}

fun MockRequestHandleScope.sse(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
    respond(body, status, headersOf(HttpHeaders.ContentType, "text/event-stream"))

fun MockRequestHandleScope.json(body: String, status: HttpStatusCode, vararg headers: Pair<String, String>) =
    respond(
        body,
        status,
        headersOf(*(headers.map { it.first to listOf(it.second) } + (HttpHeaders.ContentType to listOf("application/json"))).toTypedArray()),
    )

fun HttpRequestData.jsonBody(): JsonObject {
    val text = when (val content = body) {
        is OutgoingContent.ByteArrayContent -> content.bytes().decodeToString()
        else -> error("Unexpected body type ${content::class}")
    }
    return AiJson.parseToJsonElement(text).jsonObject
}

fun List<StreamEvent>.text() = filterIsInstance<StreamEvent.Delta>().joinToString("") { it.text }

suspend fun ChatProvider.collect(request: ChatRequest) = stream(request).toList()

fun request(kind: ProviderKind, key: String = "test-key", system: String? = null, vararg turns: ChatTurn) =
    ChatRequest(
        config = ProviderConfig(kind = kind, apiKey = key),
        turns = turns.toList().ifEmpty { listOf(ChatTurn(Role.User, "Hi")) },
        systemPrompt = system,
    )

