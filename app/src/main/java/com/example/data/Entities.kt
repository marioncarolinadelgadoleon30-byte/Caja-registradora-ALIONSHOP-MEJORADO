package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sku: String,
    val barcode: String,
    val category: String,
    val costUsd: Double,
    val priceUsd: Double,
    val divisaPriceUsd: Double = 0.0,
    val minStock: Int = 2,
    val notes: String = "",
    val drawableResName: String = "",
    val imageBase64: String = "",
    val isSingleStock: Boolean = true,
    val singleStockQty: Int = 0,
    val wholesaleMinQty: Int = 0,
    val wholesalePriceUsd: Double = 0.0,
    val wholesaleDiscountPct: Double = 0.0,
    val wholesaleRateType: String = WholesaleRateType.BCV.name,
    val allowIndividualSale: Boolean = false,
    val damaPriceUsd: Double = 0.0,
    val caballeroPriceUsd: Double = 0.0,
    val looseDamaQty: Int = 0,
    val looseCaballeroQty: Int = 0,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "color_variants",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("productId")]
)
data class ColorVariantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val colorName: String,
    val colorHex: String,
    val quantity: Int
)

data class ProductWithVariantsRelation(
    @Embedded val product: ProductEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "productId"
    )
    val variants: List<ColorVariantEntity>
) {
    fun toDomain() = ProductWithVariants(product, variants.sortedBy { it.id })
}

@Entity(tableName = "invoices")
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val timestamp: Long = System.currentTimeMillis(),
    val customerName: String = "Cliente General",
    val customerCedula: String = "",
    val customerPhone: String = "",
    val rateType: String = RateType.BCV.name,
    val rateValue: Double,
    val subtotalUsd: Double,
    val discountUsd: Double = 0.0,
    val totalUsd: Double,
    val totalBs: Double,
    val paymentsJson: String,
    val fiadoBalanceUsd: Double = 0.0,
    val changeUsd: Double = 0.0,
    val changeBs: Double = 0.0,
    val isWholesale: Boolean = false,
    val wholesaleSavingsUsd: Double = 0.0,
    val notes: String = "",
    val refundedUsd: Double = 0.0,
    val refundStatus: String = RefundStatus.NONE.name,
    val bcvRateUsed: Double = 0.0,
    val binanceRateUsed: Double = 0.0
)

@Entity(
    tableName = "invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("invoiceId")]
)
data class InvoiceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val productId: Long?,
    val productName: String,
    val variantId: Long?,
    val colorName: String?,
    val colorHex: String?,
    val quantity: Double,
    val unitPriceUsd: Double,
    val unitCostUsd: Double,
    val itemDiscountUsd: Double = 0.0,
    val isManualService: Boolean = false
)

data class InvoiceWithItemsRelation(
    @Embedded val invoice: InvoiceEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "invoiceId"
    )
    val items: List<InvoiceItemEntity>
) {
    fun toDomain() = InvoiceWithItems(invoice, items.sortedBy { it.id })
}

@Entity(tableName = "fiado_accounts")
data class FiadoAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerName: String,
    val customerCedula: String = "",
    val customerPhone: String = "",
    val invoiceId: Long,
    val invoiceNumber: String,
    val initialDebtUsd: Double,
    val balanceUsd: Double,
    val createdAt: Long = System.currentTimeMillis(),
    val lastPaymentAt: Long? = null
)

