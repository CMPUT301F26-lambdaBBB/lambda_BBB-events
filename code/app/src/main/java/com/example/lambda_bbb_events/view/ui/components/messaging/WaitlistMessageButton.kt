package com.example.lambda_bbb_events.view.ui.components.messaging

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.lambda_bbb_events.controller.messaging.GroupMessageSender
import com.example.lambda_bbb_events.model.lottery.WaitlistEntry
import kotlinx.coroutines.launch

/*
 * The Message Waitlist button and dialog an owner uses to message everyone on a lottery's
 * waitlist.
 *
 * Outstanding issues: None known.
 */

/** The longest message allowed, matching the limit for chat messages. */
private const val MAX_MESSAGE_LENGTH = 2000

/**
 * A button that lets a campsite owner send one message to everyone on a lottery's waitlist.
 * It opens a dialog to write the message, and once sent shows how many entrants received it.
 * The button is disabled when nobody on the waitlist can be messaged.
 *
 * @param entries The lottery's waitlist entries.
 * @param sender Sends the message to each entrant.
 * @param campsiteId The campsite the lottery is for, recorded in the admin log.
 * @param campsiteName That campsite's name, recorded in the admin log.
 * @param modifier Modifier applied to the button and its result text.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "As a campsite owner, I want to send notifications to entrants who have joined the
 *   waitlist for my campsite lottery."
 * - "That's what I was thinking make group chats possible. technically it doesn't need to be
 *   a group chat but a group messaging system."
 */
@Composable
fun WaitlistMessageButton(
    entries: List<WaitlistEntry>,
    sender: GroupMessageSender,
    campsiteId: String = "",
    campsiteName: String = "",
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val recipientCount = GroupMessageSender.recipientsOf(entries).size
    var showDialog by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        Button(
            onClick = { showDialog = true },
            enabled = recipientCount > 0 && !isSending,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("button_message_waitlist")
        ) {
            Text(if (isSending) "Sending..." else "Message Waitlist")
        }

        resultText?.let { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("text_waitlist_message_result")
            )
        }
    }

    if (showDialog) {
        WaitlistMessageDialog(
            recipientCount = recipientCount,
            onDismiss = { showDialog = false },
            onSend = { content ->
                showDialog = false
                isSending = true
                scope.launch {
                    resultText = sender.sendToWaitlist(entries, content, campsiteId, campsiteName).summary()
                    isSending = false
                }
            }
        )
    }
}

/**
 * A dialog for writing the message sent to a lottery's waitlist.
 *
 * @param recipientCount How many entrants will receive the message.
 * @param onDismiss Called when the dialog is cancelled.
 * @param onSend Called with the message text when Send is pressed.
 */
@Composable
private fun WaitlistMessageDialog(
    recipientCount: Int,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var content by remember { mutableStateOf("") }
    val audience = if (recipientCount == 1) "1 entrant" else "$recipientCount entrants"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Message Waitlist") },
        text = {
            Column {
                Text(
                    text = "Sent to $audience in their chats with you.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= MAX_MESSAGE_LENGTH) content = it },
                    placeholder = { Text("Write a message") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .testTag("field_waitlist_message")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSend(content.trim()) },
                enabled = content.isNotBlank(),
                modifier = Modifier.testTag("button_send_waitlist_message")
            ) {
                Text("Send")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
