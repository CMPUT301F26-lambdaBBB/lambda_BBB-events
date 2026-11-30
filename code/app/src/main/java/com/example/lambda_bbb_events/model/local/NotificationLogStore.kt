package com.example.lambda_bbb_events.model.local

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.admin.LogType
import org.json.JSONArray
import org.json.JSONObject

/*
 * The device's local copy of the notification logs, in SQLite, so admins can page and search
 * them without database reads.
 *
 * Outstanding issues: Searches match names as they were when each notification was sent.
 */

/**
 * A local copy of the notification logs admins review. Paging and searching it needs no
 * database reads, however many logs there are.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Can you get things to start logging. Non delivered ones shouldn't be logged only ones that
 *   the admins need to know to enforce app policies. Another thing is I realized we have a
 *   sqlite db and instead we could just sync to local copy and update the sqlite3 db."
 */
interface NotificationLogStore {
    /**
     * Saves [logs], replacing any saved log with the same ID.
     *
     * @param logs The logs to save.
     */
    fun upsert(logs: List<AdminLog>)

    /**
     * The newest saved log's timestamp, so syncing can continue from there.
     *
     * @return The timestamp in milliseconds, or 0 if nothing is saved.
     */
    fun newestTimestamp(): Long

    /**
     * Loads one page of the logs matching [query], newest first.
     *
     * @param query Text to look for in a log's title, content, IDs and names; blank matches all.
     * @param offset How many matching logs to skip.
     * @param limit The most logs to load.
     * @return The page's logs.
     */
    fun page(query: String, offset: Int, limit: Int): List<AdminLog>

    /**
     * Counts the logs matching [query].
     *
     * @param query Text to look for, as in [page].
     * @return How many logs match.
     */
    fun count(query: String): Int
}

/**
 * Keeps notification logs in memory only. Used in tests, where no database is available.
 */
class InMemoryNotificationLogStore : NotificationLogStore {
    /** The saved logs, by ID. */
    private val logs = mutableMapOf<String, AdminLog>()

    override fun upsert(logs: List<AdminLog>) {
        logs.forEach { this.logs[it.id] = it }
    }

    override fun newestTimestamp(): Long = logs.values.maxOfOrNull { it.timestamp } ?: 0L

    override fun page(query: String, offset: Int, limit: Int): List<AdminLog> =
        matching(query).drop(offset).take(limit)

    override fun count(query: String): Int = matching(query).size

    /**
     * The saved logs matching [query], newest first.
     *
     * @param query Text to look for; blank matches all.
     * @return The matching logs.
     */
    private fun matching(query: String): List<AdminLog> {
        val text = query.trim()
        return logs.values
            .filter { log -> text.isEmpty() || searchableText(log).any { it.contains(text, ignoreCase = true) } }
            .sortedByDescending { it.timestamp }
    }

    /**
     * The parts of [log] a search looks in, matching the columns [SqliteNotificationLogStore]
     * searches.
     *
     * @param log The log.
     * @return Its searchable text.
     */
    private fun searchableText(log: AdminLog): List<String> =
        listOf(log.title, log.content, log.senderId, log.senderName, log.campsiteId, log.campsiteName) +
            log.recipientIds + log.recipientNames.values
}

/**
 * Stores notification logs in the [LocalDatabase].
 *
 * Calls read and write the disk, so they should be made off the main thread.
 *
 * @property database The local database holding the logs.
 */
