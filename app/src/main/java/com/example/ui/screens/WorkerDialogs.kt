package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.HisabCalculator
import com.example.data.local.WorkerEntity
import com.example.data.local.WorkerPaymentEntity
import com.example.data.local.WorkerWorkEntryEntity
import com.example.ui.components.AppChoiceChip
import com.example.ui.components.AppFormDialog
import com.example.ui.components.AppTextField
import com.example.ui.components.showIsoDatePicker
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun AddEditWorkerDialog(
    initial: WorkerEntity?,
    availableRoles: List<String>,
    onAddCustomRole: (String) -> Unit,
    onSave: (
        name: String,
        phone: String,
        role: String,
        openingBalance: Double,
        notes: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember(initial) { mutableStateOf(initial?.phone.orEmpty()) }
    var role by remember(initial) { mutableStateOf(initial?.role?.ifBlank { "Tailor" } ?: "Tailor") }
    var openingText by remember(initial) {
        mutableStateOf(
            if (initial != null && initial.openingBalance != 0.0) {
                initial.openingBalance.toString().removeSuffix(".0")
            } else ""
        )
    }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }
    var showAddRole by remember { mutableStateOf(false) }
    var newRoleText by remember { mutableStateOf("") }
    var triedSubmit by remember { mutableStateOf(false) }

    val nameError = if (triedSubmit && name.trim().isBlank()) "Enter worker name" else null
    val canSave = name.trim().isNotBlank()
    val c = LocalAppColors.current

    AppFormDialog(
        title = if (initial == null) "Add Worker" else "Edit Worker",
        confirmText = if (initial == null) "Save Worker" else "Update",
        confirmEnabled = canSave,
        confirmTestTag = "dialog_save_worker_button",
        onConfirm = {
            triedSubmit = true
            if (canSave) {
                onSave(
                    name.trim(),
                    phone.trim(),
                    role,
                    openingText.toDoubleOrNull() ?: 0.0,
                    notes.trim(),
                )
            }
        },
        onDismiss = onDismiss,
    ) {
        AppTextField(
            label = "Worker Name",
            value = name,
            onValueChange = { name = it },
            placeholder = "e.g. Imran Tailor / इमरान दर्जी",
            required = true,
            errorText = nameError,
            testTag = "worker_name_input",
        )

        AppTextField(
            label = "Phone Number",
            value = phone,
            onValueChange = { phone = it },
            placeholder = "Optional mobile number",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            testTag = "worker_phone_input",
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Role",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = c.onSurface,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val roles = (availableRoles + role).distinct()
                roles.forEach { item ->
                    AppChoiceChip(
                        label = item,
                        selected = role == item,
                        onClick = { role = item },
                    )
                }
                AppChoiceChip(
                    label = "+ Add",
                    selected = false,
                    onClick = { showAddRole = true },
                )
            }
        }

        AppTextField(
            label = "Opening Balance (₹)",
            value = openingText,
            onValueChange = { s ->
                val valid = s.isEmpty() || s == "-" || s.matches(Regex("^-?\\d*\\.?\\d*$"))
                if (valid) openingText = s
            },
            placeholder = "0 if starting fresh (negative for advance)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )

        AppTextField(
            label = "Notes",
            value = notes,
            onValueChange = { notes = it },
            placeholder = "Machine no., shift, or remarks (optional)",
            singleLine = false,
        )
    }

    if (showAddRole) {
        AppFormDialog(
            title = "Add Worker Role",
            confirmText = "Add",
            confirmEnabled = newRoleText.trim().isNotBlank(),
            onConfirm = {
                val cleaned = newRoleText.trim()
                if (cleaned.isNotBlank()) {
                    onAddCustomRole(cleaned)
                    role = cleaned
                    newRoleText = ""
                    showAddRole = false
                }
            },
            onDismiss = { showAddRole = false },
        ) {
            AppTextField(
                label = "Role Name",
                value = newRoleText,
                onValueChange = { newRoleText = it },
                placeholder = "e.g. Embroidery, Ironing, Packing",
                required = true,
            )
        }
    }
}

