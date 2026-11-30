package com.example.lambda_bbb_events.model.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.model.message.ConversationType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import com.example.lambda_bbb_events.support.FirestoreTestData
import com.example.lambda_bbb_events.support.OwnerMessagingFixture

/*
 * Tests ConversationRepository against the real Firestore database.
 *
 * Outstanding issues: Needs a network connection and the published Firestore rules. A test that
 * stops before reading its data back can leave a "test-" document behind.
 */

/**
 * Tests [ConversationRepository] against the real Firestore database: opening a conversation
 * between a camper and a campsite owner, and both of them finding it.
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
class ConversationRepositoryTest {
    private val testData = FirestoreTestData()
    private val fixture = OwnerMessagingFixture(testData)
    private val conversations = fixture.conversations

    @Before
    fun setUp() = runBlocking {
        fixture.grantAccess()
        fixture.book()
    }

    @After
    fun cleanUp() {
        testData.cleanUp()
    }

    @Test
    fun camperOpensOneConversationWithTheOwner() = runBlocking {
        val id = fixture.openConversation()

        val conversation = conversations.getConversation(id, fixture.entrant)!!

        assertEquals(fixture.ownerConversationId(), id)
        assertEquals(fixture.owner, conversation.ownerId)
        assertEquals(fixture.campsite, conversation.campsiteId)
        assertEquals(ConversationType.OWNER.name, conversation.type)
    }

    @Test
    fun openingAgainKeepsTheConversationsMessages() = runBlocking {
        val id = fixture.openConversation()
        val messages = MessageRepository(id)
        messages.sendMessage("Hi, is there firewood?", fixture.entrant)
        messages.getAll().forEach { testData.add("conversations/$id/messages/${it.messageId}") }

        assertEquals(id, fixture.openConversation())

        assertEquals("Hi, is there firewood?", conversations.getConversation(id, fixture.owner)?.lastMessage)
    }

    @Test
    fun camperWithoutAccessCannotOpenOne() = runBlocking {
        val stranger = OwnerMessagingFixture(testData)

        val result = runCatching {
            conversations.createConversation(stranger.owner, ConversationType.OWNER, stranger.entrant)
        }

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertNull(conversations.getConversation(stranger.ownerConversationId(), stranger.entrant))
    }

    @Test
    fun bothPeopleFindTheConversation() = runBlocking {
        val id = fixture.openConversation()

        assertEquals(listOf(id), conversations.getUserConversations(fixture.entrant).map { it.conversationId })
        assertEquals(listOf(id), conversations.getOwnerConversations(fixture.owner).map { it.conversationId })
    }

    @Test
    fun someoneElseCannotReadIt() = runBlocking {
        val id = fixture.openConversation()

        assertNull(conversations.getConversation(id, "test-someone-else"))
    }

    @Test
    fun ownerSeesANewConversationLive() = runBlocking {
        val id = fixture.openConversation()

        val seen = withTimeout(15_000) {
            conversations.observeOwnerConversations(fixture.owner).first { list -> list.any { it.conversationId == id } }
        }

        assertEquals(listOf(id), seen.map { it.conversationId })
    }
}
