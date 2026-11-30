package com.example.lambda_bbb_events.model.services

import android.util.Log
import com.example.lambda_bbb_events.model.notifications.Notification
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/*
 * Receives Firebase Cloud Messaging messages and handles token updates.
 *
 * Outstanding issues: None known.
 */

/**
 * Receives incoming Firebase Cloud Messaging messages
 * and handles registration token updates.
 */
class FirebaseNotificationService : FirebaseMessagingService() {

    companion object {

        private val _incomingNotifications =
            MutableSharedFlow<Notification>(
                extraBufferCapacity = 16
            )

        /** A flow of incoming notifications received by the service. */
        val incomingNotifications =
            _incomingNotifications.asSharedFlow()
    }

    /**
     * Handles an incoming Firebase Cloud Messaging message.
     *
     * Chat message pushes are skipped, since this only runs while the app is open and
     * [IncomingMessageListener] already notifies about chat messages then.
     *
     * @param message The message received from Firebase.
     */
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        if (isChatMessage(message)) return

        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Campsite Notification"

        val body = message.notification?.body
            ?: message.data["body"]
            ?: return

        val notification = Notification(
            title = title,
            message = body
        )

        _incomingNotifications.tryEmit(notification)

        Log.d("FCM", "Notification received")
    }

    /**
     * Whether [message] is a push for a new chat message, which the `notifyNewChatMessage`
     * Cloud Function marks with `type` = `chat`.
     *
     * @param message The message received from Firebase.
     * @return `true` for chat message pushes.
     */
    private fun isChatMessage(message: RemoteMessage): Boolean =
        message.data["type"] == "chat"

    /**
     * Saves the new Firebase Cloud Messaging registration token.
     *
     * @param token The updated FCM registration token.
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val deviceId = android.provider.Settings.Secure.getString(
            applicationContext.contentResolver,
            android.provider.Settings.Secure.ANDROID_ID
        )
        FcmTokenRegistrar.save(deviceId, token)
    }
}