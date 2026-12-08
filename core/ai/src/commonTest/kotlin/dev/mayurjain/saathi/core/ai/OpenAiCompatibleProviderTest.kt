package dev.mayurjain.saathi.core.ai

import io.ktor.http.HttpHeaders
import io.ktor.utils.io.errors.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class OpenAiCompatibleProviderTest {

    private val stream = """
        data: {"id":"1","choices":[{"index":0,"delta":{"role":"assistant","content":""}}]}

        data: {"id":"1","choices":[{"index":0,"delta":{"content":"Ollama "}}]}

        data: {"id":"1","choices":[{"index":0,"delta":{"content":"says hi"},"finish_reason":null}]}

        data: {"id":"1","choices":[{"index":0,"delta":{},"finish_reason":"stop"}]}

        data: [DONE]

    """.trimIndent()

    @Test
    fun `streams deltas until DONE`() = runTest {
        val events = OpenAiCompatibleProvider(RecordingClient { sse(stream) }.client)
            .collect(request(ProviderKind.OpenAiCompatible, key = ""))
        assertEquals("Ollama says hi", events.text())
        assertEquals(StreamEvent.Done(StopReason.Complete), events.last())
    }

    @Test
    fun `local servers need no key and the system prompt goes first`() = runTest {
        val http = RecordingClient { sse(stream) }
        OpenAiCompatibleProvider(http.client).collect(request(ProviderKind.OpenAiCompatible, key = "", system = "Short answers"))
        val sent = http.requests.single()
        assertEquals("http://localhost:11434/v1/chat/completions", sent.url.toString())
        assertNull(sent.headers[HttpHeaders.Authorization])
        val messages = sent.jsonBody()["messages"]!!.jsonArray
        assertEquals("system", messages[0].jsonObject["role"]!!.jsonPrimitive.content)
        assertEquals("user", messages[1].jsonObject["role"]!!.jsonPrimitive.content)
    }

    @Test
    fun `hosted servers get a bearer token`() = runTest {
        val http = RecordingClient { sse(stream) }
        OpenAiCompatibleProvider(http.client).collect(request(ProviderKind.OpenAiCompatible, key = "sk-123"))
        assertEquals("Bearer sk-123", http.requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun `length finish reason is max tokens`() = runTest {
        val body = """data: {"choices":[{"delta":{"content":"a"},"finish_reason":"length"}]}""" + "\n\n"
        val events = OpenAiCompatibleProvider(RecordingClient { sse(body) }.client)
            .collect(request(ProviderKind.OpenAiCompatible))
        assertEquals(StreamEvent.Done(StopReason.MaxTokens), events.last())
    }

    @Test
    fun `connection failure is reported as offline`() = runTest {
        val http = RecordingClient { throw IOException("Connection refused") }
        assertFailsWith<AiError.Offline> {
            OpenAiCompatibleProvider(http.client).collect(request(ProviderKind.OpenAiCompatible))
        }
    }
}
