package com.stellidex.astro

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.EquatorEpoch
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Refraction
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.equator
import io.github.cosinekitty.astronomy.horizon
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Ett tidsintervall i millisekunder sedan 1970 (UTC). */
data class TimeWindow(val startMillis: Long, val endMillis: Long) {
    val durationMillis: Long get() = endMillis - startMillis
}

/** Hur mörkt det är: solens höjd under horisonten, enligt de vanliga gränserna. */
enum class Darkness { DAY, CIVIL, NAUTICAL, ASTRONOMICAL, DARK }

/** Ett ögonblick under natten, för att rita nattens tidslinje. */
data class NightSample(
    val timeMillis: Long,
    val sunAltitudeDeg: Double,
    val moonAltitudeDeg: Double,
) {
    val darkness: Darkness
        get() = when {
            sunAltitudeDeg > SUNSET_ALTITUDE_DEG -> Darkness.DAY
            sunAltitudeDeg > -6.0 -> Darkness.CIVIL
            sunAltitudeDeg > -12.0 -> Darkness.NAUTICAL
            sunAltitudeDeg > -18.0 -> Darkness.ASTRONOMICAL
            else -> Darkness.DARK
        }
    val moonUp: Boolean get() = moonAltitudeDeg > MOONRISE_ALTITUDE_DEG
}

/** Vilken del av Vintergatan som är värd att fotografera. */
enum class MilkyWayPart { CORE, CYGNUS }

/** När en del av Vintergatan står som högst under nattens mörka del. */
data class MilkyWayView(
    val part: MilkyWayPart,
    val peakMillis: Long,
    val altitudeDeg: Double,
    val azimuthDeg: Double,
)

/**
 * En natts förutsättningar för att fotografera himlen, från platsens middag till nästa.
 * Tider som inte inträffar (ljusa nätter, månen som inte går ner) är null.
 */
data class NightPlan(
    val date: LocalDate,
    val startMillis: Long,
    val endMillis: Long,
    val sunsetMillis: Long?,
    val sunriseMillis: Long?,
    val civilDuskMillis: Long?,
    val nauticalDuskMillis: Long?,
    val astronomicalDuskMillis: Long?,
    val astronomicalDawnMillis: Long?,
    val nauticalDawnMillis: Long?,
    val civilDawnMillis: Long?,
    /** Var tionde minut, för tidslinjen. */
    val samples: List<NightSample>,
    /** Solens lägsta höjd och när – så att en ljus natt kan beskrivas. */
    val darkestMillis: Long,
    val darkestSunAltitudeDeg: Double,
    val moonRiseMillis: Long?,
    val moonSetMillis: Long?,
    /** Månens belysta andel mitt i natten, 0–1. */
    val moonIllumination: Double,
    /** Månens fasvinkel 0–360° (0 = ny, 180 = full). */
    val moonPhaseDeg: Double,
    /** Astronomiskt mörkt (solen under −18°). */
    val darkWindow: TimeWindow?,
    /** Astronomiskt mörkt och utan störande måne: nattens svar. Det längsta sammanhängande. */
    val bestWindow: TimeWindow?,
    val milkyWay: MilkyWayView?,
)

/**
 * Räknar ut en natt för fotografering: skymningar, månen, det bästa mörka fönstret och Vintergatan.
 *
 * Solens och månens höjd räknas varannan minut och passagerna interpoleras fram. Det är enkelt,
 * noggrant nog (under en minut) och hanterar ljusa nätter av sig själv: en gräns som solen aldrig
 * passerar ger ingen tid.
 */
object NightPlanner {

    /** Gränsen för solnedgång: solens mitt, utan ljusbrytning, enligt den vanliga konventionen. */
    private const val STEP_MILLIS = 2 * 60_000L
    private const val SAMPLE_EVERY = 5 // tidslinjen: var femte = var tionde minut

    /** Månen räknas inte som störande när mindre än så här av den är belyst. */
    const val FAINT_MOON = 0.25

    /** Vintergatans kärna visas bara om den kommer högre än så här. */
    const val CORE_MIN_ALTITUDE_DEG = 10.0

