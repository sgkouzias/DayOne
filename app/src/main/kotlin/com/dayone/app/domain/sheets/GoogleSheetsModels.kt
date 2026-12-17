package com.dayone.app.domain.sheets

import com.dayone.app.domain.model.DayRecord
import java.time.LocalDate

enum class ImportStrategy {
    MERGE_UPSERT,
    REPLACE_ALL,
}

enum class SheetsFileFormat {
    XLSX,
    CSV,
}

data class ParsedSheetsImport(
    val format: SheetsFileFormat,
    val records: List<DayRecord>,
    val totalSlotsCount: Int,
    val actualWeightsCount: Int,
    val minDate: LocalDate?,
    val maxDate: LocalDate?,
)

sealed interface SheetsParseResult {
    data class Success(val data: ParsedSheetsImport) : SheetsParseResult
    data class Error(val message: String) : SheetsParseResult
}

object GoogleSheetsSchema {
    const val SHEET_DAILY_SUMMARY = "Ημερήσια_Σύνοψη"
    const val SHEET_FEEDING_SLOTS = "Χρονικά_Διαστήματα_Ταΐσματος"
    const val KPI_SUPPLEMENT_PER_FEEDING_HEADER = "Συμπλήρωμα_ανά_Θηλασμό_ml"

    val REQUIRED_DAILY_SUMMARY_HEADERS = listOf(
        "Ημερομηνία",
        "Μητρικός_Θηλασμός",
        "Πλήθος_Θηλασμών",
        "Σύνολο_Συμπληρώματος_ml",
        "Ούρηση",
        "Κένωση",
        "Βάρος_g",
        "Πραγματική_Ζύγιση",
    )

    val DAILY_SUMMARY_HEADERS = REQUIRED_DAILY_SUMMARY_HEADERS + KPI_SUPPLEMENT_PER_FEEDING_HEADER

    val FEEDING_SLOTS_HEADERS = listOf(
        "Ημερομηνία",
        "Αύξων_Αριθμός",
        "Ώρα_Έναρξης",
        "Συμπλήρωμα_ml",
        "Σημείωση",
    )
}
