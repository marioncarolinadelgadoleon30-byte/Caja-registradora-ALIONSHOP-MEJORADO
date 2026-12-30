package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.example.data.CashExpenseEntity
import com.example.data.CashShiftEntity
import com.example.data.CustomerEntity
import com.example.data.DeliveryZone
import com.example.data.DivisaDiscountApplyMode
import com.example.data.DivisaDiscountMethods
import com.example.data.ImportDuplicateMode
import com.example.data.ParsedImportRow
import com.example.data.ParsedImportTable
import com.example.data.ProductWithVariants
import com.example.data.ShiftSummary
import com.example.data.StoreSettings
import com.example.ui.components.AlionShopLogo
import com.example.ui.components.SectionCard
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
import com.example.utils.InventoryImportParser
import com.example.utils.ShareUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun MoreScreen(
    settings: StoreSettings,
    products: List<ProductWithVariants>,
    customers: List<CustomerEntity>,
    shiftSummary: ShiftSummary,
    expenses: List<CashExpenseEntity>,
    isSyncingRates: Boolean,
    onOpenRateDialog: () -> Unit,
    onSyncLiveRates: () -> Unit,
    onSaveDeliveryZones: (List<DeliveryZone>) -> Unit,
    onSaveDeliveryConfig: (Boolean, Double, Double) -> Unit = { _, _, _ -> },
    onSaveDivisaDiscountConfig: (Boolean, Double, Boolean, DivisaDiscountApplyMode, DivisaDiscountMethods) -> Unit = { _, _, _, _, _ -> },
    onSaveCustomer: (String, String, String, Boolean) -> Unit,
    onToggleCustomerWholesale: (CustomerEntity, Boolean) -> Unit,
    onDeleteCustomer: (CustomerEntity) -> Unit,
    onImportMappedProducts: (List<ParsedImportRow>, ImportDuplicateMode) -> Unit,
    onOpenShift: (Double, Double, String) -> Unit,
    onCloseShift: (CashShiftEntity, Double, Double, String) -> Unit,
    onAddExpense: (String, Double, Boolean) -> Unit,
    onDeleteExpense: (CashExpenseEntity) -> Unit,
    onSaveBusinessInfo: (String, String, String, String, String, String, String) -> Unit,
    onSaveFiadoHookMessage: (String) -> Unit = {},
    onPickLogo: (Uri, (String) -> Unit) -> Unit,
    onImportBackupJson: (String) -> Unit,
    onGenerateCompleteReportCsv: suspend () -> String,
    onClearDemoData: () -> Unit,
    onMessage: (String) -> Unit,
    refundsCount: Int = 0,
    refundsTotalUsd: Double = 0.0,
    onOpenRefundPicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showOpenShiftDialog by remember { mutableStateOf(false) }
    var showCloseShiftDialog by remember { mutableStateOf(false) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAddZoneDialog by remember { mutableStateOf(false) }
    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var pendingImportTable by remember { mutableStateOf<ParsedImportTable?>(null) }
    var importErrorMessage by remember { mutableStateOf<String?>(null) }
    var pendingExportText by remember { mutableStateOf<String?>(null) }

    val existingProductNames = remember(products) {
        products.map { it.product.name.trim().lowercase() }.toSet()
    }

    val importInventoryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val backupJson = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        val trimmed = raw?.trim().orEmpty()
                        if (trimmed.startsWith("{")) {
                            val obj = JSONObject(trimmed)
                            val appTag = obj.optString("app")
                            val isAppBackup = appTag.equals("AlionShop", ignoreCase = true) ||
                                appTag.equals("AlionShop STORE", ignoreCase = true) ||
                                (obj.has("settings") && (obj.has("products") || obj.has("invoices") || obj.has("fiados"))) ||
                                (obj.has("products") && obj.has("invoices") && obj.has("fiados"))
                            if (isAppBackup) trimmed else null
                        } else {
                            null
                        }
                    }.getOrNull()
                }
                if (backupJson != null) {
                    onImportBackupJson(backupJson)
                    return@launch
                }
                val res = withContext(Dispatchers.IO) {
                    InventoryImportParser.parseUri(context, uri)
                }
                res.onSuccess { table ->
                    pendingImportTable = table
                }.onFailure { err ->
                    importErrorMessage = err.message
                        ?: "No se pudo leer el archivo. Selecciona un Excel (.xlsx), CSV (.csv) o respaldo JSON válido."
                }
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val txt = pendingExportText
        if (uri != null && txt != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(txt.toByteArray(Charsets.UTF_8)) }
                onMessage("Reporte completo (Excel/CSV) descargado")
            }.onFailure { onMessage("No se pudo guardar CSV") }
        }
        pendingExportText = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Configuración y Más", style = MaterialTheme.typography.headlineMedium, color = DeepGraphite)

        // 1. Live Invoice Header & Footer Editor with LIVE Preview
        LiveInvoiceEditorCard(
            settings = settings,
            onSave = onSaveBusinessInfo,
            onSaveFiadoHook = onSaveFiadoHookMessage,
            onPickLogo = onPickLogo
        )

        // 2. Dual Exchange Rates (BCV + Binance)
        SectionCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("TASAS DE CAMBIO (BCV / BINANCE)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StoneGray)
                    if (settings.lastRateSyncMillis > 0L) {
                        Text(
                            Formatters.dateTime(settings.lastRateSyncMillis),
                            fontFamily = ChakraPetchFamily,
                            fontSize = 9.sp,
                            color = SageSuccess
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = WarmIvory, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, BorderSoft), modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("BCV · ${settings.bcvSource}", fontFamily = ChakraPetchFamily, fontSize = 9.sp, color = StoneGray, maxLines = 1)
                            Text(Formatters.rate(settings.bcvRate), fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = DeepGraphite)
                        }
                    }
                    Surface(color = WarmIvory, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, BorderSoft), modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("USDT · ${settings.binanceSource}", fontFamily = ChakraPetchFamily, fontSize = 9.sp, color = StoneGray, maxLines = 1)
                            Text(Formatters.rate(settings.binanceRate), fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ChampagneBronze)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenRateDialog, border = BorderStroke(1.dp, DeepGraphite), modifier = Modifier.weight(1f)) {
                        Text("EDITAR TASAS", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DeepGraphite)
                    }
                    Button(
                        onClick = onSyncLiveRates,
                        enabled = !isSyncingRates,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("AUTO-SYNC", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }

        // 2a. Descuento por pago en divisa (configurable)
        DivisaDiscountConfigCard(
            settings = settings,
            onSave = onSaveDivisaDiscountConfig
        )

        // 2b. Configuración de Delivery Gratis & costo estándar
        DeliveryConfigCard(
            settings = settings,
            onSave = onSaveDeliveryConfig
        )

        // 2c. Zonas de Delivery guardadas
        SectionCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(17.dp))
                        Text("ZONAS DE DELIVERY (${settings.deliveryZones.size})", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StoneGray)
                    }
                    TextButton(onClick = { showAddZoneDialog = true }, modifier = Modifier.testTag("more_add_zone_button")) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(16.dp))
                        Text("ZONA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = DeepGraphite)
                    }
                }
                settings.deliveryZones.forEachIndexed { idx, zone ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(zone.name, fontFamily = FredokaFamily, fontSize = 13.sp, color = DeepGraphite, modifier = Modifier.weight(1f))
                        Text(Formatters.usd(zone.costUsd), fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ChampagneBronze)
                        IconButton(
                            onClick = {
                                val next = settings.deliveryZones.toMutableList().apply { removeAt(idx) }
                                onSaveDeliveryZones(next)
                            }
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar zona", tint = WarmTerracotta, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }

        // 2c. Clientes Mayoristas
        SectionCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Star, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(17.dp))
                        Text("CLIENTES Y MAYORISTAS (${customers.size})", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StoneGray)
                    }
                    TextButton(onClick = { showAddCustomerDialog = true }, modifier = Modifier.testTag("more_add_customer_button")) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(16.dp))
                        Text("CLIENTE", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = DeepGraphite)
                    }
                }
                if (customers.isEmpty()) {
                    Text(
                        "Marca clientes como mayoristas aquí o directamente en Caja.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StoneGray
                    )
                } else {
                    customers.forEach { c ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, fontFamily = FredokaFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = DeepGraphite)
                                if (c.cedula.isNotBlank() || c.phone.isNotBlank()) {
                                    Text(
                                        listOfNotNull(c.cedula.takeIf { it.isNotBlank() }, c.phone.takeIf { it.isNotBlank() }).joinToString(" · "),
                                        fontFamily = ChakraPetchFamily,
                                        fontSize = 9.sp,
                                        color = StoneGray
                                    )
                                }
                            }
                            Text(
                                if (c.isWholesale) "MAYOR" else "DETAL",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (c.isWholesale) SageSuccess else StoneGray
                            )
                            Switch(
                                checked = c.isWholesale,
                                onCheckedChange = { onToggleCustomerWholesale(c, it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = SurfaceCream, checkedTrackColor = SageSuccess)
                            )
                            IconButton(onClick = { onDeleteCustomer(c) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar cliente", tint = StoneGray, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // 3. Cash Shift & Expenses Control
        val shift = shiftSummary.shift
        SectionCard(borderColor = if (shift != null) ChampagneBronze else BorderSoft, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CONTROL DE TURNO / CIERRE DE CAJA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StoneGray)
                if (shift == null) {
                    Text("Caja cerrada actualmente. Abre turno para registrar cobros y gastos del día.", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                    Button(onClick = { showOpenShiftDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ABRIR TURNO DE CAJA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                    }
                } else {
                    val shiftExpenses = expenses.filter { it.shiftId == shift.id }
                    Text("Abierto desde: ${Formatters.dateTime(shift.openedAt)}", style = MaterialTheme.typography.bodySmall, color = SageSuccess)
                    Text("Fondo: ${Formatters.usd(shift.openingUsd)} / ${Formatters.bs(shift.openingBs)}", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    HorizontalDivider(color = BorderSoft)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Gastos/Salidas (${shiftExpenses.size})", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = WarmTerracotta)
                        TextButton(onClick = { showExpenseDialog = true }) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = WarmTerracotta, modifier = Modifier.size(15.dp))
                            Text("GASTO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = WarmTerracotta)
                        }
                    }
                    shiftExpenses.forEach { exp ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(exp.description, fontFamily = FredokaFamily, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(if (exp.isUsd) "-${Formatters.usd(exp.amountUsd)}" else "-${Formatters.bs(exp.amountBs)}", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = WarmTerracotta)
                            IconButton(onClick = { onDeleteExpense(exp) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Borrar gasto", tint = StoneGray, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Surface(color = BronzeTint, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("EFECTIVO ESPERADO", fontFamily = ChakraPetchFamily, fontSize = 9.sp, color = StoneGray)
                            Text("${Formatters.usd(shiftSummary.expectedCashUsd)}  ·  ${Formatters.bs(shiftSummary.expectedCashBs)}", fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = DeepGraphite)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { ShareUtils.openWhatsApp(context, settings.phone, ShareUtils.buildShiftCloseWhatsAppText(shiftSummary, settings)) },
                            border = BorderStroke(1.dp, SageSuccess),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = SageSuccess, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CUADRE WA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = SageSuccess)
                        }
                        Button(onClick = { showCloseShiftDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CERRAR CAJA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        // 4. Backup, Unified Export & Production Data Reset
        SectionCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("RESPALDO Y DATOS (OFFLINE)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StoneGray)
                Button(
                    onClick = {
                        scope.launch {
                            pendingExportText = onGenerateCompleteReportCsv()
                            saveCsvLauncher.launch("reporte_completo_alionshop.csv")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneBronze, contentColor = DeepGraphite),
                    modifier = Modifier.fillMaxWidth().testTag("more_export_unified_report_button")
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("DESCARGAR / EXPORTAR DATOS (EXCEL/CSV)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Text(
                    "Incluye 3 secciones en un solo archivo: Inventario, Ventas (con resumen total) y Quiénes Deben (Fiados).",
                    style = MaterialTheme.typography.bodySmall,
                    color = StoneGray
                )
                HorizontalDivider(color = BorderSoft)
                OutlinedButton(
                    onClick = { showClearConfirm = true },
                    border = BorderStroke(1.dp, WarmTerracotta),
                    modifier = Modifier.fillMaxWidth().testTag("more_clear_demo_button")
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = WarmTerracotta, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("BORRAR DATOS DE PRUEBA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = WarmTerracotta)
                }
            }
        }

        // 5. Importar Inventario / Respaldo — único botón de subida al final
        SectionCard(borderColor = ChampagneBronze, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(18.dp))
                    Text("IMPORTAR INVENTARIO / RESPALDO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DeepGraphite)
                }
                Text(
                    "Reconoce automáticamente archivos Excel/CSV de inventario (incluyendo IUNCI) y respaldos JSON completos de AlionShop.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StoneGray
                )
                Button(
                    onClick = {
                        importInventoryLauncher.launch(arrayOf("*/*"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite, contentColor = ChampagneBronze),
                    modifier = Modifier.fillMaxWidth().testTag("more_import_inventory_button")
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("SELECCIONAR ARCHIVO (.XLSX / .CSV / .JSON)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }

        // 6. Reembolsos / Devoluciones — movido al final
        SectionCard(borderColor = WarmTerracotta.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, tint = WarmTerracotta, modifier = Modifier.size(18.dp))
                        Text("REEMBOLSOS / DEVOLUCIONES", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = WarmTerracotta)
                    }
                    if (refundsCount > 0) {
                        Surface(color = TerracottaTint, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "$refundsCount · -${Formatters.usd(refundsTotalUsd)}",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = WarmTerracotta,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Text(
                    "Procesa devoluciones totales o parciales por producto. Restaura automáticamente el stock y descuenta del cierre de caja o de la cuenta Fiado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StoneGray
                )
                Button(
                    onClick = onOpenRefundPicker,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmTerracotta, contentColor = SurfaceCream),
                    modifier = Modifier.fillMaxWidth().testTag("more_open_refund_picker_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("PROCESAR REEMBOLSO / DEVOLUCIÓN", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showOpenShiftDialog) {
        ShiftOpenModal(
            onDismiss = { showOpenShiftDialog = false },
            onConfirm = { usd, bs, notes ->
                onOpenShift(usd, bs, notes)
                showOpenShiftDialog = false
            }
        )
    }
    if (showCloseShiftDialog && shiftSummary.shift != null) {
        ShiftCloseModal(
            summary = shiftSummary,
            onDismiss = { showCloseShiftDialog = false },
            onConfirm = { actUsd, actBs, notes, wa ->
                onCloseShift(shiftSummary.shift, actUsd, actBs, notes)
                if (wa) {
                    ShareUtils.openWhatsApp(context, settings.phone, ShareUtils.buildShiftCloseWhatsAppText(shiftSummary, settings, actUsd, actBs))
                }
                showCloseShiftDialog = false
            }
        )
    }
    if (showExpenseDialog) {
        ShiftExpenseModal(
            onDismiss = { showExpenseDialog = false },
            onConfirm = { desc, amt, isUsd ->
                onAddExpense(desc, amt, isUsd)
                showExpenseDialog = false
            }
        )
    }
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = SurfaceCream,
            title = { Text("¿Borrar datos de prueba?", style = MaterialTheme.typography.headlineSmall, color = WarmTerracotta) },
            text = { Text("Se eliminarán todos los productos, ventas, fiados y turnos de prueba para iniciar en producción.") },
            confirmButton = {
                Button(onClick = { onClearDemoData(); showClearConfirm = false }, colors = ButtonDefaults.buttonColors(containerColor = WarmTerracotta)) {
                    Text("BORRAR TODO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("CANCELAR", color = StoneGray) } }
        )
    }

    if (showAddZoneDialog) {
        AddDeliveryZoneDialog(
            onDismiss = { showAddZoneDialog = false },
            onAdd = { zone ->
                onSaveDeliveryZones(settings.deliveryZones + zone)
                showAddZoneDialog = false
            }
        )
    }

    if (showAddCustomerDialog) {
        AddCustomerDialog(
            onDismiss = { showAddCustomerDialog = false },
            onSave = { name, cedula, phone, isWholesale ->
                onSaveCustomer(name, cedula, phone, isWholesale)
                showAddCustomerDialog = false
            }
        )
    }

    pendingImportTable?.let { table ->
        InventoryImportWizardDialog(
            table = table,
            existingCategories = settings.customCategories,
            existingProductNames = existingProductNames,
            onDismiss = { pendingImportTable = null },
            onConfirmImport = { rows, mode ->
                onImportMappedProducts(rows, mode)
                pendingImportTable = null
            }
        )
    }

    importErrorMessage?.let { errMsg ->
        AlertDialog(
            onDismissRequest = { importErrorMessage = null },
            containerColor = SurfaceCream,
            title = { Text("Archivo no compatible", style = MaterialTheme.typography.headlineSmall, color = WarmTerracotta) },
            text = { Text(errMsg, style = MaterialTheme.typography.bodyMedium, color = DeepGraphite) },
            confirmButton = {
                Button(
                    onClick = { importErrorMessage = null },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite)
                ) {
                    Text("ENTENDIDO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun DeliveryConfigCard(
    settings: StoreSettings,
    onSave: (Boolean, Double, Double) -> Unit
) {
    var freeEnabled by remember(settings.freeDeliveryEnabled) { mutableStateOf(settings.freeDeliveryEnabled) }
    var minUsdText by remember(settings.freeDeliveryMinUsd) {
        mutableStateOf(
            if (settings.freeDeliveryMinUsd % 1.0 == 0.0) settings.freeDeliveryMinUsd.toInt().toString()
            else settings.freeDeliveryMinUsd.toString()
        )
    }
    var stdCostText by remember(settings.standardDeliveryCostUsd) {
        mutableStateOf(
            if (settings.standardDeliveryCostUsd > 0.0) {
                if (settings.standardDeliveryCostUsd % 1.0 == 0.0) settings.standardDeliveryCostUsd.toInt().toString()
                else settings.standardDeliveryCostUsd.toString()
            } else ""
        )
    }

    SectionCard(
        borderColor = if (freeEnabled) ChampagneBronze else BorderSoft,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Outlined.LocalShipping,
                        contentDescription = null,
                        tint = ChampagneBronze,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "CONFIGURACIÓN DE DELIVERY",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = DeepGraphite
                    )
                }
                Switch(
                    checked = freeEnabled,
                    onCheckedChange = { checked ->
                        freeEnabled = checked
                        val minVal = minUsdText.replace(",", ".").toDoubleOrNull() ?: settings.freeDeliveryMinUsd
                        val stdVal = stdCostText.replace(",", ".").toDoubleOrNull() ?: settings.standardDeliveryCostUsd
                        onSave(checked, minVal.coerceAtLeast(0.0), stdVal.coerceAtLeast(0.0))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SurfaceCream,
                        checkedTrackColor = SageSuccess
                    ),
                    modifier = Modifier.testTag("more_free_delivery_switch")
                )
            }
            Text(
                text = if (freeEnabled) {
                    "Delivery gratis por monto mínimo ACTIVO desde $${minUsdText.ifBlank { "100" }}."
                } else {
                    "Activa el interruptor para ofrecer delivery gratis al superar un monto mínimo en USD."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (freeEnabled) SageSuccess else StoneGray
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = minUsdText,
                    onValueChange = { minUsdText = it },
                    label = {
                        Text(
                            "Mínimo gratis ($ USD)",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 11.sp
                        )
                    },
                    placeholder = { Text("100") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("more_free_delivery_min_input")
                )
                OutlinedTextField(
                    value = stdCostText,
                    onValueChange = { stdCostText = it },
                    label = {
                        Text(
                            "Costo estándar ($ USD)",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 11.sp
                        )
                    },
                    placeholder = { Text("3.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("more_standard_delivery_cost_input")
                )
            }
            Button(
                onClick = {
                    val minVal = (minUsdText.replace(",", ".").toDoubleOrNull() ?: 100.0).coerceAtLeast(0.0)
                    val stdVal = (stdCostText.replace(",", ".").toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    onSave(freeEnabled, minVal, stdVal)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneBronze,
                    contentColor = DeepGraphite
                ),
                modifier = Modifier.fillMaxWidth().testTag("more_save_delivery_config_button")
            ) {
                Text("GUARDAR CONFIGURACIÓN DE DELIVERY", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DivisaDiscountConfigCard(
    settings: StoreSettings,
    onSave: (Boolean, Double, Boolean, DivisaDiscountApplyMode, DivisaDiscountMethods) -> Unit
) {
    var enabled by remember(settings.divisaDiscountEnabled) { mutableStateOf(settings.divisaDiscountEnabled) }
    var valueText by remember(settings.divisaDiscountValue) {
        mutableStateOf(
            if (settings.divisaDiscountValue > 0.0) {
                if (settings.divisaDiscountValue % 1.0 == 0.0) settings.divisaDiscountValue.toInt().toString()
                else settings.divisaDiscountValue.toString()
            } else ""
        )
    }
    var isPercent by remember(settings.divisaDiscountIsPercent) { mutableStateOf(settings.divisaDiscountIsPercent) }
    var applyMode by remember(settings.divisaDiscountApplyMode) { mutableStateOf(settings.divisaDiscountApplyMode) }
    var methods by remember(settings.divisaDiscountMethods) { mutableStateOf(settings.divisaDiscountMethods) }

    SectionCard(
        borderColor = if (enabled) SageSuccess.copy(alpha = 0.55f) else BorderSoft,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Outlined.LocalOffer,
                        contentDescription = null,
                        tint = if (enabled) SageSuccess else ChampagneBronze,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "DESCUENTO PAGO EN DIVISA",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = if (enabled) SageSuccess else DeepGraphite
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { checked ->
                        enabled = checked
                        val parsed = valueText.replace(",", ".").toDoubleOrNull() ?: 0.0
                        onSave(checked, parsed.coerceAtLeast(0.0), isPercent, applyMode, methods)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SurfaceCream,
                        checkedTrackColor = SageSuccess
                    ),
                    modifier = Modifier.testTag("more_divisa_discount_switch")
                )
            }

            if (!enabled) {
                Text(
                    "Desactivado. Actívalo para editar el monto y elegir si se aplica automático o desde el botón en Ticket de Caja.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StoneGray
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        label = {
                            Text(
                                if (isPercent) "Descuento (%)" else "Descuento ($ USD)",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 11.5.sp
                            )
                        },
                        placeholder = { Text(if (isPercent) "Ej: 10" else "Ej: 4.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("more_divisa_discount_amount_input")
                    )
                    FilterChip(
                        selected = isPercent,
                        onClick = { isPercent = true },
                        label = { Text("%", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepGraphite,
                            selectedLabelColor = SurfaceCream
                        ),
                        modifier = Modifier.testTag("more_divisa_discount_pct_chip")
                    )
                    FilterChip(
                        selected = !isPercent,
                        onClick = { isPercent = false },
                        label = { Text("$", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepGraphite,
                            selectedLabelColor = SurfaceCream
                        ),
                        modifier = Modifier.testTag("more_divisa_discount_usd_chip")
                    )
                }

                Text(
                    "Deja el monto en 0 para usar el descuento individual guardado en cada producto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StoneGray
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "CUÁNDO APLICARLO",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = StoneGray
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DivisaDiscountApplyMode.entries.forEach { mode ->
                            FilterChip(
                                selected = applyMode == mode,
                                onClick = { applyMode = mode },
                                label = {
                                    Text(
                                        mode.label,
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepGraphite,
                                    selectedLabelColor = SurfaceCream
                                ),
                                modifier = Modifier.testTag("more_divisa_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "MÉTODOS VÁLIDOS",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = StoneGray
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DivisaDiscountMethods.entries.forEach { option ->
                            FilterChip(
                                selected = methods == option,
                                onClick = { methods = option },
                                label = {
                                    Text(
                                        option.label,
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepGraphite,
                                    selectedLabelColor = SurfaceCream
                                ),
                                modifier = Modifier.testTag("more_divisa_method_${option.name.lowercase()}")
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val raw = valueText.replace(",", ".").toDoubleOrNull() ?: 0.0
                        val clamped = if (isPercent) raw.coerceIn(0.0, 99.0) else raw.coerceAtLeast(0.0)
                        onSave(enabled, clamped, isPercent, applyMode, methods)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SageSuccess,
                        contentColor = SurfaceCream
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("more_save_divisa_discount_button")
                ) {
                    Text("GUARDAR DESCUENTO DIVISA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }
            }
        }
    }
}

@Composable
private fun LiveInvoiceEditorCard(
    settings: StoreSettings,
    onSave: (String, String, String, String, String, String, String) -> Unit,
    onSaveFiadoHook: (String) -> Unit,
    onPickLogo: (Uri, (String) -> Unit) -> Unit
) {
    var name by remember(settings.storeName) { mutableStateOf(settings.storeName) }
    var rif by remember(settings.rif) { mutableStateOf(settings.rif) }
    var address by remember(settings.address) { mutableStateOf(settings.address) }
    var phone by remember(settings.phone) { mutableStateOf(settings.phone) }
    var email by remember(settings.email) { mutableStateOf(settings.email) }
    var thankYou by remember(settings.thankYouMessage) { mutableStateOf(settings.thankYouMessage) }
    var fiadoHook by remember(settings.fiadoHookMessage) { mutableStateOf(settings.fiadoHookMessage) }
    var logoUri by remember(settings.logoUri) { mutableStateOf(settings.logoUri) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickLogo(uri) { saved -> logoUri = saved }
    }

    SectionCard(borderColor = ChampagneBronze, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("EDITOR DE FACTURA (VISTA PREVIA EN VIVO)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DeepGraphite)

            // LIVE MINI RECEIPT PREVIEW
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StoneGray.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (logoUri.isNotBlank()) {
                        StoreLogoPreview(logoUri = logoUri, storeName = name, size = 44.dp)
                    } else {
                        AlionShopLogo(compact = true)
                    }
                    if (name.isNotBlank() && !name.equals("AlionShop", ignoreCase = true)) {
                        Text(name, fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = DeepGraphite, textAlign = TextAlign.Center)
                    }
                    Text(
                        text = buildString {
                            append("RIF: ${rif.ifBlank { "J-00000000-0" }}")
                            append("  ·  ${phone.ifBlank { "04142521828" }}")
                            append("\n${email.ifBlank { StoreSettings.DEFAULT_EMAIL }}")
                            append("\n${address.ifBlank { "Dirección" }}")
                        },
                        fontFamily = ChakraPetchFamily,
                        fontSize = 9.sp,
                        color = StoneGray,
                        textAlign = TextAlign.Center,
                        lineHeight = 12.sp
                    )
                    HorizontalDivider(color = ChampagneBronze.copy(alpha = 0.5f), thickness = 1.dp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("1x Termo 30oz", fontFamily = FredokaFamily, fontSize = 11.sp, color = DeepGraphite)
                        Text("$22.00", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    HorizontalDivider(color = BorderSoft, thickness = 1.dp)
                    Text(
                        text = thankYou.ifBlank { "¡Gracias por tu compra!" },
                        fontFamily = FredokaFamily,
                        fontSize = 10.sp,
                        color = StoneGray,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    border = BorderStroke(1.dp, ChampagneBronze),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SUBIR LOGO PROPIO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = DeepGraphite)
                }
                if (logoUri.isNotBlank()) {
                    TextButton(onClick = { logoUri = "" }) {
                        Text("QUITAR", fontFamily = ChakraPetchFamily, fontSize = 10.sp, color = WarmTerracotta)
                    }
                }
            }

            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre del Emprendimiento") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = rif, onValueChange = { rif = it }, label = { Text("RIF") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("WhatsApp") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Correo electrónico") },
                placeholder = { Text(StoreSettings.DEFAULT_EMAIL) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("business_email_input")
            )
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Dirección") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = thankYou,
                onValueChange = { thankYou = it },
                label = { Text("Gancho / Mensaje de Agradecimiento (Pagado)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = fiadoHook,
                onValueChange = { fiadoHook = it },
                label = { Text("Mensaje gancho para Fiados (Crédito)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("fiado_hook_message_input")
            )
            Button(
                onClick = {
                    val cleanName = name.trim().replace(Regex("\\s+STORE\\b", RegexOption.IGNORE_CASE), "").trim().ifBlank { "AlionShop" }
                    val cleanEmail = email.trim().ifBlank { StoreSettings.DEFAULT_EMAIL }
                    onSave(cleanName, rif.trim(), address.trim(), phone.trim(), thankYou.trim(), logoUri, cleanEmail)
                    onSaveFiadoHook(fiadoHook.trim().ifBlank { StoreSettings.DEFAULT_FIADO_HOOK_MESSAGE })
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneBronze, contentColor = DeepGraphite),
                modifier = Modifier.fillMaxWidth().testTag("save_invoice_header_button")
            ) {
                Text("GUARDAR ENCABEZADO Y PIE", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ShiftOpenModal(onDismiss: () -> Unit, onConfirm: (Double, Double, String) -> Unit) {
    var usd by remember { mutableStateOf("20.00") }
    var bs by remember { mutableStateOf("1000.00") }
    var notes by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = WarmIvory, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, BorderSoft)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Abrir Turno de Caja", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value = usd, onValueChange = { usd = it }, label = { Text("Fondo inicial USD ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bs, onValueChange = { bs = it }, label = { Text("Fondo inicial Bs.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Nota (opcional)") }, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("CANCELAR", color = StoneGray) }
                    Button(onClick = { onConfirm(usd.replace(",", ".").toDoubleOrNull() ?: 0.0, bs.replace(",", ".").toDoubleOrNull() ?: 0.0, notes) }, colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite)) {
                        Text("ABRIR", fontFamily = ChakraPetchFamily)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShiftCloseModal(summary: ShiftSummary, onDismiss: () -> Unit, onConfirm: (Double, Double, String, Boolean) -> Unit) {
    var actUsd by remember { mutableStateOf(String.format("%.2f", summary.expectedCashUsd)) }
    var actBs by remember { mutableStateOf(String.format("%.2f", summary.expectedCashBs)) }
    var notes by remember { mutableStateOf("") }
    val diffUsd = (actUsd.replace(",", ".").toDoubleOrNull() ?: 0.0) - summary.expectedCashUsd
    val diffBs = (actBs.replace(",", ".").toDoubleOrNull() ?: 0.0) - summary.expectedCashBs

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = WarmIvory, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, BorderSoft)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Cierre de Caja", style = MaterialTheme.typography.headlineSmall)
                Text("Esperado: ${Formatters.usd(summary.expectedCashUsd)} / ${Formatters.bs(summary.expectedCashBs)}", style = MaterialTheme.typography.bodySmall, color = StoneGray)
                OutlinedTextField(value = actUsd, onValueChange = { actUsd = it }, label = { Text("Contado USD ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = actBs, onValueChange = { actBs = it }, label = { Text("Contado Bs.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Surface(color = if (diffUsd < -0.01 || diffBs < -0.01) TerracottaTint else SageTint, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Diferencia: ${Formatters.usd(diffUsd)} · ${Formatters.bs(diffBs)}", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (diffUsd < -0.01 || diffBs < -0.01) WarmTerracotta else SageSuccess, modifier = Modifier.padding(10.dp))
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Observaciones") }, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onConfirm(actUsd.replace(",", ".").toDoubleOrNull() ?: 0.0, actBs.replace(",", ".").toDoubleOrNull() ?: 0.0, notes, false) }, modifier = Modifier.weight(1f)) { Text("CERRAR", fontFamily = ChakraPetchFamily, fontSize = 11.sp) }
                    Button(onClick = { onConfirm(actUsd.replace(",", ".").toDoubleOrNull() ?: 0.0, actBs.replace(",", ".").toDoubleOrNull() ?: 0.0, notes, true) }, colors = ButtonDefaults.buttonColors(containerColor = SageSuccess), modifier = Modifier.weight(1f)) { Text("CERRAR + WA", fontFamily = ChakraPetchFamily, fontSize = 11.sp) }
                }
            }
        }
    }
}

@Composable
private fun ShiftExpenseModal(onDismiss: () -> Unit, onConfirm: (String, Double, Boolean) -> Unit) {
    var desc by remember { mutableStateOf("") }
    var amt by remember { mutableStateOf("") }
    var isUsd by remember { mutableStateOf(true) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = WarmIvory, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, BorderSoft)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Registrar Gasto / Salida", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Concepto") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text(if (isUsd) "Monto USD" else "Monto Bs.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    FilterChip(selected = isUsd, onClick = { isUsd = true }, label = { Text("$") })
                    FilterChip(selected = !isUsd, onClick = { isUsd = false }, label = { Text("Bs.") })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("CANCELAR", color = StoneGray) }
                    Button(onClick = { val v = amt.replace(",", ".").toDoubleOrNull() ?: 0.0; if (desc.isNotBlank() && v > 0.0) onConfirm(desc, v, isUsd) }, colors = ButtonDefaults.buttonColors(containerColor = WarmTerracotta)) {
                        Text("GUARDAR", fontFamily = ChakraPetchFamily)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddDeliveryZoneDialog(
    onDismiss: () -> Unit,
    onAdd: (DeliveryZone) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("3.00") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = WarmIvory, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, BorderSoft)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Nueva Zona de Delivery", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre o referencia de la zona") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Costo envío USD ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("CANCELAR", color = StoneGray) }
                    Button(
                        onClick = {
                            val c = cost.replace(",", ".").toDoubleOrNull() ?: 0.0
                            if (name.isNotBlank()) onAdd(DeliveryZone(name.trim(), c.coerceAtLeast(0.0)))
                        },
                        enabled = name.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite)
                    ) {
                        Text("AGREGAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCustomerDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var cedula by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var isWholesale by remember { mutableStateOf(true) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = WarmIvory, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, BorderSoft)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Nuevo Cliente / Mayorista", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre completo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cedula, onValueChange = { cedula = it }, label = { Text("Cédula / RIF") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("WhatsApp") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Marcar como mayorista", fontFamily = FredokaFamily, fontSize = 14.sp, color = DeepGraphite)
                    Switch(checked = isWholesale, onCheckedChange = { isWholesale = it }, colors = SwitchDefaults.colors(checkedThumbColor = SurfaceCream, checkedTrackColor = SageSuccess))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("CANCELAR", color = StoneGray) }
                    Button(
                        onClick = { if (name.isNotBlank()) onSave(name.trim(), cedula.trim(), phone.trim(), isWholesale) },
                        enabled = name.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite)
                    ) {
                        Text("GUARDAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
