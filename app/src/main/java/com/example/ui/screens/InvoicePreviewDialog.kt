package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.InvoiceReceiptHelper
import com.example.data.InvoiceWithItems
import com.example.data.RefundStatus
import com.example.data.RefundWithItems
import com.example.data.StoreSettings
import com.example.ui.components.AlionShopLogo
import com.example.ui.components.StoreLogoPreview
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
import com.example.utils.ShareUtils

@Composable
fun InvoicePreviewDialog(
    invoiceWithItems: InvoiceWithItems,
    settings: StoreSettings,
    invoiceRefunds: List<RefundWithItems> = emptyList(),
    onRequestRefund: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isThermal by remember { mutableStateOf(true) }
    val inv = invoiceWithItems.invoice
    val isFullyRefunded = inv.refundStatus == RefundStatus.FULL.name
    val isPartiallyRefunded = inv.refundStatus == RefundStatus.PARTIAL.name
    val hasFiadoPending = inv.fiadoBalanceUsd > 0.009 || invoiceWithItems.payments.any { it.method.isCredit }
    val pendingUsd = if (inv.fiadoBalanceUsd > 0.009) {
        inv.fiadoBalanceUsd
    } else {
        invoiceWithItems.payments.filter { it.method.isCredit }.sumOf { it.amountUsdEquivalent }
    }
    val showPendingBadge = hasFiadoPending && pendingUsd > 0.009
    val receiptPricing = remember(invoiceWithItems, settings.bcvRate, settings.binanceRate) {
        InvoiceReceiptHelper.compute(invoiceWithItems, settings.bcvRate, settings.binanceRate)
    }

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
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 760.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Comprobante ${inv.invoiceNumber}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = DeepGraphite
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_invoice_preview")) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar vista previa", tint = DeepGraphite)
                    }
                }

                // Switch between Thermal (58/80mm) & Letter/PDF format
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isThermal,
                        onClick = { isThermal = true },
                        label = {
                            Text("TICKET TÉRMICO 58/80MM", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepGraphite,
                            selectedLabelColor = SurfaceCream
                        ),
                        modifier = Modifier.testTag("format_thermal_chip")
                    )
                    FilterChip(
                        selected = !isThermal,
                        onClick = { isThermal = false },
                        label = {
                            Text("CARTA / PDF", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepGraphite,
                            selectedLabelColor = SurfaceCream
                        ),
                        modifier = Modifier.testTag("format_letter_chip")
                    )
                }

                // Scrollable Receipt Preview
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Surface(
                        color = if (isThermal) Color.White else SurfaceCream,
                        shape = RoundedCornerShape(if (isThermal) 6.dp else 16.dp),
                        border = BorderStroke(
                            width = if (isThermal) 1.dp else 2.dp,
                            color = if (isThermal) StoneGray.copy(alpha = 0.45f) else ChampagneBronze
                        ),
                        modifier = Modifier.fillMaxWidth(if (isThermal) 0.9f else 1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(if (isThermal) 16.dp else 20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Store Logo & Header
                            if (settings.logoUri.isNotBlank()) {
                                StoreLogoPreview(logoUri = settings.logoUri, storeName = settings.storeName, size = 56.dp)
                            } else {
                                AlionShopLogo(compact = isThermal)
                            }
                            if (!settings.storeName.equals("AlionShop", ignoreCase = true) || settings.logoUri.isNotBlank()) {
                                Text(
                                    text = settings.storeName,
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = DeepGraphite,
                                    textAlign = TextAlign.Center
                                )
                            }
                            val displayEmail = settings.email.trim().ifBlank { StoreSettings.DEFAULT_EMAIL }
                            Text(
                                text = "RIF: ${settings.rif}\n${settings.address}\n${settings.phone}  ·  $displayEmail",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 10.sp,
                                color = StoneGray,
                                textAlign = TextAlign.Center,
                                lineHeight = 14.sp
                            )
                            Surface(
                                color = if (showPendingBadge) TerracottaTint else SageTint,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, if (showPendingBadge) WarmTerracotta else SageSuccess)
                            ) {
                                Text(
                                    text = if (showPendingBadge) "SALDO PENDIENTE" else "PAGADO",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.8.sp,
                                    color = if (showPendingBadge) WarmTerracotta else SageSuccess,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }

                            HorizontalDivider(color = ChampagneBronze.copy(alpha = 0.5f), thickness = 1.dp)

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "N° ${inv.invoiceNumber}",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = DeepGraphite
                                )
                                Text(
                                    text = Formatters.dateTime(inv.timestamp),
                                    fontFamily = ChakraPetchFamily,
                                    fontSize = 10.sp,
                                    color = StoneGray
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Cliente: ${inv.customerName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = DeepGraphite
                                    )
                                    if (inv.customerCedula.isNotBlank()) {
                                        Text(
                                            text = "C.I.: ${inv.customerCedula}",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 10.sp,
                                            color = StoneGray
                                        )
                                    }
                                }
                                if (!receiptPricing.isBsOnlyPayment) {
                                    Text(
                                        text = "Tasa BCV: ${Formatters.rate(receiptPricing.bcvRate)}",
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        color = ChampagneBronze
                                    )
                                }
                            }

                            HorizontalDivider(color = BorderSoft, thickness = 1.dp)

                            // Line Items (products only, cleanly spaced)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                receiptPricing.productItems.forEach { item ->
                                    val lineTotalUsd = InvoiceReceiptHelper.round2(
                                        (item.unitPriceUsd * item.quantity - item.itemDiscountUsd).coerceAtLeast(0.0)
                                    )
                                    val itemUnitBs = receiptPricing.itemUnitBs(
                                        Formatters.invoiceItemUnitPriceUsd(item.productName, item.unitPriceUsd)
                                    )
                                    val lineTotalBs = receiptPricing.itemLineBs(lineTotalUsd)
                                    val colorSuffix = item.colorName?.takeIf { it.isNotBlank() && it != "Servicio" }?.let { " [$it]" } ?: ""
                                    val qtyLabel = Formatters.invoiceItemQtyLabel(item.productName, item.quantity)
                                    val detail = if (receiptPricing.isBsOnlyPayment) {
                                        val setSuffix = if (Formatters.isIndividualSetPiece(item.productName)) " (${Formatters.qty(item.quantity)} set)" else ""
                                        val itemDiscBs = InvoiceReceiptHelper.round2(item.itemDiscountUsd * receiptPricing.binanceRate)
                                        buildString {
                                            append("${Formatters.bs(itemUnitBs)} c/u$setSuffix")
                                            if (itemDiscBs > 0.009) append(" · Desc -${Formatters.bs(itemDiscBs)}")
                                        }
                                    } else {
                                        buildString {
                                            append(Formatters.invoiceItemPriceDetail(item.productName, item.unitPriceUsd, item.quantity))
                                            if (item.itemDiscountUsd > 0.009) {
                                                append(" · Desc -${Formatters.usd(InvoiceReceiptHelper.round2(item.itemDiscountUsd))}")
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Text(
                                                text = "$qtyLabel ${item.productName}$colorSuffix",
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 13.sp,
                                                color = DeepGraphite,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                                            )
                                            Text(
                                                text = if (receiptPricing.isBsOnlyPayment) Formatters.bs(lineTotalBs) else Formatters.usd(lineTotalUsd),
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                color = DeepGraphite,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        Text(
                                            text = detail,
                                            fontFamily = ChakraPetchFamily,
                                            fontSize = 10.sp,
                                            color = StoneGray
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = ChampagneBronze.copy(alpha = 0.5f), thickness = 1.dp)

                            if (inv.isWholesale) {
                                Surface(
                                    color = BronzeTint,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "VENTA MAYORISTA",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = DeepGraphite
                                        )
                                        if (inv.wholesaleSavingsUsd > 0.009) {
                                            val savedStr = if (receiptPricing.isBsOnlyPayment) {
                                                Formatters.bs(InvoiceReceiptHelper.round2(inv.wholesaleSavingsUsd * receiptPricing.binanceRate))
                                            } else {
                                                Formatters.usd(InvoiceReceiptHelper.round2(inv.wholesaleSavingsUsd))
                                            }
                                            Text(
                                                "Ahorro -$savedStr",
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = SageSuccess
                                            )
                                        }
                                    }
                                }
                            }

                            if (!receiptPricing.isBsOnlyPayment && inv.discountUsd > 0.009) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Descuento", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                                    Text(
                                        "-${Formatters.usd(InvoiceReceiptHelper.round2(inv.discountUsd))}",
                                        fontFamily = FredokaFamily,
                                        color = WarmTerracotta
                                    )
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Subtotal", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                                Text(
                                    text = if (receiptPricing.isBsOnlyPayment) {
                                        Formatters.bs(receiptPricing.productsSubtotalBs)
                                    } else {
                                        Formatters.usd(receiptPricing.productsSubtotalUsd)
                                    },
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Medium,
                                    color = DeepGraphite,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            if (receiptPricing.hasDeliveryLine) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = receiptPricing.deliveryLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (receiptPricing.isFreeDelivery) SageSuccess else StoneGray
                                    )
                                    Text(
                                        text = if (receiptPricing.isBsOnlyPayment) {
                                            Formatters.bs(receiptPricing.deliveryCostBs)
                                        } else {
                                            Formatters.usd(receiptPricing.deliveryCostUsd)
                                        },
                                        fontFamily = FredokaFamily,
                                        fontWeight = if (receiptPricing.isFreeDelivery) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (receiptPricing.isFreeDelivery) SageSuccess else DeepGraphite,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            if (receiptPricing.isBsOnlyPayment) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                                    Text("TOTAL BS", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = DeepGraphite)
                                    Text(
                                        Formatters.bs(receiptPricing.totalBsForBsPayment),
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 23.sp,
                                        color = DeepGraphite
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                                    Text("Total en dólares", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                                    Text(
                                        Formatters.usd(receiptPricing.totalUsdAtBcvForBsPayment),
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Medium,
                                        color = StoneGray,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else {
                                if (receiptPricing.hasDivisaDiscount) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Precio de referencia", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                                        Text(Formatters.usd(receiptPricing.referenceUsd), fontFamily = FredokaFamily, color = StoneGray)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Descuento por pago en divisa", style = MaterialTheme.typography.bodyMedium, color = SageSuccess)
                                        Text("-${Formatters.usd(receiptPricing.divisaDiscountUsd)}", fontFamily = FredokaFamily, fontWeight = FontWeight.SemiBold, color = SageSuccess)
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                                    Text("TOTAL USD", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = DeepGraphite)
                                    Text(Formatters.usd(receiptPricing.finalTotalUsd), fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 23.sp, color = DeepGraphite)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                                    Text("TOTAL BS. (BCV)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = StoneGray)
                                    Text(Formatters.bs(receiptPricing.totalBsAtBcv), fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ChampagneBronze)
                                }
                            }

                            HorizontalDivider(color = BorderSoft, thickness = 1.dp)

                            // Payment Breakdown
                            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("DESGLOSE DE PAGOS", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = StoneGray)
                                invoiceWithItems.payments.forEach { p ->
                                    val amtRounded = InvoiceReceiptHelper.round2(p.amountOriginal)
                                    val orig = if (p.method.isUsd) Formatters.usd(amtRounded) else Formatters.bs(amtRounded)
                                    val ref = if (p.reference.isNotBlank()) " · Ref ${p.reference}" else ""
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${p.method.label}$ref", fontFamily = FredokaFamily, fontSize = 12.sp, color = DeepGraphite)
                                        Text(orig, fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = DeepGraphite)
                                    }
                                }
                                if (receiptPricing.isBsOnlyPayment) {
                                    if (inv.changeBs > 0.009) {
                                        Text(
                                            text = "Vuelto entregado: ${Formatters.bs(InvoiceReceiptHelper.round2(inv.changeBs))}",
                                            fontFamily = ChakraPetchFamily,
                                            fontSize = 10.sp,
                                            color = SageSuccess
                                        )
                                    }
                                } else if (inv.changeUsd > 0.009 || inv.changeBs > 0.009) {
                                    Text(
                                        text = "Vuelto entregado: ${Formatters.usd(InvoiceReceiptHelper.round2(inv.changeUsd))} (${Formatters.bs(InvoiceReceiptHelper.round2(inv.changeBs))})",
                                        fontFamily = ChakraPetchFamily,
                                        fontSize = 10.sp,
                                        color = SageSuccess
                                    )
                                }
                            }

                            if (showPendingBadge) {
                                Surface(
                                    color = TerracottaTint,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, WarmTerracotta.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "SALDO PENDIENTE: ${Formatters.usd(pendingUsd)} (${Formatters.bs(pendingUsd * receiptPricing.bcvRate)})",
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = WarmTerracotta,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            if (isFullyRefunded || isPartiallyRefunded || invoiceRefunds.isNotEmpty()) {
                                Surface(
                                    color = TerracottaTint,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, WarmTerracotta.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (isFullyRefunded) "VENTA REEMBOLSADA TOTALMENTE" else "REEMBOLSOS APLICADOS (-${Formatters.usd(inv.refundedUsd)})",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = WarmTerracotta
                                        )
                                        invoiceRefunds.forEach { rw ->
                                            val r = rw.refund
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${r.refundNumber} · ${rw.method.label} · ${Formatters.dateOnly(r.timestamp)}",
                                                    fontFamily = FredokaFamily,
                                                    fontSize = 11.sp,
                                                    color = DeepGraphite
                                                )
                                                Text(
                                                    text = "-${Formatters.usd(r.amountUsd)}",
                                                    fontFamily = ChakraPetchFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    color = WarmTerracotta
                                                )
                                            }
                                            if (r.reason.isNotBlank()) {
                                                Text(
                                                    text = "Motivo: ${r.reason}",
                                                    fontFamily = FredokaFamily,
                                                    fontSize = 10.sp,
                                                    color = StoneGray
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (inv.notes.isNotBlank()) {
                                Surface(color = BronzeTint, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "Nota: ${inv.notes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DeepGraphite,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(4.dp))
                            HorizontalDivider(color = ChampagneBronze.copy(alpha = 0.4f), thickness = 1.dp)
                            if (showPendingBadge) {
                                Surface(
                                    color = BronzeTint,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = settings.fiadoHookMessage.ifBlank { StoreSettings.DEFAULT_FIADO_HOOK_MESSAGE },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DeepGraphite,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = settings.thankYouMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StoneGray,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (settings.freeDeliveryEnabled && settings.freeDeliveryMinUsd > 0.0) {
                                Text(
                                    text = "Delivery gratis en compras desde $${settings.formatFreeDeliveryMin()}",
                                    fontFamily = ChakraPetchFamily,
                                    fontSize = 10.sp,
                                    color = StoneGray.copy(alpha = 0.85f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Action Buttons: Print, PNG, PDF
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { ShareUtils.printInvoiceHtml(context, invoiceWithItems, settings, isThermal) },
                        modifier = Modifier.weight(1.22f).testTag("print_invoice_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        border = BorderStroke(1.dp, DeepGraphite)
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, tint = DeepGraphite, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "IMPRIMIR",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = DeepGraphite,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = { ShareUtils.exportInvoiceAsPngAndShare(context, invoiceWithItems, settings, isThermal) },
                        modifier = Modifier.weight(1.08f).testTag("download_png_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        border = BorderStroke(1.dp, ChampagneBronze)
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "IMAGEN",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = DeepGraphite,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = { ShareUtils.exportInvoiceAsPdfAndShare(context, invoiceWithItems, settings, isThermal) },
                        modifier = Modifier.weight(0.85f).testTag("download_pdf_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        border = BorderStroke(1.dp, ChampagneBronze)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "PDF",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = DeepGraphite,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (onRequestRefund != null) {
                    OutlinedButton(
                        onClick = onRequestRefund,
                        enabled = !isFullyRefunded,
                        border = BorderStroke(1.dp, if (isFullyRefunded) BorderSoft else WarmTerracotta),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp).testTag("invoice_refund_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = null,
                            tint = if (isFullyRefunded) StoneGray else WarmTerracotta,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isFullyRefunded) "VENTA REEMBOLSADA TOTALMENTE" else "REEMBOLSO / DEVOLUCIÓN",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (isFullyRefunded) StoneGray else WarmTerracotta
                        )
                    }
                }

                Button(
                    onClick = {
                        ShareUtils.shareInvoiceImageToWhatsApp(context, invoiceWithItems, settings)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SageSuccess, contentColor = SurfaceCream),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_whatsapp_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ENVIAR POR WHATSAPP", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
