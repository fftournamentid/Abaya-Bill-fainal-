package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BillingCustomerEntity::class,
        BillingInvoiceEntity::class,
        BillingPaymentEntity::class,
        HisabPartyEntity::class,
        HisabEntryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun billingDao(): BillingDao
    abstract fun hisabDao(): HisabDao
    abstract fun restoreDao(): RestoreDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "abaya_bill.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