@Composable
fun AddEditWorkDialog(
    workerName: String,
    initial: WorkerWorkEntryEntity?,
    pieceSuggestions: List<String>,
    lookupLastRate: (String) -> Double?,
    onSave: (pieceName: String, pieces: Double, ratePerPiece: Double, dateIso: String, addAnother: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var pieceName by remember(initial) { mutableStateOf(initial?.pieceName.orEmpty()) }
    var piecesText by remember(initial) {
        mutableStateOf(
            if (initial != null && initial.pieces > 0) HisabCalculator.formatQty(initial.pieces) else ""
        )
    }
    var rateText by remember(initial) {
        mutableStateOf(
            if (initial != null && initial.ratePerPiece > 0) initial.ratePerPiece.toString().removeSuffix(".0") else ""
        )
    }
    var rateEditedManually by remember(initial) { mutableStateOf(initial != null) }
    var dateIso by remember(initial) { mutableStateOf(initial?.dateIso ?: HisabCalculator.todayIso()) }
    var triedSubmit by remember { mutableStateOf(false) }

    val piecesVal = piecesText.toDoubleOrNull() ?: 0.0
    val rateVal = rateText.toDoubleOrNull() ?: 0.0
    val liveAmount = HisabCalculator.round2(piecesVal.coerceAtLeast(0.0) * rateVal.coerceAtLeast(0.0))

    val filteredSuggestions = remember(pieceSuggestions, pieceName) {
        val q = pieceName.trim().lowercase()
        val list = if (q.isEmpty()) pieceSuggestions else pieceSuggestions.filter { it.lowercase().contains(q) }
        list.take(8)
    }

    val canSave = pieceName.trim().isNotBlank() && piecesVal > 0.0 && rateVal > 0.0
    val c = LocalAppColors.current

    fun submit(addAnother: Boolean) {
        triedSubmit = true
        if (!canSave) return
        onSave(pieceName.trim(), piecesVal, rateVal, dateIso, addAnother)
        if (addAnother) {
            pieceName = ""
            piecesText = ""
            rateText = ""
            rateEditedManually = false
            triedSubmit = false
        }
    }

    AppFormDialog(
        title = if (initial == null) "Add Work — $workerName" else "Edit Work",
        confirmText = if (initial == null) "Save" else "Update",
        confirmEnabled = canSave,
        confirmTestTag = "dialog_save_work_button",
        secondaryActionText = if (initial == null) "Save and add another" else null,
        onSecondaryAction = if (initial == null) ({ submit(addAnother = true) }) else null,
        onConfirm = { submit(addAnother = false) },
        onDismiss = onDismiss,
    ) {
        AppTextField(
            label = "Piece Name",
            value = pieceName,
            onValueChange = { typed ->
                pieceName = typed
                if (!rateEditedManually) {
                    val remembered = lookupLastRate(typed)
                    if (remembered != null && remembered > 0.0) {
                        rateText = remembered.toString().removeSuffix(".0")
                    }
                }
            },
            placeholder = "e.g. Black Nida Abaya / काला अबाया",
            required = true,
            errorText = if (triedSubmit && pieceName.trim().isBlank()) "Enter piece name" else null,
            testTag = "work_piece_name_input",
        )

        if (filteredSuggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filteredSuggestions.forEach { sug ->
                    val rememberedRate = lookupLastRate(sug)
                    val chipLabel = if (rememberedRate != null && rememberedRate > 0.0) {
                        "$sug (${HisabCalculator.formatInr(rememberedRate)})"
                    } else sug
                    AppChoiceChip(
                        label = chipLabel,
                        selected = pieceName.equals(sug, ignoreCase = true),
                        onClick = {
                            pieceName = sug
                            if (rememberedRate != null && rememberedRate > 0.0) {
                                rateText = rememberedRate.toString().removeSuffix(".0")
                                rateEditedManually = false
                            }
                        },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppTextField(
                label = "Pieces",
                value = piecesText,
                onValueChange = { s ->
                    if (s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) {
                        piecesText = s
                    }
                },
                placeholder = "e.g. 24",
                required = true,
                errorText = if (triedSubmit && piecesVal <= 0.0) "Required" else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                testTag = "work_pieces_input",
            )
            AppTextField(
                label = "Rate / Piece (₹)",
                value = rateText,
                onValueChange = { s ->
                    if (s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) {
                        rateText = s
                        rateEditedManually = true
                    }
                },
                placeholder = "e.g. 120",
                required = true,
                errorText = if (triedSubmit && rateVal <= 0.0) "Required" else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                testTag = "work_rate_input",
            )
        }

        // Live Amount = Pieces x Rate Banner
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = c.background,
            border = BorderStroke(1.dp, if (liveAmount > 0.0) c.primary else c.outline),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Calculated Amount",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.mutedText,
                    )
                    Text(
                        text = "${HisabCalculator.formatQty(piecesVal)} pcs × ${HisabCalculator.formatInr(rateVal)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onBackground,
                    )
                }
                Text(
                    text = HisabCalculator.formatInr(liveAmount),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = c.primary,
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Date",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = c.onSurface,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            OutlinedButton(
                onClick = { showIsoDatePicker(context, dateIso) { dateIso = it } },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, c.outline),
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.onSurface)
                Spacer(Modifier.width(8.dp))
                Text(HisabCalculator.formatDateDisplay(dateIso), color = c.onSurface)
            }
        }
    }
}

