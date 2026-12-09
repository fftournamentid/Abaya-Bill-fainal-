package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class BackupStatusColor { GREEN, ORANGE, RED }

data class FolderFileEntry(
    val id: String,
    val name: String,
    val lastModifiedMillis: Long = 0L,
    val sizeBytes: Long = 0L,
)

data class BackupStatusInfo(
    val color: BackupStatusColor,
    val chipText: String,
    val daysSinceBackup: Int,
    val showRedHomeBanner: Boolean,
    val redBannerText: String,
    val popupLastBackupText: String,
)

/**
 * Pure-Kotlin daily backup decision, file naming, retention, and scheduling logic.
 * 100% JVM unit-testable with zero Android runtime dependencies.
 */
object BackupPolicy {

    const val FILE_PREFIX = "Abaya Bill Book "
    const val FILE_SUFFIX = ".json"
    const val MAX_DAILY_FILES = 30
    const val DEFAULT_HOUR = 23
    const val DEFAULT_MINUTE = 30
    const val UNIQUE_PERIODIC_WORK_NAME = "abaya_bill_nightly_backup"
    const val UNIQUE_TEST_WORK_NAME = "abaya_bill_nightly_backup_test"

    private val APP_BACKUP_REGEX = Regex("^Abaya Bill Book (\\d{4}-\\d{2}-\\d{2})\\.json$")

    fun fileNameForDate(dateIso: String): String = "$FILE_PREFIX$dateIso$FILE_SUFFIX"

    fun displayFileNameWithoutExt(fileName: String): String = fileName.removeSuffix(FILE_SUFFIX)

    fun isAppBackupFile(fileName: String): Boolean = APP_BACKUP_REGEX.matches(fileName.trim())

    fun extractDateIso(fileName: String): String? =
        APP_BACKUP_REGEX.matchEntire(fileName.trim())?.groupValues?.getOrNull(1)

    /**
     * Finds an existing file for [targetDateIso] so we overwrite it in place instead of creating copies.
     */
    fun findSameDayFile(files: List<FolderFileEntry>, targetDateIso: String): FolderFileEntry? {
        val target = fileNameForDate(targetDateIso)
        return files.firstOrNull { it.name.equals(target, ignoreCase = true) }
    }

    /**
     * Returns ONLY older files created by this app matching "Abaya Bill Book YYYY-MM-DD.json"
     * that exceed [keepLatest] (default 30). Non-matching user files are never returned.
     */
    fun filesToDeleteForRetention(
        files: List<FolderFileEntry>,
        keepLatest: Int = MAX_DAILY_FILES,
    ): List<FolderFileEntry> {
        val appFiles = files
            .filter { isAppBackupFile(it.name) }
            .sortedWith(
                compareByDescending<FolderFileEntry> { extractDateIso(it.name).orEmpty() }
                    .thenByDescending { it.lastModifiedMillis }
            )
        if (appFiles.size <= keepLatest.coerceAtLeast(1)) return emptyList()
        return appFiles.drop(keepLatest.coerceAtLeast(1))
    }

    fun localDateIso(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    /**
     * Layer 2 rule: show the daily popup on app open whenever there is NO successful backup
     * yet for today's local date.
     */
    fun needsDailyPopupToday(
        lastBackupMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        if (lastBackupMillis <= 0L) return true
        return localDateIso(lastBackupMillis, timeZone) != localDateIso(nowMillis, timeZone)
    }

    /**
     * Number of local calendar days elapsed between [lastBackupMillis] and [nowMillis].
     * Returns -1 when never backed up.
     */
    fun calendarDaysSince(
        lastBackupMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        if (lastBackupMillis <= 0L) return -1
        val startCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = lastBackupMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffDays = ((endCal.timeInMillis - startCal.timeInMillis) / (24L * 60L * 60L * 1000L)).toInt()
        return diffDays.coerceAtLeast(0)
    }

    fun formatTime12Hour(hour: Int, minute: Int): String {
        val h24 = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val amPm = if (h24 >= 12) "PM" else "AM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
    }

    fun formatClockTime(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val sdf = SimpleDateFormat("h:mm a", Locale.US).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    fun formatFullDateTime(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    /**
     * Evaluates Home status chip, red 3+ day warning banner, and Daily Popup subtitle text.
     */
    fun evaluateBackupStatus(
        lastBackupMillis: Long,
        needsAttention: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): BackupStatusInfo {
        val days = calendarDaysSince(lastBackupMillis, nowMillis, timeZone)
        val timeStr = if (lastBackupMillis > 0L) formatClockTime(lastBackupMillis, timeZone) else ""

        val popupLastText = when {
            lastBackupMillis <= 0L -> "never"
            days == 0 -> "today $timeStr"
            days == 1 -> "yesterday $timeStr"
            else -> formatFullDateTime(lastBackupMillis, timeZone)
        }

        if (lastBackupMillis <= 0L) {
            return BackupStatusInfo(
                color = BackupStatusColor.RED,
                chipText = if (needsAttention) "Backup needs attention" else "No backup yet",
                daysSinceBackup = -1,
                showRedHomeBanner = false,
                redBannerText = "",
                popupLastBackupText = popupLastText,
            )
        }

        if (days == 0) {
            return BackupStatusInfo(
                color = BackupStatusColor.GREEN,
                chipText = "Backed up today $timeStr",
                daysSinceBackup = 0,
                showRedHomeBanner = false,
                redBannerText = "",
                popupLastBackupText = popupLastText,
            )
        }

        if (days >= 3) {
            return BackupStatusInfo(
                color = BackupStatusColor.RED,
                chipText = "No backup for $days days",
                daysSinceBackup = days,
                showRedHomeBanner = true,
                redBannerText = "No backup for $days days. Your data is at risk",
                popupLastBackupText = popupLastText,
            )
        }

        val chip = when {
            needsAttention -> "Backup needs attention"
            days == 1 -> "Last backup: yesterday"
            else -> "Last backup: $days days ago"
        }
        return BackupStatusInfo(
            color = if (needsAttention) BackupStatusColor.RED else BackupStatusColor.ORANGE,
            chipText = chip,
            daysSinceBackup = days,
            showRedHomeBanner = false,
            redBannerText = "",
            popupLastBackupText = popupLastText,
        )
    }

    /**
     * Delay in milliseconds from [nowMillis] until the next local occurrence of [hour]:[minute].
     */
    fun computeInitialDelayMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val target = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= nowMillis) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return (target.timeInMillis - nowMillis).coerceAtLeast(60_000L)
    }

    fun formatNextBackupLabel(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val target = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayWord = if (target.timeInMillis > nowCal.timeInMillis) "tonight" else "tomorrow"
        return "$dayWord ${formatTime12Hour(hour, minute)}"
    }
}
