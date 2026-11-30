package com.example.lambda_bbb_events.model.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/*
 * Provides local storage for recently viewed campsites and device settings.
 *
 * Outstanding issues: None known.
 */

/**
 * Saves which campsites were viewed and when, so they survive app restarts.
 */
interface RecentlyViewedStore {
    /**
     * Loads the most recently viewed campsite IDs.
     *
     * @param limit The maximum number of IDs to load.
     * @return The campsite IDs, most recently viewed first.
     */
    fun load(limit: Int): List<String>

    /**
     * Records that a campsite was viewed, keeping only the [limit] most recent views.
     *
     * @param campsiteId The ID of the viewed campsite.
     * @param viewedAt When the campsite was viewed, in milliseconds since the epoch.
     * @param limit The maximum number of views to keep.
     */
    fun record(campsiteId: String, viewedAt: Long, limit: Int)
}

/**
 * Keeps recently viewed campsites in memory only. Used in tests, where no database is available.
 */
class InMemoryRecentlyViewedStore : RecentlyViewedStore {
    /** When each campsite was last viewed, keyed by campsite ID. */
    private val views = mutableMapOf<String, Long>()


    /**
     * Loads the most recently viewed campsite IDs.
     *
     * @param limit The maximum number of IDs to load.
     * @return The campsite IDs, sorted by most recently viewed.
     */
    override fun load(limit: Int): List<String> {
        val newestFirst = views.entries.sortedByDescending { it.value }

        val ids = mutableListOf<String>()
        for ((key) in newestFirst.take(limit)) {
            ids.add(key)
        }
        return ids
    }

    /**
     * Records a campsite view, keeping only the most recent views.
     *
     * @param campsiteId The ID of the viewed campsite.
     * @param viewedAt The time the campsite was viewed, in milliseconds.
     * @param limit The maximum number of views to keep.
     */
    override fun record(campsiteId: String, viewedAt: Long, limit: Int) {
        views[campsiteId] = viewedAt

        // Forget the views that are no longer among the most recent
        val kept = load(limit)
        for (id in views.keys.toList()) {
            if (id !in kept) {
                views.remove(id)
            }
        }
    }
}

/**
 * The app's local SQLite database on this device.
 *
 * Tables:
 * - [RECENTLY_VIEWED_TABLE]: campsites viewed on this device, used by [SqliteRecentlyViewedStore].
 * - [SETTINGS_TABLE]: device settings as key-value pairs, such as the theme saved by
 *   [SqliteThemePreferenceStore]. Added in version 2.
 * - [NOTIFICATION_LOGS_TABLE]: a local copy of the notification logs admins review, kept in
 *   sync by [SqliteNotificationLogStore]. Added in version 3.
 *
 * @param context The application context.
 * @param name The database file name, or `null` for a database held in memory.
 */