class SqliteNotificationLogStore(
    private val database: LocalDatabase
) : NotificationLogStore {

    override fun upsert(logs: List<AdminLog>) {
        val db = database.writableDatabase
        db.beginTransaction()
        try {
            logs.forEach { log ->
                db.insertWithOnConflict(TABLE, null, valuesOf(log), SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun newestTimestamp(): Long =
        database.readableDatabase.rawQuery("SELECT MAX($TIMESTAMP) FROM $TABLE", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }

    override fun page(query: String, offset: Int, limit: Int): List<AdminLog> {
        val (where, arguments) = searchFilter(query)
        return database.readableDatabase.query(
            TABLE, null, where, arguments, null, null, "$TIMESTAMP DESC", "$offset, $limit"
        ).use { cursor -> generateSequence { if (cursor.moveToNext()) logAt(cursor) else null }.toList() }
    }

    override fun count(query: String): Int {
        val (where, arguments) = searchFilter(query)
        val sql = "SELECT COUNT(*) FROM $TABLE" + (where?.let { " WHERE $it" } ?: "")
        return database.readableDatabase.rawQuery(sql, arguments).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    /**
     * Builds the WHERE clause that finds [query] in any searchable column, ignoring case.
     * `%` and `_` in the query are matched literally.
     *
     * @param query Text to look for; blank matches all.
     * @return The clause and its arguments, or nulls when every log matches.
     */
    private fun searchFilter(query: String): Pair<String?, Array<String>?> {
        val text = query.trim()
        if (text.isEmpty()) return null to null
        val pattern = "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        val clause = SEARCHABLE_COLUMNS.joinToString(" OR ") { "$it LIKE ? ESCAPE '\\'" }
        return clause to Array(SEARCHABLE_COLUMNS.size) { pattern }
    }

    /**
     * Converts [log] into a table row. Recipient lists and names are stored as JSON text.
     *
     * @param log The log.
     * @return The row's values.
     */
    private fun valuesOf(log: AdminLog) = ContentValues().apply {
        put(ID, log.id)
        put(TYPE, log.type.name)
        put(TITLE, log.title)
        put(SENDER_ID, log.senderId)
        put(SENDER_NAME, log.senderName)
        put(RECIPIENT_IDS, JSONArray(log.recipientIds).toString())
        put(RECIPIENT_NAMES, JSONObject(log.recipientNames).toString())
        put(CONTENT, log.content)
        put(CAMPSITE_ID, log.campsiteId)
        put(CAMPSITE_NAME, log.campsiteName)
        put(TIMESTAMP, log.timestamp)
    }

    /**
     * Reads the log in the cursor's current row.
     *
     * @param cursor A cursor over the table's rows.
     * @return The log.
     */
    private fun logAt(cursor: Cursor): AdminLog {
        val recipientIds = JSONArray(cursor.text(RECIPIENT_IDS))
        val recipientNames = JSONObject(cursor.text(RECIPIENT_NAMES))
        return AdminLog(
            id = cursor.text(ID),
            type = LogType.valueOf(cursor.text(TYPE)),
            title = cursor.text(TITLE),
            senderId = cursor.text(SENDER_ID),
            senderName = cursor.text(SENDER_NAME),
            recipientIds = List(recipientIds.length()) { recipientIds.getString(it) },
            recipientNames = recipientNames.keys().asSequence().associateWith { recipientNames.getString(it) },
            content = cursor.text(CONTENT),
            campsiteId = cursor.text(CAMPSITE_ID),
            campsiteName = cursor.text(CAMPSITE_NAME),
            timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(TIMESTAMP))
        )
    }

    /**
     * Reads a text column in the cursor's current row.
     *
     * @param column The column's name.
     * @return The column's text.
     */
    private fun Cursor.text(column: String): String = getString(getColumnIndexOrThrow(column))

    companion object {
        private const val TABLE = LocalDatabase.NOTIFICATION_LOGS_TABLE
        private const val ID = "id"
        private const val TYPE = "type"
        private const val TITLE = "title"
        private const val SENDER_ID = "sender_id"
        private const val SENDER_NAME = "sender_name"
        private const val RECIPIENT_IDS = "recipient_ids"
        private const val RECIPIENT_NAMES = "recipient_names"
        private const val CONTENT = "content"
        private const val CAMPSITE_ID = "campsite_id"
        private const val CAMPSITE_NAME = "campsite_name"
        private const val TIMESTAMP = "timestamp"

        /** The columns a search looks in. */
        private val SEARCHABLE_COLUMNS = listOf(
            TITLE, CONTENT, SENDER_ID, SENDER_NAME, RECIPIENT_IDS, RECIPIENT_NAMES, CAMPSITE_ID, CAMPSITE_NAME
        )

        /**
         * Creates the notification logs table and its timestamp index, used by [LocalDatabase].
         *
         * @param db The database to create the table in.
         */
        fun createTable(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE (
                    $ID TEXT PRIMARY KEY NOT NULL,
                    $TYPE TEXT NOT NULL,
                    $TITLE TEXT NOT NULL,
                    $SENDER_ID TEXT NOT NULL,
                    $SENDER_NAME TEXT NOT NULL,
                    $RECIPIENT_IDS TEXT NOT NULL,
                    $RECIPIENT_NAMES TEXT NOT NULL,
                    $CONTENT TEXT NOT NULL,
                    $CAMPSITE_ID TEXT NOT NULL,
                    $CAMPSITE_NAME TEXT NOT NULL,
                    $TIMESTAMP INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS ${TABLE}_by_time ON $TABLE ($TIMESTAMP DESC)")
        }
    }
}
