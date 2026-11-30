package com.example.lambda_bbb_events.ui.account

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.model.user.User
import com.example.lambda_bbb_events.model.user.UserRole
import com.example.lambda_bbb_events.view.ui.user_screens.profile.Settings
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * UI tests for logging out and deleting the account from settings (US 01.08.01).
 *
 * Outstanding issues: None known.
 */

/**
 * Verifies the log out and delete account dialogs on the settings screen.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Can you finish the to do in settings screen"
 */
@RunWith(AndroidJUnit4::class)
class SettingsScreenUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val controllers = mockk<AppControllers>(relaxed = true)
    private val userController = controllers.users

    @Before
    fun setup() {
        val user = mockk<User>(relaxed = true)
        every { user.name } returns "Test User"
        every { user.role } returns UserRole.ENTRANT
        every { userController.user } returns user
        every { userController.deviceId } returns "device-1"
        coEvery { userController.deleteAccount() } returns true

        composeTestRule.setContent {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = "settings") {
                composable("settings") { Settings(navController, controllers) }
            }
        }
    }

    @After
    fun cleanUp() {
        unmockkAll()
        clearAllMocks()
    }

    /**
     * Taps a settings row by its route, scrolling the list to it first. The list scrolls itself
     * to the row, because a row just below the screen is already built but not yet placed, and
     * scrolling to that row directly does not move the list on small screens.
     *
     * @param route The row's route, such as "log_out".
     */
    private fun tapRow(route: String) {
        composeTestRule.onNodeWithTag("screen_settings").performScrollToNode(hasTestTag("settings_$route"))
        composeTestRule.onNodeWithTag("settings_$route").performClick()
    }

    @Test
    fun logOutRowOpensDialog() {
        tapRow("log_out")

        composeTestRule.onNodeWithTag("dialog_log_out").assertIsDisplayed()
    }

    @Test
    fun cancellingLogOutClosesDialogWithoutLoggingOut() {
        tapRow("log_out")
        composeTestRule.onNodeWithTag("dialog_log_out_cancel").performClick()

        composeTestRule.onNodeWithTag("dialog_log_out").assertDoesNotExist()
        verify(exactly = 0) { userController.logOut() }
    }

    @Test
    fun confirmingLogOutLogsOut() {
        tapRow("log_out")
        composeTestRule.onNodeWithTag("dialog_log_out_confirm").performClick()

        verify { userController.logOut() }
        composeTestRule.onNodeWithTag("dialog_log_out").assertDoesNotExist()
    }

    @Test
    fun deleteAccountRowOpensDialog() {
        tapRow("delete_account")

        composeTestRule.onNodeWithTag("dialog_delete_account").assertIsDisplayed()
    }

    @Test
    fun cancellingDeleteClosesDialogWithoutDeleting() {
        tapRow("delete_account")
        composeTestRule.onNodeWithTag("dialog_delete_account_cancel").performClick()

        composeTestRule.onNodeWithTag("dialog_delete_account").assertDoesNotExist()
        coVerify(exactly = 0) { userController.deleteAccount() }
    }

    @Test
    fun confirmingDeleteDeletesAccount() {
        tapRow("delete_account")
        composeTestRule.onNodeWithTag("dialog_delete_account_confirm").performClick()
        composeTestRule.waitForIdle()

        coVerify { userController.deleteAccount() }
        composeTestRule.onNodeWithTag("dialog_delete_account").assertDoesNotExist()
    }
}
