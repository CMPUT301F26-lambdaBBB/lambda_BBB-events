package com.example.lambda_bbb_events.view.ui.components.logs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.example.lambda_bbb_events.controller.AppControllers
import kotlinx.coroutines.CancellationException

/*
 * Keeps the local copy of the notification logs in sync while the admin logs screen is open.
 *
 * Outstanding issues: None known.
 */

/**
 * Keeps the local copy of the notification logs in sync while it is on screen. Draws nothing.
 * A failed sync is reported through [onError] and starts again when [retryKey] changes.
 *
 * @param controllers Application controllers.
 * @param retryKey Restarts syncing whenever it changes, such as when Retry is pressed.
 * @param onError Called with a message if syncing fails.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "I realized we have a sqlite db and instead we could just sync to local copy and update
 *   the sqlite3 db."
 */
@Composable
fun NotificationLogSync(
    controllers: AppControllers,
    retryKey: Any,
    onError: (String) -> Unit
) {
    LaunchedEffect(retryKey) {
        try {
            controllers.adminLogs.syncNotificationLogs()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(e.message ?: "Failed to sync logs.")
        }
    }
}
