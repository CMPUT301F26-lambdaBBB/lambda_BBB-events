package com.example.lambda_bbb_events.model.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.admin.AdminLogController
import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.admin.LogType
import com.example.lambda_bbb_events.model.local.InMemoryNotificationLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import com.example.lambda_bbb_events.support.FirestoreTestData

/*
 * Tests notification logs against the real Firestore database.
 *
 * Outstanding issues: Needs a network connection and the published Firestore rules. A test that
 * stops before reading its data back can leave a "test-" document behind.
 */

/**
 * Tests notification logs against the real Firestore database: the security rules accept the
 * log the app writes, an owner sees only their own sent notifications, and a new log reaches
 * the admin's local copy live and can be searched.
 *
 * Senders are named "test-..." so the rules let [cleanUp] delete their logs afterwards.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay but you could do a real firestore test yourself by making a android test right?"
 */
@RunWith(AndroidJUnit4::class)
class NotificationLogFirestoreTest {
    private val testData = FirestoreTestData()
    private val repository = AdminLogRepository()
    private val owner = "test-owner-" + UUID.randomUUID()
    private val campsite = "test-campsite-" + UUID.randomUUID()

    /**
     * Logs a waitlist message from [sender] about the test campsite to two entrants.
     *
     * @param sender Device ID of the sender.
     * @param content The message text.
     */
    private suspend fun send(sender: String, content: String) {
        repository.logNotification(
            title = "Message to lottery waitlist",
            senderId = sender,
            senderName = "Android test",
            recipientIds = listOf("test-user-1", "test-user-2"),
            content = content,
            recipientNames = mapOf("test-user-1" to "Ed", "test-user-2" to "Sam"),
            campsiteId = campsite,
            campsiteName = "Test campsite"
        )
    }

    /**
     * Waits for [sender]'s logs about the test campsite to number [count], marking each for
     * [cleanUp].
     *
     * @return Those logs, newest first.
     */
    private suspend fun awaitSentBy(sender: String, count: Int): List<AdminLog> =
        withTimeout(TIMEOUT_MS) {
            repository.observeLogsSentBy(sender, campsite).first { it.size == count }
        }.onEach { testData.add("notificationLogs/${it.id}") }

    @After
    fun cleanUp() {
        testData.cleanUp()
    }

    @Test
    fun ownerSeesOnlyTheirOwnSentNotifications() = runBlocking {
        val otherOwner = "test-owner-" + UUID.randomUUID()
        send(owner, "Gates open at 9")
        send(otherOwner, "Not yours")

        val sent = awaitSentBy(owner, 1)
        awaitSentBy(otherOwner, 1)

        assertEquals(listOf("Gates open at 9"), sent.map { it.content })
        assertEquals(mapOf("test-user-1" to "Ed", "test-user-2" to "Sam"), sent.single().recipientNames)
        assertEquals("Test campsite", sent.single().campsiteName)
    }

    @Test
    fun newestSentNotificationComesFirst() = runBlocking {
        send(owner, "First")
        delay(5)
        send(owner, "Second")

        assertEquals(listOf("Second", "First"), awaitSentBy(owner, 2).map { it.content })
    }

    @Test
    fun newLogReachesTheAdminLiveAndCanBeSearched() = runBlocking {
        val controller = AdminLogController(repository, InMemoryNotificationLogStore())
        val sync = launch(Dispatchers.Default) { controller.syncNotificationLogs() }
        val word = "raccoon" + UUID.randomUUID().toString().take(8)

        try {
            send(owner, "Live test $word")
            awaitSentBy(owner, 1)

            val found = withTimeout(TIMEOUT_MS) {
                var logs = controller.getLogs(LogType.NOTIFICATION, word)
                while (logs.isEmpty()) {
                    delay(200)
                    logs = controller.getLogs(LogType.NOTIFICATION, word)
                }
                logs
            }

            assertEquals(listOf(owner), found.map { it.senderId })
        } finally {
            sync.cancel()
        }
    }

    private companion object {
        /** How long to wait for Firestore, in milliseconds. */
        const val TIMEOUT_MS = 15_000L
    }
}
