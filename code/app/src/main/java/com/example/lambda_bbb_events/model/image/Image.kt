package com.example.lambda_bbb_events.model.image

/*
 * Stores image metadata and URLs for user-uploaded images.
 *
 * Outstanding issues: None known.
 */

/**
 * Represents an image uploaded by a user which stores its unique ID,
 * the user ID of the uploader, the number of chunks it was split into, and its download URL (for now).
 *
 * @property imageId The unique ID of the image.
 * @property uploaderUserId The ID of the user who uploaded the image.
 * @property chunkCount The number of chunks the image was split into.
 * @property uploadTimestamp The timestamp of when the image was uploaded.
 * @property focusX How far across the image its most important part is, from 0 (left edge)
 * to 1 (right edge). When the image is cropped to fit a space, this part stays in view.
 * @property focusY How far down the image its most important part is, from 0 (top edge)
 * to 1 (bottom edge).
 */
data class ImageMetaData(
    val imageId: String = "",
    val uploaderUserId: String = "",
    val chunkCount: Int = 0,
    val uploadTimestamp: Long = System.currentTimeMillis(),
    val focusX: Float = 0.5f,
    val focusY: Float = 0.5f
)

/**
 * Stores one encoded image band and its position in the reconstructed image.
 *
 * @property imageId The ID of the image this chunk belongs to.
 * @property priority The position of this chunk in the reconstructed image.
 * @property bandHeight The height of this image band.
 * @property imageBytes The encoded image data.
 */
data class ImageChunk(
    val imageId: String = "",
    val priority: Int = 0,
    val bandHeight: Int = 0,
    val imageBytes: ByteArray = byteArrayOf()
) {
    /**
     * Checks whether this image chunk is equal to another object.
     *
     * @param other The object to compare with this image chunk.
     * @return `true` if both chunks have the same image ID and priority, `false` otherwise.
     */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ImageChunk) return false

        return imageId == other.imageId && priority == other.priority
    }

    /**
     * Generates a hash code based on the image ID and priority.
     *
     * @return The hash code of this image chunk.
     */
    override fun hashCode(): Int {
        var result = imageId.hashCode()
        result = 31 * result + priority
        return result
    }
}