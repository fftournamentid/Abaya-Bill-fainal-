package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerEntryType
import com.example.data.local.CustomerLedgerEntryEntity
import com.example.data.local.HisabCalculator
import com.example.data.prefs.CustomerDraft
import com.example.ui.components.AppChoiceChip
import com.example.ui.components.AppFormDialog
import com.example.ui.components.AppTextField
import com.example.ui.components.showIsoDatePicker
import com.example.ui.theme.LocalAppColors
import kotlinx.coroutines.delay

private val DEFAULT_CUSTOMER_CATEGORIES = listOf("General", "Wholesale", "Retail")

/**
 * Redesigned Add / Edit Customer Dialog (Section 3 & 5):
 * Clean flat surface, 20dp radius, 24dp padding, 56dp fields with orange focus,
 * filled orange category chips with auto-contrast, readable disabled button, scrollable with fixed actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditCustomerDialog(
    initial: CustomerEntity? = null,
    customCategories: List<String> = emptyList(),
    draft: CustomerDraft? = null,
    onDraftChange: ((CustomerDraft) -> Unit)? = null,
    onDiscardDraft: (() -> Unit)? = null,
    onAddCustomCategory: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        mobile: String,
        category: String,
        openingBalance: Double,
        address: String,
        notes: String,
    ) -> Unit,
) {
    val isCreateMode = initial == null
    var name by remember { mutableStateOf(initial?.name ?: draft?.name.orEmpty()) }
    var mobile by remember { mutableStateOf(initial?.mobile ?: draft?.mobile.orEmpty()) }
    var category by remember {
        mutableStateOf(
            initial?.category?.ifBlank { "General" }
                ?: draft?.category?.ifBlank { "General" }
                ?: "General"
        )
    }
    var openingText by remember {
        mutableStateOf(
            when {
                initial != null && initial.openingBalance > 0.005 -> initial.openingBalance.toString().removeSuffix(".0")
                initial != null -> ""
                else -> draft?.openingBalanceText.orEmpty()
            }
        )
    }
    var address by remember { mutableStateOf(initial?.address ?: draft?.address.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes ?: draft?.notes.orEmpty()) }
    var showAddCategory by remember { mutableStateOf(false) }
    var newCategoryText by remember { mutableStateOf("") }
    var triedSubmit by remember { mutableStateOf(false) }
    var userEdited by remember { mutableStateOf(false) }
    var didSave by remember { mutableStateOf(false) }

    fun currentDraft(): CustomerDraft = CustomerDraft(
        name = name,
        mobile = mobile,
        category = category,
        openingBalanceText = openingText,
        address = address,
        notes = notes,
        updatedAt = System.currentTimeMillis(),
    )

    // In case draft loads slightly after dialog appears and user hasn't typed yet
    LaunchedEffect(draft) {
        if (isCreateMode && !userEdited && draft != null) {
            name = draft.name
            mobile = draft.mobile
            category = draft.category.ifBlank { "General" }
            openingText = draft.openingBalanceText
            address = draft.address
            notes = draft.notes
        }
    }

    // Auto-save unfinished Create Customer input
    LaunchedEffect(name, mobile, category, openingText, address, notes, userEdited) {
        if (isCreateMode && onDraftChange != null && userEdited && !didSave) {
            delay(150L)
            onDraftChange(currentDraft())
        }
    }

    val allCategories = remember(customCategories, category) {
        (DEFAULT_CUSTOMER_CATEGORIES + customCategories + category).distinct()
    }

    val nameValid = name.trim().isNotEmpty()
    val mobileValid = mobile.trim().isNotEmpty()
    val canSave = nameValid && mobileValid
    val hasDraftContent = isCreateMode && onDraftChange != null && currentDraft().hasContent()
    val c = LocalAppColors.current

    AppFormDialog(
        title = if (isCreateMode) "Add New Customer" else "Edit Customer",
        confirmText = if (isCreateMode) "Save Customer" else "Update",
        confirmEnabled = canSave,
        confirmTestTag = "customer_dialog_save",
        onConfirm = {
            triedSubmit = true
            if (canSave) {
                didSave = true
                onSave(
                    name.trim(),
                    mobile.trim(),
                    category,
                    (openingText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                    address.trim(),
                    notes.trim(),
                )
            }
        },
        onDismiss = {
            if (isCreateMode && onDraftChange != null && userEdited && !didSave) {
                onDraftChange(currentDraft())
            }
            onDismiss()
        },
    ) {
        if (hasDraftContent) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = c.primary.copy(alpha = if (c.isDark) 0.16f else 0.09f),
                border = BorderStroke(1.dp, c.primary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_draft_banner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.draft_saved_label),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.primary,
                        )
                    }
                    TextButton(
                        onClick = {
                            name = ""
                            mobile = ""
                            category = "General"
                            openingText = ""
                            address = ""
                            notes = ""
                            triedSubmit = false
                            userEdited = false
                            onDiscardDraft?.invoke()
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("customer_discard_draft"),
                    ) {
                        Text(
                            text = stringResource(R.string.draft_discard_button),
                            color = c.danger,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }

        AppTextField(
            label = "Customer Name",
            value = name,
            onValueChange = {
                userEdited = true
                name = it
            },
            placeholder = "e.g. Noor Abaya House / नूर अबाया",
            required = true,
            errorText = if (triedSubmit && !nameValid) "Please enter customer name" else null,
            testTag = "customer_name_input",
        )

        AppTextField(
            label = "Mobile Number",
            value = mobile,
            onValueChange = { s ->
                if (s.all { it.isDigit() || it == '+' || it == ' ' }) {
                    userEdited = true
                    mobile = s
                }
            },
            placeholder = "e.g. 9876543210",
            required = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            errorText = if (triedSubmit && !mobileValid) "Please enter mobile number" else null,
            testTag = "customer_mobile_input",
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = c.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                allCategories.forEach { cat ->
                    AppChoiceChip(
                        label = cat,
                        selected = category == cat,
                        onClick = {
                            userEdited = true
                            category = cat
                        },
                    )
                }
                Surface(
                    onClick = { showAddCategory = !showAddCategory },
                    shape = RoundedCornerShape(12.dp),
                    color = c.background,
                    border = BorderStroke(1.dp, c.outline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Custom", style = MaterialTheme.typography.labelLarge, color = c.primary)
                    }
                }
            }
        }

        if (showAddCategory) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                AppTextField(
                    label = "New Category",
                    value = newCategoryText,
                    onValueChange = { newCategoryText = it },
                    placeholder = "e.g. Export, VIP",
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = {
                        val clean = newCategoryText.trim()
                        if (clean.isNotEmpty()) {
                            onAddCustomCategory(clean)
                            userEdited = true
                            category = clean
                            newCategoryText = ""
                            showAddCategory = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(56.dp),
                ) {
                    Text("Add")
                }
            }
        }

        AppTextField(
            label = "Opening Balance (₹)",
            value = openingText,
            onValueChange = { s ->
                if (s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) {
                    userEdited = true
                    openingText = s
                }
            },
            placeholder = "0 (optional previous due)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            testTag = "customer_opening_input",
        )

        AppTextField(
            label = "Address (optional)",
            value = address,
            onValueChange = {
                userEdited = true
                address = it
            },
            placeholder = "Shop / Market / City",
        )

        AppTextField(
            label = "Notes (optional)",
            value = notes,
            onValueChange = {
                userEdited = true
                notes = it
            },
            placeholder = "Terms or reference",
        )
    }
}

/**
 * Redesigned You Gave / You Got Entry Dialog for a Customer.
 */
