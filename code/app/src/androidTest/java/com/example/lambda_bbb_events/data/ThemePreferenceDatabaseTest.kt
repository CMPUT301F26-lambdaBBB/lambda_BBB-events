package com.example.lambda_bbb_events.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.model.local.LocalDatabase
import com.example.lambda_bbb_events.model.local.SqliteRecentlyViewedStore
import com.example.lambda_bbb_events.model.local.SqliteThemePreferenceStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests [SqliteThemePreferenceStore] against a real SQLite database held in memory,
 * and that upgrading [LocalDatabase] from version 1 keeps recently viewed campsites.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay so one thing I found was that dark mode doesn't stay if you select dark mode within
 *   the app. it disapears after app resets. Let's save it into the sqlite3 db we already have."
 * - "Please make sure to also document and cite your changes."
 * - "And then add a third button to the settings as system settings."
 */
@RunWith(AndroidJUnit4::class)
class ThemePreferenceDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: LocalDatabase
    private lateinit var store: SqliteThemePreferenceStore

    @Before
    fun setUp() {
        database = LocalDatabase(context, name = null)
        store = SqliteThemePreferenceStore(database)
    }

    @After
    fun cleanUp() {
        database.close()
    }

    @Test
    fun nothingSavedFollowsSystem() {
        assertNull(store.load())
    }

    @Test
    fun savesDarkTheme() {
        store.save(true)

        assertTrue(store.load()!!)
    }

    @Test
    fun laterChoiceReplacesEarlierOne() {
        store.save(true)
        store.save(false)

        assertFalse(store.load()!!)
    }

    @Test
    fun choosingSystemClearsSavedChoice() {
        store.save(true)
        store.save(null)

        assertNull(store.load())
    }

    @Test
    fun choiceSurvivesReopeningDatabase() {
        val name = "theme_test_${System.nanoTime()}.db"
        try {
            LocalDatabase(context, name).use { SqliteThemePreferenceStore(it).save(true) }

            LocalDatabase(context, name).use {
                assertTrue(SqliteThemePreferenceStore(it).load()!!)
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun upgradeFromVersionOneKeepsRecentlyViewed() {
        SqliteRecentlyViewedStore(database).record("a", viewedAt = 1L, limit = 10)
        val db = database.writableDatabase
        db.execSQL("DROP TABLE ${LocalDatabase.SETTINGS_TABLE}")

        database.onUpgrade(db, 1, LocalDatabase.DATABASE_VERSION)
        store.save(true)

        assertEquals(listOf("a"), SqliteRecentlyViewedStore(database).load(10))
        assertTrue(store.load()!!)
    }
}
