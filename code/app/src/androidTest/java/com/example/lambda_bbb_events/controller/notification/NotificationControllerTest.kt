package com.example.lambda_bbb_events.controller.notification

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.lambda_bbb_events.controller.user.UserController
import com.example.lambda_bbb_events.model.local.NotificationCategoryStore
import com.example.lambda_bbb_events.model.local.NotificationHistoryStore
import com.example.lambda_bbb_events.model.notifications.Notification
import com.example.lambda_bbb_events.model.notifications.NotificationCategory
import com.example.lambda_bbb_events.model.notifications.NotificationHistory
import com.example.lambda_bbb_events.model.notifications.NotificationMode
import com.example.lambda_bbb_events.model.user.Entrant
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import java.util.concurrent.TimeUnit

/*
 * Tests NotificationController and the device's notification history and category stores.
 *
 * Outstanding issues: None known.
 */

/**
 * Tests [NotificationController] with the device's real storage: every notification is kept in
 * the user's history, opted-out users get nothing, and each category's mode decides whether a
 * notification is shown now, saved for a weekly summary, or dropped. Also tests
 * [NotificationHistoryStore] and [NotificationCategoryStore] directly.
 *
 * Each test uses its own user ID and removes what it saved in [cleanUp].
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
@RunWith(AndroidJUnit4::class)
class NotificationControllerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val userId = "test-user-" + UUID.randomUUID()
    private val users = mockk<UserController>()
    private val controller = NotificationController(context, users)
    private val history = NotificationHistoryStore(context)
    private val categories = NotificationCategoryStore(context)
    private val lotteryWon = Notification(id = 1, title = "You won!", message = "You won the Pine Lake lottery.")

    @Before
    fun signIn() {
        allowNotifications()
        signInAs(Entrant(deviceId = userId, name = "Ed"))
    }

    /** Lets the app post notifications on Android 13 and later, as a user would on first use. */
    private fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @After
    fun cleanUp() {
        history.clear(userId)
        val saved = context.getSharedPreferences("notification_categories", Context.MODE_PRIVATE)
        saved.edit().apply { saved.all.keys.filter { it.startsWith(userId) }.forEach { remove(it) } }.commit()
    }

    /** Signs in [user]. */
    private fun signInAs(user: Entrant) {
        every { users.currentUser } returns user
    }

    /** Makes the user's pending [category] notifications look a week old, so they are due. */
    private fun makePendingAWeekOld(category: NotificationCategory) {
        context.getSharedPreferences("notification_categories", Context.MODE_PRIVATE).edit()
            .putLong("${userId}_${category.name}_startedAt", System.currentTimeMillis() - TimeUnit.DAYS.toMillis(8))
            .commit()
    }

    @Test
    fun everyNotificationIsKeptInHistory() {
        controller.showNotification(lotteryWon, NotificationCategory.LOTTERY)

        assertEquals(listOf("You won!"), history.getHistory(userId).map { it.title })
    }

    @Test
    fun optedOutUserGetsNothing() {
        signInAs(Entrant(deviceId = userId, notificationsEnabled = false))

        controller.showNotification(lotteryWon, NotificationCategory.LOTTERY)

        assertEquals(emptyList<NotificationHistory>(), history.getHistory(userId))
    }

    @Test
    fun weeklyCategorySavesNotificationsForTheSummary() {
        controller.setCategoryMode(NotificationCategory.LOTTERY, NotificationMode.WEEKLY)

        controller.showNotification(lotteryWon, NotificationCategory.LOTTERY)
        controller.showNotification(lotteryWon.copy(id = 2), NotificationCategory.LOTTERY)
        makePendingAWeekOld(NotificationCategory.LOTTERY)

        assertEquals(2, categories.getDueCount(userId, NotificationCategory.LOTTERY))
    }

    @Test
    fun weeklySummaryIsNotDueBeforeAWeek() {
        controller.setCategoryMode(NotificationCategory.LOTTERY, NotificationMode.WEEKLY)

        controller.showNotification(lotteryWon, NotificationCategory.LOTTERY)

        assertEquals(0, categories.getDueCount(userId, NotificationCategory.LOTTERY))
    }

    @Test
    fun showingTheWeeklySummaryClearsWhatWasSaved() {
        controller.setCategoryMode(NotificationCategory.LOTTERY, NotificationMode.WEEKLY)
        controller.showNotification(lotteryWon, NotificationCategory.LOTTERY)
        makePendingAWeekOld(NotificationCategory.LOTTERY)

        controller.showWeeklySummaries()

        makePendingAWeekOld(NotificationCategory.LOTTERY)
        assertEquals(0, categories.getDueCount(userId, NotificationCategory.LOTTERY))
    }

    @Test
    fun mutedCategoryIsKeptInHistoryButNotSaved() {
        controller.setCategoryMode(NotificationCategory.LOTTERY, NotificationMode.MUTED)

        controller.showNotification(lotteryWon, NotificationCategory.LOTTERY)
        makePendingAWeekOld(NotificationCategory.LOTTERY)

        assertEquals(1, history.getHistory(userId).size)
        assertEquals(0, categories.getDueCount(userId, NotificationCategory.LOTTERY))
    }

    @Test
    fun rejectionsDefaultToHighPriorityAndOthersToImmediate() {
        assertEquals(NotificationMode.HIGH_PRIORITY, controller.getCategoryMode(userId, NotificationCategory.REJECTION))
        assertEquals(NotificationMode.IMMEDIATE, controller.getCategoryMode(userId, NotificationCategory.LOTTERY))
    }

    @Test
    fun chosenModeIsRemembered() {
        controller.setCategoryMode(NotificationCategory.CANCELLATION, NotificationMode.WEEKLY)

        assertEquals(NotificationMode.WEEKLY, NotificationController(context, users).getCategoryMode(userId, NotificationCategory.CANCELLATION))
    }

    @Test
    fun historyIsNewestFirstAndClearable() = runBlocking {
        controller.showNotification(lotteryWon, NotificationCategory.LOTTERY)
        controller.showNotification(Notification(id = 2, title = "Booking cancelled", message = "Pine Lake"), NotificationCategory.CANCELLATION)

        assertEquals(listOf("Booking cancelled", "You won!"), controller.observeHistory(userId).first().map { it.title })

        controller.clearHistory()
        assertEquals(emptyList<NotificationHistory>(), history.getHistory(userId))
    }

    @Test
    fun historyKeepsOnlyTheLatestHundred() {
        repeat(105) { history.add(userId, NotificationHistory(id = "n-$it", title = "Update $it", message = "")) }

        val kept = history.getHistory(userId)
        assertEquals(100, kept.size)
        assertEquals("Update 104", kept.first().title)
    }
}
