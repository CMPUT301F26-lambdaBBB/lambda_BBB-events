package com.example.lambda_bbb_events.support

import com.example.lambda_bbb_events.model.message.Conversation
import com.example.lambda_bbb_events.model.message.ConversationType
import com.example.lambda_bbb_events.model.repository.ConversationRepository
import com.example.lambda_bbb_events.model.repository.MessagingAccessRepository
import com.example.lambda_bbb_events.model.reservation.Reservation
import com.example.lambda_bbb_events.model.reservation.ReservationStatus
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.UUID

/*
 * Test helper that sets up a camper who may message a campsite owner in the real Firestore
 * database.
 *
 * Outstanding issues: None known.
 */

/**
 * Sets up a camper who may message a campsite owner, in the real Firestore database, the way
 * the app does once the camper books: messaging access to the owner's campsite and a
 * reservation there. Everything written is marked in [testData] for cleanup.
 *
 * Every ID starts with "test-", which the security rules require before test data can be
 * deleted.
 *
 * @param testData Tracks the documents to delete after the test.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Now what about the remaining android tests that don't involve mocks since the issue with
 *   mocks is they don't check db access."
 */
class OwnerMessagingFixture(private val testData: FirestoreTestData) {
    val entrant = "test-entrant-" + UUID.randomUUID()
    val owner = "test-owner-" + UUID.randomUUID()
    val campsite = "test-campsite-" + UUID.randomUUID()
    val conversations = ConversationRepository()

    /** Gives the camper messaging access to the owner's campsite. */
    suspend fun grantAccess() {
        testData.add("messagingAccess/$entrant/campsites/$campsite")
        MessagingAccessRepository(entrant).grantAccess(campsite, owner)
    }

    /**
     * Books the camper a confirmed stay at the campsite.
     *
     * @param endDate The last night of the stay; a stay that has ended no longer allows
     * messaging the owner.
     */
    suspend fun book(endDate: LocalDate = LocalDate.now().plusDays(5)) {
        val id = testData.newId("reservations", prefix = "test-reservation")
        val reservation = Reservation(
            reservationId = id,
            campsiteId = campsite,
            entrantId = entrant,
            ownerId = owner,
            startDate = endDate.minusDays(2).toString(),
            endDate = endDate.toString(),
            status = ReservationStatus.CONFIRMED
        )
        Firebase.firestore.collection("reservations").document(id).set(reservation).await()
    }

    /**
     * Opens the camper's conversation with the owner.
     *
     * @return The conversation's ID.
     */
    suspend fun openConversation(): String {
        if (!opened) testData.add("conversations/" + ownerConversationId())
        opened = true
        return conversations.createConversation(owner, ConversationType.OWNER, entrant)
    }

    /** Whether [openConversation] has marked the conversation for cleanup. */
    private var opened = false

    /** The ID the camper's conversation with the owner has. */
    fun ownerConversationId() = Conversation.ownerConversationId(entrant, owner)
}
