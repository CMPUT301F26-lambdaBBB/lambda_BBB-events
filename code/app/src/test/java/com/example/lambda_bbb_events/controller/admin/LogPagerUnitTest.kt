package com.example.lambda_bbb_events.controller.admin

import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.local.InMemoryNotificationLogStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/*
 * Unit tests for LogPager paging and searching the local notification logs.
 *
 * Outstanding issues: None known.
 */

class LogPagerUnitTest {
    private val store = InMemoryNotificationLogStore()
    private val pager = LogPager(store, pageSize = 2)

    /** Five logs, log-5 newest; log-2 and log-4 mention "raccoon". */
    @Before
    fun setup() {
        store.upsert(
            (1..5).map { number ->
                AdminLog(
                    id = "log-$number",
                    timestamp = number.toLong(),
                    content = if (number % 2 == 0) "Raccoon sighting" else "Gates open"
                )
            }
        )
    }

    /** The IDs of the logs on the current page matching [query]. */
    private fun pageIds(query: String = "") = pager.load(query).map { it.id }

    @Test
    fun firstPageHoldsTheNewestLogs() {
        assertEquals(listOf("log-5", "log-4"), pageIds())
        assertTrue(pager.hasNext)
        assertFalse(pager.hasPrevious)
    }

    @Test
    fun nextAndPreviousMoveThroughPages() {
        pageIds()
        pager.next()
        assertEquals(listOf("log-3", "log-2"), pageIds())

        pager.next()
        assertEquals(listOf("log-1"), pageIds())
        assertFalse(pager.hasNext)

        pager.previous()
        assertEquals(listOf("log-3", "log-2"), pageIds())
    }

    @Test
    fun nextDoesNothingOnTheLastPage() {
        repeat(5) {
            pageIds()
            pager.next()
        }

        assertEquals(2, pager.pageIndex)
    }

    @Test
    fun searchLooksThroughEveryLogNotJustThePage() {
        assertEquals(listOf("log-4", "log-2"), pageIds("RACCOON"))
        assertFalse(pager.hasNext)
    }

    @Test
    fun narrowerSearchMovesBackToTheLastPageWithLogs() {
        pageIds()
        pager.next()
        pager.next()

        assertEquals(listOf("log-4", "log-2"), pageIds("raccoon"))
        assertEquals(0, pager.pageIndex)
    }

    @Test
    fun newLogsAppearOnTheFirstPage() {
        pageIds()
        store.upsert(listOf(AdminLog(id = "log-6", timestamp = 6)))

        assertEquals(listOf("log-6", "log-5"), pageIds())
    }

    @Test
    fun resetGoesBackToTheFirstPage() {
        pageIds()
        pager.next()

        pager.reset()

        assertEquals(0, pager.pageIndex)
    }
}
