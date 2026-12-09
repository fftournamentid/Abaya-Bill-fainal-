package com.example.util

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.HisabCalculator
import com.example.data.prefs.AppPreferences
import com.example.data.repository.AppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Native Android JobScheduler service running weekly:
 * - If Google Drive is connected & "Auto backup weekly" is on, uploads an automatic JSON backup silently.
 * - Otherwise, if last backup is older than 7 days, shows a friendly local backup reminder notification.
 */
class WeeklyBackupJobService : JobService() {

    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        jobScope.launch {
            runCatching {
                val prefs = AppPreferences(applicationContext)
                val cfg = prefs.getSnapshot()
                val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
                val overdue = cfg.lastBackupMillis == 0L ||
                    (System.currentTimeMillis() - cfg.lastBackupMillis) >= sevenDaysMs

                if (cfg.drive.connected && cfg.drive.autoBackupWeekly && overdue) {
                    val repo = AppRepository(AppDatabase.getInstance(applicationContext), prefs)
                    val snapshot = FullBackupSnapshot(
                        business = cfg.business,
                        themeMode = cfg.themeMode,
                        accent = cfg.accent,
                        invoicePrefix = cfg.invoicePrefix,
                        nextInvoiceNo = cfg.nextInvoiceNo,
                        defaultDesignId = cfg.defaultDesignId,
                        defaultColorId = cfg.defaultColorId,
                        alertDaysThreshold = cfg.alertDaysThreshold,
                        upi = cfg.upi,
                        customCategories = cfg.customCategories,
                        customWorkerRoles = cfg.customWorkerRoles,
                        customers = repo.getAllCustomersOnce(),
                        customerLedgerEntries = repo.getAllCustomerLedgerEntriesOnce(),
                        invoices = repo.getAllInvoicesOnce(),
                        workers = repo.getAllWorkersOnce(),
                        workerWorkEntries = repo.getAllWorkerWorkEntriesOnce(),
                        workerPayments = repo.getAllWorkerPaymentsOnce(),
                        pieceRates = repo.getAllPieceRatesOnce(),
                    )
                    val json = BackupManager.toJson(snapshot)
                    val fileName = "abaya-bill-auto-${HisabCalculator.todayIso()}.json"
                    val uploaded = runCatching {
                        GoogleDriveBackupManager.uploadBackup(applicationContext, fileName, json)
                    }
                    if (uploaded.isSuccess) {
                        prefs.recordBackupSuccess(System.currentTimeMillis())
                        jobFinished(params, false)
                        return@launch
                    }
                }

                if (overdue) {
                    ReminderHelper.notifyLocal(
                        context = applicationContext,
                        title = "Abaya Bill — Weekly Backup Reminder",
                        body = "Back up your invoices, customers, and worker records so you never lose your data.",
                        id = 7007,
                    )
                }
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = false

    companion object {
        private const val JOB_ID = 7007
        private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val component = ComponentName(context, WeeklyBackupJobService::class.java)
            val info = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(SEVEN_DAYS_MS)
                .setPersisted(true)
                .build()
            runCatching { scheduler.schedule(info) }
        }
    }
}
