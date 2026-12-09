package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.HisabCalculator
import com.example.data.local.InvoiceLineItem
import com.example.ui.MainViewModel
import com.example.ui.components.FieldLabel
import com.example.ui.components.FlatCard
import com.example.ui.components.showIsoDatePicker
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily

private data class EditableRow(
    val name: String = "",
    val qtyText: String = "",
    val priceText: String = "",
) {
    fun toLineItem(): InvoiceLineItem = InvoiceLineItem(
        name = name,
        qty = (qtyText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
        rate = (priceText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
    )
}

@Composable
fun InvoiceFormScreen(
    viewModel: MainViewModel,
    editingInvoice: BillingInvoiceEntity?,
    preselectedCustomerId: Long?,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()

    val preCust = remember(customers, preselectedCustomerId, editingInvoice) {
        val cid = editingInvoice?.customerId ?: preselectedCustomerId
        cid?.let { id -> customers.find { it.id == id } }
    }

    var sellerName by remember(editingInvoice, settings.business.name) {
        mutableStateOf(editingInvoice?.sellerName?.ifBlank { settings.business.name } ?: settings.business.name)
    }
    var selectedCustomerId by remember(editingInvoice, preselectedCustomerId) {
        mutableStateOf(editingInvoice?.customerId ?: preselectedCustomerId)
    }
    var customerName by remember(editingInvoice, preCust) {
        mutableStateOf(editingInvoice?.customerName ?: preCust?.name.orEmpty())
    }
    var customerAddress by remember(editingInvoice, preCust) {
        mutableStateOf(editingInvoice?.customerAddress ?: preCust?.address.orEmpty())
    }
    var dateIso by remember(editingInvoice) {
        mutableStateOf(editingInvoice?.dateIso ?: HisabCalculator.todayIso())
    }
    var invoiceNo by remember(editingInvoice, settings.nextInvoiceNo, settings.invoicePrefix) {
        mutableStateOf(
            editingInvoice?.invoiceNo
                ?: HisabCalculator.formatInvoiceNumber(settings.invoicePrefix, settings.nextInvoiceNo)
        )
    }

    val rows = remember(editingInvoice) {
        val initial = if (editingInvoice != null) {
            HisabCalculator.parseItems(editingInvoice.itemsJson).map {
                EditableRow(
                    name = it.name,
                    qtyText = if (it.safeQty > 0) HisabCalculator.formatQty(it.safeQty) else "",
                    priceText = if (it.safeRate > 0) it.safeRate.toString().removeSuffix(".0") else "",
                )
            }
        } else emptyList()
        mutableStateListOf<EditableRow>().apply {
            if (initial.isEmpty()) add(EditableRow()) else addAll(initial)
        }
    }

    var customerDropdownOpen by remember { mutableStateOf(false) }

    val lineItems = rows.map { it.toLineItem() }
    val liveQty = HisabCalculator.calculateInvoiceQty(lineItems)
    val liveTotal = HisabCalculator.calculateInvoiceTotal(lineItems)
    val c = LocalAppColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("invoice_form_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.onBackground)
                }
                Text(
                    text = if (editingInvoice == null) "New invoice" else "Edit invoice",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.onBackground,
                )
            }
        }

        // Seller, Customer, Date, Invoice No card
        item {
            FlatCard {
                FieldLabel("Seller name (your business, shown at top)")
                OutlinedTextField(
                    value = sellerName,
                    onValueChange = { sellerName = it },
                    placeholder = { Text("Your business name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_seller_input"),
                )

                Spacer(Modifier.height(6.dp))
                FieldLabel("Pick a saved customer (optional)")
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { customerDropdownOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        val pickedName = customers.find { it.id == selectedCustomerId }?.name
                            ?: "— None, I will type the name —"
                        Text(pickedName, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Choose customer")
                    }
                    DropdownMenu(
                        expanded = customerDropdownOpen,
                        onDismissRequest = { customerDropdownOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("— None, I will type the name —") },
                            onClick = {
                                selectedCustomerId = null
                                customerDropdownOpen = false
                            },
                        )
                        customers.forEach { cust ->
                            DropdownMenuItem(
                                text = { Text(cust.name) },
                                onClick = {
                                    selectedCustomerId = cust.id
                                    customerName = cust.name
                                    customerAddress = cust.address
                                    customerDropdownOpen = false
                                },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                FieldLabel("Customer name (optional)")
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    placeholder = { Text("Customer / shop name (English or हिंदी)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_customer_name_input"),
                )

                Spacer(Modifier.height(6.dp))
                FieldLabel("Customer address (optional)")
                OutlinedTextField(
                    value = customerAddress,
                    onValueChange = { customerAddress = it },
                    placeholder = { Text("Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FieldLabel("Date")
                        OutlinedButton(
                            onClick = { showIsoDatePicker(context, dateIso) { dateIso = it } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(dateIso, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        FieldLabel("Invoice number")
                        OutlinedTextField(
                            value = invoiceNo,
                            onValueChange = { invoiceNo = it },
                            placeholder = { Text("001") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invoice_number_input"),
                        )
                    }
                }
            }
        }

        // Items Card (Exact L-to-R order: PRODUCT NAME | QTY | PRICE)
        item {
            FlatCard {
                Text("Items", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("PRODUCT NAME", style = MaterialTheme.typography.labelSmall, color = c.mutedText, modifier = Modifier.weight(2f))
                    Text("QTY", style = MaterialTheme.typography.labelSmall, color = c.mutedText, modifier = Modifier.weight(1f))
                    Text("PRICE (₹)", style = MaterialTheme.typography.labelSmall, color = c.mutedText, modifier = Modifier.weight(1.1f))
                }
                Spacer(Modifier.height(6.dp))

                rows.forEachIndexed { idx, row ->
                    val lineAmt = row.toLineItem().lineAmount
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = row.name,
                                onValueChange = { rows[idx] = row.copy(name = it) },
                                placeholder = { Text("Pari Hit / परी हिट", style = MaterialTheme.typography.bodySmall) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(2f)
                                    .testTag("item_name_$idx"),
                            )
                            OutlinedTextField(
                                value = row.qtyText,
                                onValueChange = { s ->
                                    if (s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) {
                                        rows[idx] = row.copy(qtyText = s)
                                    }
                                },
                                placeholder = { Text("0") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("item_qty_$idx"),
                            )
                            OutlinedTextField(
                                value = row.priceText,
                                onValueChange = { s ->
                                    if (s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1) {
                                        rows[idx] = row.copy(priceText = s)
                                    }
                                },
                                placeholder = { Text("0") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1.1f)
                                    .testTag("item_price_$idx"),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Item #${idx + 1} amount",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.mutedText,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = HisabCalculator.formatInr(lineAmt),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = c.onSurface,
                                )
                                if (rows.size > 1) {
                                    IconButton(
                                        onClick = { rows.removeAt(idx) },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item", tint = c.mutedText, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = c.outline)
                        Spacer(Modifier.height(8.dp))
                    }
                }

                OutlinedButton(
                    onClick = { rows.add(EditableRow()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_add_item_button"),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add another item")
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Total qty: ${HisabCalculator.formatQty(liveQty)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurface,
                    )
                    Text(
                        text = HisabCalculator.formatInr(liveTotal),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = c.primary,
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    viewModel.saveInvoice(
                        existingInvoice = editingInvoice,
                        invoiceNo = invoiceNo,
                        dateIso = dateIso,
                        sellerName = sellerName,
                        customerId = selectedCustomerId,
                        customerName = customerName,
                        customerAddress = customerAddress,
                        items = lineItems,
                        onSaved = onSaved,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("invoice_save_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
            ) {
                Text("Save & view invoice", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
