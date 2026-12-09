package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DesignPerformanceRow
import com.example.data.local.HisabCalculator
import com.example.data.local.PerformanceCalculator
import com.example.data.local.PerformanceDateFilter
import com.example.data.local.PerformanceEntryEntity
import com.example.data.local.PerformanceEntryType
import com.example.ui.MainViewModel
import com.example.ui.components.AppChoiceChip
import com.example.ui.components.AppPrimaryButton
import com.example.ui.components.AppTextField
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyPanel
import com.example.ui.components.FlatCard
import com.example.ui.components.showIsoDatePicker
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily

private enum class PerformanceFormTab(
    val type: String,
    val label: String,
    val prompt: String,
    val subHint: String,
) {
    CUTTING(
        type = PerformanceEntryType.CUT,
        label = "Cutting",
        prompt = "How many pieces did you cut?",
        subHint = "Track fabric pieces cut today",
    ),
    READY(
        type = PerformanceEntryType.READY,
        label = "Ready",
        prompt = "How many pieces are finished and ready?",
        subHint = "Adds to factory stock",
    ),
    SOLD_LOCALLY(
        type = PerformanceEntryType.SOLD,
        label = "Sold locally",
        prompt = "Pieces sold from the shop without an invoice",
        subHint = "Deducts from factory stock without changing invoice Total sales",
    ),
}

private enum class MyPerformanceTab(val label: String) {
    OVERVIEW("Overview"),
    BY_DESIGN("By design"),
    HISTORY("History"),
}

private enum class HistoryTypeFilter(val label: String, val type: String?) {
    ALL("All", null),
    CUTTING("Cutting", PerformanceEntryType.CUT),
    READY("Ready", PerformanceEntryType.READY),
    SOLD("Sold", PerformanceEntryType.SOLD),
}

/**
 * Full-screen Add / Edit Performance form with pinned 3-tab row:
 * Cutting | Ready | Sold locally
 */
