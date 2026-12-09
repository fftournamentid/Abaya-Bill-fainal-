package com.example

import com.example.util.BackupPolicy
import com.example.util.BackupStatusColor
import com.example.util.FolderFileEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class BackupPolicyTest {

    private val tz = TimeZone.getTimeZone("Asia/Kolkata")

    private fun millisAt(year: Int, month1Based: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(tz).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun needsPopupToday_returnsTrueWhenNeverBackedUp() {
        val now = millisAt(2026, 12, 9, 10, 0)
        assertTrue(BackupPolicy.needsDailyPopupToday(lastBackupMillis = 0L, nowMillis = now, timeZone = tz))
    }

    @Test
    fun needsPopupToday_returnsTrueWhenLastBackupWasYesterday() {
        val yesterday = millisAt(2026, 12, 8, 23, 30)
        val today = millisAt(2026, 12, 9, 8, 15)
        assertTrue(BackupPolicy.needsDailyPopupToday(yesterday, today, tz))
    }

    @Test
    fun needsPopupToday_returnsFalseWhenAlreadyBackedUpToday() {
        val earlierToday = millisAt(2026, 12, 9, 0, 5)
        val laterToday = millisAt(2026, 12, 9, 18, 45)
        assertFalse(BackupPolicy.needsDailyPopupToday(earlierToday, laterToday, tz))
    }

    @Test
    fun evaluateBackupStatus_colorsAndRedBannerRules() {
        val now = millisAt(2026, 12, 9, 15, 0)

        // Backed up today -> GREEN
        val todayStatus = BackupPolicy.evaluateBackupStatus(
            lastBackupMillis = millisAt(2026, 12, 9, 11, 30),
            needsAttention = false,
            nowMillis = now,
            timeZone = tz,
        )
        assertEquals(BackupStatusColor.GREEN, todayStatus.color)
        assertTrue(todayStatus.chipText.startsWith("Backed up today"))
        assertFalse(todayStatus.showRedHomeBanner)

        // Yesterday -> ORANGE
        val yesterdayStatus = BackupPolicy.evaluateBackupStatus(
            lastBackupMillis = millisAt(2026, 12, 8, 23, 30),
            needsAttention = false,
            nowMillis = now,
            timeZone = tz,
        )
        assertEquals(BackupStatusColor.ORANGE, yesterdayStatus.color)
        assertEquals("Last backup: yesterday", yesterdayStatus.chipText)
        assertEquals("yesterday 11:30 PM", yesterdayStatus.popupLastBackupText)
        assertFalse(yesterdayStatus.showRedHomeBanner)

        // 2 days ago -> ORANGE
        val twoDaysStatus = BackupPolicy.evaluateBackupStatus(
            lastBackupMillis = millisAt(2026, 12, 7, 23, 30),
            needsAttention = false,
            nowMillis = now,
            timeZone = tz,
        )
        assertEquals(BackupStatusColor.ORANGE, twoDaysStatus.color)
        assertFalse(twoDaysStatus.showRedHomeBanner)

        // 3+ days ago -> RED + Red Home Banner
        val fourDaysStatus = BackupPolicy.evaluateBackupStatus(
            lastBackupMillis = millisAt(2026, 12, 5, 23, 30),
            needsAttention = false,
            nowMillis = now,
            timeZone = tz,
        )
        assertEquals(BackupStatusColor.RED, fourDaysStatus.color)
        assertEquals("No backup for 4 days", fourDaysStatus.chipText)
        assertTrue(fourDaysStatus.showRedHomeBanner)
        assertEquals("No backup for 4 days. Your data is at risk", fourDaysStatus.redBannerText)

        // Never backed up -> RED
        val neverStatus = BackupPolicy.evaluateBackupStatus(
            lastBackupMillis = 0L,
            needsAttention = false,
            nowMillis = now,
            timeZone = tz,
        )
        assertEquals(BackupStatusColor.RED, neverStatus.color)
        assertEquals("never", neverStatus.popupLastBackupText)

        // Needs attention on yesterday -> RED
        val attentionStatus = BackupPolicy.evaluateBackupStatus(
            lastBackupMillis = millisAt(2026, 12, 8, 23, 30),
            needsAttention = true,
            nowMillis = now,
            timeZone = tz,
        )
        assertEquals(BackupStatusColor.RED, attentionStatus.color)
        assertEquals("Backup needs attention", attentionStatus.chipText)
    }

    @Test
    fun keepLatest30Files_deletesOnlyOlderAppFilesAndNeverUserFiles() {
        val entries = mutableListOf<FolderFileEntry>()
        // Create 35 daily app backups from 2026-10-01 to 2026-11-04
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.OCTOBER, 1, 23, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        repeat(35) { idx ->
            val dateIso = BackupPolicy.localDateIso(cal.timeInMillis, tz)
            entries += FolderFileEntry(
                id = "app-$idx",
                name = BackupPolicy.fileNameForDate(dateIso),
                lastModifiedMillis = cal.timeInMillis,
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        // Add unrelated files in the same folder that MUST NEVER be deleted
        entries += FolderFileEntry(id = "user-1", name = "notes.txt", lastModifiedMillis = 100L)
        entries += FolderFileEntry(id = "user-2", name = "other-backup.json", lastModifiedMillis = 200L)
        entries += FolderFileEntry(id = "user-3", name = "Abaya Bill Book copy.json", lastModifiedMillis = 300L)

        val toDelete = BackupPolicy.filesToDeleteForRetention(entries, keepLatest = 30)

        assertEquals(5, toDelete.size)
        assertTrue(toDelete.all { BackupPolicy.isAppBackupFile(it.name) })
        assertEquals(
            listOf(
                "Abaya Bill Book 2026-10-05.json",
                "Abaya Bill Book 2026-10-04.json",
                "Abaya Bill Book 2026-10-03.json",
                "Abaya Bill Book 2026-10-02.json",
                "Abaya Bill Book 2026-10-01.json",
            ),
            toDelete.map { it.name },
        )
        assertFalse(toDelete.any { it.id.startsWith("user-") })
    }

    @Test
    fun overwriteSameDayFile_findsExactTodayMatchOnly() {
        val files = listOf(
            FolderFileEntry(id = "f1", name = "Abaya Bill Book 2026-12-08.json"),
            FolderFileEntry(id = "f2", name = "Abaya Bill Book 2026-12-09.json"),
            FolderFileEntry(id = "f3", name = "RandomFile.json"),
        )
        val match = BackupPolicy.findSameDayFile(files, "2026-12-09")
        assertNotNull(match)
        assertEquals("f2", match?.id)

        val missing = BackupPolicy.findSameDayFile(files, "2026-12-10")
        assertNull(missing)
    }

    @Test
    fun scheduleInitialDelayAndUniqueWorkName_areStableAndPositive() {
        // At 10:00 PM local time, delay to 11:30 PM should be 90 minutes
        val beforeTarget = millisAt(2026, 12, 9, 22, 0)
        val delayBefore = BackupPolicy.computeInitialDelayMillis(23, 30, beforeTarget, tz)
        assertEquals(90L * 60L * 1000L, delayBefore)
        assertEquals("tonight 11:30 PM", BackupPolicy.formatNextBackupLabel(23, 30, beforeTarget, tz))

        // At 11:45 PM local time, delay to next 11:30 PM should be 23h 45m
        val afterTarget = millisAt(2026, 12, 9, 23, 45)
        val delayAfter = BackupPolicy.computeInitialDelayMillis(23, 30, afterTarget, tz)
        assertEquals((23L * 60L + 45L) * 60L * 1000L, delayAfter)
        assertEquals("tomorrow 11:30 PM", BackupPolicy.formatNextBackupLabel(23, 30, afterTarget, tz))

        assertTrue(BackupPolicy.UNIQUE_PERIODIC_WORK_NAME.isNotBlank())
        assertEquals("11:30 PM", BackupPolicy.formatTime12Hour(23, 30))
        assertEquals("12:05 AM", BackupPolicy.formatTime12Hour(0, 5))
    }
}
