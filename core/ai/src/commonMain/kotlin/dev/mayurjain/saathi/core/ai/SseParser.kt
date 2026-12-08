package dev.mayurjain.saathi.core.ai

/** One Server-Sent Event: `event:` name (if any) and the joined `data:` lines. */
data class SseEvent(val event: String?, val data: String)

/**
 * Incremental Server-Sent Events parser (https://html.spec.whatwg.org/multipage/server-sent-events.html).
 *
 * Feed it lines as they arrive; it returns a complete event when it sees the blank line
 * that ends one. Handles multi-line `data:`, comments (`: ping`) and the optional space after the colon.
 */
class SseParser {
    private var event: String? = null
    private val data = StringBuilder()
    private var hasData = false

    fun feed(rawLine: String): SseEvent? {
        val line = rawLine.removeSuffix("\r")
        if (line.isEmpty()) return flush()
        if (line.startsWith(":")) return null

        val colon = line.indexOf(':')
        val field = if (colon == -1) line else line.substring(0, colon)
        var value = if (colon == -1) "" else line.substring(colon + 1)
        if (value.startsWith(" ")) value = value.substring(1)

        when (field) {
            "event" -> event = value
            "data" -> {
                if (hasData) data.append('\n')
                data.append(value)
                hasData = true
            }
        }
        return null
    }

    /** Call at end of stream: some servers don't send the final blank line. */
    fun finish(): SseEvent? = flush()

    private fun flush(): SseEvent? {
        val result = if (hasData) SseEvent(event, data.toString()) else null
        event = null
        data.clear()
        hasData = false
        return result
    }
}