class LocalDatabase(

//    Reference:
//    Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
//    https://claude.com/claude-code
//    Changed with the help of this AI tool (settings table, version 2 upgrade).
//    Prompts:
//      - "Okay so one thing I found was that dark mode doesn't stay if you select dark mode within
//          the app. it disappears after app resets. Let's save it into the sqlite3 db we already have."
//      - "Please make sure to also document and cite your changes."
    context: Context,
    name: String? = DATABASE_NAME
) : SQLiteOpenHelper(context, name, null, DATABASE_VERSION) {

    companion object {
        /** The name of the local database file. */
        const val DATABASE_NAME = "lambda_local.db"

        /** The current database version. */
        const val DATABASE_VERSION = 3

        /** The recently viewed campsites table. */
        const val RECENTLY_VIEWED_TABLE = "recently_viewed"

        /** The campsite ID column. */
        const val COLUMN_CAMPSITE_ID = "campsite_id"

        /** The column with data when a campsite was viewed. */
        const val COLUMN_VIEWED_AT = "viewed_at"

        /** The device settings table. */
        const val SETTINGS_TABLE = "settings"

        /** The setting's key column. */
        const val COLUMN_KEY = "key"

        /** The setting's value column. */
        const val COLUMN_VALUE = "value"

        /** The local copy of the notification logs. */
        const val NOTIFICATION_LOGS_TABLE = "notification_logs"
    }

    /**
     * Creates the recently viewed and settings tables.
     *
     * @param db The database in which to create the tables.
     */
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $RECENTLY_VIEWED_TABLE (
                $COLUMN_CAMPSITE_ID TEXT PRIMARY KEY NOT NULL,
                $COLUMN_VIEWED_AT INTEGER NOT NULL
            )
            """.trimIndent()
        )
        createSettingsTable(db)
        SqliteNotificationLogStore.createTable(db)
    }

    /**
     * Adds the tables that databases made by older versions are missing, keeping the data
     * already saved: the settings table (version 2) and the notification logs table (version 3).
     *
     * @param db The database to upgrade.
     * @param oldVersion The previous database version.
     * @param newVersion The new database version.
     */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createSettingsTable(db)
        }
        if (oldVersion < 3) {
            SqliteNotificationLogStore.createTable(db)
        }
    }

    /**
     * Creates the table of device settings, one value per key.
     *
     * @param db The database to create the table in.
     */
    private fun createSettingsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $SETTINGS_TABLE (
                $COLUMN_KEY TEXT PRIMARY KEY NOT NULL,
                $COLUMN_VALUE TEXT NOT NULL
            )
            """.trimIndent()
        )
    }
}

/**
 * Stores recently viewed campsites in the [LocalDatabase].
 *
 * Calls read and write the disk, so they should be made off the main thread.
 *
 * @property database The local database used to store campsite views.
 */
class SqliteRecentlyViewedStore(
    private val database: LocalDatabase
) : RecentlyViewedStore {

    /**
     * Loads the most recently viewed campsite IDs.
     *
     * @param limit The maximum number of IDs to load.
     * @return The campsite IDs, sorted by most recently viewed.
     */
    override fun load(limit: Int): List<String> {
        val ids = mutableListOf<String>()
        val cursor = database.readableDatabase.query(
            LocalDatabase.RECENTLY_VIEWED_TABLE,
            arrayOf(LocalDatabase.COLUMN_CAMPSITE_ID),
            null,
            null,
            null,
            null,
            "${LocalDatabase.COLUMN_VIEWED_AT} DESC",
            limit.toString()
        )
        while (cursor.moveToNext()) {
            ids.add(cursor.getString(0))
        }
        cursor.close()
        return ids
    }

    /**
     * Records a campsite view, keeping only the most recent views.
     *
     * @param campsiteId The ID of the viewed campsite.
     * @param viewedAt The time the campsite was viewed, in milliseconds.
     * @param limit The maximum number of views to keep.
     */
    override fun record(campsiteId: String, viewedAt: Long, limit: Int) {
        val db = database.writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues()
            values.put(LocalDatabase.COLUMN_CAMPSITE_ID, campsiteId)
            values.put(LocalDatabase.COLUMN_VIEWED_AT, viewedAt)
            db.insertWithOnConflict(
                LocalDatabase.RECENTLY_VIEWED_TABLE,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )

            // Keep only the most recent views
            db.execSQL(
                """
                DELETE FROM ${LocalDatabase.RECENTLY_VIEWED_TABLE}
                WHERE ${LocalDatabase.COLUMN_CAMPSITE_ID} NOT IN (
                    SELECT ${LocalDatabase.COLUMN_CAMPSITE_ID}
                    FROM ${LocalDatabase.RECENTLY_VIEWED_TABLE}
                    ORDER BY ${LocalDatabase.COLUMN_VIEWED_AT} DESC
                    LIMIT ?
                )
                """.trimIndent(),
                arrayOf(limit)
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
