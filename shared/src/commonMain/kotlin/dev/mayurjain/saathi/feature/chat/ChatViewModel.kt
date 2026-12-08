package dev.mayurjain.saathi.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mayurjain.saathi.core.ai.AiError
import dev.mayurjain.saathi.core.ai.ChatProvider
import dev.mayurjain.saathi.core.ai.ChatRequest
import dev.mayurjain.saathi.core.ai.ChatTitles
import dev.mayurjain.saathi.core.ai.ChatTurn
import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.ai.Role
import dev.mayurjain.saathi.core.ai.SmartAction
import dev.mayurjain.saathi.core.ai.StopReason
import dev.mayurjain.saathi.core.ai.StreamEvent
import dev.mayurjain.saathi.core.data.AppSettings
import dev.mayurjain.saathi.core.data.ChatRepository
import dev.mayurjain.saathi.core.data.Message
import dev.mayurjain.saathi.core.data.MessageStatus
import dev.mayurjain.saathi.core.data.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MessageUi(
    val id: Long,
    val role: Role,
    val text: String,
    val status: MessageStatus,
    val error: String? = null,
    val action: SmartAction? = null,
    val canRetry: Boolean = false,
)

data class ChatUiState(
    val conversationId: Long? = null,
    val title: String = ChatTitles.NEW_CHAT,
    val provider: ProviderKind = ProviderKind.Demo,
    val model: String = ProviderKind.Demo.defaultModel,
    val needsKey: Boolean = false,
    val messages: List<MessageUi> = emptyList(),
    val input: String = "",
    val selectedAction: SmartAction? = null,
    val isStreaming: Boolean = false,
) {
    val canSend: Boolean get() = input.isNotBlank() && !isStreaming
    val isEmpty: Boolean get() = messages.isEmpty()
}

private data class Streaming(val messageId: Long, val text: String)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    initialConversationId: Long?,
    private val chats: ChatRepository,
    private val settingsRepository: SettingsRepository,
    private val provider: ChatProvider,
) : ViewModel() {

    private val conversationId = MutableStateFlow(initialConversationId)
    private val streaming = MutableStateFlow<Streaming?>(null)
    private val draft = MutableStateFlow(Draft())
    private var job: Job? = null

    private data class Draft(val input: String = "", val action: SmartAction? = null)

    /** The chat this screen shows; set once the first message creates it. */
    val currentConversationId: StateFlow<Long?> = conversationId.asStateFlow()

    private val messages = conversationId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else chats.observeMessages(id)
    }
    private val conversation = conversationId.flatMapLatest { id ->
        if (id == null) flowOf(null) else chats.observeConversation(id)
    }

    val state: StateFlow<ChatUiState> = combine(
        messages,
        conversation,
        settingsRepository.settings,
        streaming,
        draft,
    ) { messages, conversation, settings, streaming, draft ->
        ChatUiState(
            conversationId = conversation?.id,
            title = conversation?.title ?: ChatTitles.NEW_CHAT,
            provider = settings.provider,
            model = settings.modelFor(settings.provider),
            needsKey = settings.needsKey(),
            messages = messages.toUi(streaming),
            input = draft.input,
            selectedAction = draft.action,
            isStreaming = streaming != null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatUiState(conversationId = initialConversationId))

    fun onInputChange(text: String) = draft.update { it.copy(input = text) }

    fun onActionSelected(action: SmartAction?) = draft.update {
        it.copy(action = if (it.action == action) null else action)
    }

    /** Starter cards on an empty chat: fill the box, or pick an action and wait for the user's text. */
    fun onSuggestion(text: String, action: SmartAction?) {
        draft.value = Draft(input = text, action = action)
        if (action == null) send()
    }

    fun send() {
        val current = draft.value
        val text = current.input.trim()
        if (text.isEmpty() || streaming.value != null) return
        val prompt = current.action?.buildPrompt(text) ?: text
        draft.value = Draft()

        job = viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val kind = settings.provider
            val model = settings.modelFor(kind)
            val id = conversationId.value
                ?: chats.createConversation(ChatTitles.fromFirstMessage(prompt), kind, model).also { conversationId.value = it }
            chats.setConversationModel(id, kind, model)
            chats.addMessage(id, Role.User, prompt)
            generate(id, settings)
        }
    }

    fun stop() {
        job?.cancel()
    }

    /** Ask again for the last answer, e.g. after an error or with a different model. */
    fun retry(messageId: Long) {
        val id = conversationId.value ?: return
        if (streaming.value != null) return
        job = viewModelScope.launch {
            chats.deleteMessage(messageId)
            val settings = settingsRepository.settings.first()
            chats.setConversationModel(id, settings.provider, settings.modelFor(settings.provider))
            generate(id, settings)
        }
    }

    private suspend fun generate(conversationId: Long, settings: AppSettings) {
        val history = chats.messages(conversationId)
            .filter { it.text.isNotBlank() && it.status != MessageStatus.Error }
            .map { ChatTurn(it.role, it.text) }
        val answerId = chats.addMessage(conversationId, Role.Assistant, "", MessageStatus.Streaming)
        streaming.value = Streaming(answerId, "")

        val text = StringBuilder()
        var status = MessageStatus.Complete
        var error: String? = null
        try {
            val config = settingsRepository.providerConfig(settings.provider)
            provider.stream(ChatRequest(config, history, settings.systemPrompt)).collect { event ->
                when (event) {
                    is StreamEvent.Delta -> {
                        text.append(event.text)
                        streaming.value = Streaming(answerId, text.toString())
                    }
                    is StreamEvent.Done -> status = when (event.reason) {
                        StopReason.Complete -> MessageStatus.Complete
                        StopReason.MaxTokens -> MessageStatus.Truncated
                        StopReason.Refused -> MessageStatus.Refused
                    }
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                chats.updateMessage(answerId, text.toString(), MessageStatus.Stopped)
                streaming.value = null
            }
            throw e
        } catch (e: AiError) {
            status = MessageStatus.Error
            error = e.message
        } catch (e: Exception) {
            status = MessageStatus.Error
            error = e.message ?: "Something went wrong"
        }
        chats.updateMessage(answerId, text.toString(), status, error)
        streaming.value = null
    }

    private fun List<Message>.toUi(streaming: Streaming?): List<MessageUi> {
        val lastAssistant = lastOrNull { it.role == Role.Assistant }?.id
        return map { message ->
            val live = streaming?.takeIf { it.messageId == message.id }
            val detected = if (message.role == Role.User) SmartAction.detect(message.text) else null
            MessageUi(
                id = message.id,
                role = message.role,
                text = live?.text ?: detected?.second ?: message.text,
                status = if (live != null) MessageStatus.Streaming else message.status,
                error = message.error,
                action = detected?.first,
                canRetry = streaming == null && message.id == lastAssistant && message.role == Role.Assistant,
            )
        }
    }
}

internal fun AppSettings.needsKey(): Boolean = provider.needsKey && provider !in keysSaved
