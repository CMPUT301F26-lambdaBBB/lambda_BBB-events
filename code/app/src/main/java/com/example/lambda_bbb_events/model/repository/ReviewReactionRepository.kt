package com.example.lambda_bbb_events.model.repository

import android.util.Log
import com.example.lambda_bbb_events.model.review.ReviewReaction
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.firestore

/*
 * Manages emoji reactions to campsite reviews in Firestore.
 */

/**
 * Handles the data in the Firestore database for the [ReviewReaction] class.
 */
class ReviewReactionRepository(
    db: FirebaseFirestore = Firebase.firestore
) : Repository<ReviewReaction>("reviewReactions", db) {

    init {
        startListening()
    }

    override fun idOf(item: ReviewReaction) = item.reactionId

    override fun fromDocument(document: DocumentSnapshot): ReviewReaction? =
        document.toObject(ReviewReaction::class.java)?.takeIf { it.isValid() }

    override fun onListenError(error: FirebaseFirestoreException) {
        Log.e("ReviewReactionRepository", "listener error", error)
    }

    /**
     * Gets every reaction to a review from the cache.
     *
     * @param reviewId The ID of the review.
     * @return The reactions, in no particular order.
     */
    fun getReactionsFor(reviewId: String): List<ReviewReaction> =
        cached.filter { it.reviewId == reviewId }
}
