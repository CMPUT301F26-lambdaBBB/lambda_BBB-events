
package com.example.lambda_bbb_events.view.ui.user_screens.bookings

import com.example.lambda_bbb_events.model.formatting.parseDateOrNull
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.view.ui.components.calendar.CampsiteAvailabilityCalendar
import com.example.lambda_bbb_events.view.ui.components.calendar.DatePickerField
import com.example.lambda_bbb_events.view.ui.components.rating.RatingSummary
import com.example.lambda_bbb_events.view.ui.components.common.ScreenTitle
import com.example.lambda_bbb_events.view.ui.components.common.FormTextFieldWithTitle
import java.time.LocalDate
import java.time.YearMonth
import com.example.lambda_bbb_events.view.ui.components.common.CampsiteThumbnail
import androidx.compose.ui.draw.clip
import com.example.lambda_bbb_events.controller.ReservationFilter
import com.example.lambda_bbb_events.view.ui.components.campsite.VerticalCampsiteCard
import kotlinx.coroutines.launch

/*
 * Allows users to select campsite reservation dates
 * and guest counts before registration.
 *
 * TODO: Integrate the campsite's availability schedule
 * into calendar selection and reservation validation.
 */

/**
 * Displays campsite information and a form for selecting their
 * reservation dates.
 *
 * Navigates to the booking receipt status screen when the
 * entered dates and guest count pass validation.
 *
 * @param navController Handles screen navigation.
 * @param controllers Retrieves campsite information.
 * @param entryId The ID of the waitlist entry.
 * @param campsiteId The ID of the selected campsite.
 */
@Composable
fun CampsiteWinnerAvailabilityScreen(
    navController: NavController,
    controllers: AppControllers,
    entryId: String,
    campsiteId: String
) {
    val entry = controllers.waitlistEntries.getEntryById(entryId)
    val campsite = controllers.campsites.getCampsite(campsiteId)
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    var startDate by remember { mutableStateOf<LocalDate?>(null) }
    var endDate by remember { mutableStateOf<LocalDate?>(null) }
    var unavailableDates by remember { mutableStateOf<Set<LocalDate>>(emptySet()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isConfirming by remember { mutableStateOf(false) }

    // Find the days this campsite is already full on.
    LaunchedEffect(campsiteId, campsite != null, entry?.numberOfGuests) {
        val maxOccupancy = campsite?.maxOccupancy ?: return@LaunchedEffect

        unavailableDates = try {
            controllers.reservations.getFullyBookedDates(
                controllers.reservations.getReservationsForCampsite(
                    campsiteId,
                    ReservationFilter.ALL
                ),
                maxOccupancy,
                entry?.numberOfGuests ?: 1
            )
        } catch (e: Exception) { // if fails then no unavailable
            emptySet()
        }
        isLoading = false
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        ScreenTitle(
            title = "Choose Reservation Dates",
            navController = navController,
            showBack = true
        )

        if (entry == null || campsite == null || isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            val fitsGuests = entry.numberOfGuests <= campsite.maxOccupancy
            val start = startDate
            val end = endDate

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                VerticalCampsiteCard(
                    campsite = campsite,
                    onClick = {}
                )

                Text(
                    text = "Number of Guests: ${entry.numberOfGuests}",
                    style = MaterialTheme.typography.bodyMedium
                )

                if (!fitsGuests) {
                    Text(
                        text = "You have more people than the max occupancy (${campsite.maxOccupancy}.",
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Text(
                    text = "Select Dates",
                    style = MaterialTheme.typography.titleMedium
                )

                CampsiteAvailabilityCalendar(
                    initialMonth = YearMonth.now(),
                    unavailableDates = unavailableDates,
                    startDate = startDate,
                    endDate = endDate,
                    onDateRangeChange = { s, e ->
                        startDate = s
                        endDate = e
                    }
                )

                Text(
                    text = if (start != null && end != null) {
                        "Selected: $start to $end"
                    } else {
                        "Pick a start and end date."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )

                errorMessage?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = {
                        if (start != null && end != null && !isConfirming) {
                            isConfirming = true
                            errorMessage = null

                            scope.launch {
                                try {
                                    controllers.reservations.confirmLotteryReservation(
                                        entryId = entryId,
                                        entrantId = controllers.users.user.deviceId,
                                        campsiteId = campsiteId,
                                        fromDate = start,
                                        endDate = end,
                                        numberOfGuests = entry.numberOfGuests
                                    )

                                    navController.navigate("booking_receipt/lottery_$entryId") {
                                        popUpTo("registrationStatus/{entryId}") {
                                            inclusive = true
                                        }
                                        launchSingleTop = true
                                    }
                                } catch (e: Exception) {
                                    errorMessage = e.message ?: "Failed to confirm reservation."
                                } finally {
                                    isConfirming = false
                                }
                            }
                        }
                    },
                    enabled = start != null && end != null && fitsGuests && !isConfirming,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isConfirming) "Confirming..." else "Confirm Reservation",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
