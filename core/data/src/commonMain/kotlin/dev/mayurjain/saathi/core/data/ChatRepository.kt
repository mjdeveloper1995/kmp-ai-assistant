package dev.mayurjain.saathi.core.data

import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.ai.Role
import dev.mayurjain.saathi.core.data.db.ChatDao
import dev.mayurjain.saathi.core.data.db.ConversationEntity
import dev.mayurjain.saathi.core.data.db.MessageEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface ChatRepository {
    fun observeConversations(): Flow<List<Conversation>>
    fun observeConversation(id: Long): Flow<Conversation?>
    fun observeMessages(conversationId: Long): Flow<List<Message>>
    suspend fun messages(conversationId: Long): List<Message>
    suspend fun createConversation(title: String, provider: ProviderKind, model: String): Long
    suspend fun addMessage(
        conversationId: Long,
        role: Role,
        text: String,
        status: MessageStatus = MessageStatus.Complete,
    ): Long
    suspend fun updateMessage(id: Long, text: String, status: MessageStatus, error: String? = null)
    suspend fun deleteMessage(id: Long)
    suspend fun renameConversation(id: Long, title: String)
    suspend fun setConversationModel(id: Long, provider: ProviderKind, model: String)
    suspend fun deleteConversation(id: Long)
    suspend fun recoverInterruptedStreams()
}

class RoomChatRepository(
    private val dao: ChatDao,
    private val now: () -> Long,
) : ChatRepository {

    override fun observeConversations(): Flow<List<Conversation>> =
        dao.observeConversations().map { rows -> rows.map { it.conversation.toModel(it.preview) } }

    override fun observeConversation(id: Long): Flow<Conversation?> =
        dao.observeConversation(id).map { it?.toModel(preview = null) }

    override fun observeMessages(conversationId: Long): Flow<List<Message>> =
        dao.observeMessages(conversationId).map { rows -> rows.map { it.toModel() } }

    override suspend fun messages(conversationId: Long): List<Message> =
        dao.messages(conversationId).map { it.toModel() }

    override suspend fun createConversation(title: String, provider: ProviderKind, model: String): Long {
        val time = now()
        return dao.insertConversation(
            ConversationEntity(title = title, provider = provider.name, model = model, createdAt = time, updatedAt = time),
        )
    }

    override suspend fun addMessage(conversationId: Long, role: Role, text: String, status: MessageStatus): Long =
        dao.insertMessageAndTouch(
            MessageEntity(
                conversationId = conversationId,
                role = role.name,
                text = text,
                createdAt = now(),
                status = status.name,
            ),
        )

    override suspend fun updateMessage(id: Long, text: String, status: MessageStatus, error: String?) =
        dao.updateMessage(id, text, status.name, error)

    override suspend fun deleteMessage(id: Long) = dao.deleteMessage(id)

    override suspend fun renameConversation(id: Long, title: String) = dao.renameConversation(id, title.trim())

    override suspend fun setConversationModel(id: Long, provider: ProviderKind, model: String) =
        dao.updateConversationModel(id, provider.name, model)

    override suspend fun deleteConversation(id: Long) = dao.deleteConversation(id)

    override suspend fun recoverInterruptedStreams() {
        dao.markInterruptedStreams()
    }
}

private fun ConversationEntity.toModel(preview: String?) = Conversation(
    id = id,
    title = title,
    provider = enumValueOrDefault(provider, ProviderKind.Demo),
    model = model,
    createdAt = createdAt,
    updatedAt = updatedAt,
    preview = preview,
)

private fun MessageEntity.toModel() = Message(
    id = id,
    conversationId = conversationId,
    role = enumValueOrDefault(role, Role.User),
    text = text,
    createdAt = createdAt,
    status = enumValueOrDefault(status, MessageStatus.Complete),
    error = error,
)

internal inline fun <reified T : Enum<T>> enumValueOrDefault(name: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
