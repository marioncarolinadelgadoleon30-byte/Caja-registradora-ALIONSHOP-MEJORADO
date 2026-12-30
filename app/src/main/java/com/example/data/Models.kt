package com.example.data

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class RateType(val label: String) {
    BCV("BCV"),
    BINANCE("Binance")
}

enum class WholesaleRateType(val label: String, val shortLabel: String) {
    BCV("BCV", "BCV"),
    EFECTIVO("Efectivo", "Efectivo"),
    BINANCE("Binance", "Binance");

    companion object {
        fun fromName(raw: String?): WholesaleRateType {
            if (raw.isNullOrBlank()) return BCV
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: BCV
        }
    }
}

enum class CheckoutAmountMode(val label: String, val shortLabel: String) {
    BS("Monto en Bs", "Bs"),
    USD("Monto en Dólares", "USD")
}

data class CrossRateBreakdown(
    val baseUsd: Double,
    val bsAtBcv: Double,
    val equivBinanceUsd: Double,
    val bsAtBinance: Double,
    val equivBcvFromBinanceUsd: Double,
    val gapRatio: Double = 1.0,
    val gapPercent: Double = 0.0
)

object CrossRateCalculator {
    /**
     * Precision-preserving cross-conversion engine (zero intermediate rounding):
     * - Source of truth is always `baseUsd` (`precioUSD`, never modified in inventory).
     * - Gap-adjusted Bolívares charge: `bsAtBinance = baseUsd * binanceRate`
     *   and BCV USD reference: `equivBcvFromBinanceUsd = bsAtBinance / bcvRate`
     *   (e.g. precioUSD = 18.0 -> ~$21.48 ref BCV when binanceRate / bcvRate ≈ 1.1933).
     * - Direct BCV charge reference: `bsAtBcv = baseUsd * bcvRate`,
     *   `equivBinanceUsd = bsAtBcv / binanceRate`.
     */
    fun calculate(baseUsd: Double, bcvRate: Double, binanceRate: Double): CrossRateBreakdown {
        val safeBcv = if (bcvRate > 0.0) bcvRate else 52.0
        val safeBinance = if (binanceRate > 0.0) binanceRate else safeBcv
        val gapRatio = safeBinance / safeBcv
        val gapPercent = (gapRatio - 1.0) * 100.0
        val bsAtBcv = baseUsd * safeBcv
        val equivBinanceUsd = bsAtBcv / safeBinance
        val bsAtBinance = baseUsd * safeBinance
        val equivBcvFromBinanceUsd = bsAtBinance / safeBcv
        return CrossRateBreakdown(
            baseUsd = baseUsd,
            bsAtBcv = bsAtBcv,
            equivBinanceUsd = equivBinanceUsd,
            bsAtBinance = bsAtBinance,
            equivBcvFromBinanceUsd = equivBcvFromBinanceUsd,
            gapRatio = gapRatio,
            gapPercent = gapPercent
        )
    }

    /** Given an amount in Bolívares, returns its USD value at BCV and Binance rates (no intermediate rounding). */
    fun fromBs(amountBs: Double, bcvRate: Double, binanceRate: Double): Pair<Double, Double> {
        val safeBcv = if (bcvRate > 0.0) bcvRate else 52.0
        val safeBinance = if (binanceRate > 0.0) binanceRate else safeBcv
        return (amountBs / safeBcv) to (amountBs / safeBinance)
    }

    /** Returns true when Binance and BCV rates differ meaningfully (a gap exists). */
    fun hasRateGap(bcvRate: Double, binanceRate: Double): Boolean {
        val safeBcv = if (bcvRate > 0.0) bcvRate else 52.0
        val safeBinance = if (binanceRate > 0.0) binanceRate else safeBcv
        return kotlin.math.abs(safeBinance - safeBcv) > 0.05
    }
}

enum class QuoteStatus(val label: String) {
    PENDING("Pendiente"),
    CONVERTED("Convertida")
}

enum class SetSaleOption(val label: String, val shortLabel: String, val stockDelta: Double) {
    FULL_SET("Set Completo", "Set Completo", 1.0),
    DAMA_ONLY("Solo Dama", "Solo Dama", 0.5),
    CABALLERO_ONLY("Solo Caballero", "Solo Caballero", 0.5)
}

data class SetStockState(
    val fullSets: Int,
    val looseDama: Int,
    val looseCaballero: Int
) {
    val totalSetsDecimal: Double get() = fullSets + (looseDama + looseCaballero) * 0.5
    val availableFullSets: Int get() = fullSets + minOf(looseDama, looseCaballero)
    val availableDama: Int get() = fullSets + looseDama
    val availableCaballero: Int get() = fullSets + looseCaballero

    val looseLabel: String?
        get() = when {
            looseDama > 0 && looseCaballero == 0 -> "Queda: $looseDama Dama"
            looseCaballero > 0 && looseDama == 0 -> "Queda: $looseCaballero Caballero"
            looseDama > 0 && looseCaballero > 0 -> "Sueltos: $looseDama Dama · $looseCaballero Cab."
            else -> null
        }

    fun normalize(): SetStockState {
        val paired = minOf(looseDama.coerceAtLeast(0), looseCaballero.coerceAtLeast(0))
        return SetStockState(
            fullSets = fullSets.coerceAtLeast(0) + paired,
            looseDama = (looseDama.coerceAtLeast(0) - paired),
            looseCaballero = (looseCaballero.coerceAtLeast(0) - paired)
        )
    }

    fun canSell(option: SetSaleOption): Boolean = when (option) {
        SetSaleOption.FULL_SET -> availableFullSets >= 1
        SetSaleOption.DAMA_ONLY -> availableDama >= 1
        SetSaleOption.CABALLERO_ONLY -> availableCaballero >= 1
    }

    fun deduct(option: SetSaleOption): SetStockState {
        var f = fullSets.coerceAtLeast(0)
        var d = looseDama.coerceAtLeast(0)
        var c = looseCaballero.coerceAtLeast(0)
        when (option) {
            SetSaleOption.FULL_SET -> {
                if (f > 0) {
                    f -= 1
                } else if (d > 0 && c > 0) {
                    d -= 1
                    c -= 1
                }
            }
            SetSaleOption.DAMA_ONLY -> {
                if (d > 0) {
                    d -= 1
                } else if (f > 0) {
                    f -= 1
                    c += 1
                }
            }
            SetSaleOption.CABALLERO_ONLY -> {
                if (c > 0) {
                    c -= 1
                } else if (f > 0) {
                    f -= 1
                    d += 1
                }
            }
        }
        return SetStockState(f, d, c).normalize()
    }

    fun restore(option: SetSaleOption): SetStockState {
        var f = fullSets.coerceAtLeast(0)
        var d = looseDama.coerceAtLeast(0)
        var c = looseCaballero.coerceAtLeast(0)
        when (option) {
            SetSaleOption.FULL_SET -> f += 1
            SetSaleOption.DAMA_ONLY -> d += 1
            SetSaleOption.CABALLERO_ONLY -> c += 1
        }
        return SetStockState(f, d, c).normalize()
    }
}

