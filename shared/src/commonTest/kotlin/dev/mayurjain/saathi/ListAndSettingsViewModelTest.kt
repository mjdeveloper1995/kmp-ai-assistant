package dev.mayurjain.saathi

import dev.mayurjain.saathi.core.ai.AiError
import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.ai.Role
import dev.mayurjain.saathi.core.ai.StreamEvent
import dev.mayurjain.saathi.core.data.AppSettings
import dev.mayurjain.saathi.core.data.ThemeMode
import dev.mayurjain.saathi.feature.chats.ChatListViewModel
import dev.mayurjain.saathi.feature.settings.ConnectionTest
import dev.mayurjain.saathi.feature.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ListAndSettingsViewModelTest {
    private val chats = FakeChatRepository()
    private val settings = FakeSettingsRepository()
    private val provider = ScriptedProvider()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `chat list shows newest first with plain text previews`() = runTest {
        val old = chats.createConversation("Old", ProviderKind.Demo, "saathi-demo")
        val new = chats.createConversation("New", ProviderKind.Gemini, "gemini-3.8-flash")
        chats.addMessage(new, Role.Assistant, "**Bold** and `code`")
        val vm = ChatListViewModel(chats)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        val list = vm.state.value.conversations
        assertEquals(listOf(new, old), list.map { it.id })
        assertEquals("Bold and code", list.first().preview)
        assertTrue(chats.recovered, "interrupted streams are cleaned up on start")

        vm.rename(old, "Renamed")
        vm.delete(new)
        assertEquals(listOf("Renamed"), vm.state.value.conversations.map { it.title })
    }

    @Test
    fun `settings save keys, models and theme`() = runTest {
        val vm = SettingsViewModel(settings, provider)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.selectProvider(ProviderKind.Gemini)
        vm.saveKey("g-key")
        vm.setModel("gemini-3.5-flash-lite")
        vm.setTheme(ThemeMode.Dark)

        val state = vm.state.value
        assertEquals(ProviderKind.Gemini, state.provider)
        assertTrue(state.keySaved)
        assertEquals("gemini-3.5-flash-lite", state.settings.modelFor(ProviderKind.Gemini))
        assertEquals(ThemeMode.Dark, state.settings.theme)

        vm.removeKey()
        assertEquals(false, vm.state.value.keySaved)

        vm.setSystemPrompt("Hinglish please")
        vm.resetSystemPrompt()
        assertEquals(AppSettings.DEFAULT_SYSTEM_PROMPT, vm.state.value.settings.systemPrompt)
    }

    @Test
    fun `test connection reports success or the provider error`() = runTest {
        settings.setProvider(ProviderKind.Anthropic)
        settings.setApiKey(ProviderKind.Anthropic, "sk-ant")
        val vm = SettingsViewModel(settings, provider)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.testConnection()
        assertEquals(ConnectionTest.Running, vm.state.value.test)
        provider.emit(StreamEvent.Delta("OK"))
        provider.finish()
        advanceUntilIdle()
        val success = assertIs<ConnectionTest.Success>(vm.state.value.test)
        assertEquals("OK", success.reply)
        assertEquals("sk-ant", provider.requests.last().config.apiKey)

        vm.testConnection()
        provider.fail(AiError.InvalidKey(ProviderKind.Anthropic))
        advanceUntilIdle()
        assertEquals("Claude rejected the API key", assertIs<ConnectionTest.Failed>(vm.state.value.test).message)

        vm.setModel("claude-haiku-5-5")
        assertEquals(ConnectionTest.Idle, vm.state.value.test, "changing the setup clears the old result")
    }
}
