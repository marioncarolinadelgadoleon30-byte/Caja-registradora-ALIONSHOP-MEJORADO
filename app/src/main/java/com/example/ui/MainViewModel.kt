package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppRepository
import com.example.data.AppTab
import com.example.data.CartItem
import com.example.data.CashExpenseEntity
import com.example.data.CashShiftEntity
import com.example.data.ColorVariantEntity
import com.example.data.CustomerEntity
import com.example.data.DeliveryZone
import com.example.data.DivisaDiscountApplyMode
import com.example.data.DivisaDiscountMethods
import com.example.data.ExpenseCategories
import com.example.data.ExpensePaymentMethods
import com.example.data.FiadoAccountEntity
import com.example.data.FiadoWithPayments
import com.example.data.ImportDuplicateMode
import com.example.data.InvoiceReceiptHelper
import com.example.data.InvoiceWithItems
import com.example.data.MonthlyDashboard
import com.example.data.ParsedImportRow
import com.example.data.PaymentEntry
import com.example.data.PaymentMethod
import com.example.data.P2PExchangeEntity
import com.example.data.ProductEntity
import com.example.data.ProductWithVariants
import com.example.data.ProfitMarginEvaluator
import com.example.data.ProfitMarginLevel
import com.example.data.QuoteEntity
import com.example.data.QuoteStatus
import com.example.data.RateService
import com.example.data.RateType
import com.example.data.RefundWithItems
import com.example.data.SetSaleOption
import com.example.data.SetStockCalculator
import com.example.data.SettingsRepository
import com.example.data.ShiftSummary
import com.example.data.StoreSettings
import com.example.data.TopSeller
import com.example.data.UsdtAccountingHelper
import com.example.data.WholesaleCalculator
import com.example.data.WholesaleEvaluation
import com.example.data.WholesaleRateType
import org.json.JSONArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.UUID