    // Två punkter i Vintergatan (J2000): kärnan i Skytten och den ljusa delen i Svanen.
    private const val CORE_RA = 266.405
    private const val CORE_DEC = -28.936
    private const val CYGNUS_RA = 305.0
    private const val CYGNUS_DEC = 40.0

    /**
     * Natten som börjar på eftermiddagen [date], på platsen. Den räknas från platsens sanna middag
     * (efter longituden, inte telefonens tidszon), så att den alltid täcker hela natten där – även
     * om telefonen står i en annan tidszon.
     */
    fun plan(date: LocalDate, location: GeoLocation): NightPlan {
        val start = solarNoon(date, location)
        val end = start + DAY_MILLIS
        val observer = Observer(location.latitudeDeg, location.longitudeDeg, location.heightMeters)

        val times = ArrayList<Long>()
        val sun = ArrayList<Double>()
        val moon = ArrayList<Double>()
        var t = start
        while (t <= end) {
            val time = Time.fromMillisecondsSince1970(t)
            times += t
            sun += altitude(Body.Sun, time, observer)
            moon += altitude(Body.Moon, time, observer)
            t += STEP_MILLIS
        }

        fun falling(values: List<Double>, level: Double): Long? = crossing(times, values, level, down = true)
        fun rising(values: List<Double>, level: Double): Long? = crossing(times, values, level, down = false)

        val darkest = sun.indices.minBy { sun[it] }
        val dark = window(times) { sun[it] < -18.0 }
        val best = window(times) { i ->
            sun[i] < -18.0 && (moon[i] <= MOONRISE_ALTITUDE_DEG || illumination(times[i]) < FAINT_MOON)
        }

        val middle = times[darkest]
        val light = SkyCalculator.solarSystem(middle, location).first { it.body == SolarBody.MOON }

        val samples = times.indices.filter { it % SAMPLE_EVERY == 0 }.map { NightSample(times[it], sun[it], moon[it]) }

        return NightPlan(
            date = date,
            startMillis = start,
            endMillis = end,
            sunsetMillis = falling(sun, SUNSET_ALTITUDE_DEG),
            sunriseMillis = rising(sun, SUNSET_ALTITUDE_DEG),
            civilDuskMillis = falling(sun, -6.0),
            nauticalDuskMillis = falling(sun, -12.0),
            astronomicalDuskMillis = falling(sun, -18.0),
            astronomicalDawnMillis = rising(sun, -18.0),
            nauticalDawnMillis = rising(sun, -12.0),
            civilDawnMillis = rising(sun, -6.0),
            samples = samples,
            darkestMillis = middle,
            darkestSunAltitudeDeg = sun[darkest],
            moonRiseMillis = rising(moon, MOONRISE_ALTITUDE_DEG),
            moonSetMillis = falling(moon, MOONRISE_ALTITUDE_DEG),
            moonIllumination = light.illuminatedFraction,
            moonPhaseDeg = light.moonPhaseAngleDeg ?: 0.0,
            darkWindow = dark,
            bestWindow = best,
            milkyWay = milkyWay(best ?: dark, location),
        )
    }

    /**
     * Första natten från och med [from] där det blir astronomiskt mörkt, inom [maxDays] dagar.
     * null om det inte blir mörkt alls inom tiden (eller aldrig, nära polerna på sommaren).
     */
    fun nextAstronomicalNight(from: LocalDate, location: GeoLocation, maxDays: Int = 120): LocalDate? {
        val observer = Observer(location.latitudeDeg, location.longitudeDeg, location.heightMeters)
        for (day in 0..maxDays) {
            val date = from.plusDays(day.toLong())
            // Glesa steg över natten (middag till middag) räcker för att se om solen når −18°.
            val start = solarNoon(date, location)
            val lowest = (0..48).minOf { step ->
                altitude(Body.Sun, Time.fromMillisecondsSince1970(start + step * 30 * 60_000L), observer)
            }
            if (lowest < -18.0) return date
        }
        return null
    }

