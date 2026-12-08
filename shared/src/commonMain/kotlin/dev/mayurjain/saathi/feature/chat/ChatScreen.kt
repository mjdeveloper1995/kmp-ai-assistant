package dev.mayurjain.saathi.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.ai.Role
import dev.mayurjain.saathi.core.ai.SmartAction
import dev.mayurjain.saathi.core.data.MessageStatus
import dev.mayurjain.saathi.ui.components.ProviderPill
import dev.mayurjain.saathi.ui.components.SaathiAvatar
import dev.mayurjain.saathi.ui.components.TypingDots
import dev.mayurjain.saathi.ui.markdown.MarkdownText
import dev.mayurjain.saathi.ui.theme.Brand

class ChatActions(
    val onInputChange: (String) -> Unit = {},
    val onActionSelected: (SmartAction?) -> Unit = {},
    val onSuggestion: (String, SmartAction?) -> Unit = { _, _ -> },
    val onSend: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onRetry: (Long) -> Unit = {},
    val onCopy: (String) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onBack: (() -> Unit)? = null,
    val onNewChat: (() -> Unit)? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(state: ChatUiState, actions: ChatActions, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val lastText = state.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(state.messages.size, lastText, state.isStreaming) {
        if (state.messages.isNotEmpty()) listState.scrollToItem(state.messages.lastIndex, Int.MAX_VALUE / 2)
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    actions.onBack?.let { back ->
                        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    }
                },
                title = {
                    Column {
                        Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        ProviderPill(state.provider, state.model)
                    }
                },
                actions = {
                    actions.onNewChat?.let { IconButton(onClick = it) { Icon(Icons.Rounded.Edit, "New chat") } }
                    IconButton(onClick = actions.onOpenSettings) { Icon(Icons.Outlined.Settings, "Settings") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            if (state.needsKey) KeyBanner(state.provider, actions.onOpenSettings)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                if (state.isEmpty) {
                    EmptyChat(state.provider, actions.onSuggestion, Modifier.widthIn(max = 760.dp))
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.widthIn(max = 820.dp).fillMaxSize().testTag("messages"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(state.messages, key = { it.id }) { message ->
                            if (message.role == Role.User) UserBubble(message)
                            else AssistantMessage(message, actions)
                        }
                    }
                }
            }
            Composer(
                input = state.input,
                selectedAction = state.selectedAction,
                isStreaming = state.isStreaming,
                canSend = state.canSend,
                onInputChange = actions.onInputChange,
                onActionSelected = actions.onActionSelected,
                onSend = actions.onSend,
                onStop = actions.onStop,
                modifier = Modifier.widthIn(max = 820.dp).align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun KeyBanner(provider: ProviderKind, onOpenSettings: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Key, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(10.dp))
            Text(
                "Add your ${provider.displayName} API key to start chatting",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenSettings) { Text("Add key") }
        }
    }
}

@Composable
private fun UserBubble(message: MessageUi) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 560.dp).padding(start = 48.dp)) {
            message.action?.let { action ->
                Text(
                    "${action.emoji} ${action.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 4.dp, end = 4.dp),
                )
            }
            Box(
                Modifier
                    .background(Brand.gradient, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            ) {
                Text(
                    message.text,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = if (message.action != null) 8 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AssistantMessage(message: MessageUi, actions: ChatActions) {
    Row(Modifier.fillMaxWidth()) {
        SaathiAvatar(28.dp, Modifier.padding(top = 2.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            val streaming = message.status == MessageStatus.Streaming
            when {
                streaming && message.text.isEmpty() -> TypingDots()
                message.text.isNotEmpty() -> MarkdownText(
                    message.text,
                    trailingCursor = streaming,
                    onCopyCode = actions.onCopy,
                )
            }
            when (message.status) {
                MessageStatus.Error -> ErrorCard(message, actions)
                MessageStatus.Stopped -> Note("Stopped")
                MessageStatus.Truncated -> Note("Answer hit the length limit")
                MessageStatus.Refused -> Note("The model declined to answer this one")
                else -> Unit
            }
            if (!streaming && message.status != MessageStatus.Error) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (message.text.isNotEmpty()) {
                        IconButton(onClick = { actions.onCopy(message.text) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Outlined.ContentCopy, "Copy answer", Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (message.canRetry) {
                        IconButton(onClick = { actions.onRetry(message.id) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Refresh, "Regenerate", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun ErrorCard(message: MessageUi, actions: ChatActions) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.padding(top = 6.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    message.error ?: "Something went wrong",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (message.canRetry) Button(onClick = { actions.onRetry(message.id) }) { Text("Try again") }
                TextButton(onClick = actions.onOpenSettings) { Text("Settings") }
            }
        }
    }
}

private data class Suggestion(val emoji: String, val title: String, val prompt: String, val action: SmartAction?)

private val suggestions = listOf(
    Suggestion("🧠", "Explain Kotlin coroutines", "Explain Kotlin coroutines like I'm new to them", null),
    Suggestion("🏰", "Plan a weekend trip", "Plan a relaxed 2 day trip to Udaipur", null),
    Suggestion("📝", "Summarize my notes", "", SmartAction.Summarize),
    Suggestion("💼", "Polish a message", "", SmartAction.Professional),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyChat(provider: ProviderKind, onSuggestion: (String, SmartAction?) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SaathiAvatar(64.dp)
        Spacer(Modifier.height(18.dp))
        Text("Namaste! How can I help?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            if (provider == ProviderKind.Demo) "You're in demo mode. Add your own key in Settings to chat for real."
            else "Ask anything, or pick a smart action below.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            maxItemsInEachRow = 2,
        ) {
            suggestions.forEach { s ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f).widthIn(max = 300.dp).clickable { onSuggestion(s.prompt, s.action) },
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(s.emoji, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(s.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
