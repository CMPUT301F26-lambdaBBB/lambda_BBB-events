package com.example.lambda_bbb_events.model.repository

import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.admin.LogType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/*
 * Repository for the notification and message logs admins review.
 *
 * Outstanding issues: Message logs read every conversation and message at once, so loading them
 * slows as messaging grows.
 */

/**
 * Repository responsible for retrieving notification and message
 * logs for the administrator.
 *
 * Existing messages are retrieved from the conversations collection
 * without creating duplicate message records.
 *
 * @property db The Firebase Firestore database instance.
 */
class AdminLogRepository(
    private val db: FirebaseFirestore =
        FirebaseFirestore.getInstance()
) {

    private val conversationsRef =
        db.collection("conversations")

    private val notificationLogsRef =
        db.collection("notificationLogs")

    /**
     * Records a notification a user sent to others, so admins can review it. Only the
     * recipients it actually reached should be passed in.
     *
     * The log's ID is its document's ID. The fields are written explicitly, so the log's
     * display-only properties are not stored.
     *
     * @param title A short description of the notification.
     * @param senderId Device ID of the user who sent it.
     * @param senderName Name of the user who sent it, when it was sent.
     * @param recipientIds Device IDs of the users it reached.
     * @param content The notification's text.
     * @param recipientNames Names of the recipients when it was sent, by device ID.
     * @param campsiteId The campsite it was about, if any.
     * @param campsiteName Name of that campsite when it was sent.
     */
    suspend fun logNotification(
        title: String,
        senderId: String,
        senderName: String,
        recipientIds: List<String>,
        content: String,
        recipientNames: Map<String, String> = emptyMap(),
        campsiteId: String = "",
        campsiteName: String = ""
    ) {
        val logRef = notificationLogsRef.document()
        logRef.set(
            mapOf(
                "id" to logRef.id,
                "type" to LogType.NOTIFICATION.name,
                "title" to title,
                "senderId" to senderId,
                "senderName" to senderName,
                "recipientIds" to recipientIds,
                "recipientNames" to recipientNames,
                "content" to content,
                "campsiteId" to campsiteId,
                "campsiteName" to campsiteName,
                "timestamp" to System.currentTimeMillis()
            )
        ).await()
    }

    /**
     * Observes notification logs from [since] onwards, oldest first, for keeping a local copy
     * up to date. The first result holds every such log; later results hold only the logs
     * added or changed since the previous one.
     *
     * @param since The earliest timestamp to include, in milliseconds.
     * @return The new or changed logs, each time there are some.
     */
    fun observeNotificationLogsSince(since: Long): Flow<List<AdminLog>> =
        notificationLogsRef
            .whereGreaterThanOrEqualTo("timestamp", since)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documentChanges
                    .filter { it.type != DocumentChange.Type.REMOVED }
                    .mapNotNull { toNotificationLog(it.document) }
            }

    /**
     * Observes the notifications one user sent about one campsite, newest first, so an owner
     * can look back at what they sent. Both filters are equality checks, which Firestore
     * serves without a composite index, and the logs are sorted on the device.
     *
     * @param senderId Device ID of the user who sent them.
     * @param campsiteId The campsite they were about.
     * @return Every such log, each time one is added.
     *
     * Reference:
     * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
     * https://claude.com/claude-code
     * Written with the help of this AI tool.
     * Prompts:
     * - "As a campsite owner, I want to view a list of all notifications I have sent."
     * - "you can manage lottery and there you should be able to see your past notifications
     *   sent"
     */
    fun observeLogsSentBy(senderId: String, campsiteId: String): Flow<List<AdminLog>> =
        notificationLogsRef
            .whereEqualTo("senderId", senderId)
            .whereEqualTo("campsiteId", campsiteId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { toNotificationLog(it) }
                    .sortedByDescending { it.timestamp }
            }

    /**
     * Reads a notification log from its document. The ID always comes from the document, so
     * older logs saved without an ID still get a unique one.
     *
     * @param document The log's Firestore document.
     * @return The log, or null if the document cannot be read as one.
     */
    fun toNotificationLog(document: DocumentSnapshot): AdminLog? =
        document.toObject(AdminLog::class.java)?.copy(id = document.id)

    /**
     * Retrieves messages sent by campsite owners to entrants.
     *
     * Messages sent by entrants and administrative support
     * conversations are excluded.
     *
     * The logs are sorted from newest to oldest.
     *
     * @return A list of owner-to-entrant message logs.
     */
    suspend fun getMessageLogs(): List<AdminLog> {

        val logs = mutableListOf<AdminLog>()

        val conversations = conversationsRef
            .get()
            .await()
            .documents

        for (conversation in conversations) {

            val ownerId =
                conversation.getString("ownerId") ?: continue

            val userId =
                conversation.getString("userId") ?: continue

            val campsiteId =
                conversation.getString("campsiteId") ?: continue

            if (
                ownerId == "ADMIN_SUPPORT" ||
                userId == "ADMIN_SUPPORT" ||
                campsiteId.isBlank()
            ) {
                continue
            }

            val messages = conversation.reference
                .collection("messages")
                .get()
                .await()
                .documents

            for (message in messages) {

                val senderId =
                    message.getString("senderId") ?: continue

                val recipientId =
                    message.getString("recipientId") ?: continue

                // Only include owner-to-entrant messages.
                if (
                    senderId != ownerId ||
                    recipientId != userId
                ) {
                    continue
                }

                logs.add(
                    AdminLog(
                        id = message.reference.path,
                        type = LogType.MESSAGE,
                        title = "Message from owner",
                        senderId = senderId,
                        recipientIds = listOf(recipientId),
                        content =
                            message.getString("content") ?: "",
                        campsiteId = campsiteId,
                        timestamp = getTimestamp(message)
                    )
                )
            }
        }

        return logs.sortedByDescending { it.timestamp }
    }

    /**
     * Converts a stored Firestore timestamp into milliseconds
     * since the Unix epoch.
     *
     * Supports both Firestore Timestamp objects and numeric
     * timestamps.
     *
     * @param document The Firestore document containing the timestamp.
     * @return The timestamp in milliseconds, or zero if unavailable.
     */
    private fun getTimestamp(
        document: DocumentSnapshot
    ): Long {

        return when (val timestamp = document.get("timestamp")) {

            is Timestamp -> timestamp.toDate().time

            is Number -> timestamp.toLong()

            else -> 0L
        }
    }
}