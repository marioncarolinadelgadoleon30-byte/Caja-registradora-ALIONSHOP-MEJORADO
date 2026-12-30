package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class RateFetchResult(
    val bcvRate: Double?,
    val binanceRate: Double?,
    val bcvSource: String? = null,
    val binanceSource: String? = null,
    val errorMessage: String? = null
)

class RateService {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun fetchLiveRates(): RateFetchResult = withContext(Dispatchers.IO) {
        val bcvResult = fetchBcvWithFallback()
        val binanceResult = fetchBinanceP2pWithFallback()

        if (bcvResult == null && binanceResult == null) {
            RateFetchResult(
                bcvRate = null,
                binanceRate = null,
                errorMessage = "Sin conexión o fuentes de tasa no disponibles. Puedes ajustarlas manualmente."
            )
        } else {
            RateFetchResult(
                bcvRate = bcvResult?.first,
                binanceRate = binanceResult?.first,
                bcvSource = bcvResult?.second,
                binanceSource = binanceResult?.second,
                errorMessage = null
            )
        }
    }

    private fun fetchBcvWithFallback(): Pair<Double, String>? {
        fetchDolarApiPromedio("https://ve.dolarapi.com/v1/dolares/oficial")?.let {
            return it to "DolarApi BCV"
        }
        fetchPyDolarBcv()?.let {
            return it to "PyDolarVE BCV"
        }
        fetchOpenErApiVes()?.let {
            return it to "OpenER Oficial"
        }
        return null
    }

    private fun fetchBinanceP2pWithFallback(): Pair<Double, String>? {
        fetchBinanceP2pMedian("BUY")?.let {
            return it to "Binance P2P"
        }
        fetchDolarApiPromedio("https://ve.dolarapi.com/v1/dolares/paralelo")?.let {
            return it to "DolarApi Paralelo"
        }
        return null
    }

    private fun fetchBinanceP2pMedian(tradeType: String): Double? {
        return try {
            val payload = JSONObject().apply {
                put("asset", "USDT")
                put("fiat", "VES")
                put("merchantCheck", false)
                put("page", 1)
                put("payTypes", JSONArray())
                put("publisherType", JSONObject.NULL)
                put("rows", 10)
                put("tradeType", tradeType)
            }
            val request = Request.Builder()
                .url("https://p2p.binance.com/bapi/c2c/v2/friendly/c2c/adv/search")
                .header("Accept", "application/json")
                .header("User-Agent", "Mozilla/5.0 (Android) AlionShopStorePOS")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val root = JSONObject(body)
                val data = root.optJSONArray("data") ?: return null
                val prices = mutableListOf<Double>()
                for (i in 0 until data.length()) {
                    val adv = data.optJSONObject(i)?.optJSONObject("adv") ?: continue
                    val price = adv.optString("price").toDoubleOrNull()
                    if (price != null && price > 1.0) prices.add(price)
                }
                if (prices.isEmpty()) return null
                val sample = prices.take(7).sorted()
                val mid = sample.size / 2
                if (sample.size % 2 == 1) sample[mid] else (sample[mid - 1] + sample[mid]) / 2.0
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchDolarApiPromedio(url: String): Double? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val json = JSONObject(body)
                val promedio = json.optDouble("promedio", Double.NaN)
                if (!promedio.isNaN() && promedio > 0.0) {
                    promedio
                } else {
                    val venta = json.optDouble("venta", Double.NaN)
                    if (!venta.isNaN() && venta > 0.0) venta else null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchPyDolarBcv(): Double? {
        return try {
            val request = Request.Builder()
                .url("https://pydolarve.org/api/v1/dollar?page=bcv")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val root = JSONObject(body)
                val monitors = root.optJSONObject("monitors") ?: return null
                val usd = monitors.optJSONObject("usd") ?: return null
                val price = usd.optDouble("price", Double.NaN)
                if (!price.isNaN() && price > 0.0) price else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchOpenErApiVes(): Double? {
        return try {
            val request = Request.Builder()
                .url("https://open.er-api.com/v6/latest/USD")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val rates = JSONObject(body).optJSONObject("rates") ?: return null
                val ves = rates.optDouble("VES", Double.NaN)
                if (!ves.isNaN() && ves > 0.0) ves else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
