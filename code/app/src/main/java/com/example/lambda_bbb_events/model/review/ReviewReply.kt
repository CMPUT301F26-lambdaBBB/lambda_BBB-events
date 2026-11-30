package com.example.lambda_bbb_events.model.review

import com.google.firebase.firestore.Exclude
import java.util.Date

/*
 * Defines the replies users write under campsite reviews.
 *
 * Outstanding issues: None known.
 */

/**
 * A reply to a [Review]. Replies are listed under the review in the order they were written.
 *
 * @property replyId The unique ID of the reply.
 * @property reviewId The ID of the review being replied to.
 * @property authorId The device ID of the user who wrote the reply.
 * @property text What the user wrote.
 * @property repliedAt When the reply was written.
 */
data class ReviewReply(
    val replyId: String = "",
    val reviewId: String = "",
    val authorId: String = "",
    val text: String = "",
    val repliedAt: Date = Date()
) {
    /**
     * Whether the reply has its IDs, and text that is not blank or too long.
     *
     * @return 'true' if the reply is valid, and 'false' if otherwise.
     */
    @Exclude
    fun isValid(): Boolean {
        return replyId.isNotBlank() && reviewId.isNotBlank() && authorId.isNotBlank() &&
                text.isNotBlank() && text.length <= MAX_TEXT_LENGTH
    }

    companion object {
        /** The longest reply, in characters. */
        const val MAX_TEXT_LENGTH = 300
    }
}
