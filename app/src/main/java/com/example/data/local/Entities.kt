package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object CustomerEntryType {
    const val GAVE = "GAVE" // Credit / goods given -> increases what customer owes
    const val GOT = "GOT"   // Payment received -> decreases what customer owes
}

/**
 * Unified Customer entity serving both Invoicing and Credit Ledger (one customer = one balance).
 */
@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val mobile: String = "",
    val category: String = "General",
    val openingBalance: Double = 0.0,
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Manual ledger entry ("You Gave" / "You Got" / payment received) for a customer.
 */
@Entity(
    tableName = "customer_ledger_entries",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("customerId"), Index("dateMillis")],
)
data class CustomerLedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val customerId: Long,
    val entryType: String, // CustomerEntryType.GAVE or GOT
    val amount: Double,
    val note: String = "",
    val dateIso: String,
    val dateMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Wholesale A4 Invoice (stores designId & colorId per invoice so old invoices never change).
 */
@Entity(
    tableName = "billing_invoices",
    indices = [Index("customerId"), Index("createdAt")],
)
data class BillingInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val invoiceNo: String,
    val dateIso: String,
    val designId: String = "d1",
    val colorId: String = "c2", // Orange & White default
    val sellerName: String = "",
    val customerId: Long? = null,
    val customerName: String = "",
    val customerAddress: String = "",
    val itemsJson: String = "[]",
    val totalAmount: Double = 0.0,
    val totalQty: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Factory Worker (Tailor, Cutter, Finisher, Helper, or custom role) paid per piece.
 */
@Entity(tableName = "workers")
data class WorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val phone: String = "",
    val role: String = "Tailor",
    val openingBalance: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Piece-work record for a worker: amount = pieces * ratePerPiece.
 */
@Entity(
    tableName = "worker_work_entries",
    foreignKeys = [
        ForeignKey(
            entity = WorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("workerId"), Index("dateMillis")],
)
data class WorkerWorkEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val workerId: Long,
    val pieceName: String,
    val pieces: Double,
    val ratePerPiece: Double,
    val amount: Double,
    val dateIso: String,
    val dateMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Cash / UPI / Advance payment given to a worker.
 */
@Entity(
    tableName = "worker_payments",
    foreignKeys = [
        ForeignKey(
            entity = WorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("workerId"), Index("dateMillis")],
)
data class WorkerPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val workerId: Long,
    val amount: Double,
    val note: String = "",
    val dateIso: String,
    val dateMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Remembers the last rate used for each piece name for instant auto-fill when adding work.
 */
@Entity(tableName = "piece_rate_memory")
data class PieceRateMemoryEntity(
    @PrimaryKey val pieceNameKey: String,
    val displayName: String,
    val lastRate: Double,
    val updatedAt: Long = System.currentTimeMillis(),
)
