package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ProductCategories
import com.example.data.ProductWithVariants
import com.example.ui.theme.BorderSoft
import com.example.ui.theme.BronzeTint
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.ChampagneBronze
import com.example.ui.theme.DeepGraphite
import com.example.ui.theme.FredokaFamily
import com.example.ui.theme.StoneGray
import com.example.ui.theme.SurfaceCream
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarmTerracotta

@Composable
fun CategoryManagerDialog(
    categories: List<String>,
    products: List<ProductWithVariants>,
    onAddCategory: (String) -> Unit,
    onRenameCategory: (oldName: String, newName: String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onMoveCategory: (index: Int, delta: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var newCategoryName by remember { mutableStateOf("") }
    var renamingCategory by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deletingCategory by remember { mutableStateOf<String?>(null) }

    val countsByCat = remember(products) {
        products.groupingBy { it.product.category }.eachCount()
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
                .padding(horizontal = 14.dp, vertical = 22.dp)
                .heightIn(max = 700.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Categorías",
                            style = MaterialTheme.typography.headlineSmall,
                            color = DeepGraphite
                        )
                        Text(
                            text = "Organiza tus filtros en Inventario y Nueva Venta",
                            style = MaterialTheme.typography.bodySmall,
                            color = StoneGray
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar", tint = DeepGraphite)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Add new category row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newCategoryName,
                        onValueChange = { newCategoryName = it },
                        label = { Text("Nueva categoría") },
                        placeholder = { Text("Ej: Accesorios") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SurfaceCream,
                            unfocusedContainerColor = SurfaceCream,
                            focusedBorderColor = ChampagneBronze,
                            unfocusedBorderColor = BorderSoft
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("category_new_input")
                    )
                    Button(
                        onClick = {
                            val clean = newCategoryName.trim()
                            if (clean.isNotEmpty()) {
                                onAddCategory(clean)
                                newCategoryName = ""
                            }
                        },
                        enabled = newCategoryName.trim().isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneBronze,
                            contentColor = DeepGraphite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("category_add_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Crear categoría", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CREAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }

                Spacer(Modifier.height(12.dp))

                Surface(
                    color = SurfaceCream,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderSoft),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        categories.forEachIndexed { idx, cat ->
                            val count = countsByCat[cat] ?: 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cat,
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = DeepGraphite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (count == 1) "1 producto" else "$count productos",
                                        fontFamily = ChakraPetchFamily,
                                        fontSize = 10.sp,
                                        color = StoneGray
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveCategory(idx, -1) },
                                    enabled = idx > 0
                                ) {
                                    Icon(
                                        Icons.Outlined.ArrowUpward,
                                        contentDescription = "Subir categoría",
                                        tint = if (idx > 0) DeepGraphite else StoneGray.copy(alpha = 0.3f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveCategory(idx, 1) },
                                    enabled = idx < categories.lastIndex
                                ) {
                                    Icon(
                                        Icons.Outlined.ArrowDownward,
                                        contentDescription = "Bajar categoría",
                                        tint = if (idx < categories.lastIndex) DeepGraphite else StoneGray.copy(alpha = 0.3f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        renamingCategory = cat
                                        renameText = cat
                                    }
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Editar nombre",
                                        tint = ChampagneBronze,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { deletingCategory = cat },
                                    enabled = categories.size > 1 || cat != ProductCategories.FALLBACK_CATEGORY
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Eliminar categoría",
                                        tint = if (categories.size > 1 || cat != ProductCategories.FALLBACK_CATEGORY) WarmTerracotta else StoneGray.copy(alpha = 0.3f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (idx < categories.lastIndex) {
                                HorizontalDivider(color = BorderSoft)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Surface(color = BronzeTint, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Si eliminas una categoría con productos, se moverán automáticamente a \"${ProductCategories.FALLBACK_CATEGORY}\".",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 10.sp,
                        color = DeepGraphite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    renamingCategory?.let { oldCat ->
        AlertDialog(
            onDismissRequest = { renamingCategory = null },
            containerColor = SurfaceCream,
            title = { Text("Renombrar categoría", style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Nuevo nombre") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = renameText.trim()
                        if (clean.isNotEmpty() && clean != oldCat) {
                            onRenameCategory(oldCat, clean)
                        }
                        renamingCategory = null
                    },
                    enabled = renameText.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneBronze, contentColor = DeepGraphite)
                ) { Text("GUARDAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { renamingCategory = null }) {
                    Text("CANCELAR", color = StoneGray, fontFamily = ChakraPetchFamily)
                }
            }
        )
    }

    deletingCategory?.let { cat ->
        val count = countsByCat[cat] ?: 0
        AlertDialog(
            onDismissRequest = { deletingCategory = null },
            containerColor = SurfaceCream,
            title = { Text("Eliminar categoría", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    if (count > 0)
                        "\"$cat\" tiene $count producto(s). Al eliminarla, pasarán automáticamente a \"${ProductCategories.FALLBACK_CATEGORY}\"."
                    else
                        "¿Deseas eliminar la categoría \"$cat\"?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCategory(cat)
                        deletingCategory = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmTerracotta)
                ) { Text("ELIMINAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) {
                    Text("CANCELAR", color = StoneGray, fontFamily = ChakraPetchFamily)
                }
            }
        )
    }
}
