package com.example.lambda_bbb_events.controller.review

import com.example.lambda_bbb_events.model.repository.ReviewReactionRepository
import com.example.lambda_bbb_events.model.review.Review
import com.example.lambda_bbb_events.model.review.ReviewReaction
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/*
 * Unit tests for ReviewReactionController adding, counting and removing emoji reactions.
 *
 * Outstanding issues: None known.
 */

class ReviewReactionControllerUnitTest {
    private val reactions = mockk<ReviewReactionRepository>()
    private val controller = ReviewReactionController(reactions)

    private val review = Review("site-1_user-1", "site-1", "user-1", rating = 4)
    private val ed = Entrant(deviceId = "user-2")
    private val edsReactionId = ReviewReaction.idFor(review.reviewId, "user-2")
    private val savedReaction = slot<ReviewReaction>()

    private fun reaction(userId: String, emoji: String) =
        ReviewReaction(ReviewReaction.idFor(review.reviewId, userId), review.reviewId, userId, emoji)

    @Before
    fun setup() {
        coEvery { reactions.add(capture(savedReaction)) } just runs
        coEvery { reactions.delete(any<String>()) } just runs
        every { reactions.getCached(any()) } returns null
    }

    @Test
    fun signedOutUsersCannotReact() = runTest {
        assertFalse(controller.canReact(null))
        assertFalse(controller.react(review, null, "👍"))
        assertFalse(controller.removeReaction(review, null))
    }

    @Test
    fun reactionCountsFollowTheEmojiOrderAndSkipUnused() {
        every { reactions.getReactionsFor(review.reviewId) } returns listOf(
            reaction("a", "😂"), reaction("b", "👍"), reaction("c", "😂")
        )

        assertEquals(listOf("👍" to 1, "😂" to 2), controller.reactionCounts(review).toList())
    }

    @Test
    fun reactingSavesTheEmoji() = runTest {
        assertTrue(controller.react(review, ed, "👍"))

        assertEquals(reaction("user-2", "👍"), savedReaction.captured)
    }

    @Test
    fun reactingAgainReplacesTheFirstReaction() = runTest {
        every { reactions.getCached(edsReactionId) } returns reaction("user-2", "👍")

        assertTrue(controller.react(review, ed, "😂"))

        assertEquals(reaction("user-2", "😂"), savedReaction.captured)
    }

    @Test
    fun removingAReactionDeletesIt() = runTest {
        assertTrue(controller.removeReaction(review, ed))

        coVerify(exactly = 1) { reactions.delete(edsReactionId) }
    }

    @Test
    fun togglingANewEmojiSavesIt() = runTest {
        every { reactions.getCached(edsReactionId) } returns reaction("user-2", "👍")

        assertTrue(controller.toggleReaction(review, ed, "😂"))

        assertEquals(reaction("user-2", "😂"), savedReaction.captured)
        coVerify(exactly = 0) { reactions.delete(any<String>()) }
    }

    @Test
    fun togglingTheSameEmojiRemovesIt() = runTest {
        every { reactions.getCached(edsReactionId) } returns reaction("user-2", "👍")

        assertTrue(controller.toggleReaction(review, ed, "👍"))

        coVerify(exactly = 1) { reactions.delete(edsReactionId) }
        coVerify(exactly = 0) { reactions.add(any()) }
    }

    @Test
    fun emojiOutsideTheSetIsRefused() = runTest {
        assertFalse(controller.react(review, ed, "🔥"))
        coVerify(exactly = 0) { reactions.add(any()) }
    }
}
