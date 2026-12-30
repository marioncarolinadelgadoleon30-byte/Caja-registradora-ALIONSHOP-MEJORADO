package com.example.data

import androidx.room.withTransaction
import com.example.utils.InventoryImportParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

class AppRepository(
    private val db: AppDatabase,
    private val settingsRepo: SettingsRepository
) {
    private val productDao = db.productDao()
    private val invoiceDao = db.invoiceDao()
    private val fiadoDao = db.fiadoDao()
    private val cashDao = db.cashDao()
    private val quoteDao = db.quoteDao()
    private val customerDao = db.customerDao()
    private val refundDao = db.refundDao()

    val productsFlow: Flow<List<ProductWithVariants>> =
        productDao.observeProductsWithVariants().map { list -> list.map { it.toDomain() } }

    val invoicesFlow: Flow<List<InvoiceWithItems>> =
        invoiceDao.observeInvoicesWithItems().map { list -> list.map { it.toDomain() } }

    val fiadoAccountsFlow: Flow<List<FiadoWithPayments>> =
        fiadoDao.observeFiadoAccounts().map { list -> list.map { it.toDomain() } }

    val refundsFlow: Flow<List<RefundWithItems>> =
        refundDao.observeRefundsWithItems().map { list -> list.map { it.toDomain() } }

    val quotesFlow: Flow<List<QuoteEntity>> = quoteDao.observeQuotes()
    val customersFlow: Flow<List<CustomerEntity>> = customerDao.observeCustomers()

    val shiftsFlow: Flow<List<CashShiftEntity>> = cashDao.observeShifts()
    val activeShiftFlow: Flow<CashShiftEntity?> = cashDao.observeActiveShift()
    val expensesFlow: Flow<List<CashExpenseEntity>> = cashDao.observeAllExpenses()
    val p2pExchangesFlow: Flow<List<P2PExchangeEntity>> = cashDao.observeP2PExchanges()
    val settingsFlow: Flow<StoreSettings> = settingsRepo.settingsFlow

    suspend fun ensureDemoDataSeeded() = withContext(Dispatchers.IO) {
        val current = settingsRepo.getSettingsOnce()
        if (current.demoDataSeeded) return@withContext

        db.withTransaction {
            val existing = productDao.getProductsWithVariantsOnce()
            if (existing.isEmpty()) {
                val now = System.currentTimeMillis()
                val dayMs = 24L * 60L * 60L * 1000L

                val p1Id = productDao.insertProduct(
                    ProductEntity(
                        name = "Termo Térmico 30oz",
                        sku = "TRM-30",
                        barcode = "7591000000011",
                        category = "Vasos y termos",
                        costUsd = 9.50,
                        priceUsd = 22.00,
                        divisaPriceUsd = 19.00,
                        minStock = 2,
                        notes = "Acero inoxidable doble pared, incluye pitillo.",
                        drawableResName = "img_prod_termo_1798410328279",
                        isSingleStock = true,
                        singleStockQty = 10,
                        wholesaleMinQty = 3,
                        wholesalePriceUsd = 18.00,
                        createdAt = now - 10 * dayMs
                    )
                )

                val p2Id = productDao.insertProduct(
                    ProductEntity(
                        name = "Bolso Bandolero Minimal",
                        sku = "BLS-01",
                        barcode = "7591000000028",
                        category = "Bolsos y bandoleros",
                        costUsd = 14.00,
                        priceUsd = 32.00,
                        divisaPriceUsd = 28.00,
                        minStock = 2,
                        notes = "Cuero vegano texturizado con herraje dorado.",
                        drawableResName = "img_prod_bolso_1798410328859",
                        isSingleStock = true,
                        singleStockQty = 6,
                        wholesaleMinQty = 3,
                        wholesaleDiscountPct = 15.0,
                        createdAt = now - 9 * dayMs
                    )
                )

                val p3Id = productDao.insertProduct(
                    ProductEntity(
                        name = "Perfume Árabe 100ml",
                        sku = "PRF-100",
                        barcode = "7591000000035",
                        category = "Perfumes",
                        costUsd = 18.00,
                        priceUsd = 45.00,
                        divisaPriceUsd = 39.00,
                        minStock = 2,
                        notes = "Edición ámbar y oud de larga duración.",
                        drawableResName = "img_prod_perfume_1798410329208",
                        isSingleStock = true,
                        singleStockQty = 6,
                        createdAt = now - 8 * dayMs
                    )
                )

                val p4Id = productDao.insertProduct(
                    ProductEntity(
                        name = "Cartera Ejecutiva",
                        sku = "CRT-EJ",
                        barcode = "7591000000042",
                        category = "Carteras",
                        costUsd = 11.00,
                        priceUsd = 28.00,
                        divisaPriceUsd = 24.00,
                        minStock = 2,
                        notes = "Cierre champán y tarjetero interior.",
                        drawableResName = "img_prod_cartera_1798410329030",
                        isSingleStock = true,
                        singleStockQty = 4,
                        createdAt = now - 7 * dayMs
                    )
                )

                // Demo Invoice #0001 — AYER (Pagado Efectivo USD)
                val rateBcv = current.bcvRate
                val inv1Date = now - dayMs + 2 * 60 * 60 * 1000L
                val inv1TotalUsd = 22.00
                val inv1Payments = listOf(
                    PaymentEntry(PaymentMethod.EFECTIVO_USD, 22.00, 22.00)
                )
                val inv1Id = invoiceDao.insertInvoice(
                    InvoiceEntity(
                        invoiceNumber = "#0001",
                        timestamp = inv1Date,
                        customerName = "Carlos Ramírez",
                        customerCedula = "V-18.452.901",
                        customerPhone = "+58 412 555 0194",
                        rateType = RateType.BCV.name,
                        rateValue = rateBcv,
                        subtotalUsd = inv1TotalUsd,
                        discountUsd = 0.0,
                        totalUsd = inv1TotalUsd,
                        totalBs = inv1TotalUsd * rateBcv,
                        paymentsJson = PaymentEntry.listToJson(inv1Payments),
                        fiadoBalanceUsd = 0.0,
                        notes = "Entrega inmediata en tienda."
                    )
                )
                invoiceDao.insertItems(
                    listOf(
                        InvoiceItemEntity(
                            invoiceId = inv1Id,
                            productId = p1Id,
                            productName = "Termo Térmico 30oz",
                            variantId = null,
                            colorName = "Negro",
                            colorHex = "#18181B",
                            quantity = 1.0,
                            unitPriceUsd = 22.00,
                            unitCostUsd = 9.50
                        )
                    )
                )

                // Demo Invoice #0002 — AYER (Crédito / Fiado pendiente)
                val inv2Date = now - dayMs - 2 * 60 * 60 * 1000L
                val inv2TotalUsd = 60.00
                val inv2AbonoUsd = 25.00
                val inv2FiadoUsd = 35.00
                val inv2Payments = listOf(
                    PaymentEntry(PaymentMethod.ZELLE_BINANCE, inv2AbonoUsd, inv2AbonoUsd, reference = "ZLL-9941"),
                    PaymentEntry(PaymentMethod.FIADO, inv2FiadoUsd, inv2FiadoUsd)
                )
                val inv2Id = invoiceDao.insertInvoice(
                    InvoiceEntity(
                        invoiceNumber = "#0002",
                        timestamp = inv2Date,
                        customerName = "María González",
                        customerCedula = "V-21.309.442",
                        customerPhone = "+58 414 555 0248",
                        rateType = RateType.BINANCE.name,
                        rateValue = current.binanceRate,
                        subtotalUsd = inv2TotalUsd,
                        discountUsd = 0.0,
                        totalUsd = inv2TotalUsd,
                        totalBs = inv2TotalUsd * current.binanceRate,
                        paymentsJson = PaymentEntry.listToJson(inv2Payments),
                        fiadoBalanceUsd = inv2FiadoUsd,
                        notes = "Restante acordado para quincena."
                    )
                )
                val demoItems = listOf(
                    InvoiceItemEntity(
                        invoiceId = inv2Id,
                        productId = p4Id,
                        productName = "Cartera Ejecutiva",
                        variantId = null,
                        colorName = "Vino",
                        colorHex = "#6E2334",
                        quantity = 1.0,
                        unitPriceUsd = 28.00,
                        unitCostUsd = 11.00
                    ),
                    InvoiceItemEntity(
                        invoiceId = inv2Id,
                        productId = p2Id,
                        productName = "Bolso Bandolero Minimal",
                        variantId = null,
                        colorName = "Marrón",
                        colorHex = "#7E4F33",
                        quantity = 1.0,
                        unitPriceUsd = 32.00,
                        unitCostUsd = 14.00
                    )
                )
                invoiceDao.insertItems(demoItems)
                val fId = fiadoDao.insertAccount(
                    FiadoAccountEntity(
                        customerName = "María González",
                        customerCedula = "V-21.309.442",
                        customerPhone = "+58 414 555 0248",
                        invoiceId = inv2Id,
                        invoiceNumber = "#0002",
                        initialDebtUsd = inv2FiadoUsd,
                        balanceUsd = inv2FiadoUsd,
                        createdAt = inv2Date
                    )
                )
                fiadoDao.insertCharge(
                    FiadoChargeEntity(
                        fiadoId = fId,
                        invoiceId = inv2Id,
                        invoiceNumber = "#0002",
                        timestamp = inv2Date,
                        amountUsd = inv2FiadoUsd,
                        itemsJson = FiadoChargeItem.listToJson(demoItems)
                    )
                )

                // Demo Invoice #0003 — HOY (Pago Mixto: Efectivo USD + Pago Móvil)
                val inv3Date = now - 2 * 60 * 60 * 1000L
                val inv3TotalUsd = 45.00
                val inv3Payments = listOf(
                    PaymentEntry(PaymentMethod.EFECTIVO_USD, 20.00, 20.00),
                    PaymentEntry(PaymentMethod.PAGO_MOVIL, 25.00 * rateBcv, 25.00, reference = "849201")
                )
                val inv3Id = invoiceDao.insertInvoice(
                    InvoiceEntity(
                        invoiceNumber = "#0003",
                        timestamp = inv3Date,
                        customerName = "Andrea Pérez",
                        customerCedula = "V-24.815.630",
                        customerPhone = "+58 424 555 0312",
                        rateType = RateType.BCV.name,
                        rateValue = rateBcv,
                        subtotalUsd = inv3TotalUsd,
                        discountUsd = 0.0,
                        totalUsd = inv3TotalUsd,
                        totalBs = inv3TotalUsd * rateBcv,
                        paymentsJson = PaymentEntry.listToJson(inv3Payments),
                        fiadoBalanceUsd = 0.0,
                        notes = "Empaque de regalo."
                    )
                )
                invoiceDao.insertItems(
                    listOf(
                        InvoiceItemEntity(
                            invoiceId = inv3Id,
                            productId = p3Id,
                            productName = "Perfume Árabe 100ml",
                            variantId = null,
                            colorName = null,
                            colorHex = null,
                            quantity = 1.0,
                            unitPriceUsd = 45.00,
                            unitCostUsd = 18.00
                        )
                    )
                )

                // Demo Invoice #0004 — HOY (Punto/Tarjeta + Grabado Láser)
                val inv4Date = now - 45 * 60 * 1000L
                val inv4TotalUsd = 27.00
                val inv4Payments = listOf(
                    PaymentEntry(PaymentMethod.PUNTO_VENTA, inv4TotalUsd * rateBcv, inv4TotalUsd, reference = "POS-441")
                )
                val inv4Id = invoiceDao.insertInvoice(
                    InvoiceEntity(
                        invoiceNumber = "#0004",
                        timestamp = inv4Date,
                        customerName = "Luis Mendoza",
                        customerCedula = "V-16.920.118",
                        customerPhone = "+58 416 555 0871",
                        rateType = RateType.BCV.name,
                        rateValue = rateBcv,
                        subtotalUsd = inv4TotalUsd,
                        discountUsd = 0.0,
                        totalUsd = inv4TotalUsd,
                        totalBs = inv4TotalUsd * rateBcv,
                        paymentsJson = PaymentEntry.listToJson(inv4Payments),
                        fiadoBalanceUsd = 0.0,
                        notes = "Grabado láser con nombre."
                    )
                )
                invoiceDao.insertItems(
                    listOf(
                        InvoiceItemEntity(
                            invoiceId = inv4Id,
                            productId = p1Id,
                            productName = "Termo Térmico 30oz",
                            variantId = null,
                            colorName = "Beige",
                            colorHex = "#D8C6AC",
                            quantity = 1.0,
                            unitPriceUsd = 22.00,
                            unitCostUsd = 9.50
                        ),
                        InvoiceItemEntity(
                            invoiceId = inv4Id,
                            productId = null,
                            productName = "Grabado Láser Personalizado",
                            variantId = null,
                            colorName = "Servicio",
                            colorHex = "#B68D5C",
                            quantity = 1.0,
                            unitPriceUsd = 5.00,
                            unitCostUsd = 0.0,
                            isManualService = true
                        )
                    )
                )

                // Add an open active cash shift starting before today's sales
                val shiftId = cashDao.insertShift(
                    CashShiftEntity(
                        openedAt = now - 5 * 60 * 60 * 1000L,
                        openingUsd = 20.00,
                        openingBs = 1000.00,
                        isOpen = true,
                        notes = "Apertura de turno"
                    )
                )
                val demoUsdtRate = current.binanceRate.takeIf { it > 0.0 } ?: rateBcv
                cashDao.insertExpense(
                    CashExpenseEntity(
                        shiftId = shiftId,
                        timestamp = now - 90 * 60 * 1000L,
                        description = "Bolsas de regalo boutique",
                        amountUsd = 4.50,
                        amountBs = InvoiceReceiptHelper.round2(4.50 * demoUsdtRate),
                        isUsd = true,
                        category = ExpenseCategories.OTROS,
                        paymentMethod = ExpensePaymentMethods.EFECTIVO_USD,
                        originalAmount = 4.50,
                        currency = "USDT",
                        usdtRateUsed = demoUsdtRate,
                        realUsdtAmount = 4.50
                    )
                )
            }
        }
        settingsRepo.markDemoSeeded(nextSeq = 5)
    }

    suspend fun upgradeExistingDemoSalesIfNeeded() = withContext(Dispatchers.IO) {
        val current = settingsRepo.getSettingsOnce()
        if (!current.demoDataSeeded) return@withContext
        val existingInvoices = invoiceDao.getInvoicesWithItemsOnce()
        if (existingInvoices.size == 2 && existingInvoices.any { it.invoice.invoiceNumber == "#0001" } && existingInvoices.any { it.invoice.invoiceNumber == "#0002" }) {
            val now = System.currentTimeMillis()
            val rateBcv = current.bcvRate
            db.withTransaction {
                val inv3Id = invoiceDao.insertInvoice(
                    InvoiceEntity(
                        invoiceNumber = "#0003",
                        timestamp = now - 2 * 60 * 60 * 1000L,
                        customerName = "Andrea Pérez",
                        customerCedula = "V-24.815.630",
                        customerPhone = "+58 424 555 0312",
                        rateType = RateType.BCV.name,
                        rateValue = rateBcv,
                        subtotalUsd = 45.00,
                        discountUsd = 0.0,
                        totalUsd = 45.00,
                        totalBs = 45.00 * rateBcv,
                        paymentsJson = PaymentEntry.listToJson(
                            listOf(
                                PaymentEntry(PaymentMethod.EFECTIVO_USD, 20.00, 20.00),
                                PaymentEntry(PaymentMethod.PAGO_MOVIL, 25.00 * rateBcv, 25.00, reference = "849201")
                            )
                        ),
                        fiadoBalanceUsd = 0.0,
                        notes = "Empaque de regalo."
                    )
                )
                invoiceDao.insertItems(
                    listOf(
                        InvoiceItemEntity(
                            invoiceId = inv3Id,
                            productId = null,
                            productName = "Perfume Árabe 100ml",
                            variantId = null,
                            colorName = null,
                            colorHex = null,
                            quantity = 1.0,
                            unitPriceUsd = 45.00,
                            unitCostUsd = 18.00
                        )
                    )
                )
                val inv4Id = invoiceDao.insertInvoice(
                    InvoiceEntity(
                        invoiceNumber = "#0004",
                        timestamp = now - 45 * 60 * 1000L,
                        customerName = "Luis Mendoza",
                        customerCedula = "V-16.920.118",
                        customerPhone = "+58 416 555 0871",
                        rateType = RateType.BCV.name,
                        rateValue = rateBcv,
                        subtotalUsd = 27.00,
                        discountUsd = 0.0,
                        totalUsd = 27.00,
                        totalBs = 27.00 * rateBcv,
                        paymentsJson = PaymentEntry.listToJson(
                            listOf(PaymentEntry(PaymentMethod.PUNTO_VENTA, 27.00 * rateBcv, 27.00, reference = "POS-441"))
                        ),
                        fiadoBalanceUsd = 0.0,
                        notes = "Grabado láser con nombre."
                    )
                )
                invoiceDao.insertItems(
                    listOf(
                        InvoiceItemEntity(
                            invoiceId = inv4Id,
                            productId = null,
                            productName = "Termo Térmico 30oz",
                            variantId = null,
                            colorName = "Beige",
                            colorHex = "#D8C6AC",
                            quantity = 1.0,
                            unitPriceUsd = 22.00,
                            unitCostUsd = 9.50
                        ),
                        InvoiceItemEntity(
                            invoiceId = inv4Id,
                            productId = null,
                            productName = "Grabado Láser Personalizado",
                            variantId = null,
                            colorName = "Servicio",
                            colorHex = "#B68D5C",
                            quantity = 1.0,
                            unitPriceUsd = 5.00,
                            unitCostUsd = 0.0,
                            isManualService = true
                        )
                    )
                )
            }
            settingsRepo.resetSequence(5)
        }
        // Populate realistic divisaPriceUsd for existing v1 demo products upgraded to v2
        val existingProducts = productDao.getProductsWithVariantsOnce()
        val defaultsBySku = mapOf(
            "TRM-30" to 19.00,
            "BLS-01" to 28.00,
            "PRF-100" to 39.00,
            "CRT-EJ" to 24.00
        )
        existingProducts.forEach { pwv ->
            val p = pwv.product
            val targetDivisa = defaultsBySku[p.sku]
            if (targetDivisa != null && p.divisaPriceUsd <= 0.0) {
                productDao.updateProduct(p.copy(divisaPriceUsd = targetDivisa))
            }
        }
    }

    suspend fun adjustVariantStock(variantId: Long, delta: Int) = withContext(Dispatchers.IO) {
        productDao.adjustVariantStock(variantId, delta)
    }

    suspend fun adjustSingleStock(productId: Long, delta: Int) = withContext(Dispatchers.IO) {
        productDao.adjustSingleStock(productId, delta)
    }

    suspend fun saveProduct(
        product: ProductEntity,
        variants: List<ColorVariantEntity> = emptyList(),
        replaceVariants: Boolean = true
    ): Long = withContext(Dispatchers.IO) {
        val totalQty = product.singleStockQty.coerceAtLeast(0)
        val normalizedStock = if (product.allowIndividualSale) {
            SetStockState(
                fullSets = totalQty,
                looseDama = product.looseDamaQty,
                looseCaballero = product.looseCaballeroQty
            ).normalize()
        } else {
            SetStockState(fullSets = totalQty, looseDama = 0, looseCaballero = 0)
        }
        val normalized = product.copy(
            isSingleStock = true,
            singleStockQty = normalizedStock.fullSets,
            looseDamaQty = normalizedStock.looseDama,
            looseCaballeroQty = normalizedStock.looseCaballero
        )
        db.withTransaction {
            val productId = if (normalized.id == 0L) {
                productDao.insertProduct(normalized)
            } else {
                productDao.updateProduct(normalized)
                normalized.id
            }
            if (replaceVariants) {
                productDao.deleteVariantsForProduct(productId)
                if (variants.isNotEmpty()) {
                    productDao.insertVariants(variants.map { it.copy(id = 0L, productId = productId, quantity = 0) })
                }
            }
            productId
        }
    }

    suspend fun addCategory(name: String): Boolean = withContext(Dispatchers.IO) {
        val clean = name.trim()
        if (clean.isEmpty()) return@withContext false
        val current = settingsRepo.getSettingsOnce().customCategories
        if (current.any { it.equals(clean, ignoreCase = true) }) return@withContext false
        settingsRepo.saveCategories(current + clean)
        true
    }

    suspend fun renameCategory(oldName: String, newName: String): Boolean = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isEmpty() || clean == oldName) return@withContext false
        val current = settingsRepo.getSettingsOnce().customCategories
        if (current.any { !it.equals(oldName, ignoreCase = true) && it.equals(clean, ignoreCase = true) }) {
            return@withContext false
        }
        val updated = current.map { if (it == oldName) clean else it }
        db.withTransaction {
            productDao.renameCategory(oldName, clean)
        }
        settingsRepo.saveCategories(updated)
        true
    }

    suspend fun deleteCategory(name: String): Int = withContext(Dispatchers.IO) {
        val current = settingsRepo.getSettingsOnce().customCategories
        val allProducts = productDao.getProductsWithVariantsOnce()
        val affectedCount = allProducts.count { it.product.category == name }
        val fallback = ProductCategories.FALLBACK_CATEGORY
        val next = current.filterNot { it == name }.toMutableList()
        if (affectedCount > 0) {
            db.withTransaction {
                productDao.renameCategory(name, fallback)
            }
            if (next.none { it.equals(fallback, ignoreCase = true) }) {
                next.add(fallback)
            }
        }
        if (next.isEmpty()) next.add(fallback)
        settingsRepo.saveCategories(next)
        affectedCount
    }

    suspend fun moveCategory(index: Int, delta: Int) = withContext(Dispatchers.IO) {
        val current = settingsRepo.getSettingsOnce().customCategories.toMutableList()
        val target = index + delta
        if (index !in current.indices || target !in current.indices) return@withContext
        val item = current.removeAt(index)
        current.add(target, item)
        settingsRepo.saveCategories(current)
    }

    suspend fun importMappedProducts(
        rows: List<ParsedImportRow>,
        mode: ImportDuplicateMode
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        if (rows.isEmpty()) return@withContext (0 to 0)
        val currentCategories = settingsRepo.getSettingsOnce().customCategories.toMutableList()
        val newCategories = mutableListOf<String>()

        var addedCount = 0
        var updatedCount = 0

        db.withTransaction {
            val existingByName = productDao.getProductsWithVariantsOnce()
                .associateBy { it.product.name.trim().lowercase(Locale.getDefault()) }
                .toMutableMap()

            rows.forEach { row ->
                val cleanName = row.name.trim()
                if (cleanName.isEmpty()) return@forEach

                val cat = row.category.trim().ifEmpty { ProductCategories.FALLBACK_CATEGORY }
                if (currentCategories.none { it.equals(cat, ignoreCase = true) }) {
                    currentCategories.add(cat)
                    newCategories.add(cat)
                }

                val nameKey = cleanName.lowercase(Locale.getDefault())
                val match = existingByName[nameKey]

                if (mode == ImportDuplicateMode.UPDATE_EXISTING && match != null) {
                    val base = match.product
                    val updatedProduct = base.copy(
                        priceUsd = if (row.priceUsd > 0.0) row.priceUsd else base.priceUsd,
                        costUsd = if (row.costUsd > 0.0) row.costUsd else base.costUsd,
                        sku = row.sku.ifBlank { base.sku },
                        category = cat,
                        isSingleStock = true,
                        singleStockQty = row.stockQty.coerceAtLeast(0)
                    )
                    productDao.updateProduct(updatedProduct)
                    productDao.deleteVariantsForProduct(base.id)
                    updatedCount++
                } else {
                    val newProduct = ProductEntity(
                        name = cleanName,
                        sku = row.sku.ifBlank { "IMP-${(100..999).random()}" },
                        barcode = "",
                        category = cat,
                        costUsd = row.costUsd.coerceAtLeast(0.0),
                        priceUsd = row.priceUsd.coerceAtLeast(0.0),
                        minStock = 2,
                        isSingleStock = true,
                        singleStockQty = row.stockQty.coerceAtLeast(0)
                    )
                    productDao.insertProduct(newProduct)
                    addedCount++
                }
            }
        }

        if (newCategories.isNotEmpty()) {
            settingsRepo.saveCategories(currentCategories)
        }
        (addedCount to updatedCount)
    }

    suspend fun deleteProduct(product: ProductEntity) = withContext(Dispatchers.IO) {
        productDao.deleteProduct(product)
    }

    suspend fun saveCustomer(
        name: String,
        cedula: String,
        phone: String,
        isWholesale: Boolean,
        notes: String = ""
    ): CustomerEntity = withContext(Dispatchers.IO) {
        val cleanName = name.trim().ifEmpty { "Cliente" }
        val cleanCedula = cedula.trim()
        val existing = customerDao.getCustomersOnce().firstOrNull {
            (cleanCedula.isNotEmpty() && it.cedula.equals(cleanCedula, ignoreCase = true)) ||
                it.name.equals(cleanName, ignoreCase = true)
        }
        val now = System.currentTimeMillis()
        if (existing != null) {
            val updated = existing.copy(
                name = cleanName,
                cedula = cleanCedula.ifBlank { existing.cedula },
                phone = phone.trim().ifBlank { existing.phone },
                isWholesale = isWholesale || existing.isWholesale,
                notes = notes.trim().ifBlank { existing.notes },
                updatedAt = now
            )
            customerDao.updateCustomer(updated)
            updated
        } else {
            val created = CustomerEntity(
                name = cleanName,
                cedula = cleanCedula,
                phone = phone.trim(),
                isWholesale = isWholesale,
                notes = notes.trim(),
                updatedAt = now
            )
            val id = customerDao.insertCustomer(created)
            created.copy(id = id)
        }
    }

    suspend fun toggleCustomerWholesale(customer: CustomerEntity, isWholesale: Boolean): CustomerEntity =
        withContext(Dispatchers.IO) {
            val updated = customer.copy(isWholesale = isWholesale, updatedAt = System.currentTimeMillis())
            customerDao.updateCustomer(updated)
            updated
        }

    suspend fun deleteCustomer(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        customerDao.deleteCustomer(customer)
    }

    suspend fun completeSale(
        cartItems: List<CartItem>,
        customerName: String,
        customerCedula: String = "",
        customerPhone: String,
        rateType: RateType,
        rateValue: Double,
        globalDiscountUsd: Double,
        payments: List<PaymentEntry>,
        changeUsd: Double,
        changeBs: Double,
        notes: String,
        isWholesaleCustomer: Boolean = false,
        bcvRateUsed: Double = rateValue,
        binanceRateUsed: Double = rateValue
    ): InvoiceWithItems = withContext(Dispatchers.IO) {
        val invoiceNumber = settingsRepo.consumeNextInvoiceNumber()
        val subtotalUsd = cartItems.sumOf { it.netUsd }
        val totalUsd = (subtotalUsd - globalDiscountUsd).coerceAtLeast(0.0)
        val totalBs = totalUsd * rateValue
        val fiadoAmountUsd = payments.filter { it.method.isCredit }.sumOf { it.amountUsdEquivalent }
        val wholesaleSavingsUsd = cartItems.sumOf { it.wholesaleUnitSavingsUsd }
        val saleIsWholesale = isWholesaleCustomer || wholesaleSavingsUsd > 0.009
        val now = System.currentTimeMillis()
        val safeCustomer = customerName.trim().ifEmpty { "Cliente General" }
        val safeCedula = customerCedula.trim()

        db.withTransaction {
            val invoiceEntity = InvoiceEntity(
                invoiceNumber = invoiceNumber,
                timestamp = now,
                customerName = safeCustomer,
                customerCedula = safeCedula,
                customerPhone = customerPhone.trim(),
                rateType = rateType.name,
                rateValue = rateValue,
                subtotalUsd = subtotalUsd,
                discountUsd = globalDiscountUsd,
                totalUsd = totalUsd,
                totalBs = totalBs,
                paymentsJson = PaymentEntry.listToJson(payments),
                fiadoBalanceUsd = fiadoAmountUsd,
                changeUsd = changeUsd,
                changeBs = changeBs,
                isWholesale = saleIsWholesale,
                wholesaleSavingsUsd = wholesaleSavingsUsd,
                notes = notes.trim(),
                bcvRateUsed = if (bcvRateUsed > 0.0) bcvRateUsed else rateValue,
                binanceRateUsed = if (binanceRateUsed > 0.0) binanceRateUsed else rateValue
            )
            val invId = invoiceDao.insertInvoice(invoiceEntity)

            val itemEntities = cartItems.map { item ->
                InvoiceItemEntity(
                    invoiceId = invId,
                    productId = item.productId,
                    productName = item.productName,
                    variantId = item.variantId,
                    colorName = item.colorName,
                    colorHex = item.colorHex,
                    quantity = item.quantity,
                    unitPriceUsd = item.unitPriceUsd,
                    unitCostUsd = item.unitCostUsd,
                    itemDiscountUsd = item.discountUsd,
                    isManualService = item.isManualService
                )
            }
            invoiceDao.insertItems(itemEntities)

            // Decrement stock cleanly (handles 0.5 set deductions and loose Dama/Caballero tracking)
            val groupedByProduct = cartItems
                .filter { !it.isManualService && it.productId != null }
                .groupBy { it.productId!! }
            for ((prodId, prodItems) in groupedByProduct) {
                val rel = productDao.getProductByIdOnce(prodId)
                if (rel != null && (rel.product.allowIndividualSale || prodItems.any { it.setSaleOption != null })) {
                    val domain = rel.toDomain()
                    val nextState = SetStockCalculator.applyDeductions(domain.setStockState, prodItems)
                    productDao.updateSetStock(
                        productId = prodId,
                        fullSets = nextState.fullSets,
                        looseDama = nextState.looseDama,
                        looseCaballero = nextState.looseCaballero
                    )
                } else {
                    val qtyInt = prodItems.sumOf { ceil(it.quantity).toInt().coerceAtLeast(0) }
                    productDao.decrementSingleStock(prodId, qtyInt)
                }
                // If a color variant was chosen on a line, update its quantity as well
                prodItems.forEach { item ->
                    val vId = item.variantId
                    if (vId != null) {
                        val vDelta = ceil(item.quantity).toInt().coerceAtLeast(1)
                        productDao.decrementVariantStock(vId, vDelta)
                    }
                }
            }

            // Upsert wholesale customer record when named or flagged
            if (safeCustomer != "Cliente General" && (saleIsWholesale || safeCedula.isNotBlank())) {
                val existing = customerDao.getCustomersOnce().firstOrNull {
                    (safeCedula.isNotEmpty() && it.cedula.equals(safeCedula, ignoreCase = true)) ||
                        it.name.equals(safeCustomer, ignoreCase = true)
                }
                if (existing != null) {
                    customerDao.updateCustomer(
                        existing.copy(
                            name = safeCustomer,
                            cedula = safeCedula.ifBlank { existing.cedula },
                            phone = customerPhone.trim().ifBlank { existing.phone },
                            isWholesale = existing.isWholesale || saleIsWholesale,
                            updatedAt = now
                        )
                    )
                } else {
                    customerDao.insertCustomer(
                        CustomerEntity(
                            name = safeCustomer,
                            cedula = safeCedula,
                            phone = customerPhone.trim(),
                            isWholesale = saleIsWholesale,
                            updatedAt = now
                        )
                    )
                }
            }

            // Unify Fiado account per active customer when sale includes credit
            if (fiadoAmountUsd > 0.009) {
                val chargeItemsJson = FiadoChargeItem.listToJson(itemEntities)
                val existingOpen = fiadoDao.getFiadoAccountsOnce()
                    .map { it.account }
                    .filter { it.balanceUsd > 0.009 }
                    .firstOrNull { acc ->
                        CustomerKeyUtils.matches(
                            acc.customerName,
                            acc.customerCedula,
                            safeCustomer,
                            safeCedula
                        )
                    }

                if (existingOpen != null) {
                    val existingInvoices = existingOpen.invoiceNumber
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .toMutableList()
                    if (existingInvoices.none { it.equals(invoiceNumber, ignoreCase = true) }) {
                        existingInvoices.add(invoiceNumber)
                    }
                    val mergedInvoiceLabel = existingInvoices.joinToString(", ")
                    fiadoDao.updateAccountTotals(
                        fiadoId = existingOpen.id,
                        initialDebtUsd = existingOpen.initialDebtUsd + fiadoAmountUsd,
                        balanceUsd = existingOpen.balanceUsd + fiadoAmountUsd,
                        invoiceNumber = mergedInvoiceLabel,
                        cedula = safeCedula.ifBlank { existingOpen.customerCedula },
                        phone = customerPhone.trim().ifBlank { existingOpen.customerPhone }
                    )
                    fiadoDao.insertCharge(
                        FiadoChargeEntity(
                            fiadoId = existingOpen.id,
                            invoiceId = invId,
                            invoiceNumber = invoiceNumber,
                            timestamp = now,
                            amountUsd = fiadoAmountUsd,
                            itemsJson = chargeItemsJson
                        )
                    )
                } else {
                    val fiadoId = fiadoDao.insertAccount(
                        FiadoAccountEntity(
                            customerName = safeCustomer,
                            customerCedula = safeCedula,
                            customerPhone = customerPhone.trim(),
                            invoiceId = invId,
                            invoiceNumber = invoiceNumber,
                            initialDebtUsd = fiadoAmountUsd,
                            balanceUsd = fiadoAmountUsd,
                            createdAt = now
                        )
                    )
                    fiadoDao.insertCharge(
                        FiadoChargeEntity(
                            fiadoId = fiadoId,
                            invoiceId = invId,
                            invoiceNumber = invoiceNumber,
                            timestamp = now,
                            amountUsd = fiadoAmountUsd,
                            itemsJson = chargeItemsJson
                        )
                    )
                }
            }

            InvoiceWithItems(invoiceEntity.copy(id = invId), itemEntities)
        }
    }

    suspend fun consolidateLegacyFiadoAccounts() = withContext(Dispatchers.IO) {
        db.withTransaction {
            val allAccounts = fiadoDao.getFiadoAccountsOnce()
            val invoicesById = invoiceDao.getInvoicesWithItemsOnce().associateBy { it.invoice.id }

            // 1. Backfill missing FiadoChargeEntity rows for legacy accounts
            allAccounts.forEach { rel ->
                if (rel.charges.isEmpty() && rel.account.invoiceId > 0L) {
                    val linked = invoicesById[rel.account.invoiceId]
                    val itemsJson = linked?.let { FiadoChargeItem.listToJson(it.items) } ?: "[]"
                    fiadoDao.insertCharge(
                        FiadoChargeEntity(
                            fiadoId = rel.account.id,
                            invoiceId = rel.account.invoiceId,
                            invoiceNumber = rel.account.invoiceNumber,
                            timestamp = rel.account.createdAt,
                            amountUsd = rel.account.initialDebtUsd,
                            itemsJson = itemsJson
                        )
                    )
                }
            }

            // 2. Merge duplicate pending accounts for the same customer into the oldest active account
            val refreshed = fiadoDao.getFiadoAccountsOnce()
                .filter { it.account.balanceUsd > 0.009 }
                .sortedBy { it.account.createdAt }

            val consumed = mutableSetOf<Long>()
            for (i in refreshed.indices) {
                val primary = refreshed[i]
                if (primary.account.id in consumed) continue

                val duplicates = refreshed.drop(i + 1).filter { candidate ->
                    candidate.account.id !in consumed && CustomerKeyUtils.matches(
                        primary.account.customerName,
                        primary.account.customerCedula,
                        candidate.account.customerName,
                        candidate.account.customerCedula
                    )
                }
                if (duplicates.isEmpty()) continue

                var totalInitial = primary.account.initialDebtUsd
                var totalBalance = primary.account.balanceUsd
                val invNums = primary.account.invoiceNumber
                    .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                var mergedCedula = primary.account.customerCedula
                var mergedPhone = primary.account.customerPhone

                duplicates.forEach { dup ->
                    consumed.add(dup.account.id)
                    totalInitial += dup.account.initialDebtUsd
                    totalBalance += dup.account.balanceUsd
                    dup.account.invoiceNumber.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { num ->
                        if (invNums.none { it.equals(num, ignoreCase = true) }) invNums.add(num)
                    }
                    if (mergedCedula.isBlank()) mergedCedula = dup.account.customerCedula
                    if (mergedPhone.isBlank()) mergedPhone = dup.account.customerPhone

                    fiadoDao.reassignCharges(dup.account.id, primary.account.id)
                    fiadoDao.reassignPayments(dup.account.id, primary.account.id)
                    fiadoDao.deleteAccountById(dup.account.id)
                }

                fiadoDao.updateAccountTotals(
                    fiadoId = primary.account.id,
                    initialDebtUsd = totalInitial,
                    balanceUsd = totalBalance,
                    invoiceNumber = invNums.joinToString(", "),
                    cedula = mergedCedula,
                    phone = mergedPhone
                )
            }
        }
    }

    suspend fun recordFiadoPayment(
        account: FiadoAccountEntity,
        payments: List<PaymentEntry>,
        rateType: RateType,
        rateValue: Double,
        note: String
    ): FiadoPaymentEntity = withContext(Dispatchers.IO) {
        val totalPaidUsd = payments.sumOf { it.amountUsdEquivalent }
        val newBalance = (account.balanceUsd - totalPaidUsd).coerceAtLeast(0.0)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val payment = FiadoPaymentEntity(
                fiadoId = account.id,
                timestamp = now,
                amountUsd = totalPaidUsd,
                paymentsJson = PaymentEntry.listToJson(payments),
                rateType = rateType.name,
                rateValue = rateValue,
                note = note.trim(),
                entryType = FiadoEntryType.ABONO
            )
            val id = fiadoDao.insertPayment(payment)
            fiadoDao.updateBalance(account.id, newBalance, now)

            // Distribute reduction across linked invoices (oldest first) so invoice fiadoBalance stays exact
            val charges = fiadoDao.getChargesForAccountOnce(account.id).sortedBy { it.timestamp }
            if (charges.isEmpty()) {
                invoiceDao.updateFiadoBalance(account.invoiceId, newBalance)
            } else {
                var remainingToApply = totalPaidUsd
                charges.forEach { charge ->
                    if (remainingToApply <= 0.001) return@forEach
                    val inv = invoiceDao.getInvoiceByIdOnce(charge.invoiceId) ?: return@forEach
                    if (inv.fiadoBalanceUsd > 0.009) {
                        val applied = minOf(inv.fiadoBalanceUsd, remainingToApply)
                        invoiceDao.updateFiadoBalance(
                            inv.id,
                            (inv.fiadoBalanceUsd - applied).coerceAtLeast(0.0)
                        )
                        remainingToApply -= applied
                    }
                }
            }
            payment.copy(id = id)
        }
    }

    suspend fun getRefundedQtyByInvoiceItem(invoiceId: Long): Map<Long, Double> =
        withContext(Dispatchers.IO) {
            refundDao.getRefundItemsForInvoiceOnce(invoiceId)
                .groupBy { it.invoiceItemId }
                .mapValues { (_, list) -> list.sumOf { it.quantity } }
        }

    suspend fun processRefund(
        invoiceWithItems: InvoiceWithItems,
        selectedQuantities: Map<Long, Double>, // invoiceItemId -> quantity to return
        refundMethod: PaymentMethod,
        rateType: RateType,
        rateValue: Double,
        reason: String,
        shiftId: Long
    ): Result<RefundWithItems> = withContext(Dispatchers.IO) {
        try {
            val inv = invoiceWithItems.invoice
            if (selectedQuantities.isEmpty()) {
                return@withContext Result.failure(Exception("Selecciona al menos un producto para reembolsar."))
            }

            val result = db.withTransaction {
                val freshInv = invoiceDao.getInvoiceByIdOnce(inv.id) ?: inv
                val alreadyRefundedItems = refundDao.getRefundItemsForInvoiceOnce(inv.id)
                    .groupBy { it.invoiceItemId }
                    .mapValues { (_, list) -> list.sumOf { it.quantity } }

                val ratioToTotal = if (freshInv.subtotalUsd > 0.009) {
                    (freshInv.totalUsd / freshInv.subtotalUsd).coerceIn(0.0, 1.0)
                } else 1.0

                val draftItems = mutableListOf<RefundItemEntity>()
                var totalRefundUsd = 0.0
                var totalCostUsd = 0.0

                invoiceWithItems.items.forEach { item ->
                    val reqQty = selectedQuantities[item.id] ?: 0.0
                    if (reqQty <= 0.001) return@forEach
                    val alreadyQty = alreadyRefundedItems[item.id] ?: 0.0
                    val maxQty = (item.quantity - alreadyQty).coerceAtLeast(0.0)
                    val safeQty = reqQty.coerceAtMost(maxQty)
                    if (safeQty <= 0.001) return@forEach

                    val itemNetUnit = if (item.quantity > 0.001) {
                        ((item.unitPriceUsd * item.quantity - item.itemDiscountUsd).coerceAtLeast(0.0)) / item.quantity
                    } else item.unitPriceUsd
                    val lineRefundUsd = kotlin.math.round(itemNetUnit * safeQty * ratioToTotal * 100.0) / 100.0
                    val lineCostUsd = item.unitCostUsd * safeQty
                    val opt = if (!item.isManualService) {
                        SetStockCalculator.inferSetSaleOption(item.productName, safeQty)
                    } else null

                    draftItems.add(
                        RefundItemEntity(
                            refundId = 0L,
                            invoiceId = freshInv.id,
                            invoiceItemId = item.id,
                            productId = item.productId,
                            productName = item.productName,
                            variantId = item.variantId,
                            colorName = item.colorName,
                            colorHex = item.colorHex,
                            quantity = safeQty,
                            unitPriceUsd = item.unitPriceUsd,
                            unitCostUsd = item.unitCostUsd,
                            refundAmountUsd = lineRefundUsd,
                            isManualService = item.isManualService,
                            setSaleOption = opt?.name
                        )
                    )
                    totalRefundUsd += lineRefundUsd
                    totalCostUsd += lineCostUsd
                }

                if (draftItems.isEmpty()) {
                    throw IllegalStateException("No quedan unidades disponibles para reembolsar en los artículos seleccionados.")
                }

                val remainingInvoiceUsd = (freshInv.totalUsd - freshInv.refundedUsd).coerceAtLeast(0.0)
                if (totalRefundUsd > remainingInvoiceUsd + 0.02) {
                    totalRefundUsd = remainingInvoiceUsd
                }
                val safeRate = if (rateValue > 0.0) rateValue else freshInv.rateValue.coerceAtLeast(1.0)
                val totalRefundBs = totalRefundUsd * safeRate

                // Check if invoice is now fully refunded
                val allAfterRefund = invoiceWithItems.items.all { item ->
                    val prev = alreadyRefundedItems[item.id] ?: 0.0
                    val cur = draftItems.filter { it.invoiceItemId == item.id }.sumOf { it.quantity }
                    (prev + cur) + 0.001 >= item.quantity
                }
                val newRefundedTotal = (freshInv.refundedUsd + totalRefundUsd).coerceAtMost(freshInv.totalUsd)
                val newStatus = if (allAfterRefund || newRefundedTotal + 0.01 >= freshInv.totalUsd) {
                    RefundStatus.FULL
                } else {
                    RefundStatus.PARTIAL
                }

                val existingCount = refundDao.getRefundsWithItemsOnce().size
                val refundNumber = "#R${(existingCount + 1).toString().padStart(3, '0')}"
                val now = System.currentTimeMillis()

                val refundEntity = RefundEntity(
                    refundNumber = refundNumber,
                    invoiceId = freshInv.id,
                    invoiceNumber = freshInv.invoiceNumber,
                    shiftId = shiftId,
                    timestamp = now,
                    customerName = freshInv.customerName,
                    customerCedula = freshInv.customerCedula,
                    refundMethod = refundMethod.name,
                    rateType = rateType.name,
                    rateValue = safeRate,
                    amountUsd = totalRefundUsd,
                    amountBs = totalRefundBs,
                    totalCostUsd = totalCostUsd,
                    reason = reason.trim(),
                    isFullRefund = newStatus == RefundStatus.FULL
                )
                val refundId = refundDao.insertRefund(refundEntity)
                val persistedItems = draftItems.map { it.copy(refundId = refundId) }
                refundDao.insertRefundItems(persistedItems)

                // Restore stock cleanly (handles color variants AND 0.5 sets!)
                val groupedByProduct = persistedItems
                    .filter { !it.isManualService && it.productId != null }
                    .groupBy { it.productId!! }
                for ((prodId, itemsToRestore) in groupedByProduct) {
                    val rel = productDao.getProductByIdOnce(prodId) ?: continue
                    if (rel.product.allowIndividualSale || itemsToRestore.any {
                            it.quantity % 1.0 != 0.0 ||
                                it.productName.contains(" - Solo Dama", ignoreCase = true) ||
                                it.productName.contains(" - Solo Caballero", ignoreCase = true)
                        }
                    ) {
                        val restorations = itemsToRestore.map { rItem ->
                            val opt = rItem.setSaleOption?.let { runCatching { SetSaleOption.valueOf(it) }.getOrNull() }
                                ?: SetStockCalculator.inferSetSaleOption(rItem.productName, rItem.quantity)
                            opt to rItem.quantity
                        }
                        val nextState = SetStockCalculator.applyRestorations(rel.toDomain().setStockState, restorations)
                        productDao.updateSetStock(
                            productId = prodId,
                            fullSets = nextState.fullSets,
                            looseDama = nextState.looseDama,
                            looseCaballero = nextState.looseCaballero
                        )
                    } else {
                        val qtyInt = itemsToRestore.sumOf { ceil(it.quantity).toInt().coerceAtLeast(0) }
                        if (qtyInt > 0) {
                            productDao.adjustSingleStock(prodId, qtyInt)
                        }
                    }

                    // Restore color variant stock if applicable
                    itemsToRestore.forEach { rItem ->
                        val vDelta = ceil(rItem.quantity).toInt().coerceAtLeast(1)
                        val variantId = rItem.variantId ?: rItem.colorName?.takeIf { it.isNotBlank() && it != "Servicio" }?.let { cName ->
                            rel.variants.firstOrNull { it.colorName.equals(cName, ignoreCase = true) }?.id
                        }
                        if (variantId != null) {
                            productDao.adjustVariantStock(variantId, vDelta)
                        }
                    }
                }

                // Update invoice refund status & refundedUsd
                invoiceDao.updateRefundSummary(freshInv.id, newRefundedTotal, newStatus.name)

                // If refunded to Fiado credit, reduce invoice balance & unified Fiado account balance
                if (refundMethod.isCredit) {
                    val newInvFiado = (freshInv.fiadoBalanceUsd - totalRefundUsd).coerceAtLeast(0.0)
                    invoiceDao.updateFiadoBalance(freshInv.id, newInvFiado)

                    val allFiados = fiadoDao.getFiadoAccountsOnce()
                    val matchedFiado = allFiados.firstOrNull { fwp ->
                        fwp.charges.any { it.invoiceId == freshInv.id } || fwp.account.invoiceId == freshInv.id
                    } ?: allFiados.firstOrNull { fwp ->
                        fwp.account.balanceUsd > 0.009 && CustomerKeyUtils.matches(
                            fwp.account.customerName,
                            fwp.account.customerCedula,
                            freshInv.customerName,
                            freshInv.customerCedula
                        )
                    }
                    if (matchedFiado != null) {
                        val newBal = (matchedFiado.account.balanceUsd - totalRefundUsd).coerceAtLeast(0.0)
                        fiadoDao.updateBalance(matchedFiado.account.id, newBal, now)
                        val creditEntry = listOf(PaymentEntry(PaymentMethod.FIADO, totalRefundUsd, totalRefundUsd, reference = refundNumber))
                        fiadoDao.insertPayment(
                            FiadoPaymentEntity(
                                fiadoId = matchedFiado.account.id,
                                timestamp = now,
                                amountUsd = totalRefundUsd,
                                paymentsJson = PaymentEntry.listToJson(creditEntry),
                                rateType = rateType.name,
                                rateValue = safeRate,
                                note = buildString {
                                    append("Reembolso $refundNumber (${freshInv.invoiceNumber})")
                                    if (reason.isNotBlank()) append(" · ${reason.trim()}")
                                },
                                entryType = FiadoEntryType.REEMBOLSO
                            )
                        )
                    }
                }

                RefundWithItems(refundEntity.copy(id = refundId), persistedItems)
            }
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun openCashShift(openingUsd: Double, openingBs: Double, notes: String) =
        withContext(Dispatchers.IO) {
            cashDao.insertShift(
                CashShiftEntity(
                    openedAt = System.currentTimeMillis(),
                    openingUsd = openingUsd,
                    openingBs = openingBs,
                    isOpen = true,
                    notes = notes.trim()
                )
            )
        }

    suspend fun closeCashShift(
        shift: CashShiftEntity,
        actualUsd: Double,
        actualBs: Double,
        notes: String
    ) = withContext(Dispatchers.IO) {
        cashDao.updateShift(
            shift.copy(
                closedAt = System.currentTimeMillis(),
                closingActualUsd = actualUsd,
                closingActualBs = actualBs,
                isOpen = false,
                notes = notes.trim()
            )
        )
    }

    suspend fun addExpense(
        shiftId: Long,
        description: String,
        amount: Double,
        isUsd: Boolean,
        usdtRate: Double,
        category: String = ExpenseCategories.OTROS,
        paymentMethod: String = if (isUsd) ExpensePaymentMethods.EFECTIVO_USD else ExpensePaymentMethods.PAGO_MOVIL,
        timestamp: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        val safeUsdtRate = if (usdtRate > 0.0) usdtRate else 52.0
        val cleanOriginal = InvoiceReceiptHelper.round2(amount.coerceAtLeast(0.0))
        val realUsdt = if (isUsd) cleanOriginal else InvoiceReceiptHelper.round2(cleanOriginal / safeUsdtRate)
        val amtBs = if (isUsd) InvoiceReceiptHelper.round2(cleanOriginal * safeUsdtRate) else cleanOriginal
        cashDao.insertExpense(
            CashExpenseEntity(
                shiftId = shiftId,
                timestamp = timestamp,
                description = description.trim(),
                amountUsd = realUsdt,
                amountBs = amtBs,
                isUsd = isUsd,
                category = category,
                paymentMethod = paymentMethod,
                originalAmount = cleanOriginal,
                currency = if (isUsd) "USDT" else "BS",
                usdtRateUsed = safeUsdtRate,
                realUsdtAmount = realUsdt
            )
        )
    }

    suspend fun deleteExpense(expense: CashExpenseEntity) = withContext(Dispatchers.IO) {
        cashDao.deleteExpense(expense)
    }

    suspend fun recordP2PExchange(
        shiftId: Long,
        amountBs: Double,
        binanceRateUsed: Double,
        referenceUsdtRate: Double,
        notes: String = ""
    ): P2PExchangeEntity = withContext(Dispatchers.IO) {
        val cleanBs = InvoiceReceiptHelper.round2(amountBs.coerceAtLeast(0.0))
        val safeRate = if (binanceRateUsed > 0.0) binanceRateUsed else referenceUsdtRate.coerceAtLeast(0.01)
        val safeRef = if (referenceUsdtRate > 0.0) referenceUsdtRate else safeRate
        val usdtReceived = InvoiceReceiptHelper.round2(cleanBs / safeRate)
        val expectedUsdt = InvoiceReceiptHelper.round2(cleanBs / safeRef)
        val adjustmentUsdt = InvoiceReceiptHelper.round2(usdtReceived - expectedUsdt)
        val entity = P2PExchangeEntity(
            shiftId = shiftId,
            timestamp = System.currentTimeMillis(),
            amountBs = cleanBs,
            binanceRateUsed = safeRate,
            referenceUsdtRate = safeRef,
            usdtReceived = usdtReceived,
            exchangeAdjustmentUsdt = adjustmentUsdt,
            notes = notes.trim()
        )
        val id = cashDao.insertP2PExchange(entity)
        entity.copy(id = id)
    }

    suspend fun deleteP2PExchange(exchange: P2PExchangeEntity) = withContext(Dispatchers.IO) {
        cashDao.deleteP2PExchange(exchange)
    }

    suspend fun createQuote(
        cartItems: List<CartItem>,
        customerName: String,
        customerCedula: String,
        customerPhone: String,
        rateType: RateType,
        rateValue: Double,
        globalDiscountUsd: Double,
        notes: String,
        isDelivery: Boolean = false,
        deliveryAddress: String = "",
        deliveryCostUsd: Double = 0.0,
        deliveryNote: String = "",
        validityText: String = "",
        bcvRate: Double = rateValue,
        binanceRate: Double = rateValue
    ): QuoteEntity = withContext(Dispatchers.IO) {
        val quoteNumber = settingsRepo.consumeNextQuoteNumber()
        val productsSubtotalUsd = cartItems.sumOf { it.grossUsd }
        val wholesaleSavingsUsd = cartItems.sumOf { it.wholesaleUnitSavingsUsd }
        val netItemsUsd = cartItems.sumOf { it.netUsd }
        val safeDeliveryCost = if (isDelivery) deliveryCostUsd.coerceAtLeast(0.0) else 0.0
        val totalUsd = (netItemsUsd - globalDiscountUsd + safeDeliveryCost).coerceAtLeast(0.0)
        val totalBs = totalUsd * rateValue
        val bcvTotalBs = totalUsd * (if (bcvRate > 0) bcvRate else rateValue)
        val binanceTotalBs = totalUsd * (if (binanceRate > 0) binanceRate else rateValue)
        val itemsArr = JSONArray().apply {
            cartItems.forEach { item ->
                put(JSONObject().apply {
                    put("key", item.key)
                    if (item.productId != null) put("productId", item.productId)
                    put("productName", item.productName)
                    put("sku", item.sku)
                    put("unitPriceUsd", item.unitPriceUsd)
                    put("unitDivisaPriceUsd", item.unitDivisaPriceUsd)
                    put("unitCostUsd", item.unitCostUsd)
                    put("quantity", item.quantity)
                    put("discountValue", item.discountValue)
                    put("discountIsPercent", item.discountIsPercent)
                    put("maxStock", item.maxStock)
                    put("isManualService", item.isManualService)
                    put("drawableResName", item.drawableResName)
                    put("wholesaleMinQty", item.wholesaleMinQty)
                    put("wholesalePriceUsd", item.wholesalePriceUsd)
                    put("wholesaleDiscountPct", item.wholesaleDiscountPct)
                    put("wholesaleRateType", item.wholesaleRateType.name)
                    put("wholesaleApplied", item.wholesaleApplied)
                    if (item.setSaleOption != null) put("setSaleOption", item.setSaleOption.name)
                    if (item.chargedUnitUsd != null) put("chargedUnitUsd", item.chargedUnitUsd)
                    if (!item.colorName.isNullOrBlank()) put("colorName", item.colorName)
                    if (!item.colorHex.isNullOrBlank()) put("colorHex", item.colorHex)
                    if (item.variantId != null) put("variantId", item.variantId)
                })
            }
        }
        val quote = QuoteEntity(
            quoteNumber = quoteNumber,
            timestamp = System.currentTimeMillis(),
            customerName = customerName.trim().ifEmpty { "Cliente General" },
            customerCedula = customerCedula.trim(),
            customerPhone = customerPhone.trim(),
            rateType = rateType.name,
            rateValue = rateValue,
            subtotalUsd = productsSubtotalUsd,
            discountUsd = (globalDiscountUsd + (productsSubtotalUsd - netItemsUsd)).coerceAtLeast(0.0),
            totalUsd = totalUsd,
            totalBs = totalBs,
            itemsJson = itemsArr.toString(),
            status = QuoteStatus.PENDING.name,
            notes = notes.trim(),
            isDelivery = isDelivery,
            deliveryAddress = if (isDelivery) deliveryAddress.trim() else "",
            deliveryCostUsd = safeDeliveryCost,
            deliveryNote = if (isDelivery) deliveryNote.trim() else "",
            validityText = validityText.trim(),
            wholesaleSavingsUsd = wholesaleSavingsUsd,
            bcvTotalBs = bcvTotalBs,
            binanceTotalBs = binanceTotalBs
        )
        val id = quoteDao.insertQuote(quote)
        quote.copy(id = id)
    }

    suspend fun markQuoteConverted(quoteId: Long) = withContext(Dispatchers.IO) {
        quoteDao.updateQuoteStatus(quoteId, QuoteStatus.CONVERTED.name)
    }

    suspend fun deleteQuote(quote: QuoteEntity) = withContext(Dispatchers.IO) {
        quoteDao.deleteQuote(quote)
    }

    suspend fun saveDeliveryZones(zones: List<DeliveryZone>) = withContext(Dispatchers.IO) {
        settingsRepo.saveDeliveryZones(zones)
    }

    suspend fun clearAllDemoData() = withContext(Dispatchers.IO) {
        db.withTransaction {
            refundDao.deleteAllRefundItems()
            refundDao.deleteAllRefunds()
            fiadoDao.deleteAllCharges()
            fiadoDao.deleteAllPayments()
            fiadoDao.deleteAllAccounts()
            invoiceDao.deleteAllItems()
            invoiceDao.deleteAllInvoices()
            productDao.deleteAllVariants()
            productDao.deleteAllProducts()
            cashDao.deleteAllExpenses()
            cashDao.deleteAllP2PExchanges()
            cashDao.deleteAllShifts()
            quoteDao.deleteAllQuotes()
            customerDao.deleteAllCustomers()
        }
        settingsRepo.resetSequence(1)
    }

    // --- BACKUP JSON ---
    suspend fun exportFullBackupJson(): String = withContext(Dispatchers.IO) {
        val settings = settingsRepo.getSettingsOnce()
        val products = productDao.getProductsWithVariantsOnce()
        val invoices = invoiceDao.getInvoicesWithItemsOnce()
        val fiados = fiadoDao.getFiadoAccountsOnce()
        val shifts = cashDao.getShiftsOnce()
        val expenses = cashDao.getExpensesOnce()
        val quotes = quoteDao.getQuotesOnce()

        JSONObject().apply {
            put("app", "AlionShop")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())

            put("settings", JSONObject().apply {
                put("storeName", settings.storeName)
                put("rif", settings.rif)
                put("address", settings.address)
                put("phone", settings.phone)
                put("email", settings.email)
                put("thankYouMessage", settings.thankYouMessage)
                put("fiadoHookMessage", settings.fiadoHookMessage)
                put("bcvRate", settings.bcvRate)
                put("binanceRate", settings.binanceRate)
                put("defaultRateType", settings.defaultRateType.name)
                put("nextInvoiceSeq", settings.nextInvoiceSeq)
                put("customCategories", JSONArray().apply {
                    settings.customCategories.forEach { put(it) }
                })
                put("divisaDiscountEnabled", settings.divisaDiscountEnabled)
                put("divisaDiscountValue", settings.divisaDiscountValue)
                put("divisaDiscountIsPercent", settings.divisaDiscountIsPercent)
                put("divisaDiscountApplyMode", settings.divisaDiscountApplyMode.name)
                put("divisaDiscountMethods", settings.divisaDiscountMethods.name)
                put("freeDeliveryEnabled", settings.freeDeliveryEnabled)
                put("freeDeliveryMinUsd", settings.freeDeliveryMinUsd)
                put("standardDeliveryCostUsd", settings.standardDeliveryCostUsd)
            })

            put("products", JSONArray().apply {
                products.forEach { pwv ->
                    val p = pwv.product
                    put(JSONObject().apply {
                        put("name", p.name)
                        put("sku", p.sku)
                        put("barcode", p.barcode)
                        put("category", p.category)
                        put("costUsd", p.costUsd)
                        put("priceUsd", p.priceUsd)
                        put("divisaPriceUsd", p.divisaPriceUsd)
                        put("minStock", p.minStock)
                        put("notes", p.notes)
                        put("drawableResName", p.drawableResName)
                        put("imageBase64", p.imageBase64)
                        put("isSingleStock", p.isSingleStock)
                        put("singleStockQty", p.singleStockQty)
                        put("wholesaleMinQty", p.wholesaleMinQty)
                        put("wholesalePriceUsd", p.wholesalePriceUsd)
                        put("wholesaleDiscountPct", p.wholesaleDiscountPct)
                        put("wholesaleRateType", p.wholesaleRateType)
                        put("allowIndividualSale", p.allowIndividualSale)
                        put("damaPriceUsd", p.damaPriceUsd)
                        put("caballeroPriceUsd", p.caballeroPriceUsd)
                        put("looseDamaQty", p.looseDamaQty)
                        put("looseCaballeroQty", p.looseCaballeroQty)
                        put("isActive", p.isActive)
                        put("variants", JSONArray().apply {
                            pwv.variants.forEach { v ->
                                put(JSONObject().apply {
                                    put("colorName", v.colorName)
                                    put("colorHex", v.colorHex)
                                    put("quantity", v.quantity)
                                })
                            }
                        })
                    })
                }
            })

            put("invoices", JSONArray().apply {
                invoices.forEach { iwi ->
                    val inv = iwi.invoice
                    put(JSONObject().apply {
                        put("invoiceNumber", inv.invoiceNumber)
                        put("timestamp", inv.timestamp)
                        put("customerName", inv.customerName)
                        put("customerCedula", inv.customerCedula)
                        put("customerPhone", inv.customerPhone)
                        put("rateType", inv.rateType)
                        put("rateValue", inv.rateValue)
                        put("bcvRateUsed", inv.bcvRateUsed)
                        put("binanceRateUsed", inv.binanceRateUsed)
                        put("subtotalUsd", inv.subtotalUsd)
                        put("discountUsd", inv.discountUsd)
                        put("totalUsd", inv.totalUsd)
                        put("totalBs", inv.totalBs)
                        put("paymentsJson", inv.paymentsJson)
                        put("fiadoBalanceUsd", inv.fiadoBalanceUsd)
                        put("changeUsd", inv.changeUsd)
                        put("changeBs", inv.changeBs)
                        put("notes", inv.notes)
                        put("items", JSONArray().apply {
                            iwi.items.forEach { itItem ->
                                put(JSONObject().apply {
                                    put("productName", itItem.productName)
                                    put("colorName", itItem.colorName ?: "")
                                    put("colorHex", itItem.colorHex ?: "")
                                    put("quantity", itItem.quantity)
                                    put("unitPriceUsd", itItem.unitPriceUsd)
                                    put("unitCostUsd", itItem.unitCostUsd)
                                    put("itemDiscountUsd", itItem.itemDiscountUsd)
                                    put("isManualService", itItem.isManualService)
                                })
                            }
                        })
                    })
                }
            })

            put("fiados", JSONArray().apply {
                fiados.forEach { fwp ->
                    val f = fwp.account
                    put(JSONObject().apply {
                        put("customerName", f.customerName)
                        put("customerCedula", f.customerCedula)
                        put("customerPhone", f.customerPhone)
                        put("invoiceNumber", f.invoiceNumber)
                        put("initialDebtUsd", f.initialDebtUsd)
                        put("balanceUsd", f.balanceUsd)
                        put("createdAt", f.createdAt)
                        put("lastPaymentAt", f.lastPaymentAt ?: 0L)
                        put("payments", JSONArray().apply {
                            fwp.payments.forEach { pay ->
                                put(JSONObject().apply {
                                    put("timestamp", pay.timestamp)
                                    put("amountUsd", pay.amountUsd)
                                    put("paymentsJson", pay.paymentsJson)
                                    put("rateType", pay.rateType)
                                    put("rateValue", pay.rateValue)
                                    put("note", pay.note)
                                    put("entryType", pay.entryType)
                                })
                            }
                        })
                        put("charges", JSONArray().apply {
                            fwp.charges.forEach { ch ->
                                put(JSONObject().apply {
                                    put("invoiceNumber", ch.invoiceNumber)
                                    put("timestamp", ch.timestamp)
                                    put("amountUsd", ch.amountUsd)
                                    put("itemsJson", ch.itemsJson)
                                })
                            }
                        })
                    })
                }
            })

            put("shifts", JSONArray().apply {
                shifts.forEach { s ->
                    put(JSONObject().apply {
                        put("openedAt", s.openedAt)
                        put("closedAt", s.closedAt ?: 0L)
                        put("openingUsd", s.openingUsd)
                        put("openingBs", s.openingBs)
                        put("closingActualUsd", s.closingActualUsd ?: -1.0)
                        put("closingActualBs", s.closingActualBs ?: -1.0)
                        put("isOpen", s.isOpen)
                        put("notes", s.notes)
                    })
                }
            })

            put("expenses", JSONArray().apply {
                expenses.forEach { e ->
                    put(JSONObject().apply {
                        put("timestamp", e.timestamp)
                        put("description", e.description)
                        put("amountUsd", e.amountUsd)
                        put("amountBs", e.amountBs)
                        put("isUsd", e.isUsd)
                        put("category", e.category)
                        put("paymentMethod", e.paymentMethod)
                        put("originalAmount", e.originalAmount)
                        put("currency", e.currency)
                        put("usdtRateUsed", e.usdtRateUsed)
                        put("realUsdtAmount", e.realUsdtAmount)
                    })
                }
            })

            val p2pExchanges = cashDao.getP2PExchangesOnce()
            put("p2pExchanges", JSONArray().apply {
                p2pExchanges.forEach { ex ->
                    put(JSONObject().apply {
                        put("shiftId", ex.shiftId)
                        put("timestamp", ex.timestamp)
                        put("amountBs", ex.amountBs)
                        put("binanceRateUsed", ex.binanceRateUsed)
                        put("referenceUsdtRate", ex.referenceUsdtRate)
                        put("usdtReceived", ex.usdtReceived)
                        put("exchangeAdjustmentUsdt", ex.exchangeAdjustmentUsdt)
                        put("notes", ex.notes)
                    })
                }
            })

            put("quotes", JSONArray().apply {
                quotes.forEach { q ->
                    put(JSONObject().apply {
                        put("quoteNumber", q.quoteNumber)
                        put("timestamp", q.timestamp)
                        put("customerName", q.customerName)
                        put("customerCedula", q.customerCedula)
                        put("customerPhone", q.customerPhone)
                        put("rateType", q.rateType)
                        put("rateValue", q.rateValue)
                        put("subtotalUsd", q.subtotalUsd)
                        put("discountUsd", q.discountUsd)
                        put("totalUsd", q.totalUsd)
                        put("totalBs", q.totalBs)
                        put("itemsJson", q.itemsJson)
                        put("status", q.status)
                        put("notes", q.notes)
                        put("isDelivery", q.isDelivery)
                        put("deliveryAddress", q.deliveryAddress)
                        put("deliveryCostUsd", q.deliveryCostUsd)
                        put("deliveryNote", q.deliveryNote)
                        put("validityText", q.validityText)
                        put("wholesaleSavingsUsd", q.wholesaleSavingsUsd)
                        put("bcvTotalBs", q.bcvTotalBs)
                        put("binanceTotalBs", q.binanceTotalBs)
                    })
                }
            })

            val customers = customerDao.getCustomersOnce()
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name)
                        put("cedula", c.cedula)
                        put("phone", c.phone)
                        put("isWholesale", c.isWholesale)
                        put("notes", c.notes)
                        put("updatedAt", c.updatedAt)
                    })
                }
            })
        }.toString(2)
    }

    suspend fun importFullBackupJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(rawJson)
            val currentSettings = settingsRepo.getSettingsOnce()
            val sObj = root.optJSONObject("settings")
            if (sObj != null) {
                settingsRepo.restoreSettings(
                    StoreSettings(
                        storeName = sObj.optString("storeName", currentSettings.storeName),
                        rif = sObj.optString("rif", currentSettings.rif),
                        address = sObj.optString("address", currentSettings.address),
                        phone = sObj.optString("phone", currentSettings.phone),
                        email = sObj.optString("email", currentSettings.email)
                            .ifBlank { StoreSettings.DEFAULT_EMAIL },
                        thankYouMessage = sObj.optString("thankYouMessage", currentSettings.thankYouMessage),
                        fiadoHookMessage = sObj.optString("fiadoHookMessage", currentSettings.fiadoHookMessage)
                            .ifBlank { StoreSettings.DEFAULT_FIADO_HOOK_MESSAGE },
                        logoUri = currentSettings.logoUri,
                        bcvRate = sObj.optDouble("bcvRate", currentSettings.bcvRate),
                        binanceRate = sObj.optDouble("binanceRate", currentSettings.binanceRate),
                        defaultRateType = runCatching {
                            RateType.valueOf(sObj.optString("defaultRateType", RateType.BCV.name))
                        }.getOrDefault(RateType.BCV),
                        nextInvoiceSeq = sObj.optInt("nextInvoiceSeq", 1),
                        customCategories = run {
                            val cArr = sObj.optJSONArray("customCategories")
                            if (cArr != null && cArr.length() > 0) {
                                (0 until cArr.length()).mapNotNull { i ->
                                    cArr.optString(i).trim().takeIf { it.isNotEmpty() }
                                }.distinctBy { it.lowercase() }.ifEmpty { currentSettings.customCategories }
                            } else currentSettings.customCategories
                        },
                        divisaDiscountEnabled = sObj.optBoolean("divisaDiscountEnabled", currentSettings.divisaDiscountEnabled),
                        divisaDiscountValue = sObj.optDouble("divisaDiscountValue", currentSettings.divisaDiscountValue),
                        divisaDiscountIsPercent = sObj.optBoolean("divisaDiscountIsPercent", currentSettings.divisaDiscountIsPercent),
                        divisaDiscountApplyMode = runCatching {
                            DivisaDiscountApplyMode.valueOf(
                                sObj.optString("divisaDiscountApplyMode", currentSettings.divisaDiscountApplyMode.name)
                            )
                        }.getOrDefault(currentSettings.divisaDiscountApplyMode),
                        divisaDiscountMethods = runCatching {
                            DivisaDiscountMethods.valueOf(
                                sObj.optString("divisaDiscountMethods", currentSettings.divisaDiscountMethods.name)
                            )
                        }.getOrDefault(currentSettings.divisaDiscountMethods),
                        freeDeliveryEnabled = sObj.optBoolean("freeDeliveryEnabled", currentSettings.freeDeliveryEnabled),
                        freeDeliveryMinUsd = sObj.optDouble("freeDeliveryMinUsd", currentSettings.freeDeliveryMinUsd),
                        standardDeliveryCostUsd = sObj.optDouble("standardDeliveryCostUsd", currentSettings.standardDeliveryCostUsd)
                    )
                )
            }

            var prodCount = 0
            var invCount = 0

            db.withTransaction {
                fiadoDao.deleteAllPayments()
                fiadoDao.deleteAllAccounts()
                invoiceDao.deleteAllItems()
                invoiceDao.deleteAllInvoices()
                productDao.deleteAllVariants()
                productDao.deleteAllProducts()
                cashDao.deleteAllExpenses()
                cashDao.deleteAllP2PExchanges()
                cashDao.deleteAllShifts()
                quoteDao.deleteAllQuotes()

                val pArr = root.optJSONArray("products") ?: JSONArray()
                for (i in 0 until pArr.length()) {
                    val o = pArr.getJSONObject(i)
                    val pId = productDao.insertProduct(
                        ProductEntity(
                            name = o.getString("name"),
                            sku = o.optString("sku", ""),
                            barcode = o.optString("barcode", ""),
                            category = o.optString("category", ProductCategories.ALL.first()),
                            costUsd = o.optDouble("costUsd", 0.0),
                            priceUsd = o.optDouble("priceUsd", 0.0),
                            divisaPriceUsd = o.optDouble("divisaPriceUsd", 0.0),
                            minStock = o.optInt("minStock", 2),
                            notes = o.optString("notes", ""),
                            drawableResName = o.optString("drawableResName", ""),
                            imageBase64 = o.optString("imageBase64", ""),
                            isSingleStock = o.optBoolean("isSingleStock", false),
                            singleStockQty = o.optInt("singleStockQty", 0),
                            wholesaleMinQty = o.optInt("wholesaleMinQty", 0),
                            wholesalePriceUsd = o.optDouble("wholesalePriceUsd", 0.0),
                            wholesaleDiscountPct = o.optDouble("wholesaleDiscountPct", 0.0),
                            wholesaleRateType = WholesaleRateType.fromName(o.optString("wholesaleRateType", WholesaleRateType.BCV.name)).name,
                            allowIndividualSale = o.optBoolean("allowIndividualSale", false),
                            damaPriceUsd = o.optDouble("damaPriceUsd", 0.0),
                            caballeroPriceUsd = o.optDouble("caballeroPriceUsd", 0.0),
                            looseDamaQty = o.optInt("looseDamaQty", 0),
                            looseCaballeroQty = o.optInt("looseCaballeroQty", 0),
                            isActive = o.optBoolean("isActive", true)
                        )
                    )
                    val vArr = o.optJSONArray("variants") ?: JSONArray()
                    val vList = (0 until vArr.length()).map { vi ->
                        val vo = vArr.getJSONObject(vi)
                        ColorVariantEntity(
                            productId = pId,
                            colorName = vo.getString("colorName"),
                            colorHex = vo.optString("colorHex", "#6B6B70"),
                            quantity = vo.optInt("quantity", 0)
                        )
                    }
                    if (vList.isNotEmpty()) productDao.insertVariants(vList)
                    prodCount++
                }

                val invNumberToId = mutableMapOf<String, Long>()
                val iArr = root.optJSONArray("invoices") ?: JSONArray()
                for (i in 0 until iArr.length()) {
                    val o = iArr.getJSONObject(i)
                    val invNum = o.getString("invoiceNumber")
                    val invId = invoiceDao.insertInvoice(
                        InvoiceEntity(
                            invoiceNumber = invNum,
                            timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                            customerName = o.optString("customerName", "Cliente General"),
                            customerCedula = o.optString("customerCedula", ""),
                            customerPhone = o.optString("customerPhone", ""),
                            rateType = o.optString("rateType", RateType.BCV.name),
                            rateValue = o.optDouble("rateValue", 52.0),
                            bcvRateUsed = o.optDouble("bcvRateUsed", o.optDouble("rateValue", 52.0)),
                            binanceRateUsed = o.optDouble("binanceRateUsed", o.optDouble("rateValue", 52.0)),
                            subtotalUsd = o.optDouble("subtotalUsd", 0.0),
                            discountUsd = o.optDouble("discountUsd", 0.0),
                            totalUsd = o.optDouble("totalUsd", 0.0),
                            totalBs = o.optDouble("totalBs", 0.0),
                            paymentsJson = o.optString("paymentsJson", "[]"),
                            fiadoBalanceUsd = o.optDouble("fiadoBalanceUsd", 0.0),
                            changeUsd = o.optDouble("changeUsd", 0.0),
                            changeBs = o.optDouble("changeBs", 0.0),
                            notes = o.optString("notes", "")
                        )
                    )
                    invNumberToId[invNum] = invId
                    val itArr = o.optJSONArray("items") ?: JSONArray()
                    val itList = (0 until itArr.length()).map { ii ->
                        val io = itArr.getJSONObject(ii)
                        InvoiceItemEntity(
                            invoiceId = invId,
                            productId = null,
                            productName = io.getString("productName"),
                            variantId = null,
                            colorName = io.optString("colorName").ifBlank { null },
                            colorHex = io.optString("colorHex").ifBlank { null },
                            quantity = io.optDouble("quantity", 1.0),
                            unitPriceUsd = io.optDouble("unitPriceUsd", 0.0),
                            unitCostUsd = io.optDouble("unitCostUsd", 0.0),
                            itemDiscountUsd = io.optDouble("itemDiscountUsd", 0.0),
                            isManualService = io.optBoolean("isManualService", false)
                        )
                    }
                    if (itList.isNotEmpty()) invoiceDao.insertItems(itList)
                    invCount++
                }

                val fArr = root.optJSONArray("fiados") ?: JSONArray()
                for (i in 0 until fArr.length()) {
                    val o = fArr.getJSONObject(i)
                    val invNum = o.optString("invoiceNumber", "")
                    val fid = fiadoDao.insertAccount(
                        FiadoAccountEntity(
                            customerName = o.getString("customerName"),
                            customerCedula = o.optString("customerCedula", ""),
                            customerPhone = o.optString("customerPhone", ""),
                            invoiceId = invNumberToId[invNum] ?: 0L,
                            invoiceNumber = invNum,
                            initialDebtUsd = o.optDouble("initialDebtUsd", 0.0),
                            balanceUsd = o.optDouble("balanceUsd", 0.0),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            lastPaymentAt = o.optLong("lastPaymentAt", 0L).takeIf { it > 0L }
                        )
                    )
                    val fpArr = o.optJSONArray("payments") ?: JSONArray()
                    for (pi in 0 until fpArr.length()) {
                        val po = fpArr.getJSONObject(pi)
                        fiadoDao.insertPayment(
                            FiadoPaymentEntity(
                                fiadoId = fid,
                                timestamp = po.optLong("timestamp", System.currentTimeMillis()),
                                amountUsd = po.optDouble("amountUsd", 0.0),
                                paymentsJson = po.optString("paymentsJson", "[]"),
                                rateType = po.optString("rateType", RateType.BCV.name),
                                rateValue = po.optDouble("rateValue", 52.0),
                                note = po.optString("note", ""),
                                entryType = po.optString("entryType", FiadoEntryType.ABONO)
                            )
                        )
                    }
                    val chArr = o.optJSONArray("charges") ?: JSONArray()
                    for (ci in 0 until chArr.length()) {
                        val co = chArr.getJSONObject(ci)
                        val chInvNum = co.optString("invoiceNumber", invNum)
                        fiadoDao.insertCharge(
                            FiadoChargeEntity(
                                fiadoId = fid,
                                invoiceId = invNumberToId[chInvNum] ?: 0L,
                                invoiceNumber = chInvNum,
                                timestamp = co.optLong("timestamp", System.currentTimeMillis()),
                                amountUsd = co.optDouble("amountUsd", 0.0),
                                itemsJson = co.optString("itemsJson", "[]")
                            )
                        )
                    }
                }

                val shArr = root.optJSONArray("shifts") ?: JSONArray()
                var lastShiftId = 0L
                for (i in 0 until shArr.length()) {
                    val o = shArr.getJSONObject(i)
                    lastShiftId = cashDao.insertShift(
                        CashShiftEntity(
                            openedAt = o.optLong("openedAt", System.currentTimeMillis()),
                            closedAt = o.optLong("closedAt", 0L).takeIf { it > 0L },
                            openingUsd = o.optDouble("openingUsd", 0.0),
                            openingBs = o.optDouble("openingBs", 0.0),
                            closingActualUsd = o.optDouble("closingActualUsd", -1.0).takeIf { it >= 0.0 },
                            closingActualBs = o.optDouble("closingActualBs", -1.0).takeIf { it >= 0.0 },
                            isOpen = o.optBoolean("isOpen", false),
                            notes = o.optString("notes", "")
                        )
                    )
                }

                val exArr = root.optJSONArray("expenses") ?: JSONArray()
                for (i in 0 until exArr.length()) {
                    val o = exArr.getJSONObject(i)
                    val isUsd = o.optBoolean("isUsd", true)
                    val amtUsd = o.optDouble("amountUsd", 0.0)
                    val amtBs = o.optDouble("amountBs", 0.0)
                    cashDao.insertExpense(
                        CashExpenseEntity(
                            shiftId = lastShiftId,
                            timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                            description = o.getString("description"),
                            amountUsd = amtUsd,
                            amountBs = amtBs,
                            isUsd = isUsd,
                            category = o.optString("category", ExpenseCategories.OTROS),
                            paymentMethod = o.optString("paymentMethod", if (isUsd) ExpensePaymentMethods.EFECTIVO_USD else ExpensePaymentMethods.EFECTIVO_BS),
                            originalAmount = o.optDouble("originalAmount", if (isUsd) amtUsd else amtBs),
                            currency = o.optString("currency", if (isUsd) "USDT" else "BS"),
                            usdtRateUsed = o.optDouble("usdtRateUsed", 0.0),
                            realUsdtAmount = o.optDouble("realUsdtAmount", amtUsd)
                        )
                    )
                }

                val p2pArr = root.optJSONArray("p2pExchanges") ?: JSONArray()
                for (i in 0 until p2pArr.length()) {
                    val o = p2pArr.getJSONObject(i)
                    cashDao.insertP2PExchange(
                        P2PExchangeEntity(
                            shiftId = lastShiftId,
                            timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                            amountBs = o.optDouble("amountBs", 0.0),
                            binanceRateUsed = o.optDouble("binanceRateUsed", 0.0),
                            referenceUsdtRate = o.optDouble("referenceUsdtRate", 0.0),
                            usdtReceived = o.optDouble("usdtReceived", 0.0),
                            exchangeAdjustmentUsdt = o.optDouble("exchangeAdjustmentUsdt", 0.0),
                            notes = o.optString("notes", "")
                        )
                    )
                }

                val qArr = root.optJSONArray("quotes") ?: JSONArray()
                for (i in 0 until qArr.length()) {
                    val o = qArr.getJSONObject(i)
                    quoteDao.insertQuote(
                        QuoteEntity(
                            quoteNumber = o.optString("quoteNumber", "COT-${i + 1}"),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                            customerName = o.optString("customerName", "Cliente General"),
                            customerCedula = o.optString("customerCedula", ""),
                            customerPhone = o.optString("customerPhone", ""),
                            rateType = o.optString("rateType", RateType.BCV.name),
                            rateValue = o.optDouble("rateValue", 52.0),
                            subtotalUsd = o.optDouble("subtotalUsd", 0.0),
                            discountUsd = o.optDouble("discountUsd", 0.0),
                            totalUsd = o.optDouble("totalUsd", 0.0),
                            totalBs = o.optDouble("totalBs", 0.0),
                            itemsJson = o.optString("itemsJson", "[]"),
                            status = o.optString("status", QuoteStatus.PENDING.name),
                            notes = o.optString("notes", ""),
                            isDelivery = o.optBoolean("isDelivery", false),
                            deliveryAddress = o.optString("deliveryAddress", ""),
                            deliveryCostUsd = o.optDouble("deliveryCostUsd", 0.0),
                            deliveryNote = o.optString("deliveryNote", ""),
                            validityText = o.optString("validityText", ""),
                            wholesaleSavingsUsd = o.optDouble("wholesaleSavingsUsd", 0.0),
                            bcvTotalBs = o.optDouble("bcvTotalBs", 0.0),
                            binanceTotalBs = o.optDouble("binanceTotalBs", 0.0)
                        )
                    )
                }

                customerDao.deleteAllCustomers()
                val cArr = root.optJSONArray("customers") ?: JSONArray()
                for (i in 0 until cArr.length()) {
                    val o = cArr.getJSONObject(i)
                    customerDao.insertCustomer(
                        CustomerEntity(
                            name = o.optString("name", "Cliente"),
                            cedula = o.optString("cedula", ""),
                            phone = o.optString("phone", ""),
                            isWholesale = o.optBoolean("isWholesale", false),
                            notes = o.optString("notes", ""),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            Result.success("Respaldo restaurado: $prodCount productos y $invCount facturas.")
        } catch (e: Exception) {
            Result.failure(Exception("Archivo JSON inválido: ${e.message}"))
        }
    }

    // --- CLOUD SYNC SNAPSHOT HELPERS ---
    suspend fun getProductsSnapshot(): List<ProductWithVariants> = withContext(Dispatchers.IO) {
        productDao.getProductsWithVariantsOnce().map { it.toDomain() }
    }

    suspend fun getInvoicesSnapshot(): List<InvoiceWithItems> = withContext(Dispatchers.IO) {
        invoiceDao.getInvoicesWithItemsOnce().map { it.toDomain() }
    }

    suspend fun getQuotesSnapshot(): List<QuoteEntity> = withContext(Dispatchers.IO) {
        quoteDao.getQuotesOnce()
    }

    suspend fun getCustomersSnapshot(): List<CustomerEntity> = withContext(Dispatchers.IO) {
        customerDao.getCustomersOnce()
    }

    suspend fun getFiadosSnapshot(): List<FiadoWithPayments> = withContext(Dispatchers.IO) {
        fiadoDao.getFiadoAccountsOnce().map { it.toDomain() }
    }

    suspend fun getExpensesSnapshot(): List<CashExpenseEntity> = withContext(Dispatchers.IO) {
        cashDao.getExpensesOnce()
    }

    suspend fun getSettingsSnapshot(): StoreSettings = withContext(Dispatchers.IO) {
        settingsRepo.getSettingsOnce()
    }

    suspend fun replaceProductsFromCloud(items: List<Pair<ProductEntity, List<ColorVariantEntity>>>) =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext
            db.withTransaction {
                productDao.deleteAllVariants()
                productDao.deleteAllProducts()
                items.forEach { (product, variants) ->
                    val total = if (product.isSingleStock || variants.isEmpty()) {
                        product.singleStockQty
                    } else {
                        maxOf(product.singleStockQty, variants.sumOf { it.quantity })
                    }
                    val newPid = productDao.insertProduct(
                        product.copy(id = 0L, isSingleStock = true, singleStockQty = total)
                    )
                    if (variants.isNotEmpty()) {
                        productDao.insertVariants(variants.map { it.copy(id = 0L, productId = newPid) })
                    }
                }
            }
        }

    suspend fun replaceInvoicesFromCloud(items: List<Pair<InvoiceEntity, List<InvoiceItemEntity>>>) =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext
            db.withTransaction {
                invoiceDao.deleteAllItems()
                invoiceDao.deleteAllInvoices()
                items.forEach { (inv, lineItems) ->
                    val newId = invoiceDao.insertInvoice(inv.copy(id = 0L))
                    if (lineItems.isNotEmpty()) {
                        invoiceDao.insertItems(lineItems.map { it.copy(id = 0L, invoiceId = newId) })
                    }
                }
            }
        }

    suspend fun replaceQuotesFromCloud(items: List<QuoteEntity>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        db.withTransaction {
            quoteDao.deleteAllQuotes()
            items.forEach { quoteDao.insertQuote(it.copy(id = 0L)) }
        }
    }

    suspend fun replaceCustomersFromCloud(items: List<CustomerEntity>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        db.withTransaction {
            customerDao.deleteAllCustomers()
            items.forEach { customerDao.insertCustomer(it.copy(id = 0L)) }
        }
    }

    suspend fun replaceFiadosFromCloud(items: List<Pair<FiadoAccountEntity, List<FiadoPaymentEntity>>>) =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext
            db.withTransaction {
                fiadoDao.deleteAllPayments()
                fiadoDao.deleteAllAccounts()
                items.forEach { (acc, payments) ->
                    val newId = fiadoDao.insertAccount(acc.copy(id = 0L))
                    payments.forEach { fiadoDao.insertPayment(it.copy(id = 0L, fiadoId = newId)) }
                }
            }
        }

    suspend fun replaceExpensesFromCloud(items: List<CashExpenseEntity>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val currentShiftId = cashDao.getShiftsOnce().firstOrNull { it.isOpen }?.id ?: 0L
        db.withTransaction {
            cashDao.deleteAllExpenses()
            items.forEach { cashDao.insertExpense(it.copy(id = 0L, shiftId = currentShiftId)) }
        }
    }

    suspend fun applyStoreSettingsFromCloud(remote: StoreSettings) = withContext(Dispatchers.IO) {
        val local = settingsRepo.getSettingsOnce()
        settingsRepo.restoreSettings(
            remote.copy(
                logoUri = local.logoUri,
                demoDataSeeded = true,
                customCategories = remote.customCategories.ifEmpty { local.customCategories }
            )
        )
    }

    // --- CSV INVENTORY & SALES ---
    fun generateInventoryCsvTemplate(): String {
        return buildString {
            appendLine("nombre,sku,codigo_barras,categoria,costo_usd,precio_usd,stock_minimo,colores_y_stock,notas")
            appendLine("Termo Sport 40oz,TRM-40,7591000000100,Vasos y termos,12.00,26.00,2,Negro:#18181B:4|Rosa:#D69AA4:3,Tapa hermética")
            appendLine("Reloj Minimal Dorado,RLJ-05,7591000000200,Relojes,15.00,38.00,1,UNICO:5,Resistente al agua")
        }
    }

    suspend fun exportInventoryCsv(): String = withContext(Dispatchers.IO) {
        val list = productDao.getProductsWithVariantsOnce().map { it.toDomain() }
        buildString {
            appendLine("nombre,sku,codigo_barras,categoria,costo_usd,precio_usd,stock_minimo,stock_total,colores_y_stock,notas")
            list.forEach { pwv ->
                val p = pwv.product
                val variantsStr = if (p.isSingleStock) {
                    "UNICO:${p.singleStockQty}"
                } else {
                    pwv.variants.joinToString("|") { "${it.colorName}:${it.colorHex}:${it.quantity}" }
                }
                appendLine(
                    listOf(
                        csvEscape(p.name),
                        csvEscape(p.sku),
                        csvEscape(p.barcode),
                        csvEscape(p.category),
                        String.format(Locale.US, "%.2f", p.costUsd),
                        String.format(Locale.US, "%.2f", p.priceUsd),
                        p.minStock.toString(),
                        formatQtyPlain(pwv.totalStockDecimal),
                        csvEscape(variantsStr),
                        csvEscape(p.notes)
                    ).joinToString(",")
                )
            }
        }
    }

    suspend fun exportSalesCsv(): String = withContext(Dispatchers.IO) {
        val list = invoiceDao.getInvoicesWithItemsOnce().map { it.toDomain() }
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        buildString {
            appendLine("factura,fecha,cliente,cedula,telefono,tasa_tipo,tasa_valor,total_usd,total_bs,saldo_fiado_usd,productos")
            list.forEach { iwi ->
                val inv = iwi.invoice
                val itemsText = iwi.items.joinToString(" | ") { item ->
                    val c = item.colorName?.let { " ($it)" } ?: ""
                    "${formatQtyPlain(item.quantity)}x ${item.productName}$c"
                }
                appendLine(
                    listOf(
                        csvEscape(inv.invoiceNumber),
                        csvEscape(df.format(Date(inv.timestamp))),
                        csvEscape(inv.customerName),
                        csvEscape(inv.customerCedula),
                        csvEscape(inv.customerPhone),
                        csvEscape(inv.rateType),
                        String.format(Locale.US, "%.2f", inv.rateValue),
                        String.format(Locale.US, "%.2f", inv.totalUsd),
                        String.format(Locale.US, "%.2f", inv.totalBs),
                        String.format(Locale.US, "%.2f", inv.fiadoBalanceUsd),
                        csvEscape(itemsText)
                    ).joinToString(",")
                )
            }
        }
    }

    suspend fun exportCompleteReportCsv(): String = withContext(Dispatchers.IO) {
        val settings = settingsRepo.getSettingsOnce()
        val bcvRate = settings.bcvRate.coerceAtLeast(0.01)
        val products = productDao.getProductsWithVariantsOnce().map { it.toDomain() }
        val invoices = invoiceDao.getInvoicesWithItemsOnce()
            .map { it.toDomain() }
            .sortedByDescending { it.invoice.timestamp }
        val openFiados = fiadoDao.getFiadoAccountsOnce()
            .map { it.toDomain() }
            .filter { it.account.balanceUsd > 0.009 }
            .sortedByDescending { it.account.balanceUsd }
        val df = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "VE"))
        val dfDate = SimpleDateFormat("dd/MM/yyyy", Locale("es", "VE"))

        val totalUnits = products.sumOf { it.totalStockDecimal.coerceAtLeast(0.0) }
        val totalInvestedUsd = products.sumOf { it.product.costUsd * it.totalStockDecimal.coerceAtLeast(0.0) }
        val totalInvestedBs = totalInvestedUsd * bcvRate

        val totalSalesCount = invoices.size
        val totalSalesUsd = invoices.sumOf { it.invoice.totalUsd }
        val totalSalesBs = invoices.sumOf { it.invoice.totalBs }
        val totalRefundedUsd = invoices.sumOf { it.invoice.refundedUsd }
        val netSalesUsd = (totalSalesUsd - totalRefundedUsd).coerceAtLeast(0.0)

        val totalFiadoPendingUsd = openFiados.sumOf { it.account.balanceUsd }
        val totalFiadoPendingBs = totalFiadoPendingUsd * bcvRate

        buildString {
            // UTF-8 BOM so Microsoft Excel / Google Sheets opens Spanish accents properly
            append('\uFEFF')
            appendLine(csvEscape("REPORTE COMPLETO — ${settings.storeName.ifBlank { "AlionShop" }}"))
            appendLine("Fecha de exportación,${csvEscape(df.format(Date()))},Tasa BCV,${String.format(Locale.US, "%.2f", bcvRate)},Tasa Binance,${String.format(Locale.US, "%.2f", settings.binanceRate)}")
            appendLine()

            // === SECCIÓN 1: INVENTARIO ===
            appendLine("=== INVENTARIO ===")
            appendLine(
                listOf(
                    "Total productos",
                    products.size.toString(),
                    "Unidades totales",
                    formatQtyPlain(totalUnits),
                    "Capital invertido (USD)",
                    String.format(Locale.US, "%.2f", totalInvestedUsd),
                    "Capital invertido (Bs BCV)",
                    String.format(Locale.US, "%.2f", totalInvestedBs)
                ).joinToString(",")
            )
            appendLine("Producto,Categoría,Colores disponibles,Stock actual,Costo unitario (USD),Total invertido (USD),Total invertido (Bs BCV),Precio venta (USD),Precio venta (Bs BCV)")
            products.forEach { pwv ->
                val p = pwv.product
                val stock = pwv.totalStockDecimal.coerceAtLeast(0.0)
                val investedUsd = p.costUsd * stock
                val investedBs = investedUsd * bcvRate
                val saleBs = p.priceUsd * bcvRate
                val colorsText = if (p.isSingleStock || pwv.variants.isEmpty()) {
                    "Único"
                } else {
                    pwv.variants.joinToString(" | ") { v ->
                        if (v.quantity > 0) "${v.colorName} (${v.quantity})" else v.colorName
                    }
                }
                appendLine(
                    listOf(
                        csvEscape(p.name),
                        csvEscape(p.category),
                        csvEscape(colorsText),
                        formatQtyPlain(stock),
                        String.format(Locale.US, "%.2f", p.costUsd),
                        String.format(Locale.US, "%.2f", investedUsd),
                        String.format(Locale.US, "%.2f", investedBs),
                        String.format(Locale.US, "%.2f", p.priceUsd),
                        String.format(Locale.US, "%.2f", saleBs)
                    ).joinToString(",")
                )
            }
            appendLine()

            // === SECCIÓN 2: VENTAS ===
            appendLine("=== VENTAS ===")
            appendLine("Cantidad total de ventas realizadas,$totalSalesCount")
            appendLine("Monto total vendido (USD),${String.format(Locale.US, "%.2f", totalSalesUsd)}")
            appendLine("Monto total vendido (Bs.),${String.format(Locale.US, "%.2f", totalSalesBs)}")
            if (totalRefundedUsd > 0.009) {
                appendLine("Total reembolsado (USD),-${String.format(Locale.US, "%.2f", totalRefundedUsd)}")
                appendLine("Total neto de ventas (USD),${String.format(Locale.US, "%.2f", netSalesUsd)}")
            }
            appendLine("N° Factura,Fecha,Cliente,Productos,Método de pago,Total (USD),Total (Bs.),Tasa aplicada,Estado")
            invoices.forEach { iwi ->
                val inv = iwi.invoice
                val itemsText = iwi.items.joinToString(" | ") { item ->
                    val c = item.colorName?.takeIf { it.isNotBlank() && it != "Servicio" }?.let { " [$it]" } ?: ""
                    "${com.example.utils.Formatters.invoiceItemQtyLabel(item.productName, item.quantity)} ${item.productName}$c"
                }
                val paymentMethodText = when {
                    iwi.payments.isNotEmpty() -> iwi.payments.joinToString(" + ") { it.method.label }
                    inv.fiadoBalanceUsd > 0.009 -> "Fiado (Crédito)"
                    else -> "Pago directo"
                }
                val statusText = when {
                    inv.refundStatus == RefundStatus.FULL.name -> "Reembolsada"
                    inv.refundStatus == RefundStatus.PARTIAL.name -> "Reembolso parcial"
                    inv.fiadoBalanceUsd > 0.009 -> "Crédito (Fiado)"
                    else -> "Pagada"
                }
                appendLine(
                    listOf(
                        csvEscape(inv.invoiceNumber),
                        csvEscape(df.format(Date(inv.timestamp))),
                        csvEscape(inv.customerName),
                        csvEscape(itemsText),
                        csvEscape(paymentMethodText),
                        String.format(Locale.US, "%.2f", inv.totalUsd),
                        String.format(Locale.US, "%.2f", inv.totalBs),
                        csvEscape("${inv.rateType} (${String.format(Locale.US, "%.2f", inv.rateValue)})"),
                        csvEscape(statusText)
                    ).joinToString(",")
                )
            }
            appendLine()

            // === SECCIÓN 3: QUIÉNES DEBEN (FIADOS) ===
            appendLine("=== QUIÉNES DEBEN (FIADOS) ===")
            appendLine(
                listOf(
                    "Clientes con deuda activa",
                    openFiados.size.toString(),
                    "Saldo pendiente total (USD)",
                    String.format(Locale.US, "%.2f", totalFiadoPendingUsd),
                    "Saldo pendiente total (Bs BCV)",
                    String.format(Locale.US, "%.2f", totalFiadoPendingBs)
                ).joinToString(",")
            )
            appendLine("Cliente,Teléfono,C.I.,Comprobante(s),Detalle de productos fiados,Deuda inicial (USD),Abonos realizados (USD),Reembolsos (USD),Saldo pendiente (USD),Saldo pendiente (Bs BCV)")
            openFiados.forEach { fiado ->
                val acc = fiado.account
                val charges = fiado.charges.sortedBy { it.timestamp }
                val productsText = if (charges.isNotEmpty()) {
                    charges.flatMap { charge ->
                        val dateTxt = dfDate.format(Date(charge.timestamp))
                        FiadoChargeItem.listFromJson(charge.itemsJson).map { item ->
                            val c = item.colorName?.takeIf { it.isNotBlank() && it != "Servicio" }?.let { " [$it]" } ?: ""
                            "${com.example.utils.Formatters.invoiceItemQtyLabel(item.productName, item.quantity)} ${item.productName}$c $${String.format(Locale.US, "%.2f", item.lineTotalUsd)} ($dateTxt)"
                        }
                    }.joinToString(" | ")
                } else {
                    "Compra(s) ${acc.invoiceNumber}"
                }
                val balanceBs = acc.balanceUsd * bcvRate
                appendLine(
                    listOf(
                        csvEscape(acc.customerName),
                        csvEscape(acc.customerPhone),
                        csvEscape(acc.customerCedula),
                        csvEscape(acc.invoiceNumber),
                        csvEscape(productsText),
                        String.format(Locale.US, "%.2f", acc.initialDebtUsd),
                        String.format(Locale.US, "%.2f", fiado.totalAbonosUsd),
                        String.format(Locale.US, "%.2f", fiado.totalRefundsUsd),
                        String.format(Locale.US, "%.2f", acc.balanceUsd),
                        String.format(Locale.US, "%.2f", balanceBs)
                    ).joinToString(",")
                )
            }
        }
    }

    suspend fun importInventoryCsv(csvText: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val lines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size <= 1) return@withContext Result.failure(Exception("El CSV está vacío o sin filas de productos."))
            var imported = 0
            db.withTransaction {
                for (i in 1 until lines.size) {
                    val cols = parseCsvLine(lines[i])
                    if (cols.size < 6) continue
                    val name = cols[0].trim()
                    if (name.isEmpty()) continue
                    val sku = cols.getOrNull(1)?.trim().orEmpty()
                    val barcode = cols.getOrNull(2)?.trim().orEmpty()
                    val category = cols.getOrNull(3)?.trim().orEmpty().ifEmpty { ProductCategories.ALL.first() }
                    val cost = cols.getOrNull(4)?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
                    val price = cols.getOrNull(5)?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
                    val minStock = cols.getOrNull(6)?.toIntOrNull() ?: 2
                    val variantsCol = if (cols.size >= 9 && cols[7].toIntOrNull() != null) {
                        cols.getOrNull(8).orEmpty()
                    } else {
                        cols.getOrNull(7).orEmpty()
                    }
                    val notes = if (cols.size >= 10) cols[9] else cols.getOrNull(8).orEmpty()

                    val isSingle = variantsCol.isBlank() || variantsCol.startsWith("UNICO", ignoreCase = true)
                    val singleQty = if (isSingle) {
                        variantsCol.substringAfter(":", "0").trim().toIntOrNull() ?: 0
                    } else 0

                    val pId = productDao.insertProduct(
                        ProductEntity(
                            name = name,
                            sku = sku,
                            barcode = barcode,
                            category = category,
                            costUsd = cost,
                            priceUsd = price,
                            minStock = minStock,
                            notes = notes,
                            isSingleStock = isSingle,
                            singleStockQty = singleQty
                        )
                    )
                    if (!isSingle) {
                        val variants = variantsCol.split("|").mapNotNull { token ->
                            val parts = token.split(":")
                            if (parts.isEmpty() || parts[0].isBlank()) return@mapNotNull null
                            val cName = parts[0].trim()
                            val cHex = parts.getOrNull(1)?.trim()?.takeIf { it.startsWith("#") } ?: "#6B6B70"
                            val cQty = parts.getOrNull(2)?.trim()?.toIntOrNull() ?: parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
                            ColorVariantEntity(productId = pId, colorName = cName, colorHex = cHex, quantity = cQty)
                        }
                        if (variants.isNotEmpty()) productDao.insertVariants(variants)
                    }
                    imported++
                }
            }
            Result.success(imported)
        } catch (e: Exception) {
            Result.failure(Exception("Error al leer CSV: ${e.message}"))
        }
    }

    private fun csvEscape(value: String): String {
        val v = value.replace("\"", "\"\"")
        return if (v.contains(",") || v.contains("\"") || v.contains("\n")) "\"$v\"" else v
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    private fun formatQtyPlain(qty: Double): String {
        return if (qty % 1.0 == 0.0) qty.toInt().toString() else String.format(Locale.US, "%.2f", qty)
    }
}
