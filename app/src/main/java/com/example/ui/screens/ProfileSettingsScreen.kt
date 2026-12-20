package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.local.HisabCalculator
import com.example.data.prefs.BusinessDetails
import com.example.pdf.InvoiceTemplateRegistry
import com.example.ui.MainViewModel
import com.example.ui.components.AbayaLogo
import com.example.ui.components.AppChoiceChip
import com.example.ui.components.AppFormDialog
import com.example.ui.components.AppPrimaryButton
import com.example.ui.components.AppTextField
import com.example.ui.components.FlatCard
import com.example.ui.theme.AppAccent
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalAppColors
import com.example.util.BackupPolicy
import com.example.util.DriveBackupFile
import com.example.util.ReminderHelper
import com.example.util.SafBackupFile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfileSettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val driveBusy by viewModel.driveBusy.collectAsStateWithLifecycle()
    val backupDoneTick by viewModel.backupDoneTick.collectAsStateWithLifecycle()
    val driveBackups by viewModel.driveBackups.collectAsStateWithLifecycle()
    val safBackups by viewModel.safBackups.collectAsStateWithLifecycle()
    val testBackupResult by viewModel.testBackupResult.collectAsStateWithLifecycle()

    // Edit toggles — nothing is directly editable until the user taps the pencil icon
    var editBusiness by remember { mutableStateOf(false) }
    var bizName by remember(settings.business.name, editBusiness) { mutableStateOf(settings.business.name) }
    var bizAddress by remember(settings.business.address, editBusiness) { mutableStateOf(settings.business.address) }
    var bizPhone by remember(settings.business.phone, editBusiness) { mutableStateOf(settings.business.phone) }

    var editBackup by remember { mutableStateOf(false) }
    var draftBackupHour by remember(settings.drive.backupHour, editBackup) { mutableIntStateOf(settings.drive.backupHour) }
    var draftBackupMinute by remember(settings.drive.backupMinute, editBackup) { mutableIntStateOf(settings.drive.backupMinute) }

    var editAppearance by remember { mutableStateOf(false) }
    var draftThemeMode by remember(settings.themeMode, editAppearance) { mutableStateOf(settings.themeMode) }
    var draftAccent by remember(settings.accent, editAppearance) { mutableStateOf(settings.accent) }

    var editInvoiceDefaults by remember { mutableStateOf(false) }
    var draftDesignId by remember(settings.defaultDesignId, editInvoiceDefaults) { mutableStateOf(settings.defaultDesignId) }
    var draftColorId by remember(settings.defaultColorId, editInvoiceDefaults) { mutableStateOf(settings.defaultColorId) }
    var draftPrefix by remember(settings.invoicePrefix, editInvoiceDefaults) { mutableStateOf(settings.invoicePrefix) }
    var isSharingApp by remember { mutableStateOf(false) }
    val shareScope = rememberCoroutineScope()

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {},
    )

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val openFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { treeUri ->
            if (treeUri != null) {
                ensureNotificationPermissionIfNeeded()
                viewModel.connectBackupFolder(treeUri)
            }
        },
    )

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            uri?.let {
                val fileName = BackupPolicy.fileNameForDate(BackupPolicy.localDateIso(System.currentTimeMillis()))
                viewModel.exportBackupToUri(it, fileName)
            }
        },
    )

    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.stageRestoreFromUri(it) } },
    )

    val c = LocalAppColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Header: Logo, Abaya Bill, Version
        item {
            FlatCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AbayaLogo(size = 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Abaya Bill",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.onSurface,
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mutedText,
                        )
                    }
                }
            }
        }

        // 2. Business Details (Read-only + Pencil Edit)
        item {
            FlatCard {
                SectionCardHeader(
                    title = "Business details",
                    isEditing = editBusiness,
                    onEditClick = { editBusiness = true },
                    editTestTag = "settings_edit_business",
                )
                Spacer(Modifier.height(10.dp))
                if (!editBusiness) {
                    ReadOnlyInfoRow("Business Name", settings.business.name.ifBlank { "Not set" })
                    ReadOnlyInfoRow("Address", settings.business.address.ifBlank { "Not set" })
                    ReadOnlyInfoRow("Phone", settings.business.phone.ifBlank { "Not set" })
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppTextField(
                            label = "Business Name",
                            value = bizName,
                            onValueChange = { bizName = it },
                            placeholder = "e.g. Noor Abaya Factory",
                            testTag = "settings_business_name_input",
                        )
                        AppTextField(
                            label = "Address",
                            value = bizAddress,
                            onValueChange = { bizAddress = it },
                            placeholder = "Factory / shop address",
                            singleLine = false,
                        )
                        AppTextField(
                            label = "Phone",
                            value = bizPhone,
                            onValueChange = { bizPhone = it },
                            placeholder = "Phone number",
                        )
                        EditActionRow(
                            onCancel = { editBusiness = false },
                            onSave = {
                                viewModel.updateBusiness(BusinessDetails(bizName, bizAddress, bizPhone))
                                editBusiness = false
                            },
                            saveTestTag = "settings_save_business",
                        )
                    }
                }
            }
        }

        // 3. Backup (SAF Drive Folder + Automatic Nightly Backup + Local Fallback — Read-only + Pencil Edit)
        item {
            val folderConnected = settings.drive.folderUri.isNotBlank()
            val folderLabel = settings.drive.folderDisplayName.ifBlank { "Google Drive folder" }
            val scheduledTimeLabel = BackupPolicy.formatTime12Hour(
                settings.drive.backupHour,
                settings.drive.backupMinute,
            )
            val nextBackupLabel = if (folderConnected && settings.drive.autoNightlyEnabled) {
                BackupPolicy.formatNextBackupLabel(
                    settings.drive.backupHour,
                    settings.drive.backupMinute,
                )
            } else {
                "Paused"
            }
            val lastBackupLabel = if (settings.lastBackupMillis > 0L) {
                val dt = BackupPolicy.formatFullDateTime(settings.lastBackupMillis)
                val filePart = settings.drive.lastBackupFileName.ifBlank { "" }
                if (filePart.isNotBlank()) "$dt\n$filePart" else dt
            } else {
                "Never"
            }

            FlatCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Backup",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.onSurface,
                        )
                        if (driveBusy) {
                            Spacer(Modifier.width(8.dp))
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = c.primary,
                            )
                        } else if (backupDoneTick) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Backed up",
                                tint = c.success,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (!editBackup) {
                        IconButton(
                            onClick = { editBackup = true },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("settings_edit_backup"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit Backup settings",
                                tint = c.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Needs attention pill if the last automatic or manual folder backup failed
                if (settings.drive.needsAttention) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = c.danger.copy(alpha = if (c.isDark) 0.18f else 0.10f),
                        border = BorderStroke(1.dp, c.danger.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_backup_needs_attention"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Needs attention",
                                tint = c.danger,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Needs attention",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = c.danger,
                                )
                                if (settings.drive.lastFailureMessage.isNotBlank()) {
                                    Text(
                                        text = settings.drive.lastFailureMessage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (!editBackup) {
                    // Read-only Drive folder status box
                    if (!folderConnected) {
                        Text(
                            text = "Connect a Google Drive folder once so Abaya Bill can back up your bills automatically every night.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mutedText,
                        )
                        Spacer(Modifier.height(10.dp))
                        AppPrimaryButton(
                            text = "Connect Drive folder",
                            enabled = !driveBusy,
                            leadingIcon = Icons.Rounded.Folder,
                            onClick = { openFolderLauncher.launch(null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_connect_drive_button"),
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = c.background,
                            border = BorderStroke(1.dp, c.outline),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = "Folder connected",
                                    tint = c.success,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folderLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Drive folder connected",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.mutedText,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Automatic nightly backup switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Automatic nightly backup",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.onSurface,
                            )
                            Text(
                                text = "Saves daily copy, keeps latest 30 days",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.mutedText,
                            )
                        }
                        Switch(
                            checked = settings.drive.autoNightlyEnabled && folderConnected,
                            onCheckedChange = { wantOn ->
                                if (wantOn && !folderConnected) {
                                    openFolderLauncher.launch(null)
                                } else {
                                    if (wantOn) ensureNotificationPermissionIfNeeded()
                                    viewModel.setAutoNightlyBackup(wantOn)
                                }
                            },
                            modifier = Modifier.testTag("settings_auto_nightly_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = c.onPrimary,
                                checkedTrackColor = c.primary,
                            ),
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    ReadOnlyInfoRow("Nightly backup time", scheduledTimeLabel)
                    ReadOnlyInfoRow("Next backup", nextBackupLabel)
                    ReadOnlyInfoRow("Last successful backup", lastBackupLabel)

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppPrimaryButton(
                            text = "Back up now",
                            enabled = !driveBusy,
                            leadingIcon = Icons.Rounded.CloudUpload,
                            onClick = {
                                if (folderConnected) {
                                    viewModel.backupNowToConnectedFolder()
                                } else {
                                    val fileName = BackupPolicy.fileNameForDate(
                                        BackupPolicy.localDateIso(System.currentTimeMillis())
                                    )
                                    saveFileLauncher.launch(fileName)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_drive_backup_now"),
                        )
                        OutlinedButton(
                            onClick = {
                                if (folderConnected) {
                                    viewModel.fetchSafFolderBackups()
                                } else {
                                    restoreFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                }
                            },
                            enabled = !driveBusy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, c.outline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_drive_restore"),
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp), tint = c.onSurface)
                            Spacer(Modifier.width(6.dp))
                            Text("Restore", color = c.onSurface)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            ensureNotificationPermissionIfNeeded()
                            viewModel.testAutomaticBackupNow()
                        },
                        enabled = !driveBusy,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_test_auto_backup_button"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Test automatic backup now",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.onSurface,
                        )
                    }
                    if (!testBackupResult.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = testBackupResult.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (testBackupResult.orEmpty().startsWith("Passed")) c.success else c.danger,
                            modifier = Modifier.testTag("settings_test_backup_result"),
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = c.outline)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Manual file backup & restore",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.mutedText,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val fileName = BackupPolicy.fileNameForDate(
                                    BackupPolicy.localDateIso(System.currentTimeMillis())
                                )
                                saveFileLauncher.launch(fileName)
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, c.outline),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_save_file_button"),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.onSurface)
                            Spacer(Modifier.width(4.dp))
                            Text("Save file", style = MaterialTheme.typography.labelMedium, color = c.onSurface, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { viewModel.shareBackupFileFallback(context) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, c.outline),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_share_file_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.onSurface)
                            Spacer(Modifier.width(4.dp))
                            Text("Share", style = MaterialTheme.typography.labelMedium, color = c.onSurface, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { restoreFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, c.outline),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_restore_file_button"),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.onSurface)
                            Spacer(Modifier.width(4.dp))
                            Text("Restore file", style = MaterialTheme.typography.labelMedium, color = c.onSurface, maxLines = 1)
                        }
                    }
                } else {
                    // Pencil Edit Mode: Change Drive folder & pick nightly backup time
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Connected Drive folder",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.mutedText,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { openFolderLauncher.launch(null) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, c.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_change_folder_button"),
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp), tint = c.primary)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (folderConnected) "Change folder" else "Connect Drive folder",
                                    color = c.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (folderConnected) {
                                TextButton(
                                    onClick = { viewModel.disconnectBackupFolder() },
                                    modifier = Modifier.testTag("settings_disconnect_folder_button"),
                                ) {
                                    Text("Disconnect", color = c.danger)
                                }
                            }
                        }

                        Text(
                            text = "Nightly backup time",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.mutedText,
                        )
                        Surface(
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, pickedHour, pickedMinute ->
                                        draftBackupHour = pickedHour
                                        draftBackupMinute = pickedMinute
                                    },
                                    draftBackupHour,
                                    draftBackupMinute,
                                    false,
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = c.background,
                            border = BorderStroke(1.dp, c.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_pick_backup_time"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = "Backup time",
                                        tint = c.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = BackupPolicy.formatTime12Hour(draftBackupHour, draftBackupMinute),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.onBackground,
                                    )
                                }
                                Text(
                                    text = "Change",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.primary,
                                )
                            }
                        }

                        EditActionRow(
                            onCancel = { editBackup = false },
                            onSave = {
                                viewModel.updateBackupTime(draftBackupHour, draftBackupMinute)
                                editBackup = false
                            },
                            saveTestTag = "settings_save_backup",
                        )
                    }
                }
            }
        }

        // 3b. Battery reliability helper card for nightly backup
        item {
            FlatCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        tint = c.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Make the nightly backup reliable",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.onSurface,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Some phones pause apps at night to save battery. Allow Abaya Bill to run unrestricted in the background so your nightly backup runs on time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mutedText,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { openBatteryOptimizationSettings(context) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, c.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_battery_optimization_button"),
                ) {
                    Text(
                        text = "Open battery settings",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = c.primary,
                    )
                }
            }
        }

        // 4. Appearance (System/Light/Dark + 6 Accents, Read-only + Pencil Edit)
        item {
            FlatCard {
                SectionCardHeader(
                    title = "Appearance",
                    isEditing = editAppearance,
                    onEditClick = { editAppearance = true },
                    editTestTag = "settings_edit_appearance",
                )
                Spacer(Modifier.height(10.dp))
                if (!editAppearance) {
                    ReadOnlyInfoRow("Theme Mode", settings.themeMode.label)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Accent Color", style = MaterialTheme.typography.bodySmall, color = c.mutedText)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(c.primary)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = settings.accent.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = c.onSurface,
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Mode", style = MaterialTheme.typography.labelMedium, color = c.mutedText)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                AppChoiceChip(
                                    label = mode.label,
                                    selected = draftThemeMode == mode,
                                    onClick = { draftThemeMode = mode },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        Text("Accent", style = MaterialTheme.typography.labelMedium, color = c.mutedText)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AppAccent.entries.forEach { accent ->
                                val swatch = if (c.isDark) accent.darkPrimary else accent.lightPrimary
                                val selected = draftAccent == accent
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { draftAccent = accent }
                                        .padding(6.dp)
                                        .testTag("settings_accent_${accent.name.lowercase()}"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(swatch),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = if (swatch == Color.White) Color.Black else Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = accent.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                        color = if (selected) c.primary else c.onSurface,
                                    )
                                }
                            }
                        }

                        EditActionRow(
                            onCancel = { editAppearance = false },
                            onSave = {
                                viewModel.updateAppearance(draftThemeMode, draftAccent)
                                editAppearance = false
                            },
                            saveTestTag = "settings_save_appearance",
                        )
                    }
                }
            }
        }

        // 5. Invoice Defaults (Design, Color, Prefix — Read-only + Pencil Edit)
        item {
            FlatCard {
                SectionCardHeader(
                    title = "Invoice defaults",
                    isEditing = editInvoiceDefaults,
                    onEditClick = { editInvoiceDefaults = true },
                    editTestTag = "settings_edit_invoice_defaults",
                )
                Spacer(Modifier.height(10.dp))
                if (!editInvoiceDefaults) {
                    ReadOnlyInfoRow("Default Design", InvoiceTemplateRegistry.designFor(settings.defaultDesignId).name)
                    ReadOnlyInfoRow("Default Color", InvoiceTemplateRegistry.paletteFor(settings.defaultColorId).name)
                    ReadOnlyInfoRow(
                        "Invoice Number Prefix",
                        settings.invoicePrefix.ifBlank { "None (e.g. ${HisabCalculator.formatInvoiceNumber("", settings.nextInvoiceNo)})" },
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Default Design", style = MaterialTheme.typography.labelMedium, color = c.mutedText)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InvoiceTemplateRegistry.designs.forEach { d ->
                                AppChoiceChip(
                                    label = d.name,
                                    selected = draftDesignId == d.id,
                                    onClick = { draftDesignId = d.id },
                                )
                            }
                        }

                        Text("Default Color", style = MaterialTheme.typography.labelMedium, color = c.mutedText)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InvoiceTemplateRegistry.presets.forEach { pal ->
                                AppChoiceChip(
                                    label = pal.name,
                                    selected = draftColorId == pal.id,
                                    onClick = { draftColorId = pal.id },
                                )
                            }
                        }

                        AppTextField(
                            label = "Invoice Number Prefix",
                            value = draftPrefix,
                            onValueChange = { draftPrefix = it.take(12) },
                            placeholder = "Optional, e.g. AB- or INV-",
                            testTag = "settings_invoice_prefix_input",
                        )

                        EditActionRow(
                            onCancel = { editInvoiceDefaults = false },
                            onSave = {
                                viewModel.updateInvoiceDefaults(draftDesignId, draftColorId, draftPrefix)
                                editInvoiceDefaults = false
                            },
                            saveTestTag = "settings_save_invoice_defaults",
                        )
                    }
                }
            }
        }

        // 6. Share App Card
        item {
            val shareTitle = stringResource(R.string.settings_share_app_title)
            val shareDesc = stringResource(R.string.settings_share_app_desc)
            val shareButtonLabel = stringResource(R.string.settings_share_app_button)
            val sharePreparingLabel = stringResource(R.string.settings_share_app_preparing)
            val shareChooserTitle = stringResource(R.string.settings_share_app_chooser_title)
            val shareMessage = stringResource(R.string.settings_share_app_message)
            val shareError = stringResource(R.string.settings_share_app_error)

            FlatCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = shareTitle,
                        tint = c.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = shareTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.onSurface,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = shareDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mutedText,
                )
                Spacer(Modifier.height(10.dp))
                AppPrimaryButton(
                    text = if (isSharingApp) sharePreparingLabel else shareButtonLabel,
                    enabled = !isSharingApp,
                    leadingIcon = Icons.Rounded.Share,
                    onClick = {
                        isSharingApp = true
                        shareScope.launch {
                            val ok = shareInstalledApp(
                                context = context,
                                chooserTitle = shareChooserTitle,
                                shareMessage = shareMessage,
                            )
                            isSharingApp = false
                            if (!ok) {
                                Toast.makeText(context, shareError, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_share_app_button"),
                )
            }
        }

        // 7. About Card
        item {
            FlatCard {
                Text(
                    text = "About",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                ReadOnlyInfoRow("Developer", "Munwwar Alam")
                Spacer(Modifier.height(4.dp))
                Surface(
                    onClick = { ReminderHelper.openEmail(context, "munwwaralam46@gmail.com", "Abaya Bill Feedback") },
                    shape = RoundedCornerShape(10.dp),
                    color = c.background,
                    border = BorderStroke(1.dp, c.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Email, contentDescription = "Email developer", tint = c.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "munwwaralam46@gmail.com",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = c.primary,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Abaya Bill is an offline-first billing, customer credit ledger, and worker piece-work app built for wholesale abaya factories.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mutedText,
                )
            }
        }
    }

    // Connected SAF Drive Folder Backup Picker Dialog
    safBackups?.let { list ->
        SafBackupsPickerDialog(
            files = list,
            onPick = { file ->
                viewModel.dismissSafBackupsPicker()
                viewModel.stageRestoreFromUri(file.documentUri)
            },
            onDismiss = { viewModel.dismissSafBackupsPicker() },
        )
    }

    // Google Drive Backup Picker Dialog (date + size)
    driveBackups?.let { list ->
        DriveBackupsPickerDialog(
            files = list,
            onPick = { file -> viewModel.stageRestoreFromDriveFile(context, file) },
            onDismiss = { viewModel.dismissDriveBackupsPicker() },
        )
    }
}

@Composable
private fun SectionCardHeader(
    title: String,
    isEditing: Boolean,
    onEditClick: () -> Unit,
    editTestTag: String,
) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = c.onSurface,
        )
        if (!isEditing) {
            IconButton(
                onClick = onEditClick,
                modifier = Modifier
                    .size(40.dp)
                    .testTag(editTestTag),
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit $title", tint = c.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ReadOnlyInfoRow(label: String, value: String) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = c.mutedText,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = c.onSurface,
            modifier = Modifier.weight(0.58f),
        )
    }
}

