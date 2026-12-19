package com.dayone.app.data.backup

import com.dayone.app.domain.backup.AutoBackupRunResult
import com.dayone.app.domain.backup.BackupReminderPolicy
import com.dayone.app.domain.backup.BackupSettingsStore
import com.dayone.app.domain.backup.formatBackupZipFileName
import com.dayone.app.domain.usecase.BackupZipUseCase

/**
 * Shared execution coordinator invoked by both [AutoBackupWorker] and the manual
 * "Backup τώρα" UI action. Never throws; failures are persisted to `lastAutoBackupError`.
 */
class AutoBackupExecutor(
    private val settingsStore: BackupSettingsStore,
    private val backupZipUseCase: BackupZipUseCase,
    private val safBackupStorage: SafBackupStorage,
    private val clockEpochMs: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun runBackup(force: Boolean): AutoBackupRunResult {
        val settings = settingsStore.getSettings()
        val treeUri = settings.autoBackupTreeUri
        if (treeUri.isNullOrBlank()) {
            val message = "Δεν έχει επιλεγεί φάκελος SAF για αυτόματο backup."
            if (force) {
                settingsStore.setLastAutoBackupError(message)
                return AutoBackupRunResult.Error(message)
            }
            return AutoBackupRunResult.Skipped(message)
        }

        if (!force && !settings.autoBackupEnabled) {
            return AutoBackupRunResult.Skipped("Το αυτόματο backup είναι απενεργοποιημένο.")
        }

        if (!force && !BackupReminderPolicy.hasPendingChangesForAutoBackup(settings)) {
            return AutoBackupRunResult.Skipped("Δεν υπάρχουν νέες αλλαγές από το τελευταίο backup.")
        }

        val now = clockEpochMs()
        val zipBytes = runCatching {
            backupZipUseCase.createBackupZip()
        }.getOrElse { err ->
            val message = "Αποτυχία δημιουργίας backup (.zip): ${err.message ?: "άγνωστο σφάλμα"}."
            settingsStore.setLastAutoBackupError(message)
            return AutoBackupRunResult.Error(message)
        }

        val fileName = formatBackupZipFileName(now)
        return safBackupStorage.writeZipWithRotation(
            treeUriString = treeUri,
            fileName = fileName,
            zipBytes = zipBytes,
        ).fold(
            onSuccess = { writtenName ->
                settingsStore.recordBackupSuccess(epochMs = now, clearAutoBackupError = true)
                AutoBackupRunResult.Success(writtenName)
            },
            onFailure = { err ->
                val message = err.message ?: "Αποτυχία αποθήκευσης backup στον επιλεγμένο φάκελο."
                settingsStore.setLastAutoBackupError(message)
                AutoBackupRunResult.Error(message)
            },
        )
    }
}
