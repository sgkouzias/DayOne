package com.dayone.app.ui.sheets

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dayone.app.data.local.ExportedSheetsFile
import com.dayone.app.data.local.GoogleSheetsFileManager
import com.dayone.app.domain.sheets.ImportStrategy
import com.dayone.app.domain.sheets.ParsedSheetsImport
import com.dayone.app.domain.sheets.SheetsFileFormat
import com.dayone.app.domain.sheets.SheetsParseResult
import com.dayone.app.domain.usecase.ResetAllDataUseCase
import com.dayone.app.domain.usecase.SyncGoogleSheetsUseCase
import com.dayone.app.ui.util.singleViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Immutable UI state for [GoogleSheetsSyncScreen] tracking export/import progress and previews. */
data class GoogleSheetsSyncUiState(
    val currentDaysCount: Int = 0,
    val currentSlotsCount: Int = 0,
    val isWorking: Boolean = false,
    val pendingImport: ParsedSheetsImport? = null,
    val pendingFileName: String? = null,
    val selectedStrategy: ImportStrategy = ImportStrategy.MERGE_UPSERT,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

/**
 * Coordinates `.xlsx`/`.csv` export, file import parsing, and merge/replace confirmation flows.
 */
class GoogleSheetsSyncViewModel(
    private val syncUseCase: SyncGoogleSheetsUseCase,
    private val fileManager: GoogleSheetsFileManager,
    private val resetAllDataUseCase: ResetAllDataUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GoogleSheetsSyncUiState())
    val uiState: StateFlow<GoogleSheetsSyncUiState> = _uiState.asStateFlow()

    init {
        refreshSummary()
    }

    fun refreshSummary() {
        viewModelScope.launch {
            val (days, slots) = syncUseCase.getCurrentDatabaseSummary()
            _uiState.update { it.copy(currentDaysCount = days, currentSlotsCount = slots) }
        }
    }

    fun onExport(
        format: SheetsFileFormat,
        onReadyToShare: (ExportedSheetsFile) -> Unit,
    ) {
        if (_uiState.value.isWorking) return

        _uiState.update {
            it.copy(isWorking = true, statusMessage = null, errorMessage = null)
        }
        viewModelScope.launch {
            val bytesResult = runCatching {
                when (format) {
                    SheetsFileFormat.XLSX -> syncUseCase.exportXlsx()
                    SheetsFileFormat.CSV -> syncUseCase.exportCsv()
                }
            }
            val bytes = bytesResult.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        errorMessage = "Αποτυχία εξαγωγής δεδομένων: ${err.message ?: "άγνωστο σφάλμα"}.",
                    )
                }
                return@launch
            }

            fileManager.writeExportFile(bytes = bytes, format = format).fold(
                onSuccess = { exported ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            statusMessage = "Δημιουργήθηκε το αρχείο ${exported.displayName}.",
                            errorMessage = null,
                        )
                    }
                    onReadyToShare(exported)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            errorMessage = "Αδυναμία αποθήκευσης αρχείου εξαγωγής: ${err.message ?: "άγνωστο σφάλμα"}.",
                        )
                    }
                },
            )
        }
    }

    fun onImportFileSelected(uri: Uri) {
        if (_uiState.value.isWorking) return

        _uiState.update {
            it.copy(isWorking = true, statusMessage = null, errorMessage = null)
        }
        viewModelScope.launch {
            fileManager.readImportBytes(uri).fold(
                onSuccess = { (fileName, bytes) ->
                    when (val parsed = syncUseCase.parseImport(bytes)) {
                        is SheetsParseResult.Success -> {
                            _uiState.update {
                                it.copy(
                                    isWorking = false,
                                    pendingImport = parsed.data,
                                    pendingFileName = fileName,
                                    errorMessage = null,
                                )
                            }
                        }
                        is SheetsParseResult.Error -> {
                            _uiState.update {
                                it.copy(
                                    isWorking = false,
                                    pendingImport = null,
                                    pendingFileName = null,
                                    errorMessage = parsed.message,
                                )
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            pendingImport = null,
                            pendingFileName = null,
                            errorMessage = err.message ?: "Αδυναμία ανάγνωσης του επιλεγμένου αρχείου.",
                        )
                    }
                },
            )
        }
    }

    fun onSelectStrategy(strategy: ImportStrategy) {
        _uiState.update { it.copy(selectedStrategy = strategy) }
    }

    fun onConfirmImport() {
        val current = _uiState.value
        val pending = current.pendingImport ?: return
        if (current.isWorking) return

        _uiState.update { it.copy(isWorking = true, statusMessage = null, errorMessage = null) }
        viewModelScope.launch {
            runCatching {
                syncUseCase.applyImport(pending.records, current.selectedStrategy)
                syncUseCase.getCurrentDatabaseSummary()
            }.fold(
                onSuccess = { (daysCount, slotsCount) ->
                    val strategyDesc = when (current.selectedStrategy) {
                        ImportStrategy.MERGE_UPSERT -> "συγχώνευση"
                        ImportStrategy.REPLACE_ALL -> "πλήρης αντικατάσταση"
                    }
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            currentDaysCount = daysCount,
                            currentSlotsCount = slotsCount,
                            pendingImport = null,
                            pendingFileName = null,
                            statusMessage = "Ολοκληρώθηκε επιτυχώς ($strategyDesc): ${pending.records.size} ημέρες, ${pending.totalSlotsCount} διαστήματα ταΐσματος.",
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            errorMessage = "Αποτυχία ενημέρωσης βάσης: ${err.message ?: "άγνωστο σφάλμα"}.",
                        )
                    }
                },
            )
        }
    }

    fun onCancelPendingImport() {
        _uiState.update {
            it.copy(pendingImport = null, pendingFileName = null, errorMessage = null)
        }
    }

    /** Permanently deletes all local database rows, profile photos, and cached export files. */
    fun onResetAllData(onResetCompleted: () -> Unit) {
        if (_uiState.value.isWorking) return

        _uiState.update { it.copy(isWorking = true, statusMessage = null, errorMessage = null) }
        viewModelScope.launch {
            runCatching {
                resetAllDataUseCase()
            }.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            currentDaysCount = 0,
                            currentSlotsCount = 0,
                            pendingImport = null,
                            pendingFileName = null,
                            statusMessage = null,
                            errorMessage = null,
                        )
                    }
                    onResetCompleted()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            errorMessage = "Αποτυχία διαγραφής δεδομένων: ${err.message ?: "άγνωστο σφάλμα"}.",
                        )
                    }
                },
            )
        }
    }

    fun onDismissMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        fun factory(
            syncUseCase: SyncGoogleSheetsUseCase,
            fileManager: GoogleSheetsFileManager,
            resetAllDataUseCase: ResetAllDataUseCase,
        ): ViewModelProvider.Factory = singleViewModelFactory {
            GoogleSheetsSyncViewModel(syncUseCase, fileManager, resetAllDataUseCase)
        }
    }
}
