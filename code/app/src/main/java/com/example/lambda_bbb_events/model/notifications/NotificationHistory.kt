package com.example.lambda_bbb_events.model.notifications

/*
 * Defines notification history entries saved locally for each user.
 *
 * Outstanding issues: None known.
 */

/**
 * Represents a notification saved in the user's history.
 *
 * @property id Unique identifier of the notification.
 * @property title Title of the notification.
 * @property message Body text of the notification.
 * @property timestamp Time when the notification was saved, in milliseconds.
 */
data class NotificationHistory(
    val id: String,
    val title: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)