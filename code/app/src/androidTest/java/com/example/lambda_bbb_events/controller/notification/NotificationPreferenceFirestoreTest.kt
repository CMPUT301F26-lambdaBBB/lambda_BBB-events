package com.example.lambda_bbb_events.controller.notification

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.user.UserController
import com.example.lambda_bbb_events.model.message.Conversation
import com.example.lambda_bbb_events.model.message.Message
import com.example.lambda_bbb_events.model.repository.NotificationPreferenceRepository
import com.example.lambda_bbb_events.model.user.Entrant
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import com.example.lambda_bbb_events.support.FirestoreTestData

/*
 * Tests muting contacts and deciding which chat messages notify, against the real Firestore
 * database.
 *
 * Outstanding issues: Needs a network connection and the published Firestore rules. A test that
 * stops before reading its data back can leave a "test-" document behind.
 */

/**
 * Tests [NotificationPreferenceController] saving mutes to the real Firestore database, and
 * [MessageNotificationController] using them to decide whether a chat message should notify.
 * The signed-in user is faked; every preference is read from and written to Firestore.
 *
 * The user's ID starts with "test-", so the rules let [cleanUp] delete their preferences.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
@RunWith(AndroidJUnit4::class)
class NotificationPreferenceFirestoreTest {
    private val testData = FirestoreTestData()
    private val userId = "test-entrant-" + UUID.randomUUID()
    private val owner = "test-owner-" + UUID.randomUUID()
    private val users = mockk<UserController>()
    private val preferences = NotificationPreferenceController(users)
    private val notifications = MessageNotificationController(users)
    private val conversation = Conversation(conversationId = "owner_${userId}_$owner")

    @Before
    fun signIn() {
        signInAs(Entrant(deviceId = userId, name = "Ed"))
        testData.add("notificationPreferences/$userId/contacts/$owner")
        preferences.startListening()
    }

    @After
    fun cleanUp() {
        preferences.stopListening()
        testData.cleanUp()
    }

    /** Signs in [user]. */
    private fun signInAs(user: Entrant) {
        every { users.currentUser } returns user
        every { users.user } returns user
    }

    /** The owner's preference as saved on the server, read through a fresh connection. */
    private suspend fun saved() = NotificationPreferenceRepository(userId).get(owner)

    /** A chat message from [sender] to [recipient]. */
    private fun message(sender: String = owner, recipient: String = userId, deleted: Boolean = false) =
        Message(messageId = "m-1", content = "Gates open at 9", senderId = sender, recipientId = recipient, deleted = deleted)

    @Test
    fun mutingIsSavedAndReadBack() = runBlocking {
        preferences.mute(owner)

        assertTrue(preferences.isMuted(owner))
        assertTrue(saved()!!.isMuted())
        assertEquals(null, saved()!!.mutedUntil)
    }

    @Test
    fun mutingForHoursEndsLater() = runBlocking {
        val before = System.currentTimeMillis()

        preferences.muteForHours(owner, 8)

        val until = saved()!!.mutedUntil!!.toDate().time
        assertTrue(saved()!!.isMuted())
        assertTrue(until >= before + 8 * 3_600_000 - 1_000)
    }

    @Test
    fun unmutingIsSaved() = runBlocking {
        preferences.mute(owner)

        preferences.unmute(owner)

        assertFalse(preferences.isMuted(owner))
        assertFalse(saved()!!.isMuted())
    }

    @Test
    fun messageFromAnUnmutedContactNotifies() = runBlocking {
        assertTrue(notifications.shouldNotify(conversation, message()))
    }

    @Test
    fun messageFromAMutedContactDoesNotNotify() = runBlocking {
        preferences.mute(owner)

        assertFalse(notifications.shouldNotify(conversation, message()))
    }

    @Test
    fun messageNotifiesAgainOnceUnmuted() = runBlocking {
        preferences.mute(owner)
        preferences.unmute(owner)

        assertTrue(notifications.shouldNotify(conversation, message()))
    }

    @Test
    fun optedOutUserIsNotNotified() = runBlocking {
        signInAs(Entrant(deviceId = userId, notificationsEnabled = false))

        assertFalse(notifications.shouldNotify(conversation, message()))
    }

    @Test
    fun ownDeletedOrSomeoneElsesMessagesDoNotNotify() = runBlocking {
        assertFalse(notifications.shouldNotify(conversation, message(sender = userId, recipient = owner)))
        assertFalse(notifications.shouldNotify(conversation, message(deleted = true)))
        assertFalse(notifications.shouldNotify(conversation, message(recipient = "test-someone-else")))
    }

    @Test
    fun nobodySignedInIsNotNotified() = runBlocking {
        every { users.currentUser } returns null

        assertFalse(notifications.shouldNotify(conversation, message()))
    }
}
