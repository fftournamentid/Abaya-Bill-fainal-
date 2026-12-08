package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BillingCustomerEntity
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.BillingPaymentEntity
import com.example.data.local.HisabCalculator
import com.example.ui.MainViewModel
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyPanel
import com.example.ui.components.FieldLabel
import com.example.ui.components.FlatCard
import com.example.ui.components.FlatSearchBar
import com.example.ui.components.LeftAccentRowCard
import com.example.ui.components.SectionHeading
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.ReminderHelper

@Composable
fun CustomersScreen(
    viewModel: MainViewModel,
    selectedCustomerId: Long?,
    onSelectCustomer: (Long?) -> Unit,
    onCreateInvoiceForCustomer: (Long) -> Unit,
    onOpenInvoice: (Long) -> Unit,
    onCreateCustomer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (selectedCustomerId != null) {
        CustomerDetailScreen(
            customerId = selectedCustomerId,
            viewModel = viewModel,
            onBack = { onSelectCustomer(null) },
            onNewInvoice = { onCreateInvoiceForCustomer(selectedCustomerId) },
            onOpenInvoice = onOpenInvoice,
            modifier = modifier,
        )
        return
    }

    val summaries by viewModel.billingCustomerSummaries.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val filtered = remember(summaries, query) {
        if (query.isBlank()) summaries
        else summaries.filter {
            it.customer.name.contains(query, ignoreCase = true) ||
                it.customer.phone.contains(query, ignoreCase = true)
        }
    }

    val c = LocalAppColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = "Customers",
                style = MaterialTheme.typography.headlineMedium,
                color = c.onBackground,
            )
        }

        item {
            FlatSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search customer name",
                testTag = "customers_search_input",
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyPanel(
                    icon = Icons.Rounded.People,
                    title = if (summaries.isEmpty()) "No customers yet" else "No matching customers",
                    description = if (summaries.isEmpty()) {
                        "Tap + below and choose Create Customer to track due balances and invoices."
                    } else {
                        "Try another customer name or phone number."
                    },
                    actionLabel = if (summaries.isEmpty()) "Create Customer" else null,
                    onAction = if (summaries.isEmpty()) onCreateCustomer else null,
                )
            }
        } else {
            itemsIndexed(filtered, key = { _, s -> s.customer.id }) { idx, summary ->
                val accent = if (summary.dueAmount > 0.005) c.danger else if (idx % 2 == 0) c.primary else c.success
                LeftAccentRowCard(
                    accentColor = accent,
                    onClick = { onSelectCustomer(summary.customer.id) },
                    modifier = Modifier.testTag("customer_card_${summary.customer.id}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = summary.customer.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (summary.customer.phone.isNotBlank()) {
                                Text(
                                    text = summary.customer.phone,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.mutedText,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${HisabCalculator.formatSignedInr(summary.dueAmount)} due",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (summary.dueAmount > 0.005) c.danger else c.success,
                        )
                    }
                }
            }
        }
    }
}

private sealed class CustomerEvent(val sortDate: String, val sortCreated: Long) {
    class Inv(val invoice: BillingInvoiceEntity) : CustomerEvent(invoice.dateIso, invoice.createdAt)
    class Pay(val payment: BillingPaymentEntity) : CustomerEvent(payment.dateIso, payment.createdAt)
}

@Composable
private fun CustomerDetailScreen(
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
    val summaries by viewModel.billingCustomerSummaries.collectAsStateWithLifecycle()
    val invoices by viewModel.billingInvoices.collectAsStateWithLifecycle()
    val payments by viewModel.billingPayments.collectAsStateWithLifecycle()

    val summary = remember(summaries, customerId) { summaries.find { it.customer.id == customerId } }
    if (summary == null) {
        onBack()
        return
    }

    val customer = summary.customer
    val events = remember(invoices, payments, customerId) {
        val list = mutableListOf<CustomerEvent>()
        invoices.filter { it.customerId == customerId }.forEach { list.add(CustomerEvent.Inv(it)) }
        payments.filter { it.customerId == customerId }.forEach { list.add(CustomerEvent.Pay(it)) }
        list.sortedWith(compareByDescending<CustomerEvent> { it.sortDate }.thenByDescending { it.sortCreated })
    }

    var payAmountText by remember { mutableStateOf("") }
    var payNote by remember { mutableStateOf("") }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteCustomer by remember { mutableStateOf(false) }
    var paymentToDelete by remember { mutableStateOf<BillingPaymentEntity?>(null) }

    val c = LocalAppColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("customer_detail_back"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.onBackground)
                }
                Text(
                    text = customer.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { showEditDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit customer", tint = c.onBackground)
                }
                IconButton(onClick = { showDeleteCustomer = true }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete customer", tint = c.danger)
                }
            }
        }

        // Balance Card
        item {
            FlatCard {
                val info = listOf(customer.phone, customer.address).filter { it.isNotBlank() }.joinToString(" · ")
                if (info.isNotBlank()) {
                    Text(info, style = MaterialTheme.typography.bodySmall, color = c.mutedText)
                    Spacer(Modifier.height(6.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Due balance", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    Text(
                        text = HisabCalculator.formatSignedInr(summary.dueAmount),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (summary.dueAmount > 0.005) c.danger else c.success,
                    )
                }
            }
        }

        // Action Buttons: New invoice + WhatsApp reminder
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onNewInvoice,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("customer_new_invoice_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                ) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New invoice")
                }
                if (customer.phone.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val msg = ReminderHelper.billingCustomerReminderText(summary, settings.business)
                            ReminderHelper.openWhatsAppText(context, customer.phone, msg)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("customer_whatsapp_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp")
                    }
                }
            }
        }

        // Payment Received Card
        item {
            FlatCard {
                Text("Payment received", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                Spacer(Modifier.height(6.dp))
                FieldLabel("Amount received (₹)")
                OutlinedTextField(
                    value = payAmountText,
                    onValueChange = { s ->
                        if (s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) payAmountText = s
                    },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_payment_amount_input"),
                )
                Spacer(Modifier.height(6.dp))
                FieldLabel("Note (optional)")
                OutlinedTextField(
                    value = payNote,
                    onValueChange = { payNote = it },
                    placeholder = { Text("Cash / UPI / Bank") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_payment_note_input"),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val amt = payAmountText.toDoubleOrNull() ?: 0.0
                        if (amt > 0.0) {
                            viewModel.addBillingPayment(customer.id, amt, payNote)
                            payAmountText = ""
                            payNote = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_add_payment_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.success, contentColor = c.onSuccess),
                ) {
                    Text("Add payment")
                }
            }
        }

        item { SectionHeading("History (${events.size})") }

        if (events.isEmpty()) {
            item {
                Text("Nothing yet.", style = MaterialTheme.typography.bodyMedium, color = c.mutedText)
            }
        } else {
            itemsIndexed(events, key = { idx, ev ->
                when (ev) {
                    is CustomerEvent.Inv -> "inv_${ev.invoice.id}"
                    is CustomerEvent.Pay -> "pay_${ev.payment.id}_$idx"
                }
            }) { _, ev ->
                when (ev) {
                    is CustomerEvent.Inv -> {
                        InvoiceRowItem(
                            invoice = ev.invoice,
                            accentColor = c.primary,
                            onClick = { onOpenInvoice(ev.invoice.id) },
                        )
                    }
                    is CustomerEvent.Pay -> {
                        LeftAccentRowCard(accentColor = c.success) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Payment received", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                    val sub = listOf(ev.payment.dateIso, ev.payment.note).filter { it.isNotBlank() }.joinToString(" · ")
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = c.mutedText)
                                }
                                Text(
                                    text = "− ${HisabCalculator.formatInr(ev.payment.amount)}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = c.success,
                                )
                                IconButton(
                                    onClick = { paymentToDelete = ev.payment },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete payment", tint = c.mutedText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        BillingCustomerDialog(
            initial = customer,
            onDismiss = { showEditDialog = false },
            onSave = { name, phone, addr ->
                viewModel.saveBillingCustomer(customer.id, name, phone, addr)
                showEditDialog = false
            },
        )
    }

    if (showDeleteCustomer) {
        ConfirmDialog(
            title = "Delete Customer?",
            message = "Delete ${customer.name} and their payment records? Existing invoices remain saved.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteBillingCustomer(customer)
                showDeleteCustomer = false
                onBack()
            },
            onDismiss = { showDeleteCustomer = false },
        )
    }

    paymentToDelete?.let { pay ->
        ConfirmDialog(
            title = "Delete Payment?",
            message = "Remove payment of ${HisabCalculator.formatInr(pay.amount)}? Due balance will recalculate.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteBillingPayment(pay.id)
                paymentToDelete = null
            },
            onDismiss = { paymentToDelete = null },
        )
    }
}

@Composable
fun BillingCustomerDialog(
    initial: BillingCustomerEntity? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, address: String) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    val c = LocalAppColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New customer" else "Edit customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel("Customer name *")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Type in English or हिंदी") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("billing_customer_name_input"),
                )
                FieldLabel("Phone / WhatsApp number (optional)")
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    placeholder = { Text("e.g. 9876543210") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("billing_customer_phone_input"),
                )
                FieldLabel("Address (optional)")
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    placeholder = { Text("Shop / city") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, address) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("billing_customer_save_button"),
            ) {
                Text("Save customer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
