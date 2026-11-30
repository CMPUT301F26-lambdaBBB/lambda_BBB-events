package com.example.lambda_bbb_events.model.message

import com.google.firebase.Timestamp

/*
 * Stores notification preferences for individual contacts.
 *
 * Outstanding issues: None known.
 */

/**
 * Represents a user's notification preferences for a contact.
 *
 * Supports permanent muting, temporary muting,
 * and enabling notifications.
 *
 * @property contactId Device ID of the contact.
 * @property muted Whether notifications are muted.
 * @property mutedUntil Time when temporary muting expires.
 * Null represents indefinite muting when muted is true.
 */
class NotificationPreference(
    val contactId: String = "",
    val muted: Boolean = false,
    val mutedUntil: Timestamp? = null
) {

    /**
     * Checks whether notifications are currently muted.
     *
     * @return True if notifications are muted indefinitely
     * or the temporary mute has not expired.
     */
    fun isMuted(): Boolean {
        return muted && mutedUntil?.let {
            it > Timestamp.now()
        } ?: true
    }
}