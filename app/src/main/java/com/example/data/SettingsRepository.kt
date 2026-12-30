package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.dataStore by preferencesDataStore(name = "alionshop_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val STORE_NAME = stringPreferencesKey("store_name")
        val RIF = stringPreferencesKey("rif")
        val ADDRESS = stringPreferencesKey("address")
        val PHONE = stringPreferencesKey("phone")
        val EMAIL = stringPreferencesKey("email")
        val THANK_YOU = stringPreferencesKey("thank_you")
        val FIADO_HOOK = stringPreferencesKey("fiado_hook")
        val LOGO_URI = stringPreferencesKey("logo_uri")
        val BCV_RATE = doublePreferencesKey("bcv_rate")
        val BINANCE_RATE = doublePreferencesKey("binance_rate")
        val DEFAULT_RATE_TYPE = stringPreferencesKey("default_rate_type")
        val LAST_RATE_SYNC = longPreferencesKey("last_rate_sync")
        val DEMO_SEEDED = booleanPreferencesKey("demo_seeded")
        val NEXT_INVOICE_SEQ = intPreferencesKey("next_invoice_seq")
        val NEXT_QUOTE_SEQ = intPreferencesKey("next_quote_seq")
        val CUSTOM_CATEGORIES = stringPreferencesKey("custom_categories")
        val DELIVERY_ZONES = stringPreferencesKey("delivery_zones")
        val BCV_SOURCE = stringPreferencesKey("bcv_source")
        val BINANCE_SOURCE = stringPreferencesKey("binance_source")
        val DIVISA_DISCOUNT_ENABLED = booleanPreferencesKey("divisa_discount_enabled")
        val DIVISA_DISCOUNT_VALUE = doublePreferencesKey("divisa_discount_value")
        val DIVISA_DISCOUNT_IS_PERCENT = booleanPreferencesKey("divisa_discount_is_percent")
        val DIVISA_DISCOUNT_APPLY_MODE = stringPreferencesKey("divisa_discount_apply_mode")
        val DIVISA_DISCOUNT_METHODS = stringPreferencesKey("divisa_discount_methods")
        val FREE_DELIVERY_ENABLED = booleanPreferencesKey("free_delivery_enabled")
        val FREE_DELIVERY_MIN_USD = doublePreferencesKey("free_delivery_min_usd")
        val STANDARD_DELIVERY_COST_USD = doublePreferencesKey("standard_delivery_cost_usd")
    }

    val settingsFlow: Flow<StoreSettings> = context.dataStore.data.map { prefs ->
        val rateTypeName = prefs[Keys.DEFAULT_RATE_TYPE] ?: RateType.BCV.name
        val rawStoreName = prefs[Keys.STORE_NAME]?.trim().orEmpty()
        val normalizedStoreName = when {
            rawStoreName.isEmpty() -> "AlionShop"
            rawStoreName.equals("AlionShop STORE", ignoreCase = true) -> "AlionShop"
            else -> rawStoreName.replace(Regex("\\s+STORE\\b", RegexOption.IGNORE_CASE), "").trim().ifEmpty { "AlionShop" }
        }
        StoreSettings(
            storeName = normalizedStoreName,
            rif = prefs[Keys.RIF] ?: "J-00000000-0",
            address = prefs[Keys.ADDRESS] ?: "Maracaibo, Edo. Zulia, Venezuela",
            phone = prefs[Keys.PHONE]?.trim()?.takeIf { it.isNotBlank() && it != "+58 414 000 0000" } ?: "04142521828",
            email = prefs[Keys.EMAIL]?.trim()?.takeIf { it.isNotBlank() } ?: StoreSettings.DEFAULT_EMAIL,
            thankYouMessage = prefs[Keys.THANK_YOU]
                ?: "¡Gracias por tu compra! Síguenos en @AlionShop y obtén 10% en tu próximo grabado láser.",
            fiadoHookMessage = prefs[Keys.FIADO_HOOK]?.takeIf { it.isNotBlank() }
                ?: StoreSettings.DEFAULT_FIADO_HOOK_MESSAGE,
            logoUri = prefs[Keys.LOGO_URI] ?: "",
            bcvRate = prefs[Keys.BCV_RATE] ?: 52.00,
            binanceRate = prefs[Keys.BINANCE_RATE] ?: 56.50,
            bcvSource = prefs[Keys.BCV_SOURCE] ?: "Manual",
            binanceSource = prefs[Keys.BINANCE_SOURCE] ?: "Manual",
            defaultRateType = runCatching { RateType.valueOf(rateTypeName) }.getOrDefault(RateType.BCV),
            lastRateSyncMillis = prefs[Keys.LAST_RATE_SYNC] ?: 0L,
            demoDataSeeded = prefs[Keys.DEMO_SEEDED] ?: false,
            nextInvoiceSeq = prefs[Keys.NEXT_INVOICE_SEQ] ?: 1,
            customCategories = parseCategories(prefs[Keys.CUSTOM_CATEGORIES]),
            deliveryZones = DeliveryZone.listFromJson(prefs[Keys.DELIVERY_ZONES]),
            freeDeliveryEnabled = prefs[Keys.FREE_DELIVERY_ENABLED] ?: false,
            freeDeliveryMinUsd = prefs[Keys.FREE_DELIVERY_MIN_USD] ?: 100.0,
            standardDeliveryCostUsd = prefs[Keys.STANDARD_DELIVERY_COST_USD] ?: 0.0,
            divisaDiscountEnabled = prefs[Keys.DIVISA_DISCOUNT_ENABLED] ?: false,
            divisaDiscountValue = prefs[Keys.DIVISA_DISCOUNT_VALUE] ?: 0.0,
            divisaDiscountIsPercent = prefs[Keys.DIVISA_DISCOUNT_IS_PERCENT] ?: true,
            divisaDiscountApplyMode = runCatching {
                DivisaDiscountApplyMode.valueOf(prefs[Keys.DIVISA_DISCOUNT_APPLY_MODE] ?: DivisaDiscountApplyMode.MANUAL.name)
            }.getOrDefault(DivisaDiscountApplyMode.MANUAL),
            divisaDiscountMethods = runCatching {
                DivisaDiscountMethods.valueOf(prefs[Keys.DIVISA_DISCOUNT_METHODS] ?: DivisaDiscountMethods.BOTH.name)
            }.getOrDefault(DivisaDiscountMethods.BOTH)
        )
    }

    private fun parseCategories(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return ProductCategories.ALL
        return runCatching {
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).mapNotNull { i ->
                arr.optString(i).trim().takeIf { it.isNotEmpty() }
            }.distinctBy { it.lowercase() }
            if (list.isEmpty()) ProductCategories.ALL else list
        }.getOrDefault(ProductCategories.ALL)
    }

    private fun serializeCategories(categories: List<String>): String {
        val arr = JSONArray()
        categories.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.forEach {
            arr.put(it)
        }
        return arr.toString()
    }

    suspend fun getSettingsOnce(): StoreSettings = settingsFlow.first()

    suspend fun updateBusinessInfo(
        storeName: String,
        rif: String,
        address: String,
        phone: String,
        thankYouMessage: String,
        logoUri: String,
        fiadoHookMessage: String? = null,
        email: String? = null
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.STORE_NAME] = storeName
            prefs[Keys.RIF] = rif
            prefs[Keys.ADDRESS] = address
            prefs[Keys.PHONE] = phone
            if (email != null) {
                prefs[Keys.EMAIL] = email.trim().ifBlank { StoreSettings.DEFAULT_EMAIL }
            }
            prefs[Keys.THANK_YOU] = thankYouMessage
            if (fiadoHookMessage != null) {
                prefs[Keys.FIADO_HOOK] = fiadoHookMessage
            }
            prefs[Keys.LOGO_URI] = logoUri
        }
    }

    suspend fun updateRates(
        bcvRate: Double,
        binanceRate: Double,
        defaultRateType: RateType,
        syncedAtMillis: Long? = null,
        bcvSource: String? = null,
        binanceSource: String? = null
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BCV_RATE] = bcvRate
            prefs[Keys.BINANCE_RATE] = binanceRate
            prefs[Keys.DEFAULT_RATE_TYPE] = defaultRateType.name
            if (syncedAtMillis != null) {
                prefs[Keys.LAST_RATE_SYNC] = syncedAtMillis
            }
            if (bcvSource != null) prefs[Keys.BCV_SOURCE] = bcvSource
            if (binanceSource != null) prefs[Keys.BINANCE_SOURCE] = binanceSource
        }
    }

    suspend fun setDefaultRateType(type: RateType) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_RATE_TYPE] = type.name
        }
    }

    suspend fun markDemoSeeded(nextSeq: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEMO_SEEDED] = true
            prefs[Keys.NEXT_INVOICE_SEQ] = nextSeq
        }
    }

    suspend fun consumeNextInvoiceNumber(): String {
        var assigned = 1
        context.dataStore.edit { prefs ->
            assigned = prefs[Keys.NEXT_INVOICE_SEQ] ?: 1
            prefs[Keys.NEXT_INVOICE_SEQ] = assigned + 1
        }
        return "#${assigned.toString().padStart(4, '0')}"
    }

    suspend fun consumeNextQuoteNumber(): String {
        var assigned = 1
        context.dataStore.edit { prefs ->
            assigned = prefs[Keys.NEXT_QUOTE_SEQ] ?: 1
            prefs[Keys.NEXT_QUOTE_SEQ] = assigned + 1
        }
        return "COT-${assigned.toString().padStart(4, '0')}"
    }

    suspend fun resetSequence(nextSeq: Int = 1) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NEXT_INVOICE_SEQ] = nextSeq
            prefs[Keys.NEXT_QUOTE_SEQ] = 1
        }
    }

    suspend fun saveCategories(categories: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_CATEGORIES] = serializeCategories(categories)
        }
    }

    suspend fun saveDeliveryZones(zones: List<DeliveryZone>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DELIVERY_ZONES] = DeliveryZone.listToJson(zones)
        }
    }

    suspend fun updateDeliveryConfig(
        freeDeliveryEnabled: Boolean,
        freeDeliveryMinUsd: Double,
        standardDeliveryCostUsd: Double
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FREE_DELIVERY_ENABLED] = freeDeliveryEnabled
            prefs[Keys.FREE_DELIVERY_MIN_USD] = freeDeliveryMinUsd.coerceAtLeast(0.0)
            prefs[Keys.STANDARD_DELIVERY_COST_USD] = standardDeliveryCostUsd.coerceAtLeast(0.0)
        }
    }

    suspend fun updateDivisaDiscountConfig(
        enabled: Boolean,
        value: Double,
        isPercent: Boolean,
        applyMode: DivisaDiscountApplyMode,
        methods: DivisaDiscountMethods
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DIVISA_DISCOUNT_ENABLED] = enabled
            prefs[Keys.DIVISA_DISCOUNT_VALUE] = value.coerceAtLeast(0.0)
            prefs[Keys.DIVISA_DISCOUNT_IS_PERCENT] = isPercent
            prefs[Keys.DIVISA_DISCOUNT_APPLY_MODE] = applyMode.name
            prefs[Keys.DIVISA_DISCOUNT_METHODS] = methods.name
        }
    }

    suspend fun restoreSettings(settings: StoreSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.STORE_NAME] = settings.storeName
            prefs[Keys.RIF] = settings.rif
            prefs[Keys.ADDRESS] = settings.address
            prefs[Keys.PHONE] = settings.phone
            prefs[Keys.EMAIL] = settings.email.trim().ifBlank { StoreSettings.DEFAULT_EMAIL }
            prefs[Keys.THANK_YOU] = settings.thankYouMessage
            prefs[Keys.FIADO_HOOK] = settings.fiadoHookMessage
            prefs[Keys.LOGO_URI] = settings.logoUri
            prefs[Keys.BCV_RATE] = settings.bcvRate
            prefs[Keys.BINANCE_RATE] = settings.binanceRate
            prefs[Keys.BCV_SOURCE] = settings.bcvSource
            prefs[Keys.BINANCE_SOURCE] = settings.binanceSource
            prefs[Keys.DEFAULT_RATE_TYPE] = settings.defaultRateType.name
            prefs[Keys.LAST_RATE_SYNC] = settings.lastRateSyncMillis
            prefs[Keys.DEMO_SEEDED] = true
            prefs[Keys.NEXT_INVOICE_SEQ] = settings.nextInvoiceSeq
            prefs[Keys.CUSTOM_CATEGORIES] = serializeCategories(settings.customCategories)
            prefs[Keys.DELIVERY_ZONES] = DeliveryZone.listToJson(settings.deliveryZones)
            prefs[Keys.FREE_DELIVERY_ENABLED] = settings.freeDeliveryEnabled
            prefs[Keys.FREE_DELIVERY_MIN_USD] = settings.freeDeliveryMinUsd
            prefs[Keys.STANDARD_DELIVERY_COST_USD] = settings.standardDeliveryCostUsd
            prefs[Keys.DIVISA_DISCOUNT_ENABLED] = settings.divisaDiscountEnabled
            prefs[Keys.DIVISA_DISCOUNT_VALUE] = settings.divisaDiscountValue
            prefs[Keys.DIVISA_DISCOUNT_IS_PERCENT] = settings.divisaDiscountIsPercent
            prefs[Keys.DIVISA_DISCOUNT_APPLY_MODE] = settings.divisaDiscountApplyMode.name
            prefs[Keys.DIVISA_DISCOUNT_METHODS] = settings.divisaDiscountMethods.name
        }
    }
}
