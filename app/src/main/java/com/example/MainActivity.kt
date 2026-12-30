package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppTab
import com.example.data.InvoiceWithItems
import com.example.data.ProfitMarginEvaluator
import com.example.data.ProfitMarginLevel
import com.example.ui.MainViewModel
import com.example.ui.components.RateEditDialog
import com.example.ui.components.TopHeaderBar
import com.example.ui.components.marginVisualStyle
import com.example.ui.screens.FiadoScreen
import com.example.ui.screens.FinanzasScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.InvoicePreviewDialog
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.NewSaleScreen
import com.example.ui.screens.RefundDialog
import com.example.ui.screens.RefundSalePickerDialog
import com.example.ui.screens.VentasScreen
import kotlinx.coroutines.launch
import com.example.ui.theme.AlionShopTheme
import com.example.ui.theme.BorderSoft
import com.example.ui.theme.BronzeTint
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DeepGraphite
import com.example.ui.theme.StoneGray
import com.example.ui.theme.SurfaceCream
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarmTerracotta

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AlionShopTheme {
                AlionShopApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun AlionShopApp(viewModel: MainViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isNewSaleOpen by viewModel.isNewSaleOpen.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val fiadoAccounts by viewModel.fiadoAccounts.collectAsStateWithLifecycle()
    val refunds by viewModel.refunds.collectAsStateWithLifecycle()
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val shiftSummary by viewModel.shiftSummary.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val dashboard by viewModel.monthlyDashboard.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSyncingRates by viewModel.isSyncingRates.collectAsStateWithLifecycle()
    val lowStockCount by viewModel.lowStockCount.collectAsStateWithLifecycle()
    val activeInvoicePreview by viewModel.activeInvoicePreview.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showRateDialog by remember { mutableStateOf(false) }
    var refundTargetInvoice by remember { mutableStateOf<InvoiceWithItems?>(null) }
    var refundAlreadyMap by remember { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    var showRefundPicker by remember { mutableStateOf(false) }

    val openFiadoAccounts = remember(fiadoAccounts) {
        fiadoAccounts.filter { it.account.balanceUsd > 0.009 }
    }
    val pendingFiadoCount = openFiadoAccounts.size
    val finanzasMarginLevel = remember(dashboard.totalSalesUsd, dashboard.netMarginLevel, products) {
        if (dashboard.totalSalesUsd > 0.001) {
            dashboard.netMarginLevel
        } else {
            ProfitMarginEvaluator.averageCatalogMargin(products).second
        }
    }

    val openRefundForInvoice: (InvoiceWithItems) -> Unit = { inv ->
        scope.launch {
            refundAlreadyMap = viewModel.getRefundedQtyByInvoiceItem(inv.invoice.id)
            refundTargetInvoice = inv
        }
    }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    // Back handler returns to Ventas tab when on secondary tabs (unless Nueva Venta is open)
    BackHandler(enabled = !isNewSaleOpen && selectedTab != AppTab.VENTAS) {
        viewModel.selectTab(AppTab.VENTAS)
    }

    Scaffold(
        containerColor = WarmIvory,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = DeepGraphite,
                    contentColor = SurfaceCream
                )
            }
        },
        topBar = {
            Column {
                TopHeaderBar(
                    settings = settings,
                    activeRateType = cart.rateType,
                    isOnline = isOnline,
                    isSyncingRates = isSyncingRates,
                    onOpenRateDialog = { showRateDialog = true },
                    onQuickSelectRate = { viewModel.setCartRateType(it) },
                    onQuickSyncRates = { viewModel.syncLiveRates() }
                )
                HorizontalDivider(color = BorderSoft, thickness = 1.dp)
            }
        },
        bottomBar = {
            if (!isNewSaleOpen) {
                Column {
                    HorizontalDivider(color = BorderSoft, thickness = 1.dp)
                    NavigationBar(
                        containerColor = SurfaceCream,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val icon = when (tab) {
                                AppTab.INVENTORY -> if (selected) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2
                                AppTab.VENTAS -> if (selected) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong
                                AppTab.FIADO -> if (selected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
                                AppTab.FINANZAS -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
                                AppTab.MAS -> if (selected) Icons.Filled.MoreHoriz else Icons.Outlined.MoreHoriz
                            }
                            val badgeCount = when (tab) {
                                AppTab.INVENTORY -> lowStockCount
                                AppTab.FIADO -> pendingFiadoCount
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    when {
                                        badgeCount > 0 -> {
                                            BadgedBox(
                                                badge = {
                                                    Badge(
                                                        containerColor = WarmTerracotta,
                                                        contentColor = SurfaceCream
                                                    ) {
                                                        Text(
                                                            badgeCount.toString(),
                                                            fontSize = 9.sp,
                                                            fontFamily = ChakraPetchFamily,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            ) {
                                                Icon(icon, contentDescription = tab.label, modifier = Modifier.size(22.dp))
                                            }
                                        }
                                        tab == AppTab.FINANZAS && finanzasMarginLevel != ProfitMarginLevel.NO_COST -> {
                                            val dotStyle = marginVisualStyle(finanzasMarginLevel)
                                            BadgedBox(
                                                badge = {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(dotStyle.dotColor)
                                                            .testTag("nav_finanzas_margin_dot")
                                                    )
                                                }
                                            ) {
                                                Icon(
                                                    icon,
                                                    contentDescription = "Finanzas, margen ${finanzasMarginLevel.label}",
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                        else -> {
                                            Icon(icon, contentDescription = tab.label, modifier = Modifier.size(22.dp))
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        text = tab.label.uppercase(),
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        letterSpacing = 0.2.sp,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = DeepGraphite,
                                    selectedTextColor = DeepGraphite,
                                    indicatorColor = BronzeTint,
                                    unselectedIconColor = StoneGray,
                                    unselectedTextColor = StoneGray
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isNewSaleOpen) {
                NewSaleScreen(
                    products = products,
                    cart = cart,
                    settings = settings,
                    customers = customers,
                    openFiadoAccounts = openFiadoAccounts,
                    onBack = viewModel::closeNewSale,
                    onAddProductTotal = viewModel::addProductToCartTotal,
                    onAddSetOption = viewModel::addSetOptionToCart,
                    onDecrementProduct = viewModel::decrementProductFromCart,
                    onAddManualService = viewModel::addManualServiceToCart,
                    onUpdateItemQty = viewModel::updateCartItemQty,
                    onUpdateItemDiscount = viewModel::updateCartItemDiscount,
                    onRemoveItem = viewModel::removeCartItem,
                    onApplyWholesaleDiscount = viewModel::applyWholesaleDiscount,
                    onClearWholesaleDiscount = viewModel::clearWholesaleDiscount,
                    onSetRateType = viewModel::setCartRateType,
                    onUpdateCustomer = viewModel::updateCartCustomer,
                    onClearCart = viewModel::clearCart,
                    onBarcodeScanned = viewModel::handleBarcodeScanned,
                    onCheckout = viewModel::checkoutSale,
                    onCreateQuote = viewModel::createQuoteFromCart,
                    onMessage = viewModel::showMessage
                )
            } else {
                when (selectedTab) {
                    AppTab.INVENTORY -> InventoryScreen(
                        products = products,
                        settings = settings,
                        onSaveProduct = viewModel::saveProduct,
                        onDeleteProduct = viewModel::deleteProduct,
                        onAddCategory = viewModel::addCategory,
                        onRenameCategory = viewModel::renameCategory,
                        onDeleteCategory = viewModel::deleteCategory,
                        onMoveCategory = viewModel::moveCategory,
                        onExportCsv = viewModel::generateInventoryCsv,
                        onDownloadTemplate = viewModel::generateInventoryCsvTemplate,
                        onMessage = viewModel::showMessage
                    )

                    AppTab.VENTAS -> VentasScreen(
                        invoices = invoices,
                        quotes = quotes,
                        settings = settings,
                        refunds = refunds,
                        onOpenNewSale = viewModel::openNewSale,
                        onSelectInvoice = viewModel::openInvoicePreview,
                        onConvertQuote = viewModel::convertQuoteToCart,
                        onDeleteQuote = viewModel::deleteQuote,
                        onMessage = viewModel::showMessage
                    )

                    AppTab.FIADO -> FiadoScreen(
                        fiadoAccounts = fiadoAccounts,
                        settings = settings,
                        onRegisterPayment = viewModel::registerFiadoPayment
                    )

                    AppTab.FINANZAS -> FinanzasScreen(
                        settings = settings,
                        dashboard = dashboard,
                        shiftSummary = shiftSummary,
                        expenses = expenses,
                        onAddExpense = { desc, amt, isUsd, cat, method, ts ->
                            viewModel.addExpense(desc, amt, isUsd, cat, method, ts)
                        },
                        onDeleteExpense = viewModel::deleteExpense,
                        onRecordP2PExchange = viewModel::recordP2PExchange,
                        onGoToCashConfig = { viewModel.selectTab(AppTab.MAS) },
                        products = products,
                        onSaveProduct = viewModel::saveProduct,
                        onAddCategory = viewModel::addCategory,
                        onMessage = viewModel::showMessage
                    )

                    AppTab.MAS -> MoreScreen(
                        settings = settings,
                        products = products,
                        customers = customers,
                        shiftSummary = shiftSummary,
                        expenses = expenses,
                        isSyncingRates = isSyncingRates,
                        onOpenRateDialog = { showRateDialog = true },
                        onSyncLiveRates = viewModel::syncLiveRates,
                        onSaveDeliveryZones = viewModel::saveDeliveryZones,
                        onSaveDeliveryConfig = viewModel::saveDeliveryConfig,
                        onSaveDivisaDiscountConfig = viewModel::saveDivisaDiscountConfig,
                        onSaveCustomer = viewModel::saveCustomer,
                        onToggleCustomerWholesale = viewModel::toggleCustomerWholesale,
                        onDeleteCustomer = viewModel::deleteCustomer,
                        onImportMappedProducts = viewModel::importMappedProducts,
                        onOpenShift = viewModel::openShift,
                        onCloseShift = viewModel::closeShift,
                        onAddExpense = { desc, amt, isUsd ->
                            viewModel.addExpense(desc, amt, isUsd)
                        },
                        onDeleteExpense = viewModel::deleteExpense,
                        onSaveBusinessInfo = viewModel::saveBusinessInfo,
                        onSaveFiadoHookMessage = viewModel::saveFiadoHookMessage,
                        onPickLogo = { uri, cb -> viewModel.saveLogoFromPicker(viewModel.getApplication(), uri, cb) },
                        onImportBackupJson = viewModel::importBackupJson,
                        onGenerateCompleteReportCsv = viewModel::generateCompleteReportCsv,
                        onClearDemoData = viewModel::clearAllDemoData,
                        onMessage = viewModel::showMessage,
                        refundsCount = refunds.size,
                        refundsTotalUsd = refunds.sumOf { it.refund.amountUsd },
                        onOpenRefundPicker = { showRefundPicker = true }
                    )
                }
            }
        }
    }

    if (showRateDialog) {
        RateEditDialog(
            settings = settings,
            isSyncing = isSyncingRates,
            onDismiss = { showRateDialog = false },
            onSave = viewModel::saveManualRates,
            onSyncLive = viewModel::syncLiveRates
        )
    }

    activeInvoicePreview?.let { inv ->
        val invoiceRefunds = remember(refunds, inv.invoice.id) {
            refunds.filter { it.refund.invoiceId == inv.invoice.id }
        }
        InvoicePreviewDialog(
            invoiceWithItems = inv,
            settings = settings,
            invoiceRefunds = invoiceRefunds,
            onRequestRefund = { openRefundForInvoice(inv) },
            onDismiss = viewModel::closeInvoicePreview
        )
    }

    if (showRefundPicker) {
        RefundSalePickerDialog(
            invoices = invoices,
            onDismiss = { showRefundPicker = false },
            onSelectInvoice = { inv ->
                showRefundPicker = false
                openRefundForInvoice(inv)
            }
        )
    }

    refundTargetInvoice?.let { inv ->
        RefundDialog(
            invoiceWithItems = inv,
            alreadyRefundedByItem = refundAlreadyMap,
            settings = settings,
            onDismiss = { refundTargetInvoice = null },
            onConfirm = { selectedQuantities, refundMethod, rateType, reason ->
                viewModel.processRefund(
                    invoiceWithItems = inv,
                    selectedQuantities = selectedQuantities,
                    refundMethod = refundMethod,
                    rateType = rateType,
                    reason = reason,
                    onComplete = { refundTargetInvoice = null }
                )
            }
        )
    }
}
