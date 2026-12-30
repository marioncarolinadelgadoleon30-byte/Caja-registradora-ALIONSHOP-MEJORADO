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
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CurrencyExchange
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
import com.example.data.InvoiceReceiptHelper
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
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterExpenseDialog(
    usdtRate: Double,
    onDismiss: () -> Unit,
    onSave: (description: String, amount: Double, isUsd: Boolean, category: String, paymentMethod: String, timestamp: Long) -> Unit
) {
    val context = LocalContext.current
    var category by remember { mutableStateOf(ExpenseCategories.ALL.first()) }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    // true = Divisas (Efectivo USD / Binance / Zelle), false = Bolívares (Banco / Pago Móvil / Efectivo Bs.)
    var isUsd by remember { mutableStateOf(false) }
    var paymentMethod by remember { mutableStateOf(ExpensePaymentMethods.PAGO_MOVIL) }
    var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val safeUsdtRate = if (usdtRate > 0.0) usdtRate else 52.0
    val amountVal = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val realUsdt = if (isUsd) {
        InvoiceReceiptHelper.round2(amountVal.coerceAtLeast(0.0))
    } else {
        InvoiceReceiptHelper.round2((amountVal / safeUsdtRate).coerceAtLeast(0.0))
    }
    val methodOptions = if (isUsd) ExpensePaymentMethods.DIVISAS else ExpensePaymentMethods.BOLIVARES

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
                .heightIn(max = 780.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Registrar Gasto", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                        Text(
                            "Contabilidad interna en USDT (Tasa Binance ${Formatters.rate(safeUsdtRate)})",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                    }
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
                        placeholder = { Text("Ej. Pago quincena, bolsas, delivery...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_desc_input")
                    )

                    // Selector claro de moneda / origen del pago
                    Text(
                        text = "MONEDA Y ORIGEN DEL PAGO",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                        color = StoneGray
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = if (!isUsd) DeepGraphite else SurfaceCream,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (!isUsd) DeepGraphite else BorderSoft),
                            onClick = {
                                isUsd = false
                                if (!ExpensePaymentMethods.isBsMethod(paymentMethod)) {
                                    paymentMethod = ExpensePaymentMethods.PAGO_MOVIL
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("expense_currency_bs")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.AccountBalance,
                                    contentDescription = null,
                                    tint = if (!isUsd) ChampagneBronze else StoneGray,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Bolívares (Banco / Pago Móvil / Efectivo Bs.)",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp,
                                        color = if (!isUsd) SurfaceCream else DeepGraphite
                                    )
                                    Text(
                                        text = "Descuenta de Banco (Bs.) y resta USDT reales",
                                        fontFamily = ChakraPetchFamily,
                                        fontSize = 9.5.sp,
                                        color = if (!isUsd) ChampagneBronze else StoneGray
                                    )
                                }
                            }
                        }

                        Surface(
                            color = if (isUsd) DeepGraphite else SurfaceCream,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (isUsd) DeepGraphite else BorderSoft),
                            onClick = {
                                isUsd = true
                                if (ExpensePaymentMethods.isBsMethod(paymentMethod)) {
                                    paymentMethod = ExpensePaymentMethods.ZELLE_BINANCE
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("expense_currency_usd")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.CurrencyExchange,
                                    contentDescription = null,
                                    tint = if (isUsd) ChampagneBronze else StoneGray,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Divisas (Efectivo USD / Binance / Zelle)",
                                        fontFamily = FredokaFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp,
                                        color = if (isUsd) SurfaceCream else DeepGraphite
                                    )
                                    Text(
                                        text = "Descuenta directo del saldo en Divisas / Binance",
                                        fontFamily = ChakraPetchFamily,
                                        fontSize = 9.5.sp,
                                        color = if (isUsd) ChampagneBronze else StoneGray
                                    )
                                }
                            }
                        }
                    }

                    // Monto en la moneda elegida
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text(if (isUsd) "Monto en USD / USDT ($)" else "Monto en Bolívares (Bs.)") },
                        placeholder = { Text(if (isUsd) "Ej. 4.50" else "Ej. 565.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_amount_input")
                    )

                    // Equivalente real en USDT (base Binance)
                    Surface(
                        color = if (isUsd) SageTint else BronzeTint,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isUsd) SageSuccess.copy(alpha = 0.35f) else ChampagneBronze.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isUsd) "IMPACTO REAL EN USDT" else "EQUIV. REAL USDT (BINANCE)",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = StoneGray
                                )
                                Text(
                                    text = Formatters.usdt(realUsdt),
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = DeepGraphite
                                )
                            }
                            Text(
                                text = if (isUsd) {
                                    "Se restará ${Formatters.usdt(realUsdt)} de Divisas/Binance y de la ganancia neta."
                                } else {
                                    "Tasa USDT guardada: ${Formatters.rate(safeUsdtRate)} · Se descontará ${Formatters.bs(amountVal)} de Banco."
                                },
                                fontFamily = ChakraPetchFamily,
                                fontSize = 9.5.sp,
                                color = StoneGray
                            )
                        }
                    }

                    // Método específico dentro de la moneda elegida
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
                        methodOptions.forEach { method ->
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
