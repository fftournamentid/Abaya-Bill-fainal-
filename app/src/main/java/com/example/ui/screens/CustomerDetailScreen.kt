package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.foundation.background
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CustomerEntryType
import com.example.data.local.CustomerLedgerEntryEntity
import com.example.data.local.CustomerTimelineEvent
import com.example.data.local.HisabCalculator
import com.example.ui.MainViewModel
import com.example.ui.components.AppPrimaryButton
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyPanel
import com.example.ui.components.FlatCard
import com.example.ui.components.SectionHeading
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.ReminderHelper

@Composable
fun CustomerDetailScreen(
    customerId: Long,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onNewInvoice: () -> Unit,
    onOpenInvoice: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val summaries by viewModel.customerSummaries.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val entries by viewModel.customerLedgerEntries.collectAsStateWithLifecycle()

    val summary = remember(summaries, customerId) { summaries.find { it.customer.id == customerId } }
    if (summary == null) {
        onBack()
        return
    }
    val customer = summary.customer

    // Unified timeline (opening + invoices + You Gave + You Got), newest first grouped by date
    val groupedRows = remember(customer, invoices, entries) {
        HisabCalculator.calculateCustomerTimeline(customer, invoices, entries)
            .asReversed()
            .groupBy { it.event.sortDateIso }
    }

    var addEntryType by remember { mutableStateOf<String?>(null) }
    var editingEntry by remember { mutableStateOf<CustomerLedgerEntryEntity?>(null) }
    var deletingEntry by remember { mutableStateOf<CustomerLedgerEntryEntity?>(null) }
    var showEditCustomer by remember { mutableStateOf(false) }
    var showDeleteCustomer by remember { mutableStateOf(false) }

    val c = LocalAppColors.current
    val balColor = when {
        summary.isPending -> c.success
        summary.isAdvance -> c.primary
        else -> c.mutedText
    }
    val balLabel = when {
        summary.isPending -> "To Receive"
        summary.isAdvance -> "Advance Credit"
        else -> "Settled"
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Fixed Header: Name, balance, 3 numbers (Billed/Received/Pending), action buttons, and Timeline heading
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.background),
        ) {
            // Top bar: Back + Name + Balance badge + Edit + Delete
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("customer_detail_back"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.onBackground)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = customer.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val info = listOf(customer.mobile, customer.category, customer.address)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (info.isNotBlank()) {
                        Text(
                            text = info,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.padding(end = 2.dp),
                ) {
                    Text(
                        text = HisabCalculator.formatInr(summary.absoluteBalance),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = balColor,
                        modifier = Modifier.testTag("customer_detail_balance"),
                    )
                    Text(
                        text = balLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = balColor,
                    )
                }
                IconButton(onClick = { showEditCustomer = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit customer", tint = c.onBackground, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { showDeleteCustomer = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete customer", tint = c.danger, modifier = Modifier.size(20.dp))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Three compact cards: Billed | Received | Pending
                CustomerSummaryMetricsRow(
                    billed = summary.billed,
                    received = summary.received,
                    pending = summary.pending,
                    testTagPrefix = "customer_detail_summary",
                )

                // Compact Quick Actions Row: New Invoice, WhatsApp, Statement PDF, Call
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppPrimaryButton(
                        text = "Invoice",
                        leadingIcon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        onClick = onNewInvoice,
                        modifier = Modifier
                            .weight(1.15f)
                            .height(44.dp)
                            .testTag("customer_new_invoice_button"),
                    )
                    OutlinedButton(
                        onClick = {
                            val msg = ReminderHelper.customerReminderText(summary, settings.business)
                            ReminderHelper.openWhatsAppText(context, customer.mobile, msg)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("customer_whatsapp_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.outline),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(15.dp), tint = c.success)
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp", color = c.onBackground, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { viewModel.shareCustomerStatementPdf(context, summary) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("customer_statement_pdf_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.outline),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp), tint = c.primary)
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", color = c.onBackground, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    if (customer.mobile.isNotBlank()) {
                        OutlinedButton(
                            onClick = { ReminderHelper.openDialer(context, customer.mobile) },
                            modifier = Modifier.height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, c.outline),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = "Call customer", modifier = Modifier.size(17.dp), tint = c.onBackground)
                        }
                    }
                }

                SectionHeading("Timeline (${summary.eventCount})")
            }

            HorizontalDivider(color = c.outline)
        }

        // Scrollable Timeline ONLY
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (customer.openingBalance > 0.005) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.surface,
                        border = BorderStroke(1.dp, c.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Opening Balance", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                Text(HisabCalculator.formatMillisDate(customer.createdAt), style = MaterialTheme.typography.labelSmall, color = c.mutedText)
                            }
                            Text(
                                text = HisabCalculator.formatInr(customer.openingBalance),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = c.danger,
                            )
                        }
                    }
                }
            }

            if (groupedRows.isEmpty()) {
                item {
                    EmptyPanel(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = "No entries yet",
                        description = "Create an invoice or record You Gave / You Got below to track this customer's running balance.",
                    )
                }
            } else {
                groupedRows.forEach { (dateIso, dayRows) ->
                    item(key = "hdr_$dateIso") {
                        Text(
                            text = HisabCalculator.formatDateDisplay(dateIso),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.mutedText,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(
                        items = dayRows,
                        key = { row ->
                            when (val ev = row.event) {
                                is CustomerTimelineEvent.InvoiceEvent -> "inv_${ev.invoice.id}"
                                is CustomerTimelineEvent.LedgerEvent -> "ent_${ev.entry.id}"
                            }
                        },
                    ) { row ->
                        when (val ev = row.event) {
                            is CustomerTimelineEvent.InvoiceEvent -> {
                                Surface(
                                    onClick = { onOpenInvoice(ev.invoice.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = c.surface,
                                    border = BorderStroke(1.dp, c.outline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Invoice #${ev.invoice.invoiceNo}",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = c.onSurface,
                                            )
                                            Text(
                                                text = "${HisabCalculator.formatQty(ev.invoice.totalQty)} pcs • Bal ${HisabCalculator.formatSignedInr(row.runningBalance)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.mutedText,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "+ ${HisabCalculator.formatInr(ev.invoice.totalAmount)}",
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                                color = c.primary,
                                            )
                                            Text("Tap to view PDF", style = MaterialTheme.typography.labelSmall, color = c.mutedText)
                                        }
                                    }
                                }
                            }
                            is CustomerTimelineEvent.LedgerEvent -> {
                                val entry = ev.entry
                                val isGave = entry.entryType == CustomerEntryType.GAVE
                                val col = if (isGave) c.danger else c.success
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = c.surface,
                                    border = BorderStroke(1.dp, c.outline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.note.ifBlank { if (isGave) "You Gave" else "You Got" },
                                                style = MaterialTheme.typography.titleSmall,
                                                color = c.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${if (isGave) "You Gave" else "You Got"} • Bal ${HisabCalculator.formatSignedInr(row.runningBalance)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.mutedText,
                                            )
                                        }
                                        Text(
                                            text = "${if (isGave) "+" else "−"} ${HisabCalculator.formatInr(entry.amount)}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                            color = col,
                                        )
                                        IconButton(onClick = { editingEntry = entry }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit entry", tint = c.mutedText, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { deletingEntry = entry }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete entry", tint = c.mutedText, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fixed Bottom Action Row: You Gave ₹ (Red) | You Got ₹ (Green)
        Surface(
            color = c.surface,
            border = BorderStroke(1.dp, c.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppPrimaryButton(
                    text = "You Gave ₹",
                    onClick = { addEntryType = CustomerEntryType.GAVE },
                    containerColor = c.danger,
                    contentColor = c.onDanger,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("customer_you_gave_button"),
                )
                AppPrimaryButton(
                    text = "You Got ₹",
                    onClick = { addEntryType = CustomerEntryType.GOT },
                    containerColor = c.success,
                    contentColor = c.onSuccess,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("customer_you_got_button"),
                )
            }
        }
    }

    addEntryType?.let { type ->
        CustomerLedgerEntryDialog(
            entryType = type,
            onDismiss = { addEntryType = null },
            onSave = { amt, note, dateIso ->
                viewModel.saveCustomerLedgerEntry(
                    customerId = customer.id,
                    entryType = type,
                    amount = amt,
                    note = note,
                    dateIso = dateIso,
                )
                addEntryType = null
            },
        )
    }

    editingEntry?.let { entry ->
        CustomerLedgerEntryDialog(
            entryType = entry.entryType,
            initial = entry,
            onDismiss = { editingEntry = null },
            onSave = { amt, note, dateIso ->
                viewModel.saveCustomerLedgerEntry(
                    entryId = entry.id,
                    customerId = customer.id,
                    entryType = entry.entryType,
                    amount = amt,
                    note = note,
                    dateIso = dateIso,
                )
                editingEntry = null
            },
        )
    }

    deletingEntry?.let { entry ->
        ConfirmDialog(
            title = "Delete Entry?",
            message = "Remove ${HisabCalculator.formatInr(entry.amount)} from ${customer.name}'s timeline? Balance will recalculate immediately.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteCustomerLedgerEntry(entry.id)
                deletingEntry = null
            },
            onDismiss = { deletingEntry = null },
        )
    }

    if (showEditCustomer) {
        AddEditCustomerDialog(
            initial = customer,
            customCategories = settings.customCategories,
            onAddCustomCategory = { viewModel.addCustomCategory(it) },
            onDismiss = { showEditCustomer = false },
            onSave = { name, mobile, cat, opening, addr, notes ->
                viewModel.saveCustomer(
                    id = customer.id,
                    name = name,
                    mobile = mobile,
                    category = cat,
                    openingBalance = opening,
                    address = addr,
                    notes = notes,
                    createdAt = customer.createdAt,
                )
                showEditCustomer = false
            },
        )
    }

    if (showDeleteCustomer) {
        ConfirmDialog(
            title = "Delete ${customer.name}?",
            message = "Delete ${customer.name} and their manual ledger entries? Saved invoices remain in your invoice archive.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteCustomer(customer)
                showDeleteCustomer = false
                onBack()
            },
            onDismiss = { showDeleteCustomer = false },
        )
    }
}
