package com.example.lambda_bbb_events.view.ui.components.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lambda_bbb_events.model.review.ReviewReaction
import kotlin.math.roundToInt

/*
 * Shows the emoji reactions around a campsite review, and the tray to pick one.
 *
 * Outstanding issues: None known.
 */

/**
 * Places content so its center is at a point, measured from the parent's top left corner.
 *
 * @param center Gets how far across and down the point is. It is read while placing, so
 * changes only move the content.
 */
private fun Modifier.centeredAt(center: () -> Pair<Float, Float>): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(placeable.width, placeable.height) {
        val (x, y) = center()
        placeable.place(x.roundToInt() - placeable.width / 2, y.roundToInt() - placeable.height / 2)
    }
}

/**
 * Displays an emoji at its spot on a review, with how many users picked it when more than one
 * did.
 *
 * @param emoji The emoji.
 * @param count How many users picked it.
 * @param isMine Whether the user picked it, which highlights it.
 * @param spot Gets how far across and down the review the emoji goes.
 * @param onTap Called when the emoji is tapped, or `null` if it cannot be.
 */
@Composable
private fun PlacedEmoji(emoji: String, count: Int, isMine: Boolean, spot: () -> Pair<Float, Float>, onTap: (() -> Unit)?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .centeredAt(spot)
            .then(if (isMine) Modifier.background(MaterialTheme.colorScheme.secondaryContainer, CircleShape) else Modifier)
            .then(if (onTap != null) Modifier.clip(CircleShape).clickable(onClick = onTap) else Modifier)
            .padding(horizontal = 2.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("placedReaction_$emoji")
    ) {
        Text(text = emoji, style = MaterialTheme.typography.headlineSmall)
        if (count > 1) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Displays the emojis users reacted to a review with, each at its own spot. Meant to be drawn
 * over the review, in a box the size of the review.
 *
 * @param counts How many users picked each emoji.
 * @param mine The emoji the user picked, or `null` if they have not reacted.
 * @param spotOf Gets how far across and down the review an emoji goes.
 * @param onTap Called with the emoji tapped, or `null` if they cannot be tapped.
 */
@Composable
internal fun PlacedReactions(
    counts: Map<String, Int>,
    mine: String?,
    spotOf: (String) -> Pair<Float, Float>,
    onTap: ((String) -> Unit)?
) {
    for ((emoji, count) in counts) {
        PlacedEmoji(
            emoji = emoji,
            count = count,
            isMine = emoji == mine,
            spot = { spotOf(emoji) },
            onTap = onTap?.let { { it(emoji) } }
        )
    }
}

/**
 * Displays every emoji users can react with side by side.
 *
 * @param onPick Called with the emoji tapped.
 */
@Composable
internal fun EmojiTray(onPick: (String) -> Unit) {
    Row(modifier = Modifier.testTag("emojiTray"), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (emoji in ReviewReaction.EMOJIS) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onPick(emoji) }
                    .testTag("pickReaction_$emoji")
            ) {
                Text(emoji, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
