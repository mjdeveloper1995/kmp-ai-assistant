package dev.mayurjain.saathi.feature.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.data.ChatRepository
import dev.mayurjain.saathi.ui.markdown.Markdown
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ConversationUi(
    val id: Long,
    val title: String,
    val preview: String,
    val updatedAt: Long,
    val provider: ProviderKind,
    val model: String,
)

data class ChatListUiState(
    val loading: Boolean = true,
    val conversations: List<ConversationUi> = emptyList(),
)

class ChatListViewModel(private val chats: ChatRepository) : ViewModel() {

    init {
        viewModelScope.launch { chats.recoverInterruptedStreams() }
    }

    val state: StateFlow<ChatListUiState> = chats.observeConversations()
        .map { list ->
            ChatListUiState(
                loading = false,
                conversations = list.map {
                    ConversationUi(
                        id = it.id,
                        title = it.title,
                        preview = it.preview?.let(Markdown::toPlainText)?.take(160).orEmpty(),
                        updatedAt = it.updatedAt,
                        provider = it.provider,
                        model = it.model,
                    )
                },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatListUiState())

    fun delete(id: Long) {
        viewModelScope.launch { chats.deleteConversation(id) }
    }

    fun rename(id: Long, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { chats.renameConversation(id, title) }
    }
}
