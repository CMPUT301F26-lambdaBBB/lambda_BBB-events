package com.example.lambda_bbb_events.view.ui.components.review

import com.example.lambda_bbb_events.model.review.ReviewReaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Unit tests for where emoji reactions are placed on a review.
 *
 * Outstanding issues: None known.
 */

class ReactionSpotsUnitTest {
    @Test
    fun spotIsOnTheEdgeOfTheReview() {
        for (review in 1..20) {
            for (emoji in ReviewReaction.EMOJIS) {
                val (x, y) = spotAround("site-$review", emoji, 300f, 200f)
                assertTrue("($x, $y)", x in 0f..300f && y in 0f..200f)
                assertTrue("($x, $y)", x == 0f || x == 300f || y == 0f || y == 200f)
            }
        }
    }

    @Test
    fun spotIsTheSameEveryTime() {
        assertEquals(spotAround("site-1_user-1", "👍", 300f, 200f), spotAround("site-1_user-1", "👍", 300f, 200f))
    }

    @Test
    fun everyEmojiHasItsOwnSpot() {
        val spots = ReviewReaction.EMOJIS.map { spotAround("site-1_user-1", it, 300f, 200f) }
        assertEquals(ReviewReaction.EMOJIS.size, spots.toSet().size)
    }

    @Test
    fun spotsChangeFromReviewToReview() {
        val spots = (1..10).map { spotAround("site-$it", "👍", 300f, 200f) }
        assertTrue(spots.toSet().size > 1)
    }

    @Test
    fun onlyBottomSpotsMoveWhenTheBottomPartGrows() {
        for (review in 1..20) {
            for (emoji in ReviewReaction.EMOJIS) {
                val small = spotOnCard("site-$review", emoji, 300f, 200f, 40f)
                val grown = spotOnCard("site-$review", emoji, 300f, 260f, 100f)
                if (small.second == 200f) {
                    assertEquals(small.first to 260f, grown)
                } else {
                    assertEquals(small, grown)
                }
            }
        }
    }
}
