package com.example.lambda_bbb_events.model.message

import com.google.firebase.Timestamp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Unit tests for the NotificationPreference model's muting rules.
 *
 * Outstanding issues: None known.
 */

/**
 * Tests when a [NotificationPreference] counts as muted: muted indefinitely, muted until a time
 * still to come, or not muted once that time has passed.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
class NotificationPreferenceUnitTest {

    /** A time [hours] from now; negative for the past. */
    private fun hoursFromNow(hours: Long): Timestamp {
        val now = Timestamp.now()
        return Timestamp(now.seconds + hours * 3600, now.nanoseconds)
    }

    @Test
    fun newPreferenceIsNotMuted() {
        assertFalse(NotificationPreference(contactId = "owner-1").isMuted())
    }

    @Test
    fun mutedWithoutAnEndStaysMuted() {
        assertTrue(NotificationPreference("owner-1", muted = true, mutedUntil = null).isMuted())
    }

    @Test
    fun mutedUntilLaterIsMuted() {
        assertTrue(NotificationPreference("owner-1", muted = true, mutedUntil = hoursFromNow(8)).isMuted())
    }

    @Test
    fun muteEndsOnceItsTimeHasPassed() {
        assertFalse(NotificationPreference("owner-1", muted = true, mutedUntil = hoursFromNow(-1)).isMuted())
    }

    @Test
    fun anEndTimeAloneDoesNotMute() {
        assertFalse(NotificationPreference("owner-1", muted = false, mutedUntil = hoursFromNow(8)).isMuted())
    }
}
