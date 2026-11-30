package com.example.lambda_bbb_events.ui.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.view.ui.components.messaging.SentMessagesSection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * UI tests for the list of messages an owner sent to their waitlists (US 02.10.02).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests that a campsite owner sees the messages they sent to their lotteries' waitlists, and
 * that new ones appear without leaving the screen.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "As a campsite owner, I want to view a list of all notifications I have sent."
 */
@RunWith(AndroidJUnit4::class)
class SentMessagesSectionUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val gatesLog = AdminLog(
        id = "log-1",
        senderId = "owner-1",
        recipientIds = listOf("user-1", "user-2"),
        recipientNames = mapOf("user-1" to "Ed", "user-2" to "Sam"),
        content = "Gates open at 9",
        campsiteId = "site-1",
        timestamp = 1_000L
    )

    /**
     * Shows the section for [sentLogs].
     *
     * @param sentLogs The owner's sent notifications.
     */
    private fun showSection(sentLogs: Flow<List<AdminLog>>) {
        composeTestRule.setContent { SentMessagesSection(sentLogs = sentLogs) }
    }

    @Test
    fun showsEachSentMessageWithWhoItReached() {
        showSection(MutableStateFlow(listOf(gatesLog)))

        composeTestRule.onNodeWithTag("text_sent_messages_title").assertTextEquals("Sent Messages (1)")
        composeTestRule.onNodeWithText("Gates open at 9").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sent to Ed, Sam").assertIsDisplayed()
    }

    @Test
    fun countsRecipientsWhoseNamesWereNotSaved() {
        showSection(MutableStateFlow(listOf(gatesLog.copy(recipientNames = emptyMap()))))

        composeTestRule.onNodeWithText("Sent to 2 entrants").assertIsDisplayed()
    }

    @Test
    fun newMessageAppearsWithoutReloading() {
        val sent = MutableStateFlow(listOf(gatesLog))
        showSection(sent)

        sent.value = listOf(gatesLog.copy(id = "log-2", content = "Bring bug spray"), gatesLog)

        composeTestRule.onNodeWithTag("text_sent_messages_title").assertTextEquals("Sent Messages (2)")
        composeTestRule.onNodeWithText("Bring bug spray").assertIsDisplayed()
    }

    @Test
    fun saysSoWhenNothingWasSent() {
        showSection(MutableStateFlow(emptyList()))

        composeTestRule.onNodeWithTag("text_sent_messages_notice")
            .assertTextEquals("You haven't messaged a waitlist for this campsite yet.")
    }

    @Test
    fun saysSoWhenLoadingFails() {
        showSection(flow { throw IllegalStateException("offline") })

        composeTestRule.onNodeWithTag("text_sent_messages_notice")
            .assertTextEquals("Couldn't load your sent messages.")
    }
}
