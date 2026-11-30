package com.example.lambda_bbb_events.view.ui.components.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lambda_bbb_events.model.review.ReviewReply
import kotlinx.coroutines.launch

/*
 * Shows the replies under a campsite review, and the box to write one.
 *
 * Outstanding issues: None known.
 */

/**
 * Displays one reply, indented under its review.
 *
 * @param reply The reply to show.
 * @param authorName The name of who wrote it, or `null` if their account was deleted.
 * @param onDelete Called when the delete button is tapped, or `null` to show no button.
 */
@Composable
internal fun ReplyItem(reply: ReviewReply, authorName: String?, onDelete: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp)
            .testTag("replyItem"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = authorName ?: "Deleted user",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(text = reply.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.testTag("deleteReply")) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete reply", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/**
 * A box to write a reply and send it.
 *
 * @param onSend Sends what was written. Returns `null` if it was sent, or an error message.
 * @param onSent Called once the reply was sent.
 */
@Composable
internal fun ReplyComposer(onSend: suspend (String) -> String?, onSent: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it.take(ReviewReply.MAX_TEXT_LENGTH) },
        placeholder = { Text("Write a reply") },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        enabled = !isSending,
        trailingIcon = {
            IconButton(
                onClick = {
                    isSending = true
                    scope.launch {
                        error = onSend(draft)
                        isSending = false
                        if (error == null) {
                            draft = ""
                            onSent()
                        }
                    }
                },
                enabled = draft.isNotBlank() && !isSending,
                modifier = Modifier.testTag("sendReply")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send reply")
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("replyInput")
    )
}