@Composable
fun CustomerLedgerEntryDialog(
    entryType: String,
    initial: CustomerLedgerEntryEntity? = null,
    onDismiss: () -> Unit,
    onSave: (amount: Double, note: String, dateIso: String) -> Unit,
) {
    val context = LocalContext.current
    val isGave = entryType == CustomerEntryType.GAVE
    var amountText by remember {
        mutableStateOf(initial?.amount?.toString()?.removeSuffix(".0").orEmpty())
    }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var dateIso by remember { mutableStateOf(initial?.dateIso ?: HisabCalculator.todayIso()) }

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val c = LocalAppColors.current

    AppFormDialog(
        title = when {
            initial != null && isGave -> "Edit You Gave"
            initial != null -> "Edit You Got"
            isGave -> "You Gave ₹"
            else -> "You Got ₹ (Payment Received)"
        },
        confirmText = "Save",
        confirmEnabled = parsedAmount > 0.0,
        isDanger = isGave,
        confirmTestTag = "customer_entry_save_button",
        onConfirm = {
            if (parsedAmount > 0.0) onSave(parsedAmount, note.trim(), dateIso)
        },
        onDismiss = onDismiss,
    ) {
        AppTextField(
            label = "Amount (₹)",
            value = amountText,
            onValueChange = { s ->
                if (s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) amountText = s
            },
            placeholder = "0",
            required = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            testTag = "customer_entry_amount_input",
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Date",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = c.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = { showIsoDatePicker(context, dateIso) { dateIso = it } },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, c.outline),
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp), tint = c.primary)
                Spacer(Modifier.width(8.dp))
                Text(HisabCalculator.formatDateDisplay(dateIso), color = c.onSurface)
            }
        }

        AppTextField(
            label = "Note (optional)",
            value = note,
            onValueChange = { note = it },
            placeholder = if (isGave) "Goods / cash credit given" else "Cash / UPI / Bank transfer",
            testTag = "customer_entry_note_input",
        )
    }
}
