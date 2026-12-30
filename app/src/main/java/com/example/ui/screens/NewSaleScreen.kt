package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.example.data.ColorVariantEntity
import com.example.data.CrossRateCalculator
import com.example.data.CustomerEntity
import com.example.data.FiadoWithPayments
import com.example.data.PaymentEntry
import com.example.data.ProductWithVariants
import com.example.data.QuickServicePresets
import com.example.data.QuoteEntity
import com.example.data.RateType
import com.example.data.SetSaleOption
import com.example.data.SetStockCalculator
import com.example.data.StoreSettings
import com.example.data.WholesaleCalculator
import com.example.data.WholesaleEvaluation
import com.example.data.parseHexColor
import com.example.ui.CartUiState
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.SectionCard
import com.example.ui.components.WholesaleRateBadge
import com.example.utils.ShareUtils
import com.example.ui.theme.BorderSoft
import com.example.ui.theme.BronzeTint
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.ChampagneBronze
import com.example.ui.theme.DeepGraphite
import com.example.ui.theme.FredokaFamily
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.SageTint
import com.example.ui.theme.StoneGray
import com.example.ui.theme.SurfaceCream
import com.example.ui.theme.SurfaceMuted
import com.example.ui.theme.TerracottaTint
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarmTerracotta
import com.example.utils.Formatters

