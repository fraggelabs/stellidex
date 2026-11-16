package com.stellidex.astro

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/** Kp-index för en tretimmarsperiod (NOAA:s prognos eller uppmätt). */
data class KpPeriod(val startMillis: Long, val kp: Double, val observed: Boolean) {
    val endMillis: Long get() = startMillis + 3 * 3_600_000L
}

/** Hur troligt det är att se norrsken. */
enum class AuroraChance { GOOD, POSSIBLE, SLIM, UNLIKELY }

/** Norrskenet en natt: det högsta Kp-värdet medan det är mörkt, och vad det betyder här. */
data class AuroraNight(
    val date: LocalDate,
    /** Den mörka delen av natten (solen under −10°), eller null om det aldrig blir mörkt nog. */
    val dark: TimeWindow?,
    /** Högsta Kp under den mörka tiden, eller null om prognosen inte räcker dit. */
    val maxKp: Double?,
    val peakMillis: Long?,
    val chance: AuroraChance?,
)

/**
 * Norrsken från Kp-index. Norrskensovalen ligger runt den geomagnetiska polen och växer söderut när
 * Kp stiger, ungefär 2,6 grader per Kp-steg. Regeln nedan är anpassad efter de vanliga tumreglerna
 * för Sverige (Kiruna Kp 1, Umeå Kp 2–3, Stockholm Kp 4, Malmö Kp 5) och gäller norrsken lågt mot
 * polen; rakt ovanför behövs ungefär två steg till.
 */
object Aurora {

    /** Den geomagnetiska nordpolen (dipolen i IGRF-14, 2025). */
    private const val POLE_LAT = 80.8
    private const val POLE_LON = -72.6

    /** Geomagnetisk latitud, grader (negativ på södra halvklotet). */
    fun geomagneticLatitude(location: GeoLocation): Double {
        val lat = Math.toRadians(location.latitudeDeg)
        val poleLat = Math.toRadians(POLE_LAT)
        val dLon = Math.toRadians(location.longitudeDeg - POLE_LON)
        val s = sin(lat) * sin(poleLat) + cos(lat) * cos(poleLat) * cos(dLon)
        return Math.toDegrees(asin(s.coerceIn(-1.0, 1.0)))
    }

    /** Kp som behövs för att se norrsken lågt mot polen härifrån (0–9, helt steg). */
    fun kpNeeded(location: GeoLocation): Double =
        Math.round(((68.2 - abs(geomagneticLatitude(location))) / 2.6).coerceIn(0.0, 9.0)).toDouble()

    fun chance(kp: Double, needed: Double): AuroraChance = when {
        kp >= needed + 1.5 -> AuroraChance.GOOD
        kp >= needed -> AuroraChance.POSSIBLE
        kp >= needed - 1.0 -> AuroraChance.SLIM
        else -> AuroraChance.UNLIKELY
    }

    /** Nätterna från [tonight] och [count] nätter fram, med prognosens högsta Kp medan det är mörkt. */
    fun nights(periods: List<KpPeriod>, location: GeoLocation, tonight: LocalDate, count: Int = 3): List<AuroraNight> {
        val needed = kpNeeded(location)
        return (0 until count).map { i ->
            val date = tonight.plusDays(i.toLong())
            val plan = NightPlanner.plan(date, location)
            val darkSamples = plan.samples.filter { it.sunAltitudeDeg < DARK_SUN_ALTITUDE_DEG }
            val dark = if (darkSamples.isEmpty()) null else TimeWindow(darkSamples.first().timeMillis, darkSamples.last().timeMillis)
            val during = if (dark == null) emptyList() else periods.filter { it.endMillis > dark.startMillis && it.startMillis < dark.endMillis }
            val peak = during.maxByOrNull { it.kp }
            AuroraNight(
                date = date,
                dark = dark,
                maxKp = peak?.kp,
                peakMillis = if (peak != null && dark != null) maxOf(peak.startMillis, dark.startMillis) else null,
                chance = peak?.let { chance(it.kp, needed) },
            )
        }
    }

    /** Norrsken syns först när himlen är mörk nog; ett starkt redan i den nautiska skymningen. */
    const val DARK_SUN_ALTITUDE_DEG = -10.0
}
