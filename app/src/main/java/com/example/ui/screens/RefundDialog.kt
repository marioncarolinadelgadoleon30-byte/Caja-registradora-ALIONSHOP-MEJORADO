package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Inventory2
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.InvoiceWithItems
import com.example.data.PaymentMethod
import com.example.data.RateType
import com.example.data.RefundStatus
import com.example.data.StoreSettings
import com.example.data.parseHexColor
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
import kotlin.math.round

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RefundDialog(
    invoiceWithItems: InvoiceWithItems,
    alreadyRefundedByItem: Map<Long, Double>,
    settings: StoreSettings,
    onDismiss: () -> Unit,
    onConfirm: (
        selectedQuantities: Map<Long, Double>,
        refundMethod: PaymentMethod,
        rateType: RateType,
        reason: String
    ) -> Unit
) {
    val inv = invoiceWithItems.invoice
    val initialRateType = remember(inv.rateType) {
        runCatching { RateType.valueOf(inv.rateType) }.getOrDefault(settings.defaultRateType)
    }
    var rateType by remember { mutableStateOf(initialRateType) }
    val rateValue = settings.rateFor(rateType)

    val defaultMethod = remember(invoiceWithItems) {
        when {
            inv.fiadoBalanceUsd > 0.009 -> PaymentMethod.FIADO
            invoiceWithItems.payments.isNotEmpty() -> invoiceWithItems.payments.first().method
            else -> PaymentMethod.EFECTIVO_USD
        }
    }
    var refundMethod by remember { mutableStateOf(defaultMethod) }
    var reason by remember { mutableStateOf("") }

    // Map invoiceItemId -> selected refund qty (starts at 0 for partial selection, or user taps "Todo")
    val selectedQty = remember(invoiceWithItems.invoice.id, alreadyRefundedByItem) {
        mutableStateMapOf<Long, Double>().apply {
            invoiceWithItems.items.forEach { item ->
                val maxLeft = (item.quantity - (alreadyRefundedByItem[item.id] ?: 0.0)).coerceAtLeast(0.0)
                if (maxLeft > 0.001) {
                    put(item.id, 0.0)
                }
            }
        }
    }

    val ratioToTotal = remember(inv) {
        if (inv.subtotalUsd > 0.009) (inv.totalUsd / inv.subtotalUsd).coerceIn(0.0, 1.0) else 1.0
    }

    val estimatedTotalUsd = remember(selectedQty.toMap(), inv, ratioToTotal) {
        var sum = 0.0
        invoiceWithItems.items.forEach { item ->
            val q = selectedQty[item.id] ?: 0.0
            if (q > 0.001 && item.quantity > 0.001) {
                val unitNet = ((item.unitPriceUsd * item.quantity - item.itemDiscountUsd).coerceAtLeast(0.0)) / item.quantity
                sum += round(unitNet * q * ratioToTotal * 100.0) / 100.0
            }
        }
        val maxInvLeft = (inv.totalUsd - inv.refundedUsd).coerceAtLeast(0.0)
        sum.coerceAtMost(maxInvLeft)
    }
    val estimatedTotalBs = estimatedTotalUsd * rateValue
    val totalSelectedItems = selectedQty.values.count { it > 0.001 }
    val hasRestorableProducts = invoiceWithItems.items.any { item ->
        !item.isManualService && (selectedQty[item.id] ?: 0.0) > 0.001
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
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .heightIn(max = 760.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, tint = WarmTerracotta, modifier = Modifier.size(22.dp))
                        Column {
                            Text("Reembolso / Devolución", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                            Text(
                                "${inv.invoiceNumber} · ${inv.customerName}",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = StoneGray
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar", tint = DeepGraphite)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "SELECCIONA ARTÍCULOS A DEVOLVER",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                        TextButton(
                            onClick = {
                                val allMax = invoiceWithItems.items.all { item ->
                                    val maxLeft = (item.quantity - (alreadyRefundedByItem[item.id] ?: 0.0)).coerceAtLeast(0.0)
                                    maxLeft <= 0.001 || (selectedQty[item.id] ?: 0.0) + 0.001 >= maxLeft
                                }
                                invoiceWithItems.items.forEach { item ->
                                    val maxLeft = (item.quantity - (alreadyRefundedByItem[item.id] ?: 0.0)).coerceAtLeast(0.0)
                                    if (maxLeft > 0.001) {
                                        selectedQty[item.id] = if (allMax) 0.0 else maxLeft
                                    }
                                }
                            },
                            modifier = Modifier.testTag("refund_select_all_button")
                        ) {
                            Text(
                                "DEVOLVER TODO",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = WarmTerracotta
                            )
                        }
                    }

                    // Line items selector
                    Surface(
                        color = SurfaceCream,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            invoiceWithItems.items.forEachIndexed { idx, item ->
                                if (idx > 0) HorizontalDivider(color = BorderSoft)
                                val already = alreadyRefundedByItem[item.id] ?: 0.0
                                val maxLeft = (item.quantity - already).coerceAtLeast(0.0)
                                val current = selectedQty[item.id] ?: 0.0
                                val isIndivSet = Formatters.isIndividualSetPiece(item.productName)
                                val step = if (isIndivSet || item.quantity % 1.0 != 0.0) 0.5 else 1.0
                                val unitDisplay = Formatters.invoiceItemUnitPriceUsd(item.productName, item.unitPriceUsd)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            if (!item.colorHex.isNullOrBlank() && item.colorName != "Servicio") {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(parseHexColor(item.colorHex))
                                                )
                                            }
                                            Text(
                                                text = item.productName,
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                color = if (maxLeft > 0.001) DeepGraphite else StoneGray,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val meta = buildString {
                                            if (!item.colorName.isNullOrBlank() && item.colorName != "Servicio") {
                                                append("${item.colorName} · ")
                                            }
                                            append("${Formatters.usd(unitDisplay)} c/u")
                                            if (isIndivSet) append(" (0.5 set)")
                                            append(" · Disp: ${Formatters.qty(maxLeft)}")
                                            if (already > 0.001) append(" (ya dev: ${Formatters.qty(already)})")
                                        }
                                        Text(
                                            text = meta,
                                            fontFamily = ChakraPetchFamily,
                                            fontSize = 10.sp,
                                            color = StoneGray
                                        )
                                    }

                                    if (maxLeft <= 0.001) {
                                        Surface(color = TerracottaTint, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                "DEVUELTO",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = WarmTerracotta,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    val next = (round((current - step) * 100.0) / 100.0).coerceAtLeast(0.0)
                                                    selectedQty[item.id] = next
                                                },
                                                enabled = current > 0.001
                                            ) {
                                                Icon(Icons.Outlined.Remove, contentDescription = "Restar", tint = DeepGraphite, modifier = Modifier.size(18.dp))
                                            }
                                            Text(
                                                text = Formatters.qty(current),
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = if (current > 0.001) WarmTerracotta else StoneGray
                                            )
                                            IconButton(
                                                onClick = {
                                                    val next = (round((current + step) * 100.0) / 100.0).coerceAtMost(maxLeft)
                                                    selectedQty[item.id] = next
                                                },
                                                enabled = current + 0.001 < maxLeft
                                            ) {
                                                Icon(Icons.Outlined.Add, contentDescription = "Sumar", tint = DeepGraphite, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (hasRestorableProducts) {
                        Surface(
                            color = SageTint,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = SageSuccess, modifier = Modifier.size(16.dp))
                                Text(
                                    "Las unidades seleccionadas regresarán automáticamente al stock (incluyendo color y 0.5 sets).",
                                    fontFamily = FredokaFamily,
                                    fontSize = 11.sp,
                                    color = SageSuccess
                                )
                            }
                        }
                    }

                    // Refund method selector
                    Text(
                        "MÉTODO DE DEVOLUCIÓN",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = StoneGray
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethod.entries.forEach { pm ->
                            val isFiado = pm.isCredit
                            FilterChip(
                                selected = refundMethod == pm,
                                onClick = { refundMethod = pm },
                                label = {
                                    Text(
                                        text = if (isFiado) "Descontar de Fiado" else pm.label,
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (isFiado) WarmTerracotta else ChampagneBronze,
                                    selectedLabelColor = if (isFiado) SurfaceCream else DeepGraphite
                                ),
                                modifier = Modifier.testTag("refund_method_${pm.name.lowercase()}")
                            )
                        }
                    }

                    // Rate selector
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RateType.entries.forEach { rt ->
                            FilterChip(
                                selected = rateType == rt,
                                onClick = { rateType = rt },
                                label = {
                                    Text(
                                        "${rt.label}: ${Formatters.rate(settings.rateFor(rt))}",
                                        fontFamily = ChakraPetchFamily,
                                        fontSize = 10.sp
                                    )
                                }
                            )
                        }
                    }

                    if (refundMethod.isCredit) {
                        Surface(
                            color = TerracottaTint,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Se descontará directamente del saldo pendiente de la cuenta Fiado de ${inv.customerName}.",
                                fontFamily = FredokaFamily,
                                fontSize = 11.sp,
                                color = WarmTerracotta,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Motivo de devolución (opcional)") },
                        placeholder = { Text("Ej. Cambio de modelo, defecto, error de cobro...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("refund_reason_input")
                    )

                    // Refund summary card
                    Surface(
                        color = DeepGraphite,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("TOTAL A REEMBOLSAR", fontFamily = ChakraPetchFamily, fontSize = 9.sp, color = StoneGray)
                                Text(
                                    Formatters.usd(estimatedTotalUsd),
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    color = SurfaceCream
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("EQUIVALENTE BS.", fontFamily = ChakraPetchFamily, fontSize = 9.sp, color = StoneGray)
                                Text(
                                    Formatters.bs(estimatedTotalBs),
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = ChampagneBronze
                                )
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, BorderSoft),
                        modifier = Modifier.weight(0.9f).height(48.dp)
                    ) {
                        Text("CANCELAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StoneGray)
                    }
                    Button(
                        onClick = {
                            val filtered = selectedQty.filterValues { it > 0.001 }.toMap()
                            if (filtered.isNotEmpty()) {
                                onConfirm(filtered, refundMethod, rateType, reason)
                            }
                        },
                        enabled = totalSelectedItems > 0 && estimatedTotalUsd > 0.001,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WarmTerracotta,
                            contentColor = SurfaceCream,
                            disabledContainerColor = BorderSoft
                        ),
                        modifier = Modifier.weight(1.4f).height(48.dp).testTag("confirm_refund_button")
                    ) {
                        Text(
                            text = "CONFIRMAR REEMBOLSO",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RefundSalePickerDialog(
    invoices: List<InvoiceWithItems>,
    onDismiss: () -> Unit,
    onSelectInvoice: (InvoiceWithItems) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val refundable = remember(invoices, query) {
        val q = query.trim()
        invoices
            .filter { it.invoice.refundStatus != RefundStatus.FULL.name }
            .filter {
                q.isEmpty() ||
                    it.invoice.invoiceNumber.contains(q, ignoreCase = true) ||
                    it.invoice.customerName.contains(q, ignoreCase = true) ||
                    it.items.any { item -> item.productName.contains(q, ignoreCase = true) }
            }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = WarmIvory,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, BorderSoft),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 28.dp)
                .heightIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Elegir Venta a Reembolsar", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar", tint = DeepGraphite)
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar #factura, cliente o producto...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = StoneGray) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SurfaceCream,
                        unfocusedContainerColor = SurfaceCream,
                        focusedBorderColor = ChampagneBronze,
                        unfocusedBorderColor = BorderSoft
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (refundable.isEmpty()) {
                        Text(
                            "No hay ventas disponibles para reembolsar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StoneGray,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    } else {
                        refundable.forEach { iwi ->
                            val inv = iwi.invoice
                            val isPartial = inv.refundStatus == RefundStatus.PARTIAL.name
                            Surface(
                                color = SurfaceCream,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, if (isPartial) WarmTerracotta.copy(alpha = 0.45f) else BorderSoft),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectInvoice(iwi) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(inv.invoiceNumber, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DeepGraphite)
                                            Text(inv.customerName, fontFamily = FredokaFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = DeepGraphite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(
                                            "${Formatters.dateTime(inv.timestamp)} · ${iwi.items.joinToString(", ") { it.productName }}",
                                            fontFamily = ChakraPetchFamily,
                                            fontSize = 10.sp,
                                            color = StoneGray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isPartial) {
                                            Text(
                                                "Reembolsado: -${Formatters.usd(inv.refundedUsd)}",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = WarmTerracotta
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        Formatters.usd((inv.totalUsd - inv.refundedUsd).coerceAtLeast(0.0)),
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = DeepGraphite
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
