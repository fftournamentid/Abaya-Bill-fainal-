package com.example.ui.screens.hisab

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import com.example.data.local.HisabBalanceKind
import com.example.data.local.HisabCalculator
import com.example.data.local.HisabEntryType
import com.example.data.local.HisabPartyEntity
import com.example.data.local.HisabPartySummary
import com.example.data.local.PartyType
import com.example.ui.MainViewModel
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyPanel
import com.example.ui.components.FlatSearchBar
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PartyAvatarColors
import com.example.util.ReminderHelper
import kotlinx.coroutines.delay

private enum class HisabPill { PARTIES, HISTORY, ALERTS }
private enum class HisabSort(val label: String) {
    RECENT("Recent activity"),
    HIGHEST("Highest amount"),
    NAME("Name (A-Z)"),
}
private enum class HisabFilter(val label: String) {
    ALL("All"),
    CUSTOMERS("Customers"),
    SUPPLIERS("Suppliers"),
    PENDING("Pending"),
    TODAY("Today"),
    DAYS_30("30 Days"),
}
private enum class HistoryRange(val label: String, val days: Int?) {
    ALL("All Time", null),
    TODAY("Today", 1),
    WEEK("7 Days", 7),
    MONTH("30 Days", 30),
}

@Composable
fun MyHisabScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val summaries by viewModel.hisabPartySummaries.collectAsStateWithLifecycle()
    val totals by viewModel.hisabTotals.collectAsStateWithLifecycle()
    val entries by viewModel.hisabEntries.collectAsStateWithLifecycle()

    var activePill by remember { mutableStateOf(HisabPill.PARTIES) }
    var selectedPartyId by remember { mutableStateOf<Long?>(null) }
    var showUpiQrScreen by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(HisabSort.RECENT) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(HisabFilter.ALL) }

    // History filters
    var historyRange by remember { mutableStateOf(HistoryRange.ALL) }
    var historyPartyFilterId by remember { mutableStateOf<Long?>(null) }

    // Dialogs
    var showAddPartyDialog by remember { mutableStateOf(false) }
    var editingParty by remember { mutableStateOf<HisabPartyEntity?>(null) }
    var deletingParty by remember { mutableStateOf<HisabPartyEntity?>(null) }

    // Live ticking clock for header summary bar
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    if (showUpiQrScreen) {
        UpiQrScreen(
            viewModel = viewModel,
            onBack = { showUpiQrScreen = false },
            modifier = modifier,
        )
        return
    }

    selectedPartyId?.let { pid ->
        HisabPartyLedgerScreen(
            partyId = pid,
            viewModel = viewModel,
            onBack = { selectedPartyId = null },
            modifier = modifier,
        )
        return
    }

    val alertParties = remember(summaries, settings.alertDaysThreshold, nowMillis) {
        summaries.filter { HisabCalculator.isAlertOverdue(it, settings.alertDaysThreshold, nowMillis) }
            .sortedByDescending { it.displayAmount }
    }

    val filteredParties = remember(summaries, searchQuery, selectedFilter, sortMode, nowMillis) {
        val base = summaries.filter { s ->
            val fMatch = when (selectedFilter) {
                HisabFilter.ALL -> true
                HisabFilter.CUSTOMERS -> s.party.partyType == PartyType.CUSTOMER
                HisabFilter.SUPPLIERS -> s.party.partyType == PartyType.SUPPLIER
                HisabFilter.PENDING -> s.kind != HisabBalanceKind.SETTLED
                HisabFilter.TODAY -> s.hasTodayEntry
                HisabFilter.DAYS_30 -> HisabCalculator.isWithinDays(s.lastActivityMillis, 30, nowMillis)
            }
            val qMatch = searchQuery.isBlank() ||
                s.party.name.contains(searchQuery, ignoreCase = true) ||
                s.party.mobile.contains(searchQuery, ignoreCase = true) ||
                s.party.category.contains(searchQuery, ignoreCase = true) ||
                s.lastNote.contains(searchQuery, ignoreCase = true)
            fMatch && qMatch
        }
        when (sortMode) {
            HisabSort.NAME -> base.sortedBy { it.party.name.lowercase() }
            HisabSort.HIGHEST -> base.sortedByDescending { it.displayAmount }
            HisabSort.RECENT -> base.sortedByDescending { it.lastActivityMillis }
        }
    }

    val partyMap = remember(summaries) { summaries.associateBy { it.party.id } }
    val c = LocalAppColors.current

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header: My Hisab + subtitle + Import + QR button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My Hisab",
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.onBackground,
                        )
                        Text(
                            text = "Digital Credit Ledger & Offline Statements",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mutedText,
                        )
                    }
                    IconButton(
                        onClick = { viewModel.importBillingCustomersToHisab() },
                        modifier = Modifier.testTag("hisab_import_billing_button"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Import from billing customers", tint = c.onBackground)
                    }
                    Surface(
                        onClick = { showUpiQrScreen = true },
                        shape = RoundedCornerShape(12.dp),
                        color = c.surface,
                        border = BorderStroke(1.dp, c.outline),
                        modifier = Modifier.testTag("hisab_qr_button"),
                    ) {
                        Box(modifier = Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = "UPI QR Code", tint = c.primary, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }

            // Summary line: "N Parties • N Today • N Pending" + live date & time
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${totals.partyCount} Parties • ${totals.todayCount} Today • ${totals.pendingCount} Pending",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.mutedText,
                    )
                    Text(
                        text = HisabCalculator.formatLiveHeaderDateTime(nowMillis),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = c.mutedText,
                    )
                }
            }

            // Two Side-by-Side Cards: Receivable (लेने हैं) Green | Payable (देने हैं) Red
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hisab_receivable_card"),
                        shape = RoundedCornerShape(14.dp),
                        color = c.success.copy(alpha = if (c.isDark) 0.16f else 0.11f),
                        border = BorderStroke(1.2.dp, c.success.copy(alpha = 0.5f)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Receivable (लेने हैं)",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.success,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = HisabCalculator.formatInr(totals.totalReceivable),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = c.success,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hisab_payable_card"),
                        shape = RoundedCornerShape(14.dp),
                        color = c.danger.copy(alpha = if (c.isDark) 0.16f else 0.11f),
                        border = BorderStroke(1.2.dp, c.danger.copy(alpha = 0.5f)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Payable (देने हैं)",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.danger,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = HisabCalculator.formatInr(totals.totalPayable),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = c.danger,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Three Pills: Parties (n) | History (n) | Alerts (n)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HisabPillButton(
                        label = "Parties (${summaries.size})",
                        selected = activePill == HisabPill.PARTIES,
                        onClick = { activePill = HisabPill.PARTIES },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hisab_pill_parties"),
                    )
                    HisabPillButton(
                        label = "History (${entries.size})",
                        selected = activePill == HisabPill.HISTORY,
                        onClick = { activePill = HisabPill.HISTORY },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hisab_pill_history"),
                    )
                    HisabPillButton(
                        label = "Alerts (${alertParties.size})",
                        selected = activePill == HisabPill.ALERTS,
                        onClick = { activePill = HisabPill.ALERTS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hisab_pill_alerts"),
                    )
                }
            }

            when (activePill) {
                HisabPill.PARTIES -> {
                    // Search bar + Sort icon
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FlatSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = "Search name, phone, note…",
                                testTag = "hisab_search_input",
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
                                        .testTag("hisab_sort_button"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.SwapVert, contentDescription = "Sort parties", tint = c.onSurface)
                                    }
                                }
                                DropdownMenu(
                                    expanded = sortMenuOpen,
                                    onDismissRequest = { sortMenuOpen = false },
                                ) {
                                    HisabSort.entries.forEach { option ->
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
                    }

                    // Filter chips: All, Customers, Suppliers, Pending, Today, 30 Days
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(HisabFilter.entries) { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    label = { Text(filter.label) },
                                    modifier = Modifier.testTag("hisab_filter_${filter.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    if (filteredParties.isEmpty()) {
                        item {
                            EmptyPanel(
                                icon = Icons.Rounded.People,
                                title = if (summaries.isEmpty()) "No parties in My Hisab yet" else "No matching parties",
                                description = if (summaries.isEmpty()) {
                                    "Tap Add Customer below to start tracking credits, payments, and offline statements."
                                } else {
                                    "Try clearing your search or choosing a different filter chip."
                                },
                                actionLabel = if (summaries.isEmpty()) "Add Customer" else null,
                                onAction = if (summaries.isEmpty()) { { showAddPartyDialog = true } } else null,
                            )
                        }
                    } else {
                        items(filteredParties, key = { it.party.id }) { summary ->
                            HisabPartyCard(
                                summary = summary,
                                onClick = { selectedPartyId = summary.party.id },
                                onEdit = { editingParty = summary.party },
                                onDelete = { deletingParty = summary.party },
                                onCall = { ReminderHelper.openDialer(context, summary.party.mobile) },
                                onWhatsApp = {
                                    val msg = ReminderHelper.hisabReminderText(summary, settings.business)
                                    ReminderHelper.openWhatsAppText(context, summary.party.mobile, msg)
                                },
                                onStatementPdf = { viewModel.shareHisabStatementPdf(context, summary) },
                            )
                        }
                    }
                }

                HisabPill.HISTORY -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(HistoryRange.entries) { r ->
                                FilterChip(
                                    selected = historyRange == r,
                                    onClick = { historyRange = r },
                                    label = { Text(r.label) },
                                )
                            }
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = historyPartyFilterId == null,
                                    onClick = { historyPartyFilterId = null },
                                    label = { Text("All Parties") },
                                )
                            }
                            items(summaries, key = { "hp_${it.party.id}" }) { s ->
                                FilterChip(
                                    selected = historyPartyFilterId == s.party.id,
                                    onClick = { historyPartyFilterId = s.party.id },
                                    label = { Text(s.party.name) },
                                )
                            }
                        }
                    }

                    val filteredHistory = entries.filter { e ->
                        val pOk = historyPartyFilterId == null || e.partyId == historyPartyFilterId
                        val dOk = historyRange.days == null || HisabCalculator.isWithinDays(e.dateMillis, historyRange.days!!, nowMillis)
                        pOk && dOk
                    }

                    if (filteredHistory.isEmpty()) {
                        item {
                            EmptyPanel(
                                icon = Icons.Rounded.ReceiptLong,
                                title = "No ledger history",
                                description = "All You Gave and You Got entries across parties will appear here newest first.",
                            )
                        }
                    } else {
                        items(filteredHistory, key = { "he_${it.id}" }) { e ->
                            val partyName = partyMap[e.partyId]?.party?.name ?: "Party"
                            val isGave = e.entryType == HisabEntryType.GAVE
                            val col = if (isGave) c.danger else c.success
                            Surface(
                                onClick = { selectedPartyId = e.partyId },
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
                                        Text(partyName, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                        Text(
                                            text = "${e.dateIso} • ${e.note.ifBlank { if (isGave) "You Gave" else "You Got" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = HisabCalculator.formatInr(e.amount),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = col,
                                        )
                                        Text(
                                            text = if (isGave) "You Gave" else "You Got",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = col,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HisabPill.ALERTS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Pending older than:",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.mutedText,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(3, 7, 15, 30).forEach { days ->
                                    FilterChip(
                                        selected = settings.alertDaysThreshold == days,
                                        onClick = { viewModel.setAlertDaysThreshold(days) },
                                        label = { Text("${days}d") },
                                    )
                                }
                            }
                        }
                    }

                    if (alertParties.isEmpty()) {
                        item {
                            EmptyPanel(
                                icon = Icons.Rounded.NotificationsActive,
                                title = "No overdue alerts",
                                description = "Parties with a pending balance older than ${settings.alertDaysThreshold} days appear here with one-tap WhatsApp & SMS reminders.",
                            )
                        }
                    } else {
                        items(alertParties, key = { "alert_${it.party.id}" }) { summary ->
                            val balColor = if (summary.kind == HisabBalanceKind.TO_RECEIVE) c.success else c.danger
                            val msg = ReminderHelper.hisabReminderText(summary, settings.business)
                            Surface(
                                onClick = { selectedPartyId = summary.party.id },
                                shape = RoundedCornerShape(14.dp),
                                color = c.surface,
                                border = BorderStroke(1.dp, c.outline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(summary.party.name, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                                            Text(
                                                text = "Last activity: ${HisabCalculator.formatMillisDate(summary.lastActivityMillis)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.mutedText,
                                            )
                                        }
                                        Text(
                                            text = HisabCalculator.formatInr(summary.displayAmount),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = balColor,
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { ReminderHelper.openWhatsAppText(context, summary.party.mobile, msg) },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("WhatsApp")
                                        }
                                        OutlinedButton(
                                            onClick = { ReminderHelper.openSms(context, summary.party.mobile, msg) },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("SMS")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Green Floating Action Button: Add Customer
        ExtendedFloatingActionButton(
            onClick = { showAddPartyDialog = true },
            containerColor = c.success,
            contentColor = c.onSuccess,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Add Customer", fontWeight = FontWeight.Bold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("hisab_add_customer_fab"),
        )
    }

    if (showAddPartyDialog || editingParty != null) {
        val currentEdit = editingParty
        AddHisabPartyDialog(
            initial = currentEdit,
            customCategories = settings.customCategories,
            onAddCustomCategory = { viewModel.addCustomCategory(it) },
            onDismiss = {
                showAddPartyDialog = false
                editingParty = null
            },
            onSave = { name, type, mobile, cat, opening, addr, notes ->
                viewModel.saveHisabParty(
                    id = currentEdit?.id ?: 0L,
                    name = name,
                    partyType = type,
                    mobile = mobile,
                    category = cat,
                    openingBalance = opening,
                    address = addr,
                    notes = notes,
                )
                showAddPartyDialog = false
                editingParty = null
            },
        )
    }

    deletingParty?.let { party ->
        ConfirmDialog(
            title = "Delete ${party.name}?",
            message = "This permanently deletes ${party.name} and all their entries from My Hisab.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteHisabParty(party)
                deletingParty = null
            },
            onDismiss = { deletingParty = null },
        )
    }
}

@Composable
private fun HisabPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) c.primary else c.surface,
        border = BorderStroke(1.dp, if (selected) c.primary else c.outline),
        modifier = modifier.height(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) c.onPrimary else c.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HisabPartyCard(
    summary: HisabPartySummary,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onStatementPdf: () -> Unit,
) {
    val c = LocalAppColors.current
    var menuOpen by remember { mutableStateOf(false) }

    val avatarColor = PartyAvatarColors[(summary.party.id.toInt().and(0x7FFFFFFF)) % PartyAvatarColors.size]
    val initial = summary.party.name.trim().firstOrNull()?.uppercase() ?: "?"
    val statusColor = when (summary.kind) {
        HisabBalanceKind.TO_RECEIVE -> c.success
        HisabBalanceKind.TO_PAY -> c.danger
        HisabBalanceKind.SETTLED -> c.mutedText
    }
    val statusLabel = when (summary.kind) {
        HisabBalanceKind.TO_RECEIVE -> "To Receive"
        HisabBalanceKind.TO_PAY -> "To Pay"
        HisabBalanceKind.SETTLED -> "Settled"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hisab_party_card_${summary.party.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 10.dp),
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
                        text = summary.party.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${summary.party.mobile} • ${summary.party.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = summary.lastNote.ifBlank { "No entries yet" },
                        style = MaterialTheme.typography.labelSmall,
                        color = c.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = HisabCalculator.formatInr(summary.displayAmount),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = statusColor,
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Party options", tint = c.mutedText)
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
            // Thin colored line at bottom of card (per My Hisab screenshot spec)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(statusColor)
            )
        }
    }
}