    /** Natten som pågår just nu på platsen, eller börjar i eftermiddag (efter platsens middag). */
    fun tonight(nowMillis: Long, location: GeoLocation): LocalDate {
        val solar = Instant.ofEpochMilli(nowMillis + (location.longitudeDeg / 15.0 * 3_600_000).toLong()).atOffset(ZoneOffset.UTC)
        return if (solar.hour < 12) solar.toLocalDate().minusDays(1) else solar.toLocalDate()
    }

    /** Platsens ungefärliga sanna middag ett visst datum (medelsoltid efter longituden). */
    private fun solarNoon(date: LocalDate, location: GeoLocation): Long =
        date.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli() - (location.longitudeDeg / 15.0 * 3_600_000).toLong()

    private const val DAY_MILLIS = 86_400_000L

    private fun milkyWay(window: TimeWindow?, location: GeoLocation): MilkyWayView? {
        window ?: return null
        var bestCore: MilkyWayView? = null
        var bestCygnus: MilkyWayView? = null
        var t = window.startMillis
        while (t <= window.endMillis) {
            val frame = SkyCalculator.skyFrame(t, location)
            val core = frame.horizontal(CORE_RA, CORE_DEC)
            val cygnus = frame.horizontal(CYGNUS_RA, CYGNUS_DEC)
            if (bestCore == null || core.altitudeDeg > bestCore.altitudeDeg) bestCore = MilkyWayView(MilkyWayPart.CORE, t, core.altitudeDeg, core.azimuthDeg)
            if (bestCygnus == null || cygnus.altitudeDeg > bestCygnus.altitudeDeg) bestCygnus = MilkyWayView(MilkyWayPart.CYGNUS, t, cygnus.altitudeDeg, cygnus.azimuthDeg)
            t += 10 * 60_000L
        }
        return when {
            bestCore != null && bestCore.altitudeDeg >= CORE_MIN_ALTITUDE_DEG -> bestCore
            bestCygnus != null && bestCygnus.altitudeDeg > 0.0 -> bestCygnus
            else -> null
        }
    }

    /** Geometrisk höjd sedd från platsen (ingen ljusbrytning), som gränserna för skymning räknas med. */
    private fun altitude(body: Body, time: Time, observer: Observer): Double {
        val eq = equator(body, time, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        return horizon(time, observer, eq.ra, eq.dec, Refraction.None).altitude
    }

    private fun illumination(millis: Long): Double =
        io.github.cosinekitty.astronomy.illumination(Body.Moon, Time.fromMillisecondsSince1970(millis)).phaseFraction

    /** Första passagen av [level] (nedåt eller uppåt), interpolerad mellan två mätningar. */
    private fun crossing(times: List<Long>, values: List<Double>, level: Double, down: Boolean): Long? {
        for (i in 1 until values.size) {
            val a = values[i - 1]
            val b = values[i]
            val crosses = if (down) a >= level && b < level else a < level && b >= level
            if (crosses) {
                val f = (level - a) / (b - a)
                return times[i - 1] + ((times[i] - times[i - 1]) * f).toLong()
            }
        }
        return null
    }

    /** Det längsta sammanhängande intervallet där [inside] gäller. */
    private fun window(times: List<Long>, inside: (Int) -> Boolean): TimeWindow? {
        var best: TimeWindow? = null
        var runStart = -1
        for (i in times.indices) {
            val isIn = inside(i)
            if (isIn && runStart < 0) runStart = i
            if ((!isIn || i == times.lastIndex) && runStart >= 0) {
                val endIndex = if (isIn) i else i - 1
                val w = TimeWindow(times[runStart], times[endIndex])
                if (best == null || w.durationMillis > best.durationMillis) best = w
                runStart = -1
            }
        }
        return best?.takeIf { it.durationMillis > 0 }
    }
}

/** Solnedgång och soluppgång: solens mitt 0,833° under horisonten (ljusbrytning och solens radie). */
const val SUNSET_ALTITUDE_DEG = -0.833

/** Månens upp- och nedgång: mitten strax över horisonten (månens parallax väger upp ljusbrytningen). */
const val MOONRISE_ALTITUDE_DEG = 0.125
