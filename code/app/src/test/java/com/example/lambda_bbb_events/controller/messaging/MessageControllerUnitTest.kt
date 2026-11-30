package com.example.lambda_bbb_events.controller.messaging

import com.example.lambda_bbb_events.model.message.ConversationType
import com.example.lambda_bbb_events.model.message.Message
import com.example.lambda_bbb_events.model.repository.ConversationRepository
import com.example.lambda_bbb_events.model.user.Admin
import com.example.lambda_bbb_events.model.user.Entrant
import com.example.lambda_bbb_events.model.user.User
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.example.lambda_bbb_events.controller.user.UserController

/*
 * Unit tests for MessageController starting conversations, checking admin access and deciding
 * who can delete a message.
 *
 * Outstanding issues: None known.
 */

/**
 * Tests [MessageController] with its conversations and signed-in user mocked. Opening a
 * conversation and sending messages read the database, so they are tested against Firestore
 * in MessageControllerFirestoreTest.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
class MessageControllerUnitTest {
    private val conversations = mockk<ConversationRepository>(relaxed = true)
    private val users = mockk<UserController>()
    private val controller = MessageController(users, conversations)

    private val ed = Entrant(deviceId = "user-1", name = "Ed")
    private val ada = Admin(deviceId = "admin-1", name = "Ada")

    /** Signs in [user], or nobody when it is `null`. */
    private fun signIn(user: User?) {
        every { users.currentUser } returns user
        if (user != null) every { users.user } returns user
    }

    /** A message from [sender], already deleted if [deleted]. */
    private fun message(sender: String, deleted: Boolean = false) =
        Message(messageId = "m-1", content = "Hi", senderId = sender, recipientId = "other", deleted = deleted)

    @Test
    fun camperStartsAConversationAsThemselves() = runTest {
        signIn(ed)
        coEvery { conversations.createConversation("owner-1", ConversationType.OWNER, "user-1") } returns "c-1"

        assertEquals("c-1", controller.createConversation("owner-1", ConversationType.OWNER))
    }

    @Test
    fun ownerStartsAConversationOnTheCampersBehalf() = runTest {
        signIn(Entrant(deviceId = "owner-1"))

        controller.startConversationAsOwner("user-1")

        coVerify { conversations.createConversation(contactId = "owner-1", type = ConversationType.OWNER, userId = "user-1") }
    }

    @Test
    fun onlyAdminsCanStartAConversationWithAnyUser() = runTest {
        signIn(ed)
        assertTrue(runCatching { controller.startConversationWithUser("user-2") }.exceptionOrNull() is IllegalStateException)

        signIn(ada)
        controller.startConversationWithUser("user-2")
        coVerify { conversations.startAdminConversation(userId = "user-2", adminId = "admin-1") }
    }

    @Test
    fun nonAdminsHaveNoAdminConversations() = runTest {
        signIn(ed)

        assertEquals(emptyList<Any>(), controller.getAdminConversations())
        coVerify(exactly = 0) { conversations.getAdminConversations(any()) }
    }

    @Test
    fun onlyAdminsCanWatchAdminConversations() {
        signIn(ed)
        assertTrue(runCatching { controller.observeAdminConversations() }.exceptionOrNull() is IllegalStateException)

        signIn(ada)
        every { conversations.observeAdminConversations("admin-1") } returns emptyFlow()
        controller.observeAdminConversations()
        verify { conversations.observeAdminConversations("admin-1") }
    }

    @Test
    fun conversationListsAreForTheSignedInUser() = runTest {
        signIn(ed)

        controller.getUserConversations()
        controller.getOwnerConversations()
        controller.getConversation("c-1")

        coVerify { conversations.getUserConversations(userId = "user-1") }
        coVerify { conversations.getOwnerConversations(ownerId = "user-1") }
        coVerify { conversations.getConversation(conversationId = "c-1", userId = "user-1") }
    }

    @Test
    fun nothingCanBeSentOrDeletedWithoutAnOpenConversation() = runTest {
        signIn(ed)

        assertTrue(runCatching { controller.sendMessage("Hi") }.exceptionOrNull() is IllegalStateException)
        assertTrue(runCatching { controller.deleteMessage("m-1") }.exceptionOrNull() is IllegalStateException)
        assertEquals(emptyList<Message>(), controller.messages)
    }

    @Test
    fun peopleCanDeleteOnlyTheirOwnMessages() {
        signIn(ed)

        assertTrue(controller.canDelete(message(sender = "user-1")))
        assertFalse(controller.canDelete(message(sender = "user-2")))
    }

    @Test
    fun adminsCanDeleteAnyMessage() {
        signIn(ada)

        assertTrue(controller.canDelete(message(sender = "user-2")))
    }

    @Test
    fun deletedMessagesAndSignedOutUsersCannotDelete() {
        signIn(ed)
        assertFalse(controller.canDelete(message(sender = "user-1", deleted = true)))

        signIn(null)
        assertFalse(controller.canDelete(message(sender = "user-1")))
    }
}
