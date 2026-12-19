package com.dayone.app

import com.dayone.app.domain.backup.BackupReminderPolicy
import com.dayone.app.domain.backup.BackupSettings
import com.dayone.app.domain.backup.MILLIS_PER_DAY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupReminderPolicyTest {

    private val baseTime = 1_766_100_000_000L

    @Test
    fun `reminder is hidden when disabled even if never backed up`() {
        val settings = BackupSettings(reminderEnabled = false, lastBackupEpochMs = 0L)
        assertFalse(BackupReminderPolicy.isReminderDue(settings, baseTime))
    }

    @Test
    fun `reminder is due when enabled and no backup exists`() {
        val settings = BackupSettings(reminderEnabled = true, lastBackupEpochMs = 0L)
        assertTrue(BackupReminderPolicy.isReminderDue(settings, baseTime))
        assertNull(BackupReminderPolicy.daysSinceLastBackup(0L, baseTime))
    }

    @Test
    fun `reminder respects 7 14 and 30 day interval boundaries`() {
        listOf(7, 14, 30).forEach { interval ->
            val settings = BackupSettings(
                reminderEnabled = true,
                reminderIntervalDays = interval,
                lastBackupEpochMs = baseTime,
            )
            val justBefore = baseTime + interval * MILLIS_PER_DAY - 1L
            val exactlyAt = baseTime + interval * MILLIS_PER_DAY
            assertFalse(
                "Expected not due just before $interval days",
                BackupReminderPolicy.isReminderDue(settings, justBefore),
            )
            assertTrue(
                "Expected due at exactly $interval days",
                BackupReminderPolicy.isReminderDue(settings, exactlyAt),
            )
            assertEquals(
                interval,
                BackupReminderPolicy.daysSinceLastBackup(baseTime, exactlyAt),
            )
        }
    }

    @Test
    fun `reminder is suppressed while snoozed and reappears after snooze expires`() {
        val settings = BackupSettings(
            reminderEnabled = true,
            reminderIntervalDays = 7,
            lastBackupEpochMs = baseTime,
            reminderSnoozedUntilEpochMs = baseTime + 10 * MILLIS_PER_DAY,
        )
        assertFalse(BackupReminderPolicy.isReminderDue(settings, baseTime + 8 * MILLIS_PER_DAY))
        assertFalse(BackupReminderPolicy.isReminderDue(settings, baseTime + 10 * MILLIS_PER_DAY - 1L))
        assertTrue(BackupReminderPolicy.isReminderDue(settings, baseTime + 10 * MILLIS_PER_DAY))
    }

    @Test
    fun `normalizeIntervalDays defaults unsupported values to 7`() {
        assertEquals(7, BackupReminderPolicy.normalizeIntervalDays(3))
        assertEquals(7, BackupReminderPolicy.normalizeIntervalDays(7))
        assertEquals(14, BackupReminderPolicy.normalizeIntervalDays(14))
        assertEquals(30, BackupReminderPolicy.normalizeIntervalDays(30))
        assertEquals(7, BackupReminderPolicy.normalizeIntervalDays(99))
    }

    @Test
    fun `hasPendingChangesForAutoBackup checks dirty timestamp against last backup`() {
        assertTrue(
            BackupReminderPolicy.hasPendingChangesForAutoBackup(
                BackupSettings(lastBackupEpochMs = 0L, lastDataChangeEpochMs = 0L),
            ),
        )
        assertFalse(
            BackupReminderPolicy.hasPendingChangesForAutoBackup(
                BackupSettings(lastBackupEpochMs = 1000L, lastDataChangeEpochMs = 1000L),
            ),
        )
        assertFalse(
            BackupReminderPolicy.hasPendingChangesForAutoBackup(
                BackupSettings(lastBackupEpochMs = 1000L, lastDataChangeEpochMs = 500L),
            ),
        )
        assertTrue(
            BackupReminderPolicy.hasPendingChangesForAutoBackup(
                BackupSettings(lastBackupEpochMs = 1000L, lastDataChangeEpochMs = 1001L),
            ),
        )
    }
}
