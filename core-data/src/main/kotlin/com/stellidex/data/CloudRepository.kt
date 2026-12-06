package com.stellidex.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Molnigheten en timme, i åttondelar av himlen (oktas, 0 = klart, 8 = mulet).
 *
 * [timeMillis] anger slutet av timmen (värdet gäller alltså `[timeMillis - 1 h, timeMillis]`).
 */
data class CloudHour(
    val timeMillis: Long,
    val total: Int,
    val low: Int,
    val medium: Int,
    val high: Int,
)

sealed interface CloudForecast {
    /** Prognos per timme, och när den hämtades. */
    data class Hours(val hours: List<CloudHour>, val fetchedMillis: Long) : CloudForecast

    /** Ingen kontakt, och inget sparat för platsen. */
    data object Offline : CloudForecast
}

/**
 * Molnprognos från MET Norway (Locationforecast 2.0 `complete`, CC BY 4.0): timme för timme två
 * dygn fram för hela världen (MetCoOp MEPS 2,5 km i Norden, ECMWF IFS i resten av världen).
 *
 * Hämtas bara när fotoläget visas eller när notiser är påslagna. Platsen avrundas till två
 * decimaler (ungefär en kilometer) innan den skickas. Svaret sparas lokalt och respekterar MET
 * Norways `Expires`- och `If-Modified-Since`-huvuden.
 */
class CloudRepository(context: Context) {

    private val http: OkHttpClient get() = NetworkClient.shared
    private val file = File(context.cacheDir, "clouds_met.json")

    suspend fun forecast(latitudeDeg: Double, longitudeDeg: Double): CloudForecast = withContext(Dispatchers.IO) {
        val lat = String.format(Locale.ROOT, "%.2f", latitudeDeg)
        val lon = String.format(Locale.ROOT, "%.2f", longitudeDeg)
        val key = "$lat,$lon"
        val now = System.currentTimeMillis()
        val cached = readCache(key)
        if (cached != null && now < cached.expiresMillis) return@withContext cached.forecast

        val request = Request.Builder()
            .url("https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=$lat&lon=$lon")
            .header("User-Agent", USER_AGENT)
            .apply {
                if (cached != null && cached.lastModified.isNotEmpty()) {
                    header("If-Modified-Since", cached.lastModified)
                }
            }
            .build()
        try {
            http.newCall(request).execute().use { response ->
                val expires = parseExpires(response.header("Expires"), now)
                when {
                    response.code == 304 && cached != null -> {
                        val lastMod = response.header("Last-Modified") ?: cached.lastModified
                        writeCache(key, now, expires, lastMod, cached.rawJson)
                        cached.forecast.copy(fetchedMillis = now)
                    }
                    !response.isSuccessful -> cached?.forecast ?: CloudForecast.Offline
                    else -> {
                        val text = NetworkClient.readTextBounded(response.body, MAX_RESPONSE_BYTES)
                        val hours = if (text != null) parse(text) else emptyList()
                        if (text == null || hours.isEmpty()) {
                            cached?.forecast ?: CloudForecast.Offline
                        } else {
                            val lastMod = response.header("Last-Modified").orEmpty()
                            writeCache(key, now, expires, lastMod, text)
                            CloudForecast.Hours(hours, now)
                        }
                    }
                }
            }
        } catch (e: IOException) {
            cached?.forecast ?: CloudForecast.Offline
        }
    }

    private class CachedEntry(
        val forecast: CloudForecast.Hours,
        val expiresMillis: Long,
        val lastModified: String,
        val rawJson: String,
    )

    private fun readCache(key: String): CachedEntry? = runCatching {
        if (!file.exists()) return null
        val lines = file.readText().split('\n', limit = 5)
        if (lines.size < 5 || lines[0] != key) return null
        val fetched = lines[1].toLong()
        val expires = lines[2].toLong()
        val lastModified = lines[3]
        val raw = lines[4]
        val hours = parse(raw)
        if (hours.isEmpty()) return null
        CachedEntry(CloudForecast.Hours(hours, fetched), expires, lastModified, raw)
    }.getOrNull()

    private fun writeCache(key: String, fetched: Long, expires: Long, lastModified: String, rawJson: String) {
        runCatching { NetworkClient.writeTextAtomic(file, "$key\n$fetched\n$expires\n$lastModified\n$rawJson") }
    }

    companion object {
        private const val HOUR = 3_600_000L
        private const val MIN_CACHE_AGE = 30 * 60_000L
        private const val DEFAULT_CACHE_AGE = 60 * 60_000L
        private const val MAX_RESPONSE_BYTES = 2L * 1024 * 1024
        internal const val USER_AGENT = "Stellidex/1.0.0 (+https://github.com/fraggelabs/stellidex)"

        /** Tolkar HTTP `Expires` (RFC 1123) med minst 30 minuters golv, annars 1 timme. */
        internal fun parseExpires(header: String?, nowMillis: Long): Long {
            val parsed = header?.let {
                runCatching { ZonedDateTime.parse(it.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull()
            }
            return maxOf(parsed ?: (nowMillis + DEFAULT_CACHE_AGE), nowMillis + MIN_CACHE_AGE)
        }

        /** Omvandlar molnandel i procent (0–100) till åttondelar (0–8 oktas). */
        internal fun percentToOctas(percent: Double): Int =
            (percent / 100.0 * 8.0).roundToInt().coerceIn(0, 8)

        /**
         * Läser MET Norways GeoJSON-svar (`properties.timeseries[].time` + `data.instant.details`).
         *
         * MET Norway ger timvisa steg de första ~48–60 timmarna och därefter 6-timmarssteg. Här
         * behålls de sammanhängande timvisa stegen så att tidslinjen och nattnotiserna stämmer på
         * timmen. Ögonblicksvärdet kl. T används för timmen `[T, T + 1 h]` (`timeMillis = T + 1 h`).
         */
        internal fun parse(text: String): List<CloudHour> = runCatching {
            val root = Json.parseToJsonElement(text).jsonObject
            val series = root["properties"]?.jsonObject?.get("timeseries")?.jsonArray ?: return emptyList()
            val parsed = mutableListOf<CloudHour>()
            var previousStart: Long? = null
            for (entry in series) {
                val obj = entry.jsonObject
                val startMillis = Instant.parse(obj.getValue("time").jsonPrimitive.content).toEpochMilli()
                val prev = previousStart
                if (prev != null && startMillis - prev > HOUR) break
                val details = obj["data"]?.jsonObject?.get("instant")?.jsonObject?.get("details")?.jsonObject ?: continue
                val totalPct = details["cloud_area_fraction"]?.jsonPrimitive?.doubleOrNull ?: continue
                fun layer(name: String): Int =
                    details[name]?.jsonPrimitive?.doubleOrNull?.let(::percentToOctas) ?: 0
                parsed += CloudHour(
                    timeMillis = startMillis + HOUR,
                    total = percentToOctas(totalPct),
                    low = layer("cloud_area_fraction_low"),
                    medium = layer("cloud_area_fraction_medium"),
                    high = layer("cloud_area_fraction_high"),
                )
                previousStart = startMillis
            }
            parsed
        }.getOrDefault(emptyList())
    }
}
