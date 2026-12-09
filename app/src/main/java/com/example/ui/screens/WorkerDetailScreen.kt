package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.WorkOutline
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.HisabCalculator
import com.example.data.local.WorkerPaymentEntity
import com.example.data.local.WorkerTimelineEvent
import com.example.data.local.WorkerWorkEntryEntity
import com.example.ui.MainViewModel
import com.example.ui.components.AppChoiceChip
import com.example.ui.components.AppPrimaryButton
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyPanel
import com.example.ui.components.FlatCard
import com.example.ui.components.LeftAccentRowCard
import com.example.ui.components.PdfProgressBanner
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.ReminderHelper

@Composable
fun WorkerDetailScreen(
    workerId: Long,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val summaries by viewModel.workerSummaries.collectAsStateWithLifecycle()
    val workEntries by viewModel.workerWorkEntries.collectAsStateWithLifecycle()
    val payments by viewModel.workerPayments.collectAsStateWithLifecycle()
    val pieceSuggestions by viewModel.pieceNameSuggestions.collectAsStateWithLifecycle()
    val pdfState by viewModel.pdfExportState.collectAsStateWithLifecycle()

    val summary = remember(summaries, workerId) { summaries.find { it.worker.id == workerId } }
    if (summary == null) {
        onBack()
        return
    }
    val worker = summary.worker

    val fullTimeline = remember(worker, workEntries, payments) {
        HisabCalculator.calculateWorkerTimeline(worker, workEntries, payments)
    }
    val availableMonths = remember(fullTimeline) {
        fullTimeline.map { it.event.sortDateIso.take(7) }.distinct().sortedDescending()
    }
    var selectedMonth by remember(workerId) { mutableStateOf<String?>(null) }

    val filteredTimelineDesc = remember(fullTimeline, selectedMonth) {
        val base = if (selectedMonth == null) {
            fullTimeline
        } else {
            fullTimeline.filter { it.event.sortDateIso.startsWith(selectedMonth!!) }
        }
        base.asReversed()
    }
    val groupedByDate = remember(filteredTimelineDesc) {
        filteredTimelineDesc.groupBy { it.event.sortDateIso }.entries.toList()
    }

    var showEditWorker by remember { mutableStateOf(false) }
    var showDeleteWorkerConfirm by remember { mutableStateOf(false) }
    var showAddWork by remember { mutableStateOf(false) }
    var editingWork by remember { mutableStateOf<WorkerWorkEntryEntity?>(null) }
    var deletingWork by remember { mutableStateOf<WorkerWorkEntryEntity?>(null) }
    var showGivePayment by remember { mutableStateOf(false) }
    var editingPayment by remember { mutableStateOf<WorkerPaymentEntity?>(null) }
    var deletingPayment by remember { mutableStateOf<WorkerPaymentEntity?>(null) }

    val c = LocalAppColors.current

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("worker_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.onBackground)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = worker.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = buildList {
                            if (worker.role.isNotBlank()) add(worker.role)
                            if (worker.phone.isNotBlank()) add(worker.phone)
                        }.joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = c.mutedText)
                        }
                    }
                    if (worker.phone.isNotBlank()) {
                        IconButton(onClick = { ReminderHelper.openDialer(context, worker.phone) }) {
                            Icon(Icons.Rounded.Call, contentDescription = "Call worker", tint = c.onBackground)
                        }
                    }
                    IconButton(onClick = { showEditWorker = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit worker", tint = c.onBackground)
                    }
                    IconButton(onClick = { showDeleteWorkerConfirm = true }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete worker", tint = c.danger)
                    }
                }
            }

            // Large Balance + 3 Summary Numbers Card
            item {
                val balanceColor = when {
                    summary.isPending -> c.danger
                    summary.isAdvance -> c.success
                    else -> c.onSurface
                }
                val balanceHeadline = when {
                    summary.isPending -> HisabCalculator.formatInr(summary.balanceToPay)
                    summary.isAdvance -> "Advance ${HisabCalculator.formatInr(summary.absoluteBalance)}"
                    else -> "₹0"
                }
                val balanceSubLabel = when {
                    summary.isPending -> "Balance to pay"
                    summary.isAdvance -> "Advance paid to worker"
                    else -> "Settled"
                }
                FlatCard {
                    Text(
                        text = balanceSubLabel.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.mutedText,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = balanceHeadline,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = balanceColor,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WorkerMetricPill(
                            label = "Total earned",
                            value = HisabCalculator.formatInr(summary.totalEarned),
                            valueColor = c.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        WorkerMetricPill(
                            label = "Paid",
                            value = HisabCalculator.formatInr(summary.totalPaid),
                            valueColor = c.success,
                            modifier = Modifier.weight(1f),
                        )
                        WorkerMetricPill(
                            label = if (summary.isAdvance) "Advance" else "Balance to pay",
                            value = HisabCalculator.formatInr(summary.absoluteBalance),
                            valueColor = balanceColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = {
                                val text = ReminderHelper.workerSummaryText(summary, settings.business)
                                ReminderHelper.openWhatsAppText(context, worker.phone, text)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = c.background,
                            border = BorderStroke(1.dp, c.outline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = c.success, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp", style = MaterialTheme.typography.labelLarge, color = c.onBackground)
                            }
                        }
                        Surface(
                            onClick = { viewModel.shareWorkerStatementPdf(context, summary) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("worker_statement_pdf_button"),
                            shape = RoundedCornerShape(10.dp),
                            color = c.background,
                            border = BorderStroke(1.dp, c.outline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Statement PDF", style = MaterialTheme.typography.labelLarge, color = c.onBackground)
                            }
                        }
                    }
                }
            }

            // Two Main Action Buttons: Add Work | Give Payment
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppPrimaryButton(
                        text = "Add Work",
                        onClick = { showAddWork = true },
                        leadingIcon = Icons.Rounded.Add,
                        containerColor = c.primary,
                        contentColor = c.onPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("worker_add_work_button"),
                    )
                    AppPrimaryButton(
                        text = "Give Payment",
                        onClick = { showGivePayment = true },
                        leadingIcon = Icons.Rounded.Payments,
                        containerColor = c.success,
                        contentColor = c.onSuccess,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("worker_give_payment_button"),
                    )
                }
            }

            // Month Filter Strip
            if (availableMonths.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppChoiceChip(
                            label = "All Months",
                            selected = selectedMonth == null,
                            onClick = { selectedMonth = null },
                        )
                        availableMonths.forEach { ym ->
                            AppChoiceChip(
                                label = HisabCalculator.formatMonthLabel(ym),
                                selected = selectedMonth == ym,
                                onClick = { selectedMonth = ym },
                            )
                        }
                    }
                }
            }

            if (worker.openingBalance != 0.0) {
                item {
                    FlatCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Opening Balance", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                            Text(
                                text = if (worker.openingBalance < 0) {
                                    "Advance ${HisabCalculator.formatInr(worker.openingBalance)}"
                                } else {
                                    HisabCalculator.formatInr(worker.openingBalance)
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = if (worker.openingBalance > 0) c.danger else c.success,
                            )
                        }
                    }
                }
            }

            // Date-grouped History
            if (groupedByDate.isEmpty()) {
                item {
                    EmptyPanel(
                        icon = Icons.Rounded.WorkOutline,
                        title = "No work or payments yet",
                        description = "Tap Add Work to record pieces stitched, or Give Payment to record cash/UPI paid.",
                    )
                }
            } else {
                groupedByDate.forEach { (dateIso, dayRows) ->
                    item(key = "wdate_$dateIso") {
                        Text(
                            text = HisabCalculator.formatDateDisplay(dateIso),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.mutedText,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(
                        items = dayRows,
                        key = { row ->
                            when (val ev = row.event) {
                                is WorkerTimelineEvent.WorkEvent -> "work_${ev.work.id}"
                                is WorkerTimelineEvent.PaymentEvent -> "pay_${ev.payment.id}"
                            }
                        },
                    ) { row ->
                        when (val ev = row.event) {
                            is WorkerTimelineEvent.WorkEvent -> {
                                val w = ev.work
                                LeftAccentRowCard(accentColor = c.primary) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = w.pieceName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = c.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${HisabCalculator.formatQty(w.pieces)} pcs × ${HisabCalculator.formatInr(w.ratePerPiece)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.mutedText,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "+${HisabCalculator.formatInr(w.amount)}",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = c.danger,
                                            )
                                            Text(
                                                text = if (row.runningBalance < -0.005) {
                                                    "Adv ${HisabCalculator.formatInr(row.runningBalance)}"
                                                } else {
                                                    "Bal ${HisabCalculator.formatInr(row.runningBalance)}"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                color = c.mutedText,
                                            )
                                        }
                                        IconButton(onClick = { editingWork = w }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit work", tint = c.mutedText, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { deletingWork = w }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete work", tint = c.mutedText, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            is WorkerTimelineEvent.PaymentEvent -> {
                                val p = ev.payment
                                LeftAccentRowCard(accentColor = c.success) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Payment Given",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = c.success,
                                            )
                                            if (p.note.isNotBlank()) {
                                                Text(
                                                    text = p.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = c.mutedText,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "−${HisabCalculator.formatInr(p.amount)}",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = c.success,
                                            )
                                            Text(
                                                text = if (row.runningBalance < -0.005) {
                                                    "Adv ${HisabCalculator.formatInr(row.runningBalance)}"
                                                } else {
                                                    "Bal ${HisabCalculator.formatInr(row.runningBalance)}"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                color = c.mutedText,
                                            )
                                        }
                                        IconButton(onClick = { editingPayment = p }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit payment", tint = c.mutedText, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { deletingPayment = p }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete payment", tint = c.mutedText, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(16.dp)
        ) {
            PdfProgressBanner(pdfState)
        }
    }

    if (showAddWork || editingWork != null) {
        val currentWork = editingWork
        AddEditWorkDialog(
            workerName = worker.name,
            initial = currentWork,
            pieceSuggestions = pieceSuggestions,
            lookupLastRate = viewModel::lastRateForPiece,
            onSave = { pieceName, pieces, rate, dateIso, addAnother ->
                viewModel.saveWorkerWorkEntry(
                    entryId = currentWork?.id ?: 0L,
                    workerId = worker.id,
                    pieceName = pieceName,
                    pieces = pieces,
                    ratePerPiece = rate,
                    dateIso = dateIso,
                )
                if (!addAnother) {
                    showAddWork = false
                    editingWork = null
                }
            },
            onDismiss = {
                showAddWork = false
                editingWork = null
            },
        )
    }

    if (showGivePayment || editingPayment != null) {
        val currentPay = editingPayment
        AddEditWorkerPaymentDialog(
            workerName = worker.name,
            initial = currentPay,
            onSave = { amt, dateIso, note ->
                viewModel.saveWorkerPayment(
                    paymentId = currentPay?.id ?: 0L,
                    workerId = worker.id,
                    amount = amt,
                    note = note,
                    dateIso = dateIso,
                )
                showGivePayment = false
                editingPayment = null
            },
            onDismiss = {
                showGivePayment = false
                editingPayment = null
            },
        )
    }

    if (showEditWorker) {
        AddEditWorkerDialog(
            initial = worker,
            availableRoles = settings.customWorkerRoles,
            onAddCustomRole = viewModel::addCustomWorkerRole,
            onSave = { name, phone, role, opening, notes ->
                viewModel.saveWorker(
                    id = worker.id,
                    name = name,
                    phone = phone,
                    role = role,
                    openingBalance = opening,
                    notes = notes,
                    createdAt = worker.createdAt,
                )
                showEditWorker = false
            },
            onDismiss = { showEditWorker = false },
        )
    }

    if (showDeleteWorkerConfirm) {
        ConfirmDialog(
            title = "Delete ${worker.name}?",
            message = "This permanently removes ${worker.name} along with all recorded piece-work and payments.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteWorker(worker)
                showDeleteWorkerConfirm = false
                onBack()
            },
            onDismiss = { showDeleteWorkerConfirm = false },
        )
    }

    deletingWork?.let { target ->
        ConfirmDialog(
            title = "Delete work entry?",
            message = "Remove ${target.pieceName} (${HisabCalculator.formatQty(target.pieces)} pcs = ${HisabCalculator.formatInr(target.amount)})?",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteWorkerWorkEntry(target.id)
                deletingWork = null
            },
            onDismiss = { deletingWork = null },
        )
    }

    deletingPayment?.let { target ->
        ConfirmDialog(
            title = "Delete payment?",
            message = "Remove payment of ${HisabCalculator.formatInr(target.amount)} from ${worker.name}?",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteWorkerPayment(target.id)
                deletingPayment = null
            },
            onDismiss = { deletingPayment = null },
        )
    }
}

@Composable
private fun WorkerMetricPill(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = c.background,
        border = BorderStroke(1.dp, c.outline),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = c.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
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
