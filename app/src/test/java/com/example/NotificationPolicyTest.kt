package com.example

import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerSummary
import com.example.data.local.DesignPerformanceRow
import com.example.data.local.NotificationGroup
import com.example.data.local.NotificationPolicy
import com.example.data.local.NotificationSeverity
import com.example.data.local.NotificationTargetRoute
import com.example.data.local.NotificationType
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationPolicyTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun utcMillis(year: Int, month1Based: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(utc).apply {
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
    fun formatBadgeText_handlesZeroSingleCountAndNinePlus() {
        assertNull(NotificationPolicy.formatBadgeText(0))
        assertNull(NotificationPolicy.formatBadgeText(-1))
        assertEquals("", NotificationPolicy.formatBadgeText(1))
        assertEquals("2", NotificationPolicy.formatBadgeText(2))
        assertEquals("9", NotificationPolicy.formatBadgeText(9))
        assertEquals("9+", NotificationPolicy.formatBadgeText(10))
        assertEquals("9+", NotificationPolicy.formatBadgeText(42))
    }

    @Test
    fun groupForAndTimeLabel_classifyTodayYesterdayAndEarlier() {
        val now = utcMillis(2026, 12, 9, 23, 45)
        val todayAt2330 = utcMillis(2026, 12, 9, 23, 30)
        val yesterday = utcMillis(2026, 12, 8, 10, 15)
        val earlier = utcMillis(2026, 12, 5, 9, 0)

        assertEquals(NotificationGroup.TODAY, NotificationPolicy.groupFor(todayAt2330, now, utc))
        assertEquals("Today 11:30 PM", NotificationPolicy.formatNotificationTime(todayAt2330, now, utc))

        assertEquals(NotificationGroup.YESTERDAY, NotificationPolicy.groupFor(yesterday, now, utc))
        assertEquals("Yesterday", NotificationPolicy.formatNotificationTime(yesterday, now, utc))

        assertEquals(NotificationGroup.EARLIER, NotificationPolicy.groupFor(earlier, now, utc))
        assertEquals("05 Dec", NotificationPolicy.formatNotificationTime(earlier, now, utc))
    }

    @Test
    fun builders_produceExpectedCopyRoutesAndDailyDedupeKeys() {
        val ts = utcMillis(2026, 12, 9, 23, 30)

        val backupOk = NotificationPolicy.buildBackupCompleted(ts, "Abaya Bill Book 2026-12-09.json", utc)
        assertEquals(NotificationType.BACKUP_SUCCESS, backupOk.type)
        assertEquals(NotificationSeverity.SUCCESS, backupOk.severity)
        assertEquals("Backup completed. Abaya Bill Book 2026-12-09, 11:30 PM", backupOk.message)
        assertEquals(NotificationTargetRoute.SETTINGS_BACKUP, backupOk.targetRoute)
        assertEquals("backup_success:2026-12-09", backupOk.dedupeKey)
        assertFalse(backupOk.read)

        val backupFail = NotificationPolicy.buildBackupFailed(ts, utc)
        assertEquals(NotificationType.BACKUP_FAILED, backupFail.type)
        assertEquals(NotificationSeverity.ERROR, backupFail.severity)
        assertEquals("Backup failed. Open the app to fix it", backupFail.message)
        assertEquals(NotificationTargetRoute.SETTINGS_BACKUP, backupFail.targetRoute)
        assertEquals("backup_failed:2026-12-09", backupFail.dedupeKey)

        assertNull(NotificationPolicy.buildNoRecentBackup(1, ts, utc))
        val noRecent = NotificationPolicy.buildNoRecentBackup(3, ts, utc)!!
        assertEquals(NotificationType.NO_RECENT_BACKUP, noRecent.type)
        assertEquals(NotificationSeverity.WARNING, noRecent.severity)
        assertEquals("No backup for 3 days", noRecent.message)
        assertEquals("no_recent_backup:2026-12-09", noRecent.dedupeKey)

        val customerSummary = CustomerSummary(
            customer = CustomerEntity(id = 42L, name = "Zoya Boutique"),
            balance = 4500.0,
            totalInvoiced = 4500.0,
            totalGave = 0.0,
            totalGot = 0.0,
            eventCount = 1,
            lastActivityMillis = ts,
            recentNote = "",
            hasTodayActivity = false,
        )
        val reminder = NotificationPolicy.buildCustomerReminder(customerSummary, ts, utc)
        assertEquals(NotificationType.CUSTOMER_REMINDER, reminder.type)
        assertEquals(NotificationSeverity.WARNING, reminder.severity)
        assertEquals("customer:42", reminder.targetRoute)
        assertEquals(42L, NotificationTargetRoute.parseCustomerId(reminder.targetRoute))
        assertEquals("customer_reminder:42:2026-12-09", reminder.dedupeKey)

        val row = DesignPerformanceRow(
            designKey = "dubaiabaya",
            displayName = "Dubai Abaya",
            cut = 10.0,
            made = 5.0,
            sold = 8.0,
            inStock = -3.0,
        )
        val stockWarn = NotificationPolicy.buildStockWarning(row, ts, utc)
        assertEquals(NotificationType.STOCK_WARNING, stockWarn.type)
        assertEquals(NotificationSeverity.WARNING, stockWarn.severity)
        assertEquals("Stock is negative for Dubai Abaya", stockWarn.message)
        assertEquals(NotificationTargetRoute.MY_PERFORMANCE, stockWarn.targetRoute)
        assertEquals("stock_warning:dubaiabaya:2026-12-09", stockWarn.dedupeKey)
    }
}
