package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.BillingCustomerEntity
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.BillingPaymentEntity
import com.example.data.local.HisabCalculator
import com.example.data.local.HisabEntryEntity
import com.example.data.local.HisabPartyEntity
import com.example.data.prefs.BusinessDetails
import com.example.data.prefs.UpiProfile
import org.json.JSONArray
import org.json.JSONObject

data class FullBackupSnapshot(
    val version: Int = 2,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val business: BusinessDetails,
    val nextInvoiceNo: Int,
    val defaultDesignId: String,
    val defaultColorId: String,
    val upi: UpiProfile,
    val customCategories: List<String>,
    val billingCustomers: List<BillingCustomerEntity>,
    val billingInvoices: List<BillingInvoiceEntity>,
    val billingPayments: List<BillingPaymentEntity>,
    val hisabParties: List<HisabPartyEntity>,
    val hisabEntries: List<HisabEntryEntity>,
)

object BackupManager {

    fun toJson(snapshot: FullBackupSnapshot): String {
        val root = JSONObject().apply {
            put("app", "AbayaBill")
            put("version", snapshot.version)
            put("exportedAtMillis", snapshot.exportedAtMillis)
            put("no", snapshot.nextInvoiceNo)
            put("des", snapshot.defaultDesignId)
            put("lay", snapshot.defaultColorId)
            put(
                "seller",
                JSONObject().apply {
                    put("name", snapshot.business.name)
                    put("addr", snapshot.business.address)
                    put("phone", snapshot.business.phone)
                }
            )
            put(
                "upi",
                JSONObject().apply {
                    put("upiId", snapshot.upi.upiId)
                    put("payeeName", snapshot.upi.payeeName)
                }
            )
            put("customCategories", JSONArray(snapshot.customCategories))
            put(
                "customers",
                JSONArray().apply {
                    snapshot.billingCustomers.forEach { c ->
                        put(
                            JSONObject().apply {
                                put("id", c.id)
                                put("name", c.name)
                                put("phone", c.phone)
                                put("addr", c.address)
                                put("createdAt", c.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "invoices",
                JSONArray().apply {
                    snapshot.billingInvoices.forEach { inv ->
                        put(
                            JSONObject().apply {
                                put("id", inv.id)
                                put("no", inv.invoiceNo)
                                put("date", inv.dateIso)
                                put("design", inv.designId)
                                put("layout", inv.colorId)
                                put("sellerName", inv.sellerName)
                                if (inv.customerId != null) put("custId", inv.customerId)
                                put("custName", inv.customerName)
                                put("custAddr", inv.customerAddress)
                                put("items", JSONArray(inv.itemsJson.ifBlank { "[]" }))
                                put("total", inv.totalAmount)
                                put("totalQty", inv.totalQty)
                                put("createdAt", inv.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "payments",
                JSONArray().apply {
                    snapshot.billingPayments.forEach { pay ->
                        put(
                            JSONObject().apply {
                                put("id", pay.id)
                                put("custId", pay.customerId)
                                put("date", pay.dateIso)
                                put("amt", pay.amount)
                                put("note", pay.note)
                                put("createdAt", pay.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "hisabParties",
                JSONArray().apply {
                    snapshot.hisabParties.forEach { p ->
                        put(
                            JSONObject().apply {
                                put("id", p.id)
                                put("name", p.name)
                                put("partyType", p.partyType)
                                put("mobile", p.mobile)
                                put("category", p.category)
                                put("address", p.address)
                                put("notes", p.notes)
                                put("createdAt", p.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "hisabEntries",
                JSONArray().apply {
                    snapshot.hisabEntries.forEach { e ->
                        put(
                            JSONObject().apply {
                                put("id", e.id)
                                put("partyId", e.partyId)
                                put("entryType", e.entryType)
                                put("amount", e.amount)
                                put("note", e.note)
                                put("dateIso", e.dateIso)
                                put("dateMillis", e.dateMillis)
                                put("isOpening", e.isOpening)
                                put("createdAt", e.createdAt)
                            }
                        )
                    }
                }
            )
        }
        return root.toString(2)
    }

    /**
     * Parses both native Abaya Bill backups and legacy prototype abaya-bill-backup.json files!
     */
    fun parseJson(jsonText: String): FullBackupSnapshot {
        val root = JSONObject(jsonText)
        if (!root.has("invoices") && !root.has("hisabParties")) {
            error("Not a valid Abaya Bill backup file")
        }

        val sellerObj = root.optJSONObject("seller")
        val business = BusinessDetails(
            name = sellerObj?.optString("name", "") ?: "",
            address = sellerObj?.optString("addr", "") ?: "",
            phone = sellerObj?.optString("phone", "") ?: "",
        )

        val upiObj = root.optJSONObject("upi")
        val upi = UpiProfile(
            upiId = upiObj?.optString("upiId", "") ?: "",
            payeeName = upiObj?.optString("payeeName", "") ?: "",
        )

        val catArr = root.optJSONArray("customCategories")
        val cats = if (catArr != null) {
            List(catArr.length()) { catArr.optString(it) }.filter { it.isNotBlank() }
        } else emptyList()

        val custArr = root.optJSONArray("customers") ?: JSONArray()
        val billingCustomers = List(custArr.length()) { i ->
            val o = custArr.getJSONObject(i)
            BillingCustomerEntity(
                id = o.optLong("id", (i + 1).toLong()),
                name = o.getString("name"),
                phone = o.optString("phone", ""),
                address = o.optString("addr", o.optString("address", "")),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }

        val invArr = root.optJSONArray("invoices") ?: JSONArray()
        val billingInvoices = List(invArr.length()) { i ->
            val o = invArr.getJSONObject(i)
            val itemsRaw = o.optJSONArray("items")?.toString() ?: o.optString("itemsJson", "[]")
            val parsedItems = HisabCalculator.parseItems(itemsRaw)
            val computedTotal = o.optDouble("total", Double.NaN).let {
                if (it.isNaN()) HisabCalculator.calculateInvoiceTotal(parsedItems) else HisabCalculator.round2(it)
            }
            val computedQty = o.optDouble("totalQty", Double.NaN).let {
                if (it.isNaN()) HisabCalculator.calculateInvoiceQty(parsedItems) else HisabCalculator.round2(it)
            }
            BillingInvoiceEntity(
                id = o.optLong("id", (i + 1).toLong()),
                invoiceNo = o.optString("no", HisabCalculator.padInvoiceNo(i + 1)),
                dateIso = o.optString("date", HisabCalculator.todayIso()),
                designId = o.optString("design", "d1"),
                colorId = o.optString("layout", "t3"),
                sellerName = o.optString("sellerName", business.name),
                customerId = if (o.has("custId") && !o.isNull("custId")) o.optLong("custId") else null,
                customerName = o.optString("custName", ""),
                customerAddress = o.optString("custAddr", ""),
                itemsJson = itemsRaw,
                totalAmount = computedTotal,
                totalQty = computedQty,
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }

        val payArr = root.optJSONArray("payments") ?: JSONArray()
        val billingPayments = List(payArr.length()) { i ->
            val o = payArr.getJSONObject(i)
            BillingPaymentEntity(
                id = o.optLong("id", (i + 1).toLong()),
                customerId = o.getLong("custId"),
                dateIso = o.optString("date", HisabCalculator.todayIso()),
                amount = HisabCalculator.round2(o.getDouble("amt")),
                note = o.optString("note", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }

        val hpArr = root.optJSONArray("hisabParties") ?: JSONArray()
        val hisabParties = List(hpArr.length()) { i ->
            val o = hpArr.getJSONObject(i)
            HisabPartyEntity(
                id = o.optLong("id", (i + 1).toLong()),
                name = o.getString("name"),
                partyType = o.optString("partyType", "CUSTOMER"),
                mobile = o.optString("mobile", ""),
                category = o.optString("category", "General"),
                address = o.optString("address", ""),
                notes = o.optString("notes", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }

        val heArr = root.optJSONArray("hisabEntries") ?: JSONArray()
        val hisabEntries = List(heArr.length()) { i ->
            val o = heArr.getJSONObject(i)
            val dateIso = o.optString("dateIso", HisabCalculator.todayIso())
            HisabEntryEntity(
                id = o.optLong("id", (i + 1).toLong()),
                partyId = o.getLong("partyId"),
                entryType = o.getString("entryType"),
                amount = HisabCalculator.round2(o.getDouble("amount")),
                note = o.optString("note", ""),
                dateIso = dateIso,
                dateMillis = o.optLong("dateMillis", HisabCalculator.isoToMillis(dateIso)),
                isOpening = o.optBoolean("isOpening", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }

        val maxInvNo = billingInvoices.mapNotNull { it.invoiceNo.toIntOrNull() }.maxOrNull() ?: 0
        val nextNo = maxOf(root.optInt("no", 1), maxInvNo + 1)

        return FullBackupSnapshot(
            version = root.optInt("version", 1),
            exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
            business = business,
            nextInvoiceNo = nextNo,
            defaultDesignId = root.optString("des", "d1"),
            defaultColorId = root.optString("lay", "t3"),
            upi = upi,
            customCategories = cats,
            billingCustomers = billingCustomers,
            billingInvoices = billingInvoices,
            billingPayments = billingPayments,
            hisabParties = hisabParties,
            hisabEntries = hisabEntries,
        )
    }

    fun writeToUri(context: Context, uri: Uri, jsonText: String) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(jsonText.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Unable to open destination file")
    }

    fun readFromUri(context: Context, uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: error("Unable to open backup file")
    }
}
