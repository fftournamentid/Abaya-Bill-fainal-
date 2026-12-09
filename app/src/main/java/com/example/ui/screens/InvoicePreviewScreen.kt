package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.pdf.InvoiceRenderModel
import com.example.pdf.InvoiceTemplateRegistry
import com.example.ui.MainViewModel
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.InvoiceA4Canvas
import com.example.ui.components.PdfProgressBanner
import com.example.ui.theme.LocalAppColors
import com.example.util.ReminderHelper

private enum class SelectorSheetMode { DESIGN, COLOR }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicePreviewScreen(
    invoiceId: Long,
    viewModel: MainViewModel,
    onClose: () -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val pdfState by viewModel.pdfExportState.collectAsStateWithLifecycle()

    val invoice = remember(invoices, invoiceId) { invoices.find { it.id == invoiceId } }
    if (invoice == null) {
        onClose()
        return
    }

    var liveDesignId by remember(invoice.id, invoice.designId) { mutableStateOf(invoice.designId) }
    var liveColorId by remember(invoice.id, invoice.colorId) { mutableStateOf(invoice.colorId) }
    var activeSheet by remember { mutableStateOf<SelectorSheetMode?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val previewModel = remember(invoice, settings.business, liveDesignId, liveColorId) {
        InvoiceRenderModel.from(invoice, settings.business).copy(
            designId = liveDesignId,
            colorId = liveColorId,
        )
    }

    val c = LocalAppColors.current

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("invoice_preview_close"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = c.onBackground)
                    }
                    Text(
                        text = "Invoice #${invoice.invoiceNo}",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // ALWAYS VISIBLE: Design & Color Buttons at Top (no extra tap!)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { activeSheet = SelectorSheetMode.DESIGN },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("invoice_open_design_picker"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, c.primary),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ViewQuilt, contentDescription = null, modifier = Modifier.size(18.dp), tint = c.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Design: ${InvoiceTemplateRegistry.designFor(liveDesignId).name}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = c.primary,
                        )
                    }

                    OutlinedButton(
                        onClick = { activeSheet = SelectorSheetMode.COLOR },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("invoice_open_color_picker"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, c.primary),
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp), tint = c.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Color: ${InvoiceTemplateRegistry.paletteFor(liveColorId).name}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = c.primary,
                        )
                    }
                }
            }

            // Full Single-Page A4 Invoice Preview (auto-fits width, extends height for 60+ items)
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, c.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_a4_preview"),
                ) {
                    InvoiceA4Canvas(
                        model = previewModel,
                        forceStandardA4Aspect = false,
                    )
                }
            }

            // Action Buttons: Share PDF, Edit, SMS, Delete
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            val effectiveInvoice = invoice.copy(designId = liveDesignId, colorId = liveColorId)
                            viewModel.exportAndShareInvoicePdf(context, effectiveInvoice)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("invoice_share_pdf_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share PDF")
                    }
                    OutlinedButton(
                        onClick = { onEdit(invoice.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("invoice_edit_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val cust = invoice.customerId?.let { cid -> customers.find { it.id == cid } }
                            val body = ReminderHelper.invoiceSmsText(invoice, settings.business)
                            ReminderHelper.openSms(context, cust?.mobile.orEmpty(), body)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("invoice_sms_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SMS")
                    }
                    Button(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("invoice_delete_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = c.onDanger),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
            }
        }

        // PDF generating spinner -> green ✓ "PDF ready" overlay
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(16.dp)
        ) {
            PdfProgressBanner(pdfState)
        }
    }

    // Rebuilt Design / Color Bottom Sheet with FULL UNCROPPED A4 LIVE THUMBNAILS
    activeSheet?.let { mode ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = sheetState,
            containerColor = c.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (mode == SelectorSheetMode.DESIGN) "Choose Design (6)" else "Choose Color (12 + Custom)",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.onBackground,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                activeSheet = if (mode == SelectorSheetMode.DESIGN) SelectorSheetMode.COLOR else SelectorSheetMode.DESIGN
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(if (mode == SelectorSheetMode.DESIGN) "Switch to Color" else "Switch to Design")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                if (mode == SelectorSheetMode.DESIGN) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp),
                    ) {
                        items(InvoiceTemplateRegistry.designs, key = { it.id }) { spec ->
                            val selected = liveDesignId == spec.id
                            val thumbModel = previewModel.copy(designId = spec.id)
                            Surface(
                                onClick = { liveDesignId = spec.id },
                                shape = RoundedCornerShape(14.dp),
                                color = c.surface,
                                border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) c.primary else c.outline),
                                modifier = Modifier.testTag("design_thumb_${spec.id}"),
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    // Full A4 ratio (1:1.414) — NEVER zoomed or cropped!
                                    InvoiceA4Canvas(
                                        model = thumbModel,
                                        forceStandardA4Aspect = true,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = spec.name,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) c.primary else c.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                    ) {
                        items(InvoiceTemplateRegistry.presets, key = { it.id }) { pal ->
                            val selected = liveColorId == pal.id
                            val thumbModel = previewModel.copy(colorId = pal.id)
                            Surface(
                                onClick = { liveColorId = pal.id },
                                shape = RoundedCornerShape(14.dp),
                                color = c.surface,
                                border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) c.primary else c.outline),
                                modifier = Modifier.testTag("color_thumb_${pal.id}"),
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    InvoiceA4Canvas(
                                        model = thumbModel,
                                        forceStandardA4Aspect = true,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = pal.name,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) c.primary else c.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Optional Custom Color Swatch Strip (auto-derives full WCAG palette!)
                    Spacer(Modifier.height(10.dp))
                    Text("Custom Primary Color", style = MaterialTheme.typography.labelMedium, color = c.mutedText)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        InvoiceTemplateRegistry.customSwatches.take(8).forEach { argb ->
                            val cid = InvoiceTemplateRegistry.customColorId(argb)
                            val isSelected = liveColorId == cid
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .clickable { liveColorId = cid },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        viewModel.applyInvoiceTemplate(invoice.id, liveDesignId, liveColorId)
                        activeSheet = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("template_apply_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                ) {
                    Text("Apply Template", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Delete Invoice #${invoice.invoiceNo}?",
            message = "This permanently deletes Invoice #${invoice.invoiceNo}. Its invoice number will not be reused.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteInvoice(invoice.id)
                showDeleteConfirm = false
                onClose()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}
