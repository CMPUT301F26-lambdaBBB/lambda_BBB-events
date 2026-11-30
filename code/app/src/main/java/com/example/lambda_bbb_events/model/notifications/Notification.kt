package com.example.lambda_bbb_events.model.notifications

/*
 * Model classes for notifications.
 *
 * Outstanding issues: None known.
 */

/**
 * A data class for notification structure .
 *
 * @property id Unique identification for the notification which is based on current time in milliseconds.
 * @property title Title of notification.
 * @property message Body text for notification.
 */
data class Notification(
    val id: Int = System.currentTimeMillis().toInt(),
    val title: String,
    val message: String
)