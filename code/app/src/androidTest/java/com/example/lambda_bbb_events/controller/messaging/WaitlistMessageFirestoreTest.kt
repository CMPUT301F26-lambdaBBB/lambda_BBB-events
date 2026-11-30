package com.example.lambda_bbb_events.controller.messaging

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.user.UserController
import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.lottery.WaitlistEntry
import com.example.lambda_bbb_events.model.lottery.WaitlistStatus
import com.example.lambda_bbb_events.model.repository.AdminLogRepository
import com.example.lambda_bbb_events.model.repository.MessageRepository
import com.example.lambda_bbb_events.model.user.CampsiteOwner
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import com.example.lambda_bbb_events.support.FirestoreTestData
import com.example.lambda_bbb_events.support.OwnerMessagingFixture

/*
 * Tests the whole Message Waitlist flow against the real Firestore database.
 *
 * Outstanding issues: Needs a network connection and the published Firestore rules. A test that
 * stops before reading its data back can leave a "test-" document behind.
 */

/**
 * Tests the whole Message Waitlist flow against the real Firestore database: an owner sends
 * one message to their lottery's waitlist, it lands in each reachable entrant's chat, and
 * one log listing only those entrants is saved for admins and for the owner's sent list.
 *
 * Only the signed-in owner is faked; every read and write goes to Firestore. Everything
 * written uses "test-" IDs and is deleted after each test in [cleanUp].
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "For whatever you are not confident on write more tests."
 */
@RunWith(AndroidJUnit4::class)
class WaitlistMessageFirestoreTest {
    private val testData = FirestoreTestData()
    private val fixture = OwnerMessagingFixture(testData)
    private val stranger = "test-entrant-" + UUID.randomUUID()
    private val logs = AdminLogRepository()
    private val users = mockk<UserController>()
    private val sender = GroupMessageSender(users)
    private val content = "Waitlist test " + UUID.randomUUID()

    /** Waitlist entries for the camper who booked, and for [stranger], who never did. */
    private val waitlist = listOf(
        WaitlistEntry(entryId = "test-entry-1", entrantId = fixture.entrant, status = WaitlistStatus.IN_WAITLIST),
        WaitlistEntry(entryId = "test-entry-2", entrantId = stranger, status = WaitlistStatus.IN_WAITLIST)
    )

    @Before
    fun setUp() = runBlocking {
        every { users.user } returns CampsiteOwner(deviceId = fixture.owner, name = "Test Owner")
        coEvery { users.getUserName(fixture.entrant) } returns "Test Entrant"
        fixture.grantAccess()
        fixture.book()
        testData.add("conversations/" + fixture.ownerConversationId())
    }

    @After
    fun cleanUp() {
        testData.cleanUp()
    }

    /**
     * Waits for the owner's log about the test campsite, and marks it and the messages in the
     * entrant's chat for cleanup.
     */
    private suspend fun awaitLog(): AdminLog {
        val log = withTimeout(15_000) {
            logs.observeLogsSentBy(fixture.owner, fixture.campsite).first { it.isNotEmpty() }
        }.single()
        testData.add("notificationLogs/${log.id}")
        chat().forEach { testData.add("conversations/${fixture.ownerConversationId()}/messages/${it.messageId}") }
        return log
    }

    /** The messages in the entrant's chat with the owner. */
    private suspend fun chat() = MessageRepository(fixture.ownerConversationId()).getAll()

    /** Sends the test message to [waitlist]. */
    private suspend fun send() =
        sender.sendToWaitlist(waitlist, content, fixture.campsite, "Test campsite")

    @Test
    fun messageReachesOnlyEntrantsWhoCanBeMessaged() = runBlocking {
        val result = send()
        awaitLog()

        assertEquals(1, result.sentCount)
        assertEquals(listOf(stranger), result.failedEntrantIds)
    }

    @Test
    fun messageLandsInTheEntrantsChatFromTheOwner() = runBlocking {
        send()
        awaitLog()

        val chat = chat()

        assertEquals(listOf(content), chat.map { it.content })
        assertEquals(fixture.owner, chat.single().senderId)
        assertEquals(fixture.entrant, chat.single().recipientId)
    }

    @Test
    fun oneLogListsOnlyTheEntrantsReached() = runBlocking {
        send()
        val log = awaitLog()

        assertEquals(content, log.content)
        assertEquals(GroupMessageSender.LOG_TITLE, log.title)
        assertEquals("Test Owner", log.senderName)
        assertEquals(listOf(fixture.entrant), log.recipientIds)
        assertEquals(mapOf(fixture.entrant to "Test Entrant"), log.recipientNames)
        assertEquals("Test campsite", log.campsiteName)
    }
}
