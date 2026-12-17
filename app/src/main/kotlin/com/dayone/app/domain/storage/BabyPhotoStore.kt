package com.dayone.app.domain.storage

interface BabyPhotoStore {
    suspend fun importPhoto(sourceUriString: String): Result<String>
    suspend fun deletePhoto(photoPath: String)
    suspend fun cleanupUnusedPhotos(activePhotoPath: String?)
}
