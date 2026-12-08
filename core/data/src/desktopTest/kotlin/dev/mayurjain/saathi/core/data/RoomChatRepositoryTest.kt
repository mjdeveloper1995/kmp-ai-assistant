package dev.mayurjain.saathi.core.data

import androidx.room.Room
import app.cash.turbine.test
import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.ai.Role
import dev.mayurjain.saathi.core.data.db.SaathiDatabase
import dev.mayurjain.saathi.core.data.db.buildSaathi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RoomChatRepositoryTest {
    private var clock = 1_000L
    private val db = Room.inMemoryDatabaseBuilder<SaathiDatabase>().buildSaathi()
    private val repo = RoomChatRepository(db.chatDao()) { clock++ }

    @AfterTest
    fun close() = db.close()

    @Test
    fun `newest conversation comes first with last message as preview`() = runTest {
        val first = repo.createConversation("First", ProviderKind.Demo, "saathi-demo")
        val second = repo.createConversation("Second", ProviderKind.Anthropic, "claude-opus-5-5")
        repo.addMessage(first, Role.User, "Old question")
        repo.addMessage(first, Role.Assistant, "Fresh answer")

        val list = repo.observeConversations().first()
        assertEquals(listOf(first, second), list.map { it.id }, "touching a chat moves it to the top")
        assertEquals("Fresh answer", list[0].preview)
        assertNull(list[1].preview)
        assertEquals(ProviderKind.Anthropic, list[1].provider)
    }

    @Test
    fun `empty streaming placeholder does not become the preview`() = runTest {
        val id = repo.createConversation("Chat", ProviderKind.Demo, "saathi-demo")
        repo.addMessage(id, Role.User, "Question")
        repo.addMessage(id, Role.Assistant, "", MessageStatus.Streaming)
        assertEquals("Question", repo.observeConversations().first().single().preview)
    }

    @Test
    fun `messages stream in order and updates are observed`() = runTest {
        val id = repo.createConversation("Chat", ProviderKind.Demo, "saathi-demo")
        repo.observeMessages(id).test {
            assertEquals(emptyList(), awaitItem())
            repo.addMessage(id, Role.User, "Hi")
            assertEquals(listOf("Hi"), awaitItem().map { it.text })
            val answer = repo.addMessage(id, Role.Assistant, "", MessageStatus.Streaming)
            awaitItem()
            repo.updateMessage(answer, "Hello!", MessageStatus.Complete)
            val final = awaitItem()
            assertEquals(listOf(Role.User, Role.Assistant), final.map { it.role })
            assertEquals(MessageStatus.Complete, final.last().status)
            assertEquals("Hello!", final.last().text)
        }
    }

    @Test
    fun `deleting a conversation removes its messages`() = runTest {
        val id = repo.createConversation("Chat", ProviderKind.Demo, "saathi-demo")
        repo.addMessage(id, Role.User, "Hi")
        repo.deleteConversation(id)
        assertTrue(repo.observeConversations().first().isEmpty())
        assertTrue(repo.messages(id).isEmpty())
    }

    @Test
    fun `streams cut off by an app restart are marked stopped`() = runTest {
        val id = repo.createConversation("Chat", ProviderKind.Demo, "saathi-demo")
        val answer = repo.addMessage(id, Role.Assistant, "Half an ans", MessageStatus.Streaming)
        repo.recoverInterruptedStreams()
        assertEquals(MessageStatus.Stopped, repo.messages(id).single { it.id == answer }.status)
    }

    @Test
    fun `rename and model switch are saved`() = runTest {
        val id = repo.createConversation("Chat", ProviderKind.Demo, "saathi-demo")
        repo.renameConversation(id, "  Trip plan  ")
        repo.setConversationModel(id, ProviderKind.Gemini, "gemini-3.8-flash")
        val chat = repo.observeConversation(id).first()!!
        assertEquals("Trip plan", chat.title)
        assertEquals(ProviderKind.Gemini, chat.provider)
        assertEquals("gemini-3.8-flash", chat.model)
    }
}
