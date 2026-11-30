package com.example.lambda_bbb_events.model.formatting

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/*
 * Unit tests for reading dates typed into the app's date fields.
 *
 * Outstanding issues: None known.
 */

/**
 * Tests [parseDateOrNull]: ISO dates are read, and anything else gives `null` instead of
 * crashing.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
class DateParsingUnitTest {

    @Test
    fun isoDateIsRead() {
        assertEquals(LocalDate.of(2026, 7, 14), parseDateOrNull("2026-07-14"))
    }

    @Test
    fun leapDayIsRead() {
        assertEquals(LocalDate.of(2028, 2, 29), parseDateOrNull("2028-02-29"))
    }

    @Test
    fun impossibleDateIsNull() {
        assertNull(parseDateOrNull("2026-02-30"))
    }

    @Test
    fun otherFormatsAreNull() {
        listOf("14/07/2026", "July 14, 2026", "2026-7-14", "", "   ").forEach {
            assertNull("\"$it\"", parseDateOrNull(it))
        }
    }
}
