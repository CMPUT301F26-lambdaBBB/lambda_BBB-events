package com.example.lambda_bbb_events.model.review

import com.google.firebase.firestore.Exclude

/*
 * Defines the emoji reactions users leave on campsite reviews.
 *
 * Outstanding issues: None known.
 */

/**
 * A user's emoji reaction to a [Review]. Each user has at most one reaction per review.
 *
 * @property reactionId The unique ID of the reaction, from [ReviewReaction.idFor].
 * @property reviewId The ID of the review reacted to.
 * @property reactorId The device ID of the user who reacted.
 * @property emoji The emoji the user picked, one of [EMOJIS].
 */
data class ReviewReaction(
    val reactionId: String = "",
    val reviewId: String = "",
    val reactorId: String = "",
    val emoji: String = ""
) {
    /**
     * Whether the reaction has the right ID for its review and user, and an allowed emoji.
     *
     * @return 'true' if reaction is valid, and 'false' if otherwise.
     */
    @Exclude
    fun isValid(): Boolean {
        return reviewId.isNotBlank() && reactorId.isNotBlank() &&
                reactionId == idFor(reviewId, reactorId) && emoji in EMOJIS
    }

    companion object {
        /** The emojis users can react with, in the order they are shown. */
        val EMOJIS = listOf("👍", "❤️", "😂", "😮", "😢", "👎")

        /**
         * Gets the ID of a user's reaction to a review. It is always the same for the same
         * user and review, so reacting again replaces the first reaction.
         *
         * @param reviewId The ID of the review.
         * @param reactorId The device ID of the user.
         */
        fun idFor(reviewId: String, reactorId: String): String {
            return reviewId + "_" + reactorId
        }
    }
}
