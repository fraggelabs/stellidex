package com.stellidex.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Molnigheten en timme, i åttondelar av himlen (oktas, 0 = klart, 8 = mulet). */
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

    /** SMHI:s prognos täcker inte platsen (den gäller Norden). */
    data object OutOfArea : CloudForecast

    /** Ingen kontakt, och inget sparat för platsen. */
    data object Offline : CloudForecast
}

/**
 * Molnprognos från SMHI (öppna data, CC BY 4.0), modellen snow1g: timme för timme ett par dygn fram,
 * för Norden. Hämtas bara när fotoläget visas. Platsen avrundas till två decimaler (ungefär en
 * kilometer) innan den skickas, och prognosen sparas på telefonen i en timme.
 */
class CloudRepository(context: Context) {

    private val file = File(context.cacheDir, "clouds.json")

    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    suspend fun forecast(latitudeDeg: Double, longitudeDeg: Double): CloudForecast = withContext(Dispatchers.IO) {
        val lat = String.format(Locale.ROOT, "%.2f", latitudeDeg)
        val lon = String.format(Locale.ROOT, "%.2f", longitudeDeg)
        val key = "$lat,$lon"
        val cached = readCache(key)
        if (cached != null && System.currentTimeMillis() - cached.fetchedMillis < MAX_AGE) return@withContext cached

        val request = Request.Builder()
            .url("https://opendata-download-metfcst.smhi.se/api/category/snow1g/version/1/geotype/point/lon/$lon/lat/$lat/data.json")
            .header("User-Agent", USER_AGENT)
            .build()
        try {
            http.newCall(request).execute().use { response ->
                when {
                    response.code == 404 || response.code == 400 -> CloudForecast.OutOfArea
                    !response.isSuccessful -> cached ?: CloudForecast.Offline
                    else -> {
                        val text = response.body.string()
                        val hours = parse(text)
                        if (hours.isEmpty()) {
                            cached ?: CloudForecast.Offline
                        } else {
                            val now = System.currentTimeMillis()
                            runCatching { file.writeText("$key\n$now\n$text") }
                            CloudForecast.Hours(hours, now)
                        }
                    }
                }
            }
        } catch (e: IOException) {
            cached ?: CloudForecast.Offline
        }
    }

    private fun readCache(key: String): CloudForecast.Hours? = runCatching {
        if (!file.exists()) return null
        val lines = file.readText().split('\n', limit = 3)
        if (lines.size < 3 || lines[0] != key) return null
        CloudForecast.Hours(parse(lines[2]), lines[1].toLong())
    }.getOrNull()

    companion object {
        private const val MAX_AGE = 60 * 60_000L
        private const val USER_AGENT = "Stellidex/1.0 (Android stargazing app)"
        private const val MISSING = 9999.0

        /** Läser SMHI:s svar: timeSeries[].time och molnen i data. Saknade värden blir hoppade timmar. */
        internal fun parse(text: String): List<CloudHour> = runCatching {
            val root = Json.parseToJsonElement(text).jsonObject
            root.getValue("timeSeries").jsonArray.mapNotNull { entry ->
                val obj = entry.jsonObject
                val data = obj["data"]?.jsonObject ?: return@mapNotNull null
                fun okta(name: String): Int? = (data[name]?.jsonPrimitive?.doubleOrNull)?.takeIf { it != MISSING }?.toInt()?.coerceIn(0, 8)
                val total = okta("cloud_area_fraction") ?: return@mapNotNull null
                CloudHour(
                    timeMillis = Instant.parse(obj.getValue("time").jsonPrimitive.content).toEpochMilli(),
                    total = total,
                    low = okta("low_type_cloud_area_fraction") ?: 0,
                    medium = okta("medium_type_cloud_area_fraction") ?: 0,
                    high = okta("high_type_cloud_area_fraction") ?: 0,
                )
            }
        }.getOrDefault(emptyList())
    }
}
