package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.ColorVariantEntity
import com.example.data.CrossRateCalculator
import com.example.data.ProductCategories
import com.example.data.ProductEntity
import com.example.data.ProductWithVariants
import com.example.data.ProfitMarginEvaluator
import com.example.data.ProfitMarginLevel
import com.example.data.SetStockCalculator
import com.example.data.SetStockState
import com.example.data.WholesaleCalculator
import com.example.data.WholesaleRateType
import com.example.ui.components.MarginHealthBadge
import com.example.ui.components.MarginScaleBar
import com.example.ui.components.ProductThumbnail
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
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarmTerracotta
import com.example.utils.Formatters
import com.example.utils.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductEditorDialog(
    initial: ProductWithVariants?,
    categories: List<String>,
    activeRate: Double,
    onAddCategory: (String) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ProductEntity, List<ColorVariantEntity>) -> Unit,
    bcvRate: Double = activeRate,
    binanceRate: Double = activeRate
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val base = initial?.product
    val availableCategories = remember(categories, base?.category) {
        val list = categories.toMutableList()
        val cur = base?.category?.trim().orEmpty()
        if (cur.isNotEmpty() && list.none { it.equals(cur, ignoreCase = true) }) {
            list.add(cur)
        }
        if (list.isEmpty()) list.add(ProductCategories.FALLBACK_CATEGORY)
        list
    }

    var name by remember { mutableStateOf(base?.name.orEmpty()) }
    var sku by remember { mutableStateOf(base?.sku.orEmpty()) }
    var barcode by remember { mutableStateOf(base?.barcode.orEmpty()) }
    var category by remember { mutableStateOf(base?.category ?: availableCategories.first()) }
    var showQuickCategoryDialog by remember { mutableStateOf(false) }
    var quickCategoryText by remember { mutableStateOf("") }

    var costText by remember { mutableStateOf(base?.costUsd?.takeIf { it > 0.0 }?.toString().orEmpty()) }
    var priceText by remember { mutableStateOf(base?.priceUsd?.takeIf { it > 0.0 }?.toString().orEmpty()) }
    var divisaPriceText by remember {
        mutableStateOf(if ((base?.divisaPriceUsd ?: 0.0) > 0.0) base!!.divisaPriceUsd.toString() else "")
    }
    var totalStockText by remember {
        mutableStateOf(Formatters.qty(initial?.totalStockDecimal ?: 0.0))
    }
    var minStockText by remember { mutableStateOf((base?.minStock ?: 2).toString()) }
    var notes by remember { mutableStateOf(base?.notes.orEmpty()) }
    var drawableResName by remember { mutableStateOf(base?.drawableResName.orEmpty()) }
    var imageBase64 by remember { mutableStateOf(base?.imageBase64.orEmpty()) }
    var isCompressingPhoto by remember { mutableStateOf(false) }
    var isActive by remember { mutableStateOf(base?.isActive ?: true) }

    // Individual sale for Set products (e.g., couple watch sets: Dama / Caballero)
    var allowIndividualSale by remember { mutableStateOf(base?.allowIndividualSale ?: false) }
    var damaPriceText by remember {
        mutableStateOf(if ((base?.damaPriceUsd ?: 0.0) > 0.0) Formatters.qty(base!!.damaPriceUsd) else "")
    }
    var caballeroPriceText by remember {
        mutableStateOf(if ((base?.caballeroPriceUsd ?: 0.0) > 0.0) Formatters.qty(base!!.caballeroPriceUsd) else "")
    }
    var loosePieceIsDama by remember {
        mutableStateOf(
            if ((base?.looseDamaQty ?: 0) > 0 && (base?.looseCaballeroQty ?: 0) == 0) true
            else if ((base?.looseCaballeroQty ?: 0) > 0 && (base?.looseDamaQty ?: 0) == 0) false
            else true
        )
    }

    // Wholesale discount per SKU
    var wholesaleEnabled by remember {
        mutableStateOf((base?.wholesaleMinQty ?: 0) > 0 && ((base?.wholesalePriceUsd ?: 0.0) > 0.0 || (base?.wholesaleDiscountPct ?: 0.0) > 0.0))
    }
    var wholesaleUsePercent by remember {
        mutableStateOf((base?.wholesaleDiscountPct ?: 0.0) > 0.0 && (base?.wholesalePriceUsd ?: 0.0) <= 0.0)
    }
    var wholesaleMinQtyText by remember {
        mutableStateOf(if ((base?.wholesaleMinQty ?: 0) > 0) base!!.wholesaleMinQty.toString() else "3")
    }
    var wholesalePriceText by remember {
        mutableStateOf(if ((base?.wholesalePriceUsd ?: 0.0) > 0.0) base!!.wholesalePriceUsd.toString() else "")
    }
    var wholesalePctText by remember {
        mutableStateOf(if ((base?.wholesaleDiscountPct ?: 0.0) > 0.0) base!!.wholesaleDiscountPct.toString() else "")
    }
    var wholesaleRateType by remember {
        mutableStateOf(WholesaleRateType.fromName(base?.wholesaleRateType))
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isCompressingPhoto = true
            scope.launch {
                val encoded = ImageUtils.compressUriToBase64(context, uri)
                if (encoded != null) {
                    imageBase64 = encoded
                    drawableResName = ""
                } else {
                    onMessage("No se pudo procesar la foto seleccionada")
                }
                isCompressingPhoto = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            isCompressingPhoto = true
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    ImageUtils.compressBitmapToBase64(bitmap)
                }
                imageBase64 = encoded
                drawableResName = ""
                isCompressingPhoto = false
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) cameraLauncher.launch(null)
        else onMessage("Permiso de cámara denegado")
    }

    val hasAnyPhoto = imageBase64.isNotBlank() || drawableResName.isNotBlank()
    val costVal = costText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val priceVal = priceText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val divisaVal = divisaPriceText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val marginPct = ProfitMarginEvaluator.marginPercent(priceVal, costVal)
    val marginLevel = ProfitMarginEvaluator.classify(priceVal, costVal)
    val unitProfit = priceVal - costVal
    val divisaMarginPct = ProfitMarginEvaluator.marginPercent(divisaVal, costVal)
    val divisaMarginLevel = ProfitMarginEvaluator.classify(divisaVal, costVal)
    val wholesaleMinQty = wholesaleMinQtyText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val wPriceInput = wholesalePriceText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val wPctInput = wholesalePctText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 99.0) ?: 0.0
    val previewWholesaleUnit = WholesaleCalculator.computeWholesaleUnitPrice(
        regularPrice = priceVal,
        wholesalePriceUsd = if (!wholesaleUsePercent) wPriceInput else 0.0,
        wholesaleDiscountPct = if (wholesaleUsePercent) wPctInput else 0.0
    )
    val parsedStockDecimal = totalStockText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val stockHalfSteps = kotlin.math.round(parsedStockDecimal * 2.0).toInt().coerceAtLeast(0)
    val hasLooseHalfSet = allowIndividualSale && (stockHalfSteps % 2 == 1)
    val damaInputVal = damaPriceText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val caballeroInputVal = caballeroPriceText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val effectiveDamaVal = SetStockCalculator.effectiveIndividualPrice(priceVal, damaInputVal)
    val effectiveCaballeroVal = SetStockCalculator.effectiveIndividualPrice(priceVal, caballeroInputVal)
    val effectiveDamaDivisaVal = SetStockCalculator.effectiveIndividualDivisaPrice(
        priceVal,
        if (divisaVal > 0.0 && divisaVal < priceVal) divisaVal else priceVal,
        effectiveDamaVal
    )
    val effectiveCaballeroDivisaVal = SetStockCalculator.effectiveIndividualDivisaPrice(
        priceVal,
        if (divisaVal > 0.0 && divisaVal < priceVal) divisaVal else priceVal,
        effectiveCaballeroVal
    )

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
                .heightIn(max = 790.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (base == null) "Nuevo Producto" else "Editar Producto",
                        style = MaterialTheme.typography.headlineSmall,
                        color = DeepGraphite
                    )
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
                    // Product Photo Picker
                    Surface(
                        color = SurfaceCream,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BorderSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProductThumbnail(
                                drawableResName = drawableResName,
                                imageBase64 = imageBase64,
                                contentDescription = name.ifBlank { "Foto del producto" },
                                size = 64.dp,
                                cornerRadius = 14.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "FOTO DEL PRODUCTO",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = StoneGray
                                )
                                if (isCompressingPhoto) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = ChampagneBronze
                                        )
                                        Text("Optimizando imagen...", style = MaterialTheme.typography.bodySmall, color = StoneGray)
                                    }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                galleryLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            border = BorderStroke(1.dp, ChampagneBronze),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.height(38.dp).testTag("pick_product_gallery_button")
                                        ) {
                                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("GALERÍA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = DeepGraphite)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.CAMERA
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) cameraLauncher.launch(null)
                                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            },
                                            border = BorderStroke(1.dp, BorderSoft),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.height(38.dp).testTag("take_product_photo_button")
                                        ) {
                                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = DeepGraphite, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("CÁMARA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = DeepGraphite)
                                        }
                                        if (hasAnyPhoto) {
                                            IconButton(
                                                onClick = {
                                                    imageBase64 = ""
                                                    drawableResName = ""
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Quitar foto",
                                                    tint = WarmTerracotta,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nombre del producto *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("prod_name_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sku,
                            onValueChange = { sku = it },
                            label = { Text("SKU / Código") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("prod_sku_input")
                        )
                        OutlinedTextField(
                            value = barcode,
                            onValueChange = { barcode = it },
                            label = { Text("Código barras") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("CATEGORÍA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = StoneGray)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        availableCategories.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat, fontFamily = FredokaFamily, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChampagneBronze,
                                    selectedLabelColor = DeepGraphite
                                )
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = {
                                quickCategoryText = ""
                                showQuickCategoryDialog = true
                            },
                            leadingIcon = {
                                Icon(Icons.Outlined.Add, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(15.dp))
                            },
                            label = { Text("Nueva categoría", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = ChampagneBronze) },
                            border = FilterChipDefaults.filterChipBorder(enabled = true, selected = false, borderColor = ChampagneBronze),
                            modifier = Modifier.testTag("quick_add_category_chip")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = costText,
                            onValueChange = { costText = it },
                            label = { Text("Costo USD") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("prod_cost_input")
                        )
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it },
                            label = { Text("Precio Regular USD *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("prod_price_input")
                        )
                    }

                    if (priceVal > 0.0) {
                        val livePriceCross = CrossRateCalculator.calculate(priceVal, bcvRate, binanceRate)
                        Surface(
                            color = BronzeTint,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ChampagneBronze.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth().testTag("prod_price_bcv_live_ref")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${Formatters.usd(livePriceCross.equivBcvFromBinanceUsd)} a tasa BCV ($)",
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = DeepGraphite
                                )
                                Text(
                                    text = Formatters.bs(livePriceCross.bsAtBinance),
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = ChampagneBronze
                                )
                            }
                        }
                    }

                    val marginStyle = marginVisualStyle(marginLevel)
                    Surface(
                        color = marginStyle.containerColor,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, marginStyle.borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_margin_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "MARGEN DE GANANCIA REGULAR",
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = StoneGray
                                    )
                                    val detailText = when (marginLevel) {
                                        ProfitMarginLevel.NO_COST -> "Ingresa costo y precio para evaluar"
                                        else -> {
                                            val sign = if (unitProfit >= 0.0) "+" else ""
                                            val pCross = CrossRateCalculator.calculate(priceVal, bcvRate, binanceRate)
                                            if (CrossRateCalculator.hasRateGap(bcvRate, binanceRate)) {
                                                "Gan. $sign${Formatters.usd(unitProfit)}/u. · ${Formatters.bs(pCross.bsAtBinance)} (Ref. BCV ${Formatters.usd(pCross.equivBcvFromBinanceUsd)})"
                                            } else {
                                                "Gan. $sign${Formatters.usd(unitProfit)}/u. · ${Formatters.bs(pCross.bsAtBinance)}"
                                            }
                                        }
                                    }
                                    Text(
                                        text = detailText,
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = DeepGraphite
                                    )
                                }
                                MarginHealthBadge(
                                    level = marginLevel,
                                    marginPercent = marginPct,
                                    decimals = 1
                                )
                            }

                            MarginScaleBar(
                                marginPercent = marginPct,
                                level = marginLevel,
                                showLegend = true
                            )

                            if (divisaVal > 0.0 && divisaVal < priceVal) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Margen precio divisa (${Formatters.usd(divisaVal)})",
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = DeepGraphite
                                    )
                                    MarginHealthBadge(
                                        level = divisaMarginLevel,
                                        marginPercent = divisaMarginPct,
                                        decimals = 1,
                                        compact = true
                                    )
                                }
                            }
                        }
                    }

                    // Stock Total (acepta decimales 0.5 cuando es venta individual de Set)
                    Surface(
                        color = SurfaceCream,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BorderSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (allowIndividualSale) "INVENTARIO (SETS, ADMITE 0.5)" else "INVENTARIO (STOCK TOTAL)",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = StoneGray
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = totalStockText,
                                    onValueChange = { raw ->
                                        totalStockText = if (allowIndividualSale) {
                                            raw.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }
                                        } else {
                                            raw.filter { ch -> ch.isDigit() }
                                        }
                                    },
                                    label = { Text(if (allowIndividualSale) "Stock sets (ej: 1.5) *" else "Stock disponible (u.) *") },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (allowIndividualSale) KeyboardType.Decimal else KeyboardType.Number
                                    ),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("prod_total_stock_input")
                                )
                                OutlinedTextField(
                                    value = minStockText,
                                    onValueChange = { minStockText = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Alerta mínimo") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (hasLooseHalfSet) {
                                Text(
                                    text = "PIEZA SUELTA RESTANTE (0.5 SET)",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = ChampagneBronze
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = loosePieceIsDama,
                                        onClick = { loosePieceIsDama = true },
                                        label = {
                                            Text(
                                                "Queda: 1 Dama",
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ChampagneBronze,
                                            selectedLabelColor = DeepGraphite
                                        ),
                                        modifier = Modifier.testTag("loose_piece_dama_chip")
                                    )
                                    FilterChip(
                                        selected = !loosePieceIsDama,
                                        onClick = { loosePieceIsDama = false },
                                        label = {
                                            Text(
                                                "Queda: 1 Caballero",
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DeepGraphite,
                                            selectedLabelColor = ChampagneBronze
                                        ),
                                        modifier = Modifier.testTag("loose_piece_caballero_chip")
                                    )
                                }
                            }
                        }
                    }

                    // Venta Individual (Dama / Caballero) para productos tipo Set
                    Surface(
                        color = if (allowIndividualSale) BronzeTint else SurfaceCream,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (allowIndividualSale) ChampagneBronze else BorderSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Permitir venta individual (Dama / Caballero)",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = DeepGraphite
                                    )
                                    Text(
                                        text = "Para sets de pareja: cada pieza descuenta 0.5 del stock",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StoneGray
                                    )
                                }
                                Switch(
                                    checked = allowIndividualSale,
                                    onCheckedChange = { allowIndividualSale = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = SurfaceCream,
                                        checkedTrackColor = ChampagneBronze
                                    ),
                                    modifier = Modifier.testTag("prod_individual_sale_switch")
                                )
                            }

                            if (allowIndividualSale) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            if (priceVal > 0.0) {
                                                val half = Formatters.qty(kotlin.math.round((priceVal / 2.0) * 100.0) / 100.0)
                                                damaPriceText = half
                                                caballeroPriceText = half
                                            }
                                        },
                                        label = {
                                            Text(
                                                "Mitad del set",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp
                                            )
                                        },
                                        modifier = Modifier.testTag("fill_half_set_chip")
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val ref = damaPriceText.ifBlank { caballeroPriceText }
                                            if (ref.isNotBlank()) {
                                                damaPriceText = ref
                                                caballeroPriceText = ref
                                            }
                                        },
                                        label = {
                                            Text(
                                                "Igualar precios",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp
                                            )
                                        },
                                        modifier = Modifier.testTag("equalize_individual_prices_chip")
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = damaPriceText,
                                        onValueChange = { damaPriceText = it },
                                        label = { Text("Precio individual Dama ($)") },
                                        placeholder = { Text(if (priceVal > 0) Formatters.qty(priceVal / 2.0) else "Opcional") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("prod_dama_price_input")
                                    )
                                    OutlinedTextField(
                                        value = caballeroPriceText,
                                        onValueChange = { caballeroPriceText = it },
                                        label = { Text("Precio individual Caballero ($)") },
                                        placeholder = { Text(if (priceVal > 0) Formatters.qty(priceVal / 2.0) else "Opcional") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("prod_caballero_price_input")
                                    )
                                }

                                if (priceVal > 0.0) {
                                    Surface(
                                        color = SurfaceCream,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, BorderSoft),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            val hasDiv = divisaVal > 0.0 && divisaVal < priceVal
                                            Text(
                                                text = buildString {
                                                    append("Dama: ${Formatters.usd(effectiveDamaVal)} (${Formatters.bs(effectiveDamaVal * activeRate)})")
                                                    if (hasDiv) append(" · Divisa ${Formatters.usd(effectiveDamaDivisaVal)}")
                                                },
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                color = DeepGraphite
                                            )
                                            Text(
                                                text = buildString {
                                                    append("Caballero: ${Formatters.usd(effectiveCaballeroVal)} (${Formatters.bs(effectiveCaballeroVal * activeRate)})")
                                                    if (hasDiv) append(" · Divisa ${Formatters.usd(effectiveCaballeroDivisaVal)}")
                                                },
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                color = DeepGraphite
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Descuento al mayor por SKU
                    Surface(
                        color = if (wholesaleEnabled) SageTint else SurfaceCream,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (wholesaleEnabled) SageSuccess.copy(alpha = 0.5f) else BorderSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        Icons.Outlined.LocalOffer,
                                        contentDescription = null,
                                        tint = if (wholesaleEnabled) SageSuccess else StoneGray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Agregar descuento al mayor",
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = DeepGraphite
                                        )
                                        Text(
                                            text = "Solo aplica alcanzando el mínimo de este mismo SKU",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StoneGray
                                        )
                                    }
                                }
                                Switch(
                                    checked = wholesaleEnabled,
                                    onCheckedChange = { wholesaleEnabled = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = SurfaceCream,
                                        checkedTrackColor = SageSuccess
                                    ),
                                    modifier = Modifier.testTag("prod_wholesale_switch")
                                )
                            }

                            if (wholesaleEnabled) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = !wholesaleUsePercent,
                                        onClick = { wholesaleUsePercent = false },
                                        label = { Text("Precio mayorista ($)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DeepGraphite,
                                            selectedLabelColor = SurfaceCream
                                        )
                                    )
                                    FilterChip(
                                        selected = wholesaleUsePercent,
                                        onClick = { wholesaleUsePercent = true },
                                        label = { Text("Descuento (%)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DeepGraphite,
                                            selectedLabelColor = SurfaceCream
                                        )
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = wholesaleMinQtyText,
                                        onValueChange = { wholesaleMinQtyText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Mín. mismo SKU") },
                                        placeholder = { Text("Ej: 3") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("prod_wholesale_min_qty_input")
                                    )
                                    if (!wholesaleUsePercent) {
                                        OutlinedTextField(
                                            value = wholesalePriceText,
                                            onValueChange = { wholesalePriceText = it },
                                            label = { Text("Precio mayor ($)") },
                                            placeholder = { Text("Ej: 18.00") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("prod_wholesale_price_input")
                                        )
                                    } else {
                                        OutlinedTextField(
                                            value = wholesalePctText,
                                            onValueChange = { wholesalePctText = it },
                                            label = { Text("Descuento (%)") },
                                            placeholder = { Text("Ej: 15") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("prod_wholesale_pct_input")
                                        )
                                    }
                                }

                                // Single clean read-only box showing Bs equivalent at Binance USDT rate
                                val safeBinance = if (binanceRate > 0.0) binanceRate else if (bcvRate > 0.0) bcvRate else 52.0
                                val wholesaleBsBinance = previewWholesaleUnit * safeBinance
                                Surface(
                                    color = SurfaceCream,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, ChampagneBronze.copy(alpha = 0.65f)),
                                    modifier = Modifier.fillMaxWidth().testTag("prod_wholesale_bs_binance_box")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Ref. en Bs (Binance USDT)",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = ChampagneBronze,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Text(
                                            text = if (previewWholesaleUnit > 0.0) Formatters.bs(wholesaleBsBinance) else Formatters.bs(0.0),
                                            fontFamily = FredokaFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 17.sp,
                                            color = DeepGraphite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (wholesaleMinQty > 0 && previewWholesaleUnit < priceVal && priceVal > 0.0) {
                                    val unitSave = priceVal - previewWholesaleUnit
                                    val wMarginPct = ProfitMarginEvaluator.marginPercent(previewWholesaleUnit, costVal)
                                    val wMarginLevel = ProfitMarginEvaluator.classify(previewWholesaleUnit, costVal)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "✓ Llevando $wholesaleMinQty+: ${Formatters.usd(previewWholesaleUnit)} c/u (ahorra ${Formatters.usd(unitSave)}/u.)",
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = SageSuccess
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Margen mayorista:",
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.5.sp,
                                                color = StoneGray
                                            )
                                            MarginHealthBadge(
                                                level = wMarginLevel,
                                                marginPercent = wMarginPct,
                                                decimals = 1,
                                                compact = true
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notas / descripción") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Producto activo en tienda",
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = DeepGraphite
                            )
                            Text(
                                text = "Disponible en catálogo y Nueva Venta",
                                style = MaterialTheme.typography.bodySmall,
                                color = StoneGray
                            )
                        }
                        Switch(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SurfaceCream,
                                checkedTrackColor = SageSuccess
                            ),
                            modifier = Modifier.testTag("prod_active_switch")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (name.isBlank() || priceVal <= 0.0) return@Button
                        val setState = if (allowIndividualSale) {
                            val halfSteps = kotlin.math.round(parsedStockDecimal * 2.0).toInt().coerceAtLeast(0)
                            val full = halfSteps / 2
                            val hasHalf = (halfSteps % 2) == 1
                            SetStockState(
                                fullSets = full,
                                looseDama = if (hasHalf && loosePieceIsDama) 1 else 0,
                                looseCaballero = if (hasHalf && !loosePieceIsDama) 1 else 0
                            ).normalize()
                        } else {
                            SetStockState(
                                fullSets = parsedStockDecimal.toInt().coerceAtLeast(0),
                                looseDama = 0,
                                looseCaballero = 0
                            )
                        }
                        val existingVariants = initial?.variants.orEmpty()
                        val entity = ProductEntity(
                            id = base?.id ?: 0L,
                            name = name.trim(),
                            sku = sku.trim().ifEmpty { "SKU-${(100..999).random()}" },
                            barcode = barcode.trim(),
                            category = category,
                            costUsd = costVal,
                            priceUsd = priceVal,
                            divisaPriceUsd = if (divisaVal > 0.0 && divisaVal < priceVal) divisaVal else 0.0,
                            minStock = minStockText.toIntOrNull() ?: 2,
                            notes = notes.trim(),
                            drawableResName = drawableResName,
                            imageBase64 = imageBase64,
                            isSingleStock = existingVariants.isEmpty(),
                            singleStockQty = setState.fullSets,
                            wholesaleMinQty = if (wholesaleEnabled && wholesaleMinQty > 0) wholesaleMinQty else 0,
                            wholesalePriceUsd = if (wholesaleEnabled && !wholesaleUsePercent && wPriceInput > 0.0 && wPriceInput < priceVal) wPriceInput else 0.0,
                            wholesaleDiscountPct = if (wholesaleEnabled && wholesaleUsePercent && wPctInput in 0.01..99.0) wPctInput else 0.0,
                            wholesaleRateType = if (wholesaleEnabled) wholesaleRateType.name else WholesaleRateType.BCV.name,
                            allowIndividualSale = allowIndividualSale,
                            damaPriceUsd = if (allowIndividualSale) damaInputVal else 0.0,
                            caballeroPriceUsd = if (allowIndividualSale) caballeroInputVal else 0.0,
                            looseDamaQty = setState.looseDama,
                            looseCaballeroQty = setState.looseCaballero,
                            isActive = isActive,
                            createdAt = base?.createdAt ?: System.currentTimeMillis()
                        )
                        onSave(entity, existingVariants)
                    },
                    enabled = name.isNotBlank() && priceVal > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneBronze, contentColor = DeepGraphite),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_product_button")
                ) {
                    Text("GUARDAR PRODUCTO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showQuickCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showQuickCategoryDialog = false },
            containerColor = SurfaceCream,
            title = { Text("Nueva categoría", style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(
                    value = quickCategoryText,
                    onValueChange = { quickCategoryText = it },
                    label = { Text("Nombre de la categoría") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("quick_category_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = quickCategoryText.trim()
                        if (clean.isNotEmpty()) {
                            onAddCategory(clean)
                            category = clean
                        }
                        showQuickCategoryDialog = false
                    },
                    enabled = quickCategoryText.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneBronze, contentColor = DeepGraphite)
                ) {
                    Text("AGREGAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickCategoryDialog = false }) {
                    Text("CANCELAR", color = StoneGray)
                }
            }
        )
    }
}
