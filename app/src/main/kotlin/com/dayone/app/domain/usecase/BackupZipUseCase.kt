package com.dayone.app.domain.usecase

import com.dayone.app.domain.backup.BACKUP_SCHEMA_VERSION
import com.dayone.app.domain.backup.BackupAppSettingsSnapshot
import com.dayone.app.domain.backup.BackupMetadataPayload
import com.dayone.app.domain.backup.BackupProfileSnapshot
import com.dayone.app.domain.backup.BackupSettingsStore
import com.dayone.app.domain.backup.BackupZipCodec
import com.dayone.app.domain.backup.BackupZipParseResult
import com.dayone.app.domain.backup.ParsedBackupZip
import com.dayone.app.domain.model.BabyProfile
import com.dayone.app.domain.repository.DayOneRepository
import com.dayone.app.domain.sheets.GoogleSheetsCodec
import com.dayone.app.domain.sheets.ImportStrategy
import com.dayone.app.domain.storage.BabyPhotoStore

/**
 * Coordinates creating, validating, and restoring full offline `.zip` backups containing:
 * `history.xlsx`, `profile_settings.json`, and optional `baby_photo.jpg`.
 */
class BackupZipUseCase(
    private val repository: DayOneRepository,
    private val sheetsCodec: GoogleSheetsCodec,
    private val photoStore: BabyPhotoStore,
    private val settingsStore: BackupSettingsStore,
    private val zipCodec: BackupZipCodec = BackupZipCodec(),
    private val clockEpochMs: () -> Long = { System.currentTimeMillis() },
) {

    /** Builds a full backup `.zip` byte array from current database, settings, and photo state. */
    suspend fun createBackupZip(): ByteArray {
        val records = repository.getAllDayRecords()
        val historyXlsxBytes = sheetsCodec.exportToXlsx(records)
        val profile = repository.getBabyProfile()
        val settings = settingsStore.getSettings()
        val photoBytes = profile?.photoPath
            ?.takeIf { it.isNotBlank() }
            ?.let { path -> photoStore.readPhotoBytes(path) }
            ?.takeIf { it.isNotEmpty() }

        val metadata = BackupMetadataPayload(
            backupSchemaVersion = BACKUP_SCHEMA_VERSION,
            exportedAtEpochMs = clockEpochMs(),
            profile = profile?.let {
                BackupProfileSnapshot(
                    name = it.name,
                    gender = it.gender,
                    birthDate = it.birthDate,
                    isOnboardingCompleted = it.isOnboardingCompleted,
                    recordAlertsEnabled = it.recordAlertsEnabled,
                    hasPhoto = photoBytes != null,
                )
            },
            settings = BackupAppSettingsSnapshot(
                reminderEnabled = settings.reminderEnabled,
                reminderIntervalDays = settings.reminderIntervalDays,
                autoBackupEnabled = settings.autoBackupEnabled,
                autoBackupIntervalDays = settings.autoBackupIntervalDays,
            ),
        )

        return zipCodec.encode(
            historyXlsxBytes = historyXlsxBytes,
            metadata = metadata,
            babyPhotoBytes = photoBytes,
        )
    }

    /** Returns `true` when [bytes] is a full backup `.zip` containing `history.xlsx`. */
    fun isBackupZip(bytes: ByteArray): Boolean = zipCodec.isBackupZip(bytes)

    /** Extracts and validates a full backup `.zip` archive. */
    fun parseBackupZip(bytes: ByteArray): BackupZipParseResult =
        zipCodec.decode(bytes, sheetsCodec)

    /**
     * Restores history records using [strategy] and optionally restores profile, baby photo, and
     * app backup settings from [parsed].
     *
     * @return `true` when the baby photo was restored or changed (so UI can clear avatar caches).
     */
    suspend fun restoreFromBackupZip(
        parsed: ParsedBackupZip,
        strategy: ImportStrategy,
        restoreProfileAndSettings: Boolean,
    ): Boolean {
        repository.importDayRecords(parsed.sheetsImport.records, strategy)
        if (!restoreProfileAndSettings || parsed.metadata == null) {
            return false
        }

        var photoChanged = false
        val profileSnapshot = parsed.metadata.profile
        if (profileSnapshot != null) {
            val previousPhotoPath = repository.getBabyProfile()?.photoPath
            val restoredPhotoPath = if (parsed.babyPhotoBytes != null && parsed.babyPhotoBytes.isNotEmpty()) {
                photoStore.importPhotoBytes(parsed.babyPhotoBytes).getOrNull()
            } else {
                null
            }
            val effectivePhotoPath = restoredPhotoPath
                ?: if (profileSnapshot.hasPhoto) null else previousPhotoPath?.takeIf { it.isBlank() }

            repository.saveBabyProfile(
                BabyProfile(
                    name = profileSnapshot.name,
                    gender = profileSnapshot.gender,
                    birthDate = profileSnapshot.birthDate,
                    isOnboardingCompleted = true,
                    photoPath = effectivePhotoPath,
                    recordAlertsEnabled = profileSnapshot.recordAlertsEnabled,
                ),
            )
            photoStore.cleanupUnusedPhotos(effectivePhotoPath)
            photoChanged = previousPhotoPath != effectivePhotoPath
        }

        settingsStore.applyRestoredSettings(parsed.metadata.settings)
        return photoChanged
    }
}
