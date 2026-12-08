package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.AbayaBillApp
import com.example.ui.MainViewModel
import com.example.util.ReminderHelper
import com.example.util.WeeklyBackupJobService

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderHelper.ensureChannel(this)
        WeeklyBackupJobService.schedule(this)

        setContent {
            AbayaBillApp(viewModel = mainViewModel)
        }
    }
}
