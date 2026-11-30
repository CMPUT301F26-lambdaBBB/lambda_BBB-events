package com.example.lambda_bbb_events.controller.review

import com.example.lambda_bbb_events.model.repository.ReviewReplyRepository
import com.example.lambda_bbb_events.model.review.Review
import com.example.lambda_bbb_events.model.review.ReviewReply
import com.example.lambda_bbb_events.model.user.Admin
import com.example.lambda_bbb_events.model.user.Entrant
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Date

/*
 * Unit tests for ReviewReplyController ordering, saving and validating replies.
 *
 * Outstanding issues: None known.
 */

class ReviewReplyControllerUnitTest {
    private val replies = mockk<ReviewReplyRepository>()
    private val controller = ReviewReplyController(replies)

    private val review = Review("site-1_user-1", "site-1", "user-1", rating = 4)
    private val ed = Entrant(deviceId = "user-2")
    private val admin = Admin(deviceId = "admin-1")
    private val savedReply = slot<ReviewReply>()

    @Before
    fun setup() {
        every { replies.newReplyId() } returns "reply-1"
        coEvery { replies.add(capture(savedReply)) } just runs
        coEvery { replies.delete(any<String>()) } just runs
    }

    @Test
    fun repliesAreOldestFirst() {
        val older = ReviewReply("a", review.reviewId, "user-2", "First", Date(1_000))
        val newer = ReviewReply("b", review.reviewId, "user-3", "Second", Date(2_000))
        every { replies.getRepliesFor(review.reviewId) } returns listOf(newer, older)

        assertEquals(listOf(older, newer), controller.getReplies(review))
    }

    @Test
    fun replyIsTrimmedAndSaved() = runTest {
        assertNull(controller.submitReply(review, ed, "  Agreed!  "))

        assertEquals(ReviewReply("reply-1", review.reviewId, "user-2", "Agreed!", savedReply.captured.repliedAt), savedReply.captured)
    }

    @Test
    fun blankOrTooLongRepliesAreRefused() = runTest {
        assertEquals("Please write a reply.", controller.submitReply(review, ed, "   "))
        assertTrue(controller.submitReply(review, ed, "a".repeat(ReviewReply.MAX_TEXT_LENGTH + 1))!!.contains("at most"))
        coVerify(exactly = 0) { replies.add(any()) }
    }

    @Test
    fun signedOutUsersCannotReply() = runTest {
        assertFalse(controller.canReply(null))
        assertEquals("Sign in to reply.", controller.submitReply(review, null, "Hi"))
    }

    @Test
    fun onlyTheAuthorOrAnAdminCanDeleteAReply() = runTest {
        val reply = ReviewReply("reply-1", review.reviewId, "user-2", "Hi")

        assertFalse(controller.deleteReply(reply, Entrant(deviceId = "someone-else")))
        assertTrue(controller.deleteReply(reply, ed))
        assertTrue(controller.deleteReply(reply, admin))
    }
}
