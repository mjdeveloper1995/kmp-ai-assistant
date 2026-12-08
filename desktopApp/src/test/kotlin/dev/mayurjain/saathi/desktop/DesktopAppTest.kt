package dev.mayurjain.saathi.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import io.github.takahirom.roborazzi.captureRoboImage
import dev.mayurjain.saathi.App
import dev.mayurjain.saathi.di.desktopModule
import dev.mayurjain.saathi.di.initSaathi
import org.koin.core.context.stopKoin
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

/**
 * End to end on Desktop: real Koin graph, Room database, DataStore and the demo provider,
 * driven through the UI. Also renders the desktop screenshot for the README.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalRoborazziApi::class)
class DesktopAppTest {
    private val dataDir = Files.createTempDirectory("saathi-desktop").toFile()

    @BeforeTest
    fun start() {
        initSaathi(desktopModule(dataDir))
    }

    @AfterTest
    fun stop() {
        stopKoin()
        dataDir.deleteRecursively()
    }

    @Test
    fun `chat end to end in demo mode`() = runDesktopComposeUiTest(width = 1280, height = 820) {
        setContent { App() }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Namaste! How can I help?").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("No chats yet").assertExists()

        onNodeWithText("Explain Kotlin coroutines").performClick()
        // Finished streaming once the regenerate button shows up under the answer.
        waitUntil(timeoutMillis = 15_000) { onAllNodesWithContentDescription("Regenerate").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("GlobalScope", substring = true).assertExists()
        // The new chat is saved and shows up in the list with its title.
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Explain Kotlin coroutines like I'm new", substring = true)).fetchSemanticsNodes().size >= 2 }

        onNodeWithTag("composer").performTextInput("hello")
        onNodeWithTag("send").performClick()
        waitUntil(timeoutMillis = 15_000) { onAllNodesWithText("pocket AI assistant", substring = true).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 15_000) { onAllNodesWithContentDescription("Regenerate").fetchSemanticsNodes().size == 1 }
        waitForIdle()
        onRoot().captureRoboImage("../docs/screenshots/10_desktop.png")
    }
}
