package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.window.DialogProperties
import com.example.data.ExpenseCategories
import com.example.data.ExpensePaymentMethods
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
import com.example.utils.Formatters
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterExpenseDialog(
    activeRate: Double,
    rateLabel: String,
    onDismiss: () -> Unit,
    onSave: (description: String, amount: Double, isUsd: Boolean, category: String, paymentMethod: String, timestamp: Long) -> Unit
) {
    val context = LocalContext.current
    var category by remember { mutableStateOf(ExpenseCategories.ALL.first()) }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var isUsd by remember { mutableStateOf(true) }
    var paymentMethod by remember { mutableStateOf(ExpensePaymentMethods.EFECTIVO_USD) }
    var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val safeRate = if (activeRate > 0.0) activeRate else 52.0
    val amountVal = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val equivUsd = if (isUsd) amountVal else amountVal / safeRate
    val equivBs = if (isUsd) amountVal * safeRate else amountVal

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
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 760.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Registrar Gasto", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar", tint = DeepGraphite)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Categoría del gasto
                    Text(
                        text = "CATEGORÍA DEL GASTO",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                        color = StoneGray
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExpenseCategories.ALL.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = {
                                    Text(
                                        text = cat,
                                        fontFamily = FredokaFamily,
                                        fontWeight = if (category == cat) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 12.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WarmTerracotta,
                                    selectedLabelColor = SurfaceCream,
                                    containerColor = SurfaceCream
                                )
                            )
                        }
                    }

                    // Descripción / Concepto
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Descripción / Concepto") },
                        placeholder = { Text("Ej. Pago quincena vendedor, alquiler...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_desc_input")
                    )

                    // Monto y Moneda con conversión automática
                    Text(
                        text = "MONTO Y MONEDA",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                        color = StoneGray
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text(if (isUsd) "Monto USD ($)" else "Monto Bs.") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("expense_amount_input")
                        )
                        FilterChip(
                            selected = isUsd,
                            onClick = {
                                isUsd = true
                                if (paymentMethod == ExpensePaymentMethods.EFECTIVO_BS ||
                                    paymentMethod == ExpensePaymentMethods.PAGO_MOVIL ||
                                    paymentMethod == ExpensePaymentMethods.TRANSFERENCIA
                                ) {
                                    paymentMethod = ExpensePaymentMethods.EFECTIVO_USD
                                }
                            },
                            label = { Text("USD", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepGraphite,
                                selectedLabelColor = SurfaceCream,
                                containerColor = SurfaceCream
                            )
                        )
                        FilterChip(
                            selected = !isUsd,
                            onClick = {
                                isUsd = false
                                if (paymentMethod == ExpensePaymentMethods.EFECTIVO_USD ||
                                    paymentMethod == ExpensePaymentMethods.ZELLE_BINANCE
                                ) {
                                    paymentMethod = ExpensePaymentMethods.EFECTIVO_BS
                                }
                            },
                            label = { Text("BS.", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepGraphite,
                                selectedLabelColor = SurfaceCream,
                                containerColor = SurfaceCream
                            )
                        )
                    }

                    // Equivalente automático según tasa del día
                    Surface(
                        color = BronzeTint,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "EQUIV. ($rateLabel ${Formatters.rate(safeRate)})",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = StoneGray
                            )
                            Text(
                                text = if (isUsd) Formatters.bs(equivBs) else Formatters.usd(equivUsd),
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = DeepGraphite
                            )
                        }
                    }

                    // Método de salida
                    Text(
                        text = "MÉTODO DE SALIDA",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                        color = StoneGray
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExpensePaymentMethods.ALL.forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = {
                                    Text(
                                        text = method.uppercase(),
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepGraphite,
                                    selectedLabelColor = SurfaceCream,
                                    containerColor = SurfaceCream
                                )
                            )
                        }
                    }

                    // Fecha (por defecto hoy)
                    Text(
                        text = "FECHA",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                        color = StoneGray
                    )
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    val chosen = Calendar.getInstance().apply {
                                        set(year, month, day, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
                                    }
                                    selectedDateMillis = chosen.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        border = BorderStroke(1.dp, BorderSoft),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(
                            Icons.Outlined.CalendarToday,
                            contentDescription = "Seleccionar fecha",
                            tint = ChampagneBronze,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = Formatters.dateOnly(selectedDateMillis),
                            fontFamily = FredokaFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = DeepGraphite
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCELAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = StoneGray)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val safeDesc = description.trim().ifEmpty { category }
                            if (amountVal > 0.0) {
                                onSave(safeDesc, amountVal, isUsd, category, paymentMethod, selectedDateMillis)
                            }
                        },
                        enabled = amountVal > 0.0,
                        colors = ButtonDefaults.buttonColors(containerColor = WarmTerracotta, contentColor = SurfaceCream),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("save_expense_button")
                    ) {
                        Text("GUARDAR GASTO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
