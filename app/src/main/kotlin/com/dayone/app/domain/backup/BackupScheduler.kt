package com.dayone.app.domain.backup

/**
 * Schedules or cancels periodic offline auto-backup work according to [BackupSettings].
 */
interface BackupScheduler {
    fun syncSchedule(settings: BackupSettings)
    fun cancelScheduledAutoBackup()
}
