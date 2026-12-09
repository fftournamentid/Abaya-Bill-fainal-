package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CustomerEntity::class,
        CustomerLedgerEntryEntity::class,
        BillingInvoiceEntity::class,
        WorkerEntity::class,
        WorkerWorkEntryEntity::class,
        WorkerPaymentEntity::class,
        PieceRateMemoryEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun workerDao(): WorkerDao
    abstract fun restoreDao(): RestoreDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Safe non-destructive migration from v1 (separate billing_customers + hisab_parties)
         * to v2 (unified customers + customer_ledger_entries + workers + piece_rate_memory).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `customers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `mobile` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `openingBalance` REAL NOT NULL,
                        `address` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `customer_ledger_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `customerId` INTEGER NOT NULL,
                        `entryType` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_ledger_entries_customerId` ON `customer_ledger_entries` (`customerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_ledger_entries_dateMillis` ON `customer_ledger_entries` (`dateMillis`)")

                // Carry over v1 billing_customers and billing_payments into unified customers & GOT entries
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `customers` (`id`, `name`, `mobile`, `category`, `openingBalance`, `address`, `notes`, `createdAt`)
                    SELECT `id`, `name`, `phone`, 'General', 0.0, `address`, '', `createdAt` FROM `billing_customers`
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `customer_ledger_entries` (`customerId`, `entryType`, `amount`, `note`, `dateIso`, `dateMillis`, `createdAt`)
                    SELECT `customerId`, 'GOT', `amount`, `note`, `dateIso`, `createdAt`, `createdAt` FROM `billing_payments`
                    WHERE `customerId` IN (SELECT `id` FROM `customers`)
                    """.trimIndent()
                )

                // Create Workers tables
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `openingBalance` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `worker_work_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `workerId` INTEGER NOT NULL,
                        `pieceName` TEXT NOT NULL,
                        `pieces` REAL NOT NULL,
                        `ratePerPiece` REAL NOT NULL,
                        `amount` REAL NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`workerId`) REFERENCES `workers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_worker_work_entries_workerId` ON `worker_work_entries` (`workerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_worker_work_entries_dateMillis` ON `worker_work_entries` (`dateMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `worker_payments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `workerId` INTEGER NOT NULL,
                        `amount` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`workerId`) REFERENCES `workers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_worker_payments_workerId` ON `worker_payments` (`workerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_worker_payments_dateMillis` ON `worker_payments` (`dateMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `piece_rate_memory` (
                        `pieceNameKey` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `lastRate` REAL NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`pieceNameKey`)
                    )
                    """.trimIndent()
                )

                // Drop obsolete v1 tables after migrating their data
                db.execSQL("DROP TABLE IF EXISTS `billing_payments`")
                db.execSQL("DROP TABLE IF EXISTS `billing_customers`")
                db.execSQL("DROP TABLE IF EXISTS `hisab_entries`")
                db.execSQL("DROP TABLE IF EXISTS `hisab_parties`")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "abaya_bill.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
