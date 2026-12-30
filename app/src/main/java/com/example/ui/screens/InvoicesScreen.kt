package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InvoiceWithItems
import com.example.ui.components.SectionCard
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
import com.example.ui.theme.WarmTerracotta
import com.example.utils.Formatters

@Composable
fun InvoicesScreen(
    invoices: List<InvoiceWithItems>,
    onSelectInvoice: (InvoiceWithItems) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(invoices, query) {
        val q = query.trim()
        if (q.isEmpty()) invoices
        else invoices.filter {
            it.invoice.invoiceNumber.contains(q, ignoreCase = true) ||
                it.invoice.customerName.contains(q, ignoreCase = true) ||
                it.invoice.customerCedula.contains(q, ignoreCase = true) ||
                it.items.any { item -> item.productName.contains(q, ignoreCase = true) }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Facturas y Recibos", style = MaterialTheme.typography.headlineMedium, color = DeepGraphite)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Buscar #0001, cliente o producto...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = StoneGray) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceCream,
                    unfocusedContainerColor = SurfaceCream,
                    focusedBorderColor = ChampagneBronze,
                    unfocusedBorderColor = BorderSoft
                ),
                modifier = Modifier.fillMaxWidth().testTag("invoices_search_input")
            )
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = StoneGray.copy(alpha = 0.5f), modifier = Modifier.size(52.dp))
                    Text("No hay comprobantes", style = MaterialTheme.typography.headlineSmall, color = DeepGraphite)
                    Text("Tus ventas completadas aparecerán aquí para imprimir o enviar por WhatsApp.", style = MaterialTheme.typography.bodyMedium, color = StoneGray)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.invoice.id }) { iwi ->
                    val inv = iwi.invoice
                    val isFiado = inv.fiadoBalanceUsd > 0.009
                    val isMixed = iwi.payments.size > 1
                    SectionCard(
                        borderColor = if (isFiado) WarmTerracotta.copy(alpha = 0.45f) else BorderSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectInvoice(iwi) }
                            .testTag("invoice_card_${inv.invoiceNumber}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = inv.invoiceNumber,
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = DeepGraphite
                                    )
                                    Surface(
                                        color = when {
                                            isFiado -> TerracottaTint
                                            isMixed -> BronzeTint
                                            else -> SageTint
                                        },
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = when {
                                                isFiado -> "FIADO"
                                                isMixed -> "MIXTO"
                                                else -> "PAGADA"
                                            },
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp,
                                            color = when {
                                                isFiado -> WarmTerracotta
                                                isMixed -> ChampagneBronze
                                                else -> SageSuccess
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(color = SurfaceCream, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = inv.rateType,
                                            fontFamily = ChakraPetchFamily,
                                            fontSize = 9.sp,
                                            color = StoneGray,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = Formatters.usd(inv.totalUsd),
                                    fontFamily = FredokaFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = DeepGraphite
                                )
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = if (inv.customerCedula.isNotBlank()) "${inv.customerName} · C.I. ${inv.customerCedula}" else inv.customerName,
                                    fontFamily = FredokaFamily,
                                    fontSize = 14.sp,
                                    color = DeepGraphite
                                )
                                Text(Formatters.bs(inv.totalBs), fontFamily = ChakraPetchFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = ChampagneBronze)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = iwi.items.joinToString(", ") {
                                        val c = it.colorName?.let { col -> " ($col)" } ?: ""
                                        "${Formatters.qty(it.quantity)}x ${it.productName}$c"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StoneGray,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(Formatters.dateTime(inv.timestamp), fontFamily = ChakraPetchFamily, fontSize = 10.sp, color = StoneGray)
                            }
                        }
                    }
                }
            }
        }
    }
}
