package com.example.lambda_bbb_events.ui.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.messaging.GroupMessageResult
import com.example.lambda_bbb_events.controller.messaging.GroupMessageSender
import com.example.lambda_bbb_events.model.lottery.WaitlistEntry
import com.example.lambda_bbb_events.model.lottery.WaitlistStatus
import com.example.lambda_bbb_events.view.ui.components.messaging.WaitlistMessageButton
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * UI tests for an owner messaging their lottery's waitlist (US 02.10.01).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests that a campsite owner can write one message and send it to their lottery's waitlist.
 */
@RunWith(AndroidJUnit4::class)
class WaitlistMessageButtonUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sender = mockk<GroupMessageSender>()

    private val waitlist = listOf(
        WaitlistEntry(entryId = "entry-1", entrantId = "user-1", lotteryId = "lottery-1"),
        WaitlistEntry(entryId = "entry-2", entrantId = "user-2", lotteryId = "lottery-1")
    )

    /**
     * Shows the button for [entries].
     *
     * @param entries The lottery's waitlist entries.
     */
    private fun showButton(entries: List<WaitlistEntry> = waitlist) {
        composeTestRule.setContent {
            WaitlistMessageButton(entries = entries, sender = sender)
        }
    }

    @Test
    fun disabledWhenNobodyCanBeMessaged() {
        showButton(waitlist.map { it.copy(status = WaitlistStatus.LOST) })

        composeTestRule.onNodeWithTag("button_message_waitlist").assertIsNotEnabled()
    }

    @Test
    fun dialogSaysHowManyEntrantsWillReceiveIt() {
        showButton()

        composeTestRule.onNodeWithTag("button_message_waitlist").performClick()

        composeTestRule.onNodeWithText("Sent to 2 entrants in their chats with you.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_send_waitlist_message").assertIsNotEnabled()
    }

    @Test
    fun sendingMessagesTheWaitlistAndShowsTheResult() {
        coEvery { sender.sendToWaitlist(waitlist, "Gates open at 9") } returns
            GroupMessageResult(1, listOf("user-2"))
        showButton()

        composeTestRule.onNodeWithTag("button_message_waitlist").performClick()
        composeTestRule.onNodeWithTag("field_waitlist_message").performTextInput("  Gates open at 9 ")
        composeTestRule.onNodeWithTag("button_send_waitlist_message").assertIsEnabled().performClick()

        composeTestRule.onNodeWithTag("text_waitlist_message_result")
            .assertTextEquals("Sent to 1 of 2 entrants. 1 could not be reached.")
        coVerify(exactly = 1) { sender.sendToWaitlist(waitlist, "Gates open at 9") }
    }

    @Test
    fun cancellingSendsNothing() {
        showButton()

        composeTestRule.onNodeWithTag("button_message_waitlist").performClick()
        composeTestRule.onNodeWithTag("field_waitlist_message").performTextInput("Never mind")
        composeTestRule.onNodeWithText("Cancel").performClick()

        composeTestRule.onNodeWithTag("field_waitlist_message").assertDoesNotExist()
        coVerify(exactly = 0) { sender.sendToWaitlist(any(), any()) }
    }
}
