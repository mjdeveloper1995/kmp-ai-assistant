package dev.mayurjain.saathi

import dev.mayurjain.saathi.core.ai.AiError
import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.ai.Role
import dev.mayurjain.saathi.core.ai.SmartAction
import dev.mayurjain.saathi.core.ai.StopReason
import dev.mayurjain.saathi.core.ai.StreamEvent
import dev.mayurjain.saathi.core.data.AppSettings
import dev.mayurjain.saathi.core.data.MessageStatus
import dev.mayurjain.saathi.feature.chat.ChatViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private val chats = FakeChatRepository()
    private val settings = FakeSettingsRepository()
    private val provider = ScriptedProvider()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(id: Long? = null): ChatViewModel {
        val vm = ChatViewModel(id, chats, settings, provider)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test
    fun `sending creates a chat, saves the question and streams the answer`() = runTest {
        val vm = viewModel()
        vm.onInputChange("Explain Kotlin coroutines like I'm new")
        vm.send()

        assertEquals("", vm.state.value.input)
        assertTrue(vm.state.value.isStreaming)
        assertEquals("Explain Kotlin coroutines like I'm new", vm.state.value.title)

        provider.emit(StreamEvent.Delta("Think of "))
        provider.emit(StreamEvent.Delta("a coroutine..."))
        val streaming = vm.state.value.messages.last()
        assertEquals("Think of a coroutine...", streaming.text)
        assertEquals(MessageStatus.Streaming, streaming.status)

        provider.finish()
        advanceUntilIdle()
        val done = vm.state.value
        assertFalse(done.isStreaming)
        assertEquals(listOf(Role.User, Role.Assistant), done.messages.map { it.role })
        assertEquals(MessageStatus.Complete, done.messages.last().status)
        assertEquals("Think of a coroutine...", chats.messages.value.last().text, "answer is saved")
        assertTrue(done.messages.last().canRetry)
    }

    @Test
    fun `the whole conversation and system prompt are sent`() = runTest {
        settings.state.value = AppSettings(systemPrompt = "Be brief")
        val vm = viewModel()
        vm.onInputChange("Hi"); vm.send(); provider.emit(StreamEvent.Delta("Hello")); provider.finish()
        vm.onInputChange("How are you?"); vm.send(); provider.finish()

        val last = provider.requests.last()
        assertEquals(listOf("Hi", "Hello", "How are you?"), last.turns.map { it.text })
        assertEquals("Be brief", last.systemPrompt)
        assertEquals(ProviderKind.Demo, last.config.kind)
    }

    @Test
    fun `stop keeps the partial answer and marks it stopped`() = runTest {
        val vm = viewModel()
        vm.onInputChange("Write a long story"); vm.send()
        provider.emit(StreamEvent.Delta("Once upon a time"))
        vm.stop()
        advanceUntilIdle()

        val answer = vm.state.value.messages.last()
        assertEquals("Once upon a time", answer.text)
        assertEquals(MessageStatus.Stopped, answer.status)
        assertFalse(vm.state.value.isStreaming)
    }

    @Test
    fun `errors are shown on the message and retry asks again`() = runTest {
        val vm = viewModel()
        vm.onInputChange("Hi"); vm.send()
        provider.fail(AiError.RateLimited(retryAfterSeconds = 10))
        advanceUntilIdle()

        val failed = vm.state.value.messages.last()
        assertEquals(MessageStatus.Error, failed.status)
        assertEquals("Rate limited by the provider", failed.error)
        assertTrue(failed.canRetry)

        vm.retry(failed.id)
        provider.emit(StreamEvent.Delta("Hello again")); provider.finish()
        advanceUntilIdle()

        val messages = vm.state.value.messages
        assertEquals(2, messages.size, "failed answer was replaced")
        assertEquals("Hello again", messages.last().text)
        assertEquals(listOf("Hi"), provider.requests.last().turns.map { it.text }, "errors are not sent back to the model")
    }

    @Test
    fun `smart action wraps the text but the bubble shows only what the user typed`() = runTest {
        val vm = viewModel()
        vm.onActionSelected(SmartAction.Summarize)
        assertEquals(SmartAction.Summarize, vm.state.value.selectedAction)
        vm.onInputChange("Sprint went well. Crash rate is down.")
        vm.send()

        val sent = provider.requests.single().turns.last().text
        assertTrue(sent.startsWith("Summarize the text below"))
        val bubble = vm.state.value.messages.first()
        assertEquals(SmartAction.Summarize, bubble.action)
        assertEquals("Sprint went well. Crash rate is down.", bubble.text)
        assertNull(vm.state.value.selectedAction, "action resets after sending")
        assertEquals("Summarize: Sprint went well. Crash rate is…", vm.state.value.title)
    }

    @Test
    fun `tapping the same action again unselects it`() = runTest {
        val vm = viewModel()
        vm.onActionSelected(SmartAction.Translate)
        vm.onActionSelected(SmartAction.Translate)
        assertNull(vm.state.value.selectedAction)
    }

    @Test
    fun `refusals and length limits are recorded`() = runTest {
        val vm = viewModel()
        vm.onInputChange("Hi"); vm.send(); provider.finish(StopReason.Refused)
        assertEquals(MessageStatus.Refused, vm.state.value.messages.last().status)
        vm.onInputChange("More"); vm.send(); provider.emit(StreamEvent.Delta("abc")); provider.finish(StopReason.MaxTokens)
        assertEquals(MessageStatus.Truncated, vm.state.value.messages.last().status)
    }

    @Test
    fun `cannot send blank text or while an answer is streaming`() = runTest {
        val vm = viewModel()
        vm.onInputChange("   "); vm.send()
        assertTrue(provider.requests.isEmpty())
        vm.onInputChange("Hi"); vm.send()
        vm.onInputChange("Again")
        assertFalse(vm.state.value.canSend)
        vm.send()
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun `asks for a key when the provider needs one`() = runTest {
        settings.setProvider(ProviderKind.Anthropic)
        val vm = viewModel()
        assertTrue(vm.state.value.needsKey)
        assertEquals("claude-opus-5-5", vm.state.value.model)
        settings.setApiKey(ProviderKind.Anthropic, "sk-ant")
        assertFalse(vm.state.value.needsKey)
    }

    @Test
    fun `suggestion without action sends right away, with action waits for text`() = runTest {
        val vm = viewModel()
        vm.onSuggestion("", SmartAction.Professional)
        assertEquals(SmartAction.Professional, vm.state.value.selectedAction)
        assertTrue(provider.requests.isEmpty())

        vm.onSuggestion("Plan a trip", null)
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun `opening an existing chat shows its messages`() = runTest {
        val id = chats.createConversation("Trip", ProviderKind.Demo, "saathi-demo")
        chats.addMessage(id, Role.User, "Plan a trip")
        chats.addMessage(id, Role.Assistant, "Day 1...")
        val vm = viewModel(id)
        assertEquals("Trip", vm.state.value.title)
        assertEquals(listOf("Plan a trip", "Day 1..."), vm.state.value.messages.map { it.text })
        assertEquals(id, vm.currentConversationId.first())
    }
}
