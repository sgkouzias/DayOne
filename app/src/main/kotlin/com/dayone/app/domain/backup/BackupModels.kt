package com.dayone.app.domain.backup

import com.dayone.app.domain.model.BabyGender
import com.dayone.app.domain.sheets.ParsedSheetsImport
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

const val BACKUP_SCHEMA_VERSION = 1
const val ENTRY_HISTORY_XLSX = "history.xlsx"
const val ENTRY_PROFILE_SETTINGS_JSON = "profile_settings.json"
const val ENTRY_BABY_PHOTO_JPG = "baby_photo.jpg"
const val BACKUP_FILE_PREFIX = "meraproti_backup_"
const val BACKUP_FILE_SUFFIX = ".zip"
const val MAX_AUTO_BACKUP_FILES = 5
const val MILLIS_PER_DAY = 86_400_000L
const val DEFAULT_SNOOZE_MILLIS = 24L * 60L * 60L * 1000L

val ALLOWED_BACKUP_INTERVAL_DAYS = listOf(7, 14, 30)

private val BACKUP_FILENAME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm", Locale.US)

/** Persisted backup reminder and SAF auto-backup configuration and runtime timestamps. */
data class BackupSettings(
    val lastBackupEpochMs: Long = 0L,
    val lastDataChangeEpochMs: Long = 0L,
    val reminderEnabled: Boolean = false,
    val reminderIntervalDays: Int = 7,
    val reminderSnoozedUntilEpochMs: Long = 0L,
    val autoBackupEnabled: Boolean = false,
    val autoBackupTreeUri: String? = null,
    val autoBackupFolderDisplayName: String? = null,
    val autoBackupIntervalDays: Int = 7,
    val lastAutoBackupError: String? = null,
)

/** Snapshot of backup-related app preferences serialized inside `profile_settings.json`. */
data class BackupAppSettingsSnapshot(
    val reminderEnabled: Boolean = false,
    val reminderIntervalDays: Int = 7,
    val autoBackupEnabled: Boolean = false,
    val autoBackupIntervalDays: Int = 7,
)

/** Snapshot of baby profile fields serialized inside `profile_settings.json` (without device paths). */
data class BackupProfileSnapshot(
    val name: String = "",
    val gender: BabyGender? = null,
    val birthDate: LocalDate? = null,
    val isOnboardingCompleted: Boolean = true,
    val recordAlertsEnabled: Boolean = true,
    val hasPhoto: Boolean = false,
)

/** Top-level metadata payload stored as `profile_settings.json` inside `.zip` backups. */
data class BackupMetadataPayload(
    val backupSchemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val profile: BackupProfileSnapshot?,
    val settings: BackupAppSettingsSnapshot,
)

/** Validated contents extracted from a `meraproti_backup_*.zip` archive. */
data class ParsedBackupZip(
    val sheetsImport: ParsedSheetsImport,
    val metadata: BackupMetadataPayload? = null,
    val babyPhotoBytes: ByteArray? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedBackupZip) return false
        if (sheetsImport != other.sheetsImport) return false
        if (metadata != other.metadata) return false
        if (babyPhotoBytes == null && other.babyPhotoBytes == null) return true
        if (babyPhotoBytes == null || other.babyPhotoBytes == null) return false
        return babyPhotoBytes.contentEquals(other.babyPhotoBytes)
    }

    override fun hashCode(): Int {
        var result = sheetsImport.hashCode()
        result = 31 * result + (metadata?.hashCode() ?: 0)
        result = 31 * result + (babyPhotoBytes?.contentHashCode() ?: 0)
        return result
    }
}

/** Outcome of reading and validating a `.zip` backup archive. */
sealed interface BackupZipParseResult {
    data class Success(val data: ParsedBackupZip) : BackupZipParseResult
    data class Error(val message: String) : BackupZipParseResult
}

/** Minimal metadata used to sort and rotate SAF backup `.zip` files. */
data class BackupRotationEntry(
    val id: String,
    val name: String,
    val lastModifiedEpochMs: Long,
)

/** Outcome of a single scheduled or manual SAF auto-backup execution. */
sealed interface AutoBackupRunResult {
    data class Success(val fileName: String) : AutoBackupRunResult
    data class Skipped(val reason: String) : AutoBackupRunResult
    data class Error(val message: String) : AutoBackupRunResult
}

/** Formats the canonical backup filename `meraproti_backup_YYYY-MM-DD_HHmm.zip`. */
fun formatBackupZipFileName(
    epochMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val timestamp = Instant.ofEpochMilli(epochMs).atZone(zoneId).format(BACKUP_FILENAME_FORMATTER)
    return "$BACKUP_FILE_PREFIX$timestamp$BACKUP_FILE_SUFFIX"
}
