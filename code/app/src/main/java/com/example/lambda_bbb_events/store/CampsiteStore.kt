package com.example.lambda_bbb_events.store

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateMapOf
import com.example.lambda_bbb_events.model.campsite.AvailabilitySchedule
import com.example.lambda_bbb_events.model.campsite.Campsite
import com.example.lambda_bbb_events.model.image.ImageMetaData
import com.example.lambda_bbb_events.model.repository.CampsiteRepository
import com.example.lambda_bbb_events.model.repository.LotteryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/*
 * Maintains the observable campsite cache and coordinates persistence with the repositories.
 */

/**
 * Maintains the observable campsite cache and coordinates persistence with the repositories.
 *
 * @property campsiteRepo Repository for campsite data.
 * @property scope Coroutine scope used for background operations.
 * @property lotteryRepository Repository for lottery data.
 */
class CampsiteStore(
    val campsiteRepo: CampsiteRepository = CampsiteRepository(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val lotteryRepository: LotteryRepository
) {
    /** Observable cache of listings keyed by campsite ID. */
    val campsites: MutableMap<String, Campsite> = mutableStateMapOf()

    init {
        scope.launch {
            campsites.putAll(campsiteRepo.getAllCampsites())
            campsiteRepo.startListening { replaceCampsites(it) }
        }
    }

    /**
     * Makes [campsites] match Firestore, so campsites added, changed, or deleted anywhere else
     * are updated here too.
     *
     * @param latest Every campsite in Firestore.
     */
    private fun replaceCampsites(latest: List<Campsite>) {
        val latestIds = latest.map { it.campsiteId }.toSet()
        campsites.keys.retainAll(latestIds)

        for (campsite in latest) {
            // Campsite.equals ignores most details, so the map would keep the old copy if the
            // latest one were just put over it
            campsites.remove(campsite.campsiteId)
            campsites[campsite.campsiteId] = campsite
        }
    }

    /**
     * Adds a campsite to the cache and schedules its creation in the repository.
     *
     * @param campsiteId The ID of the campsite.
     * @param ownerId The device ID of the owner.
     * @param campsiteName The campsite's name.
     * @param description The campsite description.
     * @param address The campsite address.
     * @param latitude The campsite's latitude.
     * @param longitude The campsite's longitude.
     * @param maxOccupancy The maximum number of guests.
     * @param rulesPolicies The campsite's rules and policies.
     * @param amenities The campsite's amenities.
     * @param tags The campsite's tags.
     * @param imageIds The campsite's images.
     * @param rating The campsite's average rating.
     * @param ratingCount The number of ratings.
     * @param availability The campsite's availability schedule.
     * @param active Whether the campsite is active.
     * @param returnMessage Holds an error message if creation fails.
     * @return `true` if the campsite is added successfully, `false` if otherwise.
     */
    fun addCampsite(
        campsiteId: String = "",
        ownerId: String = "", // CampsiteOwner deviceId
        campsiteName: String = "",
        description: String = "",
        address: String = "",
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        maxOccupancy: Int = 1,
        rulesPolicies: String = "",
        amenities: List<String> = emptyList(),
        tags: List<String> = emptyList(),
        imageIds: List<ImageMetaData> = emptyList(),
        rating: Float = 0f, // average
        ratingCount: Int = 0,
        availability: AvailabilitySchedule = AvailabilitySchedule(),
        active: Boolean = true,
        returnMessage: MutableState<String>): Boolean {
        try {
            val campsite = Campsite(campsiteId = campsiteId,
                ownerId = ownerId,
                campsiteName = campsiteName,
                description = description,
                address = address,
                latitude = latitude,
                longitude = longitude,
                maxOccupancy = maxOccupancy,
                rulesPolicies = rulesPolicies,
                amenities = amenities,
                tags = tags,
                imageIds = imageIds,
                rating = rating,
                ratingCount = ratingCount,
                availability = availability,
                active = active,
                createdAt = System.currentTimeMillis()
            )

            campsites[campsite.campsiteId] = campsite
            scope.launch {
                campsiteRepo.addCampsite(campsite)
            }
        }
        catch (e: Exception) {
            returnMessage.value = e.message.toString()
            return false
        }
        return true
    }

    /**
     * Deletes the campsite and its lotteries before removing it from the cache.
     *
     * @param campsiteId The ID of the campsite to delete.
     * @param returnMessage Holds an error message if deletion fails.
     * @return `true` if the campsite is deleted successfully, `false` otherwise.
     */
    suspend fun removeCampsite(
        campsiteId: String,
        returnMessage: MutableState<String>
    ): Boolean {
        return try {
            campsiteRepo.deleteCampsiteWithLotteries(campsiteId, lotteryRepository)
            campsites.remove(campsiteId)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            returnMessage.value = "Could not delete campsite. Try again."
            false
        }
    }

    /**
     * Archives every campsite owned by a user by setting it inactive, and waits until
     * Firestore has saved it. The campsites stay in [campsites] so records can still show them.
     *
     * @param ownerId The device ID of the owner.
     * @throws Exception if Firestore fails, in which case no campsite is archived.
     */
    suspend fun archiveCampsitesByOwner(ownerId: String) {
        for (campsite in campsiteRepo.archiveCampsitesByOwner(ownerId)) {
            // Campsite.equals ignores `active`, so the map would keep the old copy if the
            // archived one were just put over it
            campsites.remove(campsite.campsiteId)
            campsites[campsite.campsiteId] = campsite
        }
    }

    /**
     * Replaces the cached listing and schedules its persistence.
     *
     * @param campsiteID The ID of the campsite to update.
     * @param campsite The updated campsite.
     * @param returnMessage Holds a status or error message.
     * @return `true` if the update is successful, `false` if otherwise.
     */
    fun updateCampsite(campsiteID: String, campsite: Campsite, returnMessage: MutableState<String>): Boolean {
        try {
            campsites.remove(campsiteID)
            campsites[campsiteID] = campsite
            scope.launch {
                campsiteRepo.updateCampsite(campsiteID, campsite)
            }
            returnMessage.value = "Success"
        }
        catch (e: Exception) {
            returnMessage.value = e.message.toString()
            return false
        }
        return true
    }

    /**
     * Replaces a campsite's photos, and waits until Firestore has saved them.
     *
     * @param campsiteId The ID of the campsite.
     * @param photos The photos, starting with the thumbnail.
     * @throws Exception if Firestore fails, in which case the photos are not changed.
     */
    suspend fun setPhotos(campsiteId: String, photos: List<ImageMetaData>) {
        campsiteRepo.setPhotos(campsiteId, photos)

        // Campsite.equals ignores photos, so the map would keep the old copy if the new one
        // were just put over it
        val campsite = campsites.remove(campsiteId) ?: return
        campsites[campsiteId] = campsite.copy(imageIds = photos)
    }

    /**
     * Looks up a campsite using [ownerId] as the cache key and throws if the key is absent
     *
     * @param ownerId The ID used to look up the campsite.
     * @return The campsite associated with the ID.
     */
    fun getByOwner(ownerId: String): Campsite {
        return campsites[ownerId] ?: throw IllegalArgumentException("Campsite not found")
    }
}