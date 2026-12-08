package dev.mayurjain.saathi.core.ai

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GeminiProviderTest {

    private val stream = """
        data: {"candidates":[{"content":{"parts":[{"text":"Planning...","thought":true}],"role":"model"}}]}

        data: {"candidates":[{"content":{"parts":[{"text":"Chai "}],"role":"model"}}]}

        data: {"candidates":[{"content":{"parts":[{"text":"is life."}],"role":"model"},"finishReason":"STOP"}],"usageMetadata":{"totalTokenCount":9}}

    """.trimIndent()

    @Test
    fun `streams text, skips thought parts and stops on STOP`() = runTest {
        val events = GeminiProvider(RecordingClient { sse(stream) }.client).collect(request(ProviderKind.Gemini))
        assertEquals("Chai is life.", events.text())
        assertEquals(StreamEvent.Done(StopReason.Complete), events.last())
    }

    @Test
    fun `builds the streaming url, key header and contents`() = runTest {
        val http = RecordingClient { sse(stream) }
        GeminiProvider(http.client).collect(
            request(ProviderKind.Gemini, system = "Be kind", turns = arrayOf(ChatTurn(Role.User, "Hi"), ChatTurn(Role.Assistant, "Hello"))),
        )
        val sent = http.requests.single()
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:streamGenerateContent?alt=sse",
            sent.url.toString(),
        )
        assertEquals("test-key", sent.headers["x-goog-api-key"])
        assertTrue("key" !in sent.url.parameters.names(), "key must not be in the URL")

        val body = sent.jsonBody()
        val roles = body["contents"]!!.jsonArray.map { it.jsonObject["role"]!!.jsonPrimitive.content }
        assertEquals(listOf("user", "model"), roles)
        val system = body["systemInstruction"]!!.jsonObject["parts"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content
        assertEquals("Be kind", system)
    }

    @Test
    fun `safety stop and blocked prompt are refusals`() = runTest {
        val safety = """data: {"candidates":[{"finishReason":"SAFETY"}]}""" + "\n\n"
        assertEquals(
            StreamEvent.Done(StopReason.Refused),
            GeminiProvider(RecordingClient { sse(safety) }.client).collect(request(ProviderKind.Gemini)).last(),
        )
        val blocked = """data: {"promptFeedback":{"blockReason":"SAFETY"}}""" + "\n\n"
        assertEquals(
            StreamEvent.Done(StopReason.Refused),
            GeminiProvider(RecordingClient { sse(blocked) }.client).collect(request(ProviderKind.Gemini)).last(),
        )
    }

    @Test
    fun `invalid key and error bodies map to typed errors`() = runTest {
        val body = """[{"error":{"code":400,"message":"API key not valid.","status":"INVALID_ARGUMENT"}}]"""
        val error = assertFailsWith<AiError.Server> {
            GeminiProvider(RecordingClient { json(body, HttpStatusCode.BadRequest) }.client).collect(request(ProviderKind.Gemini))
        }
        assertEquals("API key not valid.", error.message)

        assertFailsWith<AiError.InvalidKey> {
            GeminiProvider(RecordingClient { json("{}", HttpStatusCode.Forbidden) }.client).collect(request(ProviderKind.Gemini))
        }
    }
}
