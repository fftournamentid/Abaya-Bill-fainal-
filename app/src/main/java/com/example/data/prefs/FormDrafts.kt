package com.example.data.prefs

import org.json.JSONArray
import org.json.JSONObject

/**
 * Unfinished "Create Customer" draft stored locally so user input is never lost.
 */
data class CustomerDraft(
    val name: String = "",
    val mobile: String = "",
    val category: String = "General",
    val openingBalanceText: String = "",
    val address: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun hasContent(): Boolean =
        name.isNotBlank() ||
            mobile.isNotBlank() ||
            openingBalanceText.isNotBlank() ||
            address.isNotBlank() ||
            notes.isNotBlank() ||
            (category.isNotBlank() && category != "General")

    fun toJson(): String = JSONObject().apply {
        put("name", name)
        put("mobile", mobile)
        put("category", category)
        put("openingBalanceText", openingBalanceText)
        put("address", address)
        put("notes", notes)
        put("updatedAt", updatedAt)
    }.toString()

    companion object {
        fun fromJson(raw: String?): CustomerDraft? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                val draft = CustomerDraft(
                    name = obj.optString("name", ""),
                    mobile = obj.optString("mobile", ""),
                    category = obj.optString("category", "General").ifBlank { "General" },
                    openingBalanceText = obj.optString("openingBalanceText", ""),
                    address = obj.optString("address", ""),
                    notes = obj.optString("notes", ""),
                    updatedAt = obj.optLong("updatedAt", 0L),
                )
                if (draft.hasContent()) draft else null
            }.getOrNull()
        }
    }
}

data class InvoiceDraftRow(
    val name: String = "",
    val qtyText: String = "",
    val priceText: String = "",
) {
    fun hasContent(): Boolean =
        name.isNotBlank() || qtyText.isNotBlank() || priceText.isNotBlank()
}

/**
 * Unfinished "Create Invoice" draft stored locally so user input is never lost.
 */
data class InvoiceDraft(
    val sellerName: String = "",
    val selectedCustomerId: Long? = null,
    val customerName: String = "",
    val customerAddress: String = "",
    val dateIso: String = "",
    val invoiceNo: String = "",
    val rows: List<InvoiceDraftRow> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun hasContent(defaultSellerName: String = "", defaultInvoiceNo: String = ""): Boolean {
        val sellerChanged = sellerName.isNotBlank() && sellerName.trim() != defaultSellerName.trim()
        val numberChanged = invoiceNo.isNotBlank() && defaultInvoiceNo.isNotBlank() && invoiceNo.trim() != defaultInvoiceNo.trim()
        return sellerChanged ||
            numberChanged ||
            selectedCustomerId != null ||
            customerName.isNotBlank() ||
            customerAddress.isNotBlank() ||
            rows.any { it.hasContent() }
    }

    fun toJson(): String = JSONObject().apply {
        put("sellerName", sellerName)
        if (selectedCustomerId != null) put("selectedCustomerId", selectedCustomerId)
        put("customerName", customerName)
        put("customerAddress", customerAddress)
        put("dateIso", dateIso)
        put("invoiceNo", invoiceNo)
        put(
            "rows",
            JSONArray().apply {
                rows.forEach { r ->
                    put(
                        JSONObject().apply {
                            put("name", r.name)
                            put("qtyText", r.qtyText)
                            put("priceText", r.priceText)
                        }
                    )
                }
            },
        )
        put("updatedAt", updatedAt)
    }.toString()

    companion object {
        fun fromJson(raw: String?): InvoiceDraft? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                val rowsArr = obj.optJSONArray("rows") ?: JSONArray()
                val parsedRows = List(rowsArr.length()) { idx ->
                    val r = rowsArr.getJSONObject(idx)
                    InvoiceDraftRow(
                        name = r.optString("name", ""),
                        qtyText = r.optString("qtyText", ""),
                        priceText = r.optString("priceText", ""),
                    )
                }
                val cid = if (obj.has("selectedCustomerId") && !obj.isNull("selectedCustomerId")) {
                    obj.optLong("selectedCustomerId")
                } else {
                    null
                }
                val draft = InvoiceDraft(
                    sellerName = obj.optString("sellerName", ""),
                    selectedCustomerId = cid,
                    customerName = obj.optString("customerName", ""),
                    customerAddress = obj.optString("customerAddress", ""),
                    dateIso = obj.optString("dateIso", ""),
                    invoiceNo = obj.optString("invoiceNo", ""),
                    rows = parsedRows,
                    updatedAt = obj.optLong("updatedAt", 0L),
                )
                if (
                    draft.sellerName.isNotBlank() ||
                    draft.selectedCustomerId != null ||
                    draft.customerName.isNotBlank() ||
                    draft.customerAddress.isNotBlank() ||
                    draft.rows.any { it.hasContent() }
                ) {
                    draft
                } else {
                    null
                }
            }.getOrNull()
        }
    }
}