@Composable
private fun EditActionRow(
    onCancel: () -> Unit,
    onSave: () -> Unit,
    saveTestTag: String,
) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onCancel) {
            Text("Cancel", color = c.mutedText)
        }
        Spacer(Modifier.width(8.dp))
        AppPrimaryButton(
            text = "Save",
            onClick = onSave,
            modifier = Modifier.testTag(saveTestTag),
        )
    }
}

@Composable
private fun DriveBackupsPickerDialog(
    files: List<DriveBackupFile>,
    onPick: (DriveBackupFile) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    AppFormDialog(
        title = "Choose Google Drive Backup",
        confirmText = "Close",
        onConfirm = onDismiss,
        onDismiss = onDismiss,
    ) {
        Text(
            text = "Tap a backup from your 'Abaya Bill Backups' folder to review and restore it.",
            style = MaterialTheme.typography.bodySmall,
            color = c.mutedText,
        )
        files.forEach { file ->
            Surface(
                onClick = { onPick(file) },
                shape = RoundedCornerShape(12.dp),
                color = c.background,
                border = BorderStroke(1.dp, c.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = c.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${formatDriveTime(file.modifiedTime)} • ${formatFileSize(file.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.mutedText,
                        )
                    }
                }
            }
        }
    }
}

private fun formatDriveTime(iso: String): String {
    if (iso.isBlank()) return "Saved backup"
    return runCatching {
        val clean = iso.substringBefore(".").replace("T", " ")
        val parsed = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(clean)
        if (parsed != null) SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(parsed) else iso
    }.getOrDefault(iso.take(16))
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "JSON"
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}

