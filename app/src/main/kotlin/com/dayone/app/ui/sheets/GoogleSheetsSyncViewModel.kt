package com.dayone.app.ui.sheets

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dayone.app.data.backup.AutoBackupExecutor
import com.dayone.app.data.backup.SafBackupStorage
import com.dayone.app.data.local.ExportedSheetsFile
import com.dayone.app.data.local.GoogleSheetsFileManager
import com.dayone.app.domain.backup.AutoBackupRunResult
import com.dayone.app.domain.backup.BackupReminderPolicy
import com.dayone.app.domain.backup.BackupScheduler
import com.dayone.app.domain.backup.BackupSettings
import com.dayone.app.domain.backup.BackupSettingsStore
import com.dayone.app.domain.backup.BackupZipParseResult
import com.dayone.app.domain.backup.DEFAULT_SNOOZE_MILLIS
import com.dayone.app.domain.backup.ParsedBackupZip
import com.dayone.app.domain.backup.formatBackupZipFileName
import com.dayone.app.domain.sheets.ImportStrategy
import com.dayone.app.domain.sheets.ParsedSheetsImport
import com.dayone.app.domain.sheets.SheetsFileFormat
import com.dayone.app.domain.sheets.SheetsParseResult
import com.dayone.app.domain.usecase.BackupZipUseCase
import com.dayone.app.domain.usecase.ResetAllDataUseCase
import com.dayone.app.domain.usecase.SyncGoogleSheetsUseCase
import com.dayone.app.ui.util.singleViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Immutable UI state for [GoogleSheetsSyncScreen] tracking export/import progress, backups, and previews. */
data class GoogleSheetsSyncUiState(
    val currentDaysCount: Int = 0,
    val currentSlotsCount: Int = 0,
    val isWorking: Boolean = false,
    val pendingImport: ParsedSheetsImport? = null,
    val pendingBackupZip: ParsedBackupZip? = null,
    val restoreProfileAndSettings: Boolean = false,
    val pendingFileName: String? = null,
    val selectedStrategy: ImportStrategy = ImportStrategy.MERGE_UPSERT,
    val backupSettings: BackupSettings = BackupSettings(),
    val showBackupReminder: Boolean = false,
    val daysSinceLastBackup: Int? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

/**
 * Coordinates `.xlsx`/`.csv`/`.zip` export, file import parsing, merge/replace confirmation flows,
 * in-app backup reminders, and SAF auto-backup scheduling.
 */
class GoogleSheetsSyncViewModel(
    private val syncUseCase: SyncGoogleSheetsUseCase,
    private val fileManager: GoogleSheetsFileManager,
    private val resetAllDataUseCase: ResetAllDataUseCase,
    private val backupSettingsStore: BackupSettingsStore,
    private val backupZipUseCase: BackupZipUseCase,
    private val safBackupStorage: SafBackupStorage,
    private val autoBackupExecutor: AutoBackupExecutor,
    private val backupScheduler: BackupScheduler,
    private val nowEpochMsProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(GoogleSheetsSyncUiState())
    val uiState: StateFlow<GoogleSheetsSyncUiState> = _uiState.asStateFlow()

    init {
        refreshSummary()
        viewModelScope.launch {
            backupSettingsStore.observeSettings().collect { settings ->
                val now = nowEpochMsProvider()
                _uiState.update { current ->
                    current.copy(
                        backupSettings = settings,
                        showBackupReminder = BackupReminderPolicy.isReminderDue(settings, now),
                        daysSinceLastBackup = BackupReminderPolicy.daysSinceLastBackup(
                            settings.lastBackupEpochMs,
                            now,
                        ),
                    )
                }
            }
        }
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
                    backupSettingsStore.recordBackupSuccess(epochMs = nowEpochMsProvider())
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

    fun onExportFullBackupZip(onReadyToShare: (ExportedSheetsFile) -> Unit) {
        if (_uiState.value.isWorking) return

        _uiState.update {
            it.copy(isWorking = true, statusMessage = null, errorMessage = null)
        }
        viewModelScope.launch {
            val now = nowEpochMsProvider()
            val bytes = runCatching {
                backupZipUseCase.createBackupZip()
            }.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        errorMessage = "Αποτυχία δημιουργίας πακέτου .zip: ${err.message ?: "άγνωστο σφάλμα"}.",
                    )
                }
                return@launch
            }

            val fileName = formatBackupZipFileName(now)
            fileManager.writeBackupZipFile(bytes = bytes, fileName = fileName).fold(
                onSuccess = { exported ->
                    backupSettingsStore.recordBackupSuccess(epochMs = now)
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            statusMessage = "Δημιουργήθηκε το πλήρες αντίγραφο ${exported.displayName}.",
                            errorMessage = null,
                        )
                    }
                    onReadyToShare(exported)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            errorMessage = "Αδυναμία αποθήκευσης .zip: ${err.message ?: "άγνωστο σφάλμα"}.",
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
                    if (backupZipUseCase.isBackupZip(bytes)) {
                        when (val zipResult = backupZipUseCase.parseBackupZip(bytes)) {
                            is BackupZipParseResult.Success -> {
                                val parsedZip = zipResult.data
                                _uiState.update {
                                    it.copy(
                                        isWorking = false,
                                        pendingImport = parsedZip.sheetsImport,
                                        pendingBackupZip = parsedZip,
                                        restoreProfileAndSettings = parsedZip.metadata != null,
                                        pendingFileName = fileName,
                                        errorMessage = null,
                                    )
                                }
                            }
                            is BackupZipParseResult.Error -> {
                                _uiState.update {
                                    it.copy(
                                        isWorking = false,
                                        pendingImport = null,
                                        pendingBackupZip = null,
                                        restoreProfileAndSettings = false,
                                        pendingFileName = null,
                                        errorMessage = zipResult.message,
                                    )
                                }
                            }
                        }
                    } else {
                        when (val parsed = syncUseCase.parseImport(bytes)) {
                            is SheetsParseResult.Success -> {
                                _uiState.update {
                                    it.copy(
                                        isWorking = false,
                                        pendingImport = parsed.data,
                                        pendingBackupZip = null,
                                        restoreProfileAndSettings = false,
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
                                        pendingBackupZip = null,
                                        restoreProfileAndSettings = false,
                                        pendingFileName = null,
                                        errorMessage = parsed.message,
                                    )
                                }
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            pendingImport = null,
                            pendingBackupZip = null,
                            restoreProfileAndSettings = false,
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

    fun onToggleRestoreProfileAndSettings(enabled: Boolean) {
        _uiState.update { it.copy(restoreProfileAndSettings = enabled) }
    }

    fun onConfirmImport(onProfilePhotoRestored: () -> Unit = {}) {
        val current = _uiState.value
        val pending = current.pendingImport ?: return
        if (current.isWorking) return

        _uiState.update { it.copy(isWorking = true, statusMessage = null, errorMessage = null) }
        viewModelScope.launch {
            runCatching {
                val pendingZip = current.pendingBackupZip
                val photoChanged = if (pendingZip != null) {
                    val changed = backupZipUseCase.restoreFromBackupZip(
                        parsed = pendingZip,
                        strategy = current.selectedStrategy,
                        restoreProfileAndSettings = current.restoreProfileAndSettings,
                    )
                    if (current.restoreProfileAndSettings && pendingZip.metadata != null) {
                        val updatedSettings = backupSettingsStore.getSettings()
                        backupScheduler.syncSchedule(updatedSettings)
                    }
                    changed
                } else {
                    syncUseCase.applyImport(pending.records, current.selectedStrategy)
                    false
                }
                val summary = syncUseCase.getCurrentDatabaseSummary()
                Triple(summary.first, summary.second, photoChanged)
            }.fold(
                onSuccess = { (daysCount, slotsCount, photoChanged) ->
                    if (photoChanged) {
                        onProfilePhotoRestored()
                    }
                    val strategyDesc = when (current.selectedStrategy) {
                        ImportStrategy.MERGE_UPSERT -> "συγχώνευση"
                        ImportStrategy.REPLACE_ALL -> "πλήρης αντικατάσταση"
                    }
                    val restoredExtra = if (
                        current.pendingBackupZip?.metadata != null &&
                        current.restoreProfileAndSettings
                    ) {
                        " & επαναφορά προφίλ/ρυθμίσεων"
                    } else {
                        ""
                    }
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            currentDaysCount = daysCount,
                            currentSlotsCount = slotsCount,
                            pendingImport = null,
                            pendingBackupZip = null,
                            restoreProfileAndSettings = false,
                            pendingFileName = null,
                            statusMessage = "Ολοκληρώθηκε επιτυχώς ($strategyDesc$restoredExtra): ${pending.records.size} ημέρες, ${pending.totalSlotsCount} διαστήματα ταΐσματος.",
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
            it.copy(
                pendingImport = null,
                pendingBackupZip = null,
                restoreProfileAndSettings = false,
                pendingFileName = null,
                errorMessage = null,
            )
        }
    }

    fun onToggleReminder(enabled: Boolean) {
        viewModelScope.launch {
            backupSettingsStore.setReminderEnabled(enabled, nowEpochMsProvider())
        }
    }

    fun onSelectReminderInterval(days: Int) {
        viewModelScope.launch {
            backupSettingsStore.setReminderIntervalDays(days, nowEpochMsProvider())
        }
    }

    fun onSnoozeReminder() {
        viewModelScope.launch {
            backupSettingsStore.snoozeReminderUntil(nowEpochMsProvider() + DEFAULT_SNOOZE_MILLIS)
        }
    }

    fun onToggleAutoBackup(enabled: Boolean) {
        viewModelScope.launch {
            backupSettingsStore.setAutoBackupEnabled(enabled, nowEpochMsProvider())
            val updated = backupSettingsStore.getSettings()
            backupScheduler.syncSchedule(updated)
        }
    }

    fun onSelectAutoBackupInterval(days: Int) {
        viewModelScope.launch {
            backupSettingsStore.setAutoBackupIntervalDays(days, nowEpochMsProvider())
            val updated = backupSettingsStore.getSettings()
            backupScheduler.syncSchedule(updated)
        }
    }

    fun onAutoBackupFolderSelected(treeUri: Uri, enableAutoBackupAfterPick: Boolean = false) {
        viewModelScope.launch {
            safBackupStorage.takePersistableTreePermission(treeUri).fold(
                onSuccess = { displayName ->
                    backupSettingsStore.setAutoBackupFolder(treeUri.toString(), displayName)
                    if (enableAutoBackupAfterPick) {
                        backupSettingsStore.setAutoBackupEnabled(true, nowEpochMsProvider())
                    }
                    val updated = backupSettingsStore.getSettings()
                    backupScheduler.syncSchedule(updated)
                    _uiState.update {
                        it.copy(
                            statusMessage = "Επιλέχθηκε ο φάκελος backup: $displayName.",
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { err ->
                    val message = "Δεν ήταν δυνατή η αποθήκευση άδειας φακέλου SAF: ${err.message ?: "άγνωστο σφάλμα"}."
                    backupSettingsStore.setLastAutoBackupError(message)
                    _uiState.update {
                        it.copy(errorMessage = message)
                    }
                },
            )
        }
    }

    fun onRunAutoBackupNow() {
        if (_uiState.value.isWorking) return
        _uiState.update { it.copy(isWorking = true, statusMessage = null, errorMessage = null) }
        viewModelScope.launch {
            when (val result = autoBackupExecutor.runBackup(force = true)) {
                is AutoBackupRunResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            statusMessage = "Αποθηκεύτηκε το αυτόματο backup: ${result.fileName}.",
                            errorMessage = null,
                        )
                    }
                }
                is AutoBackupRunResult.Skipped -> {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            statusMessage = result.reason,
                            errorMessage = null,
                        )
                    }
                }
                is AutoBackupRunResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onDismissAutoBackupError() {
        viewModelScope.launch {
            backupSettingsStore.setLastAutoBackupError(null)
        }
    }

    /** Permanently deletes all local database rows, profile photos, and cached export files. */
    fun onResetAllData(onResetCompleted: () -> Unit) {
        if (_uiState.value.isWorking) return

        _uiState.update { it.copy(isWorking = true, statusMessage = null, errorMessage = null) }
        viewModelScope.launch {
            runCatching {
                resetAllDataUseCase()
                backupSettingsStore.onAllDataReset()
                backupScheduler.cancelScheduledAutoBackup()
            }.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            currentDaysCount = 0,
                            currentSlotsCount = 0,
                            pendingImport = null,
                            pendingBackupZip = null,
                            restoreProfileAndSettings = false,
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
            backupSettingsStore: BackupSettingsStore,
            backupZipUseCase: BackupZipUseCase,
            safBackupStorage: SafBackupStorage,
            autoBackupExecutor: AutoBackupExecutor,
            backupScheduler: BackupScheduler,
        ): ViewModelProvider.Factory = singleViewModelFactory {
            GoogleSheetsSyncViewModel(
                syncUseCase = syncUseCase,
                fileManager = fileManager,
                resetAllDataUseCase = resetAllDataUseCase,
                backupSettingsStore = backupSettingsStore,
                backupZipUseCase = backupZipUseCase,
                safBackupStorage = safBackupStorage,
                autoBackupExecutor = autoBackupExecutor,
                backupScheduler = backupScheduler,
            )
        }
    }
}
