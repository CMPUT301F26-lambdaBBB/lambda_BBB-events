package com.example.lambda_bbb_events.controller.review

import com.example.lambda_bbb_events.model.repository.ReviewReplyRepository
import com.example.lambda_bbb_events.model.review.Review
import com.example.lambda_bbb_events.model.review.ReviewReply
import com.example.lambda_bbb_events.model.user.User
import com.example.lambda_bbb_events.model.user.UserRole

/*
 * Controller for replies under campsite reviews.
 *
 * Outstanding issues: None known.
 */

/**
 * Controller for the replies under campsite reviews.
 *
 * @property replyRepository The repository for [ReviewReply].
 */
class ReviewReplyController(
    val replyRepository: ReviewReplyRepository = ReviewReplyRepository()
) {
    /**
     * Gets the replies to a review, oldest first, so they read like a conversation.
     *
     * @param review The review.
     * @return The replies of the review (sorted by oldest to newest)
     */
    fun getReplies(review: Review): List<ReviewReply> {
        return replyRepository.getRepliesFor(review.reviewId).sortedBy { it.repliedAt }
    }

    /**
     * Checks if a user can reply to reviews. Anyone who is signed in can.
     *
     * @param user The user, or `null` if nobody is signed in.
     * @return `true` if the user is signed in, `false` otherwise (null).
     */
    fun canReply(user: User?): Boolean = user != null

    /**
     * Checks if a user can delete a reply. Users can delete their own replies, and admins can
     * delete anyone's.
     *
     * @param reply The reply to delete.
     * @param user The user, or `null` if nobody is signed in.
     */
    fun canDeleteReply(reply: ReviewReply, user: User?): Boolean {
        return user != null && (reply.authorId == user.deviceId || user.role == UserRole.ADMIN)
    }

    /**
     * Saves a reply to a review. Spaces around the text are removed.
     *
     * @param review The review being replied to.
     * @param user The user replying, or `null` if nobody is signed in.
     * @param text What the user wrote.
     * @return `null` if the reply was saved. An error message otherwise.
     */
    suspend fun submitReply(review: Review, user: User?, text: String): String? {
        if (user == null) {
            return "Sign in to reply."
        }
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return "Please write a reply."
        }
        if (trimmed.length > ReviewReply.MAX_TEXT_LENGTH) {
            return "Your reply must be at most ${ReviewReply.MAX_TEXT_LENGTH} characters."
        }
        val reply = ReviewReply(replyRepository.newReplyId(), review.reviewId, user.deviceId, trimmed)
        return try {
            replyRepository.add(reply)
            null
        } catch (_: Exception) {
            "Could not send your reply. Please try again."
        }
    }

    /**
     * Deletes a reply.
     *
     * @param reply The reply to delete.
     * @param user The user deleting it, or `null` if nobody is signed in.
     * @return `true` if the reply was deleted, `false` if the user cannot delete it or
     * deleting it failed.
     */
    suspend fun deleteReply(reply: ReviewReply, user: User?): Boolean {
        return canDeleteReply(reply, user) && try {
            replyRepository.delete(reply.replyId)
            true
        } catch (_: Exception) {
            false
        }
    }
}