@Composable
private fun SafBackupsPickerDialog(
    files: List<SafBackupFile>,
    onPick: (SafBackupFile) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    AppFormDialog(
        title = "Choose Backup to Restore",
        confirmText = "Close",
        onConfirm = onDismiss,
        onDismiss = onDismiss,
    ) {
        Text(
            text = "Tap a backup file from your connected folder to review and restore it.",
            style = MaterialTheme.typography.bodySmall,
            color = c.mutedText,
        )
        files.forEach { file ->
            Surface(
                onClick = { onPick(file) },
                shape = RoundedCornerShape(12.dp),
                color = c.background,
                border = BorderStroke(1.dp, c.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = c.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val modifiedLabel = if (file.lastModifiedMillis > 0L) {
                            BackupPolicy.formatFullDateTime(file.lastModifiedMillis)
                        } else {
                            "Saved backup"
                        }
                        Text(
                            text = "$modifiedLabel • ${formatFileSize(file.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.mutedText,
                        )
                    }
                }
            }
        }
    }
}

private fun openBatteryOptimizationSettings(context: Context) {
    val primary = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val opened = runCatching { context.startActivity(primary); true }.getOrDefault(false)
    if (!opened) {
        val fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}

private suspend fun shareInstalledApp(
    context: Context,
    chooserTitle: String,
    shareMessage: String,
): Boolean {
    val apkFile = withContext(Dispatchers.IO) {
        runCatching {
            val sourcePath = context.applicationInfo.sourceDir ?: return@runCatching null
            val sourceFile = File(sourcePath)
            if (!sourceFile.exists() || !sourceFile.canRead()) return@runCatching null
            val shareDir = File(context.cacheDir, "shared_app").apply { mkdirs() }
            val safeVersion = BuildConfig.VERSION_NAME.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val targetFile = File(shareDir, "Abaya-Bill-v$safeVersion.apk")
            // Reuse cached copy if it already matches current APK size and timestamp
            if (!targetFile.exists() || targetFile.length() != sourceFile.length()) {
                sourceFile.copyTo(targetFile, overwrite = true)
            }
            targetFile
        }.getOrNull()
    }

    val sendIntent = if (apkFile != null && apkFile.exists()) {
        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        }.getOrNull()
        if (uri != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
                putExtra(Intent.EXTRA_TEXT, shareMessage)
                clipData = ClipData.newRawUri(chooserTitle, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            textShareIntent(chooserTitle, shareMessage)
        }
    } else {
        textShareIntent(chooserTitle, shareMessage)
    }

    return runCatching {
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)
}

private fun textShareIntent(subject: String, text: String): Intent =
    Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
