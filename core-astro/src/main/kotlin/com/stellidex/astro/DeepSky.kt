package com.stellidex.astro

/** Vad för slags objekt utanför solsystemet. */
enum class DeepSkyType { GALAXY, NEBULA, CLUSTER }

/** Ett objekt i Messier-katalogen. */
data class DeepSkyObject(
    /** "M31". */
    val id: String,
    val type: DeepSkyType,
    val raDeg: Double,
    val decDeg: Double,
    /** Visuell magnitud; [UNKNOWN_MAGNITUDE] om den saknas. */
    val magnitude: Double,
    /** Största utsträckning på himlen i bågminuter (0 om okänd). */
    val sizeArcmin: Double,
    /** Stjärnbildens förkortning (IAU), till exempel "AND". */
    val constellation: String,
    /** Avstånd i ljusår, eller NaN om det saknas. */
    val distanceLightYears: Double = Double.NaN,
) {
    /** Nyckeln i namnlistorna, till exempel "dso:m31". */
    val nameId: String get() = "dso:" + id.lowercase()

    companion object {
        const val UNKNOWN_MAGNITUDE = 99.0
    }
}

object DeepSkyCatalog {
    /** Läser messier.tsv: id, typ, RA, Dec, magnitud, storlek, stjärnbild, avstånd. Rader med # hoppas över. */
    fun parse(text: String): List<DeepSkyObject> = text.lineSequence()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { line ->
            val f = line.split('\t')
            DeepSkyObject(
                f[0], DeepSkyType.valueOf(f[1]), f[2].toDouble(), f[3].toDouble(), f[4].toDouble(), f[5].toDouble(), f[6],
                distanceLightYears = f.getOrNull(7)?.toDoubleOrNull() ?: Double.NaN,
            )
        }
        .toList()
}

/** Ett objekt som står bra till under natten. */
data class Target(
    val obj: DeepSkyObject,
    val peakMillis: Long,
    val peakAltitudeDeg: Double,
    val peakAzimuthDeg: Double,
    /** Höjden genom nattens mörka del, jämnt fördelad från [TargetNight.window]s början till slut. */
    val altitudes: FloatArray,
    /** Månen är uppe och mer än halv när objektet står som bäst. */
    val moonInTheWay: Boolean,
)

/** Nattens mål och den tid de räknats över. */
data class TargetNight(val window: TimeWindow, val targets: List<Target>, val dark: Boolean)

object TargetPlanner {

    /** Lägre än så här är luften för tjock och ljusföroreningarna för starka för att det ska löna sig. */
    const val MIN_ALTITUDE_DEG = 30.0

    private const val STEP_MILLIS = 10 * 60_000L

    /**
     * Messier-objekt som når minst [MIN_ALTITUDE_DEG] under nattens mörka del. Ljusa nätter, utan
     * astronomiskt mörker, räknas över de mörkaste tre timmarna.
     *
     * Ordningen: högt och ljusstarkt först – en grad högre väger lika mycket som en sjättedels magnitud.
     */
    fun tonight(plan: NightPlan, location: GeoLocation, catalog: List<DeepSkyObject>): TargetNight {
        val window = plan.darkWindow ?: TimeWindow(plan.darkestMillis - 90 * 60_000L, plan.darkestMillis + 90 * 60_000L)
        val times = generateSequence(window.startMillis) { it + STEP_MILLIS }.takeWhile { it <= window.endMillis }.toList()
        val frames = times.map { SkyCalculator.skyFrame(it, location) }
        val moonIsBright = plan.moonIllumination > 0.5

        val targets = catalog.mapNotNull { obj ->
            val altitudes = FloatArray(times.size)
            var peak = -90.0
            var peakIndex = 0
            var peakAz = 0.0
            frames.forEachIndexed { i, frame ->
                val h = frame.horizontal(obj.raDeg, obj.decDeg)
                altitudes[i] = h.altitudeDeg.toFloat()
                if (h.altitudeDeg > peak) { peak = h.altitudeDeg; peakIndex = i; peakAz = h.azimuthDeg }
            }
            if (peak < MIN_ALTITUDE_DEG) return@mapNotNull null
            val peakTime = times[peakIndex]
            val moonUp = plan.samples.minByOrNull { kotlin.math.abs(it.timeMillis - peakTime) }?.moonUp == true
            Target(obj, peakTime, peak, peakAz, altitudes, moonInTheWay = moonIsBright && moonUp)
        }.sortedByDescending { it.peakAltitudeDeg - 6.0 * it.obj.magnitude.coerceAtMost(12.0) }

        return TargetNight(window, targets, dark = plan.darkWindow != null)
    }
}
