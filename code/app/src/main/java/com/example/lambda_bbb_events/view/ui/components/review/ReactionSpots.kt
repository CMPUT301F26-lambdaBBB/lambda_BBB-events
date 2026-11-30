package com.example.lambda_bbb_events.view.ui.components.review

import com.example.lambda_bbb_events.model.review.ReviewReaction
import kotlin.random.Random

/*
 * Works out where emoji reactions sit around the edge of a review card.
 *
 * Outstanding issues: None known.
 */

/**
 * Picks a spot on the edge of a review for an emoji. Each emoji gets its own part of the edge,
 * so different emojis never share a spot, and sits at a random place in it. The spots are
 * random but come from the review's ID, so they are the same on every screen and every time
 * the review is shown.
 *
 * @param reviewId The ID of the review.
 * @param emoji The emoji, one of [ReviewReaction.EMOJIS].
 * @param width How wide the review is.
 * @param height How tall the review is.
 * @return How far across and down the review the spot is.
 */
internal fun spotAround(reviewId: String, emoji: String, width: Float, height: Float): Pair<Float, Float> {
    val random = Random(reviewId.hashCode())
    val part = ReviewReaction.EMOJIS.shuffled(random).indexOf(emoji)
    val placeInPart = List(ReviewReaction.EMOJIS.size) { 0.2f + 0.6f * random.nextFloat() }[part]
    val perimeter = 2 * (width + height)
    return pointOnEdge((part + placeInPart) / ReviewReaction.EMOJIS.size * perimeter, width, height)
}

/**
 * Finds a spot on the edge of a review card whose bottom part grows and shrinks. Spots on the
 * top and sides are worked out from the part above the bottom part, so they stay put when it
 * changes size. Spots on the bottom stay on the bottom edge.
 *
 * @param reviewId The ID of the review.
 * @param emoji The emoji, one of [ReviewReaction.EMOJIS].
 * @param width How wide the card is.
 * @param height How tall the whole card is.
 * @param growingHeight How tall the bottom part that grows and shrinks is.
 * @return How far across and down the card the spot is.
 */
internal fun spotOnCard(reviewId: String, emoji: String, width: Float, height: Float, growingHeight: Float): Pair<Float, Float> {
    val steadyHeight = height - growingHeight
    val (x, y) = spotAround(reviewId, emoji, width, steadyHeight)
    return x to if (y == steadyHeight) height else y
}

/**
 * Finds the point on the edge of a rectangle reached by going clockwise from its top left
 * corner.
 *
 * @param distance How far to go along the edge.
 * @param width How wide the rectangle is.
 * @param height How tall the rectangle is.
 */
private fun pointOnEdge(distance: Float, width: Float, height: Float): Pair<Float, Float> {
    return when {
        distance < width -> distance to 0f
        distance < width + height -> width to distance - width
        distance < 2 * width + height -> 2 * width + height - distance to height
        else -> 0f to 2 * (width + height) - distance
    }
}
