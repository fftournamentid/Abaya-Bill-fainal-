package com.example.ui.screens.hisab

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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.local.HisabBalanceKind
import com.example.data.local.HisabCalculator
import com.example.data.local.HisabEntryEntity
import com.example.data.local.HisabEntryType
import com.example.ui.MainViewModel
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyPanel
import com.example.ui.components.FlatCard
import com.example.ui.components.SectionHeading
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.ReminderHelper
import kotlin.math.abs

@Composable
fun HisabPartyLedgerScreen(
    partyId: Long,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val summaries by viewModel.hisabPartySummaries.collectAsStateWithLifecycle()
    val allEntries by viewModel.hisabEntries.collectAsStateWithLifecycle()

    val summary = remember(summaries, partyId) { summaries.find { it.party.id == partyId } }
    if (summary == null) {
        onBack()
        return
    }

    val party = summary.party
    val runningRowsDesc = remember(allEntries, partyId) {
        viewModel.hisabRowsForParty(partyId, allEntries).reversed()
    }
    val groupedByDate = remember(runningRowsDesc) {
        runningRowsDesc.groupBy { it.entry.dateIso }
    }

    var newEntryType by remember { mutableStateOf<String?>(null) }
    var editingEntry by remember { mutableStateOf<HisabEntryEntity?>(null) }
    var entryToDelete by remember { mutableStateOf<HisabEntryEntity?>(null) }
    var showEditParty by remember { mutableStateOf(false) }
    var showDeleteParty by remember { mutableStateOf(false) }

    val c = LocalAppColors.current
    val balColor = when (summary.kind) {
        HisabBalanceKind.TO_RECEIVE -> c.success
        HisabBalanceKind.TO_PAY -> c.danger
        HisabBalanceKind.SETTLED -> c.mutedText
    }
    val balLabel = when (summary.kind) {
        HisabBalanceKind.TO_RECEIVE -> "To Receive (लेने हैं)"
        HisabBalanceKind.TO_PAY -> "To Pay (देने हैं)"
        HisabBalanceKind.SETTLED -> "Settled"
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("hisab_ledger_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.onBackground)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = party.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = c.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${party.mobile} • ${party.category}",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mutedText,
                            maxLines = 1,
                        )
                    }
                    IconButton(onClick = { ReminderHelper.openDialer(context, party.mobile) }) {
                        Icon(Icons.Rounded.Call, contentDescription = "Call party", tint = c.onBackground)
                    }
                    IconButton(onClick = { showEditParty = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit party", tint = c.onBackground)
                    }
                    IconButton(onClick = { showDeleteParty = true }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete party", tint = c.danger)
                    }
                }
            }

            // Current Balance Summary Card
            item {
                FlatCard(borderColor = balColor.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(balLabel, style = MaterialTheme.typography.labelMedium, color = balColor)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = HisabCalculator.formatInr(summary.displayAmount),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = balColor,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Gave: ${HisabCalculator.formatInr(summary.totalGave)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = c.danger,
                            )
                            Text(
                                text = "Got: ${HisabCalculator.formatInr(summary.totalGot)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = c.success,
                            )
                        }
                    }
                }
            }

            // Share Statement PDF & WhatsApp Reminder Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val msg = ReminderHelper.hisabReminderText(summary, settings.business)
                            ReminderHelper.openWhatsAppText(context, party.mobile, msg)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hisab_ledger_whatsapp"),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp")
                    }
                    OutlinedButton(
                        onClick = { viewModel.shareHisabStatementPdf(context, summary) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hisab_ledger_pdf"),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Statement PDF")
                    }
                }
            }

            if (groupedByDate.isEmpty()) {
                item {
                    EmptyPanel(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No entries yet",
                        description = "Use You Gave ₹ or You Got ₹ below to record transactions.",
                    )
                }
            } else {
                groupedByDate.forEach { (dateIso, rows) ->
                    item(key = "date_$dateIso") {
                        SectionHeading(HisabCalculator.formatDateDisplay(dateIso))
                    }
                    items(rows, key = { it.entry.id }) { row ->
                        val e = row.entry
                        val isGave = e.entryType == HisabEntryType.GAVE
                        val entryColor = if (isGave) c.danger else c.success
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hisab_entry_row_${e.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = c.surface,
                            border = BorderStroke(1.dp, c.outline),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isGave) "You Gave" else "You Got",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = entryColor,
                                    )
                                    val noteTxt = e.note.ifBlank { if (e.isOpening) "Opening balance" else "—" }
                                    Text(
                                        text = noteTxt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.onSurface,
                                    )
                                    val runTag = when {
                                        row.runningBalance > 0.005 -> "To Receive"
                                        row.runningBalance < -0.005 -> "To Pay"
                                        else -> "Settled"
                                    }
                                    Text(
                                        text = "Bal: ${HisabCalculator.formatInr(abs(row.runningBalance))} ($runTag)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = c.mutedText,
                                    )
                                }
                                Text(
                                    text = HisabCalculator.formatInr(e.amount),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = entryColor,
                                )
                                IconButton(
                                    onClick = { editingEntry = e },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit entry", tint = c.mutedText, modifier = Modifier.size(17.dp))
                                }
                                IconButton(
                                    onClick = { entryToDelete = e },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete entry", tint = c.mutedText, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fixed Bottom Action Bar: You Gave ₹ (Red) | You Got ₹ (Green)
        Surface(
            color = c.surface,
            border = BorderStroke(1.dp, c.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { newEntryType = HisabEntryType.GAVE },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("hisab_you_gave_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = c.onDanger),
                ) {
                    Text("You Gave ₹", style = MaterialTheme.typography.titleMedium)
                }
                Button(
                    onClick = { newEntryType = HisabEntryType.GOT },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("hisab_you_got_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.success, contentColor = c.onSuccess),
                ) {
                    Text("You Got ₹", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (newEntryType != null || editingEntry != null) {
        val currentEdit = editingEntry
        HisabEntryDialog(
            partyName = party.name,
            initialType = currentEdit?.entryType ?: newEntryType ?: HisabEntryType.GAVE,
            editingEntry = currentEdit,
            onDismiss = {
                newEntryType = null
                editingEntry = null
            },
            onSave = { type, amt, note, dateIso ->
                viewModel.saveHisabEntry(
                    entryId = currentEdit?.id ?: 0L,
                    partyId = party.id,
                    entryType = type,
                    amount = amt,
                    note = note,
                    dateIso = dateIso,
                    isOpening = currentEdit?.isOpening ?: false,
                )
                newEntryType = null
                editingEntry = null
            },
        )
    }

    if (showEditParty) {
        AddHisabPartyDialog(
            initial = party,
            customCategories = settings.customCategories,
            onAddCustomCategory = { viewModel.addCustomCategory(it) },
            onDismiss = { showEditParty = false },
            onSave = { name, type, mobile, cat, _, addr, notes ->
                viewModel.saveHisabParty(
                    id = party.id,
                    name = name,
                    partyType = type,
                    mobile = mobile,
                    category = cat,
                    openingBalance = 0.0,
                    address = addr,
                    notes = notes,
                )
                showEditParty = false
            },
        )
    }

    if (showDeleteParty) {
        ConfirmDialog(
            title = "Delete ${party.name}?",
            message = "Delete ${party.name} and all ${runningRowsDesc.size} ledger entries from My Hisab?",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteHisabParty(party)
                showDeleteParty = false
                onBack()
            },
            onDismiss = { showDeleteParty = false },
        )
    }

    entryToDelete?.let { entry ->
        ConfirmDialog(
            title = "Delete Entry?",
            message = "Remove ${HisabCalculator.formatInr(entry.amount)} entry? Running balance will recalculate.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteHisabEntry(entry.id)
                entryToDelete = null
            },
            onDismiss = { entryToDelete = null },
        )
    }
}
