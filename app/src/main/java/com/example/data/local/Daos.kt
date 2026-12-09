package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE ASC")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY id ASC")
    suspend fun getAllCustomersOnce(): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: CustomerEntity): Long

    @Delete
    suspend fun deleteCustomer(customer: CustomerEntity)

    @Query("SELECT * FROM customer_ledger_entries ORDER BY dateMillis DESC, createdAt DESC, id DESC")
    fun observeAllLedgerEntries(): Flow<List<CustomerLedgerEntryEntity>>

    @Query("SELECT * FROM customer_ledger_entries ORDER BY id ASC")
    suspend fun getAllLedgerEntriesOnce(): List<CustomerLedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLedgerEntry(entry: CustomerLedgerEntryEntity): Long

    @Query("DELETE FROM customer_ledger_entries WHERE id = :id")
    suspend fun deleteLedgerEntry(id: Long)

    @Query("SELECT * FROM billing_invoices ORDER BY createdAt DESC, id DESC")
    fun observeInvoices(): Flow<List<BillingInvoiceEntity>>

    @Query("SELECT * FROM billing_invoices ORDER BY id ASC")
    suspend fun getAllInvoicesOnce(): List<BillingInvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvoice(invoice: BillingInvoiceEntity): Long

    @Query("UPDATE billing_invoices SET designId = :designId, colorId = :colorId WHERE id = :id")
    suspend fun updateInvoiceStyle(id: Long, designId: String, colorId: String)

    @Query("DELETE FROM billing_invoices WHERE id = :id")
    suspend fun deleteInvoice(id: Long)
}

@Dao
interface WorkerDao {
    @Query("SELECT * FROM workers ORDER BY name COLLATE NOCASE ASC")
    fun observeWorkers(): Flow<List<WorkerEntity>>

    @Query("SELECT * FROM workers ORDER BY id ASC")
    suspend fun getAllWorkersOnce(): List<WorkerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorker(worker: WorkerEntity): Long

    @Delete
    suspend fun deleteWorker(worker: WorkerEntity)

    @Query("SELECT * FROM worker_work_entries ORDER BY dateMillis DESC, createdAt DESC, id DESC")
    fun observeAllWorkEntries(): Flow<List<WorkerWorkEntryEntity>>

    @Query("SELECT * FROM worker_work_entries ORDER BY id ASC")
    suspend fun getAllWorkEntriesOnce(): List<WorkerWorkEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkEntry(entry: WorkerWorkEntryEntity): Long

    @Query("DELETE FROM worker_work_entries WHERE id = :id")
    suspend fun deleteWorkEntry(id: Long)

    @Query("SELECT * FROM worker_payments ORDER BY dateMillis DESC, createdAt DESC, id DESC")
    fun observeAllWorkerPayments(): Flow<List<WorkerPaymentEntity>>

    @Query("SELECT * FROM worker_payments ORDER BY id ASC")
    suspend fun getAllWorkerPaymentsOnce(): List<WorkerPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkerPayment(payment: WorkerPaymentEntity): Long

    @Query("DELETE FROM worker_payments WHERE id = :id")
    suspend fun deleteWorkerPayment(id: Long)

    @Query("SELECT * FROM piece_rate_memory ORDER BY updatedAt DESC")
    fun observePieceRates(): Flow<List<PieceRateMemoryEntity>>

    @Query("SELECT * FROM piece_rate_memory ORDER BY updatedAt DESC")
    suspend fun getAllPieceRatesOnce(): List<PieceRateMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPieceRate(rate: PieceRateMemoryEntity)
}

@Dao
interface RestoreDao {
    @Query("DELETE FROM customer_ledger_entries")
    suspend fun clearCustomerLedgerEntries()

    @Query("DELETE FROM billing_invoices")
    suspend fun clearInvoices()

    @Query("DELETE FROM customers")
    suspend fun clearCustomers()

    @Query("DELETE FROM worker_work_entries")
    suspend fun clearWorkerWorkEntries()

    @Query("DELETE FROM worker_payments")
    suspend fun clearWorkerPayments()

    @Query("DELETE FROM workers")
    suspend fun clearWorkers()

    @Query("DELETE FROM piece_rate_memory")
    suspend fun clearPieceRates()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomers(items: List<CustomerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomerLedgerEntries(items: List<CustomerLedgerEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoices(items: List<BillingInvoiceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkers(items: List<WorkerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkerWorkEntries(items: List<WorkerWorkEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkerPayments(items: List<WorkerPaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPieceRates(items: List<PieceRateMemoryEntity>)

    @Transaction
    suspend fun atomicReplaceAll(
        customers: List<CustomerEntity>,
        customerEntries: List<CustomerLedgerEntryEntity>,
        invoices: List<BillingInvoiceEntity>,
        workers: List<WorkerEntity>,
        workEntries: List<WorkerWorkEntryEntity>,
        workerPayments: List<WorkerPaymentEntity>,
        pieceRates: List<PieceRateMemoryEntity>,
    ) {
        clearCustomerLedgerEntries()
        clearInvoices()
        clearCustomers()
        clearWorkerWorkEntries()
        clearWorkerPayments()
        clearWorkers()
        clearPieceRates()

        if (customers.isNotEmpty()) insertCustomers(customers)
        if (customerEntries.isNotEmpty()) insertCustomerLedgerEntries(customerEntries)
        if (invoices.isNotEmpty()) insertInvoices(invoices)
        if (workers.isNotEmpty()) insertWorkers(workers)
        if (workEntries.isNotEmpty()) insertWorkerWorkEntries(workEntries)
        if (workerPayments.isNotEmpty()) insertWorkerPayments(workerPayments)
        if (pieceRates.isNotEmpty()) insertPieceRates(pieceRates)
    }
}
