package com.dayone.app.domain.usecase

import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.repository.DayOneRepository
import com.dayone.app.domain.sheets.GoogleSheetsCodec
import com.dayone.app.domain.sheets.ImportStrategy
import com.dayone.app.domain.sheets.SheetsParseResult

class SyncGoogleSheetsUseCase(
    private val repository: DayOneRepository,
    private val codec: GoogleSheetsCodec,
) {

    suspend fun getCurrentDatabaseSummary(): Pair<Int, Int> {
        val records = repository.getAllDayRecords()
        return records.size to records.sumOf { it.feedingSlots.size }
    }

    suspend fun exportXlsx(): ByteArray {
        val records = repository.getAllDayRecords()
        return codec.exportToXlsx(records)
    }

    suspend fun exportCsv(): ByteArray {
        val records = repository.getAllDayRecords()
        return codec.exportToCsv(records)
    }

    fun parseImport(bytes: ByteArray): SheetsParseResult = codec.parse(bytes)

    suspend fun applyImport(records: List<DayRecord>, strategy: ImportStrategy) {
        repository.importDayRecords(records, strategy)
    }
}
