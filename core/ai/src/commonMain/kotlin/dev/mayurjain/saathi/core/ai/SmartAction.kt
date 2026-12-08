package dev.mayurjain.saathi.core.ai

/**
 * One-tap prompts for everyday jobs. The user pastes text, picks an action,
 * and the action wraps the text in a clear instruction.
 */
enum class SmartAction(val label: String, val emoji: String, val hint: String) {
    Summarize("Summarize", "📝", "Paste an article, email or notes"),
    Translate("Translate", "🌐", "Paste text to translate to Hindi"),
    FixGrammar("Fix grammar", "✅", "Paste text to clean up"),
    Professional("Make it professional", "💼", "Paste a message to polish"),
    ExplainCode("Explain code", "🧑‍💻", "Paste a code snippet"),
    Reply("Draft a reply", "💬", "Paste the message you got"),
    ;

    fun buildPrompt(input: String): String {
        val text = input.trim()
        return when (this) {
            Summarize -> "Summarize the text below in 3 to 5 short bullet points, then one line with the key takeaway.\n\n$text"
            Translate -> "Translate the text below to Hindi. Keep names, numbers and technical terms as they are. Reply with only the translation.\n\n$text"
            FixGrammar -> "Fix the grammar and spelling of the text below. Keep my tone and meaning. Reply with only the corrected text.\n\n$text"
            Professional -> "Rewrite the message below so it sounds clear, polite and professional, but still friendly. Reply with only the rewritten message.\n\n$text"
            ExplainCode -> "Explain what this code does, step by step, for a junior developer. Point out any bugs or risks at the end.\n\n```\n$text\n```"
            Reply -> "Draft a short, friendly reply to the message below. Reply with only the draft.\n\n$text"
        }
    }

    companion object {
        /** Finds which action produced a stored prompt, so the chat can show a chip instead of the full instruction. */
        fun detect(prompt: String): Pair<SmartAction, String>? {
            for (action in entries) {
                val prefix = action.buildPrompt("").removeSuffix("```\n\n```").trimEnd()
                if (prompt.startsWith(prefix)) {
                    val body = prompt.removePrefix(prefix).trim().removePrefix("```").removeSuffix("```").trim()
                    return action to body
                }
            }
            return null
        }
    }
}