object SetStockCalculator {
    fun remainingAfterCart(product: ProductWithVariants, cartItems: List<CartItem>): SetStockState {
        var state = product.setStockState.normalize()
        val pid = product.product.id
        cartItems.forEach { item ->
            if (item.isManualService || item.productId != pid) return@forEach
            val opt = item.setSaleOption ?: SetSaleOption.FULL_SET
            val count = when (opt) {
                SetSaleOption.FULL_SET -> kotlin.math.round(item.quantity).toInt().coerceAtLeast(0)
                SetSaleOption.DAMA_ONLY, SetSaleOption.CABALLERO_ONLY ->
                    kotlin.math.round(item.quantity * 2.0).toInt().coerceAtLeast(0)
            }
            repeat(count) {
                state = state.deduct(opt)
            }
        }
        return state
    }

    fun applyDeductions(initial: SetStockState, items: List<CartItem>): SetStockState {
        var state = initial.normalize()
        items.forEach { item ->
            if (item.isManualService) return@forEach
            val opt = item.setSaleOption ?: SetSaleOption.FULL_SET
            val count = when (opt) {
                SetSaleOption.FULL_SET -> kotlin.math.round(item.quantity).toInt().coerceAtLeast(0)
                SetSaleOption.DAMA_ONLY, SetSaleOption.CABALLERO_ONLY ->
                    kotlin.math.round(item.quantity * 2.0).toInt().coerceAtLeast(0)
            }
            repeat(count) {
                state = state.deduct(opt)
            }
        }
        return state
    }

    fun applyRestorations(initial: SetStockState, items: List<Pair<SetSaleOption, Double>>): SetStockState {
        var state = initial.normalize()
        items.forEach { (opt, qty) ->
            val count = when (opt) {
                SetSaleOption.FULL_SET -> kotlin.math.round(qty).toInt().coerceAtLeast(0)
                SetSaleOption.DAMA_ONLY, SetSaleOption.CABALLERO_ONLY ->
                    kotlin.math.round(qty * 2.0).toInt().coerceAtLeast(0)
            }
            repeat(count) {
                state = state.restore(opt)
            }
        }
        return state
    }

    fun inferSetSaleOption(productName: String, quantity: Double): SetSaleOption {
        return when {
            productName.contains(" - Solo Dama", ignoreCase = true) -> SetSaleOption.DAMA_ONLY
            productName.contains(" - Solo Caballero", ignoreCase = true) -> SetSaleOption.CABALLERO_ONLY
            quantity % 1.0 != 0.0 -> SetSaleOption.DAMA_ONLY
            else -> SetSaleOption.FULL_SET
        }
    }

    fun effectiveIndividualPrice(baseSetPrice: Double, configuredPrice: Double): Double {
        return if (configuredPrice > 0.0) configuredPrice else (baseSetPrice / 2.0)
    }

    fun effectiveIndividualDivisaPrice(
        baseSetPrice: Double,
        baseSetDivisaPrice: Double,
        individualPrice: Double
    ): Double {
        if (baseSetDivisaPrice <= 0.0 || baseSetDivisaPrice >= baseSetPrice || baseSetPrice <= 0.0) {
            return individualPrice
        }
        val ratio = (baseSetDivisaPrice / baseSetPrice).coerceIn(0.01, 1.0)
        return kotlin.math.round(individualPrice * ratio * 100.0) / 100.0
    }
}


enum class PaymentMethod(
    val label: String,
    val isUsd: Boolean,
    val isCash: Boolean = false,
    val isCredit: Boolean = false
) {
    EFECTIVO_USD("Efectivo USD", isUsd = true, isCash = true),
    ZELLE_BINANCE("Zelle / Binance", isUsd = true),
    EFECTIVO_BS("Efectivo Bs.", isUsd = false, isCash = true),
    PAGO_MOVIL("Pago Móvil", isUsd = false),
    PUNTO_VENTA("Punto / Tarjeta", isUsd = false),
    FIADO("Fiado (Crédito)", isUsd = true, isCredit = true)
}

enum class AppTab(val route: String, val label: String) {
    INVENTORY("inventory", "Inventario"),
    VENTAS("ventas", "Ventas"),
    FIADO("fiado", "Fiado"),
    FINANZAS("finanzas", "Finanzas"),
    MAS("mas", "Más")
}

object ProductCategories {
    const val FALLBACK_CATEGORY = "General"

    val ALL = listOf(
        "Bolsos y bandoleros",
        "Perfumes",
        "Carteras",
        "Vasos y termos",
        "Relojes",
        "Monederos y billeteras",
        "Grabado Láser"
    )
}

enum class ImportDuplicateMode {
    ADD_NEW,
    UPDATE_EXISTING
}

