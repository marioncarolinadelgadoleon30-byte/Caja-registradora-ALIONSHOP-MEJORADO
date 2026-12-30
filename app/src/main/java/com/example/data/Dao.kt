package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Transaction
    @Query("SELECT * FROM products ORDER BY name ASC")
    fun observeProductsWithVariants(): Flow<List<ProductWithVariantsRelation>>

    @Transaction
    @Query("SELECT * FROM products ORDER BY name ASC")
    suspend fun getProductsWithVariantsOnce(): List<ProductWithVariantsRelation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Delete
    suspend fun deleteProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVariants(variants: List<ColorVariantEntity>)

    @Query("DELETE FROM color_variants WHERE productId = :productId")
    suspend fun deleteVariantsForProduct(productId: Long)

    @Query("UPDATE color_variants SET quantity = MAX(0, quantity - :delta) WHERE id = :variantId")
    suspend fun decrementVariantStock(variantId: Long, delta: Int)

    @Query("UPDATE color_variants SET quantity = MAX(0, quantity + :delta) WHERE id = :variantId")
    suspend fun adjustVariantStock(variantId: Long, delta: Int)

    @Query("UPDATE products SET singleStockQty = MAX(0, singleStockQty - :delta) WHERE id = :productId")
    suspend fun decrementSingleStock(productId: Long, delta: Int)

    @Query("UPDATE products SET singleStockQty = MAX(0, singleStockQty + :delta) WHERE id = :productId")
    suspend fun adjustSingleStock(productId: Long, delta: Int)

    @Query("UPDATE products SET singleStockQty = :fullSets, looseDamaQty = :looseDama, looseCaballeroQty = :looseCaballero WHERE id = :productId")
    suspend fun updateSetStock(productId: Long, fullSets: Int, looseDama: Int, looseCaballero: Int)

    @Transaction
    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductByIdOnce(productId: Long): ProductWithVariantsRelation?

    @Query("UPDATE products SET category = :newCategory WHERE category = :oldCategory")
    suspend fun renameCategory(oldCategory: String, newCategory: String)

    @Query("DELETE FROM color_variants")
    suspend fun deleteAllVariants()

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()
}

@Dao
interface InvoiceDao {
    @Transaction
    @Query("SELECT * FROM invoices ORDER BY timestamp DESC")
    fun observeInvoicesWithItems(): Flow<List<InvoiceWithItemsRelation>>

    @Transaction
    @Query("SELECT * FROM invoices ORDER BY timestamp DESC")
    suspend fun getInvoicesWithItemsOnce(): List<InvoiceWithItemsRelation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: InvoiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<InvoiceItemEntity>)

    @Query("UPDATE invoices SET fiadoBalanceUsd = :newBalance WHERE id = :invoiceId")
    suspend fun updateFiadoBalance(invoiceId: Long, newBalance: Double)

    @Query("UPDATE invoices SET refundedUsd = :refundedUsd, refundStatus = :refundStatus WHERE id = :invoiceId")
    suspend fun updateRefundSummary(invoiceId: Long, refundedUsd: Double, refundStatus: String)

    @Query("SELECT * FROM invoices WHERE id = :invoiceId LIMIT 1")
    suspend fun getInvoiceByIdOnce(invoiceId: Long): InvoiceEntity?

    @Transaction
    @Query("SELECT * FROM invoices WHERE id = :invoiceId LIMIT 1")
    suspend fun getInvoiceWithItemsByIdOnce(invoiceId: Long): InvoiceWithItemsRelation?

    @Query("DELETE FROM invoice_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM invoices")
    suspend fun deleteAllInvoices()
}

@Dao
interface FiadoDao {
    @Transaction
    @Query("SELECT * FROM fiado_accounts ORDER BY createdAt DESC")
    fun observeFiadoAccounts(): Flow<List<FiadoWithPaymentsRelation>>

