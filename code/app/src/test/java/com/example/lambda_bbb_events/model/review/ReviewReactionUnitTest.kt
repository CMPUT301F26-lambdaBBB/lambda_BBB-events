package com.example.lambda_bbb_events.model.review

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Unit tests for the ReviewReaction model's IDs and allowed emojis.
 *
 * Outstanding issues: None known.
 */

class ReviewReactionUnitTest {
    private val reaction = ReviewReaction("site-1_user-1_user-2", "site-1_user-1", "user-2", "👍")

    @Test
    fun idCombinesTheReviewAndUser() {
        assertEquals("site-1_user-1_user-2", ReviewReaction.idFor("site-1_user-1", "user-2"))
    }

    @Test
    fun everyAllowedEmojiIsValid() {
        for (emoji in ReviewReaction.EMOJIS) {
            assertTrue(emoji, reaction.copy(emoji = emoji).isValid())
        }
    }

    @Test
    fun otherEmojiIsNotValid() {
        assertFalse(reaction.copy(emoji = "🔥").isValid())
        assertFalse(reaction.copy(emoji = "").isValid())
    }

    @Test
    fun wrongIdIsNotValid() {
        assertFalse(reaction.copy(reactionId = "other").isValid())
    }
}
