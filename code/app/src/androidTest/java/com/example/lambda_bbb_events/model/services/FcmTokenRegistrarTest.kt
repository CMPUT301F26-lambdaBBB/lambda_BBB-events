package com.example.lambda_bbb_events.model.services

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import com.example.lambda_bbb_events.support.FirestoreTestData

/*
 * Tests that the real Firestore database accepts push tokens and keeps them private.
 *
 * Outstanding issues: Needs a network connection and the published Firestore rules. A test that
 * stops before reading its data back can leave a "test-" document behind.
 */

/**
 * Tests that the real Firestore database accepts the push token [FcmTokenRegistrar] saves, and
 * that the security rules keep tokens private and in the expected shape. If the rules refused
 * the token, nobody on that device would get push notifications, and nothing in the app would
 * show it.
 *
 * Each test's device ID starts with "test-", so the rules let [cleanUp] delete its token.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Now what about the remaining android tests that don't involve mocks since the issue with
 *   mocks is they don't check db access."
 */
@RunWith(AndroidJUnit4::class)
class FcmTokenRegistrarTest {
    private val testData = FirestoreTestData()
    private val deviceId = testData.newId("fcmTokens", prefix = "test-device")
    private val tokenRef = Firebase.firestore.collection("fcmTokens").document(deviceId)

    @After
    fun cleanUp() {
        testData.cleanUp()
    }

    /** Runs [action] and returns the Firestore error code it failed with, or `null`. */
    private suspend fun errorCodeOf(action: suspend () -> Unit) =
        (runCatching { action() }.exceptionOrNull() as? FirebaseFirestoreException)?.code

    @Test
    fun savedTokenIsAccepted() = runBlocking {
        assertEquals(null, errorCodeOf { FcmTokenRegistrar.save(deviceId, "test-token").await() })
    }

    @Test
    fun refreshedTokenReplacesTheOldOne() = runBlocking {
        FcmTokenRegistrar.save(deviceId, "test-token-1").await()

        assertEquals(null, errorCodeOf { FcmTokenRegistrar.save(deviceId, "test-token-2").await() })
    }

    @Test
    fun tokensCannotBeReadByTheApp() = runBlocking {
        FcmTokenRegistrar.save(deviceId, "test-token").await()

        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            errorCodeOf { tokenRef.get(Source.SERVER).await() }
        )
    }

    @Test
    fun rulesRejectExtraFields() = runBlocking {
        val withExtra = mapOf("token" to "test-token", "updatedAt" to FieldValue.serverTimestamp(), "owner" to "x")

        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            errorCodeOf { tokenRef.set(withExtra).await() }
        )
    }

    @Test
    fun rulesRejectAnEmptyToken() = runBlocking {
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            errorCodeOf { FcmTokenRegistrar.save(deviceId, "").await() }
        )
    }
}
