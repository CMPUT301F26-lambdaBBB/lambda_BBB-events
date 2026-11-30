package com.example.lambda_bbb_events.controller.notification

import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Unit tests for NotificationPreferenceController before it has connected to the database.
 *
 * Outstanding issues: None known.
 */

/**
 * Tests [NotificationPreferenceController] before [NotificationPreferenceController.startListening]
 * is called: nobody is muted, and muting fails clearly instead of being lost. Muting once
 * connected is tested against Firestore in NotificationPreferenceFirestoreTest.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
class NotificationPreferenceControllerUnitTest {
    private val controller = NotificationPreferenceController(mockk())

    @Test
    fun nobodyIsMutedBeforeConnecting() {
        assertFalse(controller.isMuted("owner-1"))
        assertEquals("owner-1", controller.getPreference("owner-1").contactId)
        assertEquals(emptyList<Any>(), controller.preferences)
    }

    @Test
    fun mutingBeforeConnectingFailsInsteadOfBeingLost() = runTest {
        listOf<suspend () -> Unit>(
            { controller.mute("owner-1") },
            { controller.muteForHours("owner-1", 8) },
            { controller.unmute("owner-1") }
        ).forEach { change ->
            assertTrue(runCatching { change() }.exceptionOrNull() is IllegalStateException)
        }
    }
}
