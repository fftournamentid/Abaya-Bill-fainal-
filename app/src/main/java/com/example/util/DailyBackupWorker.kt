package com.example.util

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.local.AppDatabase
import com.example.data.local.NotificationPolicy
import com.example.data.prefs.AppPreferences
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Layer 1 Automatic Nightly Backup Worker.
 * Runs via WorkManager every 24h (with flex window, CONNECTED constraint, and exponential backoff),
 * writing "Abaya Bill Book YYYY-MM-DD.json" to the persisted Drive folder.
 * Never crashes; posts a notification and marks "Needs attention" if the folder or write fails.
 */
class DailyBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        val cfg = runCatching { prefs.getSnapshot() }.getOrNull() ?: return Result.retry()
        val isManualTest = inputData.getBoolean(KEY_IS_TEST, false)

        if (!isManualTest && !cfg.drive.autoNightlyEnabled) {
            return Result.success()
        }

        val now = System.currentTimeMillis()
        val todayIso = BackupPolicy.localDateIso(now)
        val targetFileName = BackupPolicy.fileNameForDate(todayIso)

        val folderUri = cfg.drive.folderUri.trim()
        if (folderUri.isBlank()) {
            val msg = "Drive folder not connected."
            markFailedAndNotify(prefs, msg)
            return Result.failure(workDataOf(KEY_ERROR to msg))
        }

        return try {
            val json = BackupManager.buildFullSnapshotJson(applicationContext)
            val written = SafDriveFolderManager.writeDailyBackup(
                context = applicationContext,
                treeUriStr = folderUri,
                dateIso = todayIso,
                jsonText = json,
            )
            val completedAt = System.currentTimeMillis()
            prefs.recordBackupSuccess(timestampMillis = completedAt, fileName = written.fileName)
            runCatching {
                val dao = AppDatabase.getInstance(applicationContext).notificationDao()
                dao.insertIfAbsentAndPrune(
                    item = NotificationPolicy.buildBackupCompleted(completedAt, written.fileName),
                    cutoffMillis = NotificationPolicy.retentionCutoffMillis(completedAt),
                    maxCount = NotificationPolicy.MAX_NOTIFICATIONS,
                    updateTextIfExists = true,
                )
            }
            Result.success(
                workDataOf(
                    KEY_FILE_NAME to written.fileName,
                    KEY_OVERWRITTEN to written.overwritten,
                )
            )
        } catch (e: Exception) {
            val reason = e.localizedMessage ?: "Write failed"
            markFailedAndNotify(prefs, reason)
            if (!isManualTest && runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure(workDataOf(KEY_ERROR to reason))
            }
        }
    }

    private suspend fun markFailedAndNotify(prefs: AppPreferences, reason: String) {
        val now = System.currentTimeMillis()
        runCatching { prefs.recordBackupFailure(reason) }
        runCatching {
            val dao = AppDatabase.getInstance(applicationContext).notificationDao()
            dao.insertIfAbsentAndPrune(
                item = NotificationPolicy.buildBackupFailed(now),
                cutoffMillis = NotificationPolicy.retentionCutoffMillis(now),
                maxCount = NotificationPolicy.MAX_NOTIFICATIONS,
                updateTextIfExists = false,
            )
        }
        ReminderHelper.notifyLocal(
            context = applicationContext,
            title = "Abaya Bill",
            body = "Backup failed. Open the app to fix it",
            id = FAILURE_NOTIFICATION_ID,
        )
    }

    companion object {
        const val KEY_IS_TEST = "is_test"
        const val KEY_FILE_NAME = "file_name"
        const val KEY_OVERWRITTEN = "overwritten"
        const val KEY_ERROR = "error"
        private const val FAILURE_NOTIFICATION_ID = 7101
    }
}

object DailyBackupScheduler {

    /**
     * Schedules the nightly periodic WorkManager job once (ExistingPeriodicWorkPolicy.KEEP)
     * so restarting the app never duplicates work or resets the schedule.
     */
    fun ensureScheduledOnce(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(BackupPolicy.UNIQUE_PERIODIC_WORK_NAME)
            return
        }
        val req = buildPeriodicRequest(hour, minute)
        wm.enqueueUniquePeriodicWork(
            BackupPolicy.UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            req,
        )
    }

    /**
     * Updates the nightly schedule immediately when the user enables it or changes the time.
     */
    fun rescheduleNow(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(BackupPolicy.UNIQUE_PERIODIC_WORK_NAME)
            return
        }
        val req = buildPeriodicRequest(hour, minute)
        wm.enqueueUniquePeriodicWork(
            BackupPolicy.UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            req,
        )
    }

    /**
     * Runs the exact same DailyBackupWorker immediately for "Test automatic backup now".
     */
    fun enqueueImmediateTest(context: Context): UUID {
        val req = OneTimeWorkRequestBuilder<DailyBackupWorker>()
            .setInputData(workDataOf(DailyBackupWorker.KEY_IS_TEST to true))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            BackupPolicy.UNIQUE_TEST_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            req,
        )
        return req.id
    }

    private fun buildPeriodicRequest(hour: Int, minute: Int) =
        PeriodicWorkRequestBuilder<DailyBackupWorker>(
            repeatInterval = 24L,
            repeatIntervalTimeUnit = TimeUnit.HOURS,
            flexTimeInterval = 1L,
            flexTimeIntervalUnit = TimeUnit.HOURS,
        )
            .setInitialDelay(BackupPolicy.computeInitialDelayMillis(hour, minute), TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.MINUTES)
            .build()
}
