package com.example.lambda_bbb_events.ui.owner

import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.controller.lottery.LotteryFilter
import com.example.lambda_bbb_events.controller.lottery.LotteryPhase
import com.example.lambda_bbb_events.controller.reservation.ReservationFilter
import com.example.lambda_bbb_events.model.campsite.Campsite
import com.example.lambda_bbb_events.model.lottery.Lottery
import com.example.lambda_bbb_events.model.lottery.WaitlistEntry
import com.example.lambda_bbb_events.model.lottery.WaitlistStatus
import com.example.lambda_bbb_events.model.reservation.Reservation
import com.example.lambda_bbb_events.model.reservation.ReservationStatus
import com.example.lambda_bbb_events.model.user.Entrant
import com.example.lambda_bbb_events.view.ui.owner_screens.OwnerLotteryDetailsScreen
import com.example.lambda_bbb_events.view.ui.owner_screens.ViewBookedDatesScreen
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/*
 * UI tests for the owner's view of a lottery's waitlist and of their campsite's bookings
 * (US 02.06.01, 02.08.01, 02.09.01).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests the screens where a campsite owner sees who joined a lottery's waitlist, deletes a
 * lottery, sees who has booked their campsite, and rejects a booking. Controllers are mocked,
 * so nothing is read from or written to the database.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
@RunWith(AndroidJUnit4::class)
class OwnerBookingScreensUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val controllers = mockk<AppControllers>(relaxed = true)
    private val pineLake = Campsite(campsiteId = "site-1", ownerId = "owner-1", campsiteName = "Pine Lake", maxOccupancy = 6)
    private val lottery = Lottery(lotteryId = "lottery-1", campsiteIds = listOf("site-1"), ownerIds = listOf("owner-1"), waitlistCapacity = 10)
    private val edsEntry = WaitlistEntry(entryId = "e-1", entrantId = "user-1", lotteryId = "lottery-1", numberOfGuests = 2, status = WaitlistStatus.IN_WAITLIST)
    private val samsEntry = WaitlistEntry(entryId = "e-2", entrantId = "user-2", lotteryId = "lottery-1", numberOfGuests = 1, status = WaitlistStatus.WON)
    private val edsStay = Reservation(
        reservationId = "r-1",
        campsiteId = "site-1",
        entrantId = "user-1",
        ownerId = "owner-1",
        startDate = LocalDate.now().plusDays(3).toString(),
        endDate = LocalDate.now().plusDays(5).toString(),
        guests = 3,
        status = ReservationStatus.CONFIRMED
    )

    @Before
    fun setUp() {
        every { controllers.campsites.getCampsite("site-1") } returns pineLake
        coEvery { controllers.lotteries.getLottery("lottery-1") } returns lottery
        every { controllers.lotteries.getLotteriesForCampsite("site-1", LotteryFilter.ALL) } returns listOf(lottery)
        every { controllers.lotteries.getPhase(any()) } returns LotteryPhase.REGISTRATION_OPEN
        coEvery { controllers.users.getUserName("user-1") } returns "Ed"
        coEvery { controllers.users.getUserName("user-2") } returns "Sam"
        coEvery { controllers.users.getUser("user-1") } returns Entrant(deviceId = "user-1", name = "Ed")
        every { controllers.reservations.getFullyBookedDates(any(), any(), any()) } returns emptySet()
    }

    /** Opens [screen] on top of a home screen, so going back can be seen. */
    private fun open(screen: @androidx.compose.runtime.Composable (androidx.navigation.NavController) -> Unit) {
        composeTestRule.setContent {
            val navController = rememberNavController()
            NavHost(navController, startDestination = "home") {
                composable("home") { Text("Home screen") }
                composable("screen") { screen(navController) }
            }
            LaunchedEffect(Unit) { navController.navigate("screen") }
        }
        composeTestRule.waitForIdle()
    }

    /** Opens the lottery details screen with [entries] on the waitlist. */
    private fun openLottery(entries: List<WaitlistEntry>) {
        every { controllers.waitlistEntries.getEntriesForLottery("lottery-1") } returns entries
        open { OwnerLotteryDetailsScreen(it, controllers, "lottery-1") }
    }

    /** Scrolls the lottery details list until [text] is shown. */
    private fun scrollTo(text: String) {
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasText(text, substring = true))
    }

    @Test
    fun ownerSeesEachEntrantOnTheWaitlist() {
        openLottery(listOf(edsEntry, samsEntry))

        scrollTo("Waitlist (2 / 10)")
        scrollTo("Ed")
        composeTestRule.onNodeWithText("Ed").assertIsDisplayed()
        composeTestRule.onNodeWithText("In waitlist").assertIsDisplayed()
        scrollTo("Sam")
        composeTestRule.onNodeWithText("Won").assertIsDisplayed()
        composeTestRule.onNode(hasText("2 guests", substring = true)).assertExists()
    }

    @Test
    fun emptyWaitlistSaysSo() {
        openLottery(emptyList())

        scrollTo("Nobody has joined this lottery yet.")
        composeTestRule.onNodeWithText("Nobody has joined this lottery yet.").assertIsDisplayed()
    }

    @Test
    fun deletingTheLotteryAsksFirstThenGoesBack() {
        openLottery(listOf(edsEntry))

        scrollTo("Delete Lottery")
        composeTestRule.onNodeWithText("Delete Lottery").performClick()
        composeTestRule.onNodeWithText("Delete Lottery?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Delete").performClick()
        composeTestRule.waitForIdle()

        coVerify { controllers.lotteries.deleteLottery(lottery) }
        composeTestRule.onNodeWithText("Home screen").assertIsDisplayed()
    }

    @Test
    fun ownerSeesWhoHasBookedTheirCampsite() {
        every { controllers.reservations.getReservationsForCampsite("site-1", any()) } returns listOf(edsStay)
        open { ViewBookedDatesScreen(it, controllers, "site-1") }

        composeTestRule.onNodeWithText("Entrants who have booked:").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Ed").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("3 people").assertExists()
    }

    @Test
    fun campsiteWithNoBookingsSaysSo() {
        every { controllers.reservations.getReservationsForCampsite("site-1", any()) } returns emptyList()
        open { ViewBookedDatesScreen(it, controllers, "site-1") }

        composeTestRule.onNodeWithText("Nobody has booked yet.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun ownerRejectsABooking() {
        every { controllers.reservations.getReservationsForCampsite("site-1", any()) } returns listOf(edsStay)
        open { ViewBookedDatesScreen(it, controllers, "site-1") }

        composeTestRule.onNodeWithTag("cancelReservationButton").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        coVerify { controllers.reservations.rejectReservation(edsStay) }
        coVerify(atLeast = 2) { controllers.reservations.getReservationsForCampsite("site-1", ReservationFilter.ALL) }
    }

    @Test
    fun bookingWhoseGuestCannotBeFoundShowsUnknownGuest() {
        coEvery { controllers.users.getUser("user-1") } throws IllegalStateException("offline")
        every { controllers.reservations.getReservationsForCampsite("site-1", any()) } returns listOf(edsStay)
        open { ViewBookedDatesScreen(it, controllers, "site-1") }

        composeTestRule.onNodeWithText("Unknown guest").performScrollTo().assertIsDisplayed()
    }
}
