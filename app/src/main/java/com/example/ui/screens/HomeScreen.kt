package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.HisabCalculator
import com.example.ui.MainViewModel
import com.example.ui.components.AbayaLogo
import com.example.ui.components.AppPrimaryButton
import com.example.ui.components.EmptyPanel
import com.example.ui.components.LeftAccentRowCard
import com.example.ui.components.SectionHeading
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MonoFontFamily
import com.example.util.BackupPolicy
import com.example.util.BackupStatusColor

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenSettingsTab: () -> Unit,
    onOpenInvoice: (Long) -> Unit,
    onCreateInvoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val customersTotals by viewModel.customersTotals.collectAsStateWithLifecycle()
    val workersTotals by viewModel.workersTotals.collectAsStateWithLifecycle()
    val reducedMotion = LocalReducedMotion.current

    val totalSales = remember(invoices) { HisabCalculator.calculateTotalSales(invoices) }
    val driveBusy by viewModel.driveBusy.collectAsStateWithLifecycle()

    val backupStatus = remember(settings.lastBackupMillis, settings.drive.needsAttention) {
        BackupPolicy.evaluateBackupStatus(
            lastBackupMillis = settings.lastBackupMillis,
            needsAttention = settings.drive.needsAttention,
        )
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            uri?.let {
                val fileName = BackupPolicy.fileNameForDate(BackupPolicy.localDateIso(System.currentTimeMillis()))
                viewModel.exportBackupToUri(it, fileName)
            }
        },
    )

    val c = LocalAppColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Business Banner with exact logo (tapping opens Settings tab; no gear icon or top strip)
        item {
            Surface(
                onClick = onOpenSettingsTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_business_banner"),
                shape = RoundedCornerShape(16.dp),
                color = c.surface,
                border = BorderStroke(1.dp, c.outline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AbayaLogo(size = 50.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = settings.business.name.ifBlank { "Abaya Bill" },
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = listOf(settings.business.address, settings.business.phone)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                            .ifBlank { "Tap to edit business details & backup" }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Small Flat Backup Status Chip (Green / Orange / Red) -> taps open Settings > Backup
        item {
            val chipColor = when (backupStatus.color) {
                BackupStatusColor.GREEN -> c.success
                BackupStatusColor.ORANGE -> c.primary
                BackupStatusColor.RED -> c.danger
            }
            Surface(
                onClick = onOpenSettingsTab,
                shape = RoundedCornerShape(12.dp),
                color = chipColor.copy(alpha = if (c.isDark) 0.16f else 0.10f),
                border = BorderStroke(1.dp, chipColor.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_backup_status_chip"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(chipColor, CircleShape)
                    )
                    Text(
                        text = backupStatus.chipText,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = chipColor,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.mutedText,
                    )
                }
            }
        }

        // Red Warning Banner when last successful backup is 3 or more days old
        if (backupStatus.showRedHomeBanner) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_backup_red_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = c.danger.copy(alpha = if (c.isDark) 0.16f else 0.08f),
                    border = BorderStroke(1.5.dp, c.danger),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Backup risk",
                                tint = c.danger,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = backupStatus.redBannerText,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.danger,
                            )
                        }
                        AppPrimaryButton(
                            text = if (driveBusy) "Backing up…" else "Back up now",
                            enabled = !driveBusy,
                            containerColor = c.danger,
                            contentColor = c.onDanger,
                            onClick = {
                                if (settings.drive.folderUri.isNotBlank()) {
                                    viewModel.backupNowToConnectedFolder()
                                } else {
                                    val todayName = BackupPolicy.fileNameForDate(BackupPolicy.localDateIso(System.currentTimeMillis()))
                                    exportBackupLauncher.launch(todayName)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_backup_now_button"),
                        )
                    }
                }
            }
        }

        // Three Summary Cards: Total sales | Customers due | Workers to pay
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_total_sales_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = c.primary,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Total sales",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.onPrimary.copy(alpha = 0.88f),
                            )
                            Text(
                                text = "${invoices.size} invoice${if (invoices.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onPrimary.copy(alpha = 0.8f),
                            )
                        }
                        Text(
                            text = HisabCalculator.formatInr(totalSales),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = c.onPrimary,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryMetricCard(
                        label = "Customers due",
                        amount = HisabCalculator.formatInr(customersTotals.totalReceivable),
                        subtitle = "${customersTotals.pendingCount} pending",
                        accentColor = c.success,
                        testTag = "home_customers_due_card",
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetricCard(
                        label = "Workers to pay",
                        amount = HisabCalculator.formatInr(workersTotals.totalToPay),
                        subtitle = "${workersTotals.pendingCount} pending",
                        accentColor = c.danger,
                        testTag = "home_workers_pay_card",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item { SectionHeading("Recent invoices") }

        if (invoices.isEmpty()) {
            item {
                EmptyPanel(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = "No invoices yet",
                    description = "Tap the orange + button below to create your first A4 invoice.",
                    actionLabel = "Create Invoice",
                    onAction = onCreateInvoice,
                )
            }
        } else {
            itemsIndexed(invoices.take(30), key = { _, inv -> inv.id }) { _, inv ->
                val content: @Composable () -> Unit = {
                    InvoiceRowItem(
                        invoice = inv,
                        accentColor = c.primary,
                        onClick = { onOpenInvoice(inv.id) },
                    )
                }
                if (reducedMotion) {
                    content()
                } else {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn() + slideInVertically { it / 5 },
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    label: String,
    amount: String,
    subtitle: String,
    accentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    Surface(
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = c.mutedText,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleLarge.copy(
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
                color = c.mutedText,
            )
        }
    }
}

@Composable
fun InvoiceRowItem(
    invoice: BillingInvoiceEntity,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    LeftAccentRowCard(
        accentColor = accentColor,
        onClick = onClick,
        modifier = Modifier.testTag("invoice_row_${invoice.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = invoice.customerName.ifBlank { "Walk-in Customer" },
                    style = MaterialTheme.typography.titleMedium,
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "#${invoice.invoiceNo} • ${invoice.dateIso}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mutedText,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = HisabCalculator.formatInr(invoice.totalAmount),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = c.onSurface,
            )
        }
    }
}
