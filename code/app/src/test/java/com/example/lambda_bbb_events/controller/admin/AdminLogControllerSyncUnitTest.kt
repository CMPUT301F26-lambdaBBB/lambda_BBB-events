package com.example.lambda_bbb_events.controller.admin

import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.admin.LogType
import com.example.lambda_bbb_events.model.local.InMemoryNotificationLogStore
import com.example.lambda_bbb_events.model.repository.AdminLogRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/*
 * Unit tests for how AdminLogController copies notification logs from the database into its
 * local copy.
 *
 * Outstanding issues: None known.
 */

class AdminLogControllerSyncUnitTest {
    private val repository = mockk<AdminLogRepository>()
    private val store = InMemoryNotificationLogStore()

    /** Makes a log with [id] sent at [timestamp]. */
    private fun log(id: String, timestamp: Long) = AdminLog(id = id, timestamp = timestamp)

    @Test
    fun syncCopiesEachBatchIntoTheLocalCopy() = runTest {
        val controller = AdminLogController(repository, store, StandardTestDispatcher(testScheduler))
        every { repository.observeNotificationLogsSince(0L) } returns flowOf(
            listOf(log("a", 1), log("b", 2)),
            listOf(log("c", 3))
        )

        controller.syncNotificationLogs()

        assertEquals(listOf("c", "b", "a"), controller.getLogs(LogType.NOTIFICATION).map { it.id })
        assertEquals(2, controller.syncedCount)
    }

    @Test
    fun syncContinuesFromTheNewestSavedLog() = runTest {
        store.upsert(listOf(log("old", 50)))
        val controller = AdminLogController(repository, store, StandardTestDispatcher(testScheduler))
        every { repository.observeNotificationLogsSince(50L) } returns flowOf(emptyList())

        controller.syncNotificationLogs()

        verify { repository.observeNotificationLogsSince(50L) }
    }

    @Test
    fun changedLogReplacesItsOldCopy() = runTest {
        val controller = AdminLogController(repository, store, StandardTestDispatcher(testScheduler))
        every { repository.observeNotificationLogsSince(0L) } returns flowOf(
            listOf(log("a", 1).copy(content = "first")),
            listOf(log("a", 1).copy(content = "second"))
        )

        controller.syncNotificationLogs()

        assertEquals(listOf("second"), controller.getLogs(LogType.NOTIFICATION).map { it.content })
    }
}
