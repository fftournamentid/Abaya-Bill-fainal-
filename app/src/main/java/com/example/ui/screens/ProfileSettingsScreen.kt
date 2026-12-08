package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.local.HisabCalculator
import com.example.data.prefs.BusinessDetails
import com.example.data.prefs.DriveBackupConfig
import com.example.ui.MainViewModel
import com.example.ui.components.AbayaLogo
import com.example.ui.components.FieldLabel
import com.example.ui.components.FlatCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalAppColors
import com.example.util.ReminderHelper

@Composable
fun ProfileSettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val c = LocalAppColors.current

    // Per-card edit toggles (read-only by default!)
    var editingBusiness by remember { mutableStateOf(false) }
    var editingDrive by remember { mutableStateOf(false) }
    var editingAppearance by remember { mutableStateOf(false) }

    // Draft states initialized when entering edit mode
    var draftBizName by remember { mutableStateOf("") }
    var draftBizAddr by remember { mutableStateOf("") }
    var draftBizPhone by remember { mutableStateOf("") }

    var draftClientId by remember { mutableStateOf("") }
    var draftDriveEmail by remember { mutableStateOf("") }
    var draftDriveConnected by remember { mutableStateOf(false) }

    var draftMode by remember { mutableStateOf(settings.themeMode) }
    var draftPreset by remember { mutableStateOf(settings.themePreset) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            // Cancelling the file picker returns null -> never marks backup done
            uri?.let { viewModel.exportBackupToUri(it) }
        },
    )

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let { viewModel.stageRestoreFromUri(it) }
        },
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Top navigation bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = c.onBackground,
                    )
                }
                Text(
                    text = "Profile & Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.onBackground,
                )
            }
        }

        // App Header: Abaya Bill logo + name + version
        item {
            FlatCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AbayaLogo(size = 58.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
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

        // 1. Business Details Card (Read-only by default, ✏️ toggles edit)
        item {
            FlatCard(modifier = Modifier.testTag("settings_business_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Business details",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurface,
                    )
                    if (!editingBusiness) {
                        IconButton(
                            onClick = {
                                draftBizName = settings.business.name
                                draftBizAddr = settings.business.address
                                draftBizPhone = settings.business.phone
                                editingBusiness = true
                            },
                            modifier = Modifier.testTag("settings_edit_business_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit business details", tint = c.primary)
                        }
                    }
                }

                if (!editingBusiness) {
                    ReadOnlyInfoRow("Business name", settings.business.name.ifBlank { "Not set" })
                    ReadOnlyInfoRow("Address", settings.business.address.ifBlank { "Not set" })
                    ReadOnlyInfoRow("Phone", settings.business.phone.ifBlank { "Not set" })
                } else {
                    Spacer(Modifier.height(4.dp))
                    FieldLabel("Business name")
                    OutlinedTextField(
                        value = draftBizName,
                        onValueChange = { draftBizName = it },
                        placeholder = { Text("e.g. Abaya House / अबाया हाउस") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_business_name_input"),
                    )
                    Spacer(Modifier.height(6.dp))
                    FieldLabel("Address")
                    OutlinedTextField(
                        value = draftBizAddr,
                        onValueChange = { draftBizAddr = it },
                        placeholder = { Text("Shop address, city") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    FieldLabel("Phone")
                    OutlinedTextField(
                        value = draftBizPhone,
                        onValueChange = { draftBizPhone = it },
                        placeholder = { Text("e.g. 9876543210") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    EditSaveCancelRow(
                        saveTag = "settings_save_business_button",
                        onSave = {
                            viewModel.updateBusiness(
                                BusinessDetails(
                                    name = draftBizName,
                                    address = draftBizAddr,
                                    phone = draftBizPhone,
                                )
                            )
                            editingBusiness = false
                        },
                        onCancel = { editingBusiness = false },
                    )
                }
            }
        }

        // 2. Backup Card (Read-only summary + actions; ✏️ toggles Google Drive setup)
        item {
            FlatCard(modifier = Modifier.testTag("settings_backup_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Backup",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurface,
                    )
                    if (!editingDrive) {
                        IconButton(
                            onClick = {
                                draftClientId = settings.drive.clientId
                                draftDriveEmail = settings.drive.email
                                draftDriveConnected = settings.drive.connected
                                editingDrive = true
                            },
                            modifier = Modifier.testTag("settings_edit_drive_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Configure Google Drive backup", tint = c.primary)
                        }
                    }
                }

                val lastBackupLabel = if (settings.lastBackupMillis > 0L) {
                    HisabCalculator.formatLiveHeaderDateTime(settings.lastBackupMillis)
                } else {
                    "Never backed up"
                }

                ReadOnlyInfoRow("Last backup", lastBackupLabel)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Google Drive", style = MaterialTheme.typography.bodySmall, color = c.mutedText)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (settings.drive.connected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (settings.drive.connected) c.success else c.mutedText,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (settings.drive.connected) {
                                "Connected" + if (settings.drive.email.isNotBlank()) " (${settings.drive.email})" else ""
                            } else {
                                "Not connected"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (settings.drive.connected) c.success else c.onSurface,
                        )
                    }
                }

                if (editingDrive) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = c.outline)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Google Drive setup (3 quick steps)",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "1. Copy your Google OAuth Client ID from Google Cloud Console.\n2. Paste your Client ID and Gmail address below.\n3. Turn on Drive connected and tap Save.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mutedText,
                    )
                    Spacer(Modifier.height(8.dp))
                    FieldLabel("Google Client ID")
                    OutlinedTextField(
                        value = draftClientId,
                        onValueChange = { draftClientId = it },
                        placeholder = { Text("xxxx.apps.googleusercontent.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    FieldLabel("Gmail address")
                    OutlinedTextField(
                        value = draftDriveEmail,
                        onValueChange = { draftDriveEmail = it },
                        placeholder = { Text("you@gmail.com") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Drive connected", style = MaterialTheme.typography.bodyMedium, color = c.onSurface)
                        Switch(
                            checked = draftDriveConnected,
                            onCheckedChange = { draftDriveConnected = it },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    EditSaveCancelRow(
                        saveTag = "settings_save_drive_button",
                        onSave = {
                            viewModel.updateDriveConfig(
                                DriveBackupConfig(
                                    clientId = draftClientId,
                                    email = draftDriveEmail,
                                    connected = draftDriveConnected,
                                )
                            )
                            editingDrive = false
                        },
                        onCancel = { editingDrive = false },
                    )
                } else {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                saveBackupLauncher.launch("abaya-bill-backup-${HisabCalculator.todayIso()}.json")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_backup_now_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                        ) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Back up now")
                        }
                        OutlinedButton(
                            onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_restore_button"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                saveBackupLauncher.launch("abaya-bill-backup-${HisabCalculator.todayIso()}.json")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_save_file_button"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Save file")
                        }
                        OutlinedButton(
                            onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_restore_file_button"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Restore file")
                        }
                    }
                }
            }
        }

        // 3. Appearance Card (Read-only by default, ✏️ toggles edit with Save / Cancel)
        item {
            FlatCard(modifier = Modifier.testTag("settings_appearance_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurface,
                    )
                    if (!editingAppearance) {
                        IconButton(
                            onClick = {
                                draftMode = settings.themeMode
                                draftPreset = settings.themePreset
                                editingAppearance = true
                            },
                            modifier = Modifier.testTag("settings_edit_appearance_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit appearance", tint = c.primary)
                        }
                    }
                }

                if (!editingAppearance) {
                    ReadOnlyInfoRow("Theme mode", settings.themeMode.label)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Color preset", style = MaterialTheme.typography.bodySmall, color = c.mutedText)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(settings.themePreset.previewPrimaryHex))
                            )
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(settings.themePreset.previewAccentHex))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = settings.themePreset.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.onSurface,
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(6.dp))
                    FieldLabel("Mode")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = draftMode == mode,
                                onClick = { draftMode = mode },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    FieldLabel("Color preset (6 flat themes)")
                    Spacer(Modifier.height(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemePreset.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { preset ->
                                    val selected = draftPreset == preset
                                    Surface(
                                        onClick = { draftPreset = preset },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("theme_preset_${preset.name.lowercase()}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) c.primary.copy(alpha = 0.12f) else c.background,
                                        border = BorderStroke(
                                            if (selected) 2.dp else 1.dp,
                                            if (selected) c.primary else c.outline,
                                        ),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(preset.previewPrimaryHex))
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(preset.previewAccentHex))
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = preset.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = c.onSurface,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                            )
                                            if (selected) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = c.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    EditSaveCancelRow(
                        saveTag = "settings_save_appearance_button",
                        onSave = {
                            viewModel.updateAppearance(draftMode, draftPreset)
                            editingAppearance = false
                        },
                        onCancel = { editingAppearance = false },
                    )
                }
            }
        }

        // 4. About Card (Read-only with clickable developer email)
        item {
            FlatCard(modifier = Modifier.testTag("settings_about_card")) {
                Text(
                    text = "About",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                ReadOnlyInfoRow("Developer", "Munwwar Alam")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            ReminderHelper.openEmail(
                                context = context,
                                email = "munwwaralam46@gmail.com",
                                subject = "Abaya Bill Support",
                            )
                        }
                        .padding(vertical = 6.dp)
                        .testTag("settings_developer_email"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Email", style = MaterialTheme.typography.bodySmall, color = c.mutedText)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Email,
                            contentDescription = "Email developer",
                            tint = c.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "munwwaralam46@gmail.com",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline,
                            ),
                            color = c.primary,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = c.outline)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.about_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mutedText,
                )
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
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = c.onSurface,
        )
    }
}

@Composable
private fun EditSaveCancelRow(
    saveTag: String,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        TextButton(onClick = onCancel) {
            Text("Cancel")
        }
        Button(
            onClick = onSave,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
            modifier = Modifier.testTag(saveTag),
        ) {
            Text("Save")
        }
    }
}
