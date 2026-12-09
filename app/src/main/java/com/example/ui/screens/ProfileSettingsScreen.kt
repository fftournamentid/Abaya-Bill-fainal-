package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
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
import com.example.util.DriveBackupFile
import com.example.util.ReminderHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileSettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val driveBusy by viewModel.driveBusy.collectAsStateWithLifecycle()
    val driveBackups by viewModel.driveBackups.collectAsStateWithLifecycle()

    // Edit toggles — nothing is directly editable until the user taps the pencil icon
    var editBusiness by remember { mutableStateOf(false) }
    var bizName by remember(settings.business.name, editBusiness) { mutableStateOf(settings.business.name) }
    var bizAddress by remember(settings.business.address, editBusiness) { mutableStateOf(settings.business.address) }
    var bizPhone by remember(settings.business.phone, editBusiness) { mutableStateOf(settings.business.phone) }

    var editAppearance by remember { mutableStateOf(false) }
    var draftThemeMode by remember(settings.themeMode, editAppearance) { mutableStateOf(settings.themeMode) }
    var draftAccent by remember(settings.accent, editAppearance) { mutableStateOf(settings.accent) }

    var editInvoiceDefaults by remember { mutableStateOf(false) }
    var draftDesignId by remember(settings.defaultDesignId, editInvoiceDefaults) { mutableStateOf(settings.defaultDesignId) }
    var draftColorId by remember(settings.defaultColorId, editInvoiceDefaults) { mutableStateOf(settings.defaultColorId) }
    var draftPrefix by remember(settings.invoicePrefix, editInvoiceDefaults) { mutableStateOf(settings.invoicePrefix) }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        viewModel.handleDriveConsentResult(context, result.resultCode, result.data)
    }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let { viewModel.exportBackupToUri(it) } },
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

        // 3. Backup (One-tap Google Drive + Weekly auto backup + Local File Fallback)
        item {
            FlatCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Backup & Restore",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.onSurface,
                    )
                    if (driveBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = c.primary,
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                val lastBackupLabel = if (settings.lastBackupMillis > 0L) {
                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(settings.lastBackupMillis))
                } else {
                    "Never backed up"
                }

                if (!settings.drive.connected) {
                    Text(
                        text = "Back up your customers, invoices, and workers safely to your own Google Drive.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mutedText,
                    )
                    Spacer(Modifier.height(6.dp))
                    ReadOnlyInfoRow("Last backup", lastBackupLabel)
                    Spacer(Modifier.height(10.dp))
                    AppPrimaryButton(
                        text = "Connect Google Drive",
                        enabled = !driveBusy,
                        leadingIcon = Icons.Rounded.CloudUpload,
                        onClick = {
                            val act = context.findActivity()
                            if (act != null) {
                                viewModel.connectGoogleDrive(act) { sender ->
                                    driveConsentLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                }
                            }
                        },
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
                                contentDescription = "Connected",
                                tint = c.success,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = settings.drive.email.ifBlank { "Google Drive Connected" },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Last backup: $lastBackupLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.mutedText,
                                )
                            }
                            TextButton(onClick = { viewModel.disconnectGoogleDrive() }) {
                                Text("Disconnect", color = c.danger, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppPrimaryButton(
                            text = "Back up now",
                            enabled = !driveBusy,
                            leadingIcon = Icons.Rounded.CloudUpload,
                            onClick = { viewModel.backupNowToDrive(context) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_drive_backup_now"),
                        )
                        OutlinedButton(
                            onClick = { viewModel.fetchDriveBackups(context) },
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
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto backup weekly",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.onSurface,
                        )
                        Text(
                            text = "Uploads to Drive or reminds you every 7 days",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.mutedText,
                        )
                    }
                    Switch(
                        checked = settings.drive.autoBackupWeekly,
                        onCheckedChange = { viewModel.setAutoBackupWeekly(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = c.onPrimary,
                            checkedTrackColor = c.primary,
                        ),
                    )
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = c.outline)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Local file backup (offline fallback)",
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
                            saveFileLauncher.launch("abaya-bill-backup-${HisabCalculator.todayIso()}.json")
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
                        Text("Restore", style = MaterialTheme.typography.labelMedium, color = c.onSurface, maxLines = 1)
                    }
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

        // 6. About Card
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
