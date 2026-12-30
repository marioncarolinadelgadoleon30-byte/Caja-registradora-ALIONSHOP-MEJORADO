package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.example.ui.theme.TerracottaTint
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarmTerracotta
import com.example.utils.Formatters
import java.util.Locale
import kotlin.math.abs

@Composable
fun TransferBsToBinanceDialog(
    availableBankBs: Double,
    currentUsdtRate: Double,
    onDismiss: () -> Unit,
    onConfirm: (amountBs: Double, binanceRateUsed: Double, notes: String) -> Unit
) {
    val safeRefRate = if (currentUsdtRate > 0.0) currentUsdtRate else 52.0
    var amountBsText by remember {
        mutableStateOf(
            if (availableBankBs > 0.009) String.format(Locale.US, "%.2f", availableBankBs) else ""
        )
    }
    var rateText by remember { mutableStateOf(String.format(Locale.US, "%.2f", safeRefRate)) }
    var notes by remember { mutableStateOf("") }

    val amountBs = amountBsText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val buyRate = rateText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val usdtReceived = if (amountBs > 0.0 && buyRate > 0.0) {
        InvoiceReceiptHelper.round2(amountBs / buyRate)
    } else 0.0
    val expectedUsdt = if (amountBs > 0.0 && safeRefRate > 0.0) {
        InvoiceReceiptHelper.round2(amountBs / safeRefRate)
    } else 0.0
    val adjustmentUsdt = InvoiceReceiptHelper.round2(usdtReceived - expectedUsdt)
    val hasAdjustment = abs(adjustmentUsdt) > 0.004
    val isValid = amountBs > 0.009 && buyRate > 0.01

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
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            Icons.Outlined.CurrencyExchange,
                            contentDescription = null,
                            tint = ChampagneBronze,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                "Pasar Bs. a Binance",
                                style = MaterialTheme.typography.headlineSmall,
                                color = DeepGraphite
                            )
                            Text(
                                "Saldo en banco: ${Formatters.bs(availableBankBs)}",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 10.sp,
                                color = StoneGray
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar", tint = DeepGraphite)
                    }
                }

                OutlinedTextField(
                    value = amountBsText,
                    onValueChange = { amountBsText = it },
                    label = { Text("Monto en Bolívares a cambiar (Bs.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("p2p_amount_bs_input")
                )

                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("Tasa real de compra en Binance P2P") },
                    supportingText = {
                        Text(
                            "Tasa de referencia actual: ${Formatters.rate(safeRefRate)}",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 10.sp,
                            color = StoneGray
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("p2p_rate_input")
                )

                Surface(
                    color = SageTint,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SageSuccess.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "USDT RECIBIDOS",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = SageSuccess
                            )
                            Text(
                                Formatters.usdt(usdtReceived),
                                fontFamily = FredokaFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = DeepGraphite
                            )
                        }
                        if (hasAdjustment) {
                            Surface(
                                color = if (adjustmentUsdt > 0) SurfaceCream else TerracottaTint,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val sign = if (adjustmentUsdt > 0) "+" else ""
                                Text(
                                    text = "Ajuste cambiario P2P: $sign${Formatters.usdt(adjustmentUsdt)} (se suma a Ganancia Neta Real)",
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (adjustmentUsdt > 0) SageSuccess else WarmTerracotta,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        } else {
                            Text(
                                "Sin diferencia cambiaria respecto a la tasa USDT actual.",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 9.5.sp,
                                color = StoneGray
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Nota / Referencia P2P (opcional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("p2p_notes_input")
                )

                Surface(
                    color = BronzeTint,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Descuenta ${Formatters.bs(amountBs)} del Saldo en Banco y suma ${Formatters.usdt(usdtReceived)} a tu caja de Divisas / Binance.",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 10.sp,
                        color = DeepGraphite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCELAR", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = StoneGray)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isValid) {
                                onConfirm(amountBs, buyRate, notes)
                            }
                        },
                        enabled = isValid,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepGraphite, contentColor = SurfaceCream),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("p2p_confirm_button")
                    ) {
                        Text("CONFIRMAR CAMBIO", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
