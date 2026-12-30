package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FiadoAccountEntity
import com.example.data.FiadoChargeItem
import com.example.data.FiadoEntryType
import com.example.data.FiadoWithPayments
import com.example.data.PaymentEntry
import com.example.data.PaymentMethod
import com.example.data.RateType
import com.example.data.StoreSettings
import com.example.data.parseHexColor
import com.example.ui.components.SectionCard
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
fun FiadoScreen(
    fiadoAccounts: List<FiadoWithPayments>,
    settings: StoreSettings,
    onRegisterPayment: (FiadoAccountEntity, List<PaymentEntry>, RateType, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedBucket by remember { mutableStateOf("PENDIENTES") } // PENDIENTES, 0-7 días, 8-15 días, 16-30 días, +30 días, SALDADAS
    var detailAccountId by remember { mutableStateOf<Long?>(null) }
    var payingAccount by remember { mutableStateOf<FiadoWithPayments?>(null) }
    var prefillFullPay by remember { mutableStateOf(false) }

    val activeRate = settings.rateFor(settings.defaultRateType)
    val pendingList = remember(fiadoAccounts) { fiadoAccounts.filter { it.account.balanceUsd > 0.009 } }
    val totalPendingUsd = remember(pendingList) { pendingList.sumOf { it.account.balanceUsd } }

    val bucketCounts = remember(pendingList) {
        mapOf(
            "0-7 días" to pendingList.count { it.ageBucket == "0-7 días" },
            "8-15 días" to pendingList.count { it.ageBucket == "8-15 días" },
            "16-30 días" to pendingList.count { it.ageBucket == "16-30 días" },
            "+30 días" to pendingList.count { it.ageBucket == "+30 días" }
        )
    }

    val displayed = remember(fiadoAccounts, selectedBucket) {
        when (selectedBucket) {
            "PENDIENTES" -> fiadoAccounts.filter { it.account.balanceUsd > 0.009 }
            "SALDADAS" -> fiadoAccounts.filter { it.account.balanceUsd <= 0.009 }
            else -> fiadoAccounts.filter { it.account.balanceUsd > 0.009 && it.ageBucket == selectedBucket }
        }
    }

    val detailTarget = remember(fiadoAccounts, detailAccountId) {
        detailAccountId?.let { id -> fiadoAccounts.firstOrNull { it.account.id == id } }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Total Receivable Summary Header
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Fiado (Por Cobrar)", style = MaterialTheme.typography.headlineMedium, color = DeepGraphite)
            Surface(
                color = WarmTerracotta,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("TOTAL PENDIENTE", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = SurfaceCream.copy(alpha = 0.8f))
                        Text(Formatters.usd(totalPendingUsd), fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = SurfaceCream)
                        Text(Formatters.bs(totalPendingUsd * activeRate), fontFamily = FredokaFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = SurfaceCream.copy(alpha = 0.9f))
                    }
                    Surface(
                        color = SurfaceCream.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(pendingList.size.toString(), fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = SurfaceCream)
                            Text("CLIENTES", fontFamily = ChakraPetchFamily, fontSize = 9.sp, color = SurfaceCream)
                        }
                    }
                }
            }

            // Aging Filter Chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedBucket == "PENDIENTES",
                    onClick = { selectedBucket = "PENDIENTES" },
                    label = { Text("Pendientes (${pendingList.size})", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = DeepGraphite, selectedLabelColor = SurfaceCream)
                )
                listOf("0-7 días", "8-15 días", "16-30 días", "+30 días").forEach { bucket ->
                    FilterChip(
                        selected = selectedBucket == bucket,
                        onClick = { selectedBucket = bucket },
                        label = { Text("$bucket (${bucketCounts[bucket] ?: 0})", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WarmTerracotta,
                            selectedLabelColor = SurfaceCream,
                            containerColor = TerracottaTint,
                            labelColor = WarmTerracotta
                        )
                    )
                }
                FilterChip(
                    selected = selectedBucket == "SALDADAS",
                    onClick = { selectedBucket = "SALDADAS" },
                    label = { Text("Saldadas", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                )
            }
        }

        if (displayed.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = StoneGray.copy(alpha = 0.5f), modifier = Modifier.size(52.dp))
                    Text("Sin cuentas en esta categoría", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                    Text("Las ventas con pago \"Fiado\" se unifican por cliente aquí automáticamente.", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(displayed, key = { it.account.id }) { item ->
                    val acc = item.account
                    val isPaidOff = acc.balanceUsd <= 0.009
                    val totalItemsCount = remember(item.charges) {
                        item.charges.sumOf { ch -> FiadoChargeItem.listFromJson(ch.itemsJson).size }
                    }
                    SectionCard(
                        borderColor = if (isPaidOff) SageSuccess.copy(alpha = 0.4f) else WarmTerracotta.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { detailAccountId = acc.id }
                            .testTag("fiado_card_${acc.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(acc.customerName, fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = DeepGraphite)
                                        Surface(
                                            color = if (isPaidOff) SageTint else TerracottaTint,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (isPaidOff) "SALDADA" else "${item.ageBucket} · ${item.daysOld}d",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = if (isPaidOff) SageSuccess else WarmTerracotta,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Facturas: ${acc.invoiceNumber}",
                                            fontFamily = ChakraPetchFamily,
                                            fontSize = 10.sp,
                                            color = StoneGray
                                        )
                                        if (item.charges.size > 1) {
                                            Surface(color = BronzeTint, shape = RoundedCornerShape(5.dp)) {
                                                Text(
                                                    text = "${item.charges.size} COMPRAS",
                                                    fontFamily = ChakraPetchFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 8.sp,
                                                    color = DeepGraphite,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    val contactMeta = listOfNotNull(
                                        acc.customerCedula.takeIf { it.isNotBlank() }?.let { "C.I.: $it" },
                                        acc.customerPhone.takeIf { it.isNotBlank() }
                                    ).joinToString(" · ")
                                    if (contactMeta.isNotBlank()) {
                                        Text(contactMeta, fontFamily = ChakraPetchFamily, fontSize = 10.sp, color = StoneGray)
                                    }
                                    if (totalItemsCount > 0) {
                                        Text(
                                            text = "$totalItemsCount artículo(s) · Toca para ver detalle unificado",
                                            fontFamily = FredokaFamily,
                                            fontSize = 11.sp,
                                            color = ChampagneBronze
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.usd(acc.balanceUsd),
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                        color = if (isPaidOff) SageSuccess else WarmTerracotta
                                    )
                                    Text(
                                        text = Formatters.bs(acc.balanceUsd * activeRate),
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = StoneGray
                                    )
                                }
                            }

                            if (item.payments.isNotEmpty()) {
                                HorizontalDivider(color = BorderSoft)
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("ABONOS Y AJUSTES (${item.payments.size})", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = StoneGray)
                                    item.payments.take(3).forEach { pay ->
                                        val isRef = pay.entryType == FiadoEntryType.REEMBOLSO
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                text = (if (isRef) "Reembolso · " else "") + Formatters.dateOnly(pay.timestamp) + if (pay.note.isNotBlank()) " · ${pay.note}" else "",
                                                fontFamily = FredokaFamily,
                                                fontSize = 12.sp,
                                                color = if (isRef) WarmTerracotta else StoneGray,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "-${Formatters.usd(pay.amountUsd)}",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = if (isRef) WarmTerracotta else SageSuccess
                                            )
                                        }
                                    }
                                }
                            }

                            if (!isPaidOff) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            prefillFullPay = false
                                            payingAccount = item
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite, contentColor = SurfaceCream),
                                        modifier = Modifier.weight(1f).testTag("register_abono_button_${acc.id}")
                                    ) {
                                        Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("ABONAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            ShareUtils.shareFiadoImageToWhatsApp(context, item, settings)
                                        },
                                        border = BorderStroke(1.dp, SageSuccess),
                                        modifier = Modifier.weight(1f).testTag("collect_whatsapp_button_${acc.id}")
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = SageSuccess, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("COBRAR WA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = SageSuccess)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    detailTarget?.let { target ->
        FiadoAccountDetailDialog(
            fiado = target,
            settings = settings,
            onDismiss = { detailAccountId = null },
            onPartialPay = {
                prefillFullPay = false
                payingAccount = target
            },
            onSettleFull = {
                prefillFullPay = true
                payingAccount = target
            },
            onShareWa = {
                ShareUtils.shareFiadoImageToWhatsApp(context, target, settings)
            }
        )
    }

    payingAccount?.let { target ->
        FiadoPaymentDialog(
            fiado = target,
            settings = settings,
            prefillFullBalance = prefillFullPay,
            onDismiss = {
                payingAccount = null
                prefillFullPay = false
            },
            onConfirm = { payments, rateType, note ->
                onRegisterPayment(target.account, payments, rateType, note)
                payingAccount = null
                prefillFullPay = false
            }
        )
    }
}

@Composable
private fun FiadoAccountDetailDialog(
    fiado: FiadoWithPayments,
    settings: StoreSettings,
    onDismiss: () -> Unit,
    onPartialPay: () -> Unit,
    onSettleFull: () -> Unit,
    onShareWa: () -> Unit
) {
    val acc = fiado.account
    val isPaidOff = acc.balanceUsd <= 0.009
    val activeRate = settings.rateFor(settings.defaultRateType)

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(acc.customerName, style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                        Text(
                            text = buildString {
                                append("Cuenta unificada · ${fiado.charges.size.coerceAtLeast(1)} compra(s)")
                                if (acc.customerCedula.isNotBlank()) append(" · C.I. ${acc.customerCedula}")
                            },
                            fontFamily = ChakraPetchFamily,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar", tint = DeepGraphite)
                    }
                }

                // Summary banner
                Surface(
                    color = if (isPaidOff) SageSuccess else WarmTerracotta,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                if (isPaidOff) "CUENTA SALDADA" else "SALDO PENDIENTE TOTAL",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = SurfaceCream.copy(alpha = 0.85f)
                            )
                            Text(
                                Formatters.usd(acc.balanceUsd),
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = SurfaceCream
                            )
                            Text(
                                Formatters.bs(acc.balanceUsd * activeRate),
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = SurfaceCream.copy(alpha = 0.9f)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Deuda acum.: ${Formatters.usd(acc.initialDebtUsd)}",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 10.sp,
                                color = SurfaceCream.copy(alpha = 0.9f)
                            )
                            if (fiado.totalAbonosUsd > 0.009) {
                                Text(
                                    "Abonos: -${Formatters.usd(fiado.totalAbonosUsd)}",
                                    fontFamily = ChakraPetchFamily,
                                    fontSize = 10.sp,
                                    color = SurfaceCream
                                )
                            }
                            if (fiado.totalRefundsUsd > 0.009) {
                                Text(
                                    "Reembolsos: -${Formatters.usd(fiado.totalRefundsUsd)}",
                                    fontFamily = ChakraPetchFamily,
                                    fontSize = 10.sp,
                                    color = SurfaceCream
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "HISTORIAL UNIFICADO DE ARTÍCULOS",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = StoneGray
                    )

                    if (fiado.charges.isEmpty()) {
                        Surface(
                            color = SurfaceCream,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BorderSoft),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Factura ${acc.invoiceNumber}", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DeepGraphite)
                                Text(
                                    "${Formatters.dateTime(acc.createdAt)} · Deuda inicial ${Formatters.usd(acc.initialDebtUsd)}",
                                    fontFamily = FredokaFamily,
                                    fontSize = 12.sp,
                                    color = StoneGray
                                )
                            }
                        }
                    } else {
                        fiado.charges.forEach { charge ->
                            val items = remember(charge.itemsJson) { FiadoChargeItem.listFromJson(charge.itemsJson) }
                            Surface(
                                color = SurfaceCream,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BorderSoft),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(15.dp))
                                            Text(
                                                "${charge.invoiceNumber} · ${Formatters.dateOnly(charge.timestamp)}",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = DeepGraphite
                                            )
                                        }
                                        Text(
                                            text = "+${Formatters.usd(charge.amountUsd)}",
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = WarmTerracotta
                                        )
                                    }
                                    if (items.isNotEmpty()) {
                                        HorizontalDivider(color = BorderSoft)
                                        items.forEach { ci ->
                                            val unitUsd = Formatters.invoiceItemUnitPriceUsd(ci.productName, ci.unitPriceUsd)
                                            val qtyLbl = Formatters.invoiceItemQtyLabel(ci.productName, ci.quantity)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    if (!ci.colorHex.isNullOrBlank() && ci.colorName != "Servicio") {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(9.dp)
                                                                .clip(CircleShape)
                                                                .background(parseHexColor(ci.colorHex))
                                                        )
                                                    }
                                                    Column {
                                                        val colorTxt = ci.colorName?.takeIf { it.isNotBlank() && it != "Servicio" }?.let { " [$it]" } ?: ""
                                                        Text(
                                                            text = "$qtyLbl ${ci.productName}$colorTxt",
                                                            fontFamily = FredokaFamily,
                                                            fontWeight = FontWeight.Medium,
                                                            fontSize = 13.sp,
                                                            color = DeepGraphite
                                                        )
                                                        Text(
                                                            text = "Unit: ${Formatters.usd(unitUsd)} · ${Formatters.dateTime(charge.timestamp)}",
                                                            fontFamily = ChakraPetchFamily,
                                                            fontSize = 9.sp,
                                                            color = StoneGray
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = Formatters.usd(ci.lineTotalUsd),
                                                    fontFamily = FredokaFamily,
                                                    fontWeight = FontWeight.SemiBold,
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

                    // Payments & refunds history
                    Text(
                        "ABONOS Y REEMBOLSOS (${fiado.payments.size})",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = StoneGray
                    )
                    if (fiado.payments.isEmpty()) {
                        Text(
                            "Aún no se han registrado abonos en esta cuenta.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StoneGray
                        )
                    } else {
                        Surface(
                            color = SurfaceCream,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BorderSoft),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                fiado.payments.forEachIndexed { idx, pay ->
                                    if (idx > 0) HorizontalDivider(color = BorderSoft)
                                    val isRef = pay.entryType == FiadoEntryType.REEMBOLSO
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Surface(
                                                    color = if (isRef) TerracottaTint else SageTint,
                                                    shape = RoundedCornerShape(5.dp)
                                                ) {
                                                    Text(
                                                        text = if (isRef) "REEMBOLSO" else "ABONO",
                                                        fontFamily = ChakraPetchFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 8.sp,
                                                        color = if (isRef) WarmTerracotta else SageSuccess,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                                Text(Formatters.dateTime(pay.timestamp), fontFamily = ChakraPetchFamily, fontSize = 9.sp, color = StoneGray)
                                            }
                                            if (pay.note.isNotBlank()) {
                                                Text(pay.note, fontFamily = FredokaFamily, fontSize = 12.sp, color = DeepGraphite)
                                            }
                                        }
                                        Text(
                                            text = "-${Formatters.usd(pay.amountUsd)}",
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (isRef) WarmTerracotta else SageSuccess
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isPaidOff) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onPartialPay,
                            colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite, contentColor = SurfaceCream),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("detail_partial_pay_button")
                        ) {
                            Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("ABONAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        Button(
                            onClick = onSettleFull,
                            colors = ButtonDefaults.buttonColors(containerColor = SageSuccess, contentColor = SurfaceCream),
                            modifier = Modifier.weight(1.2f).height(48.dp).testTag("detail_settle_full_button")
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("LIQUIDAR TOTAL", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = onShareWa,
                        border = BorderStroke(1.dp, SageSuccess),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = SageSuccess, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ENVIAR ESTADO DE CUENTA POR WHATSAPP", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = SageSuccess)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiadoPaymentDialog(
    fiado: FiadoWithPayments,
    settings: StoreSettings,
    prefillFullBalance: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (List<PaymentEntry>, RateType, String) -> Unit
) {
    var rateType by remember { mutableStateOf(settings.defaultRateType) }
    val rateVal = settings.rateFor(rateType)
    val payments = remember { mutableStateListOf<PaymentEntry>() }
    var method by remember { mutableStateOf(PaymentMethod.PAGO_MOVIL) }
    var amountText by remember(prefillFullBalance) {
        mutableStateOf(
            if (prefillFullBalance) {
                val v = if (method.isUsd) fiado.account.balanceUsd else fiado.account.balanceUsd * rateVal
                String.format(java.util.Locale.US, "%.2f", v)
            } else ""
        )
    }
    var note by remember { mutableStateOf(if (prefillFullBalance) "Liquidación total" else "") }
    val totalAbonoUsd = payments.sumOf { it.amountUsdEquivalent }
    val remainingUsd = (fiado.account.balanceUsd - totalAbonoUsd).coerceAtLeast(0.0)

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = WarmIvory, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, BorderSoft)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (prefillFullBalance) "Liquidar Cuenta" else "Registrar Abono", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = "Cerrar") }
                }
                Text(
                    "${fiado.account.customerName} · Saldo: ${Formatters.usd(fiado.account.balanceUsd)} (${Formatters.bs(fiado.account.balanceUsd * rateVal)})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmTerracotta
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RateType.entries.forEach { rt ->
                        FilterChip(
                            selected = rateType == rt,
                            onClick = { rateType = rt },
                            label = { Text("${rt.label}: ${Formatters.rate(settings.rateFor(rt))}", fontFamily = ChakraPetchFamily, fontSize = 10.sp) }
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.filterNot { it.isCredit }.forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = {
                                method = pm
                                if (prefillFullBalance && payments.isEmpty()) {
                                    val v = if (pm.isUsd) fiado.account.balanceUsd else fiado.account.balanceUsd * rateVal
                                    amountText = String.format(java.util.Locale.US, "%.2f", v)
                                }
                            },
                            label = { Text(pm.label, fontFamily = ChakraPetchFamily, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ChampagneBronze, selectedLabelColor = DeepGraphite)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text(if (method.isUsd) "Monto USD" else "Monto Bs.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val fallback = if (method.isUsd) remainingUsd else remainingUsd * rateVal
                            val amt = amountText.replace(",", ".").toDoubleOrNull() ?: fallback
                            if (amt > 0.0) {
                                val eqUsd = if (method.isUsd) amt else amt / rateVal
                                payments.add(PaymentEntry(method, amt, eqUsd))
                                amountText = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite),
                        modifier = Modifier.height(52.dp)
                    ) { Text("SUMAR", fontFamily = ChakraPetchFamily, fontSize = 11.sp) }
                }

                if (payments.isEmpty() && remainingUsd > 0.009) {
                    OutlinedButton(
                        onClick = {
                            val amt = if (method.isUsd) remainingUsd else remainingUsd * rateVal
                            payments.add(PaymentEntry(method, amt, remainingUsd))
                        },
                        border = BorderStroke(1.dp, SageSuccess),
                        modifier = Modifier.fillMaxWidth().testTag("fiado_quick_full_pay_button")
                    ) {
                        Text(
                            "LIQUIDAR ${Formatters.usd(remainingUsd)} CON ${method.label.uppercase()}",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = SageSuccess
                        )
                    }
                }

                if (payments.isNotEmpty()) {
                    Surface(color = SurfaceCream, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, BorderSoft)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            payments.forEachIndexed { idx, p ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${p.method.label}: ${if (p.method.isUsd) Formatters.usd(p.amountOriginal) else Formatters.bs(p.amountOriginal)}", fontFamily = FredokaFamily, fontSize = 13.sp)
                                    IconButton(onClick = { payments.removeAt(idx) }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Quitar", tint = WarmTerracotta, modifier = Modifier.size(16.dp)) }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Referencia / Nota (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { if (payments.isNotEmpty()) onConfirm(payments.toList(), rateType, note) },
                    enabled = payments.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = SageSuccess, contentColor = SurfaceCream),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("CONFIRMAR (${Formatters.usd(totalAbonoUsd)})", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
