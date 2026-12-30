package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ImportDuplicateMode
import com.example.data.ParsedImportRow
import com.example.data.ParsedImportTable
import com.example.data.ProductCategories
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
import com.example.utils.Formatters
import com.example.utils.InventoryImportParser

@Composable
fun InventoryImportWizardDialog(
    table: ParsedImportTable,
    existingCategories: List<String>,
    existingProductNames: Set<String>,
    onDismiss: () -> Unit,
    onConfirmImport: (List<ParsedImportRow>, ImportDuplicateMode) -> Unit
) {
    var step by remember { mutableIntStateOf(1) } // 1 = Mapping, 2 = Preview & Confirm
    var mapping by remember(table) { mutableStateOf(InventoryImportParser.guessMapping(table.headers)) }
    var duplicateMode by remember { mutableStateOf(ImportDuplicateMode.ADD_NEW) }

    val previewRows = remember(table, mapping) {
        InventoryImportParser.buildRows(table, mapping, ProductCategories.FALLBACK_CATEGORY)
    }

    val newCategories = remember(previewRows, existingCategories) {
        previewRows.map { it.category.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .filter { cat -> existingCategories.none { it.equals(cat, ignoreCase = true) } }
    }

    val matchingExistingCount = remember(previewRows, existingProductNames) {
        previewRows.count { existingProductNames.contains(it.name.trim().lowercase()) }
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
                .heightIn(max = 780.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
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
                        Surface(color = BronzeTint, shape = RoundedCornerShape(10.dp)) {
                            Icon(
                                Icons.Outlined.FileUpload,
                                contentDescription = null,
                                tint = ChampagneBronze,
                                modifier = Modifier.padding(8.dp).size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Importar inventario",
                                style = MaterialTheme.typography.headlineSmall,
                                color = DeepGraphite
                            )
                            Text(
                                text = "${table.fileName} · ${table.rows.size} fila(s)",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 10.sp,
                                color = StoneGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar", tint = DeepGraphite)
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Step indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StepPill("1. COLUMNAS", active = step == 1, done = step > 1, modifier = Modifier.weight(1f))
                    StepPill("2. VISTA PREVIA", active = step == 2, done = false, modifier = Modifier.weight(1f))
                }

                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (step == 1) {
                        Text(
                            "Reconocemos automáticamente columnas de Excel/CSV/JSON e IUNCI (Producto, Precio, Costo, Stock, Categoría, Código):",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StoneGray
                        )

                        ColumnMappingCard(
                            label = "Nombre del producto *",
                            headers = table.headers,
                            sampleRow = table.rows.firstOrNull().orEmpty(),
                            selectedIndex = mapping.nameCol,
                            allowNone = false,
                            onSelect = { mapping = mapping.copy(nameCol = it) }
                        )
                        ColumnMappingCard(
                            label = "Precio (USD) *",
                            headers = table.headers,
                            sampleRow = table.rows.firstOrNull().orEmpty(),
                            selectedIndex = mapping.priceCol,
                            allowNone = false,
                            onSelect = { mapping = mapping.copy(priceCol = it) }
                        )
                        ColumnMappingCard(
                            label = "Stock / Cantidad",
                            headers = table.headers,
                            sampleRow = table.rows.firstOrNull().orEmpty(),
                            selectedIndex = mapping.stockCol,
                            allowNone = true,
                            onSelect = { mapping = mapping.copy(stockCol = it) }
                        )
                        ColumnMappingCard(
                            label = "Categoría (opcional)",
                            headers = table.headers,
                            sampleRow = table.rows.firstOrNull().orEmpty(),
                            selectedIndex = mapping.categoryCol,
                            allowNone = true,
                            onSelect = { mapping = mapping.copy(categoryCol = it) }
                        )
                        ColumnMappingCard(
                            label = "Costo USD (opcional)",
                            headers = table.headers,
                            sampleRow = table.rows.firstOrNull().orEmpty(),
                            selectedIndex = mapping.costCol,
                            allowNone = true,
                            onSelect = { mapping = mapping.copy(costCol = it) }
                        )
                        ColumnMappingCard(
                            label = "SKU / Código (opcional)",
                            headers = table.headers,
                            sampleRow = table.rows.firstOrNull().orEmpty(),
                            selectedIndex = mapping.skuCol,
                            allowNone = true,
                            onSelect = { mapping = mapping.copy(skuCol = it) }
                        )
                    } else {
                        // Summary pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(color = BronzeTint, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${previewRows.size}", fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = DeepGraphite)
                                    Text("PRODUCTOS", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = StoneGray)
                                }
                            }
                            Surface(color = SageTint, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${newCategories.size}", fontFamily = FredokaFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = SageSuccess)
                                    Text("CATEGORÍAS NUEVAS", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = SageSuccess)
                                }
                            }
                        }

                        if (newCategories.isNotEmpty()) {
                            Surface(color = SurfaceCream, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, BorderSoft)) {
                                Text(
                                    text = "Se crearán automáticamente: ${newCategories.joinToString(", ")}",
                                    fontFamily = ChakraPetchFamily,
                                    fontSize = 10.sp,
                                    color = DeepGraphite,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Import Mode Selector
                        Text(
                            "¿CÓMO QUIERES IMPORTAR?",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                        Surface(
                            color = SurfaceCream,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (duplicateMode == ImportDuplicateMode.ADD_NEW) ChampagneBronze else BorderSoft),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { duplicateMode = ImportDuplicateMode.ADD_NEW }
                                .testTag("import_mode_add_new")
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = duplicateMode == ImportDuplicateMode.ADD_NEW,
                                    onClick = { duplicateMode = ImportDuplicateMode.ADD_NEW },
                                    colors = RadioButtonDefaults.colors(selectedColor = ChampagneBronze)
                                )
                                Column {
                                    Text("Agregar a mi inventario actual (Recomendado)", fontFamily = FredokaFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = DeepGraphite)
                                    Text("No borra ni sobrescribe ningún producto existente.", style = MaterialTheme.typography.bodySmall, color = StoneGray)
                                }
                            }
                        }
                        Surface(
                            color = SurfaceCream,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (duplicateMode == ImportDuplicateMode.UPDATE_EXISTING) ChampagneBronze else BorderSoft),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { duplicateMode = ImportDuplicateMode.UPDATE_EXISTING }
                                .testTag("import_mode_update_existing")
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = duplicateMode == ImportDuplicateMode.UPDATE_EXISTING,
                                    onClick = { duplicateMode = ImportDuplicateMode.UPDATE_EXISTING },
                                    colors = RadioButtonDefaults.colors(selectedColor = ChampagneBronze)
                                )
                                Column {
                                    Text("Actualizar existentes si coinciden por nombre", fontFamily = FredokaFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = DeepGraphite)
                                    Text(
                                        if (matchingExistingCount > 0) "$matchingExistingCount coincidencia(s) encontrada(s) por nombre."
                                        else "Los productos nuevos se agregarán normalmente.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StoneGray
                                    )
                                }
                            }
                        }

                        Text(
                            "VISTA PREVIA (${previewRows.size.coerceAtMost(40)} de ${previewRows.size})",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                        Surface(
                            color = SurfaceCream,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, BorderSoft),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                previewRows.take(40).forEachIndexed { idx, r ->
                                    if (idx > 0) HorizontalDivider(color = BorderSoft)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = r.name,
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = DeepGraphite,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val meta = buildString {
                                                append(r.category)
                                                if (r.sku.isNotBlank()) append(" · ${r.sku}")
                                            }
                                            Text(
                                                text = meta,
                                                fontFamily = ChakraPetchFamily,
                                                fontSize = 10.sp,
                                                color = StoneGray
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = Formatters.usd(r.priceUsd),
                                                fontFamily = FredokaFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = DeepGraphite
                                            )
                                            Text(
                                                text = "Stock: ${r.stockQty} u.",
                                                fontFamily = ChakraPetchFamily,
                                                fontSize = 10.sp,
                                                color = ChampagneBronze
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (step == 2) {
                        OutlinedButton(
                            onClick = { step = 1 },
                            border = BorderStroke(1.dp, BorderSoft),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp), tint = DeepGraphite)
                            Spacer(Modifier.width(4.dp))
                            Text("ATRÁS", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = DeepGraphite)
                        }
                    }
                    Button(
                        onClick = {
                            if (step == 1) step = 2
                            else onConfirmImport(previewRows, duplicateMode)
                        },
                        enabled = if (step == 1) mapping.nameCol != null && mapping.priceCol != null else previewRows.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneBronze,
                            contentColor = DeepGraphite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag(if (step == 1) "import_next_step_button" else "import_confirm_button")
                    ) {
                        if (step == 1) {
                            Text("VER VISTA PREVIA (${previewRows.size})", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("CONFIRMAR IMPORTACIÓN", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepPill(
    label: String,
    active: Boolean,
    done: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = when {
        active -> DeepGraphite
        done -> SageTint
        else -> SurfaceCream
    }
    val fg = when {
        active -> ChampagneBronze
        done -> SageSuccess
        else -> StoneGray
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (active) DeepGraphite else BorderSoft),
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Text(label, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = fg)
        }
    }
}

@Composable
private fun ColumnMappingCard(
    label: String,
    headers: List<String>,
    sampleRow: List<String>,
    selectedIndex: Int?,
    allowNone: Boolean,
    onSelect: (Int?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedHeader = selectedIndex?.let { headers.getOrNull(it) } ?: "— No asignar —"
    val sampleValue = selectedIndex?.let { sampleRow.getOrNull(it)?.trim() }.orEmpty()

    Surface(
        color = SurfaceCream,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (selectedIndex != null) ChampagneBronze.copy(alpha = 0.65f) else BorderSoft),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = StoneGray)
                Text(
                    text = selectedHeader,
                    fontFamily = FredokaFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (selectedIndex != null) DeepGraphite else StoneGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (sampleValue.isNotEmpty()) {
                    Text(
                        text = "Ej: $sampleValue",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChampagneBronze,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box {
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Seleccionar columna", tint = DeepGraphite)
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    if (allowNone) {
                        DropdownMenuItem(
                            text = { Text("— No asignar —", color = StoneGray) },
                            onClick = {
                                onSelect(null)
                                expanded = false
                            }
                        )
                    }
                    headers.forEachIndexed { idx, header ->
                        val preview = sampleRow.getOrNull(idx)?.take(28).orEmpty()
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(header, fontFamily = FredokaFamily, fontWeight = FontWeight.Medium)
                                    if (preview.isNotEmpty()) {
                                        Text("Ej: $preview", fontSize = 11.sp, color = StoneGray)
                                    }
                                }
                            },
                            onClick = {
                                onSelect(idx)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}
