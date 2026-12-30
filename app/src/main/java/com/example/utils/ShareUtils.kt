package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.example.data.FiadoChargeItem
import com.example.data.FiadoWithPayments
import com.example.data.InvoiceReceiptHelper
import com.example.data.InvoiceWithItems
import com.example.data.QuoteEntity
import com.example.data.ShiftSummary
import com.example.data.StoreSettings
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val vzSymbols = DecimalFormatSymbols(Locale("es", "VE")).apply {
        decimalSeparator = ','
        groupingSeparator = '.'
    }
    private val bsFormat = DecimalFormat("#,##0.00", vzSymbols)
    private val usdFormat = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))
    private val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale("es", "VE"))
    private val dateOnlyFormat = SimpleDateFormat("dd/MM/yyyy", Locale("es", "VE"))

    fun usd(amount: Double): String = "$${usdFormat.format(amount)}"
    fun usdt(amount: Double): String = "${usdFormat.format(amount)} USDT"
    fun bs(amount: Double): String = "Bs. ${bsFormat.format(amount)}"
    fun rate(value: Double): String = "Bs. ${bsFormat.format(value)}"
    fun dateTime(millis: Long): String = dateTimeFormat.format(Date(millis))
    fun dateOnly(millis: Long): String = dateOnlyFormat.format(Date(millis))
    fun qty(q: Double): String =
        if (q % 1.0 == 0.0) q.toInt().toString() else String.format(Locale.US, "%.2f", q).trimEnd('0').trimEnd('.')

    fun isIndividualSetPiece(productName: String): Boolean =
        productName.contains(" - Solo Dama", ignoreCase = true) ||
            productName.contains(" - Solo Caballero", ignoreCase = true)

    fun invoiceItemQtyLabel(productName: String, quantity: Double): String {
        return if (isIndividualSetPiece(productName)) {
            val pieces = quantity * 2.0
            "${qty(pieces)}x"
        } else {
            "${qty(quantity)}x"
        }
    }

    fun invoiceItemUnitPriceUsd(productName: String, unitPriceUsd: Double): Double {
        return if (isIndividualSetPiece(productName)) unitPriceUsd / 2.0 else unitPriceUsd
    }

    fun invoiceItemPriceDetail(productName: String, unitPriceUsd: Double, quantity: Double, rateValue: Double? = null): String {
        val unitUsd = invoiceItemUnitPriceUsd(productName, unitPriceUsd)
        val suffix = if (isIndividualSetPiece(productName)) " (${qty(quantity)} set)" else ""
        return if (rateValue != null) {
            "${usd(unitUsd)} c/u · ${bs(unitUsd * rateValue)}$suffix"
        } else {
            "${usd(unitUsd)} c/u$suffix"
        }
    }
}

object ShareUtils {
    private const val COLOR_IVORY = 0xFFF5F2EB.toInt()
    private const val COLOR_CARD = 0xFFFFFDF9.toInt()
    private const val COLOR_GRAPHITE = 0xFF18181B.toInt()
    private const val COLOR_BRONZE = 0xFFB68D5C.toInt()
    private const val COLOR_BRONZE_TINT = 0xFFF1E8DC.toInt()
    private const val COLOR_STONE = 0xFF6B6B70.toInt()
    private const val COLOR_BORDER = 0xFFE0D9CC.toInt()
    private const val COLOR_TERRACOTTA = 0xFF9E5A47.toInt()
    private const val COLOR_TERRACOTTA_TINT = 0xFFF5E6E1.toInt()
    private const val COLOR_SAGE = 0xFF3B6E52.toInt()
    private const val COLOR_SAGE_TINT = 0xFFE4EFE8.toInt()

