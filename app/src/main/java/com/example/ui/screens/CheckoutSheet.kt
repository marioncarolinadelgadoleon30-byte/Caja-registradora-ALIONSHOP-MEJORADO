package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CartItem
import com.example.data.CrossRateCalculator
import com.example.data.CustomerEntity
import com.example.data.CustomerKeyUtils
import com.example.data.FiadoWithPayments
import com.example.data.PaymentEntry
import com.example.data.PaymentMethod
import com.example.data.RateType
import com.example.data.SetSaleOption
import com.example.data.StoreSettings
import com.example.data.WholesaleCalculator
import com.example.data.WholesaleEvaluation
import com.example.ui.CartUiState
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.WholesaleRateBadge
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
import com.example.ui.theme.TerracottaTint
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarmTerracotta
import com.example.utils.Formatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheckoutSheet(
    cart: CartUiState,
    settings: StoreSettings,
    customers: List<CustomerEntity>,
    openFiadoAccounts: List<FiadoWithPayments> = emptyList(),
    onDismiss: () -> Unit,
    onUpdateItemQty: (String, Double) -> Unit,
    onUpdateItemDiscount: (String, Double, Boolean) -> Unit,
    onRemoveItem: (String) -> Unit,
    onApplyWholesaleDiscount: () -> WholesaleEvaluation,
    onClearWholesaleDiscount: () -> Unit,
    onSetRateType: (RateType) -> Unit,
    onUpdateCustomer: (String, String, String, String) -> Unit,
    onOpenDeliveryQuote: () -> Unit,
    onClearCart: () -> Unit,
    onConfirmSale: (
        payments: List<PaymentEntry>,
        changeUsd: Double,
        changeBs: Double,
        customerName: String,
        customerCedula: String,
        customerPhone: String,
        notes: String,
        isWholesaleCustomer: Boolean,
        applyDivisaDiscount: Boolean
    ) -> Unit
) {
    val activeRate = settings.rateFor(cart.rateType)
    val baseTotalUsd = cart.totalUsd

    val quickCustomerLabel = "Cliente rápido"
    var customerName by remember { mutableStateOf(quickCustomerLabel) }
    var customerCedula by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf(cart.notes) }
    var isWholesaleCustomer by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<CartItem?>(null) }

    val payments = remember { mutableStateListOf<PaymentEntry>() }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.EFECTIVO_USD) }
    var paymentAmountText by remember { mutableStateOf("") }
    var paymentRefText by remember { mutableStateOf("") }

    // Strict per-SKU wholesale evaluation
    val wholesaleEval = remember(cart.items) { WholesaleCalculator.evaluateCart(cart.items) }
    val wholesaleAppliedCount = remember(cart.items) { cart.items.count { it.wholesaleApplied && it.isWholesaleEligible } }
    val appliedWholesaleSavingsUsd = remember(cart.items) { cart.items.sumOf { it.wholesaleUnitSavingsUsd } }

    var applyDivisaDiscount by remember { mutableStateOf(false) }

    // Optional divisa discount when paying strictly in Efectivo USD or Binance/Zelle
    val isDivisaEligible = if (payments.isNotEmpty()) {
        payments.any { it.method == PaymentMethod.EFECTIVO_USD || it.method == PaymentMethod.ZELLE_BINANCE } &&
            payments.none { !it.method.isUsd || it.method.isCredit }
    } else {
        selectedMethod == PaymentMethod.EFECTIVO_USD || selectedMethod == PaymentMethod.ZELLE_BINANCE
    }
    val canOfferDivisaDiscount = isDivisaEligible &&
        appliedWholesaleSavingsUsd <= 0.009 &&
        cart.divisaSavingsTotalUsd > 0.009
    val appliedDivisaDiscountUsd = if (canOfferDivisaDiscount && applyDivisaDiscount) {
        cart.divisaSavingsTotalUsd
    } else 0.0
    val totalUsd = (baseTotalUsd - appliedDivisaDiscountUsd).coerceAtLeast(0.0)
    // Automatic silent conversion using unrounded base `totalUsd` * active Binance rate (no intermediate rounding)
    val bcvRate = settings.bcvRate
    val binanceRate = settings.binanceRate
    val safeBcv = if (bcvRate > 0.0) bcvRate else 52.0
    val safeBinance = if (binanceRate > 0.0) binanceRate else safeBcv
    val totalCross = CrossRateCalculator.calculate(totalUsd, safeBcv, safeBinance)
    val totalBs = totalCross.bsAtBinance
    val bsConversionRate = safeBinance
    val isBsSelected = !selectedMethod.isUsd

    val totalCoveredUsd = payments.sumOf { it.amountUsdEquivalent }
    val remainingUsd = (totalUsd - totalCoveredUsd).coerceAtLeast(0.0)
    val overpaidUsd = (totalCoveredUsd - totalUsd).coerceAtLeast(0.0)
    val hasFiado = payments.any { it.method.isCredit }
    val isQuickCustomerName = customerName.trim().equals(quickCustomerLabel, ignoreCase = true)
    val fiadoNeedsRealName = hasFiado || selectedMethod.isCredit
    val fiadoValid = !hasFiado || (customerName.trim().isNotBlank() && !isQuickCustomerName)
    val canFinalize = cart.items.isNotEmpty() && totalCoveredUsd + 0.01 >= totalUsd && fiadoValid

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = WarmIvory,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, BorderSoft),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 18.dp)
                .heightIn(max = 780.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ticket de Caja", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onClearCart) {
                            Text("VACIAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = WarmTerracotta)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cerrar ticket", tint = DeepGraphite)
                        }
                    }
                }

                // Scrollable body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Rate selector (kept intact)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("TASA:", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = StoneGray)
                        RateType.entries.forEach { rt ->
                            FilterChip(
                                selected = cart.rateType == rt,
                                onClick = { onSetRateType(rt) },
                                label = {
                                    Text(
                                        "${rt.label} (${Formatters.rate(settings.rateFor(rt))})",
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepGraphite,
                                    selectedLabelColor = SurfaceCream
                                ),
                                modifier = Modifier.testTag("ticket_rate_${rt.name.lowercase()}")
                            )
                        }
                    }

                    // Items list (total stock only, zero color variants)
                    Surface(
                        color = SurfaceCream,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            cart.items.forEachIndexed { idx, item ->
                                if (idx > 0) HorizontalDivider(color = BorderSoft)
                                val isIndividualSet = item.setSaleOption == SetSaleOption.DAMA_ONLY ||
                                    item.setSaleOption == SetSaleOption.CABALLERO_ONLY
                                val step = if (isIndividualSet) 0.5 else 1.0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!item.isManualService) {
                                        ProductThumbnail(
                                            drawableResName = item.drawableResName,
                                            imageBase64 = item.imageBase64,
                                            contentDescription = item.productName,
                                            size = 38.dp,
                                            cornerRadius = 10.dp
                                        )
                                    } else {
                                        Surface(
                                            color = BronzeTint,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Outlined.AutoAwesome,
                                                    contentDescription = "Servicio",
                                                    tint = ChampagneBronze,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { editingItem = item }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = item.productName,
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 15.sp,
                                                color = DeepGraphite,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (item.isManualService) {
                                                Surface(color = BronzeTint, shape = RoundedCornerShape(5.dp)) {
                                                    Text(
                                                        "SERVICIO",
                                                        fontFamily = ChakraPetchFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.5.sp,
                                                        color = DeepGraphite,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                    )
                                                }
                                            } else if (item.isWholesaleEligible) {
                                                WholesaleRateBadge(
                                                    type = item.wholesaleRateType,
                                                    textOverride = if (item.wholesaleApplied) {
                                                        "MAYOR · ${item.wholesaleRateType.shortLabel.uppercase()}"
                                                    } else {
                                                        item.wholesaleRateType.shortLabel.uppercase()
                                                    },
                                                    compact = true
                                                )
                                            }
                                        }
                                        val displayUnitUsd = item.chargedUnitUsd ?: item.unitPriceUsd
                                        val sub = buildString {
                                            if (item.sku.isNotBlank() && !item.isManualService) append("${item.sku} · ")
                                            if (!item.isManualService && !item.colorName.isNullOrBlank()) append("${item.colorName} · ")
                                            append("${Formatters.usd(displayUnitUsd)} c/u")
                                            if (isIndividualSet) append(" (${Formatters.qty(item.quantity)} set)")
                                            if (item.wholesaleApplied && item.isWholesaleEligible) {
                                                append(" → ${Formatters.usd(item.effectiveWholesaleUnitUsd)}")
                                            } else if (item.discountUsd > 0) {
                                                append(" · -${Formatters.usd(item.discountUsd)}")
                                            }
                                        }
                                        Text(
                                            text = sub,
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = if (item.wholesaleApplied && item.isWholesaleEligible) SageSuccess else StoneGray
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onUpdateItemQty(item.key, item.quantity - step) }) {
                                            Icon(Icons.Outlined.Remove, contentDescription = "Restar", tint = DeepGraphite, modifier = Modifier.size(18.dp))
                                        }
                                        Text(
                                            text = Formatters.qty(item.quantity),
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = DeepGraphite
                                        )
                                        IconButton(onClick = { onUpdateItemQty(item.key, item.quantity + step) }) {
                                            Icon(Icons.Outlined.Add, contentDescription = "Sumar", tint = DeepGraphite, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onRemoveItem(item.key) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Quitar", tint = WarmTerracotta, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Conditional Wholesale Detail Block: HIDDEN cleanly when no SKU qualifies
                    if (wholesaleEval.hasEligible || wholesaleAppliedCount > 0) {
                        val wSubCross = CrossRateCalculator.calculate(wholesaleEval.totalSubtotalUsd, safeBcv, safeBinance)
                        Surface(
                            color = if (wholesaleAppliedCount > 0) SageTint else BronzeTint,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.5.dp,
                                if (wholesaleAppliedCount > 0) SageSuccess.copy(alpha = 0.65f) else ChampagneBronze
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_wholesale_detail_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Sell,
                                            contentDescription = null,
                                            tint = if (wholesaleAppliedCount > 0) SageSuccess else ChampagneBronze,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                "PRECIO AL MAYOR ACTIVO",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.5.sp,
                                                color = DeepGraphite
                                            )
                                            Text(
                                                text = if (wholesaleAppliedCount > 0) {
                                                    "Aplicado · Ahorro total -${Formatters.usd(appliedWholesaleSavingsUsd)}"
                                                } else {
                                                    "${wholesaleEval.eligibleItems.size} producto(s) califican · -${Formatters.usd(wholesaleEval.totalSavingsUsd)}"
                                                },
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                color = if (wholesaleAppliedCount > 0) SageSuccess else DeepGraphite
                                            )
                                        }
                                    }
                                    if (wholesaleAppliedCount > 0) {
                                        TextButton(
                                            onClick = onClearWholesaleDiscount,
                                            modifier = Modifier.testTag("clear_wholesale_button")
                                        ) {
                                            Text("QUITAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = WarmTerracotta)
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                val res = onApplyWholesaleDiscount()
                                                if (res.hasEligible) isWholesaleCustomer = true
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = DeepGraphite,
                                                contentColor = ChampagneBronze
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.height(48.dp).testTag("apply_wholesale_button")
                                        ) {
                                            Text("APLICAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                        }
                                    }
                                }

                                HorizontalDivider(color = BorderSoft)

                                wholesaleEval.eligibleItems.forEach { b ->
                                    val unitCross = CrossRateCalculator.calculate(b.wholesaleUnitUsd, safeBcv, safeBinance)
                                    Surface(
                                        color = SurfaceCream,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, SageSuccess.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${b.productName} (${b.quantity}u.)",
                                                    fontFamily = FredokaFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 15.sp,
                                                    color = DeepGraphite,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                )
                                                Surface(
                                                    color = SageTint,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = if (isBsSelected) {
                                                            "${Formatters.bs(unitCross.bsAtBinance)} c/u"
                                                        } else {
                                                            "${Formatters.usd(b.wholesaleUnitUsd)} c/u"
                                                        },
                                                        fontFamily = FredokaFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp,
                                                        color = SageSuccess,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "Ahorro: -${Formatters.usd(b.savingsUsd)}",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.5.sp,
                                                color = StoneGray
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    color = SurfaceCream,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, BorderSoft),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "SUBTOTAL AL MAYOR",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = StoneGray
                                        )
                                        Text(
                                            text = if (isBsSelected) {
                                                Formatters.bs(wSubCross.bsAtBinance)
                                            } else {
                                                Formatters.usd(wholesaleEval.totalSubtotalUsd)
                                            },
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            color = DeepGraphite
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Optional divisa discount toggle (when eligible & wholesale isn't already applied)
                    if (canOfferDivisaDiscount) {
                        Surface(
                            color = if (applyDivisaDiscount) SageTint else SurfaceCream,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (applyDivisaDiscount) SageSuccess.copy(alpha = 0.45f) else BorderSoft
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("divisa_discount_badge")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = if (applyDivisaDiscount) {
                                            "✓ Descuento en divisa aplicado"
                                        } else {
                                            "Descuento en divisa disponible"
                                        },
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = if (applyDivisaDiscount) SageSuccess else DeepGraphite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "-${Formatters.usd(cart.divisaSavingsTotalUsd)}",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (applyDivisaDiscount) SageSuccess else StoneGray
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val nextApply = !applyDivisaDiscount
                                        applyDivisaDiscount = nextApply
                                        if (payments.isEmpty() && paymentAmountText.isNotBlank()) {
                                            val nextDiscount = if (nextApply) cart.divisaSavingsTotalUsd else 0.0
                                            val nextTotalUsd = (baseTotalUsd - nextDiscount).coerceAtLeast(0.0)
                                            val defaultAmt = if (selectedMethod.isUsd) nextTotalUsd else nextTotalUsd * bsConversionRate
                                            paymentAmountText = if (defaultAmt > 0.009) String.format(java.util.Locale.US, "%.2f", defaultAmt) else ""
                                        }
                                    },
                                    modifier = Modifier.testTag("toggle_divisa_discount_button")
                                ) {
                                    Text(
                                        text = if (applyDivisaDiscount) "QUITAR" else "APLICAR",
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (applyDivisaDiscount) WarmTerracotta else SageSuccess
                                    )
                                }
                            }
                        }
                    }

                    // Clean, minimalist IUNCI Total Hero Card (no visible formulas or technical labels)
                    Surface(
                        color = DeepGraphite,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_total_hero_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isBsSelected) "TOTAL EN BOLÍVARES" else "TOTAL A COBRAR",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                letterSpacing = 0.6.sp,
                                color = ChampagneBronze
                            )
                            Text(
                                text = if (isBsSelected) Formatters.bs(totalBs) else Formatters.usd(totalUsd),
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 34.sp,
                                color = SurfaceCream,
                                modifier = Modifier.testTag("checkout_hero_primary_amount")
                            )
                            when {
                                isBsSelected -> {
                                    Text(
                                        text = "En dólares (BCV): ${Formatters.usd(totalCross.equivBcvFromBinanceUsd)}",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.5.sp,
                                        color = ChampagneBronze.copy(alpha = 0.92f),
                                        modifier = Modifier.testTag("checkout_hero_secondary_amount")
                                    )
                                }
                                selectedMethod == PaymentMethod.ZELLE_BINANCE -> {
                                    Text(
                                        text = "Equivalencia aplicada: ${Formatters.usd(totalUsd)} USDT",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.5.sp,
                                        color = ChampagneBronze.copy(alpha = 0.92f),
                                        modifier = Modifier.testTag("checkout_hero_secondary_amount")
                                    )
                                }
                            }
                        }
                    }

                    // Clean payment method chips (all 6 existing methods intact, 3 top summary cards removed)
                    Text("MÉTODO DE PAGO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = DeepGraphite)
                    val selectMethodAction: (PaymentMethod) -> Unit = { method ->
                        selectedMethod = method
                        if (method.isCredit && customerName.trim().equals(quickCustomerLabel, ignoreCase = true)) {
                            customerName = ""
                        }
                        val nextRemainingUsd = if (payments.isEmpty()) {
                            val nextEligible = method == PaymentMethod.EFECTIVO_USD || method == PaymentMethod.ZELLE_BINANCE
                            val nextDiscount = if (applyDivisaDiscount && nextEligible && appliedWholesaleSavingsUsd <= 0.009) {
                                cart.divisaSavingsTotalUsd
                            } else 0.0
                            (baseTotalUsd - nextDiscount).coerceAtLeast(0.0)
                        } else {
                            remainingUsd
                        }
                        val defaultAmt = if (method.isUsd) nextRemainingUsd else nextRemainingUsd * bsConversionRate
                        paymentAmountText = if (defaultAmt > 0.009) String.format(java.util.Locale.US, "%.2f", defaultAmt) else ""
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = selectedMethod == method,
                                onClick = { selectMethodAction(method) },
                                label = {
                                    Text(
                                        method.label,
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (method.isCredit) WarmTerracotta else DeepGraphite,
                                    selectedLabelColor = SurfaceCream,
                                    containerColor = SurfaceCream,
                                    labelColor = DeepGraphite
                                ),
                                modifier = Modifier.testTag("pay_method_${method.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = paymentAmountText,
                            onValueChange = { paymentAmountText = it },
                            label = { Text(if (selectedMethod.isUsd) "Monto USD ($)" else "Monto Bs.") },
                            placeholder = {
                                val sugg = if (selectedMethod.isUsd) remainingUsd else remainingUsd * bsConversionRate
                                Text(String.format(java.util.Locale.US, "%.2f", sugg))
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("payment_amount_input")
                        )
                        if (!selectedMethod.isCash && !selectedMethod.isCredit) {
                            OutlinedTextField(
                                value = paymentRefText,
                                onValueChange = { paymentRefText = it },
                                label = { Text("Ref.") },
                                singleLine = true,
                                modifier = Modifier.width(105.dp)
                            )
                        }
                        Button(
                            onClick = {
                                val fallback = if (selectedMethod.isUsd) remainingUsd else remainingUsd * bsConversionRate
                                val amt = paymentAmountText.replace(",", ".").toDoubleOrNull() ?: fallback
                                if (amt > 0.0) {
                                    if (selectedMethod.isCredit && customerName.trim().equals(quickCustomerLabel, ignoreCase = true)) {
                                        customerName = ""
                                    }
                                    val eqUsd = if (selectedMethod.isUsd) amt else amt / bsConversionRate
                                    payments.add(
                                        PaymentEntry(
                                            method = selectedMethod,
                                            amountOriginal = amt,
                                            amountUsdEquivalent = eqUsd,
                                            reference = paymentRefText.trim()
                                        )
                                    )
                                    paymentAmountText = ""
                                    paymentRefText = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite),
                            modifier = Modifier.height(56.dp).testTag("add_payment_entry_button")
                        ) {
                            Text("SUMAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    // Clean silent reconversion readout only when relevant (never for plain Efectivo USD)
                    val typedAmt = paymentAmountText.replace(",", ".").toDoubleOrNull()
                    if (typedAmt != null && typedAmt > 0.0) {
                        val appliedLine = when {
                            isBsSelected -> "Equiv. aplicada: ${Formatters.usd(typedAmt / bsConversionRate)}"
                            selectedMethod == PaymentMethod.ZELLE_BINANCE -> "Equiv. aplicada: ${Formatters.usd(typedAmt)} USDT"
                            else -> null
                        }
                        if (appliedLine != null) {
                            Text(
                                text = appliedLine,
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = ChampagneBronze
                            )
                        }
                    }

                    if (payments.isEmpty() && totalUsd > 0) {
                        OutlinedButton(
                            onClick = {
                                if (selectedMethod.isCredit && customerName.trim().equals(quickCustomerLabel, ignoreCase = true)) {
                                    customerName = ""
                                }
                                val orig = if (selectedMethod.isUsd) totalUsd else totalBs
                                payments.add(PaymentEntry(selectedMethod, orig, totalUsd))
                            },
                            border = BorderStroke(1.5.dp, ChampagneBronze),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("quick_exact_pay_button")
                        ) {
                            val quickAmt = if (selectedMethod.isUsd) Formatters.usd(totalUsd) else Formatters.bs(totalBs)
                            Text(
                                "COBRAR EXACTO · ${selectedMethod.label.uppercase()} ($quickAmt)",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = DeepGraphite
                            )
                        }
                    }

                    if (payments.isNotEmpty()) {
                        Surface(
                            color = SurfaceCream,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BorderSoft)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                payments.forEachIndexed { i, p ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val orig = if (p.method.isUsd) Formatters.usd(p.amountOriginal) else Formatters.bs(p.amountOriginal)
                                        Text(
                                            text = "${p.method.label}: $orig" + if (p.reference.isNotBlank()) " (${p.reference})" else "",
                                            fontFamily = FredokaFamily,
                                            fontSize = 13.sp,
                                            color = if (p.method.isCredit) WarmTerracotta else DeepGraphite
                                        )
                                        IconButton(onClick = { payments.removeAt(i) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar pago", tint = WarmTerracotta, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Remaining / Change Calculator
                    Surface(
                        color = if (remainingUsd > 0.01) TerracottaTint else SageTint,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (remainingUsd > 0.01) {
                                Text("FALTA POR COBRAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = WarmTerracotta)
                                Text(
                                    "${Formatters.usd(remainingUsd)}  ·  ${Formatters.bs(remainingUsd * bsConversionRate)}",
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.5.sp,
                                    color = WarmTerracotta
                                )
                            } else {
                                Text(if (overpaidUsd > 0.01) "VUELTO EXACTO" else "CUENTA CUBIERTA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = SageSuccess)
                                Text(
                                    "${Formatters.usd(overpaidUsd)}  ·  ${Formatters.bs(overpaidUsd * bsConversionRate)}",
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.5.sp,
                                    color = SageSuccess
                                )
                            }
                        }
                    }

                    // Customer details + quick saved customer picker + wholesale toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (hasFiado) "DATOS DEL CLIENTE (OBLIGATORIO PARA FIADO)" else "DATOS DEL CLIENTE",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = if (hasFiado) WarmTerracotta else StoneGray
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Mayorista",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = if (isWholesaleCustomer) SageSuccess else StoneGray
                            )
                            Switch(
                                checked = isWholesaleCustomer,
                                onCheckedChange = { isWholesaleCustomer = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = SurfaceCream,
                                    checkedTrackColor = SageSuccess
                                ),
                                modifier = Modifier.testTag("checkout_wholesale_customer_switch")
                            )
                        }
                    }

                    val matchedOpenFiado = remember(customerName, customerCedula, openFiadoAccounts) {
                        if (customerName.trim().isBlank() || customerName.trim().equals(quickCustomerLabel, ignoreCase = true)) {
                            null
                        } else {
                            openFiadoAccounts.firstOrNull { fwp ->
                                CustomerKeyUtils.matches(
                                    fwp.account.customerName,
                                    fwp.account.customerCedula,
                                    customerName,
                                    customerCedula
                                )
                            }
                        }
                    }
                    val fiadoMatchesByQuery = remember(customerName, openFiadoAccounts) {
                        val q = CustomerKeyUtils.normalizeName(customerName)
                        if (q.isEmpty() || customerName.trim().equals(quickCustomerLabel, ignoreCase = true)) emptyList()
                        else openFiadoAccounts.filter { fwp ->
                            val n = CustomerKeyUtils.normalizeName(fwp.account.customerName)
                            n.contains(q) && n != q
                        }.take(5)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = isQuickCustomerName,
                            onClick = {
                                customerName = quickCustomerLabel
                                customerCedula = ""
                                customerPhone = ""
                                isWholesaleCustomer = false
                            },
                            label = {
                                Text(
                                    text = quickCustomerLabel,
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepGraphite,
                                selectedLabelColor = ChampagneBronze,
                                containerColor = SurfaceCream,
                                labelColor = DeepGraphite
                            ),
                            modifier = Modifier.testTag("checkout_quick_customer_chip")
                        )
                    }

                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Nombre") },
                        placeholder = {
                            if (fiadoNeedsRealName) {
                                Text("Escribe el nombre real del cliente")
                            }
                        },
                        supportingText = if (fiadoNeedsRealName && (customerName.trim().isBlank() || isQuickCustomerName)) {
                            {
                                Text(
                                    text = "Para registrar un Fiado (Crédito), escribe el nombre real del cliente.",
                                    color = WarmTerracotta,
                                    fontFamily = FredokaFamily,
                                    fontSize = 11.sp
                                )
                            }
                        } else null,
                        isError = fiadoNeedsRealName && (customerName.trim().isBlank() || isQuickCustomerName),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_customer_name")
                    )

                    if (fiadoMatchesByQuery.isNotEmpty()) {
                        Surface(
                            color = SurfaceCream,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, WarmTerracotta.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                fiadoMatchesByQuery.forEach { fwp ->
                                    val acc = fwp.account
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                customerName = acc.customerName
                                                customerCedula = acc.customerCedula
                                                customerPhone = acc.customerPhone
                                            }
                                            .padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = acc.customerName,
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = DeepGraphite
                                        )
                                        Text(
                                            text = "Debe ${Formatters.usd(acc.balanceUsd)} · Unificar",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = WarmTerracotta
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (hasFiado && matchedOpenFiado != null) {
                        val addedFiadoUsd = payments.filter { it.method.isCredit }.sumOf { it.amountUsdEquivalent }
                        val newTotalDebt = matchedOpenFiado.account.balanceUsd + addedFiadoUsd
                        Surface(
                            color = TerracottaTint,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, WarmTerracotta.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("fiado_unify_banner")
                        ) {
                            Text(
                                text = "Se unificará con la cuenta abierta de ${matchedOpenFiado.account.customerName}: ${Formatters.usd(matchedOpenFiado.account.balanceUsd)} + ${Formatters.usd(addedFiadoUsd)} = ${Formatters.usd(newTotalDebt)}",
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = WarmTerracotta,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customerCedula,
                            onValueChange = { customerCedula = it },
                            label = { Text("Cédula") },
                            placeholder = { Text("V-12345678") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("checkout_customer_cedula")
                        )
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { customerPhone = it },
                            label = { Text("WhatsApp") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("checkout_customer_phone")
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Nota de entrega (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            onUpdateCustomer(customerName, customerCedula, customerPhone, notes)
                            onOpenDeliveryQuote()
                        },
                        border = BorderStroke(1.dp, DeepGraphite),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(52.dp).testTag("checkout_delivery_quote_button")
                    ) {
                        Icon(Icons.Outlined.LocalShipping, contentDescription = "Cotizar para delivery", tint = DeepGraphite, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("DELIVERY", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = DeepGraphite)
                    }
                    Button(
                        onClick = {
                            onUpdateCustomer(customerName, customerCedula, customerPhone, notes)
                            onConfirmSale(
                                payments.toList(),
                                overpaidUsd,
                                overpaidUsd * bsConversionRate,
                                customerName,
                                customerCedula,
                                customerPhone,
                                notes,
                                isWholesaleCustomer,
                                applyDivisaDiscount && canOfferDivisaDiscount
                            )
                        },
                        enabled = canFinalize,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneBronze,
                            contentColor = DeepGraphite,
                            disabledContainerColor = BorderSoft
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(56.dp).testTag("finalize_sale_button")
                    ) {
                        Text(
                            text = if (!fiadoValid) "INGRESA NOMBRE PARA FIADO" else "FINALIZAR VENTA",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        EditCartItemDialog(
            item = item,
            onDismiss = { editingItem = null },
            onSave = { qty, disc, isPct ->
                onUpdateItemQty(item.key, qty)
                onUpdateItemDiscount(item.key, disc, isPct)
                editingItem = null
            }
        )
    }
}

@Composable
private fun EditCartItemDialog(
    item: CartItem,
    onDismiss: () -> Unit,
    onSave: (Double, Double, Boolean) -> Unit
) {
    var qtyText by remember { mutableStateOf(Formatters.qty(item.quantity)) }
    var discText by remember { mutableStateOf(if (item.discountValue > 0) item.discountValue.toString() else "") }
    var isPct by remember { mutableStateOf(item.discountIsPercent) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = SurfaceCream,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, BorderSoft)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(item.productName, style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Cantidad") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = discText,
                        onValueChange = { discText = it },
                        label = { Text(if (isPct) "Descuento (%)" else "Descuento ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(selected = !isPct, onClick = { isPct = false }, label = { Text("$") })
                    FilterChip(selected = isPct, onClick = { isPct = true }, label = { Text("%") })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("CANCELAR", color = StoneGray) }
                    Button(
                        onClick = {
                            val q = qtyText.replace(",", ".").toDoubleOrNull() ?: item.quantity
                            val d = discText.replace(",", ".").toDoubleOrNull() ?: 0.0
                            onSave(q, d, isPct)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite)
                    ) {
                        Text("APLICAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
