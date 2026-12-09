package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.prefs.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Re-schedules the automatic nightly WorkManager backup after phone reboot or app update.
 */
class BackupRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val cfg = AppPreferences(context.applicationContext).getSnapshot()
                DailyBackupScheduler.ensureScheduledOnce(
                    context = context.applicationContext,
                    enabled = cfg.drive.autoNightlyEnabled && cfg.drive.folderUri.isNotBlank(),
                    hour = cfg.drive.backupHour,
                    minute = cfg.drive.backupMinute,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
