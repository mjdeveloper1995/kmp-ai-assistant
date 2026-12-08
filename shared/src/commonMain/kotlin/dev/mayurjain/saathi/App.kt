package dev.mayurjain.saathi

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.mayurjain.saathi.core.data.AppSettings
import dev.mayurjain.saathi.core.data.SettingsRepository
import dev.mayurjain.saathi.feature.chat.ChatActions
import dev.mayurjain.saathi.feature.chat.ChatScreen
import dev.mayurjain.saathi.feature.chat.ChatViewModel
import dev.mayurjain.saathi.feature.chats.ChatListActions
import dev.mayurjain.saathi.feature.chats.ChatListScreen
import dev.mayurjain.saathi.feature.chats.ChatListViewModel
import dev.mayurjain.saathi.feature.settings.SettingsActions
import dev.mayurjain.saathi.feature.settings.SettingsScreen
import dev.mayurjain.saathi.feature.settings.SettingsViewModel
import dev.mayurjain.saathi.ui.theme.SaathiTheme
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock

@Serializable private data object ChatsRoute
@Serializable private data class ChatRoute(val id: Long = NEW)
@Serializable private data object SettingsRoute

private const val NEW = -1L

/** Shared entry point for Android, Desktop and iOS. */
@Composable
fun App() {
    val settingsRepository = koinInject<SettingsRepository>()
    val settings by settingsRepository.settings.collectAsStateWithLifecycle(AppSettings())
    SaathiTheme(settings.theme) {
        BoxWithConstraints {
            if (maxWidth >= 840.dp) TwoPaneApp() else PhoneApp()
        }
    }
}

/** Phones: list → chat → settings, with the system back gesture. */
@Composable
private fun PhoneApp() {
    val nav = rememberNavController()
    val shared by SharedText.pending.collectAsStateWithLifecycle()
    LaunchedEffect(shared) { if (shared != null) nav.navigate(ChatRoute()) }
    NavHost(nav, startDestination = ChatsRoute) {
        composable<ChatsRoute> {
            ChatListRoute(
                selectedId = null,
                onOpen = { nav.navigate(ChatRoute(it)) },
                onNewChat = { nav.navigate(ChatRoute()) },
                onOpenSettings = { nav.navigate(SettingsRoute) },
            )
        }
        composable<ChatRoute> { entry ->
            val id = entry.toRoute<ChatRoute>().id.takeIf { it != NEW }
            ChatRoute(
                conversationId = id,
                viewModelKey = "chat-${entry.id}",
                onBack = { nav.popBackStack() },
                onNewChat = null,
                onOpenSettings = { nav.navigate(SettingsRoute) },
            )
        }
        composable<SettingsRoute> { SettingsRoute(onBack = { nav.popBackStack() }) }
    }
}

private data class Selection(val id: Long?, val key: String)

/** Tablets, foldables and desktop windows: chat list on the left, chat or settings on the right. */
@Composable
private fun TwoPaneApp() {
    var newChats by remember { mutableIntStateOf(0) }
    var selection by remember { mutableStateOf(Selection(null, "new-0")) }
    var showSettings by remember { mutableStateOf(false) }
    val newChat = {
        newChats++
        selection = Selection(null, "new-$newChats")
        showSettings = false
    }
    val shared by SharedText.pending.collectAsStateWithLifecycle()
    LaunchedEffect(shared) { if (shared != null) newChat() }

    Row {
        ChatListRoute(
            selectedId = selection.id,
            onOpen = { selection = Selection(it, "chat-$it"); showSettings = false },
            onNewChat = newChat,
            onOpenSettings = { showSettings = true },
            modifier = Modifier.width(340.dp),
        )
        VerticalDivider(Modifier.fillMaxHeight())
        if (showSettings) {
            SettingsRoute(onBack = { showSettings = false })
        } else {
            ChatRoute(
                conversationId = selection.id,
                viewModelKey = selection.key,
                onBack = null,
                onNewChat = newChat,
                onOpenSettings = { showSettings = true },
                onConversationCreated = { selection = selection.copy(id = it) },
            )
        }
    }
}

@Composable
private fun ChatListRoute(
    selectedId: Long?,
    onOpen: (Long) -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm = koinViewModel<ChatListViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    ChatListScreen(
        state = state,
        actions = ChatListActions(
            onOpen = onOpen,
            onNewChat = onNewChat,
            onDelete = { id ->
                vm.delete(id)
                if (id == selectedId) onNewChat()
            },
            onRename = vm::rename,
            onOpenSettings = onOpenSettings,
        ),
        nowMillis = Clock.System.now().toEpochMilliseconds(),
        selectedId = selectedId,
        modifier = modifier,
    )
}

@Suppress("DEPRECATION") // LocalClipboard's suspend API needs platform ClipEntry types; plain text is enough here.
@Composable
private fun ChatRoute(
    conversationId: Long?,
    viewModelKey: String,
    onBack: (() -> Unit)?,
    onNewChat: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    onConversationCreated: (Long) -> Unit = {},
) {
    val vm = koinViewModel<ChatViewModel>(key = viewModelKey) { parametersOf(conversationId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val created by vm.currentConversationId.collectAsStateWithLifecycle()
    LaunchedEffect(created) { created?.let(onConversationCreated) }
    LaunchedEffect(Unit) { if (conversationId == null) SharedText.consume()?.let(vm::onInputChange) }
    val clipboard = LocalClipboardManager.current
    ChatScreen(
        state = state,
        actions = ChatActions(
            onInputChange = vm::onInputChange,
            onActionSelected = vm::onActionSelected,
            onSuggestion = vm::onSuggestion,
            onSend = vm::send,
            onStop = vm::stop,
            onRetry = vm::retry,
            onCopy = { clipboard.setText(AnnotatedString(it)) },
            onOpenSettings = onOpenSettings,
            onBack = onBack,
            onNewChat = onNewChat,
        ),
    )
}

@Composable
private fun SettingsRoute(onBack: () -> Unit) {
    val vm = koinViewModel<SettingsViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    SettingsScreen(
        state = state,
        actions = SettingsActions(
            onBack = onBack,
            onSelectProvider = vm::selectProvider,
            onSaveKey = vm::saveKey,
            onRemoveKey = vm::removeKey,
            onModelChange = vm::setModel,
            onBaseUrlChange = vm::setBaseUrl,
            onTestConnection = vm::testConnection,
            onThemeChange = vm::setTheme,
            onSystemPromptChange = vm::setSystemPrompt,
            onResetSystemPrompt = vm::resetSystemPrompt,
        ),
    )
}
