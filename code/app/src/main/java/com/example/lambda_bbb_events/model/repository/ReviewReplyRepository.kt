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
 */

/**
 * Handles the data in the Firestore database for the [ReviewReply] class.
 */
class ReviewReplyRepository(
    db: FirebaseFirestore = Firebase.firestore
) : Repository<ReviewReply>("reviewReplies", db) {

    init {
        startListening()
    }

    override fun idOf(item: ReviewReply) = item.replyId

    override fun fromDocument(document: DocumentSnapshot): ReviewReply? =
        document.toObject(ReviewReply::class.java)?.takeIf { it.isValid() }

    override fun onListenError(error: FirebaseFirestoreException) {
        Log.e("ReviewReplyRepository", "listener error", error)
    }

    /** Makes a new, unused ID for a reply. */
    fun newReplyId(): String = collectionRef.document().id

    /**
     * Gets every reply to a review from the cache.
     *
     * @param reviewId The ID of the review.
     * @return The replies, in no particular order.
     */
    fun getRepliesFor(reviewId: String): List<ReviewReply> =
        cached.filter { it.reviewId == reviewId }
}
