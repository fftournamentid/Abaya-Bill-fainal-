package com.example.data.local

import com.example.util.BackupPolicy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class NotificationGroup(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    EARLIER("Earlier"),
}

/**
 * Pure-Kotlin rules for building, deduplicating, grouping, formatting, and pruning in-app notifications.
 */
object NotificationPolicy {

    const val MAX_NOTIFICATIONS = 100
    const val RETENTION_DAYS = 30
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun retentionCutoffMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (nowMillis - RETENTION_DAYS * DAY_MS).coerceAtLeast(0L)

    fun formatBadgeText(unreadCount: Int): String? = when {
        unreadCount <= 0 -> null
        unreadCount == 1 -> ""
        unreadCount <= 9 -> unreadCount.toString()
        else -> "9+"
    }

    fun groupFor(
        createdAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): NotificationGroup {
        val days = BackupPolicy.calendarDaysSince(createdAtMillis, nowMillis, timeZone)
        return when (days) {
            0 -> NotificationGroup.TODAY
            1 -> NotificationGroup.YESTERDAY
            else -> NotificationGroup.EARLIER
        }
    }

    fun formatNotificationTime(
        createdAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        return when (groupFor(createdAtMillis, nowMillis, timeZone)) {
            NotificationGroup.TODAY -> "Today ${BackupPolicy.formatClockTime(createdAtMillis, timeZone)}"
            NotificationGroup.YESTERDAY -> "Yesterday"
            NotificationGroup.EARLIER -> {
                val sdf = SimpleDateFormat("dd MMM", Locale.US).apply { this.timeZone = timeZone }
                sdf.format(Date(createdAtMillis))
            }
        }
    }

    fun buildBackupCompleted(
        timestampMillis: Long,
        fileName: String,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): NotificationEntity {
        val dateIso = BackupPolicy.localDateIso(timestampMillis, timeZone)
        val rawName = fileName.trim().ifBlank { BackupPolicy.fileNameForDate(dateIso) }
        val displayName = BackupPolicy.displayFileNameWithoutExt(rawName)
        val clockTime = BackupPolicy.formatClockTime(timestampMillis, timeZone)
        return NotificationEntity(
            type = NotificationType.BACKUP_SUCCESS,
            severity = NotificationSeverity.SUCCESS,
            title = "Backup completed",
            message = "Backup completed. $displayName, $clockTime",
            createdAt = timestampMillis,
            read = false,
            targetRoute = NotificationTargetRoute.SETTINGS_BACKUP,
            dedupeKey = "backup_success:$dateIso",
        )
    }

    fun buildBackupFailed(
        timestampMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): NotificationEntity {
        val dateIso = BackupPolicy.localDateIso(timestampMillis, timeZone)
        return NotificationEntity(
            type = NotificationType.BACKUP_FAILED,
            severity = NotificationSeverity.ERROR,
            title = "Backup failed",
            message = "Backup failed. Open the app to fix it",
            createdAt = timestampMillis,
            read = false,
            targetRoute = NotificationTargetRoute.SETTINGS_BACKUP,
            dedupeKey = "backup_failed:$dateIso",
        )
    }

    fun buildNoRecentBackup(
        daysSinceBackup: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): NotificationEntity? {
        if (daysSinceBackup < 2) return null
        val dateIso = BackupPolicy.localDateIso(nowMillis, timeZone)
        return NotificationEntity(
            type = NotificationType.NO_RECENT_BACKUP,
            severity = NotificationSeverity.WARNING,
            title = "No recent backup",
            message = "No backup for $daysSinceBackup days",
            createdAt = nowMillis,
            read = false,
            targetRoute = NotificationTargetRoute.SETTINGS_BACKUP,
            dedupeKey = "no_recent_backup:$dateIso",
        )
    }

    fun buildCustomerReminder(
        summary: CustomerSummary,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): NotificationEntity {
        val dateIso = BackupPolicy.localDateIso(nowMillis, timeZone)
        return NotificationEntity(
            type = NotificationType.CUSTOMER_REMINDER,
            severity = NotificationSeverity.WARNING,
            title = "Payment reminder",
            message = "${summary.customer.name} • ${HisabCalculator.formatInr(summary.balance)} pending",
            createdAt = nowMillis,
            read = false,
            targetRoute = NotificationTargetRoute.customer(summary.customer.id),
            dedupeKey = "customer_reminder:${summary.customer.id}:$dateIso",
        )
    }

    fun buildStockWarning(
        row: DesignPerformanceRow,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): NotificationEntity {
        val dateIso = BackupPolicy.localDateIso(nowMillis, timeZone)
        return NotificationEntity(
            type = NotificationType.STOCK_WARNING,
            severity = NotificationSeverity.WARNING,
            title = "Stock warning",
            message = "Stock is negative for ${row.displayName}",
            createdAt = nowMillis,
            read = false,
            targetRoute = NotificationTargetRoute.MY_PERFORMANCE,
            dedupeKey = "stock_warning:${row.designKey}:$dateIso",
        )
    }
}
