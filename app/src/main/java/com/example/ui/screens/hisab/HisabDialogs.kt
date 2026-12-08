package com.example.ui.screens.hisab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.HisabCalculator
import com.example.data.local.HisabEntryEntity
import com.example.data.local.HisabEntryType
import com.example.data.local.HisabPartyEntity
import com.example.data.local.PartyType
import com.example.ui.components.FieldLabel
import com.example.ui.components.showIsoDatePicker
import com.example.ui.theme.LocalAppColors

private val BuiltInCategories = listOf("General", "Customer", "Supplier", "Wholesale")

@Composable
fun AddHisabPartyDialog(
    initial: HisabPartyEntity? = null,
    customCategories: List<String>,
    onAddCustomCategory: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        partyType: String,
        mobile: String,
        category: String,
        openingBalance: Double,
        address: String,
        notes: String,
    ) -> Unit,
) {
    var partyType by remember { mutableStateOf(initial?.partyType ?: PartyType.CUSTOMER) }
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var mobile by remember { mutableStateOf(initial?.mobile.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "General") }
    var openingText by remember { mutableStateOf("") }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }

    var showCustomCatPrompt by remember { mutableStateOf(false) }
    var customCatDraft by remember { mutableStateOf("") }

    val allCategories = remember(customCategories) {
        (BuiltInCategories + customCategories).distinct()
    }
    val c = LocalAppColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Add New Customer" else "Edit Party",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Customer | Supplier toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = partyType == PartyType.CUSTOMER,
                        onClick = { partyType = PartyType.CUSTOMER },
                        label = { Text("Customer") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hisab_toggle_customer"),
                    )
                    FilterChip(
                        selected = partyType == PartyType.SUPPLIER,
                        onClick = { partyType = PartyType.SUPPLIER },
                        label = { Text("Supplier") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hisab_toggle_supplier"),
                    )
                }

                FieldLabel("Customer / Party Name *")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Enter name (English or हिंदी)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hisab_party_name_input"),
                )

                FieldLabel("Mobile Number *")
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    placeholder = { Text("e.g. 9876543210") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hisab_party_mobile_input"),
                )

                FieldLabel("Category")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allCategories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showCustomCatPrompt = true },
                            label = {
                                Row {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Custom")
                                }
                            },
                        )
                    }
                }

                if (initial == null) {
                    FieldLabel("Opening Balance ₹ (Optional)")
                    OutlinedTextField(
                        value = openingText,
                        onValueChange = { s ->
                            if (s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) openingText = s
                        },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hisab_party_opening_input"),
                    )
                }

                FieldLabel("Address (Optional)")
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    placeholder = { Text("Shop / city") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                FieldLabel("Notes (Optional)")
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("Extra note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        partyType,
                        mobile,
                        category,
                        openingText.toDoubleOrNull() ?: 0.0,
                        address,
                        notes,
                    )
                },
                enabled = name.trim().isNotEmpty() && mobile.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = c.success, contentColor = c.onSuccess),
                modifier = Modifier.testTag("hisab_party_save_button"),
            ) {
                Text(if (initial == null) "Add Customer" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )

    if (showCustomCatPrompt) {
        AlertDialog(
            onDismissRequest = { showCustomCatPrompt = false },
            title = { Text("Add Custom Category") },
            text = {
                OutlinedTextField(
                    value = customCatDraft,
                    onValueChange = { customCatDraft = it },
                    placeholder = { Text("e.g. Tailor, Fabric Mill") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = customCatDraft.trim()
                        if (clean.isNotEmpty()) {
                            onAddCustomCategory(clean)
                            category = clean
                        }
                        customCatDraft = ""
                        showCustomCatPrompt = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomCatPrompt = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun HisabEntryDialog(
    partyName: String,
    initialType: String,
    editingEntry: HisabEntryEntity? = null,
    onDismiss: () -> Unit,
    onSave: (entryType: String, amount: Double, note: String, dateIso: String) -> Unit,
) {
    val context = LocalContext.current
    var entryType by remember { mutableStateOf(editingEntry?.entryType ?: initialType) }
    var amountText by remember {
        mutableStateOf(editingEntry?.amount?.toString()?.removeSuffix(".0").orEmpty())
    }
    var note by remember { mutableStateOf(editingEntry?.note.orEmpty()) }
    var dateIso by remember { mutableStateOf(editingEntry?.dateIso ?: HisabCalculator.todayIso()) }

    val c = LocalAppColors.current
    val isGave = entryType == HisabEntryType.GAVE

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (isGave) "You Gave ₹" else "You Got ₹",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (isGave) c.danger else c.success,
                )
                Text(partyName, style = MaterialTheme.typography.bodySmall, color = c.mutedText)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = isGave,
                        onClick = { entryType = HisabEntryType.GAVE },
                        label = { Text("You Gave ₹") },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = !isGave,
                        onClick = { entryType = HisabEntryType.GOT },
                        label = { Text("You Got ₹") },
                        modifier = Modifier.weight(1f),
                    )
                }

                FieldLabel("Amount (₹) *")
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { s ->
                        if (s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) amountText = s
                    },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hisab_entry_amount_input"),
                )

                FieldLabel("Note (optional — English or हिंदी)")
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("Cash / UPI / Bill details") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hisab_entry_note_input"),
                )

                FieldLabel("Date")
                OutlinedButton(
                    onClick = { showIsoDatePicker(context, dateIso) { dateIso = it } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(dateIso)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) onSave(entryType, amt, note, dateIso)
                },
                enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isGave) c.danger else c.success,
                    contentColor = if (isGave) c.onDanger else c.onSuccess,
                ),
                modifier = Modifier.testTag("hisab_entry_save_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
