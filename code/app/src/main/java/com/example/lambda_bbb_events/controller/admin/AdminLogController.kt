package com.example.lambda_bbb_events.controller.admin

import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.admin.LogType
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.example.lambda_bbb_events.model.local.InMemoryNotificationLogStore
import com.example.lambda_bbb_events.model.local.NotificationLogStore
import com.example.lambda_bbb_events.model.repository.AdminLogRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/*
 * Controller for the admin logs screen: keeps the local copy of the notification logs in sync,
 * pages and searches it, and loads message logs.
 *
 * Outstanding issues: Message logs are not paged; every conversation and message is read at
 * once.
 */

/**
 * Controller responsible for managing notification and message
 * logs displayed on the admin logs screen.
 *
 * Provides access to stored logs through the repository,
 * resolves user and campsite identifiers into display names,
 * and supports filtering logs based on a search query.
 *
 * Notification logs are read from a local copy kept in sync with the database, so paging and
 * searching them needs no database reads.
 *
 * @property repository The repository used to retrieve admin logs.
 * @property logStore The local copy of the notification logs.
 * @property ioDispatcher Where disk work runs.
 */
class AdminLogController(
    private val repository: AdminLogRepository =
        AdminLogRepository(),
    private val logStore: NotificationLogStore = InMemoryNotificationLogStore(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    /** Splits the local notification logs into numbered pages. */
    val notificationPages = LogPager(logStore)

    /** Goes up by one each time new notification logs reach the local copy. */
    var syncedCount by mutableIntStateOf(0)
        private set

    /**
     * Copies new and changed notification logs into the local copy for as long as the caller
     * keeps running it, starting from the newest log already saved.
     */
    suspend fun syncNotificationLogs() {
        val since = withContext(ioDispatcher) { logStore.newestTimestamp() }
        repository.observeNotificationLogsSince(since).collect { logs ->
            withContext(ioDispatcher) { logStore.upsert(logs) }
            syncedCount++
        }
    }

    /**
     * Observes the notifications an owner sent about one of their campsites, newest first.
     *
     * @param ownerId Device ID of the owner.
     * @param campsiteId The campsite they were about.
     * @return The owner's sent notifications, each time one is added.
     */
    fun observeSentBy(ownerId: String, campsiteId: String): Flow<List<AdminLog>> =
        repository.observeLogsSentBy(ownerId, campsiteId)

    /**
     * Retrieves all owner-to-entrant message logs.
     *
     * @return A list of message logs sorted by timestamp
     * in descending order.
     */
    suspend fun getMessageLogs(): List<AdminLog> {
        return repository.getMessageLogs()
    }

    /**
     * Retrieves logs of the specified type. Notification logs are the current page of
     * [notificationPages] matching [query], searched across every saved log; message logs
     * are all loaded and [query] is ignored, so filter them with [searchLogs].
     *
     * @param type The type of logs to retrieve.
     * @param query Text to search notification logs for; blank matches all.
     * @return The logs, newest first.
     */
    suspend fun getLogs(type: LogType, query: String = ""): List<AdminLog> {
        return when (type) {
            LogType.NOTIFICATION -> withContext(ioDispatcher) { notificationPages.load(query) }
            LogType.MESSAGE -> getMessageLogs()
        }
    }

    /**
     * Resolves user and campsite identifiers into display names.
     *
     * Uses existing user and campsite information to display
     * readable names instead of database identifiers.
     *
     * The original identifiers are preserved for internal use.
     *
     * @param logs The logs containing user and campsite identifiers.
     * @param profileNames A map of user IDs to usernames.
     * @param campsiteNames A map of campsite IDs to campsite names.
     * @return A list of logs containing resolved display names.
     */
    fun resolveLogNames(
        logs: List<AdminLog>,
        profileNames: Map<String, String>,
        campsiteNames: Map<String, String>
    ): List<AdminLog> {

        return logs.map { log ->

            log.copy(
                senderName = profileNames[log.senderId]
                    ?: log.senderName,

                recipientNames = log.recipientIds.associateWith {
                        recipientId ->

                    profileNames[recipientId]
                        ?: log.recipientNames[recipientId]
                        ?: "Unknown recipient"
                },

                campsiteName = campsiteNames[log.campsiteId]
                    ?: log.campsiteName
            )
        }
    }

    /**
     * Filters a list of logs based on a search query.
     *
     * The search is case-insensitive and checks the title,
     * content, sender name, recipient names, campsite name,
     * and their corresponding identifiers.
     *
     * Returns all logs if the search query is empty.
     *
     * @param logs The list of logs to filter.
     * @param query The search query entered by the administrator.
     * @return A list of logs matching the search query.
     */
    fun searchLogs(
        logs: List<AdminLog>,
        query: String
    ): List<AdminLog> {

        val searchQuery = query.trim()

        if (searchQuery.isEmpty()) {
            return logs
        }

        return logs.filter { log ->

            log.title.contains(
                searchQuery, ignoreCase = true
            ) ||

                    log.content.contains(
                        searchQuery, ignoreCase = true
                    ) ||

                    log.senderText.contains(
                        searchQuery, ignoreCase = true
                    ) ||

                    log.senderId.contains(
                        searchQuery, ignoreCase = true
                    ) ||

                    log.campsiteText.contains(
                        searchQuery, ignoreCase = true
                    ) ||

                    log.campsiteId.contains(
                        searchQuery, ignoreCase = true
                    ) ||

                    log.recipientText.contains(
                        searchQuery, ignoreCase = true
                    ) ||

                    log.recipientNames.values.any {
                        it.contains(searchQuery, ignoreCase = true)
                    } ||

                    log.recipientIds.any {
                        it.contains(searchQuery, ignoreCase = true)
                    }
        }
    }
}