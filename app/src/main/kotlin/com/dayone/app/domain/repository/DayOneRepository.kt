package com.dayone.app.domain.repository

import com.dayone.app.domain.model.BabyProfile
import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.FeedingSlot
import com.dayone.app.domain.model.WeightDisplay
import com.dayone.app.domain.sheets.ImportStrategy
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate

interface DayOneRepository {
    fun observeBabyProfile(): Flow<BabyProfile?>
    suspend fun getBabyProfile(): BabyProfile?
    suspend fun saveBabyProfile(profile: BabyProfile)
    fun observeRecordsInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<DayRecord>>
    fun observeDayRecord(date: LocalDate): Flow<DayRecord?>
    fun observeLatestActualWeightBefore(date: LocalDate): Flow<WeightDisplay?>
    suspend fun getAllDayRecords(): List<DayRecord>
    suspend fun importDayRecords(records: List<DayRecord>, strategy: ImportStrategy)
    suspend fun getLatestActualWeightBefore(date: LocalDate): WeightDisplay?
    suspend fun getSlotCountForDay(date: LocalDate): Int
    suspend fun saveDayRecord(record: DayRecord)
    suspend fun addFeedingSlot(slot: FeedingSlot): Long
    suspend fun updateFeedingSlot(slot: FeedingSlot)
    suspend fun deleteFeedingSlot(slotId: Long)
}

@OptIn(ExperimentalCoroutinesApi::class)
fun DayOneRepository.observeBirthActualWeight(): Flow<WeightDisplay?> =
    observeBabyProfile().flatMapLatest { profile ->
        val birthDate = profile?.birthDate
        if (birthDate == null) {
            flowOf(null)
        } else {
            observeDayRecord(birthDate).map { it?.actualWeightDisplay }
        }
    }
