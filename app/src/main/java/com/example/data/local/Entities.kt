package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// ---- Billing Entities (Abaya Bill) ----

@Entity(tableName = "billing_customers")
data class BillingCustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "billing_invoices",
    indices = [Index(value = ["customerId"]), Index(value = ["createdAt"])]
)
data class BillingInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val invoiceNo: String,
    val dateIso: String,
    val designId: String = "d1",
    val colorId: String = "t3",
    val sellerName: String = "",
    val customerId: Long? = null,
    val customerName: String = "",
    val customerAddress: String = "",
    val itemsJson: String,
    val totalAmount: Double,
    val totalQty: Double,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "billing_payments",
    foreignKeys = [
        ForeignKey(
            entity = BillingCustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["customerId"])]
)
data class BillingPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val customerId: Long,
    val dateIso: String,
    val amount: Double,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

// ---- My Hisab Entities (Separate Digital Credit Ledger) ----

object PartyType {
    const val CUSTOMER = "CUSTOMER"
    const val SUPPLIER = "SUPPLIER"
}

object HisabEntryType {
    const val GAVE = "GAVE" // You Gave ₹ (increases customer debt / reduces supplier debt)
    const val GOT = "GOT"   // You Got ₹ (reduces customer debt / increases supplier debt)
}

@Entity(tableName = "hisab_parties")
data class HisabPartyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val partyType: String = PartyType.CUSTOMER,
    val mobile: String = "",
    val category: String = "General",
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "hisab_entries",
    foreignKeys = [
        ForeignKey(
            entity = HisabPartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["partyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["partyId"]), Index(value = ["dateMillis"])]
)
data class HisabEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val partyId: Long,
    val entryType: String, // GAVE or GOT
    val amount: Double,
    val note: String = "",
    val dateIso: String,
    val dateMillis: Long = System.currentTimeMillis(),
    val isOpening: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)
