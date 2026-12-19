package com.dayone.app.domain.backup

/**
 * Pure domain rules governing in-app backup reminder eligibility, auto-backup dirty checks,
 * and SAF `.zip` rotation (retaining the newest [MAX_AUTO_BACKUP_FILES] backups).
 */
object BackupReminderPolicy {

    /** Normalizes any interval input to the supported `{7, 14, 30}` day options. */
    fun normalizeIntervalDays(days: Int): Int =
        if (days in ALLOWED_BACKUP_INTERVAL_DAYS) days else 7

    /** Returns `true` when an in-app backup reminder banner should be shown at [nowEpochMs]. */
    fun isReminderDue(settings: BackupSettings, nowEpochMs: Long): Boolean {
        if (!settings.reminderEnabled) return false
        if (settings.reminderSnoozedUntilEpochMs > nowEpochMs) return false
        if (settings.lastBackupEpochMs <= 0L) return true
        val intervalMs = normalizeIntervalDays(settings.reminderIntervalDays) * MILLIS_PER_DAY
        return (nowEpochMs - settings.lastBackupEpochMs) >= intervalMs
    }

    /** Returns whole days elapsed since [lastBackupEpochMs], or `null` if never backed up. */
    fun daysSinceLastBackup(lastBackupEpochMs: Long, nowEpochMs: Long): Int? {
        if (lastBackupEpochMs <= 0L) return null
        return ((nowEpochMs - lastBackupEpochMs).coerceAtLeast(0L) / MILLIS_PER_DAY).toInt()
    }

    /** Returns `true` when auto-backup should write a new archive (no prior backup or newer changes). */
    fun hasPendingChangesForAutoBackup(settings: BackupSettings): Boolean =
        settings.lastBackupEpochMs <= 0L || settings.lastDataChangeEpochMs > settings.lastBackupEpochMs

    /** Matches canonical backup archive names (`meraproti_backup_*.zip`). */
    fun isAutoBackupZipFileName(name: String): Boolean =
        name.startsWith(BACKUP_FILE_PREFIX) && name.endsWith(BACKUP_FILE_SUFFIX)

    /**
     * Selects older `meraproti_backup_*.zip` entries to delete so at most [maxKeep] newest
     * backups remain. Unrelated files are ignored.
     */
    fun selectBackupsToDelete(
        files: List<BackupRotationEntry>,
        maxKeep: Int = MAX_AUTO_BACKUP_FILES,
    ): List<BackupRotationEntry> {
        val safeKeep = maxKeep.coerceAtLeast(1)
        return files
            .filter { isAutoBackupZipFileName(it.name) }
            .sortedWith(
                compareByDescending<BackupRotationEntry> { it.lastModifiedEpochMs }
                    .thenByDescending { it.name },
            )
            .drop(safeKeep)
    }
}
