package com.dayone.app.di

import android.content.Context
import com.dayone.app.data.local.AndroidBabyPhotoStore
import com.dayone.app.data.local.DayOneDatabase
import com.dayone.app.data.local.GoogleSheetsFileManager
import com.dayone.app.data.repository.DayOneRepositoryImpl
import com.dayone.app.domain.repository.DayOneRepository
import com.dayone.app.domain.sheets.GoogleSheetsCodec
import com.dayone.app.domain.storage.BabyPhotoStore
import com.dayone.app.domain.usecase.BuildSelectedDatesSummaryUseCase
import com.dayone.app.domain.usecase.BuildTimeSeriesUseCase
import com.dayone.app.domain.usecase.ComputeWeightDeltaUseCase
import com.dayone.app.domain.usecase.DetectHistoricalRecordsUseCase
import com.dayone.app.domain.usecase.ManageFeedingSlotUseCase
import com.dayone.app.domain.usecase.ResolveWeightCarryForwardUseCase
import com.dayone.app.domain.usecase.ResetAllDataUseCase
import com.dayone.app.domain.usecase.SaveDayRecordUseCase
import com.dayone.app.domain.usecase.SyncGoogleSheetsUseCase
import com.dayone.app.domain.validation.DayOneValidator

/**
 * Manual dependency container wiring database DAOs, repositories, use cases, and file stores for the
 * application lifecycle.
 */
class AppContainer(context: Context) {

    private val database: DayOneDatabase by lazy {
        DayOneDatabase.getInstance(context)
    }

    val repository: DayOneRepository by lazy {
        DayOneRepositoryImpl(database.dayOneDao())
    }

    val babyPhotoStore: BabyPhotoStore by lazy {
        AndroidBabyPhotoStore(context.applicationContext)
    }

    val validator: DayOneValidator = DayOneValidator()

    val resolveWeightCarryForwardUseCase: ResolveWeightCarryForwardUseCase =
        ResolveWeightCarryForwardUseCase()

    val computeWeightDeltaUseCase: ComputeWeightDeltaUseCase =
        ComputeWeightDeltaUseCase()

    val buildSelectedDatesSummaryUseCase: BuildSelectedDatesSummaryUseCase =
        BuildSelectedDatesSummaryUseCase(computeWeightDeltaUseCase)

    val buildTimeSeriesUseCase: BuildTimeSeriesUseCase =
        BuildTimeSeriesUseCase(resolveWeightCarryForwardUseCase)

    val manageFeedingSlotUseCase: ManageFeedingSlotUseCase by lazy {
        ManageFeedingSlotUseCase(repository, validator)
    }

    val saveDayRecordUseCase: SaveDayRecordUseCase by lazy {
        SaveDayRecordUseCase(repository, validator)
    }

    val detectHistoricalRecordsUseCase: DetectHistoricalRecordsUseCase =
        DetectHistoricalRecordsUseCase()

    val googleSheetsCodec: GoogleSheetsCodec =
        GoogleSheetsCodec(resolveWeightCarryForwardUseCase, validator)

    val syncGoogleSheetsUseCase: SyncGoogleSheetsUseCase by lazy {
        SyncGoogleSheetsUseCase(repository, googleSheetsCodec)
    }

    val googleSheetsFileManager: GoogleSheetsFileManager by lazy {
        GoogleSheetsFileManager(context.applicationContext)
    }

    val resetAllDataUseCase: ResetAllDataUseCase by lazy {
        ResetAllDataUseCase(
            repository = repository,
            photoStore = babyPhotoStore,
            exportFileCleaner = googleSheetsFileManager,
        )
    }
}
