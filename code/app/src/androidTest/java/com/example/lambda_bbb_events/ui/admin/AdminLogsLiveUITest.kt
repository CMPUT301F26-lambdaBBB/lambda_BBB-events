package com.example.lambda_bbb_events.ui.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.admin.AdminLogController
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.local.InMemoryNotificationLogStore
import com.example.lambda_bbb_events.model.repository.AdminLogRepository
import com.example.lambda_bbb_events.model.user.Admin
import com.example.lambda_bbb_events.view.ui.admin_screens.logs.AdminLogsScreen
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * UI tests that the admin Logs screen shows new notification logs live (US 03.08.01).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests that the admin Logs screen shows a notification log as soon as it is sent, without
 * refreshing, that searching finds it, and that a failed sync can be retried.
 *
 * The real [AdminLogController] and its local copy are used; only the database connection is
 * faked, so a test can send logs through it as another device would.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "For whatever you are not confident on write more tests."
 */
@RunWith(AndroidJUnit4::class)
class AdminLogsLiveUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val controllers = mockk<AppControllers>(relaxed = true)
    private val repository = mockk<AdminLogRepository>()
    private val database = MutableSharedFlow<List<AdminLog>>(extraBufferCapacity = 16)

    /** A waitlist message titled [title] saying [content], sent at [timestamp]. */
    private fun log(id: String, title: String, content: String, timestamp: Long) = AdminLog(
        id = id,
        title = title,
        senderId = "owner-1",
        senderName = "Olive",
        recipientIds = listOf("user-1"),
        recipientNames = mapOf("user-1" to "Ed"),
        content = content,
        timestamp = timestamp
    )

    @Before
    fun setUp() {
        every { controllers.users.currentUser } returns Admin(deviceId = "admin-1", name = "Ada")
        every { controllers.users.userRepository.users } returns emptyList()
        every { controllers.campsites.campsites } returns emptyMap()
    }

    /** Opens the Logs screen, with the database sending logs from [logsFromDatabase]. */
    private fun openLogs(logsFromDatabase: Flow<List<AdminLog>> = database) {
        every { repository.observeNotificationLogsSince(any()) } returns logsFromDatabase
        every { controllers.adminLogs } returns AdminLogController(repository, InMemoryNotificationLogStore())
        composeTestRule.setContent {
            AdminLogsScreen(rememberNavController(), controllers)
        }
    }

    /** Sends [logs] from the database, as if another device had just written them. */
    private fun arrive(vararg logs: AdminLog) {
        composeTestRule.waitUntil(5_000) { database.subscriptionCount.value > 0 }
        check(database.tryEmit(logs.toList())) { "the fake database's buffer is full" }
    }

    /** Waits until text matching [text] is on screen. */
    private fun awaitText(text: String) {
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun newLogAppearsWithoutRefreshing() {
        openLogs()
        awaitText("No notification logs available.")

        arrive(log("log-1", "Gate notice", "Gates open at 9", 1))

        awaitText("Gate notice")
        composeTestRule.onNodeWithText("Gate notice").assertIsDisplayed()
    }

    @Test
    fun newestLogIsListedFirstAsMoreArrive() {
        openLogs()
        arrive(log("log-1", "First notice", "a", 1))
        awaitText("First notice")

        arrive(log("log-2", "Second notice", "b", 2))
        awaitText("Second notice")

        composeTestRule.onAllNodes(hasText("notice", substring = true)).onFirst()
            .assertTextContains("Second notice")
    }

    @Test
    fun searchFindsALogThatArrivedLive() {
        openLogs()
        arrive(
            log("log-1", "Gate notice", "Gates open at 9", 1),
            log("log-2", "Bear notice", "Raccoon in the trash", 2)
        )
        awaitText("Bear notice")

        composeTestRule.onNode(hasSetTextAction()).performTextInput("raccoon")

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodes(hasText("Gate notice")).fetchSemanticsNodes().isEmpty()
        }
        composeTestRule.onNodeWithText("Bear notice").assertIsDisplayed()
    }

    @Test
    fun failedSyncCanBeRetried() {
        var attempts = 0
        openLogs(flow {
            attempts++
            if (attempts == 1) throw IllegalStateException("Offline")
            emit(listOf(log("log-1", "Gate notice", "Gates open at 9", 1)))
        })
        awaitText("Offline")

        composeTestRule.onNodeWithText("Retry").performClick()

        awaitText("Gate notice")
    }
}