data class ParsedImportTable(
    val fileName: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

data class ImportColumnMapping(
    val nameCol: Int? = 0,
    val priceCol: Int? = null,
    val stockCol: Int? = null,
    val categoryCol: Int? = null,
    val colorCol: Int? = null,
    val costCol: Int? = null,
    val skuCol: Int? = null
)

data class ParsedImportRow(
    val name: String,
    val priceUsd: Double,
    val stockQty: Int,
    val category: String,
    val colorSpec: List<Pair<String, Int>> = emptyList(),
    val rawColorLabel: String = "",
    val costUsd: Double = 0.0,
    val sku: String = ""
)

data class ColorPreset(val name: String, val hex: String)

object ColorPresets {
    val ALL = listOf(
        ColorPreset("Negro", "#18181B"),
        ColorPreset("Rosa", "#D69AA4"),
        ColorPreset("Beige", "#D8C6AC"),
        ColorPreset("Marrón", "#7E4F33"),
        ColorPreset("Vino", "#6E2334"),
        ColorPreset("Dorado", "#B68D5C"),
        ColorPreset("Blanco", "#F5F2EB"),
        ColorPreset("Gris", "#6B6B70"),
        ColorPreset("Azul", "#2C4A6E"),
        ColorPreset("Verde", "#355E4B"),
        ColorPreset("Terracota", "#9E5A47"),
        ColorPreset("Lila", "#9B86B8")
    )
}

object ExpenseCategories {
    const val NOMINA = "Sueldos / Nómina"
    const val ALQUILER = "Alquiler"
    const val SERVICIOS = "Servicios Públicos"
    const val MERCANCIA = "Mercancía / Compras"
    const val PUBLICIDAD = "Publicidad"
    const val TRANSPORTE = "Transporte / Delivery"
    const val OTROS = "Otros"

    val ALL = listOf(NOMINA, ALQUILER, SERVICIOS, MERCANCIA, PUBLICIDAD, TRANSPORTE, OTROS)
}

object ExpensePaymentMethods {
    const val EFECTIVO_USD = "Efectivo USD"
    const val EFECTIVO_BS = "Efectivo Bs."
    const val PAGO_MOVIL = "Pago Móvil"
    const val ZELLE_BINANCE = "Zelle / Binance"
    const val TRANSFERENCIA = "Transferencia"

    val ALL = listOf(EFECTIVO_USD, EFECTIVO_BS, PAGO_MOVIL, ZELLE_BINANCE, TRANSFERENCIA)
    val DIVISAS = listOf(ZELLE_BINANCE, EFECTIVO_USD)
    val BOLIVARES = listOf(PAGO_MOVIL, TRANSFERENCIA, EFECTIVO_BS)

    fun isBsMethod(method: String): Boolean = method in BOLIVARES
}

data class QuickServicePreset(val name: String, val defaultPriceUsd: Double)

object QuickServicePresets {
    val ALL = listOf(
        QuickServicePreset("Grabado Láser", 5.00),
        QuickServicePreset("Personalización", 4.00),
        QuickServicePreset("Delivery / Envío", 3.00),
        QuickServicePreset("Envoltura de Regalo", 2.50)
    )
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF6B6B70)): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        when (clean.length) {
            6 -> Color(("FF$clean").toLong(16))
            8 -> Color(clean.toLong(16))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

data class PaymentEntry(
    val method: PaymentMethod,
    val amountOriginal: Double, // USD if method.isUsd, Bs otherwise
    val amountUsdEquivalent: Double,
    val reference: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("method", method.name)
        put("amountOriginal", amountOriginal)
        put("amountUsdEquivalent", amountUsdEquivalent)
        put("reference", reference)
    }

    companion object {
        fun listToJson(entries: List<PaymentEntry>): String {
            val arr = JSONArray()
            entries.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJson(json: String): List<PaymentEntry> {
            if (json.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val method = runCatching { PaymentMethod.valueOf(o.getString("method")) }
                        .getOrDefault(PaymentMethod.EFECTIVO_USD)
                    PaymentEntry(
                        method = method,
                        amountOriginal = o.optDouble("amountOriginal", 0.0),
                        amountUsdEquivalent = o.optDouble("amountUsdEquivalent", 0.0),
                        reference = o.optString("reference", "")
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

data class DeliveryZone(
    val name: String,
    val costUsd: Double
) {
    companion object {
        val DEFAULTS = listOf(
            DeliveryZone("Zona Centro / Cercana", 2.00),
            DeliveryZone("Zona Norte / Media", 3.50),
            DeliveryZone("Zona Sur / Lejana", 5.00)
        )

        fun listToJson(zones: List<DeliveryZone>): String {
            val arr = JSONArray()
            zones.filter { it.name.isNotBlank() }.forEach { z ->
                arr.put(JSONObject().apply {
                    put("name", z.name.trim())
                    put("costUsd", z.costUsd.coerceAtLeast(0.0))
                })
            }
            return arr.toString()
        }

        fun listFromJson(json: String?): List<DeliveryZone> {
            if (json.isNullOrBlank()) return DEFAULTS
            return runCatching {
                val arr = JSONArray(json)
                val out = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val name = o.optString("name").trim()
                    if (name.isEmpty()) return@mapNotNull null
                    DeliveryZone(name, o.optDouble("costUsd", 0.0).coerceAtLeast(0.0))
                }
                if (out.isEmpty()) DEFAULTS else out
            }.getOrDefault(DEFAULTS)
        }
    }
}

data class WholesaleSkuBreakdown(
    val cartKey: String,
    val sku: String,
    val productName: String,
    val quantity: Int,
    val minQty: Int,
    val regularUnitUsd: Double,
    val wholesaleUnitUsd: Double,
    val savingsUsd: Double,
    val wholesaleRateType: WholesaleRateType = WholesaleRateType.BCV
) {
    val lineSubtotalUsd: Double get() = wholesaleUnitUsd * quantity
}

data class WholesaleEvaluation(
    val eligibleItems: List<WholesaleSkuBreakdown> = emptyList(),
    val totalSavingsUsd: Double = 0.0
) {
    val hasEligible: Boolean get() = eligibleItems.isNotEmpty() && totalSavingsUsd > 0.001
    val totalSubtotalUsd: Double get() = eligibleItems.sumOf { it.lineSubtotalUsd }
}

object WholesaleCalculator {
    /**
     * Strict per-SKU evaluation: each cart line is checked independently against its own SKU minimum.
     * Never sums quantities across distinct SKUs.
     */
    fun evaluateCart(items: List<CartItem>): WholesaleEvaluation {
        val eligible = mutableListOf<WholesaleSkuBreakdown>()
        items.forEach { item ->
            if (item.isManualService) return@forEach
            val minQty = item.wholesaleMinQty
            val qtyInt = item.quantity.toInt()
            if (minQty <= 0 || qtyInt < minQty) return@forEach
            val wUnit = computeWholesaleUnitPrice(
                regularPrice = item.unitPriceUsd,
                wholesalePriceUsd = item.wholesalePriceUsd,
                wholesaleDiscountPct = item.wholesaleDiscountPct
            )
            if (wUnit > 0.0 && wUnit < item.unitPriceUsd) {
                val savings = (item.unitPriceUsd - wUnit) * item.quantity
                eligible.add(
                    WholesaleSkuBreakdown(
                        cartKey = item.key,
                        sku = item.sku.ifBlank { "SIN-SKU" },
                        productName = item.productName,
                        quantity = qtyInt,
                        minQty = minQty,
                        regularUnitUsd = item.unitPriceUsd,
                        wholesaleUnitUsd = wUnit,
                        savingsUsd = savings,
                        wholesaleRateType = item.wholesaleRateType
                    )
                )
            }
        }
        return WholesaleEvaluation(
            eligibleItems = eligible,
            totalSavingsUsd = eligible.sumOf { it.savingsUsd }
        )
    }

    fun computeWholesaleUnitPrice(
        regularPrice: Double,
        wholesalePriceUsd: Double,
        wholesaleDiscountPct: Double
    ): Double {
        return when {
            wholesalePriceUsd > 0.0 && wholesalePriceUsd < regularPrice -> wholesalePriceUsd
            wholesaleDiscountPct > 0.0 && wholesaleDiscountPct < 100.0 ->
                (regularPrice * (1.0 - wholesaleDiscountPct / 100.0)).coerceAtLeast(0.0)
            else -> regularPrice
        }
    }
}

data class CartItem(
    val key: String, // unique key per product or manual service
    val productId: Long?,
    val productName: String,
    val variantId: Long? = null,
    val colorName: String? = null,
    val colorHex: String? = null,
    val unitPriceUsd: Double,
    val unitDivisaPriceUsd: Double = 0.0,
    val unitCostUsd: Double,
    val quantity: Double,
    val discountValue: Double = 0.0,
    val discountIsPercent: Boolean = false,
    val maxStock: Double = 9999.0,
    val isManualService: Boolean = false,
    val drawableResName: String = "",
    val imageBase64: String = "",
    val colorAllocations: Map<Long, Int> = emptyMap(),
    val sku: String = "",
    val wholesaleMinQty: Int = 0,
    val wholesalePriceUsd: Double = 0.0,
    val wholesaleDiscountPct: Double = 0.0,
    val wholesaleRateType: WholesaleRateType = WholesaleRateType.BCV,
    val wholesaleApplied: Boolean = false,
    val setSaleOption: SetSaleOption? = null,
    val chargedUnitUsd: Double? = null
) {
    val allocatedColorTotal: Int get() = colorAllocations.values.sum()
    val effectiveWholesaleUnitUsd: Double
        get() = WholesaleCalculator.computeWholesaleUnitPrice(unitPriceUsd, wholesalePriceUsd, wholesaleDiscountPct)
    val isWholesaleEligible: Boolean
        get() = !isManualService && wholesaleMinQty > 0 && quantity.toInt() >= wholesaleMinQty &&
            effectiveWholesaleUnitUsd < unitPriceUsd
    val wholesaleUnitSavingsUsd: Double
        get() = if (wholesaleApplied && isWholesaleEligible) {
            (unitPriceUsd - effectiveWholesaleUnitUsd) * quantity
        } else 0.0
    val grossUsd: Double get() = unitPriceUsd * quantity
    val divisaSavingsUsd: Double
        get() = if (unitDivisaPriceUsd > 0.0 && unitDivisaPriceUsd < unitPriceUsd) {
            (unitPriceUsd - unitDivisaPriceUsd) * quantity
        } else 0.0
    val discountUsd: Double
        get() {
            val baseDisc = if (discountIsPercent) {
                (grossUsd * (discountValue / 100.0)).coerceIn(0.0, grossUsd)
            } else {
                discountValue.coerceIn(0.0, grossUsd)
            }
            return (baseDisc + wholesaleUnitSavingsUsd).coerceIn(0.0, grossUsd)
        }
    val netUsd: Double get() = (grossUsd - discountUsd).coerceAtLeast(0.0)
}

enum class DivisaDiscountApplyMode(val label: String) {
    MANUAL("Preguntar en caja"),
    AUTO("Automático")
}

enum class DivisaDiscountMethods(val label: String) {
    BOTH("USD y Zelle/Binance"),
    CASH_USD_ONLY("Solo Efectivo USD"),
    ZELLE_BINANCE_ONLY("Solo Zelle / Binance");

    fun matches(method: PaymentMethod): Boolean = when (this) {
        BOTH -> method == PaymentMethod.EFECTIVO_USD || method == PaymentMethod.ZELLE_BINANCE
        CASH_USD_ONLY -> method == PaymentMethod.EFECTIVO_USD
        ZELLE_BINANCE_ONLY -> method == PaymentMethod.ZELLE_BINANCE
    }
}

data class DeliveryEvaluation(
    val included: Boolean,
    val isFree: Boolean,
    val costUsd: Double,
    val label: String
)

data class StoreSettings(
    val storeName: String = "AlionShop",
    val rif: String = "J-00000000-0",
    val address: String = "Maracaibo, Edo. Zulia, Venezuela",
    val phone: String = "04142521828",
    val email: String = DEFAULT_EMAIL,
    val thankYouMessage: String = "¡Gracias por tu compra! Síguenos en @AlionShop y obtén 10% en tu próximo grabado láser.",
    val fiadoHookMessage: String = DEFAULT_FIADO_HOOK_MESSAGE,
    val logoUri: String = "",
    val bcvRate: Double = 52.00,
    val binanceRate: Double = 56.50,
    val bcvSource: String = "Manual",
    val binanceSource: String = "Manual",
    val defaultRateType: RateType = RateType.BCV,
    val lastRateSyncMillis: Long = 0L,
    val demoDataSeeded: Boolean = false,
    val nextInvoiceSeq: Int = 1,
    val customCategories: List<String> = ProductCategories.ALL,
    val deliveryZones: List<DeliveryZone> = DeliveryZone.DEFAULTS,
    val freeDeliveryEnabled: Boolean = false,
    val freeDeliveryMinUsd: Double = 100.0,
    val standardDeliveryCostUsd: Double = 0.0,
    val divisaDiscountEnabled: Boolean = false,
    val divisaDiscountValue: Double = 0.0,
    val divisaDiscountIsPercent: Boolean = true,
    val divisaDiscountApplyMode: DivisaDiscountApplyMode = DivisaDiscountApplyMode.MANUAL,
    val divisaDiscountMethods: DivisaDiscountMethods = DivisaDiscountMethods.BOTH
) {
    companion object {
        const val DEFAULT_EMAIL = "contacto@alionshop.com"
        const val DEFAULT_FIADO_HOOK_MESSAGE =
            "¡Gracias por tu confianza en AlionShop! ✨ Recuerda que puedes abonar o cancelar tu saldo pendiente fácilmente por Pago Móvil, Zelle, Binance o efectivo cuando gustes para mantener tu crédito activo y seguir disfrutando de nuestros estrenos. 🛍️💛"
    }

    fun rateFor(type: RateType): Double = when (type) {
        RateType.BCV -> if (bcvRate > 0) bcvRate else 52.0
        RateType.BINANCE -> if (binanceRate > 0) binanceRate else 56.5
    }

    fun matchesDivisaPaymentMethod(method: PaymentMethod): Boolean =
        divisaDiscountMethods.matches(method)

    fun computeDivisaDiscountUsd(subtotalUsd: Double, productDivisaSavingsUsd: Double): Double {
        if (!divisaDiscountEnabled || subtotalUsd <= 0.009) return 0.0
        val raw = if (divisaDiscountValue > 0.009) {
            if (divisaDiscountIsPercent) {
                subtotalUsd * (divisaDiscountValue / 100.0)
            } else {
                divisaDiscountValue
            }
        } else {
            productDivisaSavingsUsd
        }
        return raw.coerceIn(0.0, subtotalUsd)
    }

    fun formatFreeDeliveryMin(): String =
        if (freeDeliveryMinUsd % 1.0 == 0.0) freeDeliveryMinUsd.toInt().toString()
        else String.format(java.util.Locale.US, "%.2f", freeDeliveryMinUsd)

    fun evaluateDelivery(includeDelivery: Boolean, subtotalUsd: Double): DeliveryEvaluation {
        if (!includeDelivery) return DeliveryEvaluation(false, false, 0.0, "")
        val safeSubtotal = InvoiceReceiptHelper.round2(subtotalUsd.coerceAtLeast(0.0))
        val qualifiesFree = freeDeliveryEnabled &&
            freeDeliveryMinUsd > 0.0 &&
            safeSubtotal + 0.0001 >= freeDeliveryMinUsd
        return if (qualifiesFree) {
            DeliveryEvaluation(
                included = true,
                isFree = true,
                costUsd = 0.0,
                label = "Delivery (Gratis +$${formatFreeDeliveryMin()})"
            )
        } else {
            val stdCost = InvoiceReceiptHelper.round2(standardDeliveryCostUsd.coerceAtLeast(0.0))
            DeliveryEvaluation(
                included = true,
                isFree = stdCost <= 0.009,
                costUsd = stdCost,
                label = if (stdCost <= 0.009) "Delivery (Gratis)" else "Delivery"
            )
        }
    }
}

data class ProductWithVariants(
    val product: ProductEntity,
    val variants: List<ColorVariantEntity>
) {
    // Stock in complete integer units (for non-set products, equals totalStockDecimal).
    val totalStock: Int
        get() = if (product.isSingleStock || variants.isEmpty()) {
            product.singleStockQty
        } else {
            maxOf(product.singleStockQty, variants.sumOf { it.quantity })
        }

    val setStockState: SetStockState
        get() = if (product.allowIndividualSale) {
            SetStockState(
                fullSets = totalStock,
                looseDama = product.looseDamaQty.coerceAtLeast(0),
                looseCaballero = product.looseCaballeroQty.coerceAtLeast(0)
            ).normalize()
        } else {
            SetStockState(fullSets = totalStock, looseDama = 0, looseCaballero = 0)
        }

    val totalStockDecimal: Double
        get() = if (product.allowIndividualSale) setStockState.totalSetsDecimal else totalStock.toDouble()

    val loosePieceLabel: String?
        get() = if (product.allowIndividualSale) setStockState.looseLabel else null

    val effectiveDamaPriceUsd: Double
        get() = SetStockCalculator.effectiveIndividualPrice(product.priceUsd, product.damaPriceUsd)

    val effectiveCaballeroPriceUsd: Double
        get() = SetStockCalculator.effectiveIndividualPrice(product.priceUsd, product.caballeroPriceUsd)

    val effectiveDamaDivisaPriceUsd: Double
        get() = SetStockCalculator.effectiveIndividualDivisaPrice(
            product.priceUsd,
            effectiveDivisaPriceUsd,
            effectiveDamaPriceUsd
        )

    val effectiveCaballeroDivisaPriceUsd: Double
        get() = SetStockCalculator.effectiveIndividualDivisaPrice(
            product.priceUsd,
            effectiveDivisaPriceUsd,
            effectiveCaballeroPriceUsd
        )

    val isLowStock: Boolean
        get() = totalStockDecimal <= product.minStock.toDouble()

    val unitProfitUsd: Double
        get() = product.priceUsd - product.costUsd

    val profitMarginPercent: Double
        get() = ProfitMarginEvaluator.marginPercent(product.priceUsd, product.costUsd)

    val profitMarginLevel: ProfitMarginLevel
        get() = ProfitMarginEvaluator.classify(product.priceUsd, product.costUsd)

    val divisaMarginPercent: Double
        get() = ProfitMarginEvaluator.marginPercent(effectiveDivisaPriceUsd, product.costUsd)

    val divisaMarginLevel: ProfitMarginLevel
        get() = ProfitMarginEvaluator.classify(effectiveDivisaPriceUsd, product.costUsd)

    val wholesaleMarginPercent: Double
        get() = ProfitMarginEvaluator.marginPercent(effectiveWholesaleUnitPriceUsd, product.costUsd)

    val wholesaleMarginLevel: ProfitMarginLevel
        get() = ProfitMarginEvaluator.classify(effectiveWholesaleUnitPriceUsd, product.costUsd)

    val hasDivisaDiscount: Boolean
        get() = product.divisaPriceUsd > 0.0 && product.divisaPriceUsd < product.priceUsd

    val effectiveDivisaPriceUsd: Double
        get() = if (hasDivisaDiscount) product.divisaPriceUsd else product.priceUsd

    val hasWholesaleDiscount: Boolean
        get() = product.wholesaleMinQty > 0 &&
            WholesaleCalculator.computeWholesaleUnitPrice(
                product.priceUsd,
                product.wholesalePriceUsd,
                product.wholesaleDiscountPct
            ) < product.priceUsd

    val effectiveWholesaleUnitPriceUsd: Double
        get() = WholesaleCalculator.computeWholesaleUnitPrice(
            product.priceUsd,
            product.wholesalePriceUsd,
            product.wholesaleDiscountPct
        )

    val wholesaleRateTypeEnum: WholesaleRateType
        get() = WholesaleRateType.fromName(product.wholesaleRateType)
}

data class InvoiceWithItems(
    val invoice: InvoiceEntity,
    val items: List<InvoiceItemEntity>
) {
    val payments: List<PaymentEntry>
        get() = PaymentEntry.listFromJson(invoice.paymentsJson)
}

data class InvoiceReceiptPricing(
    val isBsOnlyPayment: Boolean,
    val isMixedPayment: Boolean = false,
    val bcvRate: Double,
    val binanceRate: Double,
    val productItems: List<InvoiceItemEntity>,
    val deliveryItem: InvoiceItemEntity?,
    val productsSubtotalUsd: Double,
    val productsSubtotalBs: Double,
    val deliveryCostUsd: Double,
    val deliveryCostBs: Double,
    val totalBsAtBcv: Double,
    val totalBsForBsPayment: Double,
    val hasDivisaDiscount: Boolean,
    val referenceUsd: Double,
    val divisaDiscountUsd: Double,
    val finalTotalUsd: Double
) {
    val hasDeliveryLine: Boolean get() = deliveryItem != null
    val deliveryLabel: String get() = deliveryItem?.productName ?: "Delivery"
    val isFreeDelivery: Boolean get() = deliveryItem != null && deliveryCostUsd <= 0.009
    val totalUsdAtBcvForBsPayment: Double
        get() = if (bcvRate > 0.0) InvoiceReceiptHelper.round2(totalBsForBsPayment / bcvRate) else 0.0

    fun itemUnitBs(unitPriceUsd: Double): Double =
        InvoiceReceiptHelper.round2(unitPriceUsd * binanceRate)

    fun itemLineBs(lineTotalUsd: Double): Double =
        InvoiceReceiptHelper.round2(lineTotalUsd * binanceRate)
}

object InvoiceReceiptHelper {
    const val DELIVERY_MARKER = "Delivery"

    fun isDeliveryItem(item: InvoiceItemEntity): Boolean =
        item.isManualService && (
            item.colorName.equals(DELIVERY_MARKER, ignoreCase = true) ||
                item.productName.startsWith("Delivery", ignoreCase = true)
            )

    /**
     * Exact 2-decimal HALF_UP rounding to prevent floating-point 0.01 drift.
     */
    fun round2(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return java.math.BigDecimal.valueOf(value)
            .setScale(2, java.math.RoundingMode.HALF_UP)
            .toDouble()
    }

    /**
     * Computes exact 2-decimal receipt display amounts for Bs-only vs Divisa/Mixed sales.
     * NEVER alters `invoice.totalUsd` stored in DB / cash register.
     * - Pure Bs payment (Efectivo Bs., Pago Móvil, Punto / Tarjeta) -> hides USD, rates, and divisa discount;
     *   uses round2(priceUsd * binanceRate) for line items, subtotal, delivery, and TOTAL BS.
     * - Pure Divisa payment (Efectivo USD, Zelle / Binance) -> shows exact referenceUsd,
     *   divisaDiscountUsd = round2(referenceUsd - finalTotalUsd), TOTAL USD, and TOTAL BS. (BCV).
     * - Mixed payment -> applies commercial divisa discount ONLY to the divisa fraction paid.
     */
    fun compute(
        invoice: InvoiceWithItems,
        fallbackBcvRate: Double = 0.0,
        fallbackBinanceRate: Double = 0.0
    ): InvoiceReceiptPricing {
        val inv = invoice.invoice
        val bcvRate = when {
            inv.bcvRateUsed > 0.0 -> inv.bcvRateUsed
            fallbackBcvRate > 0.0 -> fallbackBcvRate
            inv.rateValue > 0.0 -> inv.rateValue
            else -> 52.0
        }
        val binanceRate = when {
            inv.binanceRateUsed > 0.0 -> inv.binanceRateUsed
            fallbackBinanceRate > 0.0 -> fallbackBinanceRate
            else -> bcvRate
        }
        val deliveryItem = invoice.items.firstOrNull { isDeliveryItem(it) }
        val productItems = invoice.items.filterNot { isDeliveryItem(it) }

        val productsSubtotalUsd = round2(
            productItems.sumOf {
                round2((it.unitPriceUsd * it.quantity - it.itemDiscountUsd).coerceAtLeast(0.0))
            }
        )
        val productsSubtotalBs = round2(
            productItems.sumOf {
                val lineUsd = round2((it.unitPriceUsd * it.quantity - it.itemDiscountUsd).coerceAtLeast(0.0))
                round2(lineUsd * binanceRate)
            }
        )
        val deliveryCostUsd = round2(
            deliveryItem?.let { (it.unitPriceUsd * it.quantity - it.itemDiscountUsd).coerceAtLeast(0.0) } ?: 0.0
        )
        val deliveryCostBs = if (deliveryCostUsd <= 0.009) 0.0 else round2(deliveryCostUsd * binanceRate)

        val isMixedPayment = invoice.payments.size > 1
        val isBsOnlyPayment = !isMixedPayment &&
            invoice.payments.isNotEmpty() &&
            invoice.payments.all { !it.method.isUsd && !it.method.isCredit }
        val finalTotalUsd = round2(inv.totalUsd)
        val totalBsAtBcv = round2(finalTotalUsd * bcvRate)
        val computedTotalBs = round2(finalTotalUsd * binanceRate)
        val bsPaidSum = if (isBsOnlyPayment) {
            round2(invoice.payments.sumOf { it.amountOriginal })
        } else 0.0
        val totalBsForBsPayment = if (isBsOnlyPayment && bsPaidSum > 0.009) bsPaidSum else computedTotalBs

        val divisaPaidUsd = round2(
            invoice.payments
                .filter { it.method == PaymentMethod.EFECTIVO_USD || it.method == PaymentMethod.ZELLE_BINANCE }
                .sumOf { it.amountUsdEquivalent }
                .coerceIn(0.0, finalTotalUsd)
        )
        val hasGap = binanceRate > bcvRate + 0.05 && bcvRate > 0.0
        val isFullDivisa = divisaPaidUsd >= finalTotalUsd - 0.009 && finalTotalUsd > 0.009

        val referenceUsd: Double
        val divisaDiscountUsd: Double
        if (!isBsOnlyPayment && !isMixedPayment && hasGap && divisaPaidUsd > 0.009 && isFullDivisa) {
            val ref = round2((finalTotalUsd * binanceRate) / bcvRate)
            val disc = round2((ref - finalTotalUsd).coerceAtLeast(0.0))
            referenceUsd = round2(finalTotalUsd + disc)
            divisaDiscountUsd = disc
        } else {
            referenceUsd = finalTotalUsd
            divisaDiscountUsd = 0.0
        }
        val hasDiscount = !isBsOnlyPayment && !isMixedPayment && divisaDiscountUsd > 0.009
        return InvoiceReceiptPricing(
            isBsOnlyPayment = isBsOnlyPayment,
            isMixedPayment = isMixedPayment,
            bcvRate = bcvRate,
            binanceRate = binanceRate,
            productItems = productItems,
            deliveryItem = deliveryItem,
            productsSubtotalUsd = productsSubtotalUsd,
            productsSubtotalBs = productsSubtotalBs,
            deliveryCostUsd = deliveryCostUsd,
            deliveryCostBs = deliveryCostBs,
            totalBsAtBcv = totalBsAtBcv,
            totalBsForBsPayment = totalBsForBsPayment,
            hasDivisaDiscount = hasDiscount,
            referenceUsd = referenceUsd,
            divisaDiscountUsd = divisaDiscountUsd,
            finalTotalUsd = finalTotalUsd
        )
    }
}

enum class RefundStatus(val label: String) {
    NONE(""),
    PARTIAL("REEMBOLSO PARCIAL"),
    FULL("REEMBOLSADA")
}

object FiadoEntryType {
    const val ABONO = "ABONO"
    const val REEMBOLSO = "REEMBOLSO"
}

object CustomerKeyUtils {
    fun normalizeName(name: String): String {
        val trimmed = name.trim().replace(Regex("\\s+"), " ").lowercase(java.util.Locale.ROOT)
        val decomposed = java.text.Normalizer.normalize(trimmed, java.text.Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    fun normalizeCedula(cedula: String): String {
        return cedula.trim().lowercase(java.util.Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
    }

    fun matches(nameA: String, cedulaA: String, nameB: String, cedulaB: String): Boolean {
        val cA = normalizeCedula(cedulaA)
        val cB = normalizeCedula(cedulaB)
        if (cA.isNotEmpty() && cB.isNotEmpty() && cA == cB) return true
        val nA = normalizeName(nameA)
        val nB = normalizeName(nameB)
        if (nA.isEmpty() || nB.isEmpty() || nA == "cliente general" || nB == "cliente general") return false
        return nA == nB
    }
}

data class FiadoChargeItem(
    val productName: String,
    val colorName: String? = null,
    val colorHex: String? = null,
    val quantity: Double = 1.0,
    val unitPriceUsd: Double = 0.0,
    val itemDiscountUsd: Double = 0.0,
    val isManualService: Boolean = false
) {
    val lineTotalUsd: Double
        get() = (unitPriceUsd * quantity - itemDiscountUsd).coerceAtLeast(0.0)

    companion object {
        fun listToJson(items: List<InvoiceItemEntity>): String {
            val arr = JSONArray()
            items.forEach { it ->
                arr.put(JSONObject().apply {
                    put("productName", it.productName)
                    if (!it.colorName.isNullOrBlank()) put("colorName", it.colorName)
                    if (!it.colorHex.isNullOrBlank()) put("colorHex", it.colorHex)
                    put("quantity", it.quantity)
                    put("unitPriceUsd", it.unitPriceUsd)
                    put("itemDiscountUsd", it.itemDiscountUsd)
                    put("isManualService", it.isManualService)
                })
            }
            return arr.toString()
        }

        fun listFromJson(json: String): List<FiadoChargeItem> {
            if (json.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    FiadoChargeItem(
                        productName = o.optString("productName", "Producto"),
                        colorName = o.optString("colorName", "").takeIf { it.isNotBlank() },
                        colorHex = o.optString("colorHex", "").takeIf { it.isNotBlank() },
                        quantity = o.optDouble("quantity", 1.0),
                        unitPriceUsd = o.optDouble("unitPriceUsd", 0.0),
                        itemDiscountUsd = o.optDouble("itemDiscountUsd", 0.0),
                        isManualService = o.optBoolean("isManualService", false)
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}

data class RefundWithItems(
    val refund: RefundEntity,
    val items: List<RefundItemEntity>
) {
    val method: PaymentMethod
        get() = runCatching { PaymentMethod.valueOf(refund.refundMethod) }
            .getOrDefault(PaymentMethod.EFECTIVO_USD)
}

data class FiadoWithPayments(
    val account: FiadoAccountEntity,
    val payments: List<FiadoPaymentEntity>,
    val charges: List<FiadoChargeEntity> = emptyList()
) {
    val daysOld: Int
        get() {
            val diff = (System.currentTimeMillis() - account.createdAt).coerceAtLeast(0L)
            return (diff / (1000L * 60L * 60L * 24L)).toInt()
        }

    val ageBucket: String
        get() = when {
            daysOld <= 7 -> "0-7 días"
            daysOld <= 15 -> "8-15 días"
            daysOld <= 30 -> "16-30 días"
            else -> "+30 días"
        }

    val totalAbonosUsd: Double
        get() = payments.filter { it.entryType != FiadoEntryType.REEMBOLSO }.sumOf { it.amountUsd }

    val totalRefundsUsd: Double
        get() = payments.filter { it.entryType == FiadoEntryType.REEMBOLSO }.sumOf { it.amountUsd }

    val purchaseCount: Int
        get() = charges.size.coerceAtLeast(1)
}

data class TopSeller(
    val productName: String,
    val colorName: String?,
    val unitsSold: Double,
    val revenueUsd: Double
)

enum class ProfitMarginLevel(
    val label: String,
    val rangeHint: String,
    val description: String
) {
    BAD("Malo", "< 20%", "Margen bajo o pérdida"),
    GOOD("Bueno", "20–39%", "Margen saludable"),
    EXCELLENT("Excelente", "≥ 40%", "Alta rentabilidad"),
    NO_COST("Sin costo", "—", "Registra el costo para calcular")
}

object ProfitMarginEvaluator {
    const val GOOD_THRESHOLD = 20.0
    const val EXCELLENT_THRESHOLD = 40.0

    fun marginPercent(priceUsd: Double, costUsd: Double): Double {
        return if (priceUsd > 0.0) {
            ((priceUsd - costUsd) / priceUsd) * 100.0
        } else 0.0
    }

    fun classify(priceUsd: Double, costUsd: Double): ProfitMarginLevel {
        if (priceUsd <= 0.0 || costUsd <= 0.0001) return ProfitMarginLevel.NO_COST
        return classifyPercent(marginPercent(priceUsd, costUsd))
    }

    fun classifyPercent(marginPercent: Double): ProfitMarginLevel {
        return when {
            marginPercent >= EXCELLENT_THRESHOLD -> ProfitMarginLevel.EXCELLENT
            marginPercent >= GOOD_THRESHOLD -> ProfitMarginLevel.GOOD
            else -> ProfitMarginLevel.BAD
        }
    }

    fun averageCatalogMargin(products: List<ProductWithVariants>): Pair<Double, ProfitMarginLevel> {
        val withCost = products.filter { it.product.priceUsd > 0.0 && it.product.costUsd > 0.0001 }
        if (withCost.isEmpty()) return 0.0 to ProfitMarginLevel.NO_COST
        val avg = withCost.map { it.profitMarginPercent }.average()
        return avg to classifyPercent(avg)
    }
}

object UsdtAccountingHelper {
    fun usdtRateForInvoice(invoice: InvoiceEntity, fallbackBinanceRate: Double): Double {
        return when {
            invoice.binanceRateUsed > 0.0 -> invoice.binanceRateUsed
            fallbackBinanceRate > 0.0 -> fallbackBinanceRate
            invoice.rateValue > 0.0 -> invoice.rateValue
            else -> 52.0
        }
    }

    /**
     * Real USDT value of a sale for internal accounting (ALWAYS Binance USDT rate, NEVER BCV).
     */
    fun realSaleUsdt(iwi: InvoiceWithItems, fallbackBinanceRate: Double): Double {
        val inv = iwi.invoice
        val usdtRate = usdtRateForInvoice(inv, fallbackBinanceRate)
        if (iwi.payments.isEmpty()) {
            val base = if (inv.totalBs > 0.0 && inv.rateType != RateType.BINANCE.name && inv.totalUsd > 0.0) {
                inv.totalBs / usdtRate
            } else inv.totalUsd
            return InvoiceReceiptHelper.round2(base.coerceAtLeast(0.0))
        }
        val paymentsUsdt = iwi.payments.sumOf { p ->
            when {
                p.method.isUsd -> InvoiceReceiptHelper.round2(p.amountOriginal)
                p.method.isCredit -> InvoiceReceiptHelper.round2(p.amountUsdEquivalent)
                else -> InvoiceReceiptHelper.round2(p.amountOriginal / usdtRate)
            }
        }
        val changeBsUsdt = if (usdtRate > 0.0) InvoiceReceiptHelper.round2(inv.changeBs / usdtRate) else 0.0
        val changeUsdt = InvoiceReceiptHelper.round2(inv.changeUsd + changeBsUsdt)
        return InvoiceReceiptHelper.round2((paymentsUsdt - changeUsdt).coerceAtLeast(0.0))
    }

    fun realRefundUsdt(rw: RefundWithItems, invoiceBinanceRate: Double, fallbackBinanceRate: Double): Double {
        val r = rw.refund
        val usdtRate = when {
            invoiceBinanceRate > 0.0 -> invoiceBinanceRate
            fallbackBinanceRate > 0.0 -> fallbackBinanceRate
            r.rateValue > 0.0 -> r.rateValue
            else -> 52.0
        }
        return if (rw.method.isUsd || rw.method.isCredit) {
            InvoiceReceiptHelper.round2(r.amountUsd)
        } else {
            InvoiceReceiptHelper.round2((r.amountBs / usdtRate).coerceAtLeast(0.0))
        }
    }

    fun realExpenseUsdt(exp: CashExpenseEntity, fallbackBinanceRate: Double): Double =
        exp.effectiveRealUsdt(fallbackBinanceRate)
}

data class MonthlyDashboard(
    val totalSalesUsd: Double = 0.0,
    val totalSalesBs: Double = 0.0,
    val totalCostUsd: Double = 0.0,
    val totalExpensesUsd: Double = 0.0,
    val p2pAdjustmentUsd: Double = 0.0,
    val totalRefundsUsd: Double = 0.0,
    val totalRefundsBs: Double = 0.0,
    val refundsCount: Int = 0,
    val netProfitUsd: Double = 0.0,
    val totalFiadoPendingUsd: Double = 0.0,
    val invoiceCount: Int = 0,
    val topSellers: List<TopSeller> = emptyList(),
    val grossMarginPercent: Double = 0.0,
    val netMarginPercent: Double = 0.0,
    val grossMarginLevel: ProfitMarginLevel = ProfitMarginLevel.NO_COST,
    val netMarginLevel: ProfitMarginLevel = ProfitMarginLevel.NO_COST
)

data class ShiftSummary(
    val shift: CashShiftEntity?,
    val usdByMethod: Map<PaymentMethod, Double> = emptyMap(),
    val bsByMethod: Map<PaymentMethod, Double> = emptyMap(),
    val refundsUsdByMethod: Map<PaymentMethod, Double> = emptyMap(),
    val refundsBsByMethod: Map<PaymentMethod, Double> = emptyMap(),
    val expensesUsd: Double = 0.0,
    val expensesBs: Double = 0.0,
    val expensesFromBs: Double = 0.0,
    val expensesFromBsUsdt: Double = 0.0,
    val expensesFromDivisasUsdt: Double = 0.0,
    val refundsUsd: Double = 0.0,
    val refundsBs: Double = 0.0,
    val refundsCount: Int = 0,
    val expectedCashUsd: Double = 0.0,
    val expectedCashBs: Double = 0.0,
    val shiftSalesCount: Int = 0,
    val shiftTotalSalesUsd: Double = 0.0,
    val shiftTotalSalesBs: Double = 0.0,
    val collectedDivisasUsd: Double = 0.0,
    val collectedBs: Double = 0.0,
    val collectedBsUsdt: Double = 0.0,
    val p2pBsTransferred: Double = 0.0,
    val p2pUsdtReceived: Double = 0.0,
    val p2pAdjustmentUsdt: Double = 0.0,
    val bankAvailableBs: Double = 0.0,
    val bankAvailableUsdt: Double = 0.0,
    val divisasAvailableUsdt: Double = 0.0,
    val totalRealCashUsdt: Double = 0.0
)
