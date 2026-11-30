package com.example.lambda_bbb_events.view.ui.components.messaging

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.view.ui.components.logs.formatLogTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

/*
 * The list of waitlist messages a campsite owner has sent, kept up to date as they send more.
 *
 * Outstanding issues: Messages are grouped by campsite, not by lottery, because logs do not
 * store a lottery ID.
 */

/**
 * What the owner sees of their sent notifications: still loading, loaded, or failed.
 */
private sealed interface SentState {
    data object Loading : SentState
    data class Loaded(val logs: List<AdminLog>) : SentState
    data object Failed : SentState
}

/**
 * Shows the notifications a campsite owner sent, kept up to date as they send more.
 *
 * @param sentLogs The owner's sent notifications, newest first, each time one is added.
 * @param modifier Modifier applied to the section.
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
@Composable
fun SentMessagesSection(sentLogs: Flow<List<AdminLog>>, modifier: Modifier = Modifier) {
    val state by produceState<SentState>(SentState.Loading, sentLogs) {
        try {
            sentLogs.collect { value = SentState.Loaded(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            value = SentState.Failed
        }
    }

    when (val current = state) {
        SentState.Loading -> SentMessagesList(logs = null, modifier = modifier)
        is SentState.Loaded -> SentMessagesList(logs = current.logs, modifier = modifier)
        SentState.Failed -> SentMessagesList(logs = null, failed = true, modifier = modifier)
    }
}

/**
 * A titled list of sent notifications, each with its text, who it reached and when.
 *
 * @param logs The notifications, newest first, or `null` while they load.
 * @param failed Whether loading them failed.
 * @param modifier Modifier applied to the list.
 */
@Composable
fun SentMessagesList(logs: List<AdminLog>?, failed: Boolean = false, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (logs == null) "Sent Messages" else "Sent Messages (${logs.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("text_sent_messages_title")
        )

        val notice = when {
            failed -> "Couldn't load your sent messages."
            logs == null -> "Loading sent messages..."
            logs.isEmpty() -> "You haven't messaged a waitlist for this campsite yet."
            else -> null
        }
        notice?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("text_sent_messages_notice")
            )
        }

        logs.orEmpty().forEach { SentMessageCard(it) }
    }
}

/**
 * One sent notification: its text, who it reached and when it was sent.
 *
 * @param log The notification.
 */
@Composable
private fun SentMessageCard(log: AdminLog) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_sent_message_${log.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = log.content, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "Sent to ${recipientsOf(log)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatLogTimestamp(log.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Names the entrants a notification reached, falling back to how many there were when their
 * names weren't saved.
 *
 * @param log The notification.
 * @return Such as "Ed, Sam" or "3 entrants".
 */
fun recipientsOf(log: AdminLog): String {
    val names = log.recipientIds.mapNotNull { id -> log.recipientNames[id]?.takeIf { it.isNotBlank() } }
    if (names.size == log.recipientIds.size && names.isNotEmpty()) return names.joinToString(", ")
    return if (log.recipientIds.size == 1) "1 entrant" else "${log.recipientIds.size} entrants"
}
