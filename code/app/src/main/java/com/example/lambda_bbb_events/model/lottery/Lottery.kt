package com.example.lambda_bbb_events.model.lottery

import com.google.firebase.firestore.Exclude
import java.util.Date

/*
 * Defines lottery information such as registration periods and waitlist capacity
 *
 * Outstanding issues: None known.
 */

/**
 * The current status of a campsite lottery.
 */
enum class LotteryStatus {
    OPEN,      // accepting entries
    CLOSED,    // not accepting entries
    DRAWN,     // lottery winners have been picked
    CANCELLED  // owner canceled the lottery
}

/**
 * Represents a lottery run by the campsite owner.
 *
 * @property lotteryId The unique ID of the lottery.
 * @property campsiteIds IDs of the campsites included in this lottery. Must not be empty.
 * @property ownerIds The IDs of the campsite owners listed in the lottery.
 * @property pendingOwnerIds Owners who were invited to the multiple campsite lottery but
 * hasn't been accepted yet. The lottery registration is can open when this is empty.
 * @property registrationStart The date when entrants can start joining the waitlist.
 * @property registrationEnd The date when the waitlist stops accepting entrants.
 * @property bookingStart The date when winners can start booking.
 * @property bookingEnd The date when the booking period ends.
 * @property numberOfWinners The amount of entries that will be drawn as winners.
 * @property waitlistCapacity The maximum number of entries allowed on the waitlist.
 * @property entryIds IDs of the [WaitlistEntry] objects currently in this lottery.
 * @property status The current status of the lottery.
 */
data class Lottery (
    val lotteryId: String = "",
    val campsiteIds: List<String> = emptyList(),
    val ownerIds: List<String> = emptyList(),
    val pendingOwnerIds: List<String> = emptyList(), // owners who haven't accepted yet
    val registrationStart: Date = Date(),
    val registrationEnd: Date = Date(),
    val bookingStart: Date = Date(),
    val bookingEnd: Date = Date(),
    val numberOfWinners: Int = 1,
    val waitlistCapacity: Int? = null, // optional, null if there is no limit
    val entryIds: List<String> = emptyList(),
    val status: LotteryStatus = LotteryStatus.OPEN
) {
    /**
     * Checks if the waitlist is full.
     *
     * @return `true` if the waitlist is full, `false` otherwise.
     */
    @Exclude
    fun isFull(): Boolean {
        val capacity = waitlistCapacity ?: return false
        return entryIds.size >= capacity
    }

    /**
     * Checks if entrants can join the lottery at a specified date and time.
     *
     * @param date The specified time to check. It defaults to the current time
     * @return `true` if registration is open, `false` otherwise.
     */
    fun isRegistrationOpen(date: Date = Date()): Boolean {
        return status == LotteryStatus.OPEN && pendingOwnerIds.isEmpty() &&
                date >= registrationStart && date <= registrationEnd
    }

}