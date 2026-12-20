package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerEntryType
import com.example.data.local.CustomerSummary
import com.example.data.local.HisabCalculator
import com.example.ui.MainViewModel
import com.example.ui.components.AppChoiceChip
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyPanel
import com.example.ui.components.FlatSearchBar
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PartyAvatarColors
import com.example.util.ReminderHelper
import kotlinx.coroutines.delay

private enum class CustomerPill { CUSTOMERS, HISTORY, ALERTS }
private enum class CustomerSort(val label: String) {
    RECENT("Recent activity"),
    HIGHEST("Highest due"),
    NAME("Name (A–Z)"),
}
private enum class CustomerFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    TODAY("Today"),
    DAYS_30("30 Days"),
}

private sealed class GlobalHistoryRow(val dateIso: String, val sortTime: Long, val customerId: Long?) {
    data class Inv(val id: Long, val title: String, val amount: Double, val dIso: String, val ts: Long, val cId: Long?) :
        GlobalHistoryRow(dIso, ts, cId)
    data class Entry(val id: Long, val custName: String, val type: String, val note: String, val amount: Double, val dIso: String, val ts: Long, val cId: Long) :
        GlobalHistoryRow(dIso, ts, cId)
}

@Composable
fun CustomersScreen(
    viewModel: MainViewModel,
    selectedCustomerId: Long?,
    onSelectCustomer: (Long?) -> Unit,
    onCreateInvoiceForCustomer: (Long) -> Unit,
    onOpenInvoice: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val summaries by viewModel.customerSummaries.collectAsStateWithLifecycle()
    val totals by viewModel.customersTotals.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val ledgerEntries by viewModel.customerLedgerEntries.collectAsStateWithLifecycle()
    val customerDraft by viewModel.customerDraft.collectAsStateWithLifecycle()

    var showUpiQr by remember { mutableStateOf(false) }
    var activePill by remember { mutableStateOf(CustomerPill.CUSTOMERS) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(CustomerSort.RECENT) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(CustomerFilter.ALL) }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var deletingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    if (showUpiQr) {
        UpiQrScreen(
            viewModel = viewModel,
            onBack = { showUpiQr = false },
            modifier = modifier,
        )
        return
    }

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

    val customerMap = remember(summaries) { summaries.associateBy { it.customer.id } }

    val alertCustomers = remember(summaries, settings.alertDaysThreshold, nowMillis) {
        summaries
            .filter { HisabCalculator.isCustomerAlertOverdue(it, settings.alertDaysThreshold, nowMillis) }
            .sortedByDescending { it.balance }
    }

    val allHistory = remember(invoices, ledgerEntries, customerMap) {
        val list = ArrayList<GlobalHistoryRow>(invoices.size + ledgerEntries.size)
        invoices.forEach { inv ->
            list.add(
                GlobalHistoryRow.Inv(
                    id = inv.id,
                    title = "${inv.customerName.ifBlank { "Customer" }} • Invoice #${inv.invoiceNo}",
                    amount = inv.totalAmount,
                    dIso = inv.dateIso,
                    ts = inv.createdAt,
                    cId = inv.customerId,
                )
            )
        }
        ledgerEntries.forEach { e ->
            list.add(
                GlobalHistoryRow.Entry(
                    id = e.id,
                    custName = customerMap[e.customerId]?.customer?.name ?: "Customer",
                    type = e.entryType,
                    note = e.note,
                    amount = e.amount,
                    dIso = e.dateIso,
                    ts = e.createdAt,
                    cId = e.customerId,
                )
            )
        }
        list.sortedWith(compareByDescending<GlobalHistoryRow> { it.dateIso }.thenByDescending { it.sortTime })
    }

    val filteredCustomers = remember(summaries, searchQuery, selectedFilter, sortMode, nowMillis) {
        val base = summaries.filter { s ->
            val fMatch = when (selectedFilter) {
                CustomerFilter.ALL -> true
                CustomerFilter.PENDING -> s.isPending
                CustomerFilter.TODAY -> s.hasTodayActivity
                CustomerFilter.DAYS_30 -> HisabCalculator.isWithinDays(s.lastActivityMillis, 30, nowMillis)
            }
            val qMatch = searchQuery.isBlank() ||
                s.customer.name.contains(searchQuery, ignoreCase = true) ||
                s.customer.mobile.contains(searchQuery, ignoreCase = true) ||
                s.customer.category.contains(searchQuery, ignoreCase = true) ||
                s.recentNote.contains(searchQuery, ignoreCase = true)
            fMatch && qMatch
        }
        when (sortMode) {
            CustomerSort.NAME -> base.sortedBy { it.customer.name.lowercase() }
            CustomerSort.HIGHEST -> base.sortedByDescending { it.balance }
            CustomerSort.RECENT -> base.sortedByDescending { it.lastActivityMillis }
        }
    }

    val c = LocalAppColors.current

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed Header: Title + 3 summary cards (Billed/Received/Pending) + pills + search + filter chips
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.background)
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Header: Title + UPI QR icon button + summary line
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Customers",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.onBackground,
                        )
                        Text(
                            text = "${totals.customerCount} Customers • ${totals.todayCount} Today • ${totals.pendingCount} Pending",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.mutedText,
                        )
                    }
                    Surface(
                        onClick = { showUpiQr = true },
                        shape = RoundedCornerShape(12.dp),
                        color = c.surface,
                        border = BorderStroke(1.dp, c.outline),
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("customers_upi_qr_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = "UPI QR Code", tint = c.primary)
                        }
                    }
                }

                // Three compact cards in one row (~72dp): Billed | Received | Pending
                CustomerSummaryMetricsRow(
                    billed = totals.totalBilled,
                    received = totals.totalReceived,
                    pending = totals.totalPending,
                    testTagPrefix = "customers_summary",
                )

                // Pills: Customers (n) | History (n) | Alerts (n)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CustomerPillButton(
                        label = "Customers (${summaries.size})",
                        selected = activePill == CustomerPill.CUSTOMERS,
                        onClick = { activePill = CustomerPill.CUSTOMERS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("customers_pill_list"),
                    )
                    CustomerPillButton(
                        label = "History (${allHistory.size})",
                        selected = activePill == CustomerPill.HISTORY,
                        onClick = { activePill = CustomerPill.HISTORY },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("customers_pill_history"),
                    )
                    CustomerPillButton(
                        label = "Alerts (${alertCustomers.size})",
                        selected = activePill == CustomerPill.ALERTS,
                        onClick = { activePill = CustomerPill.ALERTS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("customers_pill_alerts"),
                    )
                }

                // Pinned Search + Filter chips when viewing Customers list
                if (activePill == CustomerPill.CUSTOMERS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FlatSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "Search name, phone, note…",
                            testTag = "customers_search_input",
                            modifier = Modifier.weight(1f),
                        )
                        Box {
                            Surface(
                                onClick = { sortMenuOpen = true },
                                shape = RoundedCornerShape(12.dp),
                                color = c.surface,
                                border = BorderStroke(1.dp, c.outline),
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("customers_sort_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.SwapVert, contentDescription = "Sort customers", tint = c.onSurface)
                                }
                            }
                            DropdownMenu(
                                expanded = sortMenuOpen,
                                onDismissRequest = { sortMenuOpen = false },
                            ) {
                                CustomerSort.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (sortMode == option) "✓ ${option.label}" else option.label,
                                                fontWeight = if (sortMode == option) FontWeight.Bold else FontWeight.Normal,
                                            )
                                        },
                                        onClick = {
                                            sortMode = option
                                            sortMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CustomerFilter.entries) { filter ->
                            AppChoiceChip(
                                label = filter.label,
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                modifier = Modifier.testTag("customers_filter_${filter.name.lowercase()}"),
                            )
                        }
                    }
                } else if (activePill == CustomerPill.ALERTS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Pending longer than:", style = MaterialTheme.typography.labelMedium, color = c.mutedText)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(3, 7, 15, 30).forEach { days ->
                                AppChoiceChip(
                                    label = "${days}d",
                                    selected = settings.alertDaysThreshold == days,
                                    onClick = { viewModel.setAlertDaysThreshold(days) },
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = c.outline)

            // Scrollable List ONLY
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (activePill) {
                    CustomerPill.CUSTOMERS -> {
                        if (filteredCustomers.isEmpty()) {
                            item {
                                EmptyPanel(
                                    icon = Icons.Rounded.People,
                                    title = if (summaries.isEmpty()) "No customers yet" else "No matching customers",
                                    description = if (summaries.isEmpty()) {
                                        "Add a customer to create A4 invoices and track their unified credit ledger."
                                    } else {
                                        "Try another search term or switch the filter."
                                    },
                                    actionLabel = if (summaries.isEmpty()) "Add Customer" else null,
                                    onAction = if (summaries.isEmpty()) { { showAddDialog = true } } else null,
                                )
                            }
                        } else {
                            items(filteredCustomers, key = { it.customer.id }) { summary ->
                                CustomerListCard(
                                    summary = summary,
                                    onClick = { onSelectCustomer(summary.customer.id) },
                                    onEdit = { editingCustomer = summary.customer },
                                    onDelete = { deletingCustomer = summary.customer },
                                    onCall = { ReminderHelper.openDialer(context, summary.customer.mobile) },
                                    onWhatsApp = {
                                        val msg = ReminderHelper.customerReminderText(summary, settings.business)
                                        ReminderHelper.openWhatsAppText(context, summary.customer.mobile, msg)
                                    },
                                    onStatementPdf = { viewModel.shareCustomerStatementPdf(context, summary) },
                                )
                            }
                        }
                    }

                    CustomerPill.HISTORY -> {
                        if (allHistory.isEmpty()) {
                            item {
                                EmptyPanel(
                                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                    title = "No customer history yet",
                                    description = "Invoices, You Gave, and You Got entries appear here newest first.",
                                )
                            }
                        } else {
                            items(
                                items = allHistory,
                                key = { row ->
                                    when (row) {
                                        is GlobalHistoryRow.Inv -> "h_inv_${row.id}"
                                        is GlobalHistoryRow.Entry -> "h_ent_${row.id}"
                                    }
                                },
                            ) { row ->
                                when (row) {
                                    is GlobalHistoryRow.Inv -> {
                                        Surface(
                                            onClick = { onOpenInvoice(row.id) },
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
                                                    Text(row.title, style = MaterialTheme.typography.titleSmall, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${row.dIso} • Invoice", style = MaterialTheme.typography.bodySmall, color = c.mutedText)
                                                }
                                                Text(
                                                    text = HisabCalculator.formatInr(row.amount),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                                    color = c.primary,
                                                )
                                            }
                                        }
                                    }
                                    is GlobalHistoryRow.Entry -> {
                                        val isGave = row.type == CustomerEntryType.GAVE
                                        val col = if (isGave) c.danger else c.success
                                        Surface(
                                            onClick = { onSelectCustomer(row.cId) },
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
                                                    Text(row.custName, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                                    Text(
                                                        text = "${row.dIso} • ${row.note.ifBlank { if (isGave) "You Gave" else "You Got" }}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = c.mutedText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = HisabCalculator.formatInr(row.amount),
                                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                                        color = col,
                                                    )
                                                    Text(if (isGave) "You Gave" else "You Got", style = MaterialTheme.typography.labelSmall, color = col)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CustomerPill.ALERTS -> {
                        if (alertCustomers.isEmpty()) {
                            item {
                                EmptyPanel(
                                    icon = Icons.Rounded.NotificationsActive,
                                    title = "No overdue alerts",
                                    description = "Customers pending longer than ${settings.alertDaysThreshold} days appear here for one-tap WhatsApp or SMS reminders.",
                                )
                            }
                        } else {
                            items(alertCustomers, key = { "alert_${it.customer.id}" }) { summary ->
                                val msg = ReminderHelper.customerReminderText(summary, settings.business)
                                Surface(
                                    onClick = { onSelectCustomer(summary.customer.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = c.surface,
                                    border = BorderStroke(1.dp, c.outline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(summary.customer.name, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                                                Text(
                                                    text = "Last activity: ${HisabCalculator.formatMillisDate(summary.lastActivityMillis)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = c.mutedText,
                                                )
                                            }
                                            Text(
                                                text = HisabCalculator.formatInr(summary.balance),
                                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                                color = c.success,
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { ReminderHelper.openWhatsAppText(context, summary.customer.mobile, msg) },
                                                modifier = Modifier.weight(1f).height(44.dp),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, c.outline),
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.success)
                                                Spacer(Modifier.width(6.dp))
                                                Text("WhatsApp", color = c.onSurface)
                                            }
                                            OutlinedButton(
                                                onClick = { ReminderHelper.openSms(context, summary.customer.mobile, msg) },
                                                modifier = Modifier.weight(1f).height(44.dp),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, c.outline),
                                            ) {
                                                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.primary)
                                                Spacer(Modifier.width(6.dp))
                                                Text("SMS", color = c.onSurface)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Action Button: Add Customer
        ExtendedFloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = c.primary,
            contentColor = c.onPrimary,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Add Customer", fontWeight = FontWeight.Bold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("customers_add_fab"),
        )
    }

    if (showAddDialog || editingCustomer != null) {
        val currentEdit = editingCustomer
        AddEditCustomerDialog(
            initial = currentEdit,
            customCategories = settings.customCategories,
            draft = if (currentEdit == null) customerDraft else null,
            onDraftChange = if (currentEdit == null) { { viewModel.saveCustomerDraft(it) } } else null,
            onDiscardDraft = if (currentEdit == null) { { viewModel.clearCustomerDraft(showToast = true) } } else null,
            onAddCustomCategory = { viewModel.addCustomCategory(it) },
            onDismiss = {
                showAddDialog = false
                editingCustomer = null
            },
            onSave = { name, mobile, cat, opening, addr, notes ->
                viewModel.saveCustomer(
                    id = currentEdit?.id ?: 0L,
                    name = name,
                    mobile = mobile,
                    category = cat,
                    openingBalance = opening,
                    address = addr,
                    notes = notes,
                    createdAt = currentEdit?.createdAt ?: System.currentTimeMillis(),
                )
                showAddDialog = false
                editingCustomer = null
            },
        )
    }

    deletingCustomer?.let { cust ->
        ConfirmDialog(
            title = "Delete ${cust.name}?",
            message = "Delete ${cust.name} and their ledger entries? Saved invoices remain safe.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteCustomer(cust)
                deletingCustomer = null
            },
            onDismiss = { deletingCustomer = null },
        )
    }
}

/**
 * Shared compact (~72dp) three-card summary row: Billed | Received | Pending.
 * - Billed: neutral
 * - Received: green
 * - Pending: red when > 0, green when advance (< 0), neutral when settled (0)
 */
@Composable
fun CustomerSummaryMetricsRow(
    billed: Double,
    received: Double,
    pending: Double,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    val pendingColor = when {
        pending > 0.005 -> c.danger
        pending < -0.005 -> c.success
        else -> c.onSurface
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompactMoneySummaryCard(
            label = "Billed",
            amountText = HisabCalculator.formatInr(billed),
            valueColor = c.onSurface,
            borderColor = c.outline,
            containerColor = c.surface,
            testTag = "${testTagPrefix}_billed",
            modifier = Modifier.weight(1f),
        )
        CompactMoneySummaryCard(
            label = "Received",
            amountText = HisabCalculator.formatInr(received),
            valueColor = c.success,
            borderColor = c.success.copy(alpha = 0.45f),
            containerColor = c.success.copy(alpha = if (c.isDark) 0.14f else 0.07f),
            testTag = "${testTagPrefix}_received",
            modifier = Modifier.weight(1f),
        )
        CompactMoneySummaryCard(
            label = "Pending",
            amountText = HisabCalculator.formatSignedInr(pending),
            valueColor = pendingColor,
            borderColor = if (pending > 0.005) c.danger.copy(alpha = 0.55f) else c.outline,
            containerColor = if (pending > 0.005) c.danger.copy(alpha = if (c.isDark) 0.14f else 0.07f) else c.surface,
            testTag = "${testTagPrefix}_pending",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CompactMoneySummaryCard(
    label: String,
    amountText: String,
    valueColor: Color,
    borderColor: Color,
    containerColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    Surface(
        modifier = modifier
            .height(72.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = c.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CustomerPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) c.primary else c.surface,
        border = BorderStroke(1.dp, if (selected) c.primary else c.outline),
        modifier = modifier.height(42.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) c.onPrimary else c.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CustomerListCard(
    summary: CustomerSummary,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onStatementPdf: () -> Unit,
) {
    val c = LocalAppColors.current
    var menuOpen by remember { mutableStateOf(false) }

    val avatarColor = PartyAvatarColors[(summary.customer.id.toInt().and(0x7FFFFFFF)) % PartyAvatarColors.size]
    val initial = summary.customer.name.trim().firstOrNull()?.uppercase() ?: "?"
    val statusColor = when {
        summary.isPending -> c.success
        summary.isAdvance -> c.primary
        else -> c.mutedText
    }
    val statusLabel = when {
        summary.isPending -> "To Receive"
        summary.isAdvance -> "Advance"
        else -> "Settled"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_card_${summary.customer.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(avatarColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.customer.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(summary.customer.mobile, summary.customer.category).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (summary.recentNote.isNotBlank()) {
                    Text(
                        text = summary.recentNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = HisabCalculator.formatInr(summary.absoluteBalance),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = statusColor,
                )
                Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = statusColor)
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Customer options", tint = c.mutedText)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { menuOpen = false; onEdit() })
                    DropdownMenuItem(text = { Text("Call") }, onClick = { menuOpen = false; onCall() })
                    DropdownMenuItem(text = { Text("WhatsApp reminder") }, onClick = { menuOpen = false; onWhatsApp() })
                    DropdownMenuItem(text = { Text("Statement PDF") }, onClick = { menuOpen = false; onStatementPdf() })
                    DropdownMenuItem(
                        text = { Text("Delete", color = c.danger) },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        }
    }
}
