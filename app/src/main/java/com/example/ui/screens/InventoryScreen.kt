package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ColorVariantEntity
import com.example.data.CrossRateCalculator
import com.example.data.ProductEntity
import com.example.data.ProductWithVariants
import com.example.data.ProfitMarginLevel
import com.example.data.StoreSettings
import com.example.ui.components.MarginHealthBadge
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.SectionCard
import com.example.ui.components.formatMarginPercent
import com.example.ui.components.marginVisualStyle
import com.example.ui.components.wholesaleRateStyle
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
import kotlinx.coroutines.launch

@Composable
fun InventoryScreen(
    products: List<ProductWithVariants>,
    settings: StoreSettings,
    onSaveProduct: (ProductEntity, List<ColorVariantEntity>) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onAddCategory: (String) -> Unit,
    onRenameCategory: (oldName: String, newName: String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onMoveCategory: (index: Int, delta: Int) -> Unit,
    onExportCsv: suspend () -> String,
    onDownloadTemplate: suspend () -> String,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var lowStockOnly by remember { mutableStateOf(false) }
    var marginFilter by remember { mutableStateOf<ProfitMarginLevel?>(null) }
    var editingProduct by remember { mutableStateOf<ProductWithVariants?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showToolsMenu by remember { mutableStateOf(false) }
    var deleteConfirmProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        val content = pendingCsvContent
        if (uri != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                onMessage("Archivo CSV guardado")
            }.onFailure { onMessage("No se pudo guardar CSV") }
        }
        pendingCsvContent = null
    }

    val activeRate = settings.rateFor(settings.defaultRateType)
    val lowStockCount = remember(products) { products.count { it.isLowStock } }
    val marginCounts = remember(products) {
        products.groupingBy { it.profitMarginLevel }.eachCount()
    }
    val filtered = remember(products, searchQuery, lowStockOnly, marginFilter) {
        val q = searchQuery.trim().lowercase()
        products.filter { pwv ->
            val matchesStock = !lowStockOnly || pwv.isLowStock
            val matchesMargin = marginFilter == null || pwv.profitMarginLevel == marginFilter
            val matchesQuery = q.isEmpty() ||
                pwv.product.name.lowercase().contains(q) ||
                pwv.product.sku.lowercase().contains(q) ||
                pwv.product.barcode.lowercase().contains(q)
            matchesStock && matchesMargin && matchesQuery
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header Row (Import button moved to Más; category bar removed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Inventario",
                        style = MaterialTheme.typography.headlineMedium,
                        color = DeepGraphite
                    )
                    Text(
                        text = "${products.size} productos · ${Formatters.qty(products.sumOf { it.totalStockDecimal })} unidades",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 11.sp,
                        color = StoneGray
                    )
                }

                // Compact low-stock filter pill
                Surface(
                    color = if (lowStockOnly) WarmTerracotta else TerracottaTint,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, WarmTerracotta.copy(alpha = 0.45f)),
                    onClick = { lowStockOnly = !lowStockOnly },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("inventory_low_stock_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.WarningAmber,
                            contentDescription = "Filtrar productos con bajo stock",
                            tint = if (lowStockOnly) SurfaceCream else WarmTerracotta,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Bajo ($lowStockCount)",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (lowStockOnly) SurfaceCream else WarmTerracotta
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showToolsMenu = true },
                        modifier = Modifier.testTag("inventory_tools_menu_button")
                    ) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = "Opciones de inventario",
                            tint = DeepGraphite
                        )
                    }
                    DropdownMenu(
                        expanded = showToolsMenu,
                        onDismissRequest = { showToolsMenu = false }
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Outlined.Category, contentDescription = null, tint = ChampagneBronze)
                            },
                            text = { Text("Gestionar categorías", fontFamily = FredokaFamily) },
                            onClick = {
                                showToolsMenu = false
                                showCategoryManager = true
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Outlined.Download, contentDescription = null, tint = ChampagneBronze)
                            },
                            text = { Text("Exportar CSV", fontFamily = FredokaFamily) },
                            onClick = {
                                showToolsMenu = false
                                scope.launch {
                                    pendingCsvContent = onExportCsv()
                                    saveCsvLauncher.launch("inventario_alionshop.csv")
                                }
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Outlined.Download, contentDescription = null, tint = StoneGray)
                            },
                            text = { Text("Descargar plantilla CSV", fontFamily = FredokaFamily) },
                            onClick = {
                                showToolsMenu = false
                                scope.launch {
                                    pendingCsvContent = onDownloadTemplate()
                                    saveCsvLauncher.launch("plantilla_alionshop.csv")
                                }
                            }
                        )
                    }
                }
            }

            // Compact, low-height Search Bar (by SKU/code or product name) with quick clear button
            Surface(
                color = SurfaceCream,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (searchQuery.isNotBlank()) ChampagneBronze else BorderSoft
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .heightIn(min = 42.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = null,
                        tint = StoneGray,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Buscar por SKU, código o nombre...",
                                fontFamily = FredokaFamily,
                                fontSize = 13.sp,
                                color = StoneGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = FredokaFamily,
                                fontSize = 14.sp,
                                color = DeepGraphite
                            ),
                            cursorBrush = SolidColor(ChampagneBronze),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inventory_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clickable { searchQuery = "" }
                                .testTag("inventory_search_clear")
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Limpiar búsqueda",
                                tint = StoneGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Compact Profit Margin Filter Strip
            if (products.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val allSelected = marginFilter == null
                    Surface(
                        color = if (allSelected) DeepGraphite else SurfaceCream,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, if (allSelected) DeepGraphite else BorderSoft),
                        onClick = { marginFilter = null },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inventory_margin_filter_all")
                    ) {
                        Text(
                            text = "Margen: Todos (${products.size})",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (allSelected) SurfaceCream else DeepGraphite,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    val filterLevels = buildList {
                        add(ProfitMarginLevel.BAD)
                        add(ProfitMarginLevel.GOOD)
                        add(ProfitMarginLevel.EXCELLENT)
                        if ((marginCounts[ProfitMarginLevel.NO_COST] ?: 0) > 0) {
                            add(ProfitMarginLevel.NO_COST)
                        }
                    }
                    filterLevels.forEach { level ->
                        val count = marginCounts[level] ?: 0
                        val selected = marginFilter == level
                        val style = marginVisualStyle(level)
                        Surface(
                            color = if (selected) style.contentColor else style.containerColor,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, if (selected) style.contentColor else style.borderColor),
                            onClick = { marginFilter = if (selected) null else level },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("inventory_margin_filter_${level.name.lowercase()}")
                        ) {
                            Text(
                                text = "${level.label} ($count)",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (selected) SurfaceCream else style.contentColor,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "Sin resultados para \"$searchQuery\""
                                marginFilter != null -> "No hay productos con margen \"${marginFilter!!.label}\"."
                                lowStockOnly -> "No hay productos por agotarse."
                                else -> "Aún no tienes productos en inventario."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = StoneGray
                        )
                        if (searchQuery.isNotBlank() || lowStockOnly || marginFilter != null) {
                            TextButton(onClick = {
                                searchQuery = ""
                                lowStockOnly = false
                                marginFilter = null
                            }) {
                                Text("Limpiar filtros", fontFamily = ChakraPetchFamily, color = ChampagneBronze)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.product.id }) { pwv ->
                        val p = pwv.product

                        SectionCard(
                            borderColor = if (pwv.isLowStock) WarmTerracotta.copy(alpha = 0.6f) else BorderSoft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingProduct = pwv }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                            text = "${p.sku.ifBlank { "SIN-SKU" }} · ${p.category.uppercase()}",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = StoneGray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = p.name,
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 17.sp,
                                            color = DeepGraphite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val invCross = remember(p.priceUsd, settings.bcvRate, settings.binanceRate) {
                                            CrossRateCalculator.calculate(p.priceUsd, settings.bcvRate, settings.binanceRate)
                                        }
                                        val invHasGap = remember(settings.bcvRate, settings.binanceRate) {
                                            CrossRateCalculator.hasRateGap(settings.bcvRate, settings.binanceRate)
                                        }
                                        Text(
                                            text = if (invHasGap) {
                                                "${Formatters.usd(p.priceUsd)}  ·  ${Formatters.bs(invCross.bsAtBinance)}  (Ref. BCV ${Formatters.usd(invCross.equivBcvFromBinanceUsd)})"
                                            } else {
                                                "${Formatters.usd(p.priceUsd)} (${Formatters.bs(invCross.bsAtBinance)})"
                                            },
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.5.sp,
                                            color = DeepGraphite,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (pwv.hasDivisaDiscount) {
                                            val divStyle = marginVisualStyle(pwv.divisaMarginLevel)
                                            val divMarginText = if (pwv.divisaMarginLevel != ProfitMarginLevel.NO_COST) {
                                                " · ${formatMarginPercent(pwv.divisaMarginPercent)} ${pwv.divisaMarginLevel.label}"
                                            } else ""
                                            Text(
                                                text = "Divisa (USD/Binance): ${Formatters.usd(p.divisaPriceUsd)}$divMarginText",
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = if (pwv.divisaMarginLevel == ProfitMarginLevel.NO_COST) ChampagneBronze else divStyle.contentColor
                                            )
                                        }
                                        if (p.allowIndividualSale) {
                                            Text(
                                                text = "Ind.: Dama ${Formatters.usd(pwv.effectiveDamaPriceUsd)} · Cab. ${Formatters.usd(pwv.effectiveCaballeroPriceUsd)}",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp,
                                                color = ChampagneBronze
                                            )
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (pwv.profitMarginLevel == ProfitMarginLevel.NO_COST) {
                                                    "Costo: sin registrar"
                                                } else {
                                                    val sign = if (pwv.unitProfitUsd >= 0.0) "+" else ""
                                                    "Costo ${Formatters.usd(p.costUsd)} · Gan. $sign${Formatters.usd(pwv.unitProfitUsd)}"
                                                },
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp,
                                                color = StoneGray,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            MarginHealthBadge(
                                                level = pwv.profitMarginLevel,
                                                marginPercent = pwv.profitMarginPercent,
                                                compact = true,
                                                modifier = Modifier.testTag("margin_badge_prod_${p.id}")
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { editingProduct = pwv },
                                            modifier = Modifier.testTag("edit_prod_${p.id}")
                                        ) {
                                            Icon(
                                                Icons.Outlined.Edit,
                                                contentDescription = "Editar producto",
                                                tint = DeepGraphite,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { deleteConfirmProduct = p },
                                            modifier = Modifier.testTag("del_prod_${p.id}")
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Eliminar producto",
                                                tint = WarmTerracotta,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }

                                // Clean Footer: Wholesale / Set / Loose piece badges + Decimal Total Stock
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.weight(1f, fill = false)
                                    ) {
                                        if (!p.isActive) {
                                            Surface(
                                                color = TerracottaTint,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "INACTIVO",
                                                    fontFamily = ChakraPetchFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 9.sp,
                                                    color = WarmTerracotta,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        pwv.loosePieceLabel?.let { looseLabel ->
                                            Surface(
                                                color = BronzeTint,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, ChampagneBronze)
                                            ) {
                                                Text(
                                                    text = looseLabel,
                                                    fontFamily = ChakraPetchFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 9.sp,
                                                    color = DeepGraphite,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (p.allowIndividualSale && pwv.loosePieceLabel == null) {
                                            Surface(
                                                color = SurfaceCream,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, ChampagneBronze.copy(alpha = 0.6f))
                                            ) {
                                                Text(
                                                    text = "Set / Dama / Cab.",
                                                    fontFamily = ChakraPetchFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 9.sp,
                                                    color = DeepGraphite,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (pwv.hasWholesaleDiscount && pwv.loosePieceLabel == null) {
                                            val wType = pwv.wholesaleRateTypeEnum
                                            val wStyle = wholesaleRateStyle(wType)
                                            Surface(
                                                color = wStyle.containerColor,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, wStyle.borderColor)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.LocalOffer,
                                                        contentDescription = null,
                                                        tint = wStyle.contentColor,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "Mayor ${p.wholesaleMinQty}+ · ${wType.shortLabel} → ${Formatters.usd(pwv.effectiveWholesaleUnitPriceUsd)}",
                                                        fontFamily = ChakraPetchFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.sp,
                                                        color = wStyle.contentColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (pwv.isLowStock) {
                                            Surface(
                                                color = TerracottaTint,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "BAJO",
                                                    fontFamily = ChakraPetchFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 9.sp,
                                                    color = WarmTerracotta,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Surface(
                                            color = if (pwv.isLowStock) TerracottaTint else BronzeTint,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            val unitSuffix = if (p.allowIndividualSale) " sets" else " u."
                                            Text(
                                                text = "Stock: ${Formatters.qty(pwv.totalStockDecimal)}$unitSuffix",
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (pwv.isLowStock) WarmTerracotta else DeepGraphite,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = DeepGraphite,
            contentColor = ChampagneBronze,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_product_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Agregar nuevo producto")
        }
    }

    if (showAddDialog || editingProduct != null) {
        ProductEditorDialog(
            initial = editingProduct,
            categories = settings.customCategories,
            activeRate = activeRate,
            onAddCategory = onAddCategory,
            onMessage = onMessage,
            onDismiss = {
                showAddDialog = false
                editingProduct = null
            },
            onSave = { prod, vars ->
                onSaveProduct(prod, vars)
                showAddDialog = false
                editingProduct = null
            },
            bcvRate = settings.bcvRate,
            binanceRate = settings.binanceRate
        )
    }

    if (showCategoryManager) {
        CategoryManagerDialog(
            categories = settings.customCategories,
            products = products,
            onAddCategory = onAddCategory,
            onRenameCategory = onRenameCategory,
            onDeleteCategory = onDeleteCategory,
            onMoveCategory = onMoveCategory,
            onDismiss = { showCategoryManager = false }
        )
    }

    deleteConfirmProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { deleteConfirmProduct = null },
            containerColor = SurfaceCream,
            title = { Text("Eliminar producto", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("¿Deseas eliminar \"${prod.name}\" del inventario?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(prod)
                        deleteConfirmProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmTerracotta)
                ) { Text("ELIMINAR", fontFamily = ChakraPetchFamily) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmProduct = null }) {
                    Text("CANCELAR", color = StoneGray)
                }
            }
        )
    }
}
