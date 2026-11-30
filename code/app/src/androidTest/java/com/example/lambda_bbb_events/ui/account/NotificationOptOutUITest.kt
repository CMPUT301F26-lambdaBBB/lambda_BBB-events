package com.example.lambda_bbb_events.ui.account

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.lambda_bbb_events.LambdaEventsApp
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.controller.user.UserController
import com.example.lambda_bbb_events.model.repository.UserRepository
import com.example.lambda_bbb_events.model.user.Entrant
import io.mockk.clearAllMocks
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * UI tests for opting out of and back in to notifications (US 01.10.01).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests that an entrant can opt out of, and back in to, notifications from the notification
 * settings screen (US 01.10.01).
 *
 * Notification permission is granted before each test so Android's permission prompt never
 * covers the screen.
 */
@RunWith(AndroidJUnit4::class)
class NotificationOptOutUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val controllers = mockk<AppControllers>(relaxed = true)
    private val repository = mockk<UserRepository>(relaxed = true)

    @Before
    fun grantNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

    @After
    fun cleanUp() {
        unmockkAll()
        clearAllMocks()
    }

    /**
     * Starts the app signed in as an entrant and opens the notification settings screen.
     *
     * @param notificationsEnabled The entrant's saved notification choice.
     * @return The signed-in entrant.
     */
    private fun openNotificationSettings(notificationsEnabled: Boolean): Entrant {
        val entrant = Entrant(
            deviceId = "device-1",
            name = "Ed",
            email = "ed@example.com",
            phone = "+1 7805551234",
            notificationsEnabled = notificationsEnabled
        )
        every { repository.usersFullyLoaded } returns true
        every { repository.getCachedUser("device-1") } returns entrant
        every { controllers.users } returns UserController(repository, "device-1")
        every { controllers.reservations.getReservationsForEntrant(any()) } returns emptyList()
        every { controllers.waitlistEntries.getEntriesForEntrant(any()) } returns emptyList()
        every { controllers.campsites.getCampsitesByOwner(any()) } returns emptyList()

        composeTestRule.setContent {
            LambdaEventsApp(controllers = controllers, darkTheme = false, onDarkThemeChange = {})
        }

        composeTestRule.onNodeWithText("Profile").performClick()
        composeTestRule.onNodeWithText("Settings").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Notifications").performClick()
        composeTestRule.onNodeWithTag("screen_notification_settings").assertIsDisplayed()
        return entrant
    }

    @Test
    fun showsEnabledForOptedInEntrant() {
        openNotificationSettings(notificationsEnabled = true)

        composeTestRule.onNodeWithText("Enable").assertIsSelected()
        composeTestRule.onNodeWithText("Disable").assertIsNotSelected()
    }

    @Test
    fun showsDisabledForOptedOutEntrant() {
        openNotificationSettings(notificationsEnabled = false)

        composeTestRule.onNodeWithText("Disable").assertIsSelected()
        composeTestRule.onNodeWithText("Enable").assertIsNotSelected()
    }

    @Test
    fun disablingSavesOptOut() {
        val entrant = openNotificationSettings(notificationsEnabled = true)

        composeTestRule.onNodeWithText("Disable").performClick()

        composeTestRule.onNodeWithText("Disable").assertIsSelected()
        coVerify(exactly = 1) { repository.setAllowNotifications(entrant, false) }
    }

    @Test
    fun enablingSavesOptIn() {
        val entrant = openNotificationSettings(notificationsEnabled = false)

        composeTestRule.onNodeWithText("Enable").performClick()

        composeTestRule.onNodeWithText("Enable").assertIsSelected()
        coVerify(exactly = 1) { repository.setAllowNotifications(entrant, true) }
    }
}
