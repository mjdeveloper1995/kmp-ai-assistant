package dev.mayurjain.saathi

import dev.mayurjain.saathi.core.ai.ChatProvider
import dev.mayurjain.saathi.core.ai.ChatRequest
import dev.mayurjain.saathi.core.ai.ProviderConfig
import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.ai.Role
import dev.mayurjain.saathi.core.ai.StreamEvent
import dev.mayurjain.saathi.core.data.AppSettings
import dev.mayurjain.saathi.core.data.ChatRepository
import dev.mayurjain.saathi.core.data.Conversation
import dev.mayurjain.saathi.core.data.Message
import dev.mayurjain.saathi.core.data.MessageStatus
import dev.mayurjain.saathi.core.data.SettingsRepository
import dev.mayurjain.saathi.core.data.ThemeMode
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeChatRepository : ChatRepository {
    private var nextId = 1L
    private var clock = 1_000L
    val conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val messages = MutableStateFlow<List<Message>>(emptyList())

    override fun observeConversations(): Flow<List<Conversation>> = conversations.map { list ->
        list.sortedByDescending { it.updatedAt }.map { c ->
            c.copy(preview = messages.value.lastOrNull { it.conversationId == c.id && it.text.isNotEmpty() }?.text)
        }
    }

    override fun observeConversation(id: Long) = conversations.map { list -> list.firstOrNull { it.id == id } }
    override fun observeMessages(conversationId: Long) = messages.map { list -> list.filter { it.conversationId == conversationId } }
    override suspend fun messages(conversationId: Long) = messages.value.filter { it.conversationId == conversationId }

    override suspend fun createConversation(title: String, provider: ProviderKind, model: String): Long {
        val id = nextId++
        conversations.update { it + Conversation(id, title, provider, model, clock, clock++, null) }
        return id
    }

    override suspend fun addMessage(conversationId: Long, role: Role, text: String, status: MessageStatus): Long {
        val id = nextId++
        val time = clock++
        messages.update { it + Message(id, conversationId, role, text, time, status) }
        conversations.update { list -> list.map { if (it.id == conversationId) it.copy(updatedAt = time) else it } }
        return id
    }

    override suspend fun updateMessage(id: Long, text: String, status: MessageStatus, error: String?) =
        messages.update { list -> list.map { if (it.id == id) it.copy(text = text, status = status, error = error) else it } }

    override suspend fun deleteMessage(id: Long) = messages.update { list -> list.filterNot { it.id == id } }
    override suspend fun renameConversation(id: Long, title: String) =
        conversations.update { list -> list.map { if (it.id == id) it.copy(title = title) else it } }

    override suspend fun setConversationModel(id: Long, provider: ProviderKind, model: String) =
        conversations.update { list -> list.map { if (it.id == id) it.copy(provider = provider, model = model) else it } }

    override suspend fun deleteConversation(id: Long) {
        conversations.update { list -> list.filterNot { it.id == id } }
        messages.update { list -> list.filterNot { it.conversationId == id } }
    }

    var recovered = false
    override suspend fun recoverInterruptedStreams() {
        recovered = true
    }
}

class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
    val state = MutableStateFlow(initial)
    val keys = mutableMapOf<ProviderKind, String>()
    override val settings: Flow<AppSettings> = state

    override suspend fun setProvider(kind: ProviderKind) = state.update { it.copy(provider = kind) }
    override suspend fun setModel(kind: ProviderKind, model: String) = state.update { it.copy(models = it.models + (kind to model)) }
    override suspend fun setBaseUrl(kind: ProviderKind, url: String) = state.update { it.copy(baseUrls = it.baseUrls + (kind to url)) }
    override suspend fun setTheme(theme: ThemeMode) = state.update { it.copy(theme = theme) }
    override suspend fun setSystemPrompt(prompt: String) = state.update { it.copy(systemPrompt = prompt) }
    override suspend fun setApiKey(kind: ProviderKind, key: String?) {
        if (key.isNullOrBlank()) keys.remove(kind) else keys[kind] = key
        state.update { it.copy(keysSaved = keys.keys.toSet()) }
    }

    override suspend fun providerConfig(kind: ProviderKind) =
        ProviderConfig(kind, keys[kind].orEmpty(), state.value.modelFor(kind), state.value.baseUrlFor(kind))
}

/** A provider the test drives by hand: send events, then close (or fail) the stream. */
class ScriptedProvider : ChatProvider {
    val requests = mutableListOf<ChatRequest>()
    private var channel = Channel<Result<StreamEvent>>(Channel.UNLIMITED)

    override fun stream(request: ChatRequest): Flow<StreamEvent> {
        requests += request
        val current = channel
        return current.consumeAsFlow().map { it.getOrThrow() }
    }

    fun emit(event: StreamEvent) = channel.trySend(Result.success(event))
    fun fail(error: Throwable) {
        channel.trySend(Result.failure(error))
        close()
    }
    fun finish(reason: dev.mayurjain.saathi.core.ai.StopReason = dev.mayurjain.saathi.core.ai.StopReason.Complete) {
        emit(StreamEvent.Done(reason))
        channel.close()
        channel = Channel(Channel.UNLIMITED)
    }
    fun close() {
        channel.close()
        channel = Channel(Channel.UNLIMITED)
    }
}
