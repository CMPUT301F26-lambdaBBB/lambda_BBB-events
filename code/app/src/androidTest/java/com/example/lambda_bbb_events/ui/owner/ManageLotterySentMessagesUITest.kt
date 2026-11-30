package com.example.lambda_bbb_events.ui.owner

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.campsite.Campsite
import com.example.lambda_bbb_events.view.ui.owner_screens.OwnerManageLotteryScreen
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * UI tests that Manage Lottery shows the owner the messages they sent (US 02.10.02).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests that the Manage Lottery screen shows the signed-in owner the messages they sent about
 * that campsite, asking for exactly that owner's and campsite's messages, and shows new ones
 * as they are sent. Controllers are mocked, so nothing is read from the database.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "For whatever you are not confident on write more tests."
 */
@RunWith(AndroidJUnit4::class)
class ManageLotterySentMessagesUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val controllers = mockk<AppControllers>(relaxed = true)
    private val sent = MutableStateFlow<List<AdminLog>>(emptyList())

    private val gatesLog = AdminLog(
        id = "log-1",
        senderId = "owner-1",
        recipientIds = listOf("user-1"),
        recipientNames = mapOf("user-1" to "Ed"),
        content = "Gates open at 9",
        campsiteId = "site-1",
        timestamp = 1_000L
    )

    @Before
    fun setUp() {
        every { controllers.users.deviceId } returns "owner-1"
        every { controllers.campsites.getCampsite("site-1") } returns
            Campsite(campsiteId = "site-1", campsiteName = "Pine Lake")
        every { controllers.lotteries.getLotteriesForCampsite(any(), any()) } returns emptyList()
        every { controllers.adminLogs.observeSentBy("owner-1", "site-1") } returns sent
    }

    /** Opens the Manage Lottery screen for the test campsite. */
    private fun openScreen() {
        composeTestRule.setContent {
            OwnerManageLotteryScreen(rememberNavController(), controllers, "site-1")
        }
    }

    @Test
    fun asksForThisOwnersMessagesAboutThisCampsite() {
        openScreen()
        composeTestRule.waitForIdle()

        verify { controllers.adminLogs.observeSentBy("owner-1", "site-1") }
    }

    @Test
    fun showsTheMessagesTheOwnerSent() {
        sent.value = listOf(gatesLog)

        openScreen()

        composeTestRule.onNodeWithTag("text_sent_messages_title").assertTextEquals("Sent Messages (1)")
        composeTestRule.onNodeWithText("Gates open at 9").assertExists()
        composeTestRule.onNodeWithText("Sent to Ed").assertExists()
    }

    @Test
    fun messageSentWhileOpenAppears() {
        openScreen()
        composeTestRule.onNodeWithTag("text_sent_messages_title").assertTextEquals("Sent Messages (0)")

        sent.value = listOf(gatesLog)

        composeTestRule.onNodeWithTag("text_sent_messages_title").assertTextEquals("Sent Messages (1)")
        composeTestRule.onNodeWithText("Gates open at 9").assertExists()
    }
}
