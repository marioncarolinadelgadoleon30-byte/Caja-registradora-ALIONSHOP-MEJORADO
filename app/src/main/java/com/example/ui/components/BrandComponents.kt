package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.RateType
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
import com.example.ui.theme.SurfaceMuted
import com.example.ui.theme.WarmIvory
import com.example.utils.Formatters
import com.example.utils.ImageUtils
import java.io.File

@Composable
fun AlionShopLogo(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = DeepGraphite)) { append("Al") }
                withStyle(SpanStyle(color = ChampagneBronze)) { append("ionS") }
                withStyle(SpanStyle(color = DeepGraphite)) { append("hop") }
            },
            fontFamily = FredokaFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 21.sp else 26.sp,
            letterSpacing = (-0.5).sp,
            lineHeight = if (compact) 22.sp else 28.sp
        )
    }
}

@Composable
fun TopHeaderBar(
    settings: StoreSettings,
    activeRateType: RateType,
    isOnline: Boolean,
    isSyncingRates: Boolean,
    onOpenRateDialog: () -> Unit,
    onQuickSelectRate: (RateType) -> Unit,
    onQuickSyncRates: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = WarmIvory,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlionShopLogo(compact = true)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Compact Offline-First Status Badge
                    val badgeBg by animateColorAsState(if (isOnline) SageTint else SurfaceMuted, label = "badgeBg")
                    val badgeFg by animateColorAsState(if (isOnline) SageSuccess else StoneGray, label = "badgeFg")
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (isOnline) SageSuccess.copy(alpha = 0.25f) else BorderSoft)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                contentDescription = "Estado offline",
                                tint = badgeFg,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isOnline) "OFFLINE OK" else "OFFLINE",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.3.sp,
                                color = badgeFg
                            )
                        }
                    }
                }
            }

            // Compact, slim Dual Exchange Rate Strip (BCV + Binance USDT)
            Surface(
                color = SurfaceCream,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, BorderSoft),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompactRatePill(
                        label = "BCV",
                        rateValue = settings.bcvRate,
                        selected = activeRateType == RateType.BCV,
                        onClick = { onQuickSelectRate(RateType.BCV) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rate_bcv_pill")
                    )
                    CompactRatePill(
                        label = "USDT",
                        rateValue = settings.binanceRate,
                        selected = activeRateType == RateType.BINANCE,
                        onClick = { onQuickSelectRate(RateType.BINANCE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rate_binance_pill")
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenRateDialog)
                            .testTag("edit_rates_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Editar tasas manualmente",
                            tint = DeepGraphite,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isSyncingRates, onClick = onQuickSyncRates)
                            .testTag("sync_rates_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSyncingRates) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 1.8.dp,
                                color = ChampagneBronze
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Actualizar tasas automáticamente",
                                tint = ChampagneBronze,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactRatePill(
    label: String,
    rateValue: Double,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) DeepGraphite else Color.Transparent
    val labelColor = if (selected) ChampagneBronze else StoneGray
    val valColor = if (selected) SurfaceCream else DeepGraphite
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.4.sp,
                color = labelColor
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = Formatters.rate(rateValue),
                fontFamily = FredokaFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = valColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RateEditDialog(
    settings: StoreSettings,
    isSyncing: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double, Double, RateType) -> Unit,
    onSyncLive: () -> Unit
) {
    var bcvText by remember(settings.bcvRate) { mutableStateOf(String.format("%.2f", settings.bcvRate)) }
    var binanceText by remember(settings.binanceRate) { mutableStateOf(String.format("%.2f", settings.binanceRate)) }
    var defaultType by remember(settings.defaultRateType) { mutableStateOf(settings.defaultRateType) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = SurfaceCream,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, BorderSoft)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Tasas de Cambio del Día",
                    style = MaterialTheme.typography.headlineSmall,
                    color = DeepGraphite
                )
                Text(
                    text = "Actualiza desde internet o ingresa manualmente las tasas en Bolívares por 1 USD.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StoneGray
                )
                Surface(
                    color = WarmIvory,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "BCV: ${settings.bcvSource}  ·  Binance: ${settings.binanceSource}",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = DeepGraphite
                        )
                        if (settings.lastRateSyncMillis > 0L) {
                            Text(
                                text = "Última actualización: ${Formatters.dateTime(settings.lastRateSyncMillis)}",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 9.sp,
                                color = StoneGray
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = bcvText,
                    onValueChange = { bcvText = it },
                    label = { Text("Tasa BCV (Bs. / $)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bcv_rate_input")
                )
                OutlinedTextField(
                    value = binanceText,
                    onValueChange = { binanceText = it },
                    label = { Text("Tasa Binance / USDT (Bs. / $)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("binance_rate_input")
                )

                Text(
                    text = "TASA POR DEFECTO EN CAJA",
                    style = MaterialTheme.typography.labelMedium,
                    color = StoneGray
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RateType.entries.forEach { type ->
                        FilterChip(
                            selected = defaultType == type,
                            onClick = { defaultType = type },
                            label = { Text(type.label, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepGraphite,
                                selectedLabelColor = SurfaceCream
                            )
                        )
                    }
                }

                OutlinedButton(
                    onClick = onSyncLive,
                    enabled = !isSyncing,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_sync_rates_button"),
                    border = BorderStroke(1.dp, ChampagneBronze)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ChampagneBronze)
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("AUTO-ACTUALIZAR BCV / BINANCE", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = DeepGraphite)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCELAR", color = StoneGray, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            val bcv = bcvText.replace(",", ".").toDoubleOrNull() ?: settings.bcvRate
                            val bin = binanceText.replace(",", ".").toDoubleOrNull() ?: settings.binanceRate
                            onSave(bcv, bin, defaultType)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite, contentColor = SurfaceCream),
                        modifier = Modifier.testTag("save_rates_button")
                    ) {
                        Text("GUARDAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = SurfaceCream,
    borderColor: Color = BorderSoft,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        modifier = modifier
    ) {
        Column(content = content)
    }
}

@Composable
fun ColorSwatchDot(
    hex: String,
    size: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val color = remember(hex) { parseHexColor(hex) }
    val needsBorder = color.red > 0.85f && color.green > 0.85f && color.blue > 0.8f
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (needsBorder) 1.dp else 0.5.dp,
                color = if (needsBorder) StoneGray else DeepGraphite.copy(alpha = 0.15f),
                shape = CircleShape
            )
    )
}

@Composable
fun ProductThumbnail(
    drawableResName: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    imageBase64: String = "",
    size: Dp = 48.dp,
    cornerRadius: Dp = 12.dp
) {
    val context = LocalContext.current
    val customBitmap = remember(imageBase64) {
        if (imageBase64.isBlank()) null else ImageUtils.decodeBase64ToBitmap(imageBase64)
    }
    val resId = remember(drawableResName, customBitmap) {
        if (customBitmap != null || drawableResName.isBlank()) 0
        else context.resources.getIdentifier(drawableResName, "drawable", context.packageName)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(BronzeTint)
            .border(1.dp, BorderSoft, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        when {
            customBitmap != null -> {
                Image(
                    bitmap = customBitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            resId != 0 -> {
                val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
                AsyncImage(
                    model = resId,
                    contentDescription = contentDescription,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Outlined.ShoppingBag,
                    contentDescription = contentDescription,
                    tint = ChampagneBronze,
                    modifier = Modifier.size(size * 0.44f)
                )
            }
        }
    }
}

@Composable
fun StoreLogoPreview(
    logoUri: String,
    storeName: String,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    val file = remember(logoUri) { if (logoUri.isNotBlank()) File(logoUri) else null }
    if (file != null && file.exists()) {
        AsyncImage(
            model = file,
            contentDescription = "Logo de $storeName",
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, BorderSoft, RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(DeepGraphite),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "AS",
                fontFamily = FredokaFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp,
                color = ChampagneBronze
            )
        }
    }
}