@Composable
fun AddPerformanceScreen(
    viewModel: MainViewModel,
    editingEntry: PerformanceEntryEntity?,
    initialType: String = PerformanceEntryType.CUT,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val suggestions by viewModel.performanceDesignSuggestions.collectAsStateWithLifecycle()

    val startTab = remember(editingEntry?.id, initialType) {
        val t = editingEntry?.type ?: initialType
        PerformanceFormTab.entries.firstOrNull { it.type == t } ?: PerformanceFormTab.CUTTING
    }

    var activeTab by remember(editingEntry?.id, initialType) { mutableStateOf(startTab) }
    var design by remember(editingEntry?.id) { mutableStateOf(editingEntry?.design ?: "") }
    var piecesText by remember(editingEntry?.id) {
        mutableStateOf(
            editingEntry?.let { HisabCalculator.formatQty(it.pieces) } ?: ""
        )
    }
    var dateIso by remember(editingEntry?.id) {
        mutableStateOf(editingEntry?.dateIso ?: HisabCalculator.todayIso())
    }
    var note by remember(editingEntry?.id) { mutableStateOf(editingEntry?.note ?: "") }
    var customerName by remember(editingEntry?.id) { mutableStateOf(editingEntry?.customerName ?: "") }
    var amountText by remember(editingEntry?.id) {
        mutableStateOf(
            if (editingEntry != null && editingEntry.amount > 0.0) {
                HisabCalculator.formatQty(editingEntry.amount)
            } else {
                ""
            }
        )
    }
    var submittedOnce by remember { mutableStateOf(false) }

    val matchingSuggestions = remember(suggestions, design) {
        val q = design.trim()
        if (q.isEmpty()) suggestions.take(12)
        else suggestions.filter {
            it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = true)
        }.take(10)
    }

    val parsedPieces = piecesText.trim().toDoubleOrNull() ?: 0.0
    val designError = if (submittedOnce && design.trim().isBlank()) "Enter a design or piece name" else null
    val piecesError = if (submittedOnce && parsedPieces <= 0.0) "Enter pieces greater than 0" else null

    fun submit(addAnother: Boolean) {
        submittedOnce = true
        if (design.trim().isBlank() || parsedPieces <= 0.0) return
        val amt = amountText.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        viewModel.savePerformanceEntry(
            id = editingEntry?.id ?: 0L,
            type = activeTab.type,
            design = design.trim(),
            pieces = parsedPieces,
            dateIso = dateIso,
            note = note.trim(),
            customerName = if (activeTab == PerformanceFormTab.SOLD_LOCALLY) customerName.trim() else "",
            amount = if (activeTab == PerformanceFormTab.SOLD_LOCALLY) amt else 0.0,
            createdAt = editingEntry?.createdAt ?: System.currentTimeMillis(),
            onSaved = {
                if (addAnother) {
                    design = ""
                    piecesText = ""
                    note = ""
                    customerName = ""
                    amountText = ""
                    submittedOnce = false
                } else {
                    onBack()
                }
            },
        )
    }

    val c = LocalAppColors.current

    // Fixed Header (Top bar + Pinned 3-tab row) + Scrollable Form Body
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.background)
                .padding(bottom = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("add_performance_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = c.onBackground,
                    )
                }
                Text(
                    text = if (editingEntry == null) "Add Performance" else "Edit Performance",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.onBackground,
                    modifier = Modifier.weight(1f),
                )
            }

            // Pinned 3-tab row: Cutting | Ready | Sold locally
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("add_performance_tab_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PerformanceFormTab.entries.forEach { tab ->
                    PerformanceTabButton(
                        label = tab.label,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        testTag = "add_performance_tab_${tab.name.lowercase()}",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        HorizontalDivider(color = c.outline)

        // Scrollable Form Content ONLY
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                FlatCard(
                    containerColor = c.primary.copy(alpha = if (c.isDark) 0.14f else 0.08f),
                    borderColor = c.primary.copy(alpha = 0.4f),
                ) {
                    Text(
                        text = activeTab.prompt,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = activeTab.subHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mutedText,
                    )
                }
            }

            item {
                AppTextField(
                    label = "Design / piece name",
                    value = design,
                    onValueChange = { design = it },
                    placeholder = "e.g. Dubai Abaya, Kaftan Black",
                    required = true,
                    errorText = designError,
                    testTag = "add_performance_design_input",
                )
            }

            if (matchingSuggestions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Suggested designs",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.mutedText,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(matchingSuggestions) { sug ->
                                AppChoiceChip(
                                    label = sug,
                                    selected = false,
                                    onClick = { design = sug },
                                )
                            }
                        }
                    }
                }
            }

            item {
                AppTextField(
                    label = "Pieces",
                    value = piecesText,
                    onValueChange = { raw ->
                        piecesText = raw.filter { it.isDigit() || it == '.' }
                    },
                    placeholder = "e.g. 25",
                    required = true,
                    errorText = piecesError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    testTag = "add_performance_pieces_input",
                )
            }

            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Date",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.onSurface,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    Surface(
                        onClick = { showIsoDatePicker(context, dateIso) { picked -> dateIso = picked } },
                        shape = RoundedCornerShape(12.dp),
                        color = c.surface,
                        border = BorderStroke(1.dp, c.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 54.dp)
                            .testTag("add_performance_date_picker"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${HisabCalculator.formatDateDisplay(dateIso)} ($dateIso)",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = c.onSurface,
                            )
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = "Pick date",
                                tint = c.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (activeTab == PerformanceFormTab.SOLD_LOCALLY) {
                item {
                    AppTextField(
                        label = "Customer name (optional)",
                        value = customerName,
                        onValueChange = { customerName = it },
                        placeholder = "Walk-in buyer or shop name",
                        testTag = "add_performance_customer_input",
                    )
                }
                item {
                    AppTextField(
                        label = "Amount ₹ (optional)",
                        value = amountText,
                        onValueChange = { raw ->
                            amountText = raw.filter { it.isDigit() || it == '.' }
                        },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        testTag = "add_performance_amount_input",
                    )
                }
            }

            item {
                AppTextField(
                    label = "Note (optional)",
                    value = note,
                    onValueChange = { note = it },
                    placeholder = "Any remarks",
                    singleLine = false,
                    testTag = "add_performance_note_input",
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppPrimaryButton(
                        text = if (editingEntry == null) "Save" else "Save changes",
                        onClick = { submit(addAnother = false) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_performance_save_button"),
                    )
                    if (editingEntry == null) {
                        OutlinedButton(
                            onClick = { submit(addAnother = true) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, c.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_performance_save_another_button"),
                        ) {
                            Text(
                                text = "Save and add another",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen My Performance dashboard with fixed top header (date filter chips + 3 tabs)
 * and scrollable tab content: Overview | By design | History.
 */
@Composable
fun MyPerformanceScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onAddNew: () -> Unit,
    onEditEntry: (PerformanceEntryEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val entries by viewModel.performanceEntries.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()

    var dateFilter by remember { mutableStateOf(PerformanceDateFilter.THIS_MONTH) }
    var activeTab by remember { mutableStateOf(MyPerformanceTab.OVERVIEW) }
    var historyTypeFilter by remember { mutableStateOf(HistoryTypeFilter.ALL) }
    var deletingEntry by remember { mutableStateOf<PerformanceEntryEntity?>(null) }

    val report = remember(entries, invoices, dateFilter) {
        PerformanceCalculator.calculateReport(
            entries = entries,
            invoices = invoices,
            filter = dateFilter,
            todayIso = HisabCalculator.todayIso(),
        )
    }

    val filteredHistory = remember(report.filteredEntries, historyTypeFilter) {
        val targetType = historyTypeFilter.type
        if (targetType == null) report.filteredEntries
        else report.filteredEntries.filter { it.type == targetType }
    }

    val c = LocalAppColors.current

    // Fixed Top Header (Back bar + Date chips + 3 tabs) + Scrollable Tab Content ONLY
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.background)
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
                        .testTag("my_performance_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = c.onBackground,
                    )
                }
                Text(
                    text = "My Performance",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.onBackground,
                    modifier = Modifier.weight(1f),
                )
            }

            // Pinned Date Filter Chips: Today | This week | This month | All
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("my_performance_date_chips"),
            ) {
                items(PerformanceDateFilter.entries) { filter ->
                    AppChoiceChip(
                        label = filter.label,
                        selected = dateFilter == filter,
                        onClick = { dateFilter = filter },
                        modifier = Modifier.testTag("my_performance_date_${filter.name.lowercase()}"),
                    )
                }
            }

            // Pinned 3-Tab Row: Overview | By design | History
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("my_performance_tab_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MyPerformanceTab.entries.forEach { tab ->
                    PerformanceTabButton(
                        label = tab.label,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        testTag = "my_performance_tab_${tab.name.lowercase()}",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        HorizontalDivider(color = c.outline)

        // Scrollable Tab Content ONLY
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activeTab) {
                MyPerformanceTab.OVERVIEW -> {
                    if (report.hasNegativeStock) {
                        item { NegativeStockWarningBanner() }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PerformanceStatCard(
                                label = "Cut",
                                value = HisabCalculator.formatQty(report.totalCut),
                                subtitle = "Pieces cut",
                                accentColor = c.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("perf_overview_cut"),
                            )
                            PerformanceStatCard(
                                label = "Made",
                                value = HisabCalculator.formatQty(report.totalMade),
                                subtitle = "Ready pieces",
                                accentColor = c.success,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("perf_overview_made"),
                            )
                        }
                    }
                    item {
                        PerformanceStatCard(
                            label = "Sold",
                            value = HisabCalculator.formatQty(report.totalSold),
                            subtitle = "Invoices: ${HisabCalculator.formatQty(report.soldFromInvoices)}  •  Sold locally: ${HisabCalculator.formatQty(report.soldLocally)}",
                            accentColor = c.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("perf_overview_sold"),
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val stockNeg = report.inStock < -0.005
                            PerformanceStatCard(
                                label = "In stock",
                                value = formatSignedQty(report.inStock),
                                subtitle = if (stockNeg) "Stock is negative, check entries" else "Made − Sold",
                                accentColor = if (stockNeg) c.danger else c.success,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("perf_overview_in_stock"),
                            )
                            PerformanceStatCard(
                                label = "In progress",
                                value = HisabCalculator.formatQty(report.inProgress),
                                subtitle = "Cut − Made (min 0)",
                                accentColor = c.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("perf_overview_in_progress"),
                            )
                        }
                    }
                }

                MyPerformanceTab.BY_DESIGN -> {
                    if (report.hasNegativeStock) {
                        item { NegativeStockWarningBanner() }
                    }
                    if (report.byDesign.isEmpty()) {
                        item {
                            EmptyPanel(
                                icon = Icons.Rounded.Inventory2,
                                title = "No design data yet",
                                description = "Add Cutting, Ready, or Sold locally entries or create invoices to see per-design stock.",
                                actionLabel = "Add Performance",
                                onAction = onAddNew,
                            )
                        }
                    } else {
                        item {
                            DesignTableHeader()
                        }
                        items(report.byDesign, key = { it.designKey }) { row ->
                            DesignTableRow(row = row)
                        }
                    }
                }

                MyPerformanceTab.HISTORY -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(HistoryTypeFilter.entries) { f ->
                                AppChoiceChip(
                                    label = f.label,
                                    selected = historyTypeFilter == f,
                                    onClick = { historyTypeFilter = f },
                                    modifier = Modifier.testTag("perf_history_filter_${f.name.lowercase()}"),
                                )
                            }
                        }
                    }
                    if (filteredHistory.isEmpty()) {
                        item {
                            EmptyPanel(
                                icon = Icons.Rounded.Insights,
                                title = "No entries in this period",
                                description = "Switch the date filter or add a Cutting, Ready, or Sold locally entry.",
                                actionLabel = "Add Performance",
                                onAction = onAddNew,
                            )
                        }
                    } else {
                        items(filteredHistory, key = { it.id }) { entry ->
                            PerformanceHistoryCard(
                                entry = entry,
                                onEdit = { onEditEntry(entry) },
                                onDelete = { deletingEntry = entry },
                            )
                        }
                    }
                }
            }
        }
    }

    deletingEntry?.let { entry ->
        ConfirmDialog(
            title = "Delete Entry?",
            message = "Delete ${entry.design} (${HisabCalculator.formatQty(entry.pieces)} pcs)? Performance totals will update immediately.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deletePerformanceEntry(entry.id)
                deletingEntry = null
            },
            onDismiss = { deletingEntry = null },
        )
    }
}

