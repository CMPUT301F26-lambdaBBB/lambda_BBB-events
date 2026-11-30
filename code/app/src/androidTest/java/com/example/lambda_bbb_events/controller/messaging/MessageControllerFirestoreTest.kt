package com.example.lambda_bbb_events.controller.messaging

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.user.UserController
import com.example.lambda_bbb_events.model.message.ConversationType
import com.example.lambda_bbb_events.model.message.Message
import com.example.lambda_bbb_events.model.user.Entrant
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import com.example.lambda_bbb_events.support.FirestoreTestData
import com.example.lambda_bbb_events.support.OwnerMessagingFixture

/*
 * Tests MessageController opening a chat, sending and deleting messages against the real
 * Firestore database.
 *
 * Outstanding issues: Needs a network connection and the published Firestore rules. A test that
 * stops before reading its data back can leave a "test-" document behind.
 */

/**
 * Tests [MessageController] as a camper uses it to chat with a campsite owner: opening the
 * conversation, seeing sent messages arrive live, and deleting one. Only the signed-in camper is
 * faked; the conversation and its messages are in the real Firestore database.
 *
 * Everything written uses "test-" IDs and is deleted after each test in [cleanUp].
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
@RunWith(AndroidJUnit4::class)
class MessageControllerFirestoreTest {
    private val testData = FirestoreTestData()
    private val fixture = OwnerMessagingFixture(testData)
    private val users = mockk<UserController>()
    private val controller = MessageController(users, fixture.conversations)

    @Before
    fun setUp() = runBlocking {
        val camper = Entrant(deviceId = fixture.entrant, name = "Ed")
        every { users.currentUser } returns camper
        every { users.user } returns camper
        fixture.grantAccess()
        fixture.book()
        testData.add("conversations/" + fixture.ownerConversationId())
    }

    @After
    fun cleanUp() {
        controller.closeConversation()
        testData.cleanUp()
    }

    /** Waits until the open chat's messages satisfy [ready], and returns them. */
    private suspend fun awaitMessages(ready: (List<Message>) -> Boolean): List<Message> =
        withTimeout(15_000) {
            while (!ready(controller.messages)) delay(100)
            controller.messages
        }

    /** Opens the camper's chat with the owner and sends [content], marking it for cleanup. */
    private suspend fun openAndSend(content: String): Message {
        val id = controller.createConversation(fixture.owner, ConversationType.OWNER)
        controller.openConversation(id)
        controller.sendMessage(content)
        val sent = awaitMessages { list -> list.any { it.content == content } }.first { it.content == content }
        testData.add("conversations/$id/messages/${sent.messageId}")
        return sent
    }

    @Test
    fun camperOpensTheirChatWithTheOwner() = runBlocking {
        val id = controller.createConversation(fixture.owner, ConversationType.OWNER)

        assertEquals(fixture.ownerConversationId(), id)
        assertEquals(fixture.owner, controller.getConversation(id)?.ownerId)
        assertEquals(listOf(id), controller.getUserConversations().map { it.conversationId })
    }

    @Test
    fun sentMessageAppearsInTheOpenChat() = runBlocking {
        val sent = openAndSend("Is there firewood?")

        assertEquals(fixture.entrant, sent.senderId)
        assertEquals(fixture.owner, sent.recipientId)
        assertTrue(controller.canDelete(sent))
    }

    @Test
    fun newestMessageIsFirst() = runBlocking {
        openAndSend("First")
        openAndSend("Second")

        val settled = awaitMessages { list -> list.map { it.content } == listOf("Second", "First") }

        assertEquals(listOf("Second", "First"), settled.map { it.content })
    }

    @Test
    fun deletedMessageShowsAsDeletedInTheOpenChat() = runBlocking {
        val sent = openAndSend("Wrong campsite, sorry")

        controller.deleteMessage(sent.messageId)

        val deleted = awaitMessages { list -> list.any { it.messageId == sent.messageId && it.deleted } }
            .first { it.messageId == sent.messageId }
        assertEquals("", deleted.content)
    }
}
