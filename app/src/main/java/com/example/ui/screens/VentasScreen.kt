package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ShoppingCartCheckout
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import com.example.data.InvoiceWithItems
import com.example.data.PaymentMethod
import com.example.data.QuoteEntity
import com.example.data.QuoteStatus
import com.example.data.RefundStatus
import com.example.data.RefundWithItems
import com.example.data.StoreSettings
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
import com.example.ui.theme.WarmTerracotta
import com.example.utils.Formatters
import com.example.utils.ShareUtils
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class SalesFilter(val label: String) {
    TODOS("Todos"),
    EFECTIVO_USD("Efectivo USD"),
    BINANCE("Binance"),
    PAGO_MOVIL("Pago Móvil"),
    PUNTO("Punto/Tarjeta"),
    FIADO("Fiado"),
    REEMBOLSOS("Reembolsos")
}

private sealed class VentasFeedEntry(val timestamp: Long, val key: String) {
    class Sale(val data: InvoiceWithItems) : VentasFeedEntry(data.invoice.timestamp, "sale_${data.invoice.id}")
    class Refund(val data: RefundWithItems) : VentasFeedEntry(data.refund.timestamp, "refund_${data.refund.id}")
}

private enum class VentasViewMode { VENTAS, COTIZACIONES }

@Composable
fun VentasScreen(
    invoices: List<InvoiceWithItems>,
    quotes: List<QuoteEntity>,
    settings: StoreSettings,
    onOpenNewSale: () -> Unit,
    onSelectInvoice: (InvoiceWithItems) -> Unit,
    onConvertQuote: (QuoteEntity) -> Unit,
    onDeleteQuote: (QuoteEntity) -> Unit,
    refunds: List<RefundWithItems> = emptyList(),
    onMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var viewMode by remember { mutableStateOf(VentasViewMode.VENTAS) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(SalesFilter.TODOS) }
    val activeRate = settings.rateFor(settings.defaultRateType)

    val todayStats = remember(invoices, refunds) {
        val calNow = Calendar.getInstance()
        val nowDay = calNow.get(Calendar.DAY_OF_YEAR)
        val nowYear = calNow.get(Calendar.YEAR)
        val todayList = invoices.filter { iwi ->
            val c = Calendar.getInstance().apply { timeInMillis = iwi.invoice.timestamp }
            c.get(Calendar.DAY_OF_YEAR) == nowDay && c.get(Calendar.YEAR) == nowYear
        }
        val todayRefunds = refunds.filter { rw ->
            val c = Calendar.getInstance().apply { timeInMillis = rw.refund.timestamp }
            c.get(Calendar.DAY_OF_YEAR) == nowDay && c.get(Calendar.YEAR) == nowYear
        }
        val netUsd = (todayList.sumOf { it.invoice.totalUsd } - todayRefunds.sumOf { it.refund.amountUsd }).coerceAtLeast(0.0)
        val netBs = (todayList.sumOf { it.invoice.totalBs } - todayRefunds.sumOf { it.refund.amountBs }).coerceAtLeast(0.0)
        Triple(netUsd, netBs, todayList.size)
    }

    val todayRefundsUsd = remember(refunds) {
        val calNow = Calendar.getInstance()
        val nowDay = calNow.get(Calendar.DAY_OF_YEAR)
        val nowYear = calNow.get(Calendar.YEAR)
        refunds.filter { rw ->
            val c = Calendar.getInstance().apply { timeInMillis = rw.refund.timestamp }
            c.get(Calendar.DAY_OF_YEAR) == nowDay && c.get(Calendar.YEAR) == nowYear
        }.sumOf { it.refund.amountUsd }
    }

    val filteredFeed = remember(invoices, refunds, searchQuery, activeFilter) {
        val q = searchQuery.trim()
        val saleEntries = invoices.filter { iwi ->
            val inv = iwi.invoice
            val matchesFilter = when (activeFilter) {
                SalesFilter.TODOS -> true
                SalesFilter.EFECTIVO_USD -> iwi.payments.any { it.method == PaymentMethod.EFECTIVO_USD }
                SalesFilter.BINANCE -> iwi.payments.any { it.method == PaymentMethod.ZELLE_BINANCE }
                SalesFilter.PAGO_MOVIL -> iwi.payments.any { it.method == PaymentMethod.PAGO_MOVIL }
                SalesFilter.PUNTO -> iwi.payments.any { it.method == PaymentMethod.PUNTO_VENTA }
                SalesFilter.FIADO -> inv.fiadoBalanceUsd > 0.009 || iwi.payments.any { it.method == PaymentMethod.FIADO }
                SalesFilter.REEMBOLSOS -> inv.refundStatus != RefundStatus.NONE.name
            }
            val matchesSearch = q.isEmpty() ||
                inv.customerName.contains(q, ignoreCase = true) ||
                inv.customerCedula.contains(q, ignoreCase = true) ||
                inv.invoiceNumber.contains(q, ignoreCase = true) ||
                String.format(Locale.US, "%.2f", inv.totalUsd).contains(q) ||
                iwi.payments.any { it.reference.contains(q, ignoreCase = true) } ||
                iwi.items.any { it.productName.contains(q, ignoreCase = true) }
            matchesFilter && matchesSearch
        }.map { VentasFeedEntry.Sale(it) }

        val refundEntries = if (activeFilter == SalesFilter.TODOS || activeFilter == SalesFilter.REEMBOLSOS) {
            refunds.filter { rw ->
                val r = rw.refund
                q.isEmpty() ||
                    r.customerName.contains(q, ignoreCase = true) ||
                    r.customerCedula.contains(q, ignoreCase = true) ||
                    r.invoiceNumber.contains(q, ignoreCase = true) ||
                    r.refundNumber.contains(q, ignoreCase = true) ||
                    r.reason.contains(q, ignoreCase = true) ||
                    rw.items.any { it.productName.contains(q, ignoreCase = true) }
            }.map { VentasFeedEntry.Refund(it) }
        } else {
            emptyList()
        }

        (saleEntries + refundEntries).sortedByDescending { it.timestamp }
    }

    val grouped = remember(filteredFeed) {
        filteredFeed.groupBy { dateGroupHeader(it.timestamp) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Summary Cards: Ventas de Hoy & Total Historial
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = DeepGraphite,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1.2f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "VENTAS DE HOY (${todayStats.third})",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                        Text(
                            text = Formatters.usd(todayStats.first),
                            fontFamily = FredokaFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 23.sp,
                            color = SurfaceCream,
                            maxLines = 1
                        )
                        Text(
                            text = Formatters.bs(
                                if (todayStats.second > 0) todayStats.second else todayStats.first * activeRate
                            ),
                            fontFamily = FredokaFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = ChampagneBronze,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (todayRefundsUsd > 0.009) {
                            Text(
                                text = "Reembolsos hoy: -${Formatters.usd(todayRefundsUsd)}",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = WarmTerracotta,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Surface(
                    color = SurfaceCream,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BorderSoft),
                    modifier = Modifier.weight(0.9f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "TOTAL HISTORIAL",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                        Text(
                            text = "${invoices.size}",
                            fontFamily = FredokaFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 23.sp,
                            color = DeepGraphite
                        )
                        Text(
                            text = if (invoices.size == 1) "transacción" else "transacciones",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                    }
                }
            }

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        "Buscar cliente, referencia, monto o producto...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StoneGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = StoneGray) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Limpiar búsqueda", tint = StoneGray)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceCream,
                    unfocusedContainerColor = SurfaceCream,
                    focusedBorderColor = ChampagneBronze,
                    unfocusedBorderColor = BorderSoft
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("ventas_search_input")
            )

            // Segmented toggle: Ventas | Cotizaciones
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = viewMode == VentasViewMode.VENTAS,
                    onClick = { viewMode = VentasViewMode.VENTAS },
                    label = {
                        Text(
                            "VENTAS (${invoices.size})",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DeepGraphite,
                        selectedLabelColor = SurfaceCream,
                        containerColor = SurfaceCream
                    ),
                    modifier = Modifier.testTag("ventas_mode_sales")
                )
                FilterChip(
                    selected = viewMode == VentasViewMode.COTIZACIONES,
                    onClick = { viewMode = VentasViewMode.COTIZACIONES },
                    label = {
                        Text(
                            "COTIZACIONES (${quotes.size})",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChampagneBronze,
                        selectedLabelColor = DeepGraphite,
                        containerColor = SurfaceCream
                    ),
                    modifier = Modifier.testTag("ventas_mode_quotes")
                )
            }

            if (viewMode == VentasViewMode.VENTAS) {
                // Quick Filter Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SalesFilter.entries.forEach { filter ->
                        val isAlertPill = filter == SalesFilter.FIADO || filter == SalesFilter.REEMBOLSOS
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = {
                                val textLabel = if (filter == SalesFilter.REEMBOLSOS && refunds.isNotEmpty()) {
                                    "${filter.label} (${refunds.size})"
                                } else {
                                    filter.label
                                }
                                Text(
                                    textLabel,
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (isAlertPill) WarmTerracotta else DeepGraphite,
                                selectedLabelColor = SurfaceCream,
                                containerColor = if (isAlertPill) TerracottaTint else SurfaceCream,
                                labelColor = if (isAlertPill) WarmTerracotta else DeepGraphite
                            ),
                            modifier = Modifier.testTag("ventas_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            // List Content
            if (viewMode == VentasViewMode.COTIZACIONES) {
                val filteredQuotes = remember(quotes, searchQuery) {
                    val q = searchQuery.trim()
                    if (q.isEmpty()) quotes
                    else quotes.filter {
                        it.customerName.contains(q, ignoreCase = true) ||
                            it.customerCedula.contains(q, ignoreCase = true) ||
                            it.quoteNumber.contains(q, ignoreCase = true)
                    }
                }
                if (filteredQuotes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = null,
                                tint = StoneGray.copy(alpha = 0.5f),
                                modifier = Modifier.size(54.dp)
                            )
                            Text("Sin cotizaciones guardadas", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                            Text(
                                "Desde \"Nueva Venta\" agrega productos y toca \"COTIZAR\" para crear presupuestos sin descontar stock.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StoneGray
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 98.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredQuotes, key = { "quote_${it.id}" }) { quote ->
                            QuoteHistoryRow(
                                quote = quote,
                                onCopy = {
                                    val text = ShareUtils.buildQuoteWhatsAppText(quote, settings)
                                    clipboardManager.setText(AnnotatedString(text))
                                    onMessage("Resumen de ${quote.quoteNumber} copiado")
                                },
                                onShareWa = {
                                    ShareUtils.openWhatsApp(
                                        context,
                                        quote.customerPhone,
                                        ShareUtils.buildQuoteWhatsAppText(quote, settings)
                                    )
                                },
                                onConvert = { onConvertQuote(quote) },
                                onDelete = { onDeleteQuote(quote) }
                            )
                        }
                    }
                }
            } else if (grouped.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = StoneGray.copy(alpha = 0.5f),
                            modifier = Modifier.size(54.dp)
                        )
                        Text("Sin ventas encontradas", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                        Text(
                            "Toca el botón \"+ Nueva Venta\" para registrar tu primera transacción.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StoneGray
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 98.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    grouped.forEach { (dateLabel, dayEntries) ->
                        val dayNetUsd = dayEntries.sumOf { entry ->
                            when (entry) {
                                is VentasFeedEntry.Sale -> entry.data.invoice.totalUsd
                                is VentasFeedEntry.Refund -> -entry.data.refund.amountUsd
                            }
                        }
                        item(key = "header_$dateLabel") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dateLabel,
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.sp,
                                    color = StoneGray
                                )
                                Text(
                                    text = Formatters.usd(dayNetUsd),
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (dayNetUsd < 0.0) WarmTerracotta else StoneGray
                                )
                            }
                        }
                        items(dayEntries, key = { it.key }) { entry ->
                            when (entry) {
                                is VentasFeedEntry.Sale -> SaleHistoryRow(
                                    iwi = entry.data,
                                    onClick = { onSelectInvoice(entry.data) },
                                    onSendWhatsApp = {
                                        ShareUtils.shareInvoiceImageToWhatsApp(context, entry.data, settings)
                                    }
                                )
                                is VentasFeedEntry.Refund -> {
                                    val linkedInvoice = invoices.firstOrNull { it.invoice.id == entry.data.refund.invoiceId }
                                    RefundHistoryRow(
                                        refundWithItems = entry.data,
                                        onClick = { linkedInvoice?.let(onSelectInvoice) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Action Button "+ Nueva Venta" in Champagne Bronze (#B68D5C)
        ExtendedFloatingActionButton(
            onClick = onOpenNewSale,
            containerColor = ChampagneBronze,
            contentColor = DeepGraphite,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("fab_nueva_venta")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Nueva venta", modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "NUEVA VENTA",
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
private fun SaleHistoryRow(
    iwi: InvoiceWithItems,
    onClick: () -> Unit,
    onSendWhatsApp: () -> Unit
) {
    val inv = iwi.invoice
    val isCredit = inv.fiadoBalanceUsd > 0.009
    val timeOnly = remember(inv.timestamp) {
        SimpleDateFormat("hh:mm a", Locale("es", "VE")).format(Date(inv.timestamp))
    }
    val methodsLabel = remember(iwi.payments) {
        if (iwi.payments.isEmpty()) "Pago directo"
        else iwi.payments.joinToString(" + ") { it.method.label }
    }
    val itemsSummary = remember(iwi.items) {
        iwi.items.joinToString(", ") {
            val c = it.colorName?.takeIf { s -> s.isNotBlank() && s != "Servicio" }?.let { s -> " [$s]" } ?: ""
            "${Formatters.invoiceItemQtyLabel(it.productName, it.quantity)} ${it.productName}$c"
        }
    }

    SectionCard(
        borderColor = if (isCredit) WarmTerracotta.copy(alpha = 0.5f) else BorderSoft,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("sale_row_${inv.invoiceNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = inv.customerName,
                        fontFamily = FredokaFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = DeepGraphite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = inv.invoiceNumber,
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = StoneGray
                    )
                }
                if (inv.customerCedula.isNotBlank()) {
                    Text(
                        text = "C.I.: ${inv.customerCedula}",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = StoneGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = itemsSummary,
                    fontFamily = FredokaFamily,
                    fontSize = 12.sp,
                    color = StoneGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$timeOnly · $methodsLabel",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 10.sp,
                    color = StoneGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = Formatters.usd(inv.totalUsd),
                    fontFamily = FredokaFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = when {
                        inv.refundStatus == RefundStatus.FULL.name -> StoneGray
                        isCredit -> WarmTerracotta
                        else -> SageSuccess
                    }
                )
                if (inv.refundedUsd > 0.009) {
                    Text(
                        text = "-${Formatters.usd(inv.refundedUsd)}",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = WarmTerracotta
                    )
                } else {
                    Text(
                        text = Formatters.bs(inv.totalBs),
                        fontFamily = FredokaFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = StoneGray
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (inv.isWholesale) {
                        Surface(
                            color = BronzeTint,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "MAYOR",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = DeepGraphite,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    when (inv.refundStatus) {
                        RefundStatus.FULL.name -> Surface(
                            color = TerracottaTint,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "REEMBOLSADA",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = WarmTerracotta,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        RefundStatus.PARTIAL.name -> Surface(
                            color = TerracottaTint,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "REEM. PARCIAL",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = WarmTerracotta,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        else -> Surface(
                            color = if (isCredit) TerracottaTint else SageTint,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isCredit) "CRÉDITO" else "PAGADO",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (isCredit) WarmTerracotta else SageSuccess,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            }

            OutlinedButton(
                onClick = onSendWhatsApp,
                border = BorderStroke(1.dp, SageSuccess),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sale_whatsapp_button_${inv.invoiceNumber}")
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Enviar por WhatsApp",
                    tint = SageSuccess,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Enviar por WhatsApp",
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = SageSuccess
                )
            }
        }
    }
}

@Composable
private fun RefundHistoryRow(
    refundWithItems: RefundWithItems,
    onClick: () -> Unit
) {
    val ref = refundWithItems.refund
    val timeOnly = remember(ref.timestamp) {
        SimpleDateFormat("hh:mm a", Locale("es", "VE")).format(Date(ref.timestamp))
    }
    val methodLabel = remember(ref.refundMethod) {
        runCatching { PaymentMethod.valueOf(ref.refundMethod) }
            .getOrNull()
            ?.let { if (it.isCredit) "Descontado de Fiado" else it.label }
            ?: ref.refundMethod
    }
    val itemsSummary = remember(refundWithItems.items) {
        refundWithItems.items.joinToString(", ") {
            val c = it.colorName?.takeIf { s -> s.isNotBlank() && s != "Servicio" }?.let { s -> " [$s]" } ?: ""
            "${Formatters.invoiceItemQtyLabel(it.productName, it.quantity)} ${it.productName}$c"
        }
    }

    SectionCard(
        borderColor = WarmTerracotta.copy(alpha = 0.65f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("refund_row_${ref.refundNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = "Reembolso",
                        tint = WarmTerracotta,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = ref.customerName,
                        fontFamily = FredokaFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = DeepGraphite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ref.refundNumber} · Fac. ${ref.invoiceNumber}",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = WarmTerracotta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (itemsSummary.isNotBlank()) {
                    Text(
                        text = itemsSummary,
                        fontFamily = FredokaFamily,
                        fontSize = 12.sp,
                        color = StoneGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (ref.reason.isNotBlank()) {
                    Text(
                        text = "Motivo: ${ref.reason}",
                        fontFamily = FredokaFamily,
                        fontSize = 11.sp,
                        color = WarmTerracotta.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$timeOnly · $methodLabel",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 10.sp,
                    color = StoneGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "-${Formatters.usd(ref.amountUsd)}",
                    fontFamily = FredokaFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = WarmTerracotta
                )
                Text(
                    text = "-${Formatters.bs(ref.amountBs)}",
                    fontFamily = FredokaFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = WarmTerracotta.copy(alpha = 0.8f)
                )
                Surface(
                    color = TerracottaTint,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (ref.isFullRefund) "REEMBOLSO TOTAL" else "REEMBOLSO",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = WarmTerracotta,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

private fun dateGroupHeader(timestamp: Long): String {
    val calNow = Calendar.getInstance()
    val calItem = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameYear = calNow.get(Calendar.YEAR) == calItem.get(Calendar.YEAR)
    val dayDiff = calNow.get(Calendar.DAY_OF_YEAR) - calItem.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "HOY"
        sameYear && dayDiff == 1 -> "AYER"
        else -> Formatters.dateOnly(timestamp).uppercase()
    }
}

@Composable
private fun QuoteHistoryRow(
    quote: QuoteEntity,
    onCopy: () -> Unit,
    onShareWa: () -> Unit,
    onConvert: () -> Unit,
    onDelete: () -> Unit
) {
    val isConverted = quote.status == QuoteStatus.CONVERTED.name
    val itemsSummary = remember(quote.itemsJson) {
        val arr = runCatching { JSONArray(quote.itemsJson) }.getOrNull() ?: return@remember ""
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("productName", "Producto")
            val qty = o.optDouble("quantity", 1.0)
            val color = o.optString("colorName", "").takeIf { it.isNotBlank() && it != "Servicio" }?.let { " [$it]" } ?: ""
            "${Formatters.invoiceItemQtyLabel(name, qty)} $name$color"
        }.joinToString(", ")
    }

    SectionCard(
        borderColor = if (isConverted) SageSuccess.copy(alpha = 0.45f) else ChampagneBronze,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quote_row_${quote.quoteNumber}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = quote.customerName,
                            fontFamily = FredokaFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = DeepGraphite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = quote.quoteNumber,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = ChampagneBronze
                        )
                    }
                    if (quote.isDelivery) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(13.dp))
                            Text(
                                text = buildString {
                                    append("Delivery")
                                    if (quote.deliveryCostUsd > 0.009) append(" ${Formatters.usd(quote.deliveryCostUsd)}")
                                    if (quote.deliveryAddress.isNotBlank()) append(" · ${quote.deliveryAddress}")
                                },
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = DeepGraphite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (quote.customerCedula.isNotBlank()) {
                        Text(
                            text = "C.I.: ${quote.customerCedula}",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                    }
                    if (itemsSummary.isNotBlank()) {
                        Text(
                            text = itemsSummary,
                            fontFamily = FredokaFamily,
                            fontSize = 12.sp,
                            color = StoneGray,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (quote.wholesaleSavingsUsd > 0.009) {
                        Text(
                            text = "Ahorro al mayor (SKU): -${Formatters.usd(quote.wholesaleSavingsUsd)}",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = SageSuccess
                        )
                    }
                    if (quote.validityText.isNotBlank()) {
                        Text(
                            text = "Vigencia: ${quote.validityText}",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                    }
                    Text(
                        text = Formatters.dateTime(quote.timestamp),
                        fontFamily = ChakraPetchFamily,
                        fontSize = 10.sp,
                        color = StoneGray
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = Formatters.usd(quote.totalUsd),
                        fontFamily = FredokaFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = DeepGraphite
                    )
                    if (quote.bcvTotalBs > 0.0 && quote.binanceTotalBs > 0.0) {
                        Text(
                            text = "BCV ${Formatters.bs(quote.bcvTotalBs)}",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.sp,
                            color = StoneGray
                        )
                        Text(
                            text = "USDT ${Formatters.bs(quote.binanceTotalBs)}",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.sp,
                            color = ChampagneBronze
                        )
                    } else {
                        Text(
                            text = Formatters.bs(quote.totalBs),
                            fontFamily = FredokaFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = StoneGray
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (quote.isDelivery) {
                            Surface(color = DeepGraphite, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "DELIVERY",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.sp,
                                    color = ChampagneBronze,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Surface(
                            color = if (isConverted) SageTint else BronzeTint,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isConverted) "CONVERTIDA" else "PRESUPUESTO",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = if (isConverted) SageSuccess else DeepGraphite,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("quote_copy_${quote.quoteNumber}")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copiar resumen", tint = DeepGraphite, modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = onShareWa,
                    border = BorderStroke(1.dp, SageSuccess),
                    modifier = Modifier.weight(1f).testTag("quote_wa_${quote.quoteNumber}")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = SageSuccess, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("WA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = SageSuccess)
                }
                OutlinedButton(
                    onClick = onConvert,
                    border = BorderStroke(1.dp, ChampagneBronze),
                    modifier = Modifier.weight(1.25f).testTag("quote_convert_${quote.quoteNumber}")
                ) {
                    Icon(Icons.Outlined.ShoppingCartCheckout, contentDescription = null, tint = DeepGraphite, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("A VENTA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = DeepGraphite)
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("quote_delete_${quote.quoteNumber}")) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar cotización", tint = WarmTerracotta, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

