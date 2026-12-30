package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CashExpenseEntity
import com.example.data.ColorVariantEntity
import com.example.data.ExpenseCategories
import com.example.data.InvoiceReceiptHelper
import com.example.data.MonthlyDashboard
import com.example.data.ProductEntity
import com.example.data.ProductWithVariants
import com.example.data.ProfitMarginEvaluator
import com.example.data.ProfitMarginLevel
import com.example.data.ShiftSummary
import com.example.data.StoreSettings
import kotlin.math.abs
import com.example.ui.components.MarginHealthBadge
import com.example.ui.components.MarginScaleBar
import com.example.ui.components.SectionCard
import com.example.ui.components.formatMarginPercent
import com.example.ui.components.marginVisualStyle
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

@Composable
fun FinanzasScreen(
    settings: StoreSettings,
    dashboard: MonthlyDashboard,
    shiftSummary: ShiftSummary,
    expenses: List<CashExpenseEntity>,
    onAddExpense: (description: String, amount: Double, isUsd: Boolean, category: String, paymentMethod: String, timestamp: Long) -> Unit,
    onDeleteExpense: (CashExpenseEntity) -> Unit,
    onRecordP2PExchange: (amountBs: Double, binanceRateUsed: Double, notes: String) -> Unit = { _, _, _ -> },
    onGoToCashConfig: () -> Unit,
    products: List<ProductWithVariants> = emptyList(),
    onSaveProduct: ((ProductEntity, List<ColorVariantEntity>) -> Unit)? = null,
    onAddCategory: ((String) -> Unit)? = null,
    onMessage: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val usdtRate = if (settings.binanceRate > 0.0) settings.binanceRate else settings.bcvRate.coerceAtLeast(1.0)
    val capitalInvestedUsd = remember(products) {
        InvoiceReceiptHelper.round2(products.sumOf { it.product.costUsd * it.totalStockDecimal.coerceAtLeast(0.0) })
    }
    val capitalInvestedBsUsdt = InvoiceReceiptHelper.round2(capitalInvestedUsd * usdtRate)
    val stockedProductsCount = remember(products) {
        products.count { it.totalStockDecimal > 0.001 }
    }
    val (catalogAvgMarginPct, catalogAvgMarginLevel) = remember(products) {
        ProfitMarginEvaluator.averageCatalogMargin(products)
    }
    val marginCounts = remember(products) {
        products.groupingBy { it.profitMarginLevel }.eachCount()
    }
    val hasMonthlySales = dashboard.totalSalesUsd > 0.001
    val primaryMarginPct = if (hasMonthlySales) dashboard.netMarginPercent else catalogAvgMarginPct
    val primaryMarginLevel = if (hasMonthlySales) dashboard.netMarginLevel else catalogAvgMarginLevel
    val primaryMarginStyle = marginVisualStyle(primaryMarginLevel)

    var showExpenseDialog by remember { mutableStateOf(false) }
    var showP2PDialog by remember { mutableStateOf(false) }
    var selectedCategoryFilter by remember { mutableStateOf("TODOS") }
    var productMarginFilter by remember { mutableStateOf<ProfitMarginLevel?>(null) }
    var editingProduct by remember { mutableStateOf<ProductWithVariants?>(null) }

    val sortedMarginProducts = remember(products, productMarginFilter) {
        val order = mapOf(
            ProfitMarginLevel.BAD to 0,
            ProfitMarginLevel.GOOD to 1,
            ProfitMarginLevel.EXCELLENT to 2,
            ProfitMarginLevel.NO_COST to 3
        )
        products
            .filter { productMarginFilter == null || it.profitMarginLevel == productMarginFilter }
            .sortedWith(
                compareBy<ProductWithVariants> { order[it.profitMarginLevel] ?: 9 }
                    .thenBy { it.profitMarginPercent }
            )
    }

    val filteredExpenses = remember(expenses, selectedCategoryFilter) {
        if (selectedCategoryFilter == "TODOS") expenses
        else expenses.filter { it.category == selectedCategoryFilter }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Tus Números del Mes", style = MaterialTheme.typography.headlineMedium, color = DeepGraphite)
                Text(
                    "Contabilidad interna en USDT (Tasa Binance ${Formatters.rate(usdtRate)})",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 11.sp,
                    color = StoneGray
                )
            }
            Icon(Icons.Outlined.TrendingUp, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(28.dp))
        }

        // Primary "+ Registrar Gasto" button
        Button(
            onClick = { showExpenseDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = WarmTerracotta, contentColor = SurfaceCream),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("finanzas_register_expense_button")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "+ REGISTRAR GASTO",
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.5.sp
            )
        }

        Surface(color = DeepGraphite, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("VENTAS DEL MES (BASE USDT)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = StoneGray)
                    Text("${Formatters.usd(dashboard.totalSalesUsd)} USDT", fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 23.sp, color = SurfaceCream)
                    Text(
                        "${Formatters.bs(dashboard.totalSalesBs)} · Ref. USDT actual",
                        fontFamily = FredokaFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = ChampagneBronze
                    )
                }
                Surface(color = ChampagneBronze.copy(alpha = 0.16f), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${dashboard.invoiceCount}", fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = SurfaceCream)
                        Text("VENTAS", fontFamily = ChakraPetchFamily, fontSize = 9.sp, color = ChampagneBronze)
                    }
                }
            }
        }

        // Profit Margin Health Hero Card
        Surface(
            color = primaryMarginStyle.containerColor,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, primaryMarginStyle.borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("finanzas_margin_health_card")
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
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (hasMonthlySales) "MARGEN NETO REAL DEL MES" else "MARGEN PROMEDIO DEL CATÁLOGO",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (primaryMarginLevel == ProfitMarginLevel.NO_COST) "—"
                                else formatMarginPercent(primaryMarginPct, decimals = 1),
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                color = primaryMarginStyle.contentColor
                            )
                            Text(
                                text = primaryMarginLevel.description,
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = DeepGraphite,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                    MarginHealthBadge(
                        level = primaryMarginLevel,
                        marginPercent = null,
                        showIcon = true
                    )
                }

                MarginScaleBar(
                    marginPercent = primaryMarginPct,
                    level = primaryMarginLevel,
                    showLegend = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MarginMetricMiniTile(
                        title = "BRUTO VENTAS",
                        level = dashboard.grossMarginLevel,
                        percent = dashboard.grossMarginPercent,
                        hasData = hasMonthlySales,
                        modifier = Modifier.weight(1f)
                    )
                    MarginMetricMiniTile(
                        title = "NETO REAL",
                        level = dashboard.netMarginLevel,
                        percent = dashboard.netMarginPercent,
                        hasData = hasMonthlySales,
                        modifier = Modifier.weight(1f)
                    )
                    MarginMetricMiniTile(
                        title = "CATÁLOGO",
                        level = catalogAvgMarginLevel,
                        percent = catalogAvgMarginPct,
                        hasData = catalogAvgMarginLevel != ProfitMarginLevel.NO_COST,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = SurfaceCream,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ChampagneBronze.copy(alpha = 0.55f)),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("finanzas_capital_invertido_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("CAPITAL INVERTIDO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = StoneGray)
                    Text(
                        Formatters.usd(capitalInvestedUsd),
                        fontFamily = FredokaFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = DeepGraphite
                    )
                    Text(
                        Formatters.bs(capitalInvestedBsUsdt),
                        fontFamily = FredokaFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = ChampagneBronze
                    )
                    Text(
                        "Tasa USDT · $stockedProductsCount en stock",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 9.sp,
                        color = StoneGray
                    )
                }
            }
            Surface(
                color = BronzeTint,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ChampagneBronze.copy(alpha = 0.5f)),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("finanzas_ganancia_neta_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("GANANCIA NETA REAL", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = StoneGray)
                    Text(
                        Formatters.usd(dashboard.netProfitUsd),
                        fontFamily = FredokaFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = if (dashboard.netProfitUsd >= 0.0) DeepGraphite else WarmTerracotta
                    )
                    Text("Costo: -${Formatters.usd(dashboard.totalCostUsd)}", fontFamily = FredokaFamily, fontWeight = FontWeight.Medium, fontSize = 10.sp, color = StoneGray)
                    Text("Gastos: -${Formatters.usd(dashboard.totalExpensesUsd)}", fontFamily = FredokaFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = WarmTerracotta)
                    if (abs(dashboard.p2pAdjustmentUsd) > 0.004) {
                        val adjSign = if (dashboard.p2pAdjustmentUsd > 0) "+" else "-"
                        Text(
                            "Ajuste P2P: $adjSign${Formatters.usd(abs(dashboard.p2pAdjustmentUsd))}",
                            fontFamily = FredokaFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            color = if (dashboard.p2pAdjustmentUsd > 0) SageSuccess else WarmTerracotta
                        )
                    }
                    if (dashboard.totalRefundsUsd > 0.009 || dashboard.refundsCount > 0) {
                        Text(
                            "Reembolsos (${dashboard.refundsCount}): -${Formatters.usd(dashboard.totalRefundsUsd)}",
                            fontFamily = FredokaFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            color = WarmTerracotta
                        )
                    }
                }
            }
        }

        Surface(color = TerracottaTint, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, WarmTerracotta.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("TOTAL FIADO POR COBRAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = WarmTerracotta)
                    Text("${Formatters.usd(dashboard.totalFiadoPendingUsd)} USDT", fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp, color = WarmTerracotta)
                    Text(
                        "${Formatters.bs(InvoiceReceiptHelper.round2(dashboard.totalFiadoPendingUsd * usdtRate))} · Tasa USDT",
                        fontFamily = FredokaFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        color = WarmTerracotta.copy(alpha = 0.85f)
                    )
                }
                Surface(color = SurfaceCream, shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${dashboard.invoiceCount}", fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = DeepGraphite)
                        Text("VENTAS", fontFamily = ChakraPetchFamily, fontSize = 9.sp, color = StoneGray)
                    }
                }
            }
        }

        // Top Sellers
        SectionCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PRODUCTOS / COLORES MÁS VENDIDOS", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StoneGray)
                if (dashboard.topSellers.isEmpty()) {
                    Text("Aún no hay ventas este mes.", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                } else {
                    dashboard.topSellers.forEachIndexed { idx, ts ->
                        if (idx > 0) HorizontalDivider(color = BorderSoft)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            val label = "${idx + 1}. ${ts.productName}" + (ts.colorName?.let { " ($it)" } ?: "")
                            Text(label, fontFamily = FredokaFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = DeepGraphite, modifier = Modifier.weight(1f))
                            Text("${Formatters.qty(ts.unitsSold)} u. · ${Formatters.usd(ts.revenueUsd)}", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ChampagneBronze)
                        }
                    }
                }
            }
        }

        // Per-Product Profitability Breakdown
        if (products.isNotEmpty()) {
            SectionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("finanzas_product_margins_card")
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
                        Text(
                            text = "MARGEN POR PRODUCTO (${products.size})",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = DeepGraphite
                        )
                        if (onSaveProduct != null) {
                            Text(
                                text = "Toca para editar",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 9.sp,
                                color = StoneGray
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val allSel = productMarginFilter == null
                        Surface(
                            color = if (allSel) DeepGraphite else SurfaceCream,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, if (allSel) DeepGraphite else BorderSoft),
                            onClick = { productMarginFilter = null },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("finanzas_margin_filter_all")
                        ) {
                            Text(
                                text = "Todos (${products.size})",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (allSel) SurfaceCream else DeepGraphite,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        val levels = buildList {
                            add(ProfitMarginLevel.BAD)
                            add(ProfitMarginLevel.GOOD)
                            add(ProfitMarginLevel.EXCELLENT)
                            if ((marginCounts[ProfitMarginLevel.NO_COST] ?: 0) > 0) {
                                add(ProfitMarginLevel.NO_COST)
                            }
                        }
                        levels.forEach { level ->
                            val cnt = marginCounts[level] ?: 0
                            val sel = productMarginFilter == level
                            val st = marginVisualStyle(level)
                            Surface(
                                color = if (sel) st.contentColor else st.containerColor,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, if (sel) st.contentColor else st.borderColor),
                                onClick = { productMarginFilter = if (sel) null else level },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("finanzas_margin_filter_${level.name.lowercase()}")
                            ) {
                                Text(
                                    text = "${level.label} ($cnt)",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (sel) SurfaceCream else st.contentColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (sortedMarginProducts.isEmpty()) {
                        Text(
                            text = "No hay productos en esta categoría de margen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StoneGray
                        )
                    } else {
                        sortedMarginProducts.forEachIndexed { idx, pwv ->
                            if (idx > 0) HorizontalDivider(color = BorderSoft)
                            val p = pwv.product
                            val rowModifier = if (onSaveProduct != null) {
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { editingProduct = pwv }
                                    .padding(vertical = 4.dp)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            }
                            Row(
                                modifier = rowModifier,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = p.name,
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                        color = DeepGraphite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = if (pwv.profitMarginLevel == ProfitMarginLevel.NO_COST) {
                                        "${p.sku.ifBlank { "SIN-SKU" }} · Venta ${Formatters.usd(p.priceUsd)} · Sin costo"
                                    } else {
                                        val sign = if (pwv.unitProfitUsd >= 0.0) "+" else ""
                                        "Costo ${Formatters.usd(p.costUsd)} → ${Formatters.usd(p.priceUsd)} · Gan. $sign${Formatters.usd(pwv.unitProfitUsd)}"
                                    }
                                    Text(
                                        text = sub,
                                        fontFamily = ChakraPetchFamily,
                                        fontSize = 10.sp,
                                        color = StoneGray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                MarginHealthBadge(
                                    level = pwv.profitMarginLevel,
                                    marginPercent = pwv.profitMarginPercent,
                                    compact = true
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily Shift Snapshot
        val shift = shiftSummary.shift
        SectionCard(borderColor = if (shift != null) ChampagneBronze else BorderSoft, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("CUADRE DEL DÍA (TURNO)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DeepGraphite)
                    Surface(color = if (shift != null) SageTint else TerracottaTint, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = if (shift != null) "ABIERTO" else "CERRADO",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = if (shift != null) SageSuccess else WarmTerracotta,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                if (shift == null) {
                    Text("No hay un turno abierto. Ve a \"Más\" para abrir o cerrar caja.", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                } else {
                    val shiftExpenses = expenses.filter { it.shiftId == shift.id || it.timestamp >= shift.openedAt }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ventas del turno (${shiftSummary.shiftSalesCount})", fontFamily = FredokaFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            Text(
                                "${Formatters.usd(shiftSummary.shiftTotalSalesUsd)} USDT",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = DeepGraphite
                            )
                        }
                        Text(
                            text = "Cobrado: ${Formatters.usd(shiftSummary.collectedDivisasUsd)} USD + ${Formatters.bs(shiftSummary.collectedBs)} (${Formatters.usdt(shiftSummary.collectedBsUsdt)})",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Gastos / Salidas (${shiftExpenses.size})", fontFamily = FredokaFamily, fontSize = 13.sp, color = WarmTerracotta)
                            Text(
                                "-${Formatters.usdt(shiftSummary.expensesUsd)}",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = WarmTerracotta
                            )
                        }
                        val expenseSplitParts = buildList {
                            if (shiftSummary.expensesFromBs > 0.009) add("Banco Bs.: -${Formatters.bs(shiftSummary.expensesFromBs)}")
                            if (shiftSummary.expensesFromDivisasUsdt > 0.009) add("Divisas: -${Formatters.usdt(shiftSummary.expensesFromDivisasUsdt)}")
                        }
                        if (expenseSplitParts.isNotEmpty()) {
                            Text(
                                text = expenseSplitParts.joinToString(" · "),
                                fontFamily = ChakraPetchFamily,
                                fontSize = 10.sp,
                                color = StoneGray
                            )
                        }
                    }

                    if (shiftSummary.refundsCount > 0 || shiftSummary.refundsUsd > 0.009) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Reembolsos (${shiftSummary.refundsCount})", fontFamily = FredokaFamily, fontSize = 13.sp, color = WarmTerracotta)
                            Text("-${Formatters.usdt(shiftSummary.refundsUsd)}", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = WarmTerracotta)
                        }
                    }

                    // Highlighted Bank Bs. available for P2P exchange
                    Surface(
                        color = BronzeTint,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChampagneBronze.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "SALDO DISPONIBLE EN BANCO (BS.)",
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.5.sp,
                                        color = StoneGray
                                    )
                                    Text(
                                        Formatters.bs(shiftSummary.bankAvailableBs),
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = DeepGraphite
                                    )
                                }
                                Text(
                                    "= ${Formatters.usdt(shiftSummary.bankAvailableUsdt)}",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = ChampagneBronze
                                )
                            }
                            if (shiftSummary.p2pBsTransferred > 0.009) {
                                Text(
                                    text = "Pasado a Binance: -${Formatters.bs(shiftSummary.p2pBsTransferred)} (+${Formatters.usdt(shiftSummary.p2pUsdtReceived)})",
                                    fontFamily = ChakraPetchFamily,
                                    fontSize = 9.5.sp,
                                    color = SageSuccess
                                )
                            }
                        }
                    }

                    // Final highlighted real USDT cash register total matching Binance
                    Surface(
                        color = DeepGraphite,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Total Real en Caja (Base Binance)",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = ChampagneBronze
                                )
                                Text(
                                    "Divisas/Binance: ${Formatters.usdt(shiftSummary.divisasAvailableUsdt)}",
                                    fontFamily = ChakraPetchFamily,
                                    fontSize = 9.sp,
                                    color = StoneGray
                                )
                            }
                            Text(
                                "${Formatters.usd(shiftSummary.totalRealCashUsdt)} USDT",
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = SurfaceCream,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showP2PDialog = true },
                        enabled = shift != null,
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneBronze, contentColor = DeepGraphite),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1.2f).height(48.dp).testTag("finanzas_p2p_exchange_button")
                    ) {
                        Icon(Icons.Outlined.CurrencyExchange, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "PASAR BS. A BINANCE",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val msg = ShareUtils.buildShiftCloseWhatsAppText(shiftSummary, settings)
                            ShareUtils.openWhatsApp(context, settings.phone, msg)
                        },
                        enabled = shift != null,
                        border = BorderStroke(1.dp, SageSuccess),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(0.95f).height(48.dp).testTag("finanzas_share_cuadre_wa")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = SageSuccess, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "CUADRE WA",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = SageSuccess,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Button(
                    onClick = onGoToCashConfig,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("GESTIONAR CAJA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                }
            }
        }
        // Filterable Expenses History
        SectionCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HISTORIAL DE GASTOS (${filteredExpenses.size})",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = DeepGraphite
                    )
                    Text(
                        text = "-${Formatters.usdt(filteredExpenses.sumOf { it.effectiveRealUsdt(usdtRate) })}",
                        fontFamily = FredokaFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = WarmTerracotta
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryFilter == "TODOS",
                        onClick = { selectedCategoryFilter = "TODOS" },
                        label = { Text("Todos", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepGraphite,
                            selectedLabelColor = SurfaceCream
                        )
                    )
                    ExpenseCategories.ALL.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryFilter == cat,
                            onClick = { selectedCategoryFilter = if (selectedCategoryFilter == cat) "TODOS" else cat },
                            label = { Text(cat, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WarmTerracotta,
                                selectedLabelColor = SurfaceCream
                            )
                        )
                    }
                }

                if (filteredExpenses.isEmpty()) {
                    Text(
                        text = "Sin gastos registrados en esta categoría.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StoneGray
                    )
                } else {
                    filteredExpenses.forEachIndexed { idx, exp ->
                        if (idx > 0) HorizontalDivider(color = BorderSoft)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(color = TerracottaTint, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = exp.category.uppercase(),
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            color = WarmTerracotta,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = Formatters.dateOnly(exp.timestamp),
                                        fontFamily = ChakraPetchFamily,
                                        fontSize = 9.sp,
                                        color = StoneGray
                                    )
                                }
                                Text(
                                    text = exp.description,
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = DeepGraphite
                                )
                                val rateTag = if (exp.isBsExpense && exp.usdtRateUsed > 0.0) " · Tasa ${Formatters.rate(exp.usdtRateUsed)}" else ""
                                Text(
                                    text = "${exp.paymentMethod.uppercase()}$rateTag",
                                    fontFamily = ChakraPetchFamily,
                                    fontSize = 9.sp,
                                    color = StoneGray
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                val realExpUsdt = exp.effectiveRealUsdt(usdtRate)
                                if (exp.isBsExpense) {
                                    Text(
                                        text = "-${Formatters.bs(exp.effectiveOriginalAmount)}",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        color = WarmTerracotta
                                    )
                                    Text(
                                        text = Formatters.usdt(realExpUsdt),
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.sp,
                                        color = StoneGray
                                    )
                                } else {
                                    Text(
                                        text = "-${Formatters.usd(exp.effectiveOriginalAmount)}",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = WarmTerracotta
                                    )
                                    Text(
                                        text = "${Formatters.usdt(realExpUsdt)} · Divisas",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.sp,
                                        color = StoneGray
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteExpense(exp) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Eliminar gasto ${exp.description}",
                                    tint = StoneGray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showExpenseDialog) {
        RegisterExpenseDialog(
            usdtRate = usdtRate,
            onDismiss = { showExpenseDialog = false },
            onSave = { desc, amt, isUsd, category, paymentMethod, timestamp ->
                onAddExpense(desc, amt, isUsd, category, paymentMethod, timestamp)
                showExpenseDialog = false
            }
        )
    }

    if (showP2PDialog) {
        TransferBsToBinanceDialog(
            availableBankBs = shiftSummary.bankAvailableBs,
            currentUsdtRate = usdtRate,
            onDismiss = { showP2PDialog = false },
            onConfirm = { amountBs, binanceRateUsed, notes ->
                onRecordP2PExchange(amountBs, binanceRateUsed, notes)
                showP2PDialog = false
            }
        )
    }

    if (editingProduct != null && onSaveProduct != null) {
        ProductEditorDialog(
            initial = editingProduct,
            categories = settings.customCategories,
            activeRate = usdtRate,
            onAddCategory = { onAddCategory?.invoke(it) },
            onMessage = { onMessage?.invoke(it) },
            onDismiss = { editingProduct = null },
            onSave = { prod, vars ->
                onSaveProduct(prod, vars)
                editingProduct = null
            },
            bcvRate = settings.bcvRate,
            binanceRate = settings.binanceRate
        )
    }
}

@Composable
private fun MarginMetricMiniTile(
    title: String,
    level: ProfitMarginLevel,
    percent: Double,
    hasData: Boolean,
    modifier: Modifier = Modifier
) {
    val st = marginVisualStyle(level)
    Surface(
        color = SurfaceCream,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BorderSoft),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                color = StoneGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (hasData) formatMarginPercent(percent, decimals = 0) else "—",
                fontFamily = FredokaFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = if (hasData) st.contentColor else StoneGray
            )
            Text(
                text = if (hasData) level.label else "Sin datos",
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = if (hasData) st.contentColor else StoneGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
