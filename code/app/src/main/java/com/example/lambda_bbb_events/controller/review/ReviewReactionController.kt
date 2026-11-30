package com.example.lambda_bbb_events.controller.review

import com.example.lambda_bbb_events.model.repository.ReviewReactionRepository
import com.example.lambda_bbb_events.model.review.Review
import com.example.lambda_bbb_events.model.review.ReviewReaction
import com.example.lambda_bbb_events.model.user.User

/*
 * Controller for emoji reactions to campsite reviews.
 *
 * Outstanding issues: None known.
 */

/**
 * Controller for the emoji reactions to campsite reviews.
 *
 * @property reactionRepository The repository for [ReviewReaction].
 */
class ReviewReactionController(
    val reactionRepository: ReviewReactionRepository = ReviewReactionRepository()
) {
    /**
     * Checks if a user can react to reviews. Anyone who is signed in can.
     *
     * @param user The user, or `null` if nobody is signed in.
     * @return `true` if the user is signed in, `false` otherwise.
     */
    fun canReact(user: User?): Boolean = user != null

    /**
     * Counts how many users picked each emoji for a review, in the order of
     * [ReviewReaction.EMOJIS]. Emojis nobody picked are left out.
     *
     * @param review The review.
     * @return A map of emojis to their reaction counts.
     */
    fun reactionCounts(review: Review): Map<String, Int> {
        val reactions = reactionRepository.getReactionsFor(review.reviewId)
        return ReviewReaction.EMOJIS
            .associateWith { emoji -> reactions.count { it.emoji == emoji } }
            .filterValues { it > 0 }
    }

    /**
     * Gets a user's reaction to a review.
     *
     * @param review The review.
     * @param user The user, or `null` if nobody is signed in.
     * @return The reaction, or `null` if the user has not reacted.
     */
    fun reactionOf(review: Review, user: User?): ReviewReaction? {
        if (user == null) {
            return null
        }
        return reactionRepository.getCached(ReviewReaction.idFor(review.reviewId, user.deviceId))
    }

    /**
     * Reacts to a review with an emoji. A user has one reaction per review, so this replaces
     * any emoji they picked before.
     *
     * @param review The review to react to.
     * @param user The user reacting, or `null` if nobody is signed in.
     * @param emoji The emoji picked, one of [ReviewReaction.EMOJIS].
     * @return `true` if the reaction was saved, `false` otherwise.
     */
    suspend fun react(review: Review, user: User?, emoji: String): Boolean {
        if (user == null || emoji !in ReviewReaction.EMOJIS) {
            return false
        }
        val reactionId = ReviewReaction.idFor(review.reviewId, user.deviceId)
        return try {
            reactionRepository.add(ReviewReaction(reactionId, review.reviewId, user.deviceId, emoji))
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Removes a user's reaction from a review.
     *
     * @param review The review.
     * @param user The user, or `null` if nobody is signed in.
     * @return `true` if the reaction was removed, `false` otherwise.
     */
    suspend fun removeReaction(review: Review, user: User?): Boolean {
        return user != null && try {
            reactionRepository.delete(ReviewReaction.idFor(review.reviewId, user.deviceId))
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Reacts to a review with an emoji, or removes the user's reaction if it is the emoji they
     * already picked.
     *
     * @param review The review.
     * @param user The user reacting, or `null` if nobody is signed in.
     * @param emoji The emoji picked, one of [ReviewReaction.EMOJIS].
     * @return `true` if the reaction was saved or removed, `false` otherwise.
     */
    suspend fun toggleReaction(review: Review, user: User?, emoji: String): Boolean {
        return if (reactionOf(review, user)?.emoji == emoji) {
            removeReaction(review, user)
        } else {
            react(review, user, emoji)
        }
    }
}
