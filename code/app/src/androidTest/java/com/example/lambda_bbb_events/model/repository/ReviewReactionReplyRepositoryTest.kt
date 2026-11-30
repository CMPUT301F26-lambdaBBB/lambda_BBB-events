package com.example.lambda_bbb_events.model.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.model.campsite.Campsite
import com.example.lambda_bbb_events.model.review.Review
import com.example.lambda_bbb_events.model.review.ReviewReaction
import com.example.lambda_bbb_events.model.review.ReviewReply
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import com.example.lambda_bbb_events.support.FirestoreTestData

/*
 * Tests review reactions, replies and their security rules against the real Firestore database.
 *
 * Outstanding issues: Needs a network connection and the published Firestore rules. A test that
 * stops before reading its data back can leave a "test-" document behind.
 */

/**
 * Tests [ReviewReactionRepository] and [ReviewReplyRepository] against the real Firestore
 * database, including the security rules: one reaction per person and review, only the listed
 * emojis, replies of 1 to 300 characters, and only on reviews that exist.
 *
 * Everything written uses "test-" IDs and is deleted after each test in [cleanUp].
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Now what about the remaining android tests that don't involve mocks since the issue with
 *   mocks is they don't check db access."
 */
@RunWith(AndroidJUnit4::class)
class ReviewReactionReplyRepositoryTest {
    private val testData = FirestoreTestData()
    private val reviews = ReviewRepository()
    private val reactions = ReviewReactionRepository()
    private val replies = ReviewReplyRepository()
    private lateinit var reviewId: String

    @Before
    fun setUp() = runBlocking {
        val campsiteId = testData.newId("campsites", prefix = "test-campsite")
        CampsiteRepository().addCampsite(Campsite(campsiteId = campsiteId, campsiteName = "Test Campsite"))
        val review = Review(Review.idFor(campsiteId, "test-reviewer"), campsiteId, "test-reviewer", 4, "Quiet")
        testData.add("reviews/" + review.reviewId)
        reviews.add(review)
        reviewId = review.reviewId
    }

    @After
    fun cleanUp() {
        reviews.stopListening()
        reactions.stopListening()
        replies.stopListening()
        testData.cleanUp()
    }

    /** A [reactor]'s [emoji] reaction to [onReview], marked for cleanup. */
    private fun reaction(reactor: String = "test-reactor", emoji: String = "👍", onReview: String = reviewId) =
        ReviewReaction(ReviewReaction.idFor(onReview, reactor), onReview, reactor, emoji)
            .also { testData.add("reviewReactions/" + it.reactionId) }

    /** A reply saying [text] to [onReview], marked for cleanup. */
    private fun reply(text: String, onReview: String = reviewId) =
        ReviewReply(replies.newReplyId(), onReview, "test-replier", text)
            .also { testData.add("reviewReplies/" + it.replyId) }

    /** Checks that [write] is refused by the security rules. */
    private suspend fun assertRejected(write: suspend () -> Unit) {
        val error = runCatching { write() }.exceptionOrNull()
        assertTrue(
            "expected PERMISSION_DENIED, got $error",
            (error as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
    }

    @Test
    fun reactionIsSavedAndReadBack() = runBlocking {
        val thumbsUp = reaction()

        reactions.add(thumbsUp)

        assertEquals(thumbsUp, reactions.get(thumbsUp.reactionId))
    }

    @Test
    fun reactingAgainReplacesTheOldReaction() = runBlocking {
        reactions.add(reaction(emoji = "👍"))

        reactions.update(reaction(emoji = "❤️"))

        assertEquals("❤️", reactions.get(reaction().reactionId)?.emoji)
    }

    @Test
    fun rulesRejectAnEmojiNotOnTheList() = runBlocking {
        assertRejected { reactions.add(reaction(emoji = "🔥")) }
    }

    @Test
    fun rulesRejectAReactionWithTheWrongId() = runBlocking {
        val misnamed = reaction().copy(reactionId = "test-wrong-id")
        testData.add("reviewReactions/test-wrong-id")

        assertRejected { reactions.add(misnamed) }
    }

    @Test
    fun rulesRejectAReactionToAMissingReview() = runBlocking {
        assertRejected { reactions.add(reaction(onReview = "test-missing-review")) }
    }

    @Test
    fun replyIsSavedAndReadBack() = runBlocking {
        val answer = reply("Thanks for staying!")

        replies.add(answer)

        assertEquals(answer, replies.get(answer.replyId))
    }

    @Test
    fun rulesAllowAReplyOfExactlyTheLimit() = runBlocking {
        val longest = reply("a".repeat(ReviewReply.MAX_TEXT_LENGTH))

        replies.add(longest)

        assertEquals(longest.text, replies.get(longest.replyId)?.text)
    }

    @Test
    fun rulesRejectAReplyOverTheLimit() = runBlocking {
        assertRejected { replies.add(reply("a".repeat(ReviewReply.MAX_TEXT_LENGTH + 1))) }
    }

    @Test
    fun rulesRejectAnEmptyReply() = runBlocking {
        assertRejected { replies.add(reply("")) }
    }

    @Test
    fun rulesRejectAReplyToAMissingReview() = runBlocking {
        assertRejected { replies.add(reply("Hello?", onReview = "test-missing-review")) }
    }
}
