package com.stellidex.data

import android.content.Context
import com.stellidex.astro.KpPeriod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Kp-prognosen och när den hämtades, eller null om den aldrig gått att hämta. */
data class KpForecast(val periods: List<KpPeriod>, val fetchedMillis: Long)

/**
 * Rymdvädret från NOAA:s Space Weather Prediction Center: Kp-index i tretimmarsperioder, de senaste
 * dagarna uppmätt och tre dygn fram som prognos. Amerikansk myndighetsdata, fri att använda.
 * Inget om användaren skickas med – samma fil för alla. Sparas på telefonen i en timme.
 */
class SpaceWeatherRepository(context: Context) {

    private val http: OkHttpClient get() = NetworkClient.shared
    private val file = File(context.cacheDir, "kp.json")

    suspend fun kp(): KpForecast? = withContext(Dispatchers.IO) {
        val cached = readCache()
        if (cached != null && System.currentTimeMillis() - cached.fetchedMillis < MAX_AGE) return@withContext cached
        val request = Request.Builder()
            .url("https://services.swpc.noaa.gov/products/noaa-planetary-k-index-forecast.json")
            .header("User-Agent", USER_AGENT)
            .build()
        try {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use cached
                val text = NetworkClient.readTextBounded(response.body, MAX_RESPONSE_BYTES) ?: return@use cached
                val periods = parse(text)
                if (periods.isEmpty()) return@use cached
                val now = System.currentTimeMillis()
                runCatching { NetworkClient.writeTextAtomic(file, "$now\n$text") }
                KpForecast(periods, now)
            }
        } catch (e: IOException) {
            cached
        }
    }

    private fun readCache(): KpForecast? = runCatching {
        if (!file.exists()) return null
        val lines = file.readText().split('\n', limit = 2)
        KpForecast(parse(lines[1]), lines[0].toLong())
    }.getOrNull()

    companion object {
        private const val MAX_AGE = 60 * 60_000L
        private const val MAX_RESPONSE_BYTES = 1L * 1024 * 1024
        private const val USER_AGENT = "Stellidex/1.0.0 (+https://github.com/fraggelabs/stellidex)"

        /**
         * Två format förekommer: en lista med objekt ({"time_tag", "kp", "observed"}) eller, äldre, en
         * lista med rader där första raden är rubriker. Båda läses.
         */
        internal fun parse(text: String): List<KpPeriod> = runCatching {
            val rows = Json.parseToJsonElement(text).jsonArray
            if (rows.isEmpty()) return emptyList()
            if (rows.first() is JsonObject) {
                rows.mapNotNull { row ->
                    val obj = row as? JsonObject ?: return@mapNotNull null
                    val time = obj["time_tag"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val kp = obj["kp"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                    val observed = obj["observed"]?.jsonPrimitive?.content == "observed"
                    KpPeriod(utc(time), kp, observed)
                }
            } else {
                val header = (rows.first() as JsonArray).map { it.jsonPrimitive.content }
                val timeCol = header.indexOf("time_tag")
                val kpCol = header.indexOf("kp")
                val obsCol = header.indexOf("observed")
                rows.drop(1).mapNotNull { row ->
                    val r = row as? JsonArray ?: return@mapNotNull null
                    val kp = r.getOrNull(kpCol)?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
                    KpPeriod(utc(r[timeCol].jsonPrimitive.content), kp, r.getOrNull(obsCol)?.jsonPrimitive?.content == "observed")
                }
            }
        }.getOrDefault(emptyList())

        private fun utc(tag: String): Long =
            LocalDateTime.parse(tag.trim().replace(' ', 'T')).toInstant(ZoneOffset.UTC).toEpochMilli()
    }
}