@Composable
private fun PerformanceTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) c.primary else c.surface,
        border = BorderStroke(1.dp, if (selected) c.primary else c.outline),
        modifier = modifier
            .height(42.dp)
            .testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) c.onPrimary else c.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PerformanceStatCard(
    label: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = c.mutedText,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (accentColor == c.danger) c.danger else c.mutedText,
            )
        }
    }
}

@Composable
private fun NegativeStockWarningBanner() {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.danger.copy(alpha = if (c.isDark) 0.18f else 0.10f),
        border = BorderStroke(1.dp, c.danger.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perf_negative_stock_warning"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "Negative stock warning",
                tint = c.danger,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Stock is negative, check entries",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = c.danger,
            )
        }
    }
}

@Composable
private fun DesignTableHeader() {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Design",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = c.mutedText,
                modifier = Modifier.weight(2.2f),
            )
            TableNumberHeader("Cut", Modifier.weight(1f))
            TableNumberHeader("Made", Modifier.weight(1f))
            TableNumberHeader("Sold", Modifier.weight(1f))
            TableNumberHeader("Stock", Modifier.weight(1.1f))
        }
    }
}

@Composable
private fun TableNumberHeader(text: String, modifier: Modifier) {
    val c = LocalAppColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = c.mutedText,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
private fun DesignTableRow(row: DesignPerformanceRow) {
    val c = LocalAppColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = c.surface,
        border = BorderStroke(1.dp, if (row.isNegativeStock) c.danger.copy(alpha = 0.5f) else c.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = row.displayName,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = c.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(2.2f),
            )
            TableNumberCell(HisabCalculator.formatQty(row.cut), c.onSurface, Modifier.weight(1f))
            TableNumberCell(HisabCalculator.formatQty(row.made), c.success, Modifier.weight(1f))
            TableNumberCell(HisabCalculator.formatQty(row.sold), c.primary, Modifier.weight(1f))
            TableNumberCell(
                text = formatSignedQty(row.inStock),
                color = if (row.isNegativeStock) c.danger else c.onSurface,
                modifier = Modifier.weight(1.1f),
                bold = true,
            )
        }
    }
}

