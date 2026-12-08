package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.HisabCalculator
import com.example.ui.MainViewModel
import com.example.ui.components.AbayaLogo
import com.example.ui.components.EmptyPanel
import com.example.ui.components.LeftAccentRowCard
import com.example.ui.components.SectionHeading
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenSettings: () -> Unit,
    onOpenInvoice: (Long) -> Unit,
    onCreateInvoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val customers by viewModel.billingCustomers.collectAsStateWithLifecycle()
    val invoices by viewModel.billingInvoices.collectAsStateWithLifecycle()
    val payments by viewModel.billingPayments.collectAsStateWithLifecycle()

    val totalSales = remember(invoices) { HisabCalculator.calculateBillingTotalSales(invoices) }
    val totalDue = remember(customers, invoices, payments) {
        HisabCalculator.calculateBillingTotalDue(customers, invoices, payments)
    }

    val backupOverdue = remember(settings.lastBackupMillis) {
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        settings.lastBackupMillis == 0L || (System.currentTimeMillis() - settings.lastBackupMillis) > sevenDaysMs
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let { viewModel.exportBackupToUri(it) } }
    )

    val c = LocalAppColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Business Banner with App Logo at Top Right (opens Profile & Settings)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = c.primary,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Welcome",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onPrimary.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = settings.business.name.ifBlank { "My Business" },
                            style = MaterialTheme.typography.headlineSmall,
                            color = c.onPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    AbayaLogo(
                        size = 46.dp,
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_profile_logo_button"),
                    )
                }
            }
        }

        // Weekly Backup Reminder Banner
        if (backupOverdue) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = c.surface,
                    border = BorderStroke(1.5.dp, c.warning),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (settings.lastBackupMillis == 0L) {
                                "You have not backed up yet. Back up so you never lose your data."
                            } else {
                                "Your last backup is over 7 days old. Back up so you never lose your data."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurface,
                        )
                        Button(
                            onClick = {
                                exportBackupLauncher.launch("abaya-bill-backup-${HisabCalculator.todayIso()}.json")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_backup_now_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                        ) {
                            Text("Back up now")
                        }
                    }
                }
            }
        }

        // Two Stat Cards: Total sales | Total due
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.primary)
                        .padding(14.dp)
                        .testTag("home_total_sales_card")
                ) {
                    Column {
                        Text(
                            text = "Total sales",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onPrimary.copy(alpha = 0.88f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = HisabCalculator.formatInr(totalSales),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = c.onPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.accent)
                        .padding(14.dp)
                        .testTag("home_total_due_card")
                ) {
                    Column {
                        Text(
                            text = "Total due (pending)",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onAccent.copy(alpha = 0.9f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = HisabCalculator.formatInr(totalDue),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = c.onAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        item {
            SectionHeading("Recent invoices")
        }

        if (invoices.isEmpty()) {
            item {
                EmptyPanel(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No invoices yet",
                    description = "Tap the + button below to create your first invoice or add a customer.",
                    actionLabel = "Create Invoice",
                    onAction = onCreateInvoice,
                )
            }
        } else {
            itemsIndexed(invoices.take(30), key = { _, inv -> inv.id }) { index, inv ->
                val accent = when (index % 3) {
                    0 -> c.primary
                    1 -> c.accent
                    else -> c.success
                }
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + slideInVertically { it / 4 },
                ) {
                    InvoiceRowItem(
                        invoice = inv,
                        accentColor = accent,
                        onClick = { onOpenInvoice(inv.id) },
                    )
                }
            }
        }
    }
}

@Composable
fun InvoiceRowItem(
    invoice: BillingInvoiceEntity,
    accentColor: androidx.compose.ui.graphics.Color,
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
                    text = invoice.customerName.ifBlank { "No name" },
                    style = MaterialTheme.typography.titleMedium,
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "#${invoice.invoiceNo} · ${invoice.dateIso}",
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
