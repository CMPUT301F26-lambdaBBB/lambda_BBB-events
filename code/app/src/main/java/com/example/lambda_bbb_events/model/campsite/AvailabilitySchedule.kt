package com.example.lambda_bbb_events.model.campsite

import java.time.LocalDate

/*
 * Tracks campsite availability and manages bookings across date ranges.
 *
 * Outstanding issues: None known.
 */

/** Tracks campsite availability by date alongside the date ranges of current bookings. */
data class AvailabilitySchedule (
    /** Availability by date, where 0 is available and 1 means booked. */
    var dates: MutableMap<LocalDate, Int> = mutableMapOf<LocalDate, Int>(),
) {
    /** Booked date ranges indexed by the identifier supplied when booking. */
    var currentBookings: MutableMap<String, ClosedRange<LocalDate>> = mutableMapOf()
    /** The earliest date tracked by the schedule, if any. */
    val minDate: LocalDate?
        get() = dates.keys.minOrNull()

    /** The latest date tracked by the schedule, if any. */
    val maxDate: LocalDate?
        get() = dates.keys.maxOrNull()

    /**
     * Adds availability for [startDate] through [endDate], inclusive.
     * A missing end date selects one day.
     *
     * @param startDate The first date to make available.
     * @param endDate The last date to make available, or null for one day.
     */
    fun addAvailableDates(startDate: LocalDate, endDate: LocalDate? = null) {
        val newEndDate = endDate ?: startDate
        var newDate = startDate
        while (newDate <= newEndDate) {
            if (dates.contains(newDate)) {
                newDate = newDate.plusDays(1)
                continue
            }
            dates[newDate] = 0
            newDate = newDate.plusDays(1)
        }
    }

    /**
     * Books the days from startDate to endDate for one person, leaving every other day open.
     * Fails if any of those days is not offered or is already booked, or if the person
     * already holds a booking here.
     *
     * @param startDate The first date to book.
     * @param endDate The last date to book, or set to null for booking only the start date.
     * @param ownerID The identifier of the person making the booking.
     * @return `true` if the booking was created, `false` if the dates are unavailable
     * or the person already has a booking.
     */
    fun addNewBooking(startDate: LocalDate, endDate: LocalDate? = null, ownerID: String): Boolean {
        val actualEnd = endDate ?: startDate
        if (ownerID in currentBookings || !isAvailable(startDate, actualEnd)) {
            return false
        }
        currentBookings[ownerID] = startDate..actualEnd
        daysBetween(startDate, actualEnd).forEach { dates[it] = 1 }
        return true
    }

    /**
     * Frees only the days held by this person's booking.
     *
     * @param ownerID The identifier of the person whose booking should be canceled.
     * @return `true` if a booking was canceled, `false` if the person has no booking.
     */
    fun cancelBooking(ownerID: String): Boolean {
        val booking = currentBookings.remove(ownerID) ?: return false
        daysBetween(booking.start, booking.endInclusive)
            .filter { it in dates }
            .forEach { dates[it] = 0 }
        return true
    }

    /**
     * Removes availability for [startDate] through [endDate], inclusive.
     * A missing end date selects one day.
     *
     * @param startDate The first date to remove from availability.
     * @param endDate The last date to remove from availability, or null for one day.
     */
    fun removeAvailableDate(startDate: LocalDate, endDate: LocalDate? = null) {
        val newEndDate = endDate ?: startDate
        var newDate = startDate
        while (newDate <= newEndDate) {
            if (!dates.containsKey(newDate)) {
                newDate = newDate.plusDays(1)
                continue
            }
            dates.remove(newDate)
            newDate = newDate.plusDays(1)
        }
    }

    /**
     * Checks whether every day in the specified range is available.
     *
     * True when every day from start to end is offered and not booked. Days outside the range
     * are ignored, so any open stretch can be booked around existing bookings.
     *
     * @param start The first date to check.
     * @param end The last date to check.
     * @return `true` if every day in range, is available, `false` if otherwise.
     */
    fun isAvailable(
        start: LocalDate,
        end: LocalDate
    ): Boolean {
        return !end.isBefore(start) && daysBetween(start, end).all { dates[it] == 0 }
    }

    private fun daysBetween(start: LocalDate, end: LocalDate): Sequence<LocalDate> {
        return generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }
    }
}
