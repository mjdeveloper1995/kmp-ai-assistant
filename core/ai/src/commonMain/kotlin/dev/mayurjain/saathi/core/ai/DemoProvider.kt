package dev.mayurjain.saathi.core.ai

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Works with no key and no network, so anyone can try the app (and the screenshots are reproducible).
 * Streams canned answers word by word, like a real model.
 */
class DemoProvider(private val tokenDelayMillis: Long = 18) : ChatProvider {

    override fun stream(request: ChatRequest): Flow<StreamEvent> = flow {
        val last = request.turns.lastOrNull { it.role == Role.User }?.text.orEmpty()
        for (chunk in chunks(answerFor(last))) {
            if (tokenDelayMillis > 0) delay(tokenDelayMillis)
            emit(StreamEvent.Delta(chunk))
        }
        emit(StreamEvent.Done(StopReason.Complete))
    }

    companion object {
        /** Splits text into word-sized chunks that keep their whitespace, so joining them gives the text back. */
        fun chunks(text: String): List<String> = Regex("\\S+\\s*|\\s+").findAll(text).map { it.value }.toList()

        fun answerFor(prompt: String): String {
            val action = SmartAction.detect(prompt)?.first
            val lower = prompt.lowercase()
            return when {
                action == SmartAction.Summarize -> SUMMARY
                action == SmartAction.Translate -> TRANSLATION
                action == SmartAction.FixGrammar -> GRAMMAR
                action == SmartAction.Professional -> PROFESSIONAL
                action == SmartAction.ExplainCode -> EXPLAIN_CODE
                action == SmartAction.Reply -> REPLY
                "coroutine" in lower -> COROUTINES
                "trip" in lower || "plan" in lower -> TRIP
                "hello" in lower || "hi" == lower.trim() || "namaste" in lower -> HELLO
                else -> FALLBACK
            }
        }

        private val HELLO = """
            Namaste! 👋 I'm **Saathi**, your pocket AI assistant.

            Right now I'm in **demo mode**, so my answers are pre-written. Add your own Claude, Gemini or OpenAI-compatible key in **Settings** and I'll answer anything.
        """.trimIndent()

        private val COROUTINES = """
            Think of a **coroutine** as a task that can *pause* without blocking the thread it runs on.

            ### The 3 things to know
            1. **`suspend` functions** can pause and resume later
            2. **Scopes** decide how long work lives (`viewModelScope` dies with the screen)
            3. **Dispatchers** decide *where* it runs: `Main`, `IO` or `Default`

            ```kotlin
            viewModelScope.launch {
                val user = repository.loadUser() // suspends, UI stays smooth
                _state.value = UiState.Ready(user)
            }
            ```

            > Rule of thumb: launch in a scope, switch threads with `withContext`, and never use `GlobalScope`.
        """.trimIndent()

        private val SUMMARY = """
            - The team shipped the **new checkout** two days early
            - Crash rate dropped from **1.8% to 0.4%** after the Compose rewrite
            - Payment failures on UPI are still the top support ticket
            - Next sprint focuses on offline mode and faster cold start

            **Key takeaway:** quality is up, and UPI reliability is the one thing to fix next.
        """.trimIndent()

        private val TRANSLATION = "नमस्ते! कल की मीटिंग शाम 5 बजे है। कृपया अपनी रिपोर्ट समय पर भेज दें।"

        private val GRAMMAR = "Hi team, I have attached the latest build. Please test it and share your feedback by Friday. Thanks!"

        private val PROFESSIONAL = """
            Hi Rahul,

            Thanks for the update. Could you please share the revised timeline by tomorrow? It will help us plan the release.

            Best regards,
            Mayur
        """.trimIndent()

        private val EXPLAIN_CODE = """
            This function **debounces** search input:

            1. `debounce(300)` waits until the user stops typing for 300 ms
            2. `distinctUntilChanged()` skips the call if the text didn't change
            3. `flatMapLatest` cancels the old search when a new one starts

            ⚠️ **One risk:** errors from `search()` will end the whole flow. Wrap it with `catch { }` so one failed request doesn't stop search for good.
        """.trimIndent()

        private val REPLY = "Thanks for reaching out! Tuesday at 4 PM works for me. I'll send a calendar invite shortly. 🙂"

        private val TRIP = """
            Here's a relaxed **2-day plan for Udaipur** 🏰

            **Day 1**
            - Morning: City Palace and Jagdish Temple
            - Evening: boat ride on Lake Pichola at sunset

            **Day 2**
            - Morning: Sajjangarh (Monsoon Palace)
            - Evening: Bagore Ki Haveli dance show

            Tip: book the sunset boat a day before, it fills up fast.
        """.trimIndent()

        private val FALLBACK = """
            I'm in **demo mode**, so I can only show a few sample answers. Try one of the smart actions below, or ask about *Kotlin coroutines*.

            To chat for real, open **Settings** and add a key for Claude or Gemini, or point me at a local model with Ollama.
        """.trimIndent()
    }
}