@Composable
private fun TableNumberCell(
    text: String,
    color: Color,
    modifier: Modifier,
    bold: Boolean = false,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = MonoFontFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        ),
        color = color,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
private fun PerformanceHistoryCard(
    entry: PerformanceEntryEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalAppColors.current
    val (badgeLabel, badgeColor, icon) = when (entry.type) {
        PerformanceEntryType.CUT -> Triple("Cutting", c.onSurface, Icons.Rounded.ContentCut)
        PerformanceEntryType.READY -> Triple("Ready", c.success, Icons.Rounded.Checkroom)
        else -> Triple("Sold locally", c.primary, Icons.Rounded.Storefront)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perf_history_item_${entry.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(14.dp))
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeColor,
                    )
                    Text(
                        text = "• ${HisabCalculator.formatDateDisplay(entry.dateIso)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.mutedText,
                    )
                }
                Text(
                    text = entry.design,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val extraParts = buildList {
                    if (entry.customerName.isNotBlank()) add(entry.customerName)
                    if (entry.amount > 0.0) add(HisabCalculator.formatInr(entry.amount))
                    if (entry.note.isNotBlank()) add(entry.note)
                }
                if (extraParts.isNotEmpty()) {
                    Text(
                        text = extraParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = "${HisabCalculator.formatQty(entry.pieces)} pcs",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = badgeColor,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            IconButton(
                onClick = onEdit,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("perf_history_edit_${entry.id}"),
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit entry", tint = c.mutedText, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("perf_history_delete_${entry.id}"),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete entry", tint = c.danger, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun formatSignedQty(qty: Double): String {
    val rounded = HisabCalculator.normalizeZero(qty)
    val absStr = HisabCalculator.formatQty(kotlin.math.abs(rounded))
    return if (rounded < -0.005) "−$absStr" else absStr
}
