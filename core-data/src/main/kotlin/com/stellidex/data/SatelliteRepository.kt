package com.stellidex.data

import android.content.Context
import com.stellidex.astro.OrbitalElements
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

/** De satellitgrupper appen kan visa. */
enum class SatelliteGroup(
    internal val fileName: String,
    internal val query: String,
    /** Hur gamla banelementen får bli innan de hämtas på nytt. */
    internal val maxAgeMillis: Long,
) {
    ISS("iss.csv", "CATNR=25544", 12 * HOUR),
    STARLINK("starlink.csv", "GROUP=starlink", 8 * HOUR),
}

/**
 * Satelliternas banelement från CelesTrak (celestrak.org), sparade på telefonen.
 *
 * - Inget hämtas vid start: appen ritar direkt med det som finns sparat, och hämtar bara en grupp
 *   som faktiskt visas och vars data är för gammal (ISS efter 12 h, Starlink efter 8 h).
 *   CelesTrak uppdaterar högst varannan timme och ber appar att inte fråga oftare än så.
 * - Starlink (~10 000 satelliter, ett par MB) hämtas bara om det lagret är påslaget.
 * - Går hämtningen fel behålls det sparade, och appen väntar en timme innan den försöker igen.
 * - Banelement äldre än två veckor räknas inte längre som pålitliga och visas inte.
 * - Inget om användaren skickas med – inte plats, inte något id. Bara appens namn.
 */
class SatelliteRepository(context: Context, private val scope: CoroutineScope) {

    private val directory = File(context.filesDir, "satellites")
    private val flows = SatelliteGroup.entries.associateWith { MutableStateFlow<List<OrbitalElements>>(emptyList()) }
    private val lastAttempt = HashMap<SatelliteGroup, Long>()
    private val loaded = HashSet<SatelliteGroup>()

    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun elements(group: SatelliteGroup): StateFlow<List<OrbitalElements>> = flows.getValue(group)

    /**
     * Ser till att [group] finns: läser in det sparade första gången och hämtar nytt om det är för
     * gammalt. Anropas när gruppen ska visas; gör inget om allt redan är färskt.
     */
    @Synchronized
    fun ensure(group: SatelliteGroup) {
        val now = System.currentTimeMillis()
        val file = File(directory, group.fileName)
        if (group !in loaded) {
            loaded += group
            scope.launch(Dispatchers.IO) { if (file.exists()) publish(group, file.readText()) }
        }
        val fresh = file.exists() && now - file.lastModified() < group.maxAgeMillis
        val triedRecently = now - (lastAttempt[group] ?: 0L) < RETRY_AFTER_FAILURE
        if (fresh || triedRecently) return
        lastAttempt[group] = now
        scope.launch { download(group, file) }
    }

    /**
     * För bakgrundsjobb och fotoläget: banelementen för [group], hämtade på nytt först om de sparade
     * är för gamla. Går hämtningen inte blir det de sparade (eller inga).
     */
    suspend fun load(group: SatelliteGroup): List<OrbitalElements> = withContext(Dispatchers.IO) {
        val file = File(directory, group.fileName)
        val now = System.currentTimeMillis()
        val fresh = file.exists() && now - file.lastModified() < group.maxAgeMillis
        if (!fresh && now - (lastAttempt[group] ?: 0L) >= RETRY_AFTER_FAILURE) {
            lastAttempt[group] = now
            download(group, file)
        }
        if (file.exists()) usable(runCatching { parseCsv(file.readText()) }.getOrDefault(emptyList())) else emptyList()
    }

    private suspend fun download(group: SatelliteGroup, file: File) = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://celestrak.org/NORAD/elements/gp.php?${group.query}&FORMAT=csv")
                .header("User-Agent", USER_AGENT)
                .build()
            val text = http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code}" }
                response.body.string()
            }
            val parsed = parseCsv(text)
            check(parsed.isNotEmpty()) { "inga banelement" }
            directory.mkdirs()
            // Skriv först till en tillfällig fil, så att en avbruten hämtning aldrig förstör det sparade.
            val temporary = File(directory, group.fileName + ".tmp")
            temporary.writeText(text)
            temporary.renameTo(file)
            flows.getValue(group).value = usable(parsed)
        }
    }

    private fun publish(group: SatelliteGroup, text: String) {
        flows.getValue(group).value = usable(runCatching { parseCsv(text) }.getOrDefault(emptyList()))
    }

    private fun usable(all: List<OrbitalElements>): List<OrbitalElements> {
        val now = System.currentTimeMillis()
        return all.filter { now - it.epochMillis < MAX_ELEMENT_AGE }
    }

    companion object {
        private const val RETRY_AFTER_FAILURE = HOUR
        private const val MAX_ELEMENT_AGE = 14 * 24 * HOUR
        private const val USER_AGENT = "Stellidex/1.0 (Android stargazing app)"

        /**
         * CelesTrak:s CSV-format (OMM): en rubrikrad och en rad per satellit. Kolumnerna läses efter
         * namn, så att en ny eller flyttad kolumn inte gör något.
         */
        fun parseCsv(text: String): List<OrbitalElements> {
            val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            if (lines.isEmpty()) return emptyList()
            val header = lines.first().split(',').map { it.trim().uppercase() }
            fun column(name: String) = header.indexOf(name).also { require(it >= 0) { "saknar $name" } }
            val name = column("OBJECT_NAME")
            val epoch = column("EPOCH")
            val meanMotion = column("MEAN_MOTION")
            val eccentricity = column("ECCENTRICITY")
            val inclination = column("INCLINATION")
            val raan = column("RA_OF_ASC_NODE")
            val argPerigee = column("ARG_OF_PERICENTER")
            val meanAnomaly = column("MEAN_ANOMALY")
            val norad = column("NORAD_CAT_ID")
            val bstar = column("BSTAR")
            return lines.drop(1).mapNotNull { line ->
                val f = line.split(',')
                if (f.size < header.size) return@mapNotNull null
                runCatching {
                    OrbitalElements(
                        name = f[name].trim(),
                        noradId = f[norad].trim().toInt(),
                        epochMillis = LocalDateTime.parse(f[epoch].trim()).toInstant(ZoneOffset.UTC).toEpochMilli(),
                        meanMotionRevPerDay = f[meanMotion].trim().toDouble(),
                        eccentricity = f[eccentricity].trim().toDouble(),
                        inclinationDeg = f[inclination].trim().toDouble(),
                        raanDeg = f[raan].trim().toDouble(),
                        argPerigeeDeg = f[argPerigee].trim().toDouble(),
                        meanAnomalyDeg = f[meanAnomaly].trim().toDouble(),
                        bstar = f[bstar].trim().toDouble(),
                    )
                }.getOrNull()
            }
        }
    }
}

private const val HOUR = 60 * 60 * 1000L
