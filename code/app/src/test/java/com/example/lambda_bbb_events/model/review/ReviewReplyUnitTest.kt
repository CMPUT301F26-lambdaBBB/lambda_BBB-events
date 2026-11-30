package com.example.lambda_bbb_events.model.review

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Unit tests for the ReviewReply model's validation.
 *
 * Outstanding issues: None known.
 */

class ReviewReplyUnitTest {
    private val reply = ReviewReply("reply-1", "site-1_user-1", "user-2", "Agreed!")

    @Test
    fun completeReplyIsValid() {
        assertTrue(reply.isValid())
    }

    @Test
    fun blankTextIsNotValid() {
        assertFalse(reply.copy(text = "   ").isValid())
    }

    @Test
    fun textAtTheLimitIsValidButLongerIsNot() {
        assertTrue(reply.copy(text = "a".repeat(ReviewReply.MAX_TEXT_LENGTH)).isValid())
        assertFalse(reply.copy(text = "a".repeat(ReviewReply.MAX_TEXT_LENGTH + 1)).isValid())
    }

    @Test
    fun missingIdsAreNotValid() {
        assertFalse(reply.copy(replyId = "").isValid())
        assertFalse(reply.copy(reviewId = "").isValid())
        assertFalse(reply.copy(authorId = "").isValid())
    }
}
