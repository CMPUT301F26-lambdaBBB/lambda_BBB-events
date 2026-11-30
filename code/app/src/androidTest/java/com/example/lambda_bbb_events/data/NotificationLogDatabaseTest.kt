package com.example.lambda_bbb_events.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.local.LocalDatabase
import com.example.lambda_bbb_events.model.local.SqliteNotificationLogStore
import com.example.lambda_bbb_events.model.local.SqliteRecentlyViewedStore
import com.example.lambda_bbb_events.model.local.SqliteThemePreferenceStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests [SqliteNotificationLogStore] against a real SQLite database held in memory, and that
 * upgrading [LocalDatabase] from version 2 adds the logs table without losing saved data.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "I realized we have a sqlite db and instead we could just sync to local copy and update
 *   the sqlite3 db."
 */
@RunWith(AndroidJUnit4::class)
class NotificationLogDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: LocalDatabase
    private lateinit var store: SqliteNotificationLogStore

    /** A waitlist message from Olive at Pine Lake to Ed and Sam, sent at [timestamp]. */
    private fun log(id: String, timestamp: Long, content: String = "Gates open at 9") = AdminLog(
        id = id,
        title = "Message to lottery waitlist",
        senderId = "owner-1",
        senderName = "Olive",
        recipientIds = listOf("user-1", "user-2"),
        recipientNames = mapOf("user-1" to "Ed", "user-2" to "Sam"),
        content = content,
        campsiteId = "site-1",
        campsiteName = "Pine Lake",
        timestamp = timestamp
    )

    @Before
    fun setUp() {
        database = LocalDatabase(context, name = null)
        store = SqliteNotificationLogStore(database)
    }

    @After
    fun cleanUp() {
        database.close()
    }

    @Test
    fun savedLogReadsBackUnchanged() {
        store.upsert(listOf(log("a", 1)))

        assertEquals(listOf(log("a", 1)), store.page("", 0, 10))
    }

    @Test
    fun pagesAreNewestFirst() {
        store.upsert((1..5).map { log("log-$it", it.toLong()) })

        assertEquals(listOf("log-5", "log-4"), store.page("", 0, 2).map { it.id })
        assertEquals(listOf("log-1"), store.page("", 4, 2).map { it.id })
        assertEquals(5, store.count(""))
    }

    @Test
    fun savingALogAgainReplacesIt() {
        store.upsert(listOf(log("a", 1, "first")))
        store.upsert(listOf(log("a", 1, "second")))

        assertEquals(listOf("second"), store.page("", 0, 10).map { it.content })
    }

    @Test
    fun newestTimestampIsZeroUntilSomethingIsSaved() {
        assertEquals(0L, store.newestTimestamp())

        store.upsert(listOf(log("a", 7), log("b", 3)))

        assertEquals(7L, store.newestTimestamp())
    }

    @Test
    fun searchFindsTextInAnySearchableField() {
        store.upsert(listOf(log("a", 1)))

        listOf("gates", "OLIVE", "owner-1", "Sam", "user-2", "pine lake", "site-1", "waitlist").forEach {
            assertEquals("search for $it", 1, store.count(it))
        }
        assertEquals(0, store.count("raccoon"))
    }

    @Test
    fun searchTreatsWildcardsAsPlainText() {
        store.upsert(listOf(log("a", 1, "50% off"), log("b", 2, "500 off")))

        assertEquals(listOf("a"), store.page("50%", 0, 10).map { it.id })
        assertEquals(0, store.count("_"))
    }

    @Test
    fun upgradeFromVersionTwoAddsLogsAndKeepsSavedData() {
        SqliteRecentlyViewedStore(database).record("campsite-a", viewedAt = 1L, limit = 10)
        SqliteThemePreferenceStore(database).save(true)
        val db = database.writableDatabase
        db.execSQL("DROP TABLE ${LocalDatabase.NOTIFICATION_LOGS_TABLE}")

        database.onUpgrade(db, 2, LocalDatabase.DATABASE_VERSION)
        store.upsert(listOf(log("a", 1)))

        assertEquals(listOf("campsite-a"), SqliteRecentlyViewedStore(database).load(10))
        assertTrue(SqliteThemePreferenceStore(database).load()!!)
        assertEquals(1, store.count(""))
    }
}