@Composable
fun AddEditWorkerPaymentDialog(
    workerName: String,
    initial: WorkerPaymentEntity?,
    onSave: (amount: Double, dateIso: String, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var amountText by remember(initial) {
        mutableStateOf(
            if (initial != null && initial.amount > 0) initial.amount.toString().removeSuffix(".0") else ""
        )
    }
    var dateIso by remember(initial) { mutableStateOf(initial?.dateIso ?: HisabCalculator.todayIso()) }
    var note by remember(initial) { mutableStateOf(initial?.note.orEmpty()) }
    var triedSubmit by remember { mutableStateOf(false) }

    val amountVal = amountText.toDoubleOrNull() ?: 0.0
    val canSave = amountVal > 0.0
    val c = LocalAppColors.current

    AppFormDialog(
        title = if (initial == null) "Give Payment — $workerName" else "Edit Payment",
        confirmText = if (initial == null) "Save Payment" else "Update",
        confirmEnabled = canSave,
        confirmTestTag = "dialog_save_worker_payment_button",
        onConfirm = {
            triedSubmit = true
            if (canSave) {
                onSave(amountVal, dateIso, note.trim())
            }
        },
        onDismiss = onDismiss,
    ) {
        AppTextField(
            label = "Amount (₹)",
            value = amountText,
            onValueChange = { s ->
                if (s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) {
                    amountText = s
                }
            },
            placeholder = "0",
            required = true,
            errorText = if (triedSubmit && amountVal <= 0.0) "Enter an amount greater than 0" else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            testTag = "worker_payment_amount_input",
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Date",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = c.onSurface,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            OutlinedButton(
                onClick = { showIsoDatePicker(context, dateIso) { dateIso = it } },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, c.outline),
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.onSurface)
                Spacer(Modifier.width(8.dp))
                Text(HisabCalculator.formatDateDisplay(dateIso), color = c.onSurface)
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Quick Note",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = c.onSurface,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Cash", "UPI", "Advance").forEach { tag ->
                    AppChoiceChip(
                        label = tag,
                        selected = note.equals(tag, ignoreCase = true),
                        onClick = { note = tag },
                    )
                }
            }
        }

        AppTextField(
            label = "Note",
            value = note,
            onValueChange = { note = it },
            placeholder = "Cash, UPI, Advance, or remarks (optional)",
            singleLine = false,
            testTag = "worker_payment_note_input",
        )
    }
}
