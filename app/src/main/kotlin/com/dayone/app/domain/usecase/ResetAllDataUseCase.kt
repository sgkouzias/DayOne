package com.dayone.app.domain.usecase

import com.dayone.app.domain.repository.DayOneRepository
import com.dayone.app.domain.storage.BabyPhotoStore
import com.dayone.app.domain.storage.ExportFileCleaner

/**
 * Permanently wipes all locally persisted application data: daily records, feeding slots, baby
 * profile, imported profile photos, and cached spreadsheet export files.
 */
class ResetAllDataUseCase(
    private val repository: DayOneRepository,
    private val photoStore: BabyPhotoStore,
    private val exportFileCleaner: ExportFileCleaner,
) {
    /** Clears database tables first, then removes local photo and export files. */
    suspend operator fun invoke() {
        repository.clearAllData()
        photoStore.deleteAllPhotos()
        exportFileCleaner.clearExportFiles()
    }
}
