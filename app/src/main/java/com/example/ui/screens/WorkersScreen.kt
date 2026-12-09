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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.HisabCalculator
import com.example.data.local.WorkerEntity
import com.example.data.local.WorkerSummary
import com.example.ui.MainViewModel
import com.example.ui.components.AppChoiceChip
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyPanel
import com.example.ui.components.FlatCard
import com.example.ui.components.FlatSearchBar
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily

private enum class WorkerFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    TODAY("Today"),
}

@Composable
fun WorkersScreen(
    viewModel: MainViewModel,
    onAddWorker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val summaries by viewModel.workerSummaries.collectAsStateWithLifecycle()
    val totals by viewModel.workersTotals.collectAsStateWithLifecycle()
    val pieceSuggestions by viewModel.pieceNameSuggestions.collectAsStateWithLifecycle()

    var selectedWorkerId by remember { mutableStateOf<Long?>(null) }
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(WorkerFilter.ALL) }

    var editingWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var deletingWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var quickWorkWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var quickPaymentWorker by remember { mutableStateOf<WorkerEntity?>(null) }

    selectedWorkerId?.let { wid ->
        WorkerDetailScreen(
            workerId = wid,
            viewModel = viewModel,
            onBack = { selectedWorkerId = null },
            modifier = modifier,
        )
        return
    }

    val filteredWorkers = remember(summaries, search, filter) {
        val q = search.trim().lowercase()
        summaries.filter { s ->
            val matchesQuery = q.isEmpty() ||
                s.worker.name.lowercase().contains(q) ||
                s.worker.role.lowercase().contains(q) ||
                s.worker.phone.lowercase().contains(q)
            val matchesFilter = when (filter) {
                WorkerFilter.ALL -> true
                WorkerFilter.PENDING -> s.isPending
                WorkerFilter.TODAY -> s.hasTodayActivity
            }
            matchesQuery && matchesFilter
        }.sortedByDescending { it.balanceToPay }
    }

    val c = LocalAppColors.current

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "Workers",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.onBackground,
                )
            }

            // Two Summary Cards: To pay | Paid this month
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlatCard(
                        modifier = Modifier.weight(1f),
                        borderColor = if (totals.totalToPay > 0.005) c.danger.copy(alpha = 0.45f) else c.outline,
                    ) {
                        Text(
                            text = "TO PAY",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.mutedText,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = HisabCalculator.formatInr(totals.totalToPay),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = c.danger,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${totals.pendingCount} pending",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.mutedText,
                        )
                    }
                    FlatCard(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PAID THIS MONTH",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.mutedText,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = HisabCalculator.formatInr(totals.paidThisMonth),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = c.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${totals.workerCount} workers",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.mutedText,
                        )
                    }
                }
            }

            // Search
            item {
                FlatSearchBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search workers by name, role, or phone...",
                    testTag = "workers_search_input",
                )
            }

            // Filter chips: All | Pending | Today
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WorkerFilter.entries.forEach { f ->
                        AppChoiceChip(
                            label = f.label,
                            selected = filter == f,
                            onClick = { filter = f },
                        )
                    }
                }
            }

            if (filteredWorkers.isEmpty()) {
                item {
                    EmptyPanel(
                        icon = Icons.Rounded.Badge,
                        title = if (summaries.isEmpty()) "No workers yet" else "No matching workers",
                        description = if (summaries.isEmpty()) {
                            "Add your tailors, cutters, and finishers to track piece-work and salary payments."
                        } else {
                            "Try clearing your search or switching the filter."
                        },
                        actionLabel = if (summaries.isEmpty()) "Add Worker" else null,
                        onAction = if (summaries.isEmpty()) onAddWorker else null,
                    )
                }
            } else {
                items(filteredWorkers, key = { it.worker.id }) { summary ->
                    WorkerRowCard(
                        summary = summary,
                        onClick = { selectedWorkerId = summary.worker.id },
                        onAddWork = { quickWorkWorker = summary.worker },
                        onGivePayment = { quickPaymentWorker = summary.worker },
                        onEdit = { editingWorker = summary.worker },
                        onDelete = { deletingWorker = summary.worker },
                    )
                }
            }
        }

        // Floating Add Worker Button
        ExtendedFloatingActionButton(
            onClick = onAddWorker,
            containerColor = c.primary,
            contentColor = c.onPrimary,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("workers_fab_add"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Add Worker", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        }
    }

    editingWorker?.let { target ->
        AddEditWorkerDialog(
            initial = target,
            availableRoles = settings.customWorkerRoles,
            onAddCustomRole = viewModel::addCustomWorkerRole,
            onSave = { name, phone, role, opening, notes ->
                viewModel.saveWorker(
                    id = target.id,
                    name = name,
                    phone = phone,
                    role = role,
                    openingBalance = opening,
                    notes = notes,
                    createdAt = target.createdAt,
                )
                editingWorker = null
            },
            onDismiss = { editingWorker = null },
        )
    }

    quickWorkWorker?.let { target ->
        AddEditWorkDialog(
            workerName = target.name,
            initial = null,
            pieceSuggestions = pieceSuggestions,
            lookupLastRate = viewModel::lastRateForPiece,
            onSave = { pieceName, pieces, rate, dateIso, addAnother ->
                viewModel.saveWorkerWorkEntry(
                    workerId = target.id,
                    pieceName = pieceName,
                    pieces = pieces,
                    ratePerPiece = rate,
                    dateIso = dateIso,
                )
                if (!addAnother) quickWorkWorker = null
            },
            onDismiss = { quickWorkWorker = null },
        )
    }

    quickPaymentWorker?.let { target ->
        AddEditWorkerPaymentDialog(
            workerName = target.name,
            initial = null,
            onSave = { amt, dateIso, note ->
                viewModel.saveWorkerPayment(
                    workerId = target.id,
                    amount = amt,
                    note = note,
                    dateIso = dateIso,
                )
                quickPaymentWorker = null
            },
            onDismiss = { quickPaymentWorker = null },
        )
    }

    deletingWorker?.let { target ->
        ConfirmDialog(
            title = "Delete ${target.name}?",
            message = "This permanently deletes ${target.name} and all recorded piece-work and payments.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteWorker(target)
                deletingWorker = null
            },
            onDismiss = { deletingWorker = null },
        )
    }
}

@Composable
private fun WorkerRowCard(
    summary: WorkerSummary,
    onClick: () -> Unit,
    onAddWork: () -> Unit,
    onGivePayment: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalAppColors.current
    var menuOpen by remember { mutableStateOf(false) }

    val amountColor = when {
        summary.isPending -> c.danger
        summary.isAdvance -> c.success
        else -> c.mutedText
    }
    val statusText = when {
        summary.isPending -> "To pay"
        summary.isAdvance -> "Advance"
        else -> "Settled"
    }
    val initialChar = summary.worker.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("worker_card_${summary.worker.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initialChar,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.primary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.worker.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${summary.worker.role} • ${HisabCalculator.formatQty(summary.piecesThisMonth)} pcs this month",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (summary.isAdvance) {
                        "Adv ${HisabCalculator.formatInr(summary.absoluteBalance)}"
                    } else {
                        HisabCalculator.formatInr(summary.absoluteBalance)
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = amountColor,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = amountColor,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Worker options", tint = c.mutedText)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Add Work") },
                        onClick = {
                            menuOpen = false
                            onAddWork()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Give Payment") },
                        onClick = {
                            menuOpen = false
                            onGivePayment()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        onClick = {
                            menuOpen = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = c.danger) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}
