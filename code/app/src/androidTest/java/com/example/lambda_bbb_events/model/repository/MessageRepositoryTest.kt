package com.example.lambda_bbb_events.model.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.model.message.Message
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import com.example.lambda_bbb_events.support.FirestoreTestData
import com.example.lambda_bbb_events.support.OwnerMessagingFixture

/*
 * Tests MessageRepository and the chat message security rules against the real Firestore
 * database.
 *
 * Outstanding issues: Needs a network connection and the published Firestore rules. A test that
 * stops before reading its data back can leave a "test-" document behind.
 */

/**
 * Tests [MessageRepository] against the real Firestore database: sending and deleting chat
 * messages between a camper and a campsite owner, and the security rules that stop a message
 * being edited or restored once sent.
 *
 * Everything written uses "test-" IDs and is deleted after each test in [cleanUp].
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Now what about the remaining android tests that don't involve mocks since the issue with
 *   mocks is they don't check db access."
 */
@RunWith(AndroidJUnit4::class)
class MessageRepositoryTest {
    private val testData = FirestoreTestData()
    private val fixture = OwnerMessagingFixture(testData)

    @After
    fun cleanUp() {
        testData.cleanUp()
    }

    /**
     * Opens a conversation between a camper with a stay ending on [endDate] and the owner.
     *
     * @return The conversation's messages.
     */
    private suspend fun chat(endDate: LocalDate = LocalDate.now().plusDays(5)): MessageRepository {
        fixture.grantAccess()
        fixture.book(endDate)
        return MessageRepository(fixture.openConversation())
    }

    /**
     * Sends [content] from [sender] and marks the message for cleanup.
     *
     * @return The message as saved.
     */
    private suspend fun MessageRepository.send(content: String, sender: String = fixture.entrant): Message {
        sendMessage(content, sender)
        val sent = getAll().first { it.content == content.trim() }
        testData.add("conversations/${fixture.ownerConversationId()}/messages/${sent.messageId}")
        return sent
    }

    /** Reads a message straight from the server, skipping the device's cache. */
    private suspend fun readFromServer(messageId: String) = Firebase.firestore
        .document("conversations/${fixture.ownerConversationId()}/messages/$messageId")
        .get(Source.SERVER)
        .await()

    /** The conversation's preview of its latest message, as the owner sees it. */
    private suspend fun preview() =
        fixture.conversations.getConversation(fixture.ownerConversationId(), fixture.owner)?.lastMessage

    /** Checks that [write] is refused by the security rules. */
    private suspend fun assertRejected(write: suspend () -> Unit) {
        val error = runCatching { write() }.exceptionOrNull()
        assertTrue(
            "expected PERMISSION_DENIED, got $error",
            (error as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
    }

    @Test
    fun sentMessageReachesTheOwner() = runBlocking {
        val messages = chat()

        val sent = messages.send("  Is there firewood?  ")

        assertEquals("Is there firewood?", sent.content)
        assertEquals(fixture.entrant, sent.senderId)
        assertEquals(fixture.owner, sent.recipientId)
        assertEquals("Is there firewood?", preview())
    }

    @Test
    fun deletedMessageIsClearedForBothPeople() = runBlocking {
        val messages = chat()
        val sent = messages.send("Wrong campsite, sorry")

        messages.deleteMessage(sent.messageId, fixture.entrant)

        val saved = readFromServer(sent.messageId)
        assertEquals("", saved.getString("content"))
        assertEquals(true, saved.getBoolean("deleted"))
        assertEquals(Message.DELETED_TEXT, preview())
    }

    @Test
    fun rulesStopAMessageBeingEdited() = runBlocking {
        val messages = chat()
        val sent = messages.send("Gate code is 1234")

        assertRejected { readFromServer(sent.messageId).reference.update("content", "Gate code is 9999").await() }

        assertEquals("Gate code is 1234", readFromServer(sent.messageId).getString("content"))
    }

    @Test
    fun rulesStopADeletedMessageComingBack() = runBlocking {
        val messages = chat()
        val sent = messages.send("Rude message")
        messages.deleteMessage(sent.messageId, fixture.entrant)

        assertRejected {
            readFromServer(sent.messageId).reference
                .update(mapOf("content" to "Rude message", "deleted" to false)).await()
        }

        assertEquals(true, readFromServer(sent.messageId).getBoolean("deleted"))
    }

    @Test
    fun camperCannotMessageOnceTheirStayHasEnded() = runBlocking {
        val messages = chat(endDate = LocalDate.now().minusDays(1))

        val result = runCatching { messages.sendMessage("Still there?", fixture.entrant) }

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(emptyList<Message>(), messages.getAll())
    }
}
