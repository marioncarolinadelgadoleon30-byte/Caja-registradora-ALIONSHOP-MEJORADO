package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.TableView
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.CashExpenseEntity
import com.example.data.CashShiftEntity
import com.example.data.MonthlyDashboard
import com.example.data.ShiftSummary
import com.example.data.StoreSettings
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
import com.example.utils.ShareUtils
import kotlinx.coroutines.launch

@Composable
fun CashConfigScreen(
    settings: StoreSettings,
    shiftSummary: ShiftSummary,
    expenses: List<CashExpenseEntity>,
    dashboard: MonthlyDashboard,
    onOpenShift: (Double, Double, String) -> Unit,
    onCloseShift: (CashShiftEntity, Double, Double, String) -> Unit,
    onAddExpense: (String, Double, Boolean) -> Unit,
    onDeleteExpense: (CashExpenseEntity) -> Unit,
    onSaveBusinessInfo: (String, String, String, String, String, String) -> Unit,
    onPickLogo: (Uri, (String) -> Unit) -> Unit,
    onGenerateBackupJson: suspend () -> String,
    onImportBackupJson: (String) -> Unit,
    onGenerateInventoryCsv: suspend () -> String,
    onGenerateSalesCsv: suspend () -> String,
    onClearDemoData: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var subTab by remember { mutableIntStateOf(0) } // 0 = Cuadre & Mes, 1 = Negocio & Respaldo

    var showOpenShiftDialog by remember { mutableStateOf(false) }
    var showCloseShiftDialog by remember { mutableStateOf(false) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    var pendingExportText by remember { mutableStateOf<String?>(null) }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val txt = pendingExportText
        if (uri != null && txt != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(txt.toByteArray()) }
                onMessage("Respaldo JSON exportado")
            }.onFailure { onMessage("No se pudo guardar JSON") }
        }
        pendingExportText = null
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val txt = pendingExportText
        if (uri != null && txt != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(txt.toByteArray()) }
                onMessage("Reporte CSV exportado")
            }.onFailure { onMessage("No se pudo guardar CSV") }
        }
        pendingExportText = null
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val txt = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!txt.isNullOrBlank()) onImportBackupJson(txt)
            }.onFailure { onMessage("No se pudo leer el archivo JSON") }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Sub-navigation pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                label = { Text("CUADRE Y MES", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = DeepGraphite, selectedLabelColor = SurfaceCream),
                modifier = Modifier.weight(1f).testTag("cash_subtab_dashboard")
            )
            FilterChip(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                label = { Text("NEGOCIO Y RESPALDO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = DeepGraphite, selectedLabelColor = SurfaceCream),
                modifier = Modifier.weight(1f).testTag("cash_subtab_config")
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (subTab == 0) {
                // --- DASHBOARD "TUS NÚMEROS DEL MES" ---
                Text("Tus Números del Mes", style = MaterialTheme.typography.headlineMedium, color = DeepGraphite)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        title = "VENTAS TOTALES",
                        valueUsd = Formatters.usd(dashboard.totalSalesUsd),
                        sub = Formatters.bs(dashboard.totalSalesBs),
                        accent = DeepGraphite,
                        textOnAccent = SurfaceCream,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "GANANCIA NETA",
                        valueUsd = Formatters.usd(dashboard.netProfitUsd),
                        sub = "${dashboard.invoiceCount} ventas",
                        accent = BronzeTint,
                        textOnAccent = DeepGraphite,
                        modifier = Modifier.weight(1f)
                    )
                }
                MetricCard(
                    title = "TOTAL POR COBRAR (FIADO)",
                    valueUsd = Formatters.usd(dashboard.totalFiadoPendingUsd),
                    sub = Formatters.bs(dashboard.totalFiadoPendingUsd * settings.rateFor(settings.defaultRateType)),
                    accent = TerracottaTint,
                    textOnAccent = WarmTerracotta,
                    modifier = Modifier.fillMaxWidth()
                )

                // Top sellers
                if (dashboard.topSellers.isNotEmpty()) {
                    SectionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("PRODUCTOS / COLORES MÁS VENDIDOS", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StoneGray)
                            dashboard.topSellers.forEachIndexed { i, ts ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    val label = "${i + 1}. ${ts.productName}" + (ts.colorName?.let { " ($it)" } ?: "")
                                    Text(label, fontFamily = FredokaFamily, fontSize = 13.sp, color = DeepGraphite)
                                    Text("${Formatters.qty(ts.unitsSold)} u. · ${Formatters.usd(ts.revenueUsd)}", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ChampagneBronze)
                                }
                            }
                        }
                    }
                }

                // --- CONTROL DE TURNO / CUADRE DEL DÍA ---
                Text("Cuadre del Día y Caja", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                val shift = shiftSummary.shift
                if (shift == null) {
                    SectionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = StoneGray, modifier = Modifier.size(36.dp))
                            Text("Caja Cerrada", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                            Text("Abre un turno indicando el fondo inicial en efectivo USD y Bs.", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                            Button(
                                onClick = { showOpenShiftDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite),
                                modifier = Modifier.testTag("open_shift_button")
                            ) {
                                Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ABRIR TURNO DE CAJA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    val shiftExpenses = expenses.filter { it.shiftId == shift.id }
                    SectionCard(borderColor = ChampagneBronze, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("TURNO ABIERTO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = SageSuccess)
                                    Text("Desde: ${Formatters.dateTime(shift.openedAt)}", fontFamily = FredokaFamily, fontSize = 13.sp, color = DeepGraphite)
                                }
                                Surface(color = SageTint, shape = RoundedCornerShape(8.dp)) {
                                    Text("${shiftSummary.shiftSalesCount} ventas", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = SageSuccess, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                            HorizontalDivider(color = BorderSoft)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Fondo inicial", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                                Text("${Formatters.usd(shift.openingUsd)} / ${Formatters.bs(shift.openingBs)}", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }

                            Text("COBRADO EN USD", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = StoneGray)
                            if (shiftSummary.usdByMethod.isEmpty()) {
                                Text("Sin cobros en USD en este turno", style = MaterialTheme.typography.bodySmall, color = StoneGray)
                            } else {
                                shiftSummary.usdByMethod.forEach { (m, amt) ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(m.label, fontFamily = FredokaFamily, fontSize = 13.sp)
                                        Text(Formatters.usd(amt), fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }

                            Text("COBRADO EN BOLÍVARES (BS.)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = StoneGray)
                            if (shiftSummary.bsByMethod.isEmpty()) {
                                Text("Sin cobros en Bs. en este turno", style = MaterialTheme.typography.bodySmall, color = StoneGray)
                            } else {
                                shiftSummary.bsByMethod.forEach { (m, amt) ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(m.label, fontFamily = FredokaFamily, fontSize = 13.sp)
                                        Text(Formatters.bs(amt), fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ChampagneBronze)
                                    }
                                }
                            }

                            HorizontalDivider(color = BorderSoft)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("GASTOS / SALIDAS", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = WarmTerracotta)
                                TextButton(onClick = { showExpenseDialog = true }, modifier = Modifier.testTag("add_expense_button")) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, tint = WarmTerracotta, modifier = Modifier.size(16.dp))
                                    Text("AGREGAR GASTO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = WarmTerracotta)
                                }
                            }
                            shiftExpenses.forEach { exp ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(exp.description, fontFamily = FredokaFamily, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                    Text(
                                        text = if (exp.isUsd) "-${Formatters.usd(exp.amountUsd)}" else "-${Formatters.bs(exp.amountBs)}",
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = WarmTerracotta
                                    )
                                    IconButton(onClick = { onDeleteExpense(exp) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Borrar gasto", tint = StoneGray, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            if (shiftSummary.refundsCount > 0 || shiftSummary.refundsUsd > 0.009) {
                                HorizontalDivider(color = BorderSoft)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("REEMBOLSOS / DEVOLUCIONES (${shiftSummary.refundsCount})", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = WarmTerracotta)
                                    Text(
                                        text = "-${Formatters.usd(shiftSummary.refundsUsd)} / -${Formatters.bs(shiftSummary.refundsBs)}",
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = WarmTerracotta
                                    )
                                }
                            }

                            Surface(color = BronzeTint, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("EFECTIVO ESPERADO EN CAJA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = StoneGray)
                                    Text(
                                        "${Formatters.usd(shiftSummary.expectedCashUsd)}   ·   ${Formatters.bs(shiftSummary.expectedCashBs)}",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = DeepGraphite
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val msg = ShareUtils.buildShiftCloseWhatsAppText(shiftSummary, settings)
                                        ShareUtils.openWhatsApp(context, settings.phone, msg)
                                    },
                                    border = BorderStroke(1.dp, SageSuccess),
                                    modifier = Modifier.weight(1f).testTag("share_shift_whatsapp")
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = SageSuccess, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("CUADRE WA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = SageSuccess)
                                }
                                Button(
                                    onClick = { showCloseShiftDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite),
                                    modifier = Modifier.weight(1f).testTag("close_shift_button")
                                ) {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("CERRAR CAJA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                // --- CONFIGURACIÓN DE NEGOCIO Y RESPALDO ---
                BusinessConfigCard(
                    settings = settings,
                    onSave = onSaveBusinessInfo,
                    onPickLogo = onPickLogo
                )

                SectionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("RESPALDO Y EXPORTACIÓN (OFFLINE)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StoneGray)
                        Button(
                            onClick = {
                                scope.launch {
                                    pendingExportText = onGenerateBackupJson()
                                    saveJsonLauncher.launch("respaldo_alionshop.json")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite),
                            modifier = Modifier.fillMaxWidth().testTag("export_json_backup_button")
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("EXPORTAR RESPALDO COMPLETO (JSON)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/*")) },
                            border = BorderStroke(1.dp, ChampagneBronze),
                            modifier = Modifier.fillMaxWidth().testTag("import_json_backup_button")
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("IMPORTAR RESPALDO (JSON)", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DeepGraphite)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        pendingExportText = onGenerateInventoryCsv()
                                        saveCsvLauncher.launch("inventario_alionshop.csv")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("INVENTARIO CSV", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        pendingExportText = onGenerateSalesCsv()
                                        saveCsvLauncher.launch("ventas_alionshop.csv")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("VENTAS CSV", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            }
                        }

                        HorizontalDivider(color = BorderSoft)
                        OutlinedButton(
                            onClick = { showClearConfirm = true },
                            border = BorderStroke(1.dp, WarmTerracotta),
                            modifier = Modifier.fillMaxWidth().testTag("clear_demo_data_button")
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = WarmTerracotta, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("BORRAR DATOS DE PRUEBA", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = WarmTerracotta)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showOpenShiftDialog) {
        OpenShiftDialog(
            onDismiss = { showOpenShiftDialog = false },
            onConfirm = { usd, bs, notes ->
                onOpenShift(usd, bs, notes)
                showOpenShiftDialog = false
            }
        )
    }

    if (showCloseShiftDialog && shiftSummary.shift != null) {
        CloseShiftDialog(
            summary = shiftSummary,
            onDismiss = { showCloseShiftDialog = false },
            onConfirm = { actUsd, actBs, notes, shareWa ->
                onCloseShift(shiftSummary.shift, actUsd, actBs, notes)
                if (shareWa) {
                    val msg = ShareUtils.buildShiftCloseWhatsAppText(shiftSummary, settings, actUsd, actBs)
                    ShareUtils.openWhatsApp(context, settings.phone, msg)
                }
                showCloseShiftDialog = false
            }
        )
    }

    if (showExpenseDialog) {
        AddExpenseDialog(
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
            text = { Text("Se eliminarán todos los productos, facturas, cuentas fiado y turnos actuales para empezar en limpio en producción. Tus datos del negocio y tasas se conservan.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearDemoData()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmTerracotta)
                ) { Text("BORRAR TODO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("CANCELAR", color = StoneGray) }
            }
        )
    }
}

@Composable
private fun BusinessConfigCard(
    settings: StoreSettings,
    onSave: (String, String, String, String, String, String) -> Unit,
    onPickLogo: (Uri, (String) -> Unit) -> Unit
) {
    var name by remember(settings.storeName) { mutableStateOf(settings.storeName) }
    var rif by remember(settings.rif) { mutableStateOf(settings.rif) }
    var address by remember(settings.address) { mutableStateOf(settings.address) }
    var phone by remember(settings.phone) { mutableStateOf(settings.phone) }
    var thankYou by remember(settings.thankYouMessage) { mutableStateOf(settings.thankYouMessage) }
    var logoUri by remember(settings.logoUri) { mutableStateOf(settings.logoUri) }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickLogo(uri) { savedPath -> logoUri = savedPath }
        }
    }

    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("DATOS DEL NEGOCIO PARA FACTURAS", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StoneGray)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StoreLogoPreview(logoUri = logoUri, storeName = name, size = 56.dp)
                OutlinedButton(
                    onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    border = BorderStroke(1.dp, ChampagneBronze)
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null, tint = ChampagneBronze, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SUBIR LOGO PROPIO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DeepGraphite)
                }
            }
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre Comercial") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = rif, onValueChange = { rif = it }, label = { Text("RIF") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Dirección") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Teléfono / WhatsApp") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = thankYou,
                onValueChange = { thankYou = it },
                label = { Text("Mensaje de agradecimiento en el recibo") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSave(name.trim(), rif.trim(), address.trim(), phone.trim(), thankYou.trim(), logoUri) },
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneBronze, contentColor = DeepGraphite),
                modifier = Modifier.fillMaxWidth().testTag("save_business_info_button")
            ) {
                Text("GUARDAR DATOS DEL NEGOCIO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    valueUsd: String,
    sub: String,
    accent: androidx.compose.ui.graphics.Color,
    textOnAccent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(color = accent, shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = textOnAccent.copy(alpha = 0.78f))
            Text(valueUsd, fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp, color = textOnAccent)
            Text(sub, fontFamily = ChakraPetchFamily, fontSize = 10.sp, color = ChampagneBronze.takeIf { accent == DeepGraphite } ?: textOnAccent.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun OpenShiftDialog(onDismiss: () -> Unit, onConfirm: (Double, Double, String) -> Unit) {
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
                    Button(
                        onClick = {
                            onConfirm(usd.replace(",", ".").toDoubleOrNull() ?: 0.0, bs.replace(",", ".").toDoubleOrNull() ?: 0.0, notes)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite)
                    ) { Text("ABRIR", fontFamily = ChakraPetchFamily) }
                }
            }
        }
    }
}

@Composable
private fun CloseShiftDialog(
    summary: ShiftSummary,
    onDismiss: () -> Unit,
    onConfirm: (Double, Double, String, Boolean) -> Unit
) {
    var actUsd by remember { mutableStateOf(String.format("%.2f", summary.expectedCashUsd)) }
    var actBs by remember { mutableStateOf(String.format("%.2f", summary.expectedCashBs)) }
    var notes by remember { mutableStateOf("") }
    val diffUsd = (actUsd.replace(",", ".").toDoubleOrNull() ?: 0.0) - summary.expectedCashUsd
    val diffBs = (actBs.replace(",", ".").toDoubleOrNull() ?: 0.0) - summary.expectedCashBs

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = WarmIvory, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, BorderSoft)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Cierre y Cuadre de Caja", style = MaterialTheme.typography.headlineSmall)
                Text("Esperado: ${Formatters.usd(summary.expectedCashUsd)} / ${Formatters.bs(summary.expectedCashBs)}", style = MaterialTheme.typography.bodySmall, color = StoneGray)
                OutlinedTextField(value = actUsd, onValueChange = { actUsd = it }, label = { Text("Efectivo contado USD ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = actBs, onValueChange = { actBs = it }, label = { Text("Efectivo contado Bs.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Surface(color = if (diffUsd < -0.01 || diffBs < -0.01) TerracottaTint else SageTint, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Diferencia: ${Formatters.usd(diffUsd)}  ·  ${Formatters.bs(diffBs)}",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (diffUsd < -0.01 || diffBs < -0.01) WarmTerracotta else SageSuccess,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Observaciones") }, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onConfirm(actUsd.replace(",", ".").toDoubleOrNull() ?: 0.0, actBs.replace(",", ".").toDoubleOrNull() ?: 0.0, notes, false) },
                        modifier = Modifier.weight(1f)
                    ) { Text("CERRAR", fontFamily = ChakraPetchFamily, fontSize = 11.sp) }
                    Button(
                        onClick = { onConfirm(actUsd.replace(",", ".").toDoubleOrNull() ?: 0.0, actBs.replace(",", ".").toDoubleOrNull() ?: 0.0, notes, true) },
                        colors = ButtonDefaults.buttonColors(containerColor = SageSuccess),
                        modifier = Modifier.weight(1f)
                    ) { Text("CERRAR + WA", fontFamily = ChakraPetchFamily, fontSize = 11.sp) }
                }
            }
        }
    }
}

@Composable
private fun AddExpenseDialog(onDismiss: () -> Unit, onConfirm: (String, Double, Boolean) -> Unit) {
    var desc by remember { mutableStateOf("") }
    var amt by remember { mutableStateOf("") }
    var isUsd by remember { mutableStateOf(true) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = WarmIvory, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, BorderSoft)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Registrar Gasto / Salida", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Concepto (ej. bolsas, envíos)") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text(if (isUsd) "Monto USD" else "Monto Bs.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    FilterChip(selected = isUsd, onClick = { isUsd = true }, label = { Text("$") })
                    FilterChip(selected = !isUsd, onClick = { isUsd = false }, label = { Text("Bs.") })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("CANCELAR", color = StoneGray) }
                    Button(
                        onClick = {
                            val v = amt.replace(",", ".").toDoubleOrNull() ?: 0.0
                            if (desc.isNotBlank() && v > 0.0) onConfirm(desc, v, isUsd)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WarmTerracotta)
                    ) { Text("GUARDAR", fontFamily = ChakraPetchFamily) }
                }
            }
        }
    }
}
