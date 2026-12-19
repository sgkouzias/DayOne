package com.dayone.app

import com.dayone.app.domain.backup.BackupReminderPolicy
import com.dayone.app.domain.backup.BackupRotationEntry
import com.dayone.app.domain.backup.MAX_AUTO_BACKUP_FILES
import com.dayone.app.domain.backup.formatBackupZipFileName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class BackupRotationTest {

    @Test
    fun `rotation keeps 5 most recent backup zips and ignores unrelated files`() {
        val files = listOf(
            BackupRotationEntry("1", "meraproti_backup_2026-12-01_0900.zip", 100L),
            BackupRotationEntry("2", "meraproti_backup_2026-12-02_0900.zip", 200L),
            BackupRotationEntry("3", "meraproti_backup_2026-12-03_0900.zip", 300L),
            BackupRotationEntry("4", "meraproti_backup_2026-12-04_0900.zip", 400L),
            BackupRotationEntry("5", "meraproti_backup_2026-12-05_0900.zip", 500L),
            BackupRotationEntry("6", "meraproti_backup_2026-12-06_0900.zip", 600L),
            BackupRotationEntry("7", "meraproti_backup_2026-12-07_0900.zip", 700L),
            BackupRotationEntry("u1", "notes.txt", 10L),
            BackupRotationEntry("u2", "MeraProti_Export_2026-12-01.xlsx", 5L),
        )

        val toDelete = BackupReminderPolicy.selectBackupsToDelete(files, MAX_AUTO_BACKUP_FILES)
        assertEquals(
            listOf("meraproti_backup_2026-12-02_0900.zip", "meraproti_backup_2026-12-01_0900.zip"),
            toDelete.map { it.name },
        )
    }

    @Test
    fun `rotation uses filename descending order when timestamps tie`() {
        val files = (1..7).map { day ->
            val name = "meraproti_backup_2026-12-${day.toString().padStart(2, '0')}_1200.zip"
            BackupRotationEntry("id-$day", name, lastModifiedEpochMs = 500L)
        }

        val toDelete = BackupReminderPolicy.selectBackupsToDelete(files, maxKeep = 5)
        assertEquals(
            listOf("meraproti_backup_2026-12-02_1200.zip", "meraproti_backup_2026-12-01_1200.zip"),
            toDelete.map { it.name },
        )
    }

    @Test
    fun `rotation deletes nothing when 5 or fewer backup zips exist`() {
        val files = (1..5).map { day ->
            BackupRotationEntry(
                id = "id-$day",
                name = "meraproti_backup_2026-12-0${day}_1000.zip",
                lastModifiedEpochMs = day * 1000L,
            )
        }
        assertTrue(BackupReminderPolicy.selectBackupsToDelete(files).isEmpty())
    }

    @Test
    fun `formatBackupZipFileName produces canonical timestamped zip name`() {
        val epochMs = LocalDateTime.of(2026, 12, 19, 18, 5)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
        assertEquals(
            "meraproti_backup_2026-12-19_1805.zip",
            formatBackupZipFileName(epochMs, ZoneOffset.UTC),
        )
    }
}
