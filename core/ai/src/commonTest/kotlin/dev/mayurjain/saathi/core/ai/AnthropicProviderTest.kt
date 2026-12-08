package dev.mayurjain.saathi.core.ai

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.int
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnthropicProviderTest {

    private val stream = """
        event: message_start
        data: {"type":"message_start","message":{"id":"msg_1","type":"message","role":"assistant","content":[]}}

        event: content_block_start
        data: {"type":"content_block_start","index":0,"content_block":{"type":"thinking","thinking":""}}

        event: content_block_delta
        data: {"type":"content_block_delta","index":0,"delta":{"type":"thinking_delta","thinking":""}}

        event: ping
        data: {"type": "ping"}

        event: content_block_delta
        data: {"type":"content_block_delta","index":1,"delta":{"type":"text_delta","text":"Hello"}}

        event: content_block_delta
        data: {"type":"content_block_delta","index":1,"delta":{"type":"text_delta","text":", Mayur!"}}

        event: message_delta
        data: {"type":"message_delta","delta":{"stop_reason":"end_turn"},"usage":{"output_tokens":5}}

        event: message_stop
        data: {"type":"message_stop"}

    """.trimIndent()

    @Test
    fun `streams text deltas and ignores thinking and pings`() = runTest {
        val http = RecordingClient { sse(stream) }
        val events = AnthropicProvider(http.client).collect(request(ProviderKind.Anthropic))

        assertEquals("Hello, Mayur!", events.text())
        assertEquals(StreamEvent.Done(StopReason.Complete), events.last())
    }

    @Test
    fun `sends key, version header and messages`() = runTest {
        val http = RecordingClient { sse(stream) }
        AnthropicProvider(http.client).collect(
            request(
                ProviderKind.Anthropic,
                system = "Be brief",
                turns = arrayOf(ChatTurn(Role.User, "Hi"), ChatTurn(Role.Assistant, "Hello"), ChatTurn(Role.User, "Bye")),
            ),
        )

        val sent = http.requests.single()
        assertEquals("https://api.anthropic.com/v1/messages", sent.url.toString())
        assertEquals("test-key", sent.headers["x-api-key"])
        assertEquals(AnthropicProvider.API_VERSION, sent.headers["anthropic-version"])
        assertEquals(AnthropicProvider.FALLBACK_BETA, sent.headers["anthropic-beta"])

        val body = sent.jsonBody()
        assertEquals("claude-opus-5-5", body["model"]!!.jsonPrimitive.content)
        assertEquals("Be brief", body["system"]!!.jsonPrimitive.content)
        assertEquals("default", body["fallbacks"]!!.jsonPrimitive.content)
        assertEquals(64_000, body["max_tokens"]!!.jsonPrimitive.int)
        assertFalse("temperature" in body, "sampling params are rejected by the current API version")
        val roles = body["messages"]!!.jsonArray.map { it.jsonObject["role"]!!.jsonPrimitive.content }
        assertEquals(listOf("user", "assistant", "user"), roles)
    }

    @Test
    fun `fallbacks are only sent for models that support them`() {
        assertTrue(AnthropicProvider.supportsServerFallbacks("claude-opus-5-5"))
        assertTrue(AnthropicProvider.supportsServerFallbacks("claude-sonnet-5-5"))
        assertFalse(AnthropicProvider.supportsServerFallbacks("claude-haiku-5-5"))
        assertFalse(AnthropicProvider.supportsServerFallbacks("claude-haiku-4-5"))
    }

    @Test
    fun `missing key fails before any network call`() = runTest {
        val http = RecordingClient { sse(stream) }
        assertFailsWith<AiError.MissingKey> { AnthropicProvider(http.client).collect(request(ProviderKind.Anthropic, key = "")) }
        assertTrue(http.requests.isEmpty())
    }

    @Test
    fun `refusal and max tokens stop reasons are reported`() = runTest {
        val refusal = """
            data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"Sorry"}}

            data: {"type":"message_delta","delta":{"stop_reason":"refusal"}}

        """.trimIndent()
        val events = AnthropicProvider(RecordingClient { sse(refusal) }.client).collect(request(ProviderKind.Anthropic))
        assertEquals(StreamEvent.Done(StopReason.Refused), events.last())

        val long = """data: {"type":"message_delta","delta":{"stop_reason":"max_tokens"}}""" + "\n\n"
        val events2 = AnthropicProvider(RecordingClient { sse(long) }.client).collect(request(ProviderKind.Anthropic))
        assertEquals(StreamEvent.Done(StopReason.MaxTokens), events2.last())
    }

    @Test
    fun `http errors map to typed errors`() = runTest {
        suspend fun errorFor(status: HttpStatusCode, body: String, vararg headers: Pair<String, String>): AiError {
            val http = RecordingClient { json(body, status, *headers) }
            return assertFailsWith<AiError> { AnthropicProvider(http.client).collect(request(ProviderKind.Anthropic)) }
        }
        val err = """{"type":"error","error":{"type":"x","message":"Nope"}}"""
        assertTrue(errorFor(HttpStatusCode.Unauthorized, err) is AiError.InvalidKey)
        assertTrue(errorFor(HttpStatusCode.NotFound, err) is AiError.ModelNotFound)
        val limited = errorFor(HttpStatusCode.TooManyRequests, err, "Retry-After" to "12")
        assertEquals(12L, (limited as AiError.RateLimited).retryAfterSeconds)
        val bad = errorFor(HttpStatusCode.BadRequest, err) as AiError.Server
        assertEquals(400, bad.code)
        assertEquals("Nope", bad.message)
    }

    @Test
    fun `error event in the middle of a stream is thrown`() = runTest {
        val body = """
            data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"Hal"}}

            event: error
            data: {"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}

        """.trimIndent()
        val error = assertFailsWith<AiError.Server> {
            AnthropicProvider(RecordingClient { sse(body) }.client).collect(request(ProviderKind.Anthropic))
        }
        assertEquals(529, error.code)
    }
}
