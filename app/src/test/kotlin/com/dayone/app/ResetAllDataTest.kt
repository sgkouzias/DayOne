package com.dayone.app

import com.dayone.app.domain.model.BabyGender
import com.dayone.app.domain.model.BabyProfile
import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.FeedingSlot
import com.dayone.app.domain.model.FeedingType
import com.dayone.app.domain.storage.BabyPhotoStore
import com.dayone.app.domain.storage.ExportFileCleaner
import com.dayone.app.domain.usecase.ResetAllDataUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ResetAllDataTest {

    @Test
    fun `resetAllData wipes records, slots, profile, photos, and cached exports`() = runTest {
        val repo = FakeDayOneRepository()
        val photoStore = RecordingBabyPhotoStore(
            mutableSetOf(
                "/data/files/baby_photos/a.jpg",
                "/data/files/baby_photos/b.jpg",
            ),
        )
        val exportCleaner = RecordingExportFileCleaner(
            mutableSetOf(
                "/data/files/exports/MeraProti_Export_2026-12-18.xlsx",
                "/data/files/exports/MeraProti_Export_2026-12-19.csv",
            ),
        )

        val date = LocalDate.of(2026, 12, 18)
        repo.saveBabyProfile(
            BabyProfile(
                name = "Μαρία",
                gender = BabyGender.GIRL,
                birthDate = date.minusDays(5),
                isOnboardingCompleted = true,
                photoPath = "/data/files/baby_photos/a.jpg",
            ),
        )
        repo.saveDayRecord(
            DayRecord(
                date = date,
                urineCount = 5,
                stoolCount = 2,
                weightGrams = 3420f,
                isActualWeightMeasurement = true,
            ),
        )
        repo.addFeedingSlot(
            FeedingSlot(
                id = 0L,
                dayDate = date,
                timeMinutesOfDay = 8 * 60,
                feedingType = FeedingType.MIXED,
                amountMl = 45,
                note = "Πρωινό",
            ),
        )

        val useCase = ResetAllDataUseCase(
            repository = repo,
            photoStore = photoStore,
            exportFileCleaner = exportCleaner,
        )

        useCase()

        assertTrue(repo.getAllDayRecords().isEmpty())
        assertNull(repo.getBabyProfile())
        assertEquals(0, repo.getSlotCountForDay(date))
        assertTrue(photoStore.storedPaths.isEmpty())
        assertEquals(1, photoStore.deleteAllCalls)
        assertTrue(exportCleaner.exportPaths.isEmpty())
        assertEquals(1, exportCleaner.clearCalls)
    }

    @Test
    fun `resetAllData is idempotent when storage is already empty`() = runTest {
        val repo = FakeDayOneRepository()
        val photoStore = RecordingBabyPhotoStore(mutableSetOf())
        val exportCleaner = RecordingExportFileCleaner(mutableSetOf())

        val useCase = ResetAllDataUseCase(repo, photoStore, exportCleaner)
        useCase()
        useCase()

        assertTrue(repo.getAllDayRecords().isEmpty())
        assertNull(repo.getBabyProfile())
        assertEquals(2, photoStore.deleteAllCalls)
        assertEquals(2, exportCleaner.clearCalls)
    }
}

private class RecordingBabyPhotoStore(
    val storedPaths: MutableSet<String>,
) : BabyPhotoStore {
    var deleteAllCalls = 0
        private set

    override suspend fun importPhoto(sourceUriString: String): Result<String> =
        Result.failure(UnsupportedOperationException("Not needed for reset test"))

    override suspend fun deletePhoto(photoPath: String) {
        storedPaths.remove(photoPath)
    }

    override suspend fun cleanupUnusedPhotos(activePhotoPath: String?) {
        storedPaths.retainAll { it == activePhotoPath }
    }

    override suspend fun deleteAllPhotos() {
        deleteAllCalls++
        storedPaths.clear()
    }
}

private class RecordingExportFileCleaner(
    val exportPaths: MutableSet<String>,
) : ExportFileCleaner {
    var clearCalls = 0
        private set

    override suspend fun clearExportFiles() {
        clearCalls++
        exportPaths.clear()
    }
}