    private fun cleanStoreName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("\\s+STORE\\b", RegexOption.IGNORE_CASE), "").trim()
        return cleaned.ifBlank { "AlionShop" }
    }

    private fun isFiadoInvoice(invoice: InvoiceWithItems): Boolean {
        return invoice.invoice.fiadoBalanceUsd > 0.009 ||
            invoice.payments.any { it.method.isCredit }
    }

    private fun fiadoPendingAmountUsd(invoice: InvoiceWithItems): Double {
        return if (invoice.invoice.fiadoBalanceUsd > 0.009) {
            invoice.invoice.fiadoBalanceUsd
        } else {
            invoice.payments.filter { it.method.isCredit }.sumOf { it.amountUsdEquivalent }
        }
    }

    fun buildInvoiceWhatsAppText(
        invoice: InvoiceWithItems,
        settings: StoreSettings
    ): String = buildString {
        val inv = invoice.invoice
        val storeName = cleanStoreName(settings.storeName)
        val hasFiado = isFiadoInvoice(invoice)
        val pendingUsd = fiadoPendingAmountUsd(invoice)
        val rp = InvoiceReceiptHelper.compute(invoice, settings.bcvRate, settings.binanceRate)

        val displayEmail = settings.email.trim().ifBlank { StoreSettings.DEFAULT_EMAIL }
        appendLine("*$storeName*")
        if (settings.rif.isNotBlank()) {
            appendLine("RIF: ${settings.rif}")
        }
        val contactLine = listOfNotNull(
            settings.phone.takeIf { it.isNotBlank() },
            displayEmail.takeIf { it.isNotBlank() }
        ).joinToString(" · ")
        if (contactLine.isNotBlank()) {
            appendLine(contactLine)
        }
        appendLine("Estado: *${if (hasFiado && pendingUsd > 0.009) "SALDO PENDIENTE" else "PAGADO"}*")
        appendLine("Comprobante: *${inv.invoiceNumber}*")
        appendLine("Fecha: ${Formatters.dateTime(inv.timestamp)}")
        appendLine("Cliente: ${inv.customerName}")
        if (inv.customerCedula.isNotBlank()) {
            appendLine("C.I.: ${inv.customerCedula}")
        }
        if (!rp.isBsOnlyPayment) {
            appendLine("Tasa BCV: ${Formatters.rate(rp.bcvRate)}")
        }
        appendLine("━━━━━━━━━━━━━━━━")
        appendLine("*Detalle de productos:*")
        rp.productItems.forEach { item ->
            val lineTotalUsd = InvoiceReceiptHelper.round2((item.unitPriceUsd * item.quantity - item.itemDiscountUsd).coerceAtLeast(0.0))
            val colorSuffix = item.colorName?.takeIf { it.isNotBlank() && it != "Servicio" }?.let { " [$it]" } ?: ""
            val qtyLabel = Formatters.invoiceItemQtyLabel(item.productName, item.quantity)
            if (rp.isBsOnlyPayment) {
                val unitBs = rp.itemUnitBs(Formatters.invoiceItemUnitPriceUsd(item.productName, item.unitPriceUsd))
                val lineTotalBs = rp.itemLineBs(lineTotalUsd)
                appendLine("• $qtyLabel ${item.productName}$colorSuffix — ${Formatters.bs(lineTotalBs)}")
                appendLine("  ${Formatters.bs(unitBs)} c/u")
            } else {
                val discountNote = if (item.itemDiscountUsd > 0.009) {
                    " (Desc: -${Formatters.usd(InvoiceReceiptHelper.round2(item.itemDiscountUsd))})"
                } else ""
                val unitDetail = Formatters.invoiceItemPriceDetail(item.productName, item.unitPriceUsd, item.quantity)
                appendLine("• $qtyLabel ${item.productName}$colorSuffix — ${Formatters.usd(lineTotalUsd)}$discountNote")
                appendLine("  $unitDetail")
            }
        }
        appendLine("━━━━━━━━━━━━━━━━")
        if (inv.isWholesale) {
            appendLine("Venta Mayorista")
        }
        if (inv.wholesaleSavingsUsd > 0.009) {
            val savedStr = if (rp.isBsOnlyPayment) {
                Formatters.bs(InvoiceReceiptHelper.round2(inv.wholesaleSavingsUsd * rp.binanceRate))
            } else {
                Formatters.usd(InvoiceReceiptHelper.round2(inv.wholesaleSavingsUsd))
            }
            appendLine("Ahorro al mayor: -$savedStr")
        }
        if (!rp.isBsOnlyPayment && inv.discountUsd > 0.009) {
            appendLine("Descuento: -${Formatters.usd(InvoiceReceiptHelper.round2(inv.discountUsd))}")
        }
        if (inv.refundedUsd > 0.009) {
            val refStr = if (rp.isBsOnlyPayment) {
                Formatters.bs(InvoiceReceiptHelper.round2(inv.refundedUsd * rp.binanceRate))
            } else {
                Formatters.usd(InvoiceReceiptHelper.round2(inv.refundedUsd))
            }
            appendLine("Reembolsado: -$refStr")
        }
        if (rp.isBsOnlyPayment) {
            appendLine("Subtotal: ${Formatters.bs(rp.productsSubtotalBs)}")
            if (rp.hasDeliveryLine) {
                appendLine("${rp.deliveryLabel}: ${Formatters.bs(rp.deliveryCostBs)}")
            }
            appendLine("*TOTAL BS:* ${Formatters.bs(rp.totalBsForBsPayment)}")
        } else {
            appendLine("Subtotal: ${Formatters.usd(rp.productsSubtotalUsd)}")
            if (rp.hasDeliveryLine) {
                appendLine("${rp.deliveryLabel}: ${Formatters.usd(rp.deliveryCostUsd)}")
            }
            if (rp.hasDivisaDiscount) {
                appendLine("Precio de referencia: ${Formatters.usd(rp.referenceUsd)}")
                appendLine("Descuento por pago en divisa: -${Formatters.usd(rp.divisaDiscountUsd)}")
            }
            appendLine("*TOTAL USD ($):* ${Formatters.usd(rp.finalTotalUsd)}")
            appendLine("*TOTAL Bs. (BCV):* ${Formatters.bs(rp.totalBsAtBcv)}")
        }
        appendLine()
        appendLine("*Método de pago:*")
        if (invoice.payments.isNotEmpty()) {
            invoice.payments.forEach { p ->
                val amtRounded = InvoiceReceiptHelper.round2(p.amountOriginal)
                val orig = if (p.method.isUsd) Formatters.usd(amtRounded) else Formatters.bs(amtRounded)
                val ref = if (p.reference.isNotBlank()) " (Ref: ${p.reference})" else ""
                appendLine("- ${p.method.label}: $orig$ref")
            }
        } else if (hasFiado) {
            appendLine("- Fiado (Crédito)")
        } else {
            appendLine("- Pago directo")
        }
        if (hasFiado && pendingUsd > 0.009) {
            appendLine()
            appendLine("*SALDO PENDIENTE:* ${Formatters.usd(InvoiceReceiptHelper.round2(pendingUsd))} (${Formatters.bs(InvoiceReceiptHelper.round2(pendingUsd * rp.bcvRate))})")
            appendLine()
            appendLine(settings.fiadoHookMessage.ifBlank { StoreSettings.DEFAULT_FIADO_HOOK_MESSAGE })
        } else {
            appendLine()
            appendLine(settings.thankYouMessage.ifBlank { "¡Gracias por tu compra en $storeName!" })
        }
        if (settings.freeDeliveryEnabled && settings.freeDeliveryMinUsd > 0.0) {
            appendLine("Delivery gratis en compras desde $${settings.formatFreeDeliveryMin()}")
        }
    }

    fun buildFiadoCollectionWhatsAppText(
        fiado: FiadoWithPayments,
        settings: StoreSettings
    ): String = buildString {
        val acc = fiado.account
        val storeName = cleanStoreName(settings.storeName)
        val rate = settings.rateFor(settings.defaultRateType)
        appendLine("Hola *${acc.customerName}*, te saludamos de *$storeName*")
        appendLine()
        appendLine("Te enviamos tu estado de cuenta pendiente:")
        appendLine("• Comprobante(s): ${acc.invoiceNumber}")
        if (acc.customerCedula.isNotBlank()) {
            appendLine("• C.I.: ${acc.customerCedula}")
        }
        appendLine("• Fecha de compra: ${Formatters.dateOnly(acc.createdAt)} (${fiado.daysOld} días)")
        appendLine("• Método de pago: Fiado (Crédito)")
        val sortedCharges = fiado.charges.sortedBy { it.timestamp }
        if (sortedCharges.isNotEmpty()) {
            appendLine("━━━━━━━━━━━━━━━━")
            appendLine("*Detalle de productos:*")
            sortedCharges.forEach { charge ->
                val items = FiadoChargeItem.listFromJson(charge.itemsJson)
                val dateLabel = Formatters.dateOnly(charge.timestamp)
                items.forEach { item ->
                    val colorSuffix = item.colorName?.takeIf { it.isNotBlank() && it != "Servicio" }?.let { " [$it]" } ?: ""
                    val qtyLabel = Formatters.invoiceItemQtyLabel(item.productName, item.quantity)
                    appendLine("• $qtyLabel ${item.productName}$colorSuffix — Subtotal: ${Formatters.usd(item.lineTotalUsd)} ($dateLabel)")
                }
            }
            appendLine("━━━━━━━━━━━━━━━━")
        }
        appendLine("• Monto inicial fiado: ${Formatters.usd(acc.initialDebtUsd)}")
        if (fiado.totalAbonosUsd > 0.009) {
            appendLine("• Abonos realizados: -${Formatters.usd(fiado.totalAbonosUsd)}")
        }
        if (fiado.totalRefundsUsd > 0.009) {
            appendLine("• Reembolsos aplicados: -${Formatters.usd(fiado.totalRefundsUsd)}")
        }
        appendLine()
        appendLine("*SALDO PENDIENTE:*")
        appendLine("USD ($): ${Formatters.usd(acc.balanceUsd)}")
        appendLine("Bs. (${settings.defaultRateType.label}): ${Formatters.bs(acc.balanceUsd * rate)} (Tasa: ${Formatters.rate(rate)})")
        appendLine()
        appendLine(settings.fiadoHookMessage.ifBlank { StoreSettings.DEFAULT_FIADO_HOOK_MESSAGE })
    }

    fun buildQuoteWhatsAppText(
        quote: QuoteEntity,
        settings: StoreSettings
    ): String = buildString {
        val storeName = cleanStoreName(settings.storeName)
        val headerLabel = if (quote.isDelivery) "COTIZACIÓN DELIVERY" else "COTIZACIÓN / PRESUPUESTO"
        appendLine("*$headerLabel — $storeName*")
        appendLine("RIF: ${settings.rif}")
        appendLine("N° Cotización: *${quote.quoteNumber}*")
        appendLine("Fecha: ${Formatters.dateTime(quote.timestamp)}")
        if (quote.validityText.isNotBlank()) {
            appendLine("Vigencia: ${quote.validityText}")
        }
        appendLine("Cliente: ${quote.customerName}")
        if (quote.customerCedula.isNotBlank()) {
            appendLine("C.I.: ${quote.customerCedula}")
        }
        if (quote.isDelivery && quote.deliveryAddress.isNotBlank()) {
            appendLine("Dirección / Zona: ${quote.deliveryAddress}")
        }
        appendLine("━━━━━━━━━━━━━━━━")
        val arr = runCatching { JSONArray(quote.itemsJson) }.getOrNull()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("productName", "Producto")
                val qty = o.optDouble("quantity", 1.0)
                val price = o.optDouble("unitPriceUsd", 0.0)
                val wApplied = o.optBoolean("wholesaleApplied", false)
                val wPrice = o.optDouble("wholesalePriceUsd", 0.0)
                val wPct = o.optDouble("wholesaleDiscountPct", 0.0)
                val wUnit = when {
                    wApplied && wPrice > 0.0 && wPrice < price -> wPrice
                    wApplied && wPct > 0.0 -> price * (1.0 - wPct / 100.0)
                    else -> price
                }
                val net = (qty * wUnit).coerceAtLeast(0.0)
                val isService = o.optBoolean("isManualService", false)
                val colorName = o.optString("colorName", "").takeIf { it.isNotBlank() && it != "Servicio" }
                val colorSuffix = colorName?.let { " [$it]" } ?: ""
                val tag = when {
                    isService -> " [Servicio]"
                    wApplied && wUnit < price -> " [Mayor]"
                    else -> ""
                }
                val qtyLabel = Formatters.invoiceItemQtyLabel(name, qty)
                appendLine("• $qtyLabel $name$colorSuffix$tag — ${Formatters.usd(net)}")
            }
        }
        appendLine("━━━━━━━━━━━━━━━━")
        appendLine("Subtotal productos: ${Formatters.usd(quote.subtotalUsd)}")
        if (quote.wholesaleSavingsUsd > 0.009) {
            appendLine("Ahorro al mayor (SKU): -${Formatters.usd(quote.wholesaleSavingsUsd)}")
        }
        val extraDiscount = (quote.discountUsd - quote.wholesaleSavingsUsd).coerceAtLeast(0.0)
        if (extraDiscount > 0.009) {
            appendLine("Descuento adicional: -${Formatters.usd(extraDiscount)}")
        }
        if (quote.isDelivery) {
            appendLine("Delivery / Envío: ${Formatters.usd(quote.deliveryCostUsd)}")
        }
        appendLine("*TOTAL FINAL USD:* ${Formatters.usd(quote.totalUsd)}")
        val bcvBs = if (quote.bcvTotalBs > 0.0) quote.bcvTotalBs else quote.totalUsd * settings.bcvRate
        val binanceBs = if (quote.binanceTotalBs > 0.0) quote.binanceTotalBs else quote.totalUsd * settings.binanceRate
        appendLine("• Tasa BCV (${Formatters.rate(settings.bcvRate)}): ${Formatters.bs(bcvBs)}")
        appendLine("• Tasa Binance (${Formatters.rate(settings.binanceRate)}): ${Formatters.bs(binanceBs)}")
        if (quote.isDelivery && quote.deliveryNote.isNotBlank()) {
            appendLine()
            appendLine("Nota repartidor: ${quote.deliveryNote}")
        }
        if (quote.notes.isNotBlank()) {
            appendLine("Nota: ${quote.notes}")
        }
        appendLine()
        appendLine("_Este presupuesto no descuenta inventario hasta confirmar el pedido._")
        if (settings.thankYouMessage.isNotBlank()) {
            appendLine(settings.thankYouMessage)
        }
    }

    fun buildShiftCloseWhatsAppText(
        summary: ShiftSummary,
        settings: StoreSettings,
        actualUsd: Double? = null,
        actualBs: Double? = null
    ): String = buildString {
        val storeName = cleanStoreName(settings.storeName)
        val shift = summary.shift
        val usdtRate = if (settings.binanceRate > 0.0) settings.binanceRate else settings.bcvRate
        appendLine("*CUADRE DE CAJA (BASE BINANCE USDT) — $storeName*")
        if (shift != null) {
            appendLine("Apertura: ${Formatters.dateTime(shift.openedAt)}")
            if (shift.closedAt != null) {
                appendLine("Cierre: ${Formatters.dateTime(shift.closedAt)}")
            }
            appendLine("Fondo inicial: ${Formatters.usdt(shift.openingUsd)} / ${Formatters.bs(shift.openingBs)}")
        }
        appendLine("Tasa USDT ref.: ${Formatters.rate(usdtRate)}")
        appendLine("━━━━━━━━━━━━━━━━")
        appendLine("*Ventas del turno (${summary.shiftSalesCount}):* ${Formatters.usd(summary.shiftTotalSalesUsd)} USDT")
        appendLine("• Cobrado en Divisas: ${Formatters.usd(summary.collectedDivisasUsd)} USD")
        appendLine("• Cobrado en Banco (Bs.): ${Formatters.bs(summary.collectedBs)} (${Formatters.usdt(summary.collectedBsUsdt)})")
        appendLine()
        appendLine("*Gastos / Salidas del turno:* -${Formatters.usdt(summary.expensesUsd)}")
        if (summary.expensesFromBs > 0.009) {
            appendLine("• Banco Bs.: -${Formatters.bs(summary.expensesFromBs)} (-${Formatters.usdt(summary.expensesFromBsUsdt)})")
        }
        if (summary.expensesFromDivisasUsdt > 0.009) {
            appendLine("• Divisas / Binance: -${Formatters.usdt(summary.expensesFromDivisasUsdt)}")
        }
        if (summary.refundsCount > 0 || summary.refundsUsd > 0.009) {
            appendLine("Reembolsos (${summary.refundsCount}): -${Formatters.usdt(summary.refundsUsd)}")
        }
        if (summary.p2pBsTransferred > 0.009) {
            appendLine()
            appendLine("*Pasado a Binance P2P:* -${Formatters.bs(summary.p2pBsTransferred)} → +${Formatters.usdt(summary.p2pUsdtReceived)}")
            if (kotlin.math.abs(summary.p2pAdjustmentUsdt) > 0.004) {
                val sign = if (summary.p2pAdjustmentUsdt > 0) "+" else ""
                appendLine("• Ajuste cambiario P2P: $sign${Formatters.usdt(summary.p2pAdjustmentUsdt)}")
            }
        }
        appendLine("━━━━━━━━━━━━━━━━")
        appendLine("*Saldo pendiente por cambiar (Banco Bs.):* ${Formatters.bs(summary.bankAvailableBs)} (= ${Formatters.usdt(summary.bankAvailableUsdt)})")
        appendLine("Saldo en Divisas / Binance: ${Formatters.usd(summary.divisasAvailableUsdt)} USDT")
        appendLine("*TOTAL REAL EN CAJA (USDT):* ${Formatters.usd(summary.totalRealCashUsdt)} USDT")
        if (actualUsd != null && actualBs != null) {
            val diffUsd = actualUsd - summary.expectedCashUsd
            val diffBs = actualBs - summary.expectedCashBs
            appendLine()
            appendLine("Efectivo contado: ${Formatters.usd(actualUsd)} / ${Formatters.bs(actualBs)}")
            appendLine("Diferencia efectivo: ${Formatters.usd(diffUsd)} / ${Formatters.bs(diffBs)}")
        }
    }

    fun normalizeVenezuelaPhone(rawPhone: String): String {
        var digits = rawPhone.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        if (digits.startsWith("00")) {
            digits = digits.drop(2)
        }
        return when {
            digits.startsWith("5804") && digits.length >= 12 -> "58" + digits.drop(3)
            digits.startsWith("58") -> digits
            digits.startsWith("04") -> "58" + digits.drop(1)
            digits.startsWith("4") -> "58$digits"
            digits.startsWith("02") -> "58" + digits.drop(1)
            else -> digits
        }
    }

    fun openWhatsApp(context: Context, phone: String, message: String) {
        val cleanedPhone = normalizeVenezuelaPhone(phone)
        val encoded = URLEncoder.encode(message, "UTF-8").replace("+", "%20")
        val url = if (cleanedPhone.isNotEmpty()) {
            "https://wa.me/$cleanedPhone?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
        val uri = Uri.parse(url)
        val packages = listOf("com.whatsapp.w4b", "com.whatsapp")
        for (pkg in packages) {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                return
            }
        }
        val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }

    fun shareInvoiceImageToWhatsApp(
        context: Context,
        invoice: InvoiceWithItems,
        settings: StoreSettings
    ) {
        val bitmap = renderInvoiceBitmap(invoice, settings, isThermal = false)
        val fileName = "nota_${invoice.invoice.invoiceNumber.replace("#", "").replace("/", "-")}.png"
        val file = saveBitmapToExports(context, bitmap, fileName)
        val message = buildInvoiceWhatsAppText(invoice, settings)
        shareImageFileToWhatsApp(
            context = context,
            file = file,
            phone = invoice.invoice.customerPhone,
            message = message,
            chooserTitle = "Enviar comprobante ${invoice.invoice.invoiceNumber}"
        )
    }

    fun shareFiadoImageToWhatsApp(
        context: Context,
        fiado: FiadoWithPayments,
        settings: StoreSettings
    ) {
        val bitmap = renderFiadoStatementBitmap(fiado, settings)
        val safeName = fiado.account.customerName
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "cliente" }
        val fileName = "estado_fiado_${safeName}_${fiado.account.id}.png"
        val file = saveBitmapToExports(context, bitmap, fileName)
        val message = buildFiadoCollectionWhatsAppText(fiado, settings)
        shareImageFileToWhatsApp(
            context = context,
            file = file,
            phone = fiado.account.customerPhone,
            message = message,
            chooserTitle = "Enviar estado de cuenta a ${fiado.account.customerName}"
        )
    }

    private fun saveBitmapToExports(context: Context, bitmap: Bitmap, fileName: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    private fun shareImageFileToWhatsApp(
        context: Context,
        file: File,
        phone: String,
        message: String,
        chooserTitle: String
    ) {
        val cleanedPhone = normalizeVenezuelaPhone(phone)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

        val candidates = listOf("com.whatsapp.w4b", "com.whatsapp")
        for (pkg in candidates) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                setPackage(pkg)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, message)
                if (cleanedPhone.isNotEmpty()) {
                    putExtra("jid", "$cleanedPhone@s.whatsapp.net")
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                return
            }
        }

        val fallbackShare = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(fallbackShare, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (runCatching { context.startActivity(chooser) }.isFailure) {
            openWhatsApp(context, phone, message)
        }
    }

    fun printInvoiceHtml(
        context: Context,
        invoice: InvoiceWithItems,
        settings: StoreSettings,
        isThermal: Boolean
    ) {
        val html = buildInvoiceHtml(invoice, settings, isThermal)
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val jobName = "${cleanStoreName(settings.storeName)}_${invoice.invoice.invoiceNumber}"
                val adapter = webView.createPrintDocumentAdapter(jobName)
                val attrs = if (isThermal) {
                    PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize("THERMAL_80", "Ticket 80mm", 3150, 11800))
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build()
                } else {
                    PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.NA_LETTER)
                        .build()
                }
                printManager.print(jobName, adapter, attrs)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    fun exportInvoiceAsPngAndShare(
        context: Context,
        invoice: InvoiceWithItems,
        settings: StoreSettings,
        isThermal: Boolean
    ) {
        val bitmap = renderInvoiceBitmap(invoice, settings, isThermal)
        val fileName = "factura_${invoice.invoice.invoiceNumber.replace("#", "")}.png"
        val file = saveBitmapToExports(context, bitmap, fileName)
        shareFile(context, file, "image/png", "Factura ${invoice.invoice.invoiceNumber}")
    }

    fun exportInvoiceAsPdfAndShare(
        context: Context,
        invoice: InvoiceWithItems,
        settings: StoreSettings,
        isThermal: Boolean
    ) {
        val bitmap = renderInvoiceBitmap(invoice, settings, isThermal)
        val pdfDoc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
        val page = pdfDoc.startPage(pageInfo)
        page.canvas.drawBitmap(bitmap, 0f, 0f, null)
        pdfDoc.finishPage(page)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "factura_${invoice.invoice.invoiceNumber.replace("#", "")}.pdf"
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            pdfDoc.writeTo(out)
        }
        pdfDoc.close()
        shareFile(context, file, "application/pdf", "Factura PDF ${invoice.invoice.invoiceNumber}")
    }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun staticLayout(
        text: CharSequence,
        paint: TextPaint,
        widthPx: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(10))
            .setAlignment(alignment)
            .setIncludePad(false)
            .setLineSpacing(2f, 1.18f)
            .build()
    }

    private fun drawWordmark(canvas: Canvas, centerX: Float, baselineY: Float, textSize: Float, storeName: String) {
        val cleanName = cleanStoreName(storeName)
        if (cleanName.equals("AlionShop", ignoreCase = true)) {
            val wordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.textSize = textSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = -0.02f
                textAlign = Paint.Align.LEFT
            }
            val wAl = wordPaint.measureText("Al")
            val wIonS = wordPaint.measureText("ionS")
            val wHop = wordPaint.measureText("hop")
            val startX = centerX - (wAl + wIonS + wHop) / 2f
            wordPaint.color = COLOR_GRAPHITE
            canvas.drawText("Al", startX, baselineY, wordPaint)
            wordPaint.color = COLOR_BRONZE
            canvas.drawText("ionS", startX + wAl, baselineY, wordPaint)
            wordPaint.color = COLOR_GRAPHITE
            canvas.drawText("hop", startX + wAl + wIonS, baselineY, wordPaint)
        } else {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_GRAPHITE
                this.textSize = textSize * 0.85f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(cleanName, centerX, baselineY, titlePaint)
        }
    }

    private fun drawStatusPill(
        canvas: Canvas,
        centerX: Float,
        topY: Float,
        label: String,
        textColor: Int,
        bgColor: Int,
        borderColor: Int
    ): Float {
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
            textAlign = Paint.Align.CENTER
        }
        val textW = pillPaint.measureText(label)
        val padH = 26f
        val pillH = 44f
        val rect = RectF(centerX - textW / 2f - padH, topY, centerX + textW / 2f + padH, topY + pillH)
        canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
        canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
        })
        val fm = pillPaint.fontMetrics
        val textY = topY + (pillH - (fm.bottom - fm.top)) / 2f - fm.top
        canvas.drawText(label, centerX, textY, pillPaint)
        return topY + pillH
    }

    private fun renderInvoiceBitmap(
        invoice: InvoiceWithItems,
        settings: StoreSettings,
        isThermal: Boolean
    ): Bitmap {
        val inv = invoice.invoice
        val hasFiado = isFiadoInvoice(invoice)
        val pendingUsd = fiadoPendingAmountUsd(invoice)
        val showPending = hasFiado && pendingUsd > 0.009
        val rp = InvoiceReceiptHelper.compute(invoice, settings.bcvRate, settings.binanceRate)
        val storeName = cleanStoreName(settings.storeName)

        val width = if (isThermal) 640 else 860
        val outerPad = if (isThermal) 20f else 32f
        val cardLeft = outerPad
        val cardRight = width - outerPad
        val innerPad = if (isThermal) 28f else 42f
        val contentLeft = cardLeft + innerPad
        val contentRight = cardRight - innerPad
        val contentWidth = (contentRight - contentLeft).toInt()

        val metaTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_STONE
            textSize = 20f
        }
        val itemNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRAPHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val itemSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_STONE
            textSize = 19f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (showPending) COLOR_TERRACOTTA else COLOR_STONE
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, if (showPending) Typeface.BOLD else Typeface.NORMAL)
        }
        val footerMessage = if (showPending) {
            settings.fiadoHookMessage.ifBlank { StoreSettings.DEFAULT_FIADO_HOOK_MESSAGE }
        } else {
            settings.thankYouMessage.ifBlank { "¡Gracias por tu compra en $storeName!" }
        }
        val footerBoxPad = if (showPending) 22 else 8
        val footerLayout = staticLayout(footerMessage, footerPaint, contentWidth - footerBoxPad * 2, Layout.Alignment.ALIGN_CENTER)

        val promoFooterText = if (settings.freeDeliveryEnabled && settings.freeDeliveryMinUsd > 0.0) {
            "Delivery gratis en compras desde $${settings.formatFreeDeliveryMin()}"
        } else null
        val promoFooterPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_STONE
            textSize = 18f
        }
        val promoFooterLayout = promoFooterText?.let {
            staticLayout(it, promoFooterPaint, contentWidth - 16, Layout.Alignment.ALIGN_CENTER)
        }

        val displayEmail = settings.email.trim().ifBlank { StoreSettings.DEFAULT_EMAIL }
        val itemLayouts = rp.productItems.map { item ->
            val colorTxt = item.colorName?.takeIf { it.isNotBlank() && it != "Servicio" }?.let { " [$it]" } ?: ""
            val qtyLabel = Formatters.invoiceItemQtyLabel(item.productName, item.quantity)
            val lineTotalUsd = InvoiceReceiptHelper.round2((item.unitPriceUsd * item.quantity - item.itemDiscountUsd).coerceAtLeast(0.0))
            val nameLayout = staticLayout("$qtyLabel ${item.productName}$colorTxt", itemNamePaint, contentWidth - 170)
            val detail = if (rp.isBsOnlyPayment) {
                val unitBs = rp.itemUnitBs(Formatters.invoiceItemUnitPriceUsd(item.productName, item.unitPriceUsd))
                val setSuffix = if (Formatters.isIndividualSetPiece(item.productName)) " (${Formatters.qty(item.quantity)} set)" else ""
                "${Formatters.bs(unitBs)} c/u$setSuffix"
            } else {
                Formatters.invoiceItemPriceDetail(item.productName, item.unitPriceUsd, item.quantity)
            }
            val subLayout = staticLayout(detail, itemSubPaint, contentWidth - 170)
            val subtotalStr = if (rp.isBsOnlyPayment) {
                Formatters.bs(rp.itemLineBs(lineTotalUsd))
            } else {
                Formatters.usd(lineTotalUsd)
            }
            Triple(nameLayout, subLayout, subtotalStr)
        }

        val infoLineText = buildString {
            if (settings.rif.isNotBlank()) append("RIF: ${settings.rif}")
            if (settings.phone.isNotBlank()) {
                if (isNotEmpty()) append("  ·  ")
                append(settings.phone)
            }
            if (displayEmail.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append(displayEmail)
            }
            if (settings.address.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append(settings.address)
            }
        }
        val infoLayout = staticLayout(infoLineText, metaTextPaint, contentWidth, Layout.Alignment.ALIGN_CENTER)

        // Two-pass height calculation
        var calcH = outerPad + 16f + 68f + 16f + infoLayout.height + 20f + 44f + 22f
        calcH += 24f + 64f + (if (inv.customerCedula.isNotBlank()) 28f else 0f) + 26f
        calcH += 30f
        itemLayouts.forEach { (nl, sl, _) ->
            calcH += nl.height + sl.height + 26f
        }
        calcH += 22f
        if (inv.wholesaleSavingsUsd > 0.009) calcH += 30f
        if (!rp.isBsOnlyPayment && inv.discountUsd > 0.009) calcH += 30f
        calcH += 30f // Subtotal
        if (rp.hasDeliveryLine) calcH += 30f // Delivery
        if (rp.hasDivisaDiscount) calcH += 60f
        calcH += 44f + 38f + 24f // totals
        calcH += 26f + (invoice.payments.size.coerceAtLeast(1) * 34f) + 18f
        if (showPending) {
            calcH += 110f + 20f
        }
        if (inv.refundedUsd > 0.009) {
            calcH += 38f
        }
        calcH += 28f + footerLayout.height + (if (showPending) 44f else 22f) + (promoFooterLayout?.let { it.height + 16f } ?: 0f) + 24f + outerPad

        val height = calcH.toInt().coerceAtLeast(720)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Outer background (#F5F2EB)
        canvas.drawColor(if (isThermal) 0xFFFFFFFF.toInt() else COLOR_IVORY)

        // Card container
        val cardRect = RectF(cardLeft, outerPad, cardRight, height - outerPad)
        val cardBg = if (isThermal) 0xFFFFFFFF.toInt() else COLOR_CARD
        canvas.drawRoundRect(cardRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg })
        canvas.drawRoundRect(cardRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2f
        })

        // Top bronze accent bar
        canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(cardRect, 24f, 24f, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawRect(cardLeft, outerPad, cardRight, outerPad + 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BRONZE })
        canvas.restore()

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_STONE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRAPHITE
            textSize = 22f
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRAPHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRAPHITE
            textSize = 22f
            textAlign = Paint.Align.RIGHT
        }
        val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRAPHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val accentDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BRONZE
            strokeWidth = 2.5f
        }
        val softDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            strokeWidth = 1.5f
        }

        var y = outerPad + 72f
        drawWordmark(canvas, width / 2f, y, if (isThermal) 46f else 56f, storeName)
        y += 22f

        canvas.save()
        canvas.translate(contentLeft, y)
        infoLayout.draw(canvas)
        canvas.restore()
        y += infoLayout.height + 18f

        // Status pill badge (SALDO PENDIENTE vs PAGADO)
        y = if (showPending) {
            drawStatusPill(canvas, width / 2f, y, "SALDO PENDIENTE", COLOR_TERRACOTTA, COLOR_TERRACOTTA_TINT, COLOR_TERRACOTTA)
        } else {
            drawStatusPill(canvas, width / 2f, y, "PAGADO", COLOR_SAGE, COLOR_SAGE_TINT, COLOR_SAGE)
        }
        y += 22f
        canvas.drawLine(contentLeft, y, contentRight, y, accentDivider)
        y += 32f

        // Receipt meta
        canvas.drawText("COMPROBANTE ${inv.invoiceNumber}", contentLeft, y, bodyBoldPaint)
        canvas.drawText(Formatters.dateTime(inv.timestamp), contentRight, y, Paint(metaTextPaint).apply { textAlign = Paint.Align.RIGHT })
        y += 32f
        canvas.drawText("Cliente: ${inv.customerName}", contentLeft, y, bodyPaint)
        if (!rp.isBsOnlyPayment) {
            canvas.drawText("Tasa BCV: ${Formatters.rate(rp.bcvRate)}", contentRight, y, Paint(metaTextPaint).apply {
                color = COLOR_BRONZE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            })
        }
        if (inv.customerCedula.isNotBlank()) {
            y += 26f
            canvas.drawText("C.I.: ${inv.customerCedula}", contentLeft, y, metaTextPaint)
        }
        y += 22f
        canvas.drawLine(contentLeft, y, contentRight, y, softDivider)
        y += 24f

        // Products header
        canvas.drawText("PRODUCTOS", contentLeft, y, labelPaint)
        canvas.drawText("SUBTOTAL", contentRight, y, Paint(labelPaint).apply { textAlign = Paint.Align.RIGHT })
        y += 18f

        // Line items
        itemLayouts.forEach { (nameLayout, subLayout, lineTotalStr) ->
            canvas.save()
            canvas.translate(contentLeft, y)
            nameLayout.draw(canvas)
            canvas.restore()
            canvas.drawText(lineTotalStr, contentRight, y + 22f, rightBoldPaint.apply { textSize = 23f })
            y += nameLayout.height + 4f
            canvas.save()
            canvas.translate(contentLeft, y)
            subLayout.draw(canvas)
            canvas.restore()
            y += subLayout.height + 20f
        }

        canvas.drawLine(contentLeft, y, contentRight, y, accentDivider)
        y += 34f

        if (inv.wholesaleSavingsUsd > 0.009) {
            val savedStr = if (rp.isBsOnlyPayment) {
                Formatters.bs(InvoiceReceiptHelper.round2(inv.wholesaleSavingsUsd * rp.binanceRate))
            } else {
                Formatters.usd(InvoiceReceiptHelper.round2(inv.wholesaleSavingsUsd))
            }
            canvas.drawText("Ahorro al mayor:", contentLeft, y, metaTextPaint)
            canvas.drawText("-$savedStr", contentRight, y, Paint(rightPaint).apply { color = COLOR_SAGE })
            y += 28f
        }
        if (!rp.isBsOnlyPayment && inv.discountUsd > 0.009) {
            canvas.drawText("Descuento:", contentLeft, y, metaTextPaint)
            canvas.drawText("-${Formatters.usd(InvoiceReceiptHelper.round2(inv.discountUsd))}", contentRight, y, Paint(rightPaint).apply { color = COLOR_TERRACOTTA })
            y += 28f
        }

        val subtotalStr = if (rp.isBsOnlyPayment) Formatters.bs(rp.productsSubtotalBs) else Formatters.usd(rp.productsSubtotalUsd)
        canvas.drawText("Subtotal:", contentLeft, y, metaTextPaint)
        canvas.drawText(subtotalStr, contentRight, y, rightPaint)
        y += 28f

        if (rp.hasDeliveryLine) {
            val deliveryStr = if (rp.isBsOnlyPayment) Formatters.bs(rp.deliveryCostBs) else Formatters.usd(rp.deliveryCostUsd)
            val dColor = if (rp.isFreeDelivery) COLOR_SAGE else COLOR_STONE
            canvas.drawText("${rp.deliveryLabel}:", contentLeft, y, Paint(metaTextPaint).apply { color = dColor })
            canvas.drawText(deliveryStr, contentRight, y, Paint(rightPaint).apply {
                color = if (rp.isFreeDelivery) COLOR_SAGE else COLOR_GRAPHITE
                typeface = Typeface.create(Typeface.DEFAULT, if (rp.isFreeDelivery) Typeface.BOLD else Typeface.NORMAL)
            })
            y += 28f
        }

        if (rp.isBsOnlyPayment) {
            canvas.drawText("TOTAL BS", contentLeft, y, Paint(bodyBoldPaint).apply { textSize = 26f })
            canvas.drawText(Formatters.bs(rp.totalBsForBsPayment), contentRight, y, Paint(rightBoldPaint).apply { textSize = 32f })
            y += 32f
            canvas.drawText("Total en dólares", contentLeft, y, metaTextPaint)
            canvas.drawText(Formatters.usd(rp.totalUsdAtBcvForBsPayment), contentRight, y, Paint(rightPaint).apply { color = COLOR_STONE })
            y += 24f
        } else {
            if (rp.hasDivisaDiscount) {
                canvas.drawText("Precio de referencia:", contentLeft, y, metaTextPaint)
                canvas.drawText(Formatters.usd(rp.referenceUsd), contentRight, y, Paint(rightPaint).apply { color = COLOR_STONE })
                y += 28f
                canvas.drawText("Descuento por pago en divisa:", contentLeft, y, Paint(metaTextPaint).apply { color = COLOR_SAGE })
                canvas.drawText("-${Formatters.usd(rp.divisaDiscountUsd)}", contentRight, y, Paint(rightPaint).apply {
                    color = COLOR_SAGE
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                })
                y += 28f
            }

            // Totals
            canvas.drawText("TOTAL USD", contentLeft, y, Paint(bodyBoldPaint).apply { textSize = 26f })
            canvas.drawText(Formatters.usd(rp.finalTotalUsd), contentRight, y, Paint(rightBoldPaint).apply { textSize = 32f })
            y += 36f
            canvas.drawText("TOTAL BS. (BCV)", contentLeft, y, Paint(metaTextPaint).apply { textSize = 21f })
            canvas.drawText(Formatters.bs(rp.totalBsAtBcv), contentRight, y, Paint(rightBoldPaint).apply {
                textSize = 26f
                color = COLOR_BRONZE
            })
            y += 24f
        }

        if (inv.refundedUsd > 0.009) {
            val refStr = if (rp.isBsOnlyPayment) {
                Formatters.bs(InvoiceReceiptHelper.round2(inv.refundedUsd * rp.binanceRate))
            } else {
                Formatters.usd(InvoiceReceiptHelper.round2(inv.refundedUsd))
            }
            y += 6f
            canvas.drawText("Reembolsado:", contentLeft, y + 18f, Paint(metaTextPaint).apply { color = COLOR_TERRACOTTA })
            canvas.drawText("-$refStr", contentRight, y + 18f, Paint(rightBoldPaint).apply {
                color = COLOR_TERRACOTTA
                textSize = 22f
            })
            y += 32f
        }

        canvas.drawLine(contentLeft, y, contentRight, y, softDivider)
        y += 26f

        // Payment breakdown
        canvas.drawText("MÉTODO DE PAGO", contentLeft, y, labelPaint)
        y += 28f
        if (invoice.payments.isNotEmpty()) {
            invoice.payments.forEach { p ->
                val amtRounded = InvoiceReceiptHelper.round2(p.amountOriginal)
                val orig = if (p.method.isUsd) Formatters.usd(amtRounded) else Formatters.bs(amtRounded)
                val ref = if (p.reference.isNotBlank()) " (Ref ${p.reference})" else ""
                canvas.drawText("• ${p.method.label}$ref", contentLeft, y, bodyPaint)
                canvas.drawText(orig, contentRight, y, rightPaint)
                y += 32f
            }
        } else {
            canvas.drawText(if (showPending) "• Fiado (Crédito)" else "• Pago directo", contentLeft, y, bodyPaint)
            y += 32f
        }

        // Highlighted pending balance card for Fiado
        if (showPending) {
            y += 6f
            val boxTop = y
            val boxBottom = y + 98f
            val boxRect = RectF(contentLeft, boxTop, contentRight, boxBottom)
            canvas.drawRoundRect(boxRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TERRACOTTA_TINT })
            canvas.drawRoundRect(boxRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_TERRACOTTA
                style = Paint.Style.STROKE
                strokeWidth = 2f
            })
            canvas.drawText(
                "SALDO PENDIENTE POR PAGAR",
                width / 2f,
                boxTop + 30f,
                Paint(labelPaint).apply {
                    color = COLOR_TERRACOTTA
                    textAlign = Paint.Align.CENTER
                }
            )
            canvas.drawText(
                "${Formatters.usd(pendingUsd)}  ·  ${Formatters.bs(pendingUsd * rp.bcvRate)}",
                width / 2f,
                boxTop + 72f,
                Paint(bodyBoldPaint).apply {
                    color = COLOR_TERRACOTTA
                    textSize = 29f
                    textAlign = Paint.Align.CENTER
                }
            )
            y = boxBottom + 18f
        }

        y += 8f
        canvas.drawLine(contentLeft, y, contentRight, y, accentDivider)
        y += 22f

        if (showPending) {
            val hookTop = y
            val hookBottom = y + footerLayout.height + 36f
            val hookRect = RectF(contentLeft, hookTop, contentRight, hookBottom)
            canvas.drawRoundRect(hookRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BRONZE_TINT })
            canvas.save()
            canvas.translate(contentLeft + footerBoxPad, hookTop + 18f)
            footerLayout.draw(canvas)
            canvas.restore()
            y = hookBottom + 10f
        } else {
            canvas.save()
            canvas.translate(contentLeft + footerBoxPad, y + 6f)
            footerLayout.draw(canvas)
            canvas.restore()
            y += footerLayout.height + 14f
        }
        promoFooterLayout?.let { promoLayout ->
            canvas.save()
            canvas.translate(contentLeft + 8f, y)
            promoLayout.draw(canvas)
            canvas.restore()
        }

        return bitmap
    }

    private fun renderFiadoStatementBitmap(
        fiado: FiadoWithPayments,
        settings: StoreSettings
    ): Bitmap {
        val acc = fiado.account
        val storeName = cleanStoreName(settings.storeName)
        val rate = settings.rateFor(settings.defaultRateType)
        val sortedCharges = fiado.charges.sortedBy { it.timestamp }
        val chargeItems = sortedCharges.flatMap { ch ->
            val dateLbl = Formatters.dateOnly(ch.timestamp)
            FiadoChargeItem.listFromJson(ch.itemsJson).map { item -> item to dateLbl }
        }

        val width = 860
        val outerPad = 32f
        val cardLeft = outerPad
        val cardRight = width - outerPad
        val innerPad = 42f
        val contentLeft = cardLeft + innerPad
        val contentRight = cardRight - innerPad
        val contentWidth = (contentRight - contentLeft).toInt()

        val metaTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_STONE
            textSize = 20f
        }
        val itemNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRAPHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val hookPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRAPHITE
            textSize = 21f
        }
        val hookMessage = settings.fiadoHookMessage.ifBlank { StoreSettings.DEFAULT_FIADO_HOOK_MESSAGE }
        val hookLayout = staticLayout(hookMessage, hookPaint, contentWidth - 44, Layout.Alignment.ALIGN_CENTER)

        val itemLayouts = chargeItems.map { (item, dateLbl) ->
            val colorTxt = item.colorName?.takeIf { it.isNotBlank() && it != "Servicio" }?.let { " [$it]" } ?: ""
            val qtyLabel = Formatters.invoiceItemQtyLabel(item.productName, item.quantity)
            val nl = staticLayout("$qtyLabel ${item.productName}$colorTxt", itemNamePaint, contentWidth - 150)
            val sl = staticLayout("Fecha: $dateLbl · ${Formatters.usd(item.unitPriceUsd)} c/u", metaTextPaint, contentWidth - 150)
            Triple(nl, sl, Formatters.usd(item.lineTotalUsd))
        }

        var calcH = outerPad + 72f + 34f + 44f + 24f + 112f + 28f
        if (itemLayouts.isNotEmpty()) {
            calcH += 36f
            itemLayouts.forEach { (nl, sl, _) -> calcH += nl.height + sl.height + 20f }
            calcH += 18f
        }
        calcH += 110f // summary rows (initial, abonos, refunds)
        calcH += 126f // big saldo pendiente card
        calcH += 40f + hookLayout.height + 56f + outerPad

        val height = calcH.toInt().coerceAtLeast(700)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(COLOR_IVORY)

        val cardRect = RectF(cardLeft, outerPad, cardRight, height - outerPad)
        canvas.drawRoundRect(cardRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD })
        canvas.drawRoundRect(cardRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2f
        })

        canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(cardRect, 24f, 24f, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawRect(cardLeft, outerPad, cardRight, outerPad + 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BRONZE })
        canvas.restore()

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_STONE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRAPHITE
            textSize = 22f
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRAPHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRAPHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val accentDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BRONZE
            strokeWidth = 2.5f
        }
        val softDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            strokeWidth = 1.5f
        }

        var y = outerPad + 74f
        drawWordmark(canvas, width / 2f, y, 56f, storeName)
        y += 28f
        canvas.drawText(
            "ESTADO DE CUENTA · FIADO (CRÉDITO)",
            width / 2f,
            y,
            Paint(labelPaint).apply { textAlign = Paint.Align.CENTER; color = COLOR_BRONZE }
        )
        y += 20f
        y = drawStatusPill(canvas, width / 2f, y, "SALDO PENDIENTE", COLOR_TERRACOTTA, COLOR_TERRACOTTA_TINT, COLOR_TERRACOTTA)
        y += 22f
        canvas.drawLine(contentLeft, y, contentRight, y, accentDivider)
        y += 32f

        canvas.drawText("Cliente: ${acc.customerName}", contentLeft, y, bodyBoldPaint)
        canvas.drawText("${fiado.daysOld} días", contentRight, y, Paint(metaTextPaint).apply { textAlign = Paint.Align.RIGHT })
        y += 28f
        canvas.drawText("Comprobante(s): ${acc.invoiceNumber}", contentLeft, y, metaTextPaint)
        canvas.drawText("Tasa ${settings.defaultRateType.label}: ${Formatters.rate(rate)}", contentRight, y, Paint(metaTextPaint).apply {
            textAlign = Paint.Align.RIGHT
            color = COLOR_BRONZE
        })
        if (acc.customerCedula.isNotBlank()) {
            y += 26f
            canvas.drawText("C.I.: ${acc.customerCedula}", contentLeft, y, metaTextPaint)
        }
        y += 22f
        canvas.drawLine(contentLeft, y, contentRight, y, softDivider)
        y += 26f

        if (itemLayouts.isNotEmpty()) {
            canvas.drawText("PRODUCTOS EN CUENTA", contentLeft, y, labelPaint)
            canvas.drawText("SUBTOTAL", contentRight, y, Paint(labelPaint).apply { textAlign = Paint.Align.RIGHT })
            y += 18f
            itemLayouts.forEach { (nl, sl, totalStr) ->
                canvas.save()
                canvas.translate(contentLeft, y)
                nl.draw(canvas)
                canvas.restore()
                canvas.drawText(totalStr, contentRight, y + 22f, rightBoldPaint)
                y += nl.height + 4f
                canvas.save()
                canvas.translate(contentLeft, y)
                sl.draw(canvas)
                canvas.restore()
                y += sl.height + 16f
            }
            canvas.drawLine(contentLeft, y, contentRight, y, softDivider)
            y += 28f
        }

        canvas.drawText("Total inicial fiado:", contentLeft, y, bodyPaint)
        canvas.drawText(Formatters.usd(acc.initialDebtUsd), contentRight, y, rightBoldPaint)
        y += 30f
        if (fiado.totalAbonosUsd > 0.009) {
            canvas.drawText("Abonos realizados:", contentLeft, y, bodyPaint)
            canvas.drawText("-${Formatters.usd(fiado.totalAbonosUsd)}", contentRight, y, Paint(rightBoldPaint).apply { color = COLOR_SAGE })
            y += 30f
        }
        if (fiado.totalRefundsUsd > 0.009) {
            canvas.drawText("Reembolsos aplicados:", contentLeft, y, bodyPaint)
            canvas.drawText("-${Formatters.usd(fiado.totalRefundsUsd)}", contentRight, y, Paint(rightBoldPaint).apply { color = COLOR_TERRACOTTA })
            y += 30f
        }

        y += 10f
        val boxTop = y
        val boxBottom = y + 108f
        val boxRect = RectF(contentLeft, boxTop, contentRight, boxBottom)
        canvas.drawRoundRect(boxRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TERRACOTTA_TINT })
        canvas.drawRoundRect(boxRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TERRACOTTA
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        })
        canvas.drawText(
            "SALDO PENDIENTE TOTAL",
            width / 2f,
            boxTop + 32f,
            Paint(labelPaint).apply { color = COLOR_TERRACOTTA; textAlign = Paint.Align.CENTER }
        )
        canvas.drawText(
            Formatters.usd(acc.balanceUsd),
            width / 2f,
            boxTop + 68f,
            Paint(bodyBoldPaint).apply { color = COLOR_TERRACOTTA; textSize = 34f; textAlign = Paint.Align.CENTER }
        )
        canvas.drawText(
            Formatters.bs(acc.balanceUsd * rate),
            width / 2f,
            boxTop + 96f,
            Paint(metaTextPaint).apply { color = COLOR_GRAPHITE; textAlign = Paint.Align.CENTER; textSize = 21f }
        )
        y = boxBottom + 24f

        val hookTop = y
        val hookBottom = y + hookLayout.height + 36f
        val hookRect = RectF(contentLeft, hookTop, contentRight, hookBottom)
        canvas.drawRoundRect(hookRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BRONZE_TINT })
        canvas.save()
        canvas.translate(contentLeft + 22f, hookTop + 18f)
        hookLayout.draw(canvas)
        canvas.restore()

        return bitmap
    }

    private fun buildInvoiceHtml(
        invoice: InvoiceWithItems,
        settings: StoreSettings,
        isThermal: Boolean
    ): String {
        val inv = invoice.invoice
        val storeName = cleanStoreName(settings.storeName)
        val hasFiado = isFiadoInvoice(invoice)
        val pendingUsd = fiadoPendingAmountUsd(invoice)
        val showPending = hasFiado && pendingUsd > 0.009
        val rp = InvoiceReceiptHelper.compute(invoice, settings.bcvRate, settings.binanceRate)

        val displayEmail = settings.email.trim().ifBlank { StoreSettings.DEFAULT_EMAIL }
        val pageWidth = if (isThermal) "78mm" else "190mm"
        val bg = if (isThermal) "#FFFFFF" else "#F5F2EB"
        val rowsHtml = rp.productItems.joinToString("") { item ->
            val c = item.colorName?.takeIf { it.isNotBlank() && it != "Servicio" }?.let { " <small>[$it]</small>" } ?: ""
            val lineTotalUsd = InvoiceReceiptHelper.round2((item.unitPriceUsd * item.quantity - item.itemDiscountUsd).coerceAtLeast(0.0))
            val qtyLabel = Formatters.invoiceItemQtyLabel(item.productName, item.quantity)
            val detail = if (rp.isBsOnlyPayment) {
                val unitBs = rp.itemUnitBs(Formatters.invoiceItemUnitPriceUsd(item.productName, item.unitPriceUsd))
                val setSuffix = if (Formatters.isIndividualSetPiece(item.productName)) " (${Formatters.qty(item.quantity)} set)" else ""
                "${Formatters.bs(unitBs)} c/u$setSuffix"
            } else {
                Formatters.invoiceItemPriceDetail(item.productName, item.unitPriceUsd, item.quantity)
            }
            val rightSubtotal = if (rp.isBsOnlyPayment) {
                Formatters.bs(rp.itemLineBs(lineTotalUsd))
            } else {
                Formatters.usd(lineTotalUsd)
            }
            """
            <div style="margin-bottom:10px;">
              <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
                <span style="font-size:12px;color:#18181B;">$qtyLabel ${escapeHtml(item.productName)}$c</span>
                <span style="font-size:12px;font-weight:bold;color:#18181B;white-space:nowrap;">$rightSubtotal</span>
              </div>
              <div style="font-size:10px;color:#6B6B70;margin-top:2px;">$detail</div>
            </div>
            """.trimIndent()
        }
        val payHtml = invoice.payments.joinToString("") { p ->
            val amtRounded = InvoiceReceiptHelper.round2(p.amountOriginal)
            val orig = if (p.method.isUsd) Formatters.usd(amtRounded) else Formatters.bs(amtRounded)
            val ref = if (p.reference.isNotBlank()) " (${escapeHtml(p.reference)})" else ""
            "<tr><td>${escapeHtml(p.method.label)}$ref</td><td style='text-align:right;white-space:nowrap;'>$orig</td></tr>"
        }
        val statusBadgeHtml = if (showPending) {
            "<div style='text-align:center;margin:6px 0;'><span style='background:#F5E6E1;color:#9E5A47;border:1px solid #9E5A47;padding:3px 12px;border-radius:999px;font-size:10px;font-weight:bold;letter-spacing:1px;'>SALDO PENDIENTE</span></div>"
        } else {
            "<div style='text-align:center;margin:6px 0;'><span style='background:#E4EFE8;color:#3B6E52;border:1px solid #3B6E52;padding:3px 12px;border-radius:999px;font-size:10px;font-weight:bold;letter-spacing:1px;'>PAGADO</span></div>"
        }
        val fiadoHtml = if (showPending) {
            "<p style='color:#9E5A47;background:#F5E6E1;padding:8px;border-radius:8px;text-align:center;font-weight:bold;margin:8px 0;'>SALDO PENDIENTE: ${Formatters.usd(InvoiceReceiptHelper.round2(pendingUsd))} (${Formatters.bs(InvoiceReceiptHelper.round2(pendingUsd * rp.bcvRate))})</p>"
        } else ""
        val totalsHtml = if (rp.isBsOnlyPayment) {
            buildString {
                append("<tr><td style='color:#6B6B70'>Subtotal</td><td style='text-align:right;white-space:nowrap;'>${Formatters.bs(rp.productsSubtotalBs)}</td></tr>")
                if (rp.hasDeliveryLine) {
                    val dStyle = if (rp.isFreeDelivery) "color:#3B6E52;font-weight:bold;" else "color:#6B6B70;"
                    append("<tr><td style='$dStyle'>${escapeHtml(rp.deliveryLabel)}</td><td style='text-align:right;white-space:nowrap;$dStyle'>${Formatters.bs(rp.deliveryCostBs)}</td></tr>")
                }
                append("<tr class='total'><td>TOTAL BS</td><td style='text-align:right;white-space:nowrap;'>${Formatters.bs(rp.totalBsForBsPayment)}</td></tr>")
                append("<tr><td style='color:#6B6B70'>Total en dólares</td><td style='text-align:right;color:#6B6B70;white-space:nowrap;'>${Formatters.usd(rp.totalUsdAtBcvForBsPayment)}</td></tr>")
            }
        } else {
            buildString {
                if (inv.discountUsd > 0.009) {
                    append("<tr><td>Descuento</td><td style='text-align:right;white-space:nowrap;'>-${Formatters.usd(InvoiceReceiptHelper.round2(inv.discountUsd))}</td></tr>")
                }
                append("<tr><td style='color:#6B6B70'>Subtotal</td><td style='text-align:right;white-space:nowrap;'>${Formatters.usd(rp.productsSubtotalUsd)}</td></tr>")
                if (rp.hasDeliveryLine) {
                    val dStyle = if (rp.isFreeDelivery) "color:#3B6E52;font-weight:bold;" else "color:#6B6B70;"
                    append("<tr><td style='$dStyle'>${escapeHtml(rp.deliveryLabel)}</td><td style='text-align:right;white-space:nowrap;$dStyle'>${Formatters.usd(rp.deliveryCostUsd)}</td></tr>")
                }
                if (rp.hasDivisaDiscount) {
                    append("<tr><td style='color:#6B6B70'>Precio de referencia</td><td style='text-align:right;color:#6B6B70;white-space:nowrap;'>${Formatters.usd(rp.referenceUsd)}</td></tr>")
                    append("<tr><td style='color:#3B6E52'>Descuento por pago en divisa</td><td style='text-align:right;color:#3B6E52;font-weight:bold;white-space:nowrap;'>-${Formatters.usd(rp.divisaDiscountUsd)}</td></tr>")
                }
                append("<tr class='total'><td>TOTAL USD</td><td style='text-align:right;white-space:nowrap;'>${Formatters.usd(rp.finalTotalUsd)}</td></tr>")
                append("<tr class='bs'><td>TOTAL Bs. (BCV)</td><td style='text-align:right;white-space:nowrap;'>${Formatters.bs(rp.totalBsAtBcv)}</td></tr>")
            }
        }
        val rateCellHtml = if (rp.isBsOnlyPayment) {
            ""
        } else {
            "<td style=\"text-align:right;vertical-align:top;white-space:nowrap;\">Tasa BCV: ${Formatters.rate(rp.bcvRate)}</td>"
        }
        val footerText = if (showPending) {
            settings.fiadoHookMessage.ifBlank { StoreSettings.DEFAULT_FIADO_HOOK_MESSAGE }
        } else {
            settings.thankYouMessage.ifBlank { "¡Gracias por tu compra en $storeName!" }
        }
        val promoFooterHtml = if (settings.freeDeliveryEnabled && settings.freeDeliveryMinUsd > 0.0) {
            "<div style='text-align:center;font-size:10px;color:#6B6B70;margin-top:4px;'>Delivery gratis en compras desde $${settings.formatFreeDeliveryMin()}</div>"
        } else ""

        val headerBrandHtml = if (storeName.equals("AlionShop", ignoreCase = true)) {
            """
            <div style="text-align:center;margin-bottom:6px;">
              <div style="font-family:'Fredoka',Arial,sans-serif;font-weight:700;font-size:${if (isThermal) "26px" else "34px"};letter-spacing:-0.5px;line-height:1;">
                <span style="color:#18181B;">Al</span><span style="color:#B68D5C;">ionS</span><span style="color:#18181B;">hop</span>
              </div>
            </div>
            """.trimIndent()
        } else {
            "<h1>${escapeHtml(storeName)}</h1>"
        }

        return """
        <!DOCTYPE html>
        <html lang="es">
        <head>
        <meta charset="utf-8">
        <style>
          @media print { body { margin: 0; padding: 0; } }
          body { font-family: Arial, sans-serif; background: $bg; color: #18181B; padding: 12px; }
          .sheet { width: $pageWidth; margin: 0 auto; background: #FFF; padding: 14px; border: ${if (isThermal) "1px dashed #6B6B70" else "2px solid #B68D5C"}; border-radius: 10px; }
          h1 { margin: 0; font-size: ${if (isThermal) "18px" else "26px"}; text-align: center; }
          .meta { text-align: center; font-size: 11px; color: #6B6B70; margin-bottom: 10px; }
          hr { border: none; border-top: 1px dashed #B68D5C; margin: 8px 0; }
          table { width: 100%; border-collapse: collapse; font-size: 12px; }
          td { padding: 4px 0; vertical-align: top; }
          .total { font-size: 15px; font-weight: bold; }
          .bs { color: #B68D5C; font-weight: bold; font-size: 14px; }
          .footer { text-align: center; font-size: 11px; color: #6B6B70; margin-top: 12px; }
        </style>
        </head>
        <body>
          <div class="sheet">
            $headerBrandHtml
            <div class="meta">
              RIF: ${escapeHtml(settings.rif)}<br>
              ${escapeHtml(settings.address)}<br>
              ${escapeHtml(settings.phone)} · ${escapeHtml(displayEmail)}
            </div>
            $statusBadgeHtml
            <hr>
            <table>
              <tr><td><b>Comprobante:</b> ${escapeHtml(inv.invoiceNumber)}</td><td style="text-align:right;white-space:nowrap;">${Formatters.dateTime(inv.timestamp)}</td></tr>
              <tr><td><b>Cliente:</b> ${escapeHtml(inv.customerName)}${if (inv.customerCedula.isNotBlank()) "<br><b>C.I.:</b> ${escapeHtml(inv.customerCedula)}" else ""}</td>$rateCellHtml</tr>
            </table>
            <hr>
            <div>$rowsHtml</div>
            <hr>
            <table>
              $totalsHtml
            </table>
            <hr>
            <div style="font-size:11px;font-weight:bold;margin-bottom:4px;">PAGOS</div>
            <table>$payHtml</table>
            $fiadoHtml
            <hr>
            <div class="footer">${escapeHtml(footerText)}</div>
            $promoFooterHtml
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
