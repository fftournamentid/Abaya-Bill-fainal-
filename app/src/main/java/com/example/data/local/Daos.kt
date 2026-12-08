package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface BillingDao {
    @Query("SELECT * FROM billing_customers ORDER BY name COLLATE NOCASE ASC")
    fun observeCustomers(): Flow<List<BillingCustomerEntity>>

    @Query("SELECT * FROM billing_customers")
    suspend fun getCustomersOnce(): List<BillingCustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: BillingCustomerEntity): Long

    @Delete
    suspend fun deleteCustomer(customer: BillingCustomerEntity)

    @Query("SELECT * FROM billing_invoices ORDER BY createdAt DESC, id DESC")
    fun observeInvoices(): Flow<List<BillingInvoiceEntity>>

    @Query("SELECT * FROM billing_invoices")
    suspend fun getInvoicesOnce(): List<BillingInvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvoice(invoice: BillingInvoiceEntity): Long

    @Query("UPDATE billing_invoices SET designId = :designId, colorId = :colorId WHERE id = :invoiceId")
    suspend fun updateInvoiceStyle(invoiceId: Long, designId: String, colorId: String)

    @Query("DELETE FROM billing_invoices WHERE id = :invoiceId")
    suspend fun deleteInvoiceById(invoiceId: Long)

    @Query("SELECT * FROM billing_payments ORDER BY dateIso DESC, createdAt DESC")
    fun observePayments(): Flow<List<BillingPaymentEntity>>

    @Query("SELECT * FROM billing_payments")
    suspend fun getPaymentsOnce(): List<BillingPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayment(payment: BillingPaymentEntity): Long

    @Query("DELETE FROM billing_payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: Long)

    @Query("DELETE FROM billing_payments")
    suspend fun clearPayments()

    @Query("DELETE FROM billing_invoices")
    suspend fun clearInvoices()

    @Query("DELETE FROM billing_customers")
    suspend fun clearCustomers()
}

@Dao
interface HisabDao {
    @Query("SELECT * FROM hisab_parties ORDER BY name COLLATE NOCASE ASC")
    fun observeParties(): Flow<List<HisabPartyEntity>>

    @Query("SELECT * FROM hisab_parties")
    suspend fun getPartiesOnce(): List<HisabPartyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParty(party: HisabPartyEntity): Long

    @Delete
    suspend fun deleteParty(party: HisabPartyEntity)

    @Query("SELECT * FROM hisab_entries ORDER BY dateMillis DESC, createdAt DESC, id DESC")
    fun observeEntries(): Flow<List<HisabEntryEntity>>

    @Query("SELECT * FROM hisab_entries")
    suspend fun getEntriesOnce(): List<HisabEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: HisabEntryEntity): Long

    @Query("DELETE FROM hisab_entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)

    @Query("DELETE FROM hisab_entries")
    suspend fun clearEntries()

    @Query("DELETE FROM hisab_parties")
    suspend fun clearParties()
}

@Dao
interface RestoreDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBillingCustomer(customer: BillingCustomerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBillingInvoice(invoice: BillingInvoiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBillingPayment(payment: BillingPaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHisabParty(party: HisabPartyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHisabEntry(entry: HisabEntryEntity): Long

    @Query("DELETE FROM billing_payments")
    suspend fun clearBillingPayments()

    @Query("DELETE FROM billing_invoices")
    suspend fun clearBillingInvoices()

    @Query("DELETE FROM billing_customers")
    suspend fun clearBillingCustomers()

    @Query("DELETE FROM hisab_entries")
    suspend fun clearHisabEntries()

    @Query("DELETE FROM hisab_parties")
    suspend fun clearHisabParties()

    @Transaction
    suspend fun atomicReplaceAll(
        billingCustomers: List<BillingCustomerEntity>,
        billingInvoices: List<BillingInvoiceEntity>,
        billingPayments: List<BillingPaymentEntity>,
        hisabParties: List<HisabPartyEntity>,
        hisabEntries: List<HisabEntryEntity>,
    ) {
        clearBillingPayments()
        clearBillingInvoices()
        clearBillingCustomers()
        clearHisabEntries()
        clearHisabParties()

        val custMap = mutableMapOf<Long, Long>()
        for (c in billingCustomers) {
            val newId = insertBillingCustomer(c)
            custMap[c.id] = newId
        }
        for (inv in billingInvoices) {
            val mappedCustId = inv.customerId?.let { custMap[it] }
            insertBillingInvoice(inv.copy(customerId = mappedCustId))
        }
        for (pay in billingPayments) {
            val mappedCustId = custMap[pay.customerId] ?: continue
            insertBillingPayment(pay.copy(customerId = mappedCustId))
        }

        val partyMap = mutableMapOf<Long, Long>()
        for (p in hisabParties) {
            val newId = insertHisabParty(p)
            partyMap[p.id] = newId
        }
        for (e in hisabEntries) {
            val mappedPartyId = partyMap[e.partyId] ?: continue
            insertHisabEntry(e.copy(partyId = mappedPartyId))
        }
    }
}
