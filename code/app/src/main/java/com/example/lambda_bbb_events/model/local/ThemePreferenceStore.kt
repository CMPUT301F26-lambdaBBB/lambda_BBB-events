package com.example.lambda_bbb_events.model.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
/*
 * Stores and retrieves user's theme preference using the local SQLite database.
 *
 * Outstanding issues: None known.
 */

/**
 * Saves the theme the user picked in the app in the [LocalDatabase],
 * so it survives app restarts.
 *
 * When nothing is saved, the app follows Android's dark mode setting.
 * The choice is one row in the [LocalDatabase.SETTINGS_TABLE], stored as
 * "dark" or "light" under [DARK_THEME_KEY].
 *
 * Calls read and write the disk. [load] is one small query, made once at
 * startup so the first frame already uses the saved theme; [save] should be
 * made off the main thread.
 *
 * @property database The local database to store the user's theme choice in.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay so one thing I found was that dark mode doesn't stay if you select dark mode within
 *   the app. it disappears after app resets. Let's save it into the sqlite3 db we already have."
 * - "Please make sure to also document and cite your changes."
 * - "And then add a third button to the settings as system settings."
 */
class SqliteThemePreferenceStore(
    private val database: LocalDatabase
) {

    companion object {
        /** The key used to store the user's theme preference in the settings. */
        const val DARK_THEME_KEY = "dark_theme"
        private const val DARK = "dark"
        private const val LIGHT = "light"
    }

    /**
     * Loads the saved theme choice.
     *
     * @return `true` for dark mode, `false` for light mode,
     * or `null` if the user never picked one.
     */
    fun load(): Boolean? {
        val cursor = database.readableDatabase.query(
            LocalDatabase.SETTINGS_TABLE,
            arrayOf(LocalDatabase.COLUMN_VALUE),
            "${LocalDatabase.COLUMN_KEY} = ?",
            arrayOf(DARK_THEME_KEY),
            null,
            null,
            null
        )
        val value = cursor.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
        return when (value) {
            DARK -> true
            LIGHT -> false
            else -> null
        }
    }

    /**
     * Saves the user's theme choice, replacing any earlier choice.
     *
     * @param darkTheme `true` for dark mode, `false` for light mode,
     * or `null` to clear the choice and follow Android's setting again.
     */
    fun save(darkTheme: Boolean?) {
        if (darkTheme == null) {
            clear()
            return
        }
        val values = ContentValues()
        values.put(LocalDatabase.COLUMN_KEY, DARK_THEME_KEY)
        values.put(LocalDatabase.COLUMN_VALUE, if (darkTheme) DARK else LIGHT)
        database.writableDatabase.insertWithOnConflict(
            LocalDatabase.SETTINGS_TABLE,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    /**
     * Removes the saved choice, so the app follows Android's setting.
     */
    private fun clear() {
        database.writableDatabase.delete(
            LocalDatabase.SETTINGS_TABLE,
            "${LocalDatabase.COLUMN_KEY} = ?",
            arrayOf(DARK_THEME_KEY)
        )
    }
}
