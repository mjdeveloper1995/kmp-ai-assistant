package dev.mayurjain.saathi.core.ai

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DemoAndPromptsTest {

    @Test
    fun `demo provider streams a full answer in many chunks`() = runTest {
        val events = DemoProvider(tokenDelayMillis = 0).collect(request(ProviderKind.Demo, turns = arrayOf(ChatTurn(Role.User, "Explain coroutines"))))
        assertTrue(events.size > 20)
        assertEquals(DemoProvider.answerFor("coroutines"), events.text())
        assertEquals(StreamEvent.Done(StopReason.Complete), events.last())
    }

    @Test
    fun `chunks keep whitespace so they join back exactly`() {
        val text = "Hello  world,\n\n```kotlin\nval x = 1\n```"
        assertEquals(text, DemoProvider.chunks(text).joinToString(""))
    }

    @Test
    fun `demo answers smart actions with the matching sample`() {
        val prompt = SmartAction.Translate.buildPrompt("Meeting is at 5")
        assertTrue(DemoProvider.answerFor(prompt).contains("नमस्ते"))
    }

    @Test
    fun `every smart action can be detected back from its prompt`() {
        for (action in SmartAction.entries) {
            val detected = SmartAction.detect(action.buildPrompt("  fun main() = println(1)  "))
            assertEquals(action, detected?.first, "for $action")
            assertEquals("fun main() = println(1)", detected?.second, "for $action")
        }
        assertNull(SmartAction.detect("Just a normal question"))
    }

    @Test
    fun `titles come from the first meaningful line`() {
        assertEquals("Explain Kotlin coroutines like I'm new", ChatTitles.fromFirstMessage("explain **Kotlin** coroutines like I'm new?"))
        assertEquals("Plan a 2 day trip to…", ChatTitles.fromFirstMessage("Plan a 2 day trip to Udaipur with my parents"))
        assertEquals(ChatTitles.NEW_CHAT, ChatTitles.fromFirstMessage("   \n  "))
        assertEquals("Summarize: The team shipped the new checkout…", ChatTitles.fromFirstMessage(SmartAction.Summarize.buildPrompt("The team shipped the new checkout early")))
        assertEquals("Explain code: val x = 1", ChatTitles.fromFirstMessage(SmartAction.ExplainCode.buildPrompt("val x = 1")))
    }

    @Test
    fun `config never prints the key`() {
        val text = ProviderConfig(ProviderKind.Anthropic, apiKey = "sk-ant-secret").toString()
        assertTrue("secret" !in text)
    }
}
