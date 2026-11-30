package com.example.lambda_bbb_events.controller.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.local.NotificationLogStore

/*
 * Splits the local copy of the notification logs into numbered pages for the admin logs screen.
 *
 * Outstanding issues: None known.
 */

/**
 * Splits the local copy of the notification logs into numbered pages, newest first, so only
 * one page is shown at a time however many logs there are.
 *
 * @param store The local copy of the logs.
 * @param pageSize How many logs a page holds.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Because my worry is overwhelming the device with like 10000 logs."
 * - "I realized we have a sqlite db and instead we could just sync to local copy and update
 *   the sqlite3 db."
 */
class LogPager(
    private val store: NotificationLogStore,
    private val pageSize: Int = DEFAULT_PAGE_SIZE
) {
    /** The page being shown, counting from 0. */
    var pageIndex by mutableIntStateOf(0)
        private set

    /** Whether there is a page after the one being shown. */
    var hasNext by mutableStateOf(false)
        private set

    /** Whether there is a page before the one being shown. */
    val hasPrevious: Boolean
        get() = pageIndex > 0

    /**
     * Loads the current page of logs matching [query]. If the logs no longer reach this page,
     * for example after a narrower search, the last page that has logs is loaded instead.
     * Reads the disk, so call it off the main thread.
     *
     * @param query Text to search for; blank matches every log.
     * @return The page's logs, newest first.
     */
    fun load(query: String): List<AdminLog> {
        val total = store.count(query)
        pageIndex = pageIndex.coerceAtMost(lastPageIndex(total))
        hasNext = (pageIndex + 1) * pageSize < total
        return store.page(query, pageIndex * pageSize, pageSize)
    }

    /** Moves to the next page, if there is one. */
    fun next() {
        if (hasNext) pageIndex++
    }

    /** Moves to the previous page, if there is one. */
    fun previous() {
        if (hasPrevious) pageIndex--
    }

    /** Goes back to the first page. */
    fun reset() {
        pageIndex = 0
    }

    /**
     * The index of the last page that holds any of [total] logs.
     *
     * @param total How many logs there are.
     * @return The index, 0 when there are none.
     */
    private fun lastPageIndex(total: Int): Int = maxOf(0, (total - 1) / pageSize)

    companion object {
        /** How many logs a page holds unless told otherwise. */
        const val DEFAULT_PAGE_SIZE = 20
    }
}
