package com.dayone.app.data.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dayone.app.DayOneApplication
import com.dayone.app.domain.backup.AutoBackupRunResult

/**
 * Offline periodic worker writing `meraproti_backup_*.zip` to the user-selected SAF directory
 * when data has changed since the last backup. Never displays notifications or accesses network.
 */
class AutoBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DayOneApplication ?: return Result.failure()
        return when (app.container.autoBackupExecutor.runBackup(force = false)) {
            is AutoBackupRunResult.Success,
            is AutoBackupRunResult.Skipped,
            -> Result.success()
            is AutoBackupRunResult.Error -> Result.failure()
        }
    }
}
