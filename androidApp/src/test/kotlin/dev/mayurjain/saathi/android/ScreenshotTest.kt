package dev.mayurjain.saathi.android

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import dev.mayurjain.saathi.core.ai.DemoProvider
import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.ai.Role
import dev.mayurjain.saathi.core.ai.SmartAction
import dev.mayurjain.saathi.core.data.AppSettings
import dev.mayurjain.saathi.core.data.MessageStatus
import dev.mayurjain.saathi.core.data.ThemeMode
import dev.mayurjain.saathi.feature.chat.ChatActions
import dev.mayurjain.saathi.feature.chat.ChatScreen
import dev.mayurjain.saathi.feature.chat.ChatUiState
import dev.mayurjain.saathi.feature.chat.MessageUi
import dev.mayurjain.saathi.feature.chats.ChatListActions
import dev.mayurjain.saathi.feature.chats.ChatListScreen
import dev.mayurjain.saathi.feature.chats.ChatListUiState
import dev.mayurjain.saathi.feature.chats.ConversationUi
import dev.mayurjain.saathi.feature.settings.ConnectionTest
import dev.mayurjain.saathi.feature.settings.SettingsActions
import dev.mayurjain.saathi.feature.settings.SettingsScreen
import dev.mayurjain.saathi.feature.settings.SettingsUiState
import dev.mayurjain.saathi.ui.theme.SaathiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real shared composables on the JVM into `docs/screenshots/`.
 *
 *     ./gradlew :androidApp:recordRoborazziDebug
 *
 * In a normal test run they just render, which still catches crashes in every screen.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xxhdpi", application = Application::class)
class ScreenshotTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { SaathiTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) { content() } }
        compose.onRoot().captureRoboImage("../docs/screenshots/$name.png")
    }

    private val coroutineChat = ChatUiState(
        conversationId = 1,
        title = "Explain Kotlin coroutines like I'm new",
        provider = ProviderKind.Anthropic,
        model = "claude-opus-5-5",
        messages = listOf(
            MessageUi(1, Role.User, "Explain Kotlin coroutines like I'm new to them", MessageStatus.Complete),
            MessageUi(2, Role.Assistant, DemoProvider.answerFor("coroutines"), MessageStatus.Complete, canRetry = true),
        ),
    )

    @Test
    fun chat() = capture("01_chat") {
        ChatScreen(coroutineChat, ChatActions(onBack = {}))
    }

    @Test
    fun streaming() = capture("02_streaming") {
        val answer = DemoProvider.answerFor("coroutines")
        ChatScreen(
            coroutineChat.copy(
                messages = listOf(
                    coroutineChat.messages[0],
                    MessageUi(2, Role.Assistant, answer.take(answer.indexOf("```") + 60), MessageStatus.Streaming),
                ),
                isStreaming = true,
            ),
            ChatActions(onBack = {}),
        )
    }

    @Test
    fun smartAction() = capture("03_smart_action") {
        val notes = "Sprint review: we shipped the new checkout two days early. Crash rate went from 1.8% to 0.4% after " +
            "the Compose rewrite. UPI payment failures are still the top support ticket. Next sprint: offline mode and faster cold start."
        ChatScreen(
            ChatUiState(
                conversationId = 2,
                title = "Summarize: Sprint review",
                provider = ProviderKind.Gemini,
                model = "gemini-3.8-flash",
                messages = listOf(
                    MessageUi(1, Role.User, notes, MessageStatus.Complete, action = SmartAction.Summarize),
                    MessageUi(2, Role.Assistant, DemoProvider.answerFor(SmartAction.Summarize.buildPrompt(notes)), MessageStatus.Complete, canRetry = true),
                ),
                selectedAction = SmartAction.Translate,
            ),
            ChatActions(onBack = {}),
        )
    }

    @Test
    fun chatList() = capture("04_chat_list") { ChatListScreen(sampleList, ChatListActions(), nowMillis = NOW) }

    @Test
    fun settings() = capture("05_settings") {
        SettingsScreen(
            SettingsUiState(
                settings = AppSettings(provider = ProviderKind.Anthropic, keysSaved = setOf(ProviderKind.Anthropic, ProviderKind.Gemini)),
                test = ConnectionTest.Success(612, "OK"),
            ),
            SettingsActions(onBack = {}),
        )
    }

    @Test
    fun newChat() = capture("06_new_chat") {
        ChatScreen(ChatUiState(), ChatActions(onBack = {}))
    }

    @Test
    fun chatDark() = capture("07_chat_dark", dark = true) {
        ChatScreen(coroutineChat, ChatActions(onBack = {}))
    }

    @Test
    fun chatListDark() = capture("08_chat_list_dark", dark = true) {
        ChatListScreen(sampleList, ChatListActions(), nowMillis = NOW)
    }

    @Test
    fun errorAndKeyBanner() = capture("09_error") {
        ChatScreen(
            ChatUiState(
                conversationId = 3,
                title = "Write a cover letter",
                provider = ProviderKind.Anthropic,
                model = "claude-opus-5-5",
                needsKey = true,
                messages = listOf(
                    MessageUi(1, Role.User, "Write a short cover letter for a senior Android role", MessageStatus.Complete),
                    MessageUi(2, Role.Assistant, "", MessageStatus.Error, error = "Add your Claude API key in Settings", canRetry = true),
                ),
            ),
            ChatActions(onBack = {}),
        )
    }

    private companion object {
        const val NOW = 1_765_200_000_000L
        const val MIN = 60_000L
        const val HOUR = 60 * MIN
        const val DAY = 24 * HOUR

        val sampleList = ChatListUiState(
            loading = false,
            conversations = listOf(
                ConversationUi(1, "Explain Kotlin coroutines like I'm new", "Think of a coroutine as a task that can pause without blocking the thread it runs on.", NOW - 3 * MIN, ProviderKind.Anthropic, "claude-opus-5-5"),
                ConversationUi(2, "Summarize: Sprint review", "The team shipped the new checkout two days early. Crash rate dropped from 1.8% to 0.4%.", NOW - 2 * HOUR, ProviderKind.Gemini, "gemini-3.8-flash"),
                ConversationUi(3, "Plan a relaxed 2 day trip to Udaipur", "Day 1 Morning: City Palace and Jagdish Temple. Evening: boat ride on Lake Pichola at sunset.", NOW - DAY, ProviderKind.Demo, "saathi-demo"),
                ConversationUi(4, "Explain code: debounce search flow", "This function debounces search input: debounce(300) waits until the user stops typing.", NOW - 3 * DAY, ProviderKind.OpenAiCompatible, "qwen3"),
                ConversationUi(5, "Make it professional", "Hi Rahul, thanks for the update. Could you please share the revised timeline by tomorrow?", NOW - 9 * DAY, ProviderKind.Anthropic, "claude-sonnet-5-5"),
                ConversationUi(6, "Room KMP vs SQLDelight", "Both work on Android, iOS and desktop. Room is the better pick if your team already knows it.", NOW - 20 * DAY, ProviderKind.Gemini, "gemini-3.8-flash"),
            ),
        )
    }
}
