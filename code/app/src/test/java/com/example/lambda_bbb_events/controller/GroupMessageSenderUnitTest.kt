package com.example.lambda_bbb_events.controller

import com.example.lambda_bbb_events.model.lottery.WaitlistEntry
import com.example.lambda_bbb_events.model.lottery.WaitlistStatus
import com.example.lambda_bbb_events.model.message.ConversationType
import com.example.lambda_bbb_events.model.repository.ConversationRepository
import com.example.lambda_bbb_events.model.repository.MessageRepository
import com.example.lambda_bbb_events.model.user.CampsiteOwner
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class GroupMessageSenderUnitTest {
    private val users = mockk<UserController>()
    private val conversations = mockk<ConversationRepository>()
    private val messages = mockk<MessageRepository>()
    private val sender = GroupMessageSender(users, conversations) { messages }

    /** Makes a waitlist entry for [entrantId] with [status]. */
    private fun entry(entrantId: String, status: WaitlistStatus = WaitlistStatus.IN_WAITLIST) =
        WaitlistEntry(entryId = "entry-$entrantId", entrantId = entrantId, lotteryId = "lottery-1", status = status)

    @Before
    fun setup() {
        every { users.user } returns CampsiteOwner(deviceId = "owner-1")
        coEvery { conversations.createConversation("owner-1", ConversationType.OWNER, any()) } answers {
            "conversation-${thirdArg<String>()}"
        }
        coEvery { messages.sendMessage(any(), any()) } just runs
    }

    @Test
    fun onlyWaitlistedAndWinningEntrantsAreRecipients() {
        val entries = WaitlistStatus.entries.map { entry("user-${it.name}", it) }

        assertEquals(
            listOf("user-IN_WAITLIST", "user-WON"),
            GroupMessageSender.recipientsOf(entries)
        )
    }

    @Test
    fun entrantWithSeveralEntriesIsMessagedOnce() = runTest {
        val result = sender.sendToWaitlist(listOf(entry("user-1"), entry("user-1", WaitlistStatus.WON)), "Hi")

        assertEquals(GroupMessageResult(1, emptyList()), result)
        coVerify(exactly = 1) { messages.sendMessage("Hi", "owner-1") }
    }

    @Test
    fun messageGoesIntoEachEntrantsChatWithTheOwner() = runTest {
        sender.sendToWaitlist(listOf(entry("user-1"), entry("user-2")), "Gates open at 9")

        coVerify { conversations.createConversation("owner-1", ConversationType.OWNER, "user-1") }
        coVerify { conversations.createConversation("owner-1", ConversationType.OWNER, "user-2") }
        coVerify(exactly = 2) { messages.sendMessage("Gates open at 9", "owner-1") }
    }

    @Test
    fun oneFailureDoesNotStopTheRest() = runTest {
        coEvery {
            conversations.createConversation("owner-1", ConversationType.OWNER, "user-2")
        } throws IllegalStateException("Owner messaging is unavailable")

        val result = sender.sendToWaitlist(
            listOf(entry("user-1"), entry("user-2"), entry("user-3")),
            "Hi"
        )

        assertEquals(GroupMessageResult(2, listOf("user-2")), result)
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankMessageIsRefused() = runTest {
        sender.sendToWaitlist(listOf(entry("user-1")), "   ")
    }

    @Test
    fun summaryCountsEntrants() {
        assertEquals("Sent to 1 entrant.", GroupMessageResult(1, emptyList()).summary())
        assertEquals("Sent to 3 entrants.", GroupMessageResult(3, emptyList()).summary())
        assertEquals(
            "Sent to 4 of 5 entrants. 1 could not be reached.",
            GroupMessageResult(4, listOf("user-5")).summary()
        )
    }
}
