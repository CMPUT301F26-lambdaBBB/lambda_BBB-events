package com.example.lambda_bbb_events.view.ui.components.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.lambda_bbb_events.controller.review.ReviewReactionController
import com.example.lambda_bbb_events.controller.review.ReviewReplyController
import com.example.lambda_bbb_events.model.review.Review
import com.example.lambda_bbb_events.model.user.User
import kotlinx.coroutines.launch

/*
 * Shows a campsite review with the emoji reactions around it and the replies under it.
 *
 * Outstanding issues: None known.
 */

/**
 * The buttons to open the emoji tray and the reply box.
 *
 * @param onReact Called when the react button is tapped, or `null` to show no button.
 * @param onReply Called when the reply button is tapped, or `null` to show no button.
 */
@Composable
private fun ThreadButtons(onReact: (() -> Unit)?, onReply: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onReact != null) {
            IconButton(onClick = onReact, modifier = Modifier.testTag("addReaction")) {
                Icon(Icons.Outlined.AddReaction, contentDescription = "React")
            }
        }
        if (onReply != null) {
            TextButton(onClick = onReply, modifier = Modifier.testTag("replyButton")) {
                Text("Reply")
            }
        }
    }
}

/**
 * Displays a review card with the emojis users reacted with placed around its edge, and its
 * replies under it. Each emoji has its own spot, the same on every screen. Signed-in users can
 * pick an emoji from the tray or tap one on the card to pick it too, and picking the emoji they
 * already picked removes it. The emoji tray and the reply box stay hidden until their button is
 * tapped. Updates by itself when reactions or replies change.
 *
 * @param review The review to show.
 * @param reviewer The user who wrote it, or `null` if their account was deleted.
 * @param onDelete Called when the review's delete button is tapped, or `null` to show no button.
 * @param user The signed-in user, or `null` if nobody is signed in.
 * @param replies Gets, sends, and deletes the replies.
 * @param reactions Gets, saves, and removes the reactions.
 * @param nameOf Gets a user's name from their device ID, or `null` if their account was deleted.
 */
@Composable
fun ReactableReviewCard(
    review: Review,
    reviewer: User?,
    onDelete: (() -> Unit)?,
    user: User?,
    replies: ReviewReplyController,
    reactions: ReviewReactionController,
    nameOf: (String) -> String?
) {
    val scope = rememberCoroutineScope()
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var footerHeight by remember { mutableIntStateOf(0) }
    var isPicking by rememberSaveable(review.reviewId) { mutableStateOf(false) }
    var isReplying by rememberSaveable(review.reviewId) { mutableStateOf(false) }
    var error by remember(review.reviewId) { mutableStateOf<String?>(null) }
    val toggleReaction: (String) -> Unit = { emoji ->
        scope.launch { error = if (reactions.toggleReaction(review, user, emoji)) null else "Could not save your reaction." }
    }

    Box(modifier = Modifier.onSizeChanged { cardSize = it }) {
        ReviewCard(review, reviewer, onDelete) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { footerHeight = it.height },
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (reply in replies.getReplies(review)) {
                    ReplyItem(
                        reply = reply,
                        authorName = nameOf(reply.authorId),
                        onDelete = if (replies.canDeleteReply(reply, user)) {
                            { scope.launch { error = if (replies.deleteReply(reply, user)) null else "Could not delete the reply." } }
                        } else {
                            null
                        }
                    )
                }
                ThreadButtons(
                    onReact = if (reactions.canReact(user)) ({ isPicking = !isPicking }) else null,
                    onReply = if (replies.canReply(user)) ({ isReplying = !isReplying }) else null
                )
                if (isPicking) {
                    EmojiTray(onPick = { emoji ->
                        isPicking = false
                        toggleReaction(emoji)
                    })
                }
                if (isReplying) {
                    ReplyComposer(onSend = { text -> replies.submitReply(review, user, text) }, onSent = { isReplying = false })
                }
                error?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        PlacedReactions(
            counts = reactions.reactionCounts(review),
            mine = reactions.reactionOf(review, user)?.emoji,
            spotOf = { emoji ->
                spotOnCard(review.reviewId, emoji, cardSize.width.toFloat(), cardSize.height.toFloat(), footerHeight.toFloat())
            },
            onTap = if (reactions.canReact(user)) toggleReaction else null
        )
    }
}
