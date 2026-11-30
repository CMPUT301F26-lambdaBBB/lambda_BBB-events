package com.example.lambda_bbb_events.model.repository

import android.util.Log
import com.example.lambda_bbb_events.model.review.ReviewReply
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.firestore

/*
 * Manages replies to campsite reviews in Firestore.
 *
 * Outstanding issues: None known.
 */

/**
 * Handles the data in the Firestore database for the [ReviewReply] class.
 *
 * @param db The Firestore database instance.
 */
class ReviewReplyRepository(
    db: FirebaseFirestore = Firebase.firestore
) : Repository<ReviewReply>("reviewReplies", db) {

    init {
        startListening()
    }

    /**
     * Gets the ID of a review reply.
     *
     * @param item The review reply.
     * @return The reply ID.
     */
    override fun idOf(item: ReviewReply) = item.replyId

    /**
     * Converts a Firestore document into a review reply.
     *
     * @param document The Firestore document to convert.
     * @return The review reply, or null if conversion fails or the reply is invalid.
     */
    override fun fromDocument(document: DocumentSnapshot): ReviewReply? =
        document.toObject(ReviewReply::class.java)?.takeIf { it.isValid() }

    /**
     * Logs an error that occurs while listening for Firestore updates.
     *
     * @param error The Firestore error.
     */
    override fun onListenError(error: FirebaseFirestoreException) {
        Log.e("ReviewReplyRepository", "listener error", error)
    }

    /**
     * Makes a new, unused ID for a reply.
     *
     * @return A new reply ID.
     */
    fun newReplyId(): String = collectionRef.document().id

    /**
     * Gets every reply to a review from the cache.
     *
     * @param reviewId The ID of the review.
     * @return The replies to the review
     */
    fun getRepliesFor(reviewId: String): List<ReviewReply> =
        cached.filter { it.reviewId == reviewId }
}
