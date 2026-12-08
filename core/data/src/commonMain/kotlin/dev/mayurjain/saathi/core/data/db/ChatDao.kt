package dev.mayurjain.saathi.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {

    @Query(
        """
        SELECT c.*, (
            SELECT m.text FROM messages m
            WHERE m.conversationId = c.id AND m.text != ''
            ORDER BY m.createdAt DESC, m.id DESC LIMIT 1
        ) AS preview
        FROM conversations c
        ORDER BY c.updatedAt DESC, c.id DESC
        """,
    )
    fun observeConversations(): Flow<List<ConversationWithPreview>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    fun observeConversation(id: Long): Flow<ConversationEntity?>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt, id")
    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt, id")
    suspend fun messages(conversationId: Long): List<MessageEntity>

    @Insert
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Insert
    suspend fun insertMessage(message: MessageEntity): Long

    @Query("UPDATE messages SET text = :text, status = :status, error = :error WHERE id = :id")
    suspend fun updateMessage(id: Long, text: String, status: String, error: String?)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteMessage(id: Long)

    @Query("UPDATE conversations SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touchConversation(id: Long, updatedAt: Long)

    @Query("UPDATE conversations SET title = :title WHERE id = :id")
    suspend fun renameConversation(id: Long, title: String)

    @Query("UPDATE conversations SET provider = :provider, model = :model WHERE id = :id")
    suspend fun updateConversationModel(id: Long, provider: String, model: String)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: Long)

    /** Anything still "streaming" after a restart was cut off by the app closing. */
    @Query("UPDATE messages SET status = 'Stopped' WHERE status = 'Streaming'")
    suspend fun markInterruptedStreams(): Int

    @Transaction
    suspend fun insertMessageAndTouch(message: MessageEntity): Long {
        val id = insertMessage(message)
        touchConversation(message.conversationId, message.createdAt)
        return id
    }
}