data class CartUiState(
    val items: List<CartItem> = emptyList(),
    val rateType: RateType = RateType.BCV,
    val customerName: String = "",
    val customerCedula: String = "",
    val customerPhone: String = "",
    val notes: String = ""
) {
    val subtotalUsd: Double get() = items.sumOf { it.netUsd }
    val totalUsd: Double get() = subtotalUsd.coerceAtLeast(0.0)
    val divisaSavingsTotalUsd: Double get() = items.sumOf { it.divisaSavingsUsd }
    val itemCount: Int get() = items.sumOf { kotlin.math.ceil(it.quantity).toInt() }
    val totalUnitsDecimal: Double get() = items.sumOf { it.quantity }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val settingsRepo = SettingsRepository(application)
    private val repository = AppRepository(db, settingsRepo)
    private val rateService = RateService()

    private var activeQuoteIdBeingConverted: Long? = null

    private val _selectedTab = MutableStateFlow(AppTab.VENTAS)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _isNewSaleOpen = MutableStateFlow(false)
    val isNewSaleOpen: StateFlow<Boolean> = _isNewSaleOpen.asStateFlow()

    private val _isOnline = MutableStateFlow(checkNetworkConnected(application))
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isSyncingRates = MutableStateFlow(false)
    val isSyncingRates: StateFlow<Boolean> = _isSyncingRates.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _activeInvoicePreview = MutableStateFlow<InvoiceWithItems?>(null)
    val activeInvoicePreview: StateFlow<InvoiceWithItems?> = _activeInvoicePreview.asStateFlow()

    private val _cart = MutableStateFlow(CartUiState())
    val cart: StateFlow<CartUiState> = _cart.asStateFlow()

    val settings: StateFlow<StoreSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StoreSettings())

    val products: StateFlow<List<ProductWithVariants>> = repository.productsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<InvoiceWithItems>> = repository.invoicesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fiadoAccounts: StateFlow<List<FiadoWithPayments>> = repository.fiadoAccountsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quotes: StateFlow<List<QuoteEntity>> = repository.quotesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repository.customersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shifts: StateFlow<List<CashShiftEntity>> = repository.shiftsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeShift: StateFlow<CashShiftEntity?> = repository.activeShiftFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val expenses: StateFlow<List<CashExpenseEntity>> = repository.expensesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val p2pExchanges: StateFlow<List<P2PExchangeEntity>> = repository.p2pExchangesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val refunds: StateFlow<List<RefundWithItems>> = repository.refundsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shiftSummary: StateFlow<ShiftSummary> = combine(
        activeShift,
        invoices,
        expenses,
        combine(refunds, p2pExchanges, settings) { refs, p2ps, st -> Triple(refs, p2ps, st) }
    ) { shift, allInvoices, allExpenses, (allRefunds, allP2p, st) ->
        computeShiftSummary(shift, allInvoices, allExpenses, allRefunds, allP2p, st)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ShiftSummary(null))

    val monthlyDashboard: StateFlow<MonthlyDashboard> = combine(
        invoices,
        fiadoAccounts,
        expenses,
        combine(refunds, p2pExchanges, settings) { refs, p2ps, st -> Triple(refs, p2ps, st) }
    ) { allInvoices, allFiados, allExpenses, (allRefunds, allP2p, st) ->
        computeMonthlyDashboard(allInvoices, allFiados, allExpenses, allRefunds, allP2p, st)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonthlyDashboard())

    val lowStockCount: StateFlow<Int> = products.combine(settings) { list, _ ->
        list.count { it.isLowStock }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        viewModelScope.launch {
            repository.ensureDemoDataSeeded()
            repository.upgradeExistingDemoSalesIfNeeded()
            repository.consolidateLegacyFiadoAccounts()
            val st = settingsRepo.getSettingsOnce()
            _cart.update { it.copy(rateType = st.defaultRateType) }
        }
        registerNetworkMonitor(application)
    }

    private fun registerNetworkMonitor(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isOnline.value = true
                }

                override fun onLost(network: Network) {
                    _isOnline.value = checkNetworkConnected(context)
                }
            })
        }
    }

    private fun checkNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun openNewSale() {
        _isNewSaleOpen.value = true
    }

    fun closeNewSale() {
        _isNewSaleOpen.value = false
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun consumeMessage() {
        _snackbarMessage.value = null
    }

    fun openInvoicePreview(invoice: InvoiceWithItems) {
        _activeInvoicePreview.value = invoice
    }

    fun closeInvoicePreview() {
        _activeInvoicePreview.value = null
    }

    // --- EXCHANGE RATES ---
    fun syncLiveRates() {
        if (_isSyncingRates.value) return
        viewModelScope.launch {
            _isSyncingRates.value = true
            val result = rateService.fetchLiveRates()
            val current = settingsRepo.getSettingsOnce()
            if (result.bcvRate != null || result.binanceRate != null) {
                val newBcv = result.bcvRate ?: current.bcvRate
                val newBinance = result.binanceRate ?: current.binanceRate
                val newBcvSrc = result.bcvSource ?: current.bcvSource
                val newBinanceSrc = result.binanceSource ?: current.binanceSource
                settingsRepo.updateRates(
                    bcvRate = newBcv,
                    binanceRate = newBinance,
                    defaultRateType = current.defaultRateType,
                    syncedAtMillis = System.currentTimeMillis(),
                    bcvSource = newBcvSrc,
                    binanceSource = newBinanceSrc
                )
                showMessage("Tasas actualizadas: BCV ${com.example.utils.Formatters.rate(newBcv)} ($newBcvSrc) · USDT ${com.example.utils.Formatters.rate(newBinance)} ($newBinanceSrc)")
            } else {
                showMessage(result.errorMessage ?: "No se pudieron actualizar las tasas.")
            }
            _isSyncingRates.value = false
        }
    }

    fun saveManualRates(bcv: Double, binance: Double, defaultType: RateType) {
        viewModelScope.launch {
            settingsRepo.updateRates(
                bcvRate = bcv.coerceAtLeast(0.01),
                binanceRate = binance.coerceAtLeast(0.01),
                defaultRateType = defaultType,
                syncedAtMillis = System.currentTimeMillis(),
                bcvSource = "Manual",
                binanceSource = "Manual"
            )
            _cart.update { it.copy(rateType = defaultType) }
            showMessage("Tasas guardadas correctamente")
        }
    }

    fun setCartRateType(type: RateType) {
        _cart.update { it.copy(rateType = type) }
    }

    // --- ONE-TAP CART ACTIONS ---
    fun addVariantToCartOneTap(product: ProductWithVariants, variant: ColorVariantEntity) {
        if (variant.quantity <= 0) {
            showMessage("Sin stock en color ${variant.colorName}")
            return
        }
        val key = "p_${product.product.id}_v_${variant.id}"
        _cart.update { state ->
            val existing = state.items.find { it.key == key }
            if (existing != null) {
                if (existing.quantity + 1.0 > variant.quantity) {
                    showMessage("Stock máximo alcanzado (${variant.quantity}) para ${variant.colorName}")
                    state
                } else {
                    state.copy(
                        items = state.items.map {
                            if (it.key == key) it.copy(quantity = it.quantity + 1.0) else it
                        }
                    )
                }
            } else {
                state.copy(
                    items = state.items + CartItem(
                        key = key,
                        productId = product.product.id,
                        productName = product.product.name,
                        variantId = variant.id,
                        colorName = variant.colorName,
                        colorHex = variant.colorHex,
                        unitPriceUsd = product.product.priceUsd,
                        unitDivisaPriceUsd = product.effectiveDivisaPriceUsd,
                        unitCostUsd = product.product.costUsd,
                        quantity = 1.0,
                        maxStock = variant.quantity.toDouble(),
                        drawableResName = product.product.drawableResName,
                        imageBase64 = product.product.imageBase64
                    )
                )
            }
        }
    }

    fun addSingleProductToCartOneTap(product: ProductWithVariants) {
        val stock = product.product.singleStockQty
        if (stock <= 0) {
            showMessage("Sin stock disponible para ${product.product.name}")
            return
        }
        val key = "p_${product.product.id}_single"
        _cart.update { state ->
            val existing = state.items.find { it.key == key }
            if (existing != null) {
                if (existing.quantity + 1.0 > stock) {
                    showMessage("Stock máximo alcanzado ($stock) para ${product.product.name}")
                    state
                } else {
                    state.copy(
                        items = state.items.map {
                            if (it.key == key) it.copy(quantity = it.quantity + 1.0) else it
                        }
                    )
                }
            } else {
                state.copy(
                    items = state.items + CartItem(
                        key = key,
                        productId = product.product.id,
                        productName = product.product.name,
                        variantId = null,
                        colorName = null,
                        colorHex = null,
                        unitPriceUsd = product.product.priceUsd,
                        unitDivisaPriceUsd = product.effectiveDivisaPriceUsd,
                        unitCostUsd = product.product.costUsd,
                        quantity = 1.0,
                        maxStock = stock.toDouble(),
                        drawableResName = product.product.drawableResName,
                        imageBase64 = product.product.imageBase64
                    )
                )
            }
        }
    }

    fun addProductToCartTotal(product: ProductWithVariants) {
        val stock = product.totalStock
        if (stock <= 0) {
            showMessage("Sin stock disponible para ${product.product.name}")
            return
        }
        val key = "p_${product.product.id}"
        _cart.update { state ->
            val existing = state.items.find { it.key == key }
            if (existing != null) {
                if (existing.quantity + 1.0 > stock) {
                    showMessage("Stock máximo alcanzado ($stock) para ${product.product.name}")
                    state
                } else {
                    state.copy(
                        items = state.items.map {
                            if (it.key == key) it.copy(quantity = it.quantity + 1.0, maxStock = stock.toDouble()) else it
                        }
                    )
                }
            } else {
                state.copy(
                    items = state.items + CartItem(
                        key = key,
                        productId = product.product.id,
                        productName = product.product.name,
                        variantId = null,
                        colorName = null,
                        colorHex = null,
                        unitPriceUsd = product.product.priceUsd,
                        unitDivisaPriceUsd = product.effectiveDivisaPriceUsd,
                        unitCostUsd = product.product.costUsd,
                        quantity = 1.0,
                        maxStock = stock.toDouble(),
                        drawableResName = product.product.drawableResName,
                        imageBase64 = product.product.imageBase64,
                        colorAllocations = emptyMap(),
                        sku = product.product.sku,
                        wholesaleMinQty = product.product.wholesaleMinQty,
                        wholesalePriceUsd = product.product.wholesalePriceUsd,
                        wholesaleDiscountPct = product.product.wholesaleDiscountPct,
                        wholesaleRateType = product.wholesaleRateTypeEnum
                    )
                )
            }
        }
    }

    fun addSetOptionToCart(
        product: ProductWithVariants,
        option: SetSaleOption,
        variant: ColorVariantEntity? = null
    ) {
        val p = product.product
        val currentItems = _cart.value.items
        val remaining = SetStockCalculator.remainingAfterCart(product, currentItems)
        if (!remaining.canSell(option)) {
            val msg = when (option) {
                SetSaleOption.FULL_SET -> "No hay sets completos disponibles (stock restante: ${com.example.utils.Formatters.qty(remaining.totalSetsDecimal)})"
                SetSaleOption.DAMA_ONLY -> "No queda reloj de Dama disponible"
                SetSaleOption.CABALLERO_ONLY -> "No queda reloj de Caballero disponible"
            }
            showMessage(msg)
            return
        }
        if (variant != null) {
            val usedInVariant = currentItems
                .filter { !it.isManualService && it.productId == p.id && it.variantId == variant.id }
                .sumOf { it.quantity }
            if (usedInVariant + option.stockDelta > variant.quantity + 0.001) {
                showMessage("Sin suficiente stock en color ${variant.colorName}")
                return
            }
        }
        val key = "p_${p.id}_${option.name.lowercase()}_v_${variant?.id ?: 0L}"
        val isIndividual = option != SetSaleOption.FULL_SET
        val chargedUsd = when (option) {
            SetSaleOption.FULL_SET -> p.priceUsd
            SetSaleOption.DAMA_ONLY -> product.effectiveDamaPriceUsd
            SetSaleOption.CABALLERO_ONLY -> product.effectiveCaballeroPriceUsd
        }
        val chargedDivisaUsd = when (option) {
            SetSaleOption.FULL_SET -> product.effectiveDivisaPriceUsd
            SetSaleOption.DAMA_ONLY -> product.effectiveDamaDivisaPriceUsd
            SetSaleOption.CABALLERO_ONLY -> product.effectiveCaballeroDivisaPriceUsd
        }
        // Store 2x individual price as unitPriceUsd so unitPriceUsd * 0.5 == chargedUsd
        // across totals, profit calculations, reports, and invoice line sums.
        val effectiveUnitPriceUsd = if (isIndividual) chargedUsd * 2.0 else chargedUsd
        val effectiveUnitDivisaUsd = if (isIndividual) chargedDivisaUsd * 2.0 else chargedDivisaUsd
        val lineName = if (isIndividual) "${p.name} - ${option.shortLabel}" else p.name
        val step = option.stockDelta

        _cart.update { state ->
            val existing = state.items.find { it.key == key }
            if (existing != null) {
                state.copy(
                    items = state.items.map {
                        if (it.key == key) {
                            it.copy(
                                quantity = kotlin.math.round((it.quantity + step) * 100.0) / 100.0,
                                maxStock = product.totalStockDecimal
                            )
                        } else it
                    }
                )
            } else {
                state.copy(
                    items = state.items + CartItem(
                        key = key,
                        productId = p.id,
                        productName = lineName,
                        variantId = variant?.id,
                        colorName = variant?.colorName,
                        colorHex = variant?.colorHex,
                        unitPriceUsd = effectiveUnitPriceUsd,
                        unitDivisaPriceUsd = effectiveUnitDivisaUsd,
                        unitCostUsd = p.costUsd,
                        quantity = step,
                        maxStock = product.totalStockDecimal,
                        drawableResName = p.drawableResName,
                        imageBase64 = p.imageBase64,
                        sku = p.sku,
                        wholesaleMinQty = if (isIndividual) 0 else p.wholesaleMinQty,
                        wholesalePriceUsd = if (isIndividual) 0.0 else p.wholesalePriceUsd,
                        wholesaleDiscountPct = if (isIndividual) 0.0 else p.wholesaleDiscountPct,
                        wholesaleRateType = if (isIndividual) WholesaleRateType.BCV else product.wholesaleRateTypeEnum,
                        setSaleOption = option,
                        chargedUnitUsd = chargedUsd
                    )
                )
            }
        }
        val colorSuffix = variant?.colorName?.let { " ($it)" } ?: ""
        showMessage("+${option.shortLabel}$colorSuffix agregado")
    }

    fun decrementProductFromCart(productId: Long) {
        val key = "p_$productId"
        _cart.update { state ->
            val target = state.items.find { it.key == key }
                ?: state.items.lastOrNull { it.productId == productId && !it.isManualService }
                ?: return@update state
            val step = if (target.setSaleOption == SetSaleOption.DAMA_ONLY || target.setSaleOption == SetSaleOption.CABALLERO_ONLY) 0.5 else 1.0
            val next = kotlin.math.round((target.quantity - step) * 100.0) / 100.0
            if (next <= 0.001) {
                state.copy(items = state.items.filterNot { it.key == target.key })
            } else {
                val trimmed = trimColorAllocations(target.colorAllocations, next.toInt())
                state.copy(
                    items = state.items.map {
                        if (it.key == target.key) it.copy(quantity = next, colorAllocations = trimmed) else it
                    }
                )
            }
        }
    }

    fun incrementCartItemColor(itemKey: String, variant: ColorVariantEntity) {
        _cart.update { state ->
            val target = state.items.find { it.key == itemKey } ?: return@update state
            val maxAllowedForProduct = target.quantity.toInt()
            if (target.allocatedColorTotal >= maxAllowedForProduct) {
                return@update state
            }
            val currentForColor = target.colorAllocations[variant.id] ?: 0
            if (currentForColor >= variant.quantity) {
                showMessage("Sin más stock en ese color (${variant.quantity} disp.)")
                return@update state
            }
            val nextMap = target.colorAllocations.toMutableMap().apply {
                put(variant.id, currentForColor + 1)
            }
            state.copy(
                items = state.items.map {
                    if (it.key == itemKey) it.copy(colorAllocations = nextMap) else it
                }
            )
        }
    }

    fun clearCartItemColors(itemKey: String) {
        _cart.update { state ->
            state.copy(
                items = state.items.map {
                    if (it.key == itemKey) it.copy(colorAllocations = emptyMap()) else it
                }
            )
        }
    }

    private fun trimColorAllocations(allocations: Map<Long, Int>, maxTotal: Int): Map<Long, Int> {
        var currentSum = allocations.values.sum()
        if (currentSum <= maxTotal) return allocations
        val mutable = allocations.toMutableMap()
        val keys = mutable.keys.toList().reversed()
        for (k in keys) {
            if (currentSum <= maxTotal) break
            val v = mutable[k] ?: continue
            val remove = minOf(v, currentSum - maxTotal)
            val left = v - remove
            if (left <= 0) mutable.remove(k) else mutable[k] = left
            currentSum -= remove
        }
        return mutable
    }

    fun addManualServiceToCart(name: String, priceUsd: Double, qty: Double) {
        val cleanName = name.trim().ifEmpty { "Servicio / Grabado Láser" }
        val key = "srv_${UUID.randomUUID()}"
        _cart.update { state ->
            state.copy(
                items = state.items + CartItem(
                    key = key,
                    productId = null,
                    productName = cleanName,
                    variantId = null,
                    colorName = "Servicio",
                    colorHex = "#B68D5C",
                    unitPriceUsd = priceUsd.coerceAtLeast(0.0),
                    unitCostUsd = 0.0,
                    quantity = qty.coerceAtLeast(0.01),
                    isManualService = true
                )
            )
        }
        showMessage("+1 $cleanName agregado al ticket")
    }

    fun updateCartItemQty(key: String, newQty: Double) {
        _cart.update { state ->
            if (newQty <= 0.001) {
                state.copy(items = state.items.filterNot { it.key == key })
            } else {
                val target = state.items.find { it.key == key } ?: return@update state
                val liveProduct = if (!target.isManualService && target.productId != null) {
                    products.value.firstOrNull { it.product.id == target.productId }
                } else null
                val clamped = when {
                    target.isManualService -> newQty
                    liveProduct != null && liveProduct.product.allowIndividualSale -> {
                        val opt = target.setSaleOption ?: SetSaleOption.FULL_SET
                        val step = opt.stockDelta
                        val snapped = (kotlin.math.round(newQty / step) * step).coerceAtLeast(step)
                        val otherItems = state.items.filterNot { it.key == key }
                        val rem = SetStockCalculator.remainingAfterCart(liveProduct, otherItems)
                        val maxForOption = when (opt) {
                            SetSaleOption.FULL_SET -> rem.availableFullSets.toDouble()
                            SetSaleOption.DAMA_ONLY -> rem.availableDama * 0.5
                            SetSaleOption.CABALLERO_ONLY -> rem.availableCaballero * 0.5
                        }
                        if (snapped > maxForOption + 0.001) {
                            showMessage("Stock máximo disponible alcanzado para ${target.productName}")
                            maxForOption.coerceAtLeast(step)
                        } else snapped
                    }
                    else -> newQty.coerceAtMost(target.maxStock)
                }
                if (clamped <= 0.001) {
                    state.copy(items = state.items.filterNot { it.key == key })
                } else {
                    state.copy(
                        items = state.items.map { item ->
                            if (item.key == key) {
                                val trimmed = if (item.isManualService) item.colorAllocations else trimColorAllocations(item.colorAllocations, clamped.toInt())
                                item.copy(quantity = clamped, colorAllocations = trimmed)
                            } else item
                        }
                    )
                }
            }
        }
    }

    fun updateCartItemDiscount(key: String, discountValue: Double, isPercent: Boolean) {
        _cart.update { state ->
            state.copy(
                items = state.items.map { item ->
                    if (item.key == key) {
                        item.copy(discountValue = discountValue.coerceAtLeast(0.0), discountIsPercent = isPercent)
                    } else item
                }
            )
        }
    }

    fun removeCartItem(key: String) {
        _cart.update { state ->
            state.copy(items = state.items.filterNot { it.key == key })
        }
    }

    fun updateCartCustomer(name: String, cedula: String, phone: String, notes: String) {
        _cart.update { it.copy(customerName = name, customerCedula = cedula, customerPhone = phone, notes = notes) }
    }

    fun applyWholesaleDiscount(): WholesaleEvaluation {
        val current = _cart.value
        val eval = WholesaleCalculator.evaluateCart(current.items)
        val eligibleKeys = eval.eligibleItems.map { it.cartKey }.toSet()
        _cart.update { state ->
            state.copy(
                items = state.items.map { item ->
                    item.copy(wholesaleApplied = eligibleKeys.contains(item.key))
                }
            )
        }
        if (eval.hasEligible) {
            showMessage("Mayorista aplicado a ${eval.eligibleItems.size} SKU (-${com.example.utils.Formatters.usd(eval.totalSavingsUsd)})")
        } else {
            showMessage("Ningún SKU alcanza su mínimo individual")
        }
        return eval
    }

    fun clearWholesaleDiscount() {
        _cart.update { state ->
            state.copy(items = state.items.map { it.copy(wholesaleApplied = false) })
        }
    }

    fun saveCustomer(name: String, cedula: String, phone: String, isWholesale: Boolean) {
        viewModelScope.launch {
            val saved = repository.saveCustomer(name, cedula, phone, isWholesale)
            showMessage("Cliente \"${saved.name}\" guardado")
        }
    }

    fun toggleCustomerWholesale(customer: CustomerEntity, isWholesale: Boolean) {
        viewModelScope.launch {
            repository.toggleCustomerWholesale(customer, isWholesale)
            showMessage(if (isWholesale) "${customer.name} marcado como Mayorista" else "${customer.name} ahora es Detal")
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.deleteCustomer(customer)
            showMessage("Cliente eliminado")
        }
    }

    fun saveDeliveryZones(zones: List<DeliveryZone>) {
        viewModelScope.launch {
            repository.saveDeliveryZones(zones)
            showMessage("Zonas de delivery actualizadas")
        }
    }

    fun saveDeliveryConfig(
        freeDeliveryEnabled: Boolean,
        freeDeliveryMinUsd: Double,
        standardDeliveryCostUsd: Double
    ) {
        viewModelScope.launch {
            settingsRepo.updateDeliveryConfig(freeDeliveryEnabled, freeDeliveryMinUsd, standardDeliveryCostUsd)
            showMessage(
                if (freeDeliveryEnabled) "Delivery gratis activo desde $${if (freeDeliveryMinUsd % 1.0 == 0.0) freeDeliveryMinUsd.toInt() else freeDeliveryMinUsd}"
                else "Configuración de delivery guardada"
            )
        }
    }

    fun saveDivisaDiscountConfig(
        enabled: Boolean,
        value: Double,
        isPercent: Boolean,
        applyMode: DivisaDiscountApplyMode,
        methods: DivisaDiscountMethods
    ) {
        viewModelScope.launch {
            settingsRepo.updateDivisaDiscountConfig(enabled, value, isPercent, applyMode, methods)
            showMessage(
                if (enabled) "Descuento en divisa guardado"
                else "Descuento en divisa desactivado"
            )
        }
    }

    fun clearCart() {
        val defaultRate = settings.value.defaultRateType
        _cart.value = CartUiState(rateType = defaultRate)
    }

    fun handleBarcodeScanned(code: String): ProductWithVariants? {
        val clean = code.trim()
        val match = products.value.firstOrNull {
            it.product.barcode.equals(clean, ignoreCase = true) ||
                it.product.sku.equals(clean, ignoreCase = true)
        }
        if (match != null) {
            if (match.product.allowIndividualSale) {
                val rem = SetStockCalculator.remainingAfterCart(match, _cart.value.items)
                val autoOpt = SetSaleOption.entries.firstOrNull { rem.canSell(it) }
                if (autoOpt != null) {
                    showMessage("Escaneado: ${match.product.name} (elige opción)")
                } else {
                    showMessage("Sin stock disponible para ${match.product.name}")
                }
            } else {
                addProductToCartTotal(match)
                showMessage("Escaneado: +1 ${match.product.name}")
            }
        } else {
            showMessage("No se encontró producto con código $clean")
        }
        return match
    }

    fun checkoutSale(
        payments: List<PaymentEntry>,
        changeUsd: Double,
        changeBs: Double,
        customerName: String,
        customerCedula: String,
        customerPhone: String,
        notes: String,
        isWholesaleCustomer: Boolean = false,
        applyDivisaDiscount: Boolean = false,
        includeDelivery: Boolean = false
    ) {
        val currentCart = _cart.value
        if (currentCart.items.isEmpty()) return
        val rateValue = settings.value.rateFor(currentCart.rateType)
        val st = settings.value
        val hasWholesaleApplied = currentCart.items.any { it.wholesaleApplied && it.isWholesaleEligible }
        val isSingleDivisaPayment = payments.size == 1 && st.matchesDivisaPaymentMethod(payments.first().method)
        val autoDivisaDiscountUsd = if (
            st.divisaDiscountEnabled &&
            applyDivisaDiscount &&
            isSingleDivisaPayment &&
            !hasWholesaleApplied
        ) {
            st.computeDivisaDiscountUsd(currentCart.subtotalUsd, currentCart.divisaSavingsTotalUsd)
        } else 0.0
        val totalDiscountUsd = InvoiceReceiptHelper.round2(autoDivisaDiscountUsd.coerceAtMost(currentCart.subtotalUsd))
        val deliveryEval = st.evaluateDelivery(includeDelivery, currentCart.subtotalUsd)
        val itemsForSale = if (deliveryEval.included) {
            currentCart.items + CartItem(
                key = "delivery_line_item",
                productId = null,
                productName = deliveryEval.label,
                colorName = InvoiceReceiptHelper.DELIVERY_MARKER,
                unitPriceUsd = deliveryEval.costUsd,
                unitCostUsd = 0.0,
                quantity = 1.0,
                isManualService = true
            )
        } else {
            currentCart.items
        }
        viewModelScope.launch {
            val invoice = repository.completeSale(
                cartItems = itemsForSale,
                customerName = customerName,
                customerCedula = customerCedula,
                customerPhone = customerPhone,
                rateType = currentCart.rateType,
                rateValue = rateValue,
                globalDiscountUsd = totalDiscountUsd,
                payments = payments,
                changeUsd = changeUsd,
                changeBs = changeBs,
                notes = if (autoDivisaDiscountUsd > 0.009) {
                    (notes.trim() + " [Descuento pago en divisa: -${com.example.utils.Formatters.usd(autoDivisaDiscountUsd)}]").trim()
                } else notes,
                isWholesaleCustomer = isWholesaleCustomer,
                bcvRateUsed = settings.value.bcvRate,
                binanceRateUsed = settings.value.binanceRate
            )
            val convertedId = activeQuoteIdBeingConverted
            if (convertedId != null) {
                repository.markQuoteConverted(convertedId)
                activeQuoteIdBeingConverted = null
            }
            clearCart()
            _isNewSaleOpen.value = false
            _activeInvoicePreview.value = invoice
            showMessage("Venta ${invoice.invoice.invoiceNumber} registrada")
        }
    }

    // --- QUOTES / COTIZACIONES DELIVERY (Sin descontar stock) ---
    fun createQuoteFromCart(
        customerName: String,
        customerCedula: String,
        customerPhone: String,
        notes: String,
        isDelivery: Boolean,
        deliveryAddress: String,
        deliveryCostUsd: Double,
        deliveryNote: String,
        validityText: String,
        applyWholesale: Boolean,
        onCreated: (QuoteEntity) -> Unit
    ) {
        val currentCart = _cart.value
        if (currentCart.items.isEmpty()) {
            showMessage("Agrega al menos un producto o servicio para cotizar")
            return
        }
        val eval = WholesaleCalculator.evaluateCart(currentCart.items)
        val eligibleKeys = if (applyWholesale) eval.eligibleItems.map { it.cartKey }.toSet() else emptySet()
        val preparedItems = currentCart.items.map { it.copy(wholesaleApplied = eligibleKeys.contains(it.key)) }
        val st = settings.value
        val rateValue = st.rateFor(currentCart.rateType)
        viewModelScope.launch {
            val quote = repository.createQuote(
                cartItems = preparedItems,
                customerName = customerName,
                customerCedula = customerCedula,
                customerPhone = customerPhone,
                rateType = currentCart.rateType,
                rateValue = rateValue,
                globalDiscountUsd = 0.0,
                notes = notes,
                isDelivery = isDelivery,
                deliveryAddress = deliveryAddress,
                deliveryCostUsd = deliveryCostUsd,
                deliveryNote = deliveryNote,
                validityText = validityText,
                bcvRate = st.bcvRate,
                binanceRate = st.binanceRate
            )
            clearCart()
            _isNewSaleOpen.value = false
            showMessage("Cotización ${quote.quoteNumber} guardada (sin descontar stock)")
            onCreated(quote)
        }
    }

    fun convertQuoteToCart(quote: QuoteEntity) {
        val arr = runCatching { JSONArray(quote.itemsJson) }.getOrNull() ?: return
        val liveProducts = products.value.associateBy { it.product.id }
        val loadedItems = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val isService = o.optBoolean("isManualService", false)
            val prodId = if (o.has("productId") && !o.isNull("productId")) o.optLong("productId") else null
            val live = prodId?.let { liveProducts[it] }
            val fallbackLive = if (live == null && !isService) {
                val pName = o.optString("productName")
                products.value.firstOrNull { it.product.name.equals(pName, ignoreCase = true) }
            } else live
            val optName = o.optString("setSaleOption", "").trim()
            val setOpt = if (optName.isNotEmpty()) {
                runCatching { SetSaleOption.valueOf(optName) }.getOrNull()
            } else null
            val chargedUnit = if (o.has("chargedUnitUsd") && !o.isNull("chargedUnitUsd")) {
                o.optDouble("chargedUnitUsd").takeIf { !it.isNaN() && it > 0.0 }
            } else null
            val variantId = if (o.has("variantId") && !o.isNull("variantId")) {
                o.optLong("variantId").takeIf { it > 0L }
            } else null
            val colorName = o.optString("colorName", "").takeIf { it.isNotBlank() }
            val colorHex = o.optString("colorHex", "").takeIf { it.isNotBlank() }
            CartItem(
                key = o.optString("key", "q_${quote.id}_$i"),
                productId = if (isService) null else (fallbackLive?.product?.id ?: prodId),
                productName = o.optString("productName", "Producto"),
                variantId = if (isService) null else variantId,
                colorName = if (isService) null else colorName,
                colorHex = if (isService) null else colorHex,
                unitPriceUsd = o.optDouble("unitPriceUsd", 0.0),
                unitDivisaPriceUsd = o.optDouble("unitDivisaPriceUsd", 0.0),
                unitCostUsd = o.optDouble("unitCostUsd", 0.0),
                quantity = o.optDouble("quantity", 1.0),
                discountValue = o.optDouble("discountValue", 0.0),
                discountIsPercent = o.optBoolean("discountIsPercent", false),
                maxStock = if (isService) 9999.0 else (fallbackLive?.totalStockDecimal ?: o.optDouble("maxStock", 99.0)),
                isManualService = isService,
                drawableResName = fallbackLive?.product?.drawableResName ?: o.optString("drawableResName", ""),
                imageBase64 = fallbackLive?.product?.imageBase64 ?: "",
                sku = o.optString("sku", fallbackLive?.product?.sku ?: ""),
                wholesaleMinQty = fallbackLive?.product?.wholesaleMinQty ?: o.optInt("wholesaleMinQty", 0),
                wholesalePriceUsd = fallbackLive?.product?.wholesalePriceUsd ?: o.optDouble("wholesalePriceUsd", 0.0),
                wholesaleDiscountPct = fallbackLive?.product?.wholesaleDiscountPct ?: o.optDouble("wholesaleDiscountPct", 0.0),
                wholesaleRateType = fallbackLive?.wholesaleRateTypeEnum
                    ?: WholesaleRateType.fromName(o.optString("wholesaleRateType", WholesaleRateType.BCV.name)),
                wholesaleApplied = o.optBoolean("wholesaleApplied", false),
                setSaleOption = setOpt,
                chargedUnitUsd = chargedUnit
            )
        }.toMutableList()
        // Add delivery cost as a non-inventory service line when converting a delivery quote
        if (quote.isDelivery && quote.deliveryCostUsd > 0.009) {
            val label = if (quote.deliveryAddress.isNotBlank()) "Delivery (${quote.deliveryAddress})" else "Delivery / Envío"
            loadedItems.add(
                CartItem(
                    key = "srv_delivery_${quote.id}",
                    productId = null,
                    productName = label,
                    unitPriceUsd = quote.deliveryCostUsd,
                    unitCostUsd = 0.0,
                    quantity = 1.0,
                    isManualService = true
                )
            )
        }
        val rt = runCatching { RateType.valueOf(quote.rateType) }.getOrDefault(settings.value.defaultRateType)
        activeQuoteIdBeingConverted = quote.id
        val noteCombined = listOfNotNull(
            quote.notes.takeIf { it.isNotBlank() },
            quote.deliveryNote.takeIf { it.isNotBlank() }?.let { "Repartidor: $it" }
        ).joinToString(" · ")
        _cart.value = CartUiState(
            items = loadedItems,
            rateType = rt,
            customerName = quote.customerName,
            customerCedula = quote.customerCedula,
            customerPhone = quote.customerPhone,
            notes = noteCombined
        )
        _isNewSaleOpen.value = true
        showMessage("Cotización ${quote.quoteNumber} cargada en Nueva Venta")
    }

    fun deleteQuote(quote: QuoteEntity) {
        viewModelScope.launch {
            repository.deleteQuote(quote)
            showMessage("Cotización ${quote.quoteNumber} eliminada")
        }
    }

    // --- INVENTORY ---
    fun adjustVariantStock(variantId: Long, delta: Int) {
        viewModelScope.launch {
            repository.adjustVariantStock(variantId, delta)
        }
    }

    fun adjustSingleStock(productId: Long, delta: Int) {
        viewModelScope.launch {
            repository.adjustSingleStock(productId, delta)
        }
    }

    fun saveProduct(product: ProductEntity, variants: List<ColorVariantEntity>) {
        viewModelScope.launch {
            repository.saveProduct(product, variants, replaceVariants = true)
            showMessage("Producto \"${product.name}\" guardado")
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            showMessage("Producto eliminado")
        }
    }

    // --- FIADO ---
    fun registerFiadoPayment(
        account: FiadoAccountEntity,
        payments: List<PaymentEntry>,
        rateType: RateType,
        note: String
    ) {
        val rateValue = settings.value.rateFor(rateType)
        viewModelScope.launch {
            repository.recordFiadoPayment(account, payments, rateType, rateValue, note)
            showMessage("Abono registrado para ${account.customerName}")
        }
    }

    // --- REFUNDS / DEVOLUCIONES ---
    suspend fun getRefundedQtyByInvoiceItem(invoiceId: Long): Map<Long, Double> =
        repository.getRefundedQtyByInvoiceItem(invoiceId)

    fun processRefund(
        invoiceWithItems: InvoiceWithItems,
        selectedQuantities: Map<Long, Double>,
        refundMethod: PaymentMethod,
        rateType: RateType,
        reason: String,
        onComplete: () -> Unit = {}
    ) {
        val rateValue = settings.value.rateFor(rateType)
        val shiftId = activeShift.value?.id ?: 0L
        viewModelScope.launch {
            val res = repository.processRefund(
                invoiceWithItems = invoiceWithItems,
                selectedQuantities = selectedQuantities,
                refundMethod = refundMethod,
                rateType = rateType,
                rateValue = rateValue,
                reason = reason,
                shiftId = shiftId
            )
            res.onSuccess { rw ->
                val ref = rw.refund
                val methodLabel = refundMethod.label
                showMessage("Reembolso ${ref.refundNumber} (${com.example.utils.Formatters.usd(ref.amountUsd)}) procesado vía $methodLabel")
                // Refresh open preview if same invoice
                if (_activeInvoicePreview.value?.invoice?.id == invoiceWithItems.invoice.id) {
                    val refreshed = invoices.value.firstOrNull { it.invoice.id == invoiceWithItems.invoice.id }
                    if (refreshed != null) _activeInvoicePreview.value = refreshed
                    else _activeInvoicePreview.value = null
                }
                onComplete()
            }.onFailure { err ->
                showMessage(err.message ?: "No se pudo procesar el reembolso")
            }
        }
    }

    // --- CASH SHIFT ---
    fun openShift(openingUsd: Double, openingBs: Double, notes: String) {
        viewModelScope.launch {
            repository.openCashShift(openingUsd, openingBs, notes)
            showMessage("Turno de caja abierto")
        }
    }

    fun closeShift(shift: CashShiftEntity, actualUsd: Double, actualBs: Double, notes: String) {
        viewModelScope.launch {
            repository.closeCashShift(shift, actualUsd, actualBs, notes)
            showMessage("Caja cerrada correctamente")
        }
    }

    fun addExpense(
        description: String,
        amount: Double,
        isUsd: Boolean,
        category: String = ExpenseCategories.OTROS,
        paymentMethod: String = if (isUsd) ExpensePaymentMethods.EFECTIVO_USD else ExpensePaymentMethods.PAGO_MOVIL,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val shiftId = activeShift.value?.id ?: 0L
        val usdtRate = settings.value.binanceRate.takeIf { it > 0.0 } ?: settings.value.bcvRate
        viewModelScope.launch {
            repository.addExpense(
                shiftId = shiftId,
                description = description,
                amount = amount,
                isUsd = isUsd,
                usdtRate = usdtRate,
                category = category,
                paymentMethod = paymentMethod,
                timestamp = timestamp
            )
            showMessage("Gasto registrado en base USDT")
        }
    }

    fun deleteExpense(expense: CashExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
            showMessage("Gasto eliminado")
        }
    }

    fun recordP2PExchange(
        amountBs: Double,
        binanceRateUsed: Double,
        notes: String = ""
    ) {
        val shiftId = activeShift.value?.id ?: 0L
        val refRate = settings.value.binanceRate.takeIf { it > 0.0 } ?: binanceRateUsed
        viewModelScope.launch {
            val saved = repository.recordP2PExchange(
                shiftId = shiftId,
                amountBs = amountBs,
                binanceRateUsed = binanceRateUsed,
                referenceUsdtRate = refRate,
                notes = notes
            )
            val adjStr = if (kotlin.math.abs(saved.exchangeAdjustmentUsdt) > 0.004) {
                val sign = if (saved.exchangeAdjustmentUsdt > 0) "+" else ""
                " (Ajuste P2P: $sign${com.example.utils.Formatters.usdt(saved.exchangeAdjustmentUsdt)})"
            } else ""
            showMessage("Cambio P2P registrado: ${com.example.utils.Formatters.usdt(saved.usdtReceived)}$adjStr")
        }
    }

    // --- SETTINGS & BACKUP ---
    fun saveBusinessInfo(
        storeName: String,
        rif: String,
        address: String,
        phone: String,
        thankYouMessage: String,
        logoUri: String,
        email: String
    ) {
        viewModelScope.launch {
            settingsRepo.updateBusinessInfo(
                storeName = storeName,
                rif = rif,
                address = address,
                phone = phone,
                thankYouMessage = thankYouMessage,
                logoUri = logoUri,
                email = email
            )
            showMessage("Datos del negocio actualizados")
        }
    }

    fun saveFiadoHookMessage(fiadoHookMessage: String) {
        viewModelScope.launch {
            val s = settings.value
            val normalized = fiadoHookMessage.trim().ifBlank { StoreSettings.DEFAULT_FIADO_HOOK_MESSAGE }
            settingsRepo.updateBusinessInfo(
                storeName = s.storeName,
                rif = s.rif,
                address = s.address,
                phone = s.phone,
                thankYouMessage = s.thankYouMessage,
                logoUri = s.logoUri,
                fiadoHookMessage = normalized
            )
        }
    }

    fun saveLogoFromPicker(context: Context, uri: Uri, onSaved: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val logosDir = File(context.filesDir, "logos").apply { mkdirs() }
                val outFile = File(logosDir, "store_logo.png")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                }
                val savedPath = outFile.absolutePath
                withContext(Dispatchers.Main) {
                    onSaved(savedPath)
                    showMessage("Logo cargado correctamente")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    showMessage("No se pudo guardar el logo: ${e.message}")
                }
            }
        }
    }

    suspend fun generateBackupJson(): String = repository.exportFullBackupJson()
    suspend fun generateInventoryCsvTemplate(): String = repository.generateInventoryCsvTemplate()
    suspend fun generateInventoryCsv(): String = repository.exportInventoryCsv()
    suspend fun generateSalesCsv(): String = repository.exportSalesCsv()
    suspend fun generateCompleteReportCsv(): String = repository.exportCompleteReportCsv()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            val res = repository.importFullBackupJson(rawJson)
            showMessage(res.getOrElse { it.message ?: "Error al importar respaldo" })
        }
    }

    fun importInventoryCsv(csvText: String) {
        viewModelScope.launch {
            val res = repository.importInventoryCsv(csvText)
            if (res.isSuccess) {
                showMessage("Importados ${res.getOrDefault(0)} productos desde CSV")
            } else {
                showMessage(res.exceptionOrNull()?.message ?: "Error al importar CSV")
            }
        }
    }

    fun clearAllDemoData() {
        viewModelScope.launch {
            repository.clearAllDemoData()
            clearCart()
            showMessage("Datos de prueba eliminados. Lista para producción.")
        }
    }

    // --- COMPUTATIONS (100% Binance USDT Internal Accounting) ---
    private fun computeShiftSummary(
        shift: CashShiftEntity?,
        allInvoices: List<InvoiceWithItems>,
        allExpenses: List<CashExpenseEntity>,
        allRefunds: List<RefundWithItems>,
        allP2p: List<P2PExchangeEntity>,
        st: StoreSettings
    ): ShiftSummary {
        if (shift == null) return ShiftSummary(null)
        val currentUsdtRate = if (st.binanceRate > 0.0) st.binanceRate else st.bcvRate.coerceAtLeast(1.0)
        val invoiceBinanceById = allInvoices.associate { it.invoice.id to UsdtAccountingHelper.usdtRateForInvoice(it.invoice, currentUsdtRate) }

        val shiftInvoices = allInvoices.filter { it.invoice.timestamp >= shift.openedAt }
        val shiftExpenses = allExpenses.filter { it.shiftId == shift.id || it.timestamp >= shift.openedAt }
        val shiftRefunds = allRefunds.filter { it.refund.shiftId == shift.id || it.refund.timestamp >= shift.openedAt }
        val shiftP2p = allP2p.filter { it.shiftId == shift.id || it.timestamp >= shift.openedAt }

        val usdMap = mutableMapOf<PaymentMethod, Double>()
        val bsMap = mutableMapOf<PaymentMethod, Double>()
        var grossCollectedBsUsdt = 0.0
        var grossSalesUsdt = 0.0
        shiftInvoices.forEach { iwi ->
            val invUsdtRate = UsdtAccountingHelper.usdtRateForInvoice(iwi.invoice, currentUsdtRate)
            grossSalesUsdt += UsdtAccountingHelper.realSaleUsdt(iwi, currentUsdtRate)
            iwi.payments.forEach { p ->
                if (p.method.isUsd) {
                    usdMap[p.method] = (usdMap[p.method] ?: 0.0) + InvoiceReceiptHelper.round2(p.amountOriginal)
                } else if (!p.method.isCredit) {
                    val bsAmt = InvoiceReceiptHelper.round2(p.amountOriginal)
                    bsMap[p.method] = (bsMap[p.method] ?: 0.0) + bsAmt
                    grossCollectedBsUsdt += InvoiceReceiptHelper.round2(bsAmt / invUsdtRate)
                }
            }
        }

        val refundUsdMap = mutableMapOf<PaymentMethod, Double>()
        val refundBsMap = mutableMapOf<PaymentMethod, Double>()
        var totalRefundsUsdt = 0.0
        var refundedBsUsdt = 0.0
        shiftRefunds.forEach { rw ->
            val m = rw.method
            val invUsdtRate = invoiceBinanceById[rw.refund.invoiceId] ?: currentUsdtRate
            val refUsdt = UsdtAccountingHelper.realRefundUsdt(rw, invUsdtRate, currentUsdtRate)
            totalRefundsUsdt += refUsdt
            if (m.isUsd) {
                refundUsdMap[m] = (refundUsdMap[m] ?: 0.0) + rw.refund.amountUsd
            } else if (!m.isCredit) {
                refundBsMap[m] = (refundBsMap[m] ?: 0.0) + rw.refund.amountBs
                refundedBsUsdt += refUsdt
            }
        }

        val changeUsdGiven = InvoiceReceiptHelper.round2(shiftInvoices.sumOf { it.invoice.changeUsd })
        val changeBsGiven = InvoiceReceiptHelper.round2(shiftInvoices.sumOf { it.invoice.changeBs })
        val changeBsUsdt = InvoiceReceiptHelper.round2(
            shiftInvoices.sumOf { iwi ->
                val r = UsdtAccountingHelper.usdtRateForInvoice(iwi.invoice, currentUsdtRate)
                if (r > 0.0) InvoiceReceiptHelper.round2(iwi.invoice.changeBs / r) else 0.0
            }
        )

        val expFromBs = InvoiceReceiptHelper.round2(shiftExpenses.filter { it.isBsExpense }.sumOf { it.effectiveOriginalAmount })
        val expFromBsUsdt = InvoiceReceiptHelper.round2(shiftExpenses.filter { it.isBsExpense }.sumOf { it.effectiveRealUsdt(currentUsdtRate) })
        val expFromDivisasUsdt = InvoiceReceiptHelper.round2(shiftExpenses.filterNot { it.isBsExpense }.sumOf { it.effectiveRealUsdt(currentUsdtRate) })
        val expTotalUsdt = InvoiceReceiptHelper.round2(expFromBsUsdt + expFromDivisasUsdt)

        val cashExpUsd = shiftExpenses
            .filter { !it.isBsExpense && it.paymentMethod == ExpensePaymentMethods.EFECTIVO_USD }
            .sumOf { it.effectiveRealUsdt(currentUsdtRate) }
        val cashExpBs = shiftExpenses
            .filter { it.isBsExpense && it.paymentMethod == ExpensePaymentMethods.EFECTIVO_BS }
            .sumOf { it.effectiveOriginalAmount }

        val cashRefundUsd = refundUsdMap[PaymentMethod.EFECTIVO_USD] ?: 0.0
        val cashRefundBs = refundBsMap[PaymentMethod.EFECTIVO_BS] ?: 0.0

        val totalRefundsBs = shiftRefunds.sumOf { it.refund.amountBs }

        val netUsdMap = usdMap.toMutableMap()
        refundUsdMap.forEach { (m, rAmt) ->
            if (!m.isCredit) {
                netUsdMap[m] = (netUsdMap[m] ?: 0.0) - rAmt
            }
        }
        val netBsMap = bsMap.toMutableMap()
        refundBsMap.forEach { (m, rAmt) ->
            if (!m.isCredit) {
                netBsMap[m] = (netBsMap[m] ?: 0.0) - rAmt
            }
        }

        val cashUsdIn = usdMap[PaymentMethod.EFECTIVO_USD] ?: 0.0
        val cashBsIn = bsMap[PaymentMethod.EFECTIVO_BS] ?: 0.0
        val nonCreditRefundsUsd = refundUsdMap.values.sum()
        val nonCreditRefundsBs = refundBsMap.values.sum()

        val collectedDivisasUsd = InvoiceReceiptHelper.round2((usdMap.values.sum() - changeUsdGiven - nonCreditRefundsUsd).coerceAtLeast(0.0))
        val collectedBs = InvoiceReceiptHelper.round2((bsMap.values.sum() - changeBsGiven - nonCreditRefundsBs).coerceAtLeast(0.0))
        val collectedBsUsdt = InvoiceReceiptHelper.round2((grossCollectedBsUsdt - changeBsUsdt - refundedBsUsdt).coerceAtLeast(0.0))

        val p2pBsTransferred = InvoiceReceiptHelper.round2(shiftP2p.sumOf { it.amountBs })
        val p2pUsdtReceived = InvoiceReceiptHelper.round2(shiftP2p.sumOf { it.usdtReceived })
        val p2pAdjUsdt = InvoiceReceiptHelper.round2(shiftP2p.sumOf { it.exchangeAdjustmentUsdt })

        val bankAvailableBs = InvoiceReceiptHelper.round2(
            (shift.openingBs + collectedBs - expFromBs - p2pBsTransferred).coerceAtLeast(0.0)
        )
        val bankAvailableUsdt = InvoiceReceiptHelper.round2(
            if (currentUsdtRate > 0.0) bankAvailableBs / currentUsdtRate else 0.0
        )
        val divisasAvailableUsdt = InvoiceReceiptHelper.round2(
            (shift.openingUsd + collectedDivisasUsd - expFromDivisasUsdt + p2pUsdtReceived).coerceAtLeast(0.0)
        )
        val totalRealCashUsdt = InvoiceReceiptHelper.round2(divisasAvailableUsdt + bankAvailableUsdt)

        val netShiftSalesUsdt = InvoiceReceiptHelper.round2((grossSalesUsdt - totalRefundsUsdt).coerceAtLeast(0.0))
        val netShiftSalesBsRef = InvoiceReceiptHelper.round2(netShiftSalesUsdt * currentUsdtRate)

        return ShiftSummary(
            shift = shift,
            usdByMethod = netUsdMap,
            bsByMethod = netBsMap,
            refundsUsdByMethod = refundUsdMap,
            refundsBsByMethod = refundBsMap,
            expensesUsd = expTotalUsdt,
            expensesBs = expFromBs,
            expensesFromBs = expFromBs,
            expensesFromBsUsdt = expFromBsUsdt,
            expensesFromDivisasUsdt = expFromDivisasUsdt,
            refundsUsd = InvoiceReceiptHelper.round2(totalRefundsUsdt),
            refundsBs = InvoiceReceiptHelper.round2(totalRefundsBs),
            refundsCount = shiftRefunds.size,
            expectedCashUsd = InvoiceReceiptHelper.round2((shift.openingUsd + cashUsdIn - changeUsdGiven - cashExpUsd - cashRefundUsd).coerceAtLeast(0.0)),
            expectedCashBs = InvoiceReceiptHelper.round2((shift.openingBs + cashBsIn - changeBsGiven - cashExpBs - cashRefundBs).coerceAtLeast(0.0)),
            shiftSalesCount = shiftInvoices.size,
            shiftTotalSalesUsd = netShiftSalesUsdt,
            shiftTotalSalesBs = netShiftSalesBsRef,
            collectedDivisasUsd = collectedDivisasUsd,
            collectedBs = collectedBs,
            collectedBsUsdt = collectedBsUsdt,
            p2pBsTransferred = p2pBsTransferred,
            p2pUsdtReceived = p2pUsdtReceived,
            p2pAdjustmentUsdt = p2pAdjUsdt,
            bankAvailableBs = bankAvailableBs,
            bankAvailableUsdt = bankAvailableUsdt,
            divisasAvailableUsdt = divisasAvailableUsdt,
            totalRealCashUsdt = totalRealCashUsdt
        )
    }

    private fun computeMonthlyDashboard(
        allInvoices: List<InvoiceWithItems>,
        allFiados: List<FiadoWithPayments>,
        allExpenses: List<CashExpenseEntity>,
        allRefunds: List<RefundWithItems>,
        allP2p: List<P2PExchangeEntity>,
        st: StoreSettings
    ): MonthlyDashboard {
        val currentUsdtRate = if (st.binanceRate > 0.0) st.binanceRate else st.bcvRate.coerceAtLeast(1.0)
        val invoiceBinanceById = allInvoices.associate { it.invoice.id to UsdtAccountingHelper.usdtRateForInvoice(it.invoice, currentUsdtRate) }

        val cal = Calendar.getInstance()
        val curMonth = cal.get(Calendar.MONTH)
        val curYear = cal.get(Calendar.YEAR)

        val monthInvoices = allInvoices.filter { iwi ->
            cal.timeInMillis = iwi.invoice.timestamp
            cal.get(Calendar.MONTH) == curMonth && cal.get(Calendar.YEAR) == curYear
        }
        val monthExpenses = allExpenses.filter { exp ->
            cal.timeInMillis = exp.timestamp
            cal.get(Calendar.MONTH) == curMonth && cal.get(Calendar.YEAR) == curYear
        }
        val monthRefunds = allRefunds.filter { rw ->
            cal.timeInMillis = rw.refund.timestamp
            cal.get(Calendar.MONTH) == curMonth && cal.get(Calendar.YEAR) == curYear
        }
        val monthP2p = allP2p.filter { ex ->
            cal.timeInMillis = ex.timestamp
            cal.get(Calendar.MONTH) == curMonth && cal.get(Calendar.YEAR) == curYear
        }

        val grossSalesUsdt = monthInvoices.sumOf { UsdtAccountingHelper.realSaleUsdt(it, currentUsdtRate) }
        val totalRefundsUsdt = monthRefunds.sumOf { rw ->
            val invRate = invoiceBinanceById[rw.refund.invoiceId] ?: currentUsdtRate
            UsdtAccountingHelper.realRefundUsdt(rw, invRate, currentUsdtRate)
        }
        val totalRefundsBs = monthRefunds.sumOf { it.refund.amountBs }

        val totalSalesUsdt = InvoiceReceiptHelper.round2((grossSalesUsdt - totalRefundsUsdt).coerceAtLeast(0.0))
        val totalSalesBsRef = InvoiceReceiptHelper.round2(totalSalesUsdt * currentUsdtRate)

        val grossCostUsdt = monthInvoices.sumOf { iwi ->
            iwi.items.sumOf { it.unitCostUsd * it.quantity }
        }
        val refundedCostUsdt = monthRefunds.sumOf { it.refund.totalCostUsd }
        val totalCostUsdt = InvoiceReceiptHelper.round2((grossCostUsdt - refundedCostUsdt).coerceAtLeast(0.0))

        val totalExpensesUsdt = InvoiceReceiptHelper.round2(
            monthExpenses.sumOf { UsdtAccountingHelper.realExpenseUsdt(it, currentUsdtRate) }
        )
        val p2pAdjustmentUsdt = InvoiceReceiptHelper.round2(monthP2p.sumOf { it.exchangeAdjustmentUsdt })
        val fiadoPending = InvoiceReceiptHelper.round2(allFiados.sumOf { it.account.balanceUsd })

        val sellerMap = mutableMapOf<Pair<String, String?>, Pair<Double, Double>>()
        monthInvoices.forEach { iwi ->
            iwi.items.forEach { item ->
                val key = item.productName to item.colorName
                val prev = sellerMap[key] ?: (0.0 to 0.0)
                val lineUsd = (item.unitPriceUsd * item.quantity - item.itemDiscountUsd).coerceAtLeast(0.0)
                sellerMap[key] = (prev.first + item.quantity) to (prev.second + lineUsd)
            }
        }
        monthRefunds.forEach { rw ->
            rw.items.forEach { rItem ->
                val key = rItem.productName to rItem.colorName
                val prev = sellerMap[key] ?: return@forEach
                sellerMap[key] = (prev.first - rItem.quantity).coerceAtLeast(0.0) to
                    (prev.second - rItem.refundAmountUsd).coerceAtLeast(0.0)
            }
        }
        val topSellers = sellerMap.entries
            .filter { it.value.first > 0.001 }
            .map { TopSeller(it.key.first, it.key.second, it.value.first, it.value.second) }
            .sortedByDescending { it.unitsSold }
            .take(5)

        val netProfitUsdt = InvoiceReceiptHelper.round2(totalSalesUsdt - totalCostUsdt - totalExpensesUsdt + p2pAdjustmentUsdt)
        val hasSales = totalSalesUsdt > 0.001
        val grossMarginPct = if (hasSales) ((totalSalesUsdt - totalCostUsdt) / totalSalesUsdt) * 100.0 else 0.0
        val netMarginPct = if (hasSales) (netProfitUsdt / totalSalesUsdt) * 100.0 else 0.0
        val grossMarginLevel = if (hasSales) ProfitMarginEvaluator.classifyPercent(grossMarginPct) else ProfitMarginLevel.NO_COST
        val netMarginLevel = if (hasSales) ProfitMarginEvaluator.classifyPercent(netMarginPct) else ProfitMarginLevel.NO_COST

        return MonthlyDashboard(
            totalSalesUsd = totalSalesUsdt,
            totalSalesBs = totalSalesBsRef,
            totalCostUsd = totalCostUsdt,
            totalExpensesUsd = totalExpensesUsdt,
            p2pAdjustmentUsd = p2pAdjustmentUsdt,
            totalRefundsUsd = InvoiceReceiptHelper.round2(totalRefundsUsdt),
            totalRefundsBs = InvoiceReceiptHelper.round2(totalRefundsBs),
            refundsCount = monthRefunds.size,
            netProfitUsd = netProfitUsdt,
            totalFiadoPendingUsd = fiadoPending,
            invoiceCount = monthInvoices.size,
            topSellers = topSellers,
            grossMarginPercent = grossMarginPct,
            netMarginPercent = netMarginPct,
            grossMarginLevel = grossMarginLevel,
            netMarginLevel = netMarginLevel
        )
    }

    // --- CUSTOM CATEGORIES ---
    fun addCategory(name: String) {
        viewModelScope.launch {
            val ok = repository.addCategory(name)
            if (ok) {
                showMessage("Categoría \"${name.trim()}\" creada")
            } else showMessage("Esa categoría ya existe o no es válida")
        }
    }

    fun renameCategory(oldName: String, newName: String) {
        viewModelScope.launch {
            val ok = repository.renameCategory(oldName, newName)
            if (ok) {
                showMessage("Categoría renombrada a \"${newName.trim()}\"")
            } else showMessage("Ya existe una categoría con ese nombre")
        }
    }

    fun deleteCategory(name: String) {
        viewModelScope.launch {
            val moved = repository.deleteCategory(name)
            if (moved > 0) {
                showMessage("Categoría eliminada · $moved producto(s) movidos a \"General\"")
            } else {
                showMessage("Categoría \"$name\" eliminada")
            }
        }
    }

    fun moveCategory(index: Int, delta: Int) {
        viewModelScope.launch {
            repository.moveCategory(index, delta)
        }
    }

    // --- MAPPED INVENTORY IMPORT (CSV / XLSX / JSON) ---
    fun importMappedProducts(rows: List<ParsedImportRow>, mode: ImportDuplicateMode) {
        viewModelScope.launch {
            val (added, updated) = repository.importMappedProducts(rows, mode)
            val msg = buildString {
                append("Importación lista:")
                if (added > 0) append(" $added agregado(s)")
                if (updated > 0) {
                    if (added > 0) append(",")
                    append(" $updated actualizado(s)")
                }
                if (added == 0 && updated == 0) append(" sin cambios")
            }
            showMessage(msg)
        }
    }
}

