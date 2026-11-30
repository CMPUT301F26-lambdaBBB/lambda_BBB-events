package com.example.lambda_bbb_events.model.repository

import android.util.Log
import com.example.lambda_bbb_events.model.lottery.Lottery
import com.example.lambda_bbb_events.model.lottery.LotteryStatus
import com.example.lambda_bbb_events.model.lottery.WaitlistEntry
import com.example.lambda_bbb_events.model.lottery.WaitlistStatus
import com.example.lambda_bbb_events.model.message.Message
import com.example.lambda_bbb_events.model.reservation.Reservation
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.Transaction
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Date

/*
 * Manages lottery and waitlist data in Firestore.
 *
 * Outstanding issues: None known.
 */

/**
 * Handles the data in the Firestore database for the [Lottery] class.
 *
 * @param db The Firestore database instance.
 */
class LotteryRepository(
    db: FirebaseFirestore = Firebase.firestore
) : Repository<Lottery>("lotteries", db) {

    init {
        startListening()
    }

    /**
     * Gets the ID of a lottery.
     *
     * @param item The lottery.
     * @return The lottery ID.
     */
    override fun idOf(item: Lottery) = item.lotteryId

    /**
     * Converts a Firestore document into a lottery.
     *
     * @param document The Firestore document to convert.
     * @return The lottery, or null if conversion fails.
     */
    override fun fromDocument(document: DocumentSnapshot): Lottery? =
        document.toObject(Lottery::class.java)

    /** Cached lotteries synchronized with Firestore. */
    val lotteries: List<Lottery>
        get() = cached

    /**
     * Adds a new lottery to the Firestore database.
     *
     * @param lottery The lottery to add.
     */
    suspend fun addLottery(lottery: Lottery) = add(lottery)

    /**
     * Deletes a lottery from the Firestore database, along with every waitlist entry
     * for it and every entrant's reference to those entries.
     *
     * @param id The `lotteryId` of the lottery to be deleted.
     */
    override suspend fun delete(id: String) {
        deleteAndNotifyWinners(id, makeNotice = null)
    }

    /**
     * Deletes a lottery like [delete], and sends a message to each of its winners: the
     * entries that won ([WaitlistStatus.WON]) or accepted their win
     * ([WaitlistStatus.ACCEPTED]). The messages are written in the same batch as the
     * deletion, so either the lottery is deleted and every winner is told, or nothing changes.
     *
     * @param id The `lotteryId` of the lottery to be deleted.
     * @param makeNotice Makes the message for a winner's entry, or `null` to send none.
     * @return The number of winners sent a message.
     */
    suspend fun deleteAndNotifyWinners(
        id: String,
        makeNotice: ((WaitlistEntry) -> Message)?
    ): Int {
        val batch = db.batch()
        val notified = queueLotteryDeletion(batch, id, makeNotice)
        batch.commit().await()
        removeFromCache(id)
        return notified
    }

    private suspend fun queueLotteryDeletion(
        batch: WriteBatch,
        id: String,
        makeNotice: ((WaitlistEntry) -> Message)?,
        deletedLotteryIds: Set<String> = setOf(id)
    ): Int {
        var notified = 0

        val entriesSnapshot = db.collection("waitlistEntries")
            .whereEqualTo("lotteryId", id)
            .get(Source.SERVER)
            .await()

        for (entryDocument in entriesSnapshot.documents) {
            val usersSnapshot = db.collection("users")
                .whereArrayContains("waitlistEntryIds", entryDocument.id)
                .get()
                .await()

            for (userDoc in usersSnapshot.documents) {
                batch.update(
                    userDoc.reference,
                    "waitlistEntryIds",
                    FieldValue.arrayRemove(entryDocument.id)
                )
            }

            if (makeNotice != null) {
                val entry = try {
                    entryDocument.toObject(WaitlistEntry::class.java)
                } catch (_: Exception) {
                    null
                }
                if (entry != null && entry.status in WINNING_STATUSES) {
                    val notice = makeNotice(entry)
                    batch.set(db.collection("messages").document(notice.messageId), notice)
                    notified++
                }
            }

            batch.delete(entryDocument.reference)
        }

        // Preserve chat history and admin access, but revoke owner access
        // when no eligible lottery remains after this batch is committed.
        val lottery = collectionRef.document(id)
            .get(Source.SERVER)
            .await()
            .toObject(Lottery::class.java)

        if (lottery != null) {
            val entrantIds = entriesSnapshot.documents
                .mapNotNull { it.getString("entrantId") }
                .filter { it.isNotBlank() }
                .distinct()

            for (entrantId in entrantIds) {
                for (campsiteId in lottery.campsiteIds) {
                    if (!hasEligibleEnrollment(entrantId, campsiteId, deletedLotteryIds)) {
                        val accessRef = db.collection("messagingAccess")
                            .document(entrantId)
                            .collection("campsites")
                            .document(campsiteId)

                        if (accessRef.get(Source.SERVER).await().exists()) {
                            batch.update(accessRef, "active", false)
                        }
                    }
                }
            }
        }

        batch.delete(collectionRef.document(id))
        return notified
    }

    /**
     *  Adds deletion operations for the campsite's lotteries to the caller's Firestore batch.
     *
     * @param batch The Firestore batch to add the deletion operations to.
     * @param campsiteId The ID of the campsite whose lotteries are being deleted.
     */
    internal suspend fun queueCampsiteLotteryDeletions(
        batch: WriteBatch,
        campsiteId: String
    ) {
        val lotteries = collectionRef
            .whereArrayContains("campsiteIds", campsiteId)
            .get(Source.SERVER)
            .await()

        val deletedLotteryIds = lotteries.documents.map { it.id }.toSet()

        for (lottery in lotteries.documents) {
            queueLotteryDeletion(
                batch,
                lottery.id,
                makeNotice = null,
                deletedLotteryIds = deletedLotteryIds
            )
        }
    }

    /**
     * Reads every lottery a campsite owner is part of from Firestore, including ones not
     * in the cache yet.
     *
     * @param ownerId The device ID of the owner.
     * @return The owner's lotteries. Empty if [ownerId] is blank.
     */
    suspend fun getLotteriesByOwner(ownerId: String): List<Lottery> {
        if (ownerId.isBlank()) {
            return emptyList()
        }
        val snapshot = collectionRef.whereArrayContains("ownerIds", ownerId).get().await()
        return snapshot.documents.mapNotNull { document ->
            try {
                fromDocument(document)
            } catch (e: Exception) {
                null // skip lotteries that are not valid
            }
        }
    }

    private companion object {
        /** Statuses of entries that won a lottery, so hold a booking. */
        val WINNING_STATUSES = setOf(WaitlistStatus.WON, WaitlistStatus.ACCEPTED)
    }

    /**
     * Deletes a lottery from the Firestore database, along with every waitlist entry
     * for it and every entrant's reference to those entries.
     *
     * @param lottery The lottery to be deleted.
     */
    suspend fun deleteLottery(lottery: Lottery) = delete(lottery)


    /**
     * Saves a lottery to Firestore, creating it if absent.
     *
     * @param updatedLottery The lottery data to save.
     */
    suspend fun updateLottery(updatedLottery: Lottery) {
        update(updatedLottery)

        if (updatedLottery.status != LotteryStatus.CANCELLED) return

        // Recalculate access after the cancellation has been saved.
        try {
            val entrantIds = db.collection("waitlistEntries")
                .whereEqualTo("lotteryId", updatedLottery.lotteryId)
                .get(Source.SERVER)
                .await()
                .documents
                .mapNotNull { it.getString("entrantId") }
                .filter { it.isNotBlank() }
                .distinct()

            for (entrantId in entrantIds) {
                for (campsiteId in updatedLottery.campsiteIds) {
                    revokeMessagingAccessIfIneligible(entrantId, campsiteId)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("LotteryRepository", "Failed to revoke access after cancellation", e)
        }
    }

    /**
     * Gets a [Lottery] object from the database given its lotteryId.
     *
     * @param lotteryId The `lotteryId` to search for.
     * @return The [Lottery] object with the specified lotteryId if it exists. `null` otherwise.
     */
    suspend fun getLottery(lotteryId: String): Lottery? = get(lotteryId)

    /**
     * Adds a waitlist entry to a specified lottery if there is enough space left.
     *
     * @param lottery The [Lottery] to add the [waitlistEntry] to.
     * @param waitlistEntry The [WaitlistEntry] to add.
     * @return `true` if the entry was added successfully, `false` if the waitlist
     * is full or the entry is already on it.
     */
    suspend fun addWaitlistToLottery(lottery: Lottery, waitlistEntry: WaitlistEntry): Boolean {
        // check if the waitlist is already full
        if (lottery.isFull()) {
            return false
        }

        // check if this entry is already on the waitlist
        if (waitlistEntry.entryId in lottery.entryIds) {
            return false
        }

        // valid conditions, union the old entryIds with the new entryId (add)
        collectionRef.document(lottery.lotteryId)
            .update("entryIds", FieldValue.arrayUnion(waitlistEntry.entryId)).await()

        return true
    }

    /**
     * Removes a waitlist entry from a specified lottery. If the waitlist entry is
     * not in the lottery, the function does nothing.
     *
     * @param lottery The [Lottery] to remove the waitlist from.
     * @param waitlistEntry The [WaitlistEntry] to remove.
     */
    suspend fun removeWaitlistFromLottery(lottery: Lottery, waitlistEntry: WaitlistEntry) {
        // check if this entry is on the waitlist
        if (waitlistEntry.entryId in lottery.entryIds) {
            collectionRef.document(lottery.lotteryId)
                .update("entryIds", FieldValue.arrayRemove(waitlistEntry.entryId)).await()
        }
    }

    /**
     * Gets all [Lottery] that is created by a specific campsite.
     *
     * @param campsiteId The `campsiteId` to search for.
     * @return The list of lotteries that include the campsite. An empty list is
     * returned if there are none.
     */
    fun getLotteriesForCampsite(campsiteId: String): List<Lottery> {
        val result = mutableListOf<Lottery>()

        for (lottery in cached) {
            if (campsiteId in lottery.campsiteIds) {
                result.add(lottery)
            }
        }

        return result
    }

    /**
     * Registers an entrant for a lottery and adds their entry
     * to the Firestore database.
     *
     * Checks if registration is open, the entrant has already
     * joined, and the waitlist has available space.
     *
     * Grants messaging access to the associated campsite owners
     * within the same Firestore transaction.
     *
     * @param lotteryId The lottery ID to join.
     * @param entrantId The ID of the entrant joining the lottery.
     * @param numberOfGuests The number of guests in the registration.
     * @param onResult Callback returning the success status and message.
     */
    fun joinLottery(
        lotteryId: String,
        entrantId: String,
        numberOfGuests: Int,
        onResult: (Boolean, String) -> Unit
    ) {
        if (lotteryId.isBlank() || entrantId.isBlank() || numberOfGuests < 1) {
            onResult(false, "Invalid registration information")
            return
        }

        val lotteryRef = collectionRef.document(lotteryId)
        val entryId = "${lotteryId}_${entrantId}"
        val entryRef = db.collection("waitlistEntries").document(entryId)

        db.runTransaction { transaction ->

            val lotterySnapshot = transaction.get(lotteryRef)
            val entrySnapshot = transaction.get(entryRef)

            val lottery = lotterySnapshot.toObject(Lottery::class.java)
                ?: throw IllegalStateException("Lottery not found")

            if (!lottery.isRegistrationOpen()) {
                throw IllegalStateException("Registration is closed")
            }

            if (entrySnapshot.exists() || entryId in lottery.entryIds) {
                throw IllegalStateException("Already joined this lottery")
            }

            if (lottery.isFull()) {
                throw IllegalStateException("Waitlist is full")
            }

            val campsiteOwners = lottery.campsiteIds.associateWith { campsiteId ->
                ownerOfCampsite(transaction, campsiteId, lottery)
            }

            val waitlistEntry = WaitlistEntry(
                entryId = entryId,
                entrantId = entrantId,
                lotteryId = lotteryId,
                numberOfGuests = numberOfGuests,
                status = WaitlistStatus.IN_WAITLIST
            )

            transaction.set(entryRef, waitlistEntry)

            transaction.update(
                lotteryRef,
                "entryIds",
                FieldValue.arrayUnion(entryId)
            )

            // Grant messaging access for each associated campsite.
            lottery.campsiteIds.forEach { campsiteId ->

                val accessRef = db
                    .collection("messagingAccess")
                    .document(entrantId)
                    .collection("campsites")
                    .document(campsiteId)

                val access = mapOf(
                    "campsiteId" to campsiteId,
                    "ownerId" to (campsiteOwners[campsiteId] ?: ""),
                    "active" to true
                )

                transaction.set(accessRef, access)
            }

            true

        }.addOnSuccessListener {
            onResult(true, "Successfully joined lottery")

        }.addOnFailureListener { exception ->
            onResult(false, exception.message ?: "Registration failed")
        }
    }

    /**
     * Revokes owner messaging access if the entrant has no other eligible lottery
     * entries at the campsite. Existing conversations and admin access are preserved.
     *
     * @param entrantId Device ID of the entrant.
     * @param campsiteId ID of the campsite.
     */
    private suspend fun revokeMessagingAccessIfIneligible(
        entrantId: String,
        campsiteId: String
    ) {
        if (!hasEligibleEnrollment(entrantId, campsiteId)) {
            MessagingAccessRepository(entrantId, db).revokeAccess(campsiteId)
        }
    }

    /**
     * Checks whether an entrant has an eligible reservation
     * or lottery entry at a campsite.
     *
     * @param entrantId Device ID of the entrant.
     * @param campsiteId ID of the campsite.
     * @param excludedLotteryIds Lotteries being deleted in the current batch.
     * @return True if the entrant remains eligible for owner messaging.
     */
    private suspend fun hasEligibleEnrollment(
        entrantId: String,
        campsiteId: String,
        excludedLotteryIds: Set<String> = emptySet()
    ): Boolean {

        // Check whether the entrant has an eligible reservation.
        val reservations = db.collection("reservations")
            .whereEqualTo("entrantId", entrantId)
            .get(Source.SERVER)
            .await()
            .toObjects(Reservation::class.java)

        val hasActiveReservation = reservations.any { reservation ->
            reservation.campsiteId == campsiteId &&
                    reservation.isMessagingEligible()
        }

        if (hasActiveReservation) return true

        // Check whether the entrant has another eligible lottery entry.
        val entries = db.collection("waitlistEntries")
            .whereEqualTo("entrantId", entrantId)
            .get(Source.SERVER)
            .await()
            .toObjects(WaitlistEntry::class.java)

        return entries.any { entry ->

            if (entry.lotteryId in excludedLotteryIds) {
                return@any false
            }

            if (
                entry.status != WaitlistStatus.IN_WAITLIST &&
                entry.status != WaitlistStatus.WON
            ) {
                return@any false
            }

            val lottery = collectionRef
                .document(entry.lotteryId)
                .get(Source.SERVER)
                .await()
                .toObject(Lottery::class.java)
                ?: return@any false

            campsiteId in lottery.campsiteIds &&
                    lottery.status != LotteryStatus.CANCELLED &&
                    !Date().after(lottery.bookingEnd)
        }
    }

    /**
     * Restores missing messaging access for existing lottery entrants.
     *
     * Supports users who joined lotteries before messaging was
     * introduced. Existing messaging access records are preserved.
     *
     * @param entrantId Device ID of the entrant.
     */
    suspend fun restoreMessagingAccess(entrantId: String) {
        require(entrantId.isNotBlank())

        val entries = db.collection("waitlistEntries")
            .whereEqualTo("entrantId", entrantId)
            .get(Source.SERVER)
            .await()

        for (entryDocument in entries.documents) {

            db.runTransaction { transaction ->

                val entry = transaction.get(entryDocument.reference)
                    .toObject(WaitlistEntry::class.java)
                    ?: return@runTransaction

                if (entry.entrantId != entrantId) {
                    return@runTransaction Unit
                }

                // Only restore access for eligible entries.
                if (
                    entry.status != WaitlistStatus.IN_WAITLIST &&
                    entry.status != WaitlistStatus.WON &&
                    entry.status != WaitlistStatus.ACCEPTED
                ) {
                    return@runTransaction Unit
                }

                val lottery = transaction.get(
                    collectionRef.document(entry.lotteryId)
                ).toObject(Lottery::class.java)
                    ?: return@runTransaction Unit

                if (lottery.status == LotteryStatus.CANCELLED) {
                    return@runTransaction Unit
                }

                if (
                    entry.status != WaitlistStatus.ACCEPTED &&
                    Date().after(lottery.bookingEnd)
                ) {
                    return@runTransaction Unit
                }

                // Find missing messaging access documents.
                val missingAccessRefs = lottery.campsiteIds
                    .filter { it.isNotBlank() }
                    .distinct()
                    .map { campsiteId ->
                        db.collection("messagingAccess")
                            .document(entrantId)
                            .collection("campsites")
                            .document(campsiteId)
                    }
                    .filter { accessRef ->
                        !transaction.get(accessRef).exists()
                    }

                val campsiteOwners = missingAccessRefs.associate { accessRef ->
                    accessRef.id to ownerOfCampsite(transaction, accessRef.id, lottery)
                }

                // Create only missing records.
                for (accessRef in missingAccessRefs) {
                    transaction.set(
                        accessRef,
                        mapOf(
                            "campsiteId" to accessRef.id,
                            "ownerId" to (campsiteOwners[accessRef.id] ?: ""),
                            "active" to true
                        )
                    )
                }

                Unit

            }.await()
        }
    }


    /**
     * Gets the owner of a campsite inside a transaction for a messaging access record.
     *
     * @param transaction The running transaction.
     * @param campsiteId The ID of the campsite.
     * @param lottery The lottery that includes the campsite.
     * @return The device ID of the campsite's owner.
     */
    private fun ownerOfCampsite(
        transaction: Transaction,
        campsiteId: String,
        lottery: Lottery
    ): String {
        val campsiteRef = db.collection("campsites").document(campsiteId)
        val owner = transaction.get(campsiteRef).getString("ownerId")
        return if (!owner.isNullOrBlank()) owner else lottery.ownerIds.firstOrNull() ?: ""
    }

}