    @Transaction
    @Query("SELECT * FROM fiado_accounts ORDER BY createdAt DESC")
    suspend fun getFiadoAccountsOnce(): List<FiadoWithPaymentsRelation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: FiadoAccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: FiadoPaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCharge(charge: FiadoChargeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCharges(charges: List<FiadoChargeEntity>)

    @Query("SELECT * FROM fiado_charges WHERE fiadoId = :fiadoId ORDER BY timestamp DESC")
    suspend fun getChargesForAccountOnce(fiadoId: Long): List<FiadoChargeEntity>

    @Query("SELECT * FROM fiado_charges")
    suspend fun getAllChargesOnce(): List<FiadoChargeEntity>

    @Query("UPDATE fiado_accounts SET balanceUsd = :newBalance, lastPaymentAt = :paidAt WHERE id = :fiadoId")
    suspend fun updateBalance(fiadoId: Long, newBalance: Double, paidAt: Long)

    @Query("UPDATE fiado_accounts SET initialDebtUsd = :initialDebtUsd, balanceUsd = :balanceUsd, invoiceNumber = :invoiceNumber, customerCedula = :cedula, customerPhone = :phone WHERE id = :fiadoId")
    suspend fun updateAccountTotals(
        fiadoId: Long,
        initialDebtUsd: Double,
        balanceUsd: Double,
        invoiceNumber: String,
        cedula: String,
        phone: String
    )

    @Query("UPDATE fiado_charges SET fiadoId = :toFiadoId WHERE fiadoId = :fromFiadoId")
    suspend fun reassignCharges(fromFiadoId: Long, toFiadoId: Long)

    @Query("UPDATE fiado_payments SET fiadoId = :toFiadoId WHERE fiadoId = :fromFiadoId")
    suspend fun reassignPayments(fromFiadoId: Long, toFiadoId: Long)

    @Query("DELETE FROM fiado_accounts WHERE id = :fiadoId")
    suspend fun deleteAccountById(fiadoId: Long)

    @Query("DELETE FROM fiado_charges")
    suspend fun deleteAllCharges()

    @Query("DELETE FROM fiado_payments")
    suspend fun deleteAllPayments()

    @Query("DELETE FROM fiado_accounts")
    suspend fun deleteAllAccounts()
}

@Dao
interface CashDao {
    @Query("SELECT * FROM cash_shifts ORDER BY openedAt DESC")
    fun observeShifts(): Flow<List<CashShiftEntity>>

    @Query("SELECT * FROM cash_shifts WHERE isOpen = 1 ORDER BY openedAt DESC LIMIT 1")
    fun observeActiveShift(): Flow<CashShiftEntity?>

    @Query("SELECT * FROM cash_shifts ORDER BY openedAt DESC")
    suspend fun getShiftsOnce(): List<CashShiftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShift(shift: CashShiftEntity): Long

    @Update
    suspend fun updateShift(shift: CashShiftEntity)

    @Query("SELECT * FROM cash_expenses ORDER BY timestamp DESC")
    fun observeAllExpenses(): Flow<List<CashExpenseEntity>>

    @Query("SELECT * FROM cash_expenses ORDER BY timestamp DESC")
    suspend fun getExpensesOnce(): List<CashExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: CashExpenseEntity): Long

    @Delete
    suspend fun deleteExpense(expense: CashExpenseEntity)

    @Query("DELETE FROM cash_expenses")
    suspend fun deleteAllExpenses()

    @Query("DELETE FROM cash_shifts")
    suspend fun deleteAllShifts()

    @Query("SELECT * FROM p2p_exchanges ORDER BY timestamp DESC")
    fun observeP2PExchanges(): Flow<List<P2PExchangeEntity>>

    @Query("SELECT * FROM p2p_exchanges ORDER BY timestamp DESC")
    suspend fun getP2PExchangesOnce(): List<P2PExchangeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertP2PExchange(exchange: P2PExchangeEntity): Long

    @Delete
    suspend fun deleteP2PExchange(exchange: P2PExchangeEntity)

    @Query("DELETE FROM p2p_exchanges")
    suspend fun deleteAllP2PExchanges()
}

@Dao
interface QuoteDao {
    @Query("SELECT * FROM quotes ORDER BY timestamp DESC")
    fun observeQuotes(): Flow<List<QuoteEntity>>

    @Query("SELECT * FROM quotes ORDER BY timestamp DESC")
    suspend fun getQuotesOnce(): List<QuoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuote(quote: QuoteEntity): Long

    @Query("UPDATE quotes SET status = :status WHERE id = :quoteId")
    suspend fun updateQuoteStatus(quoteId: Long, status: String)

    @Delete
    suspend fun deleteQuote(quote: QuoteEntity)

    @Query("DELETE FROM quotes")
    suspend fun deleteAllQuotes()
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY isWholesale DESC, name ASC")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY name ASC")
    suspend fun getCustomersOnce(): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Delete
    suspend fun deleteCustomer(customer: CustomerEntity)

    @Query("DELETE FROM customers")
    suspend fun deleteAllCustomers()
}

@Dao
interface RefundDao {
    @Transaction
    @Query("SELECT * FROM refunds ORDER BY timestamp DESC")
    fun observeRefundsWithItems(): Flow<List<RefundWithItemsRelation>>

    @Transaction
    @Query("SELECT * FROM refunds ORDER BY timestamp DESC")
    suspend fun getRefundsWithItemsOnce(): List<RefundWithItemsRelation>

    @Transaction
    @Query("SELECT * FROM refunds WHERE invoiceId = :invoiceId ORDER BY timestamp DESC")
    suspend fun getRefundsForInvoiceOnce(invoiceId: Long): List<RefundWithItemsRelation>

    @Query("SELECT * FROM refund_items WHERE invoiceId = :invoiceId")
    suspend fun getRefundItemsForInvoiceOnce(invoiceId: Long): List<RefundItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRefund(refund: RefundEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRefundItems(items: List<RefundItemEntity>)

    @Query("DELETE FROM refund_items")
    suspend fun deleteAllRefundItems()

    @Query("DELETE FROM refunds")
    suspend fun deleteAllRefunds()
}

