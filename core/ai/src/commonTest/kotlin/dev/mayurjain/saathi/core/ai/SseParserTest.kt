package dev.mayurjain.saathi.core.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SseParserTest {
    private fun parse(vararg lines: String): List<SseEvent> {
        val parser = SseParser()
        return lines.mapNotNull(parser::feed) + listOfNotNull(parser.finish())
    }

    @Test
    fun `event and data are returned on blank line`() {
        val events = parse("event: message_start", "data: {\"a\":1}", "")
        assertEquals(listOf(SseEvent("message_start", "{\"a\":1}")), events)
    }

    @Test
    fun `multi line data is joined with newlines`() {
        assertEquals(listOf(SseEvent(null, "one\ntwo")), parse("data: one", "data: two", ""))
    }

    @Test
    fun `comments and unknown fields are ignored`() {
        assertEquals(listOf(SseEvent(null, "x")), parse(": ping", "id: 7", "retry: 1000", "data: x", ""))
    }

    @Test
    fun `space after colon is optional and CRLF is handled`() {
        assertEquals(listOf(SseEvent("e", "x")), parse("event:e\r", "data:x\r", "\r"))
    }

    @Test
    fun `last event without trailing blank line is flushed by finish`() {
        assertEquals(listOf(SseEvent(null, "[DONE]")), parse("data: [DONE]"))
    }

    @Test
    fun `blank lines without data produce nothing`() {
        val parser = SseParser()
        assertNull(parser.feed(""))
        assertNull(parser.feed("event: lonely"))
        assertNull(parser.feed(""))
    }
}
