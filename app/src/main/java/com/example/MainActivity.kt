package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.data.prefs.AppPreferences
import com.example.ui.AbayaBillApp
import com.example.ui.MainViewModel
import com.example.util.DailyBackupScheduler
import com.example.util.ReminderHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderHelper.ensureChannel(this)

        // Ensure automatic nightly WorkManager task is scheduled once (KEEP — never duplicates)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val cfg = AppPreferences(applicationContext).getSnapshot()
                DailyBackupScheduler.ensureScheduledOnce(
                    context = applicationContext,
                    enabled = cfg.drive.autoNightlyEnabled && cfg.drive.folderUri.isNotBlank(),
                    hour = cfg.drive.backupHour,
                    minute = cfg.drive.backupMinute,
                )
            }
        }

        setContent {
            AbayaBillApp(viewModel = mainViewModel)
        }
    }
}
