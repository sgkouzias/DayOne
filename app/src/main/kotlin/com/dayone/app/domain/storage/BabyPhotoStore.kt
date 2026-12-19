package com.dayone.app.domain.storage

/**
 * Storage contract for importing, deleting, and cleaning up local baby profile photos.
 */
interface BabyPhotoStore {
    /** Copies and downscales the image at [sourceUriString] into app-private storage. */
    suspend fun importPhoto(sourceUriString: String): Result<String>

    /** Deletes the stored photo at [photoPath] when it resides inside the app-private photo directory. */
    suspend fun deletePhoto(photoPath: String)

    /** Deletes all stored photos except [activePhotoPath], if non-blank. */
    suspend fun cleanupUnusedPhotos(activePhotoPath: String?)

    /** Deletes every stored profile photo inside the app-private photo directory. */
    suspend fun deleteAllPhotos()
}