@Composable
fun NewSaleScreen(
    products: List<ProductWithVariants>,
    cart: CartUiState,
    settings: StoreSettings,
    customers: List<CustomerEntity>,
    openFiadoAccounts: List<FiadoWithPayments> = emptyList(),
    onBack: () -> Unit,
    onAddProductTotal: (ProductWithVariants) -> Unit,
    onAddSetOption: (ProductWithVariants, SetSaleOption, ColorVariantEntity?) -> Unit,
    onDecrementProduct: (Long) -> Unit,
    onAddManualService: (String, Double, Double) -> Unit,
    onUpdateItemQty: (String, Double) -> Unit,
    onUpdateItemDiscount: (String, Double, Boolean) -> Unit,
    onRemoveItem: (String) -> Unit,
    onApplyWholesaleDiscount: () -> WholesaleEvaluation,
    onClearWholesaleDiscount: () -> Unit,
    onSetRateType: (RateType) -> Unit,
    onUpdateCustomer: (String, String, String, String) -> Unit,
    onClearCart: () -> Unit,
    onBarcodeScanned: (String) -> ProductWithVariants?,
    onCheckout: (List<PaymentEntry>, Double, Double, String, String, String, String, Boolean, Boolean, Boolean) -> Unit,
    onCreateQuote: (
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
    ) -> Unit,
    onMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("TODOS") }
    var showScanner by remember { mutableStateOf(false) }
    var showServiceDialog by remember { mutableStateOf(false) }
    var showQuoteDialog by remember { mutableStateOf(false) }
    var quoteStartAsDelivery by remember { mutableStateOf(true) }
    var showCheckoutSheet by remember { mutableStateOf(false) }
    var setPickerProduct by remember { mutableStateOf<ProductWithVariants?>(null) }

    val activeRate = settings.rateFor(cart.rateType)
    val effectiveSelectedCategory = if (selectedCategory == "TODOS" || settings.customCategories.contains(selectedCategory)) {
        selectedCategory
    } else "TODOS"

    val matchingProducts = remember(products, query, effectiveSelectedCategory) {
        val q = query.trim()
        products.filter { pwv ->
            val p = pwv.product
            val matchesCategory = effectiveSelectedCategory == "TODOS" || p.category == effectiveSelectedCategory
            val matchesQuery = q.isEmpty() ||
                p.name.contains(q, ignoreCase = true) ||
                p.sku.contains(q, ignoreCase = true) ||
                p.barcode.contains(q, ignoreCase = true) ||
                p.category.contains(q, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    Box(modifier = modifier.fillMaxSize().background(WarmIvory)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimalist Top Bar for Nueva Venta
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("new_sale_back_button")) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Volver a Ventas",
                            tint = DeepGraphite
                        )
                    }
                    Text(
                        text = "Nueva Venta",
                        style = MaterialTheme.typography.headlineMedium,
                        color = DeepGraphite
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RateType.entries.forEach { rt ->
                        FilterChip(
                            selected = cart.rateType == rt,
                            onClick = { onSetRateType(rt) },
                            label = {
                                Text(
                                    rt.label,
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepGraphite,
                                selectedLabelColor = SurfaceCream,
                                containerColor = SurfaceCream
                            )
                        )
                    }
                }
            }

            // Large Minimalist Search Bar + Camera Barcode Scanner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            "Buscar producto por nombre o SKU...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = StoneGray
                        )
                    },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = ChampagneBronze) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Limpiar", tint = StoneGray)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SurfaceCream,
                        unfocusedContainerColor = SurfaceCream,
                        focusedBorderColor = ChampagneBronze,
                        unfocusedBorderColor = BorderSoft
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_sale_search_input")
                )

                Surface(
                    color = DeepGraphite,
                    shape = RoundedCornerShape(16.dp),
                    onClick = { showScanner = true },
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("new_sale_scan_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.QrCodeScanner,
                            contentDescription = "Escanear código de barras",
                            tint = ChampagneBronze,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Subtle free delivery promo banner in catalog when enabled in Más
            if (settings.freeDeliveryEnabled && settings.freeDeliveryMinUsd > 0.0) {
                Surface(
                    color = SageTint,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SageSuccess.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .testTag("catalog_free_delivery_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.LocalShipping,
                            contentDescription = null,
                            tint = SageSuccess,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Delivery gratis en compras desde $${settings.formatFreeDeliveryMin()}",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = SageSuccess
                        )
                    }
                }
            }

            // Dynamic custom category filter chips
            if (settings.customCategories.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = effectiveSelectedCategory == "TODOS",
                        onClick = { selectedCategory = "TODOS" },
                        label = { Text("Todos", fontFamily = FredokaFamily, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepGraphite,
                            selectedLabelColor = SurfaceCream,
                            containerColor = SurfaceCream
                        )
                    )
                    settings.customCategories.forEach { cat ->
                        FilterChip(
                            selected = effectiveSelectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) "TODOS" else cat },
                            label = { Text(cat, fontFamily = FredokaFamily, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepGraphite,
                                selectedLabelColor = SurfaceCream,
                                containerColor = SurfaceCream
                            )
                        )
                    }
                }
            }

            // Quick Manual Service CTA row directly under search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ELIGE LA CANTIDAD [ − / + ]",
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp,
                    color = StoneGray
                )
                Surface(
                    color = BronzeTint,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, ChampagneBronze),
                    onClick = { showServiceDialog = true },
                    modifier = Modifier.testTag("new_sale_service_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = "Agregar servicio",
                            tint = ChampagneBronze,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "+ AGREGAR SERVICIO",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = DeepGraphite
                        )
                    }
                }
            }

            // Matching Product Rows with Product Thumbnail and Direct - / + Steppers
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = if (cart.items.isNotEmpty()) 112.dp else 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(matchingProducts, key = { it.product.id }) { pwv ->
                    val p = pwv.product
                    val qtyInCartDecimal = cart.items
                        .filter { it.productId == p.id && !it.isManualService }
                        .sumOf { it.quantity }
                    val qtyInCart = qtyInCartDecimal.toInt()
                    val availableTotal = pwv.totalStock
                    SectionCard(
                        borderColor = if (qtyInCartDecimal > 0.001) ChampagneBronze else if (pwv.isLowStock) WarmTerracotta.copy(alpha = 0.5f) else BorderSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProductThumbnail(
                                    drawableResName = p.drawableResName,
                                    imageBase64 = p.imageBase64,
                                    contentDescription = p.name,
                                    size = 48.dp,
                                    cornerRadius = 12.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = p.sku.ifEmpty { p.category.uppercase() },
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = StoneGray
                                    )
                                    Text(
                                        text = p.name,
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = DeepGraphite
                                    )
                                    if (p.allowIndividualSale) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(top = 3.dp)
                                        ) {
                                            Surface(
                                                color = BronzeTint,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "Stock: ${Formatters.qty(pwv.totalStockDecimal)} sets",
                                                    fontFamily = ChakraPetchFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    color = DeepGraphite,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            pwv.loosePieceLabel?.let { label ->
                                                Surface(
                                                    color = TerracottaTint,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = label,
                                                        fontFamily = ChakraPetchFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                        color = WarmTerracotta,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (pwv.hasWholesaleDiscount) {
                                        Spacer(Modifier.height(4.dp))
                                        WholesaleRateBadge(
                                            type = pwv.wholesaleRateTypeEnum,
                                            textOverride = "Mayor ${p.wholesaleMinQty}+ · ${pwv.wholesaleRateTypeEnum.shortLabel} → ${Formatters.usd(pwv.effectiveWholesaleUnitPriceUsd)}",
                                            compact = true
                                        )
                                    }
                                }
                                val prodCross = remember(p.priceUsd, settings.bcvRate, settings.binanceRate) {
                                    CrossRateCalculator.calculate(p.priceUsd, settings.bcvRate, settings.binanceRate)
                                }
                                val hasGap = remember(settings.bcvRate, settings.binanceRate) {
                                    CrossRateCalculator.hasRateGap(settings.bcvRate, settings.binanceRate)
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = Formatters.usd(p.priceUsd),
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                        color = DeepGraphite
                                    )
                                    Text(
                                        text = Formatters.bs(prodCross.bsAtBinance),
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = ChampagneBronze
                                    )
                                    if (hasGap) {
                                        Text(
                                            text = "Ref. BCV: ${Formatters.usd(prodCross.equivBcvFromBinanceUsd)}",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = StoneGray
                                        )
                                    } else {
                                        Text(
                                            text = "≈ ${Formatters.usd(prodCross.equivBinanceUsd)} USDT",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = StoneGray
                                        )
                                    }
                                    if (p.allowIndividualSale) {
                                        Text(
                                            text = "D: ${Formatters.usd(pwv.effectiveDamaPriceUsd)} · C: ${Formatters.usd(pwv.effectiveCaballeroPriceUsd)}",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = StoneGray
                                        )
                                    }
                                    if (pwv.hasDivisaDiscount) {
                                        Text(
                                            text = "Divisa ${Formatters.usd(p.divisaPriceUsd)}",
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.5.sp,
                                            color = SageSuccess
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = BorderSoft)

                            if (p.allowIndividualSale) {
                                val remainingSet = SetStockCalculator.remainingAfterCart(pwv, cart.items)
                                val hasAnyLeft = SetSaleOption.entries.any { remainingSet.canSell(it) }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (qtyInCartDecimal > 0.001) {
                                            "En carrito: ${Formatters.qty(qtyInCartDecimal)} set(s)"
                                        } else {
                                            "Venta por Set o Individual"
                                        },
                                        fontFamily = FredokaFamily,
                                        fontWeight = if (qtyInCartDecimal > 0.001) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                        color = if (qtyInCartDecimal > 0.001) DeepGraphite else StoneGray
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (qtyInCartDecimal > 0.001) {
                                            Surface(
                                                color = TerracottaTint,
                                                shape = RoundedCornerShape(10.dp),
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onDecrementProduct(p.id)
                                                },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Outlined.Remove,
                                                        contentDescription = "Quitar última opción",
                                                        tint = WarmTerracotta,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                setPickerProduct = pwv
                                            },
                                            enabled = hasAnyLeft,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = DeepGraphite,
                                                contentColor = ChampagneBronze,
                                                disabledContainerColor = SurfaceMuted
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                            modifier = Modifier.testTag("choose_set_option_${p.id}")
                                        ) {
                                            Text(
                                                text = if (hasAnyLeft) "ELEGIR OPCIÓN" else "AGOTADO",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            } else {
                                SimpleQuantityStepperRow(
                                    productName = p.name,
                                    available = availableTotal,
                                    selectedQty = qtyInCart,
                                    onDecrement = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDecrementProduct(p.id)
                                    },
                                    onIncrement = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onAddProductTotal(pwv)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Ticket Summary Bar -> Opens CheckoutSheet (Mixed payment + change calculator)
        AnimatedVisibility(
            visible = cart.items.isNotEmpty(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                color = DeepGraphite,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 8.dp,
                onClick = { showCheckoutSheet = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_sale_checkout_bar")
            ) {
                val barCross = remember(cart.totalUsd, settings.bcvRate, settings.binanceRate) {
                    CrossRateCalculator.calculate(cart.totalUsd, settings.bcvRate, settings.binanceRate)
                }
                val barHasGap = remember(settings.bcvRate, settings.binanceRate) {
                    CrossRateCalculator.hasRateGap(settings.bcvRate, settings.binanceRate)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "${Formatters.qty(cart.totalUnitsDecimal)} u. · ${Formatters.usd(cart.totalUsd)}",
                            fontFamily = FredokaFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = SurfaceCream
                        )
                        Text(
                            text = if (barHasGap) {
                                "${Formatters.bs(barCross.bsAtBinance)} · Ref. BCV ${Formatters.usd(barCross.equivBcvFromBinanceUsd)}"
                            } else {
                                "${Formatters.bs(barCross.bsAtBinance)} · ≈ ${Formatters.usd(cart.totalUsd)} USDT"
                            },
                            fontFamily = FredokaFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = ChampagneBronze
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = SurfaceCream,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ChampagneBronze),
                            onClick = {
                                quoteStartAsDelivery = true
                                showQuoteDialog = true
                            },
                            modifier = Modifier.testTag("new_sale_quote_button")
                        ) {
                            Text(
                                "COTIZAR",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = DeepGraphite,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp)
                            )
                        }
                        Surface(color = ChampagneBronze, shape = RoundedCornerShape(12.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = DeepGraphite, modifier = Modifier.size(18.dp))
                                Text(
                                    "COBRAR",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = DeepGraphite
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onDismiss = { showScanner = false },
            onCodeDetected = { code ->
                val found = onBarcodeScanned(code)
                if (found != null) {
                    query = found.product.sku.ifEmpty { found.product.name }
                    if (found.product.allowIndividualSale) {
                        setPickerProduct = found
                    }
                }
            }
        )
    }

    setPickerProduct?.let { targetPwv ->
        val liveTarget = products.firstOrNull { it.product.id == targetPwv.product.id } ?: targetPwv
        SetSaleOptionDialog(
            product = liveTarget,
            cartItems = cart.items,
            activeRate = activeRate,
            rateLabel = cart.rateType.label,
            onDismiss = { setPickerProduct = null },
            onSelect = { opt, variant ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onAddSetOption(liveTarget, opt, variant)
                setPickerProduct = null
            }
        )
    }

    if (showServiceDialog) {
        QuickServiceDialog(
            activeRate = activeRate,
            rateLabel = cart.rateType.label,
            onDismiss = { showServiceDialog = false },
            onAdd = { name, price, qty ->
                onAddManualService(name, price, qty)
                showServiceDialog = false
            }
        )
    }

    if (showQuoteDialog) {
        DeliveryQuoteDialog(
            cart = cart,
            settings = settings,
            initialIsDelivery = quoteStartAsDelivery,
            onDismiss = { showQuoteDialog = false },
            onCopied = { onMessage("Resumen de cotización copiado") },
            onSave = { name, cedula, phone, notes, isDeliv, addr, delivCost, delivNote, validity, applyWholesale, shareWa ->
                onCreateQuote(
                    name,
                    cedula,
                    phone,
                    notes,
                    isDeliv,
                    addr,
                    delivCost,
                    delivNote,
                    validity,
                    applyWholesale
                ) { created ->
                    if (shareWa) {
                        ShareUtils.openWhatsApp(
                            context,
                            created.customerPhone,
                            ShareUtils.buildQuoteWhatsAppText(created, settings)
                        )
                    }
                }
                showQuoteDialog = false
            }
        )
    }

    if (showCheckoutSheet) {
        CheckoutSheet(
            cart = cart,
            settings = settings,
            customers = customers,
            openFiadoAccounts = openFiadoAccounts,
            onDismiss = { showCheckoutSheet = false },
            onUpdateItemQty = onUpdateItemQty,
            onUpdateItemDiscount = onUpdateItemDiscount,
            onRemoveItem = onRemoveItem,
            onApplyWholesaleDiscount = onApplyWholesaleDiscount,
            onClearWholesaleDiscount = onClearWholesaleDiscount,
            onSetRateType = onSetRateType,
            onUpdateCustomer = onUpdateCustomer,
            onOpenDeliveryQuote = {
                showCheckoutSheet = false
                quoteStartAsDelivery = true
                showQuoteDialog = true
            },
            onClearCart = {
                onClearCart()
                showCheckoutSheet = false
            },
            onConfirmSale = { payments, changeUsd, changeBs, name, cedula, phone, notes, isWholesaleCustomer, applyDivisaDiscount, includeDelivery ->
                onCheckout(payments, changeUsd, changeBs, name, cedula, phone, notes, isWholesaleCustomer, applyDivisaDiscount, includeDelivery)
                showCheckoutSheet = false
            }
        )
    }
}

@Composable
private fun SimpleQuantityStepperRow(
    productName: String,
    available: Int,
    selectedQty: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (selectedQty > 0) "Cantidad: $selectedQty" else "Cantidad",
            fontFamily = FredokaFamily,
            fontWeight = if (selectedQty > 0) FontWeight.Bold else FontWeight.Medium,
            fontSize = 14.sp,
            color = if (selectedQty > 0) DeepGraphite else StoneGray
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                color = if (selectedQty > 0) TerracottaTint else SurfaceMuted,
                shape = RoundedCornerShape(10.dp),
                onClick = onDecrement,
                enabled = selectedQty > 0,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("dec_qty_${productName.lowercase().replace(" ", "_")}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Remove,
                        contentDescription = "Restar $productName",
                        tint = if (selectedQty > 0) WarmTerracotta else StoneGray.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Box(
                modifier = Modifier.width(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = selectedQty.toString(),
                    fontFamily = FredokaFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (selectedQty > 0) DeepGraphite else StoneGray
                )
            }
            Surface(
                color = if (selectedQty < available) DeepGraphite else SurfaceMuted,
                shape = RoundedCornerShape(10.dp),
                onClick = onIncrement,
                enabled = selectedQty < available,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("inc_qty_${productName.lowercase().replace(" ", "_")}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = "Sumar $productName",
                        tint = if (selectedQty < available) ChampagneBronze else StoneGray.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickServiceDialog(
    activeRate: Double,
    rateLabel: String,
    onDismiss: () -> Unit,
    onAdd: (String, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf(QuickServicePresets.ALL.first().name) }
    var price by remember { mutableStateOf(String.format("%.2f", QuickServicePresets.ALL.first().defaultPriceUsd)) }
    var qty by remember { mutableStateOf("1") }

    val parsedPrice = price.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedQty = qty.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalUsd = parsedPrice * parsedQty
    val totalBs = totalUsd * activeRate
    val canAdd = name.trim().isNotEmpty() && parsedPrice > 0.0 && parsedQty > 0.0

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = SurfaceCream,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, BorderSoft)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(color = BronzeTint, shape = RoundedCornerShape(10.dp)) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = ChampagneBronze,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            "Agregar Servicio",
                            style = MaterialTheme.typography.headlineSmall,
                            color = DeepGraphite
                        )
                        Text(
                            "No descuenta inventario ni pide colores.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StoneGray
                        )
                    }
                }

                // Quick presets
                Text(
                    "OPCIONES RÁPIDAS",
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp,
                    color = StoneGray
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    QuickServicePresets.ALL.forEach { preset ->
                        val selected = name.equals(preset.name, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                name = preset.name
                                price = String.format("%.2f", preset.defaultPriceUsd)
                            },
                            label = {
                                Text(
                                    preset.name,
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepGraphite,
                                selectedLabelColor = ChampagneBronze,
                                containerColor = WarmIvory
                            ),
                            modifier = Modifier.testTag(
                                "service_preset_${preset.name.lowercase().replace(" ", "_").replace("/", "")}"
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del servicio") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ChampagneBronze,
                        unfocusedBorderColor = BorderSoft
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("service_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Precio USD ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ChampagneBronze,
                            unfocusedBorderColor = BorderSoft
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("service_price_input")
                    )
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("Cant.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ChampagneBronze,
                            unfocusedBorderColor = BorderSoft
                        ),
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("service_qty_input")
                    )
                }

                // Live USD -> Bs equivalent
                Surface(
                    color = WarmIvory,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "TOTAL ($rateLabel)",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.usd(totalUsd),
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = DeepGraphite
                            )
                            Text(
                                text = "≈ ${Formatters.bs(totalBs)}",
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = ChampagneBronze
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCELAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = StoneGray)
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            if (canAdd) onAdd(name.trim(), parsedPrice, parsedQty)
                        },
                        enabled = canAdd,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneBronze,
                            contentColor = DeepGraphite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("service_confirm_button")
                    ) {
                        Text("AGREGAR SERVICIO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryQuoteDialog(
    cart: CartUiState,
    settings: StoreSettings,
    initialIsDelivery: Boolean,
    onDismiss: () -> Unit,
    onCopied: () -> Unit,
    onSave: (
        name: String,
        cedula: String,
        phone: String,
        notes: String,
        isDelivery: Boolean,
        deliveryAddress: String,
        deliveryCostUsd: Double,
        deliveryNote: String,
        validityText: String,
        applyWholesale: Boolean,
        shareWhatsApp: Boolean
    ) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var isDelivery by remember { mutableStateOf(initialIsDelivery) }
    var name by remember { mutableStateOf(cart.customerName) }
    var cedula by remember { mutableStateOf(cart.customerCedula) }
    var phone by remember { mutableStateOf(cart.customerPhone) }
    var deliveryAddress by remember { mutableStateOf("") }
    var deliveryCostText by remember {
        val initialCost = if (settings.standardDeliveryCostUsd > 0.009) {
            settings.standardDeliveryCostUsd
        } else {
            settings.deliveryZones.firstOrNull()?.costUsd ?: 0.0
        }
        mutableStateOf(String.format("%.2f", initialCost))
    }
    var deliveryNote by remember { mutableStateOf("") }
    var validityText by remember { mutableStateOf("Válido por 24 horas") }
    var notes by remember { mutableStateOf(cart.notes) }

    val wholesaleEval = remember(cart.items) { WholesaleCalculator.evaluateCart(cart.items) }
    var applyWholesale by remember { mutableStateOf(wholesaleEval.hasEligible) }

    val productsSubtotalUsd = cart.items.sumOf { it.grossUsd }
    val wholesaleSavingsUsd = if (applyWholesale) wholesaleEval.totalSavingsUsd else 0.0
    val manualItemsDiscUsd = cart.items.sumOf { it.discountUsd - it.wholesaleUnitSavingsUsd }
    val netProductsUsd = (productsSubtotalUsd - wholesaleSavingsUsd - manualItemsDiscUsd).coerceAtLeast(0.0)
    val qualifiesFreeDelivery = isDelivery &&
        settings.freeDeliveryEnabled &&
        settings.freeDeliveryMinUsd > 0.0 &&
        netProductsUsd + 0.0001 >= settings.freeDeliveryMinUsd
    val rawDeliveryCostUsd = if (isDelivery) (deliveryCostText.replace(",", ".").toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) else 0.0
    val deliveryCostUsd = if (qualifiesFreeDelivery) 0.0 else rawDeliveryCostUsd
    val deliveryLabel = if (qualifiesFreeDelivery) "Delivery (Gratis +$${settings.formatFreeDeliveryMin()})" else "Delivery"
    val finalTotalUsd = (netProductsUsd + deliveryCostUsd).coerceAtLeast(0.0)
    val bcvTotalBs = finalTotalUsd * settings.bcvRate
    val binanceTotalBs = finalTotalUsd * settings.binanceRate

    fun buildPreviewSummary(): String = buildString {
        appendLine(if (isDelivery) "*COTIZACIÓN DELIVERY — ${settings.storeName}*" else "*COTIZACIÓN — ${settings.storeName}*")
        if (validityText.isNotBlank()) appendLine("Vigencia: $validityText")
        if (name.isNotBlank()) appendLine("Cliente: $name")
        if (isDelivery && deliveryAddress.isNotBlank()) appendLine("Zona / Dirección: $deliveryAddress")
        appendLine("━━━━━━━━━━━━━━━━")
        cart.items.forEach { item ->
            val wEligible = applyWholesale && item.isWholesaleEligible
            val unit = if (wEligible) item.effectiveWholesaleUnitUsd else item.unitPriceUsd
            val tag = if (wEligible) " [Mayor]" else if (item.isManualService) " [Servicio]" else ""
            appendLine("• ${Formatters.qty(item.quantity)}x ${item.productName}$tag — ${Formatters.usd(unit * item.quantity)}")
        }
        appendLine("━━━━━━━━━━━━━━━━")
        appendLine("Subtotal productos: ${Formatters.usd(productsSubtotalUsd)}")
        if (wholesaleSavingsUsd > 0.009) appendLine("Ahorro al mayor (SKU): -${Formatters.usd(wholesaleSavingsUsd)}")
        if (isDelivery) appendLine("$deliveryLabel: ${Formatters.usd(deliveryCostUsd)}")
        appendLine("*TOTAL USD:* ${Formatters.usd(finalTotalUsd)}")
        appendLine("BCV (${Formatters.rate(settings.bcvRate)}): ${Formatters.bs(bcvTotalBs)}")
        appendLine("Binance USDT (${Formatters.rate(settings.binanceRate)}): ${Formatters.bs(binanceTotalBs)}")
        if (isDelivery && deliveryNote.isNotBlank()) appendLine("Nota repartidor: $deliveryNote")
        if (notes.isNotBlank()) appendLine("Nota: $notes")
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = SurfaceCream,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, BorderSoft)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(20.dp))
                        Text(
                            if (isDelivery) "Cotizar para Delivery" else "Guardar Cotización",
                            style = MaterialTheme.typography.headlineSmall,
                            color = DeepGraphite
                        )
                    }
                }
                Text(
                    "No descuenta inventario ni registra venta definitiva. Podrás compartirla o convertirla en venta al confirmar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StoneGray
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Incluir envío / delivery", fontFamily = FredokaFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = DeepGraphite)
                    Switch(
                        checked = isDelivery,
                        onCheckedChange = { isDelivery = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = SurfaceCream, checkedTrackColor = ChampagneBronze)
                    )
                }

                if (wholesaleEval.hasEligible) {
                    Surface(
                        color = if (applyWholesale) SageTint else WarmIvory,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (applyWholesale) SageSuccess.copy(alpha = 0.5f) else BorderSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Descuento al mayor por SKU",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (applyWholesale) SageSuccess else DeepGraphite
                                )
                                Text(
                                    "${wholesaleEval.eligibleItems.size} SKU califica(n) · -${Formatters.usd(wholesaleEval.totalSavingsUsd)}",
                                    fontFamily = FredokaFamily,
                                    fontSize = 11.sp,
                                    color = StoneGray
                                )
                            }
                            Switch(
                                checked = applyWholesale,
                                onCheckedChange = { applyWholesale = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = SurfaceCream, checkedTrackColor = SageSuccess)
                            )
                        }
                    }
                }

                if (isDelivery) {
                    if (settings.deliveryZones.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            settings.deliveryZones.forEach { zone ->
                                FilterChip(
                                    selected = deliveryAddress == zone.name,
                                    onClick = {
                                        deliveryAddress = zone.name
                                        deliveryCostText = String.format("%.2f", zone.costUsd)
                                    },
                                    label = {
                                        Text(
                                            "${zone.name} (${Formatters.usd(zone.costUsd)})",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DeepGraphite,
                                        selectedLabelColor = ChampagneBronze,
                                        containerColor = WarmIvory
                                    )
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = deliveryAddress,
                            onValueChange = { deliveryAddress = it },
                            label = { Text("Zona / Dirección") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f).testTag("quote_delivery_address")
                        )
                        OutlinedTextField(
                            value = deliveryCostText,
                            onValueChange = { deliveryCostText = it },
                            label = { Text("Envío $") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f).testTag("quote_delivery_cost")
                        )
                    }
                    OutlinedTextField(
                        value = deliveryNote,
                        onValueChange = { deliveryNote = it },
                        label = { Text("Nota para el repartidor") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("quote_delivery_note")
                    )
                }

                OutlinedTextField(
                    value = validityText,
                    onValueChange = { validityText = it },
                    label = { Text("Vigencia de la cotización") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("quote_validity")
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Cliente (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("quote_customer_name")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cedula,
                        onValueChange = { cedula = it },
                        label = { Text("Cédula") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("quote_customer_cedula")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("WhatsApp") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("quote_customer_phone")
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas adicionales") },
                    minLines = 1,
                    modifier = Modifier.fillMaxWidth().testTag("quote_notes")
                )

                // Live breakdown card showing BOTH BCV and Binance Bs totals
                Surface(
                    color = WarmIvory,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ChampagneBronze.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal productos", fontFamily = FredokaFamily, fontSize = 12.sp, color = StoneGray)
                            Text(Formatters.usd(productsSubtotalUsd), fontFamily = FredokaFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                        }
                        if (wholesaleSavingsUsd > 0.009) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Ahorro al mayor (SKU)", fontFamily = FredokaFamily, fontSize = 12.sp, color = SageSuccess)
                                Text("-${Formatters.usd(wholesaleSavingsUsd)}", fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = SageSuccess)
                            }
                        }
                        if (isDelivery) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    deliveryLabel,
                                    fontFamily = FredokaFamily,
                                    fontSize = 12.sp,
                                    color = if (qualifiesFreeDelivery) SageSuccess else StoneGray
                                )
                                Text(
                                    Formatters.usd(deliveryCostUsd),
                                    fontFamily = FredokaFamily,
                                    fontWeight = if (qualifiesFreeDelivery) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = if (qualifiesFreeDelivery) SageSuccess else DeepGraphite
                                )
                            }
                        }
                        HorizontalDivider(color = BorderSoft, modifier = Modifier.padding(vertical = 2.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("TOTAL FINAL USD", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DeepGraphite)
                            Text(Formatters.usd(finalTotalUsd), fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = DeepGraphite)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("BCV (${Formatters.rate(settings.bcvRate)})", fontFamily = ChakraPetchFamily, fontSize = 10.sp, color = StoneGray)
                            Text(Formatters.bs(bcvTotalBs), fontFamily = FredokaFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = DeepGraphite)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Binance USDT (${Formatters.rate(settings.binanceRate)})", fontFamily = ChakraPetchFamily, fontSize = 10.sp, color = ChampagneBronze)
                            Text(Formatters.bs(binanceTotalBs), fontFamily = FredokaFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ChampagneBronze)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCELAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = StoneGray)
                    }
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(buildPreviewSummary()))
                            onCopied()
                        },
                        modifier = Modifier.testTag("quote_copy_preview_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = DeepGraphite, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("COPIAR RESUMEN", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = DeepGraphite)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSave(name, cedula, phone, notes, isDelivery, deliveryAddress, deliveryCostUsd, deliveryNote, validityText, applyWholesale, false)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite, contentColor = SurfaceCream),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("quote_save_only_button")
                    ) {
                        Text("GUARDAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            onSave(name, cedula, phone, notes, isDelivery, deliveryAddress, deliveryCostUsd, deliveryNote, validityText, applyWholesale, true)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SageSuccess, contentColor = SurfaceCream),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.25f).testTag("quote_save_wa_button")
                    ) {
                        Text("GUARDAR + WA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetSaleOptionDialog(
    product: ProductWithVariants,
    cartItems: List<com.example.data.CartItem>,
    activeRate: Double,
    rateLabel: String,
    onDismiss: () -> Unit,
    onSelect: (SetSaleOption, ColorVariantEntity?) -> Unit
) {
    val p = product.product
    val remaining = remember(product, cartItems) {
        SetStockCalculator.remainingAfterCart(product, cartItems)
    }
    val hasVariants = product.variants.isNotEmpty()
    var selectedVariant by remember(product.variants) {
        mutableStateOf(product.variants.firstOrNull { it.quantity > 0 })
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = SurfaceCream,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, BorderSoft)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = DeepGraphite
                        )
                        Text(
                            text = buildString {
                                append("Disponible: ${Formatters.qty(remaining.totalSetsDecimal)} set(s)")
                                remaining.looseLabel?.let { append(" · $it") }
                            },
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = ChampagneBronze
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Clear, contentDescription = "Cerrar", tint = StoneGray)
                    }
                }

                if (hasVariants) {
                    Text(
                        text = "COLOR DISPONIBLE",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = StoneGray
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        product.variants.forEach { variant ->
                            val isSelected = selectedVariant?.id == variant.id
                            val canUse = variant.quantity > 0
                            FilterChip(
                                selected = isSelected,
                                onClick = { if (canUse) selectedVariant = variant },
                                enabled = canUse,
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .background(parseHexColor(variant.colorHex), RoundedCornerShape(50))
                                    )
                                },
                                label = {
                                    Text(
                                        text = "${variant.colorName} (${variant.quantity})",
                                        fontFamily = FredokaFamily,
                                        fontSize = 11.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepGraphite,
                                    selectedLabelColor = SurfaceCream,
                                    containerColor = WarmIvory
                                ),
                                modifier = Modifier.testTag("set_color_chip_${variant.id}")
                            )
                        }
                    }
                }

                Text(
                    text = "SELECCIONA CÓMO DESEAS COBRAR ($rateLabel)",
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = StoneGray
                )

                val options = listOf(
                    Triple(SetSaleOption.FULL_SET, p.priceUsd, product.effectiveDivisaPriceUsd),
                    Triple(SetSaleOption.DAMA_ONLY, product.effectiveDamaPriceUsd, product.effectiveDamaDivisaPriceUsd),
                    Triple(SetSaleOption.CABALLERO_ONLY, product.effectiveCaballeroPriceUsd, product.effectiveCaballeroDivisaPriceUsd)
                )

                options.forEach { (opt, usdPrice, divisaPrice) ->
                    val enabled = remaining.canSell(opt) && (!hasVariants || selectedVariant != null)
                    val subtitle = when (opt) {
                        SetSaleOption.FULL_SET -> "Descuenta 1.0 del stock"
                        SetSaleOption.DAMA_ONLY -> "Descuenta 0.5 del stock"
                        SetSaleOption.CABALLERO_ONLY -> "Descuenta 0.5 del stock"
                    }
                    Surface(
                        color = if (enabled) WarmIvory else SurfaceMuted,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (enabled) ChampagneBronze else BorderSoft),
                        onClick = {
                            if (enabled) onSelect(opt, if (hasVariants) selectedVariant else null)
                        },
                        enabled = enabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("set_option_${opt.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = opt.label,
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (enabled) DeepGraphite else StoneGray
                                )
                                Text(
                                    text = if (enabled) subtitle else "No disponible con stock actual",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    color = if (enabled) StoneGray else WarmTerracotta
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.usd(usdPrice),
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = if (enabled) DeepGraphite else StoneGray
                                )
                                Text(
                                    text = Formatters.bs(usdPrice * activeRate),
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (enabled) ChampagneBronze else StoneGray
                                )
                                if (divisaPrice > 0.0 && divisaPrice < usdPrice) {
                                    Text(
                                        text = "Divisa ${Formatters.usd(divisaPrice)}",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = if (enabled) SageSuccess else StoneGray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