@Entity(
    tableName = "fiado_payments",
    foreignKeys = [
        ForeignKey(
            entity = FiadoAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["fiadoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("fiadoId")]
)
data class FiadoPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fiadoId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val amountUsd: Double,
    val paymentsJson: String,
    val rateType: String,
    val rateValue: Double,
    val note: String = "",
    val entryType: String = FiadoEntryType.ABONO
)

@Entity(
    tableName = "fiado_charges",
    foreignKeys = [
        ForeignKey(
            entity = FiadoAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["fiadoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("fiadoId"), Index("invoiceId")]
)
data class FiadoChargeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fiadoId: Long,
    val invoiceId: Long,
    val invoiceNumber: String,
    val timestamp: Long = System.currentTimeMillis(),
    val amountUsd: Double,
    val itemsJson: String = "[]"
)

data class FiadoWithPaymentsRelation(
    @Embedded val account: FiadoAccountEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "fiadoId"
    )
    val payments: List<FiadoPaymentEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "fiadoId"
    )
    val charges: List<FiadoChargeEntity> = emptyList()
) {
    fun toDomain() = FiadoWithPayments(
        account = account,
        payments = payments.sortedByDescending { it.timestamp },
        charges = charges.sortedByDescending { it.timestamp }
    )
}

@Entity(tableName = "cash_shifts")
data class CashShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val openedAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null,
    val openingUsd: Double = 0.0,
    val openingBs: Double = 0.0,
    val closingActualUsd: Double? = null,
    val closingActualBs: Double? = null,
    val isOpen: Boolean = true,
    val notes: String = ""
)

@Entity(
    tableName = "cash_expenses",
    indices = [Index("shiftId")]
)
data class CashExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shiftId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val description: String,
    val amountUsd: Double,
    val amountBs: Double,
    val isUsd: Boolean = true,
    val category: String = "Otros",
    val paymentMethod: String = "Efectivo USD",
    val originalAmount: Double = 0.0,
    val currency: String = "USDT",
    val usdtRateUsed: Double = 0.0,
    val realUsdtAmount: Double = 0.0
) {
    val isBsExpense: Boolean
        get() = !isUsd || currency.equals("BS", ignoreCase = true)

    val effectiveCurrency: String
        get() = currency.ifBlank { if (isUsd) "USDT" else "BS" }

    val effectiveOriginalAmount: Double
        get() = when {
            originalAmount > 0.0 -> originalAmount
            isBsExpense -> amountBs
            else -> amountUsd
        }

    fun effectiveRealUsdt(fallbackUsdtRate: Double): Double {
        if (realUsdtAmount > 0.0) return InvoiceReceiptHelper.round2(realUsdtAmount)
        return if (isBsExpense) {
            val rate = when {
                usdtRateUsed > 0.0 -> usdtRateUsed
                fallbackUsdtRate > 0.0 -> fallbackUsdtRate
                else -> 52.0
            }
            InvoiceReceiptHelper.round2((effectiveOriginalAmount / rate).coerceAtLeast(0.0))
        } else {
            InvoiceReceiptHelper.round2(effectiveOriginalAmount.coerceAtLeast(0.0))
        }
    }
}

@Entity(
    tableName = "p2p_exchanges",
    indices = [Index("shiftId")]
)
data class P2PExchangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shiftId: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val amountBs: Double,
    val binanceRateUsed: Double,
    val referenceUsdtRate: Double,
    val usdtReceived: Double,
    val exchangeAdjustmentUsdt: Double,
    val notes: String = ""
)

@Entity(tableName = "quotes")
data class QuoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val quoteNumber: String,
    val timestamp: Long = System.currentTimeMillis(),
    val customerName: String = "Cliente General",
    val customerCedula: String = "",
    val customerPhone: String = "",
    val rateType: String = RateType.BCV.name,
    val rateValue: Double,
    val subtotalUsd: Double,
    val discountUsd: Double = 0.0,
    val totalUsd: Double,
    val totalBs: Double,
    val itemsJson: String,
    val status: String = QuoteStatus.PENDING.name,
    val notes: String = "",
    val isDelivery: Boolean = false,
    val deliveryAddress: String = "",
    val deliveryCostUsd: Double = 0.0,
    val deliveryNote: String = "",
    val validityText: String = "",
    val wholesaleSavingsUsd: Double = 0.0,
    val bcvTotalBs: Double = 0.0,
    val binanceTotalBs: Double = 0.0
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val cedula: String = "",
    val phone: String = "",
    val isWholesale: Boolean = false,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "refunds",
    indices = [Index("invoiceId"), Index("shiftId")]
)
data class RefundEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val refundNumber: String,
    val invoiceId: Long,
    val invoiceNumber: String,
    val shiftId: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val customerName: String,
    val customerCedula: String = "",
    val refundMethod: String = PaymentMethod.EFECTIVO_USD.name,
    val rateType: String = RateType.BCV.name,
    val rateValue: Double,
    val amountUsd: Double,
    val amountBs: Double,
    val totalCostUsd: Double = 0.0,
    val reason: String = "",
    val isFullRefund: Boolean = false
)

@Entity(
    tableName = "refund_items",
    foreignKeys = [
        ForeignKey(
            entity = RefundEntity::class,
            parentColumns = ["id"],
            childColumns = ["refundId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("refundId"), Index("invoiceId")]
)
data class RefundItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val refundId: Long,
    val invoiceId: Long,
    val invoiceItemId: Long,
    val productId: Long?,
    val productName: String,
    val variantId: Long?,
    val colorName: String?,
    val colorHex: String?,
    val quantity: Double,
    val unitPriceUsd: Double,
    val unitCostUsd: Double,
    val refundAmountUsd: Double,
    val isManualService: Boolean = false,
    val setSaleOption: String? = null
)

data class RefundWithItemsRelation(
    @Embedded val refund: RefundEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "refundId"
    )
    val items: List<RefundItemEntity>
) {
    fun toDomain() = RefundWithItems(refund, items.sortedBy { it.id })
}

