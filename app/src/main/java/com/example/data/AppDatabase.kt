package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProductEntity::class,
        ColorVariantEntity::class,
        InvoiceEntity::class,
        InvoiceItemEntity::class,
        FiadoAccountEntity::class,
        FiadoPaymentEntity::class,
        FiadoChargeEntity::class,
        CashShiftEntity::class,
        CashExpenseEntity::class,
        QuoteEntity::class,
        CustomerEntity::class,
        RefundEntity::class,
        RefundItemEntity::class,
        P2PExchangeEntity::class
    ],
    version = 12,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun fiadoDao(): FiadoDao
    abstract fun cashDao(): CashDao
    abstract fun quoteDao(): QuoteDao
    abstract fun customerDao(): CustomerDao
    abstract fun refundDao(): RefundDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN divisaPriceUsd REAL NOT NULL DEFAULT 0.0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN imageBase64 TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cash_expenses ADD COLUMN category TEXT NOT NULL DEFAULT 'Otros'")
                db.execSQL("ALTER TABLE cash_expenses ADD COLUMN paymentMethod TEXT NOT NULL DEFAULT 'Efectivo USD'")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE invoices ADD COLUMN customerCedula TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE fiado_accounts ADD COLUMN customerCedula TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS quotes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        quoteNumber TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        customerName TEXT NOT NULL,
                        customerCedula TEXT NOT NULL,
                        customerPhone TEXT NOT NULL,
                        rateType TEXT NOT NULL,
                        rateValue REAL NOT NULL,
                        subtotalUsd REAL NOT NULL,
                        discountUsd REAL NOT NULL,
                        totalUsd REAL NOT NULL,
                        totalBs REAL NOT NULL,
                        itemsJson TEXT NOT NULL,
                        status TEXT NOT NULL,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN wholesaleMinQty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE products ADD COLUMN wholesalePriceUsd REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE products ADD COLUMN wholesaleDiscountPct REAL NOT NULL DEFAULT 0.0")

                // Roll any existing color variant stock into total stock (singleStockQty) without losing units.
                db.execSQL(
                    """
                    UPDATE products
                    SET singleStockQty = CASE
                        WHEN isSingleStock = 0 THEN COALESCE((SELECT SUM(quantity) FROM color_variants WHERE color_variants.productId = products.id), singleStockQty)
                        ELSE singleStockQty
                    END,
                    isSingleStock = 1
                    """.trimIndent()
                )

                db.execSQL("ALTER TABLE invoices ADD COLUMN isWholesale INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE invoices ADD COLUMN wholesaleSavingsUsd REAL NOT NULL DEFAULT 0.0")

                db.execSQL("ALTER TABLE quotes ADD COLUMN isDelivery INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE quotes ADD COLUMN deliveryAddress TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE quotes ADD COLUMN deliveryCostUsd REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE quotes ADD COLUMN deliveryNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE quotes ADD COLUMN validityText TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE quotes ADD COLUMN wholesaleSavingsUsd REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE quotes ADD COLUMN bcvTotalBs REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE quotes ADD COLUMN binanceTotalBs REAL NOT NULL DEFAULT 0.0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS customers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        cedula TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        isWholesale INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN allowIndividualSale INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE products ADD COLUMN damaPriceUsd REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE products ADD COLUMN caballeroPriceUsd REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE products ADD COLUMN looseDamaQty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE products ADD COLUMN looseCaballeroQty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE products ADD COLUMN isActive INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE invoices ADD COLUMN refundedUsd REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE invoices ADD COLUMN refundStatus TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE fiado_payments ADD COLUMN entryType TEXT NOT NULL DEFAULT 'ABONO'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fiado_charges (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        fiadoId INTEGER NOT NULL,
                        invoiceId INTEGER NOT NULL,
                        invoiceNumber TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        amountUsd REAL NOT NULL,
                        itemsJson TEXT NOT NULL,
                        FOREIGN KEY(fiadoId) REFERENCES fiado_accounts(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fiado_charges_fiadoId ON fiado_charges(fiadoId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fiado_charges_invoiceId ON fiado_charges(invoiceId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS refunds (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        refundNumber TEXT NOT NULL,
                        invoiceId INTEGER NOT NULL,
                        invoiceNumber TEXT NOT NULL,
                        shiftId INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL,
                        customerName TEXT NOT NULL,
                        customerCedula TEXT NOT NULL,
                        refundMethod TEXT NOT NULL,
                        rateType TEXT NOT NULL,
                        rateValue REAL NOT NULL,
                        amountUsd REAL NOT NULL,
                        amountBs REAL NOT NULL,
                        totalCostUsd REAL NOT NULL,
                        reason TEXT NOT NULL,
                        isFullRefund INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_refunds_invoiceId ON refunds(invoiceId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_refunds_shiftId ON refunds(shiftId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS refund_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        refundId INTEGER NOT NULL,
                        invoiceId INTEGER NOT NULL,
                        invoiceItemId INTEGER NOT NULL,
                        productId INTEGER,
                        productName TEXT NOT NULL,
                        variantId INTEGER,
                        colorName TEXT,
                        colorHex TEXT,
                        quantity REAL NOT NULL,
                        unitPriceUsd REAL NOT NULL,
                        unitCostUsd REAL NOT NULL,
                        refundAmountUsd REAL NOT NULL,
                        isManualService INTEGER NOT NULL,
                        setSaleOption TEXT,
                        FOREIGN KEY(refundId) REFERENCES refunds(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_refund_items_refundId ON refund_items(refundId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_refund_items_invoiceId ON refund_items(invoiceId)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN wholesaleRateType TEXT NOT NULL DEFAULT 'BCV'")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE invoices ADD COLUMN bcvRateUsed REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE invoices ADD COLUMN binanceRateUsed REAL NOT NULL DEFAULT 0.0")
                db.execSQL("UPDATE invoices SET bcvRateUsed = rateValue, binanceRateUsed = rateValue WHERE bcvRateUsed = 0.0 AND binanceRateUsed = 0.0")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cash_expenses ADD COLUMN originalAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE cash_expenses ADD COLUMN currency TEXT NOT NULL DEFAULT 'USDT'")
                db.execSQL("ALTER TABLE cash_expenses ADD COLUMN usdtRateUsed REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE cash_expenses ADD COLUMN realUsdtAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL(
                    """
                    UPDATE cash_expenses
                    SET originalAmount = CASE WHEN isUsd = 1 THEN amountUsd ELSE amountBs END,
                        currency = CASE WHEN isUsd = 1 THEN 'USDT' ELSE 'BS' END,
                        realUsdtAmount = amountUsd
                    WHERE originalAmount = 0.0 AND realUsdtAmount = 0.0
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS p2p_exchanges (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        shiftId INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL,
                        amountBs REAL NOT NULL,
                        binanceRateUsed REAL NOT NULL,
                        referenceUsdtRate REAL NOT NULL,
                        usdtReceived REAL NOT NULL,
                        exchangeAdjustmentUsdt REAL NOT NULL,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_p2p_exchanges_shiftId ON p2p_exchanges(shiftId)")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "alionshop_store_db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
