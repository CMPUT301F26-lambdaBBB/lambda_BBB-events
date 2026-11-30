package com.example.lambda_bbb_events.ui.bookings

import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.controller.reservation.ReservationController
import com.example.lambda_bbb_events.model.campsite.Campsite
import com.example.lambda_bbb_events.model.lottery.WaitlistEntry
import com.example.lambda_bbb_events.model.lottery.WaitlistStatus
import com.example.lambda_bbb_events.model.user.Entrant
import com.example.lambda_bbb_events.view.ui.user_screens.bookings.BookingReceiptScreen
import com.example.lambda_bbb_events.view.ui.user_screens.bookings.CampsiteWinnerAvailabilityScreen
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

/*
 * UI tests for a lottery winner confirming a reservation and seeing the receipt (US 01.05.01).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests that an entrant who won a lottery can confirm their reservation and then sees the
 * booking confirmation.
 *
 * Dates are picked in next month, so they are always in the future and never fall on the
 * leading or trailing days of the calendar grid.
 */
@RunWith(AndroidJUnit4::class)
class ReservationConfirmationUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val controllers = mockk<AppControllers>(relaxed = true)
    private val reservations = mockk<ReservationController>(relaxed = true)
    private val nextMonth = YearMonth.now().plusMonths(1)
    private var openedWinnerScreen = false

    /**
     * Opens the date picker for a won entry, coming from its registration status screen like
     * in the app. The receipt route is a stand-in that shows which reservation it was given.
     */
    private fun openDatePicker() {
        val campsite = mockk<Campsite>(relaxed = true)
        every { campsite.campsiteId } returns "site-1"
        every { campsite.campsiteName } returns "Pine Lake"
        every { campsite.maxOccupancy } returns 6
        every { controllers.campsites.getCampsite("site-1") } returns campsite
        every { controllers.waitlistEntries.getEntryById("entry-1") } returns WaitlistEntry(
            entryId = "entry-1",
            entrantId = "device-1",
            lotteryId = "lottery-1",
            numberOfGuests = 2,
            status = WaitlistStatus.WON
        )
        every { controllers.users.user } returns Entrant(deviceId = "device-1")
        every { controllers.reservations } returns reservations
        every { reservations.getFullyBookedDates(any(), any(), any()) } returns emptySet()

        composeTestRule.setContent {
            val navController = rememberNavController()

            NavHost(navController = navController, startDestination = "registrationStatus/{entryId}") {
                composable("registrationStatus/{entryId}") {
                    Text("Registration status")
                    LaunchedEffect(Unit) {
                        if (!openedWinnerScreen) {
                            openedWinnerScreen = true
                            navController.navigate("winner_availability")
                        }
                    }
                }
                composable("winner_availability") {
                    CampsiteWinnerAvailabilityScreen(navController, controllers, "entry-1", "site-1")
                }
                composable("booking_receipt/{reservationId}") { backStackEntry ->
                    Text("Receipt for ${backStackEntry.arguments?.getString("reservationId")}")
                }
            }
        }
    }

    /** Taps the 10th and 12th of next month in the calendar. */
    private fun pickDates() {
        composeTestRule.onNodeWithText("›").performScrollTo().performClick()
        composeTestRule.onNodeWithText("10").performScrollTo().performClick()
        composeTestRule.onNodeWithText("12").performScrollTo().performClick()
    }

    @Test
    fun confirmIsDisabledUntilDatesArePicked() {
        openDatePicker()

        composeTestRule.onNodeWithText("Confirm Reservation").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun confirmingSavesTheReservationAndOpensTheReceipt() {
        coEvery { reservations.confirmLotteryReservation(any(), any(), any(), any(), any(), any()) } returns Unit
        openDatePicker()

        pickDates()
        composeTestRule.onNodeWithText("Confirm Reservation").performScrollTo().performClick()

        composeTestRule.onNodeWithText("Receipt for lottery_entry-1").assertIsDisplayed()
        coVerify(exactly = 1) {
            reservations.confirmLotteryReservation(
                entryId = "entry-1",
                entrantId = "device-1",
                campsiteId = "site-1",
                fromDate = nextMonth.atDay(10),
                endDate = nextMonth.atDay(12),
                numberOfGuests = 2
            )
        }
    }

    @Test
    fun failedConfirmationShowsTheErrorAndStays() {
        coEvery {
            reservations.confirmLotteryReservation(any(), any(), any(), any(), any(), any())
        } throws IllegalStateException("The booking period has already ended.")
        openDatePicker()

        pickDates()
        composeTestRule.onNodeWithText("Confirm Reservation").performScrollTo().performClick()

        composeTestRule.onNodeWithText("The booking period has already ended.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Receipt for lottery_entry-1").assertDoesNotExist()
    }

    @Test
    fun receiptShowsTheConfirmedBooking() {
        composeTestRule.setContent {
            BookingReceiptScreen(
                navController = rememberNavController(),
                campsiteName = "Pine Lake",
                fromDate = "2026-12-10",
                endDate = "2026-12-12",
                numberOfGuests = 2
            )
        }

        composeTestRule.onNodeWithText("Booking Confirmed").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Pine Lake").onFirst().assertIsDisplayed()
        composeTestRule.onNodeWithText("From: 2026-12-10").assertIsDisplayed()
        composeTestRule.onNodeWithText("To: 2026-12-12").assertIsDisplayed()
    }
}
