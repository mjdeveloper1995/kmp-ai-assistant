package dev.mayurjain.saathi.core.ai

object ChatTitles {
    const val NEW_CHAT = "New chat"
    private const val MAX_WORDS = 6
    private const val MAX_CHARS = 42

    /** A short title from the first message, e.g. "Explain Kotlin coroutines like I'm new". */
    fun fromFirstMessage(message: String): String {
        SmartAction.detect(message)?.let { (action, body) ->
            val rest = fromPlainText(body, capitalize = false)
            return if (rest == NEW_CHAT) action.label else "${action.label}: $rest"
        }
        return fromPlainText(message)
    }

    private fun fromPlainText(message: String, capitalize: Boolean = true): String {
        val firstLine = message.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("```") }
            ?: return NEW_CHAT
        val cleaned = firstLine
            .replace(Regex("[*_`#>\\[\\]]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('?', '.', '!', ':', ',')
        if (cleaned.isEmpty()) return NEW_CHAT
        val words = cleaned.split(' ')
        var title = words.take(MAX_WORDS).joinToString(" ")
        if (title.length > MAX_CHARS) title = title.take(MAX_CHARS).trimEnd() + "…"
        else if (words.size > MAX_WORDS) title += "…"
        return if (capitalize) title.replaceFirstChar { it.uppercaseChar() } else title
    }
}
