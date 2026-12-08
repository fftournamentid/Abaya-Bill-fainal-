package com.example.util

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.example.data.prefs.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Native Android JobScheduler service that checks weekly whether a backup is overdue (>= 7 days)
 * and posts a local backup reminder notification.
 */
class WeeklyBackupJobService : JobService() {

    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        jobScope.launch {
            runCatching {
                val prefs = AppPreferences(applicationContext)
                val snapshot = prefs.getSnapshot()
                val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
                val overdue = snapshot.lastBackupMillis == 0L ||
                    (System.currentTimeMillis() - snapshot.lastBackupMillis) >= sevenDaysMs
                if (overdue) {
                    ReminderHelper.notifyLocal(
                        context = applicationContext,
                        title = "Abaya Bill — Weekly Backup Reminder",
                        body = "Back up your invoices and My Hisab ledger so you never lose your business data.",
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
