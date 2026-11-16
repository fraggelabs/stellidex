package com.stellidex.astro

import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.sunPosition
import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * En meteorsvärm: när den är aktiv, när toppen kommer (som solens longitud, så att datumet blir rätt
 * varje år), var radianten ligger och hur många meteorer den ger som mest (ZHR: per timme med
 * radianten rakt ovanför och en helt mörk himmel). Värdena följer IMO:s meteorsvärmskalender.
 */
data class MeteorShower(
    /** IAU:s tre bokstäver ("PER"). */
    val code: String,
    val activeFrom: MonthDay,
    val activeTo: MonthDay,
    /** Solens longitud vid toppen (J2000), grader. */
    val peakSolarLongitudeDeg: Double,
    val radiantRaDeg: Double,
    val radiantDecDeg: Double,
    val zhr: Int,
    val speedKmS: Int,
) {
    /** De stora svärmarna, som det kommer notis om. */
    val major: Boolean get() = zhr >= 80
}

/** En svärms topp sedd härifrån. */
data class ShowerPeak(
    val shower: MeteorShower,
    val peakMillis: Long,
    /** Natten närmast toppen (kvällens datum). */
    val night: LocalDate,
    val moonIllumination: Double,
    /** Bästa stunden under natten: radianten högt och himlen mörk. Null om det aldrig blir mörkt. */
    val bestMillis: Long?,
    val radiantAltitudeDeg: Double,
    /** Ungefär hur många meteorer i timmen man ser som mest, under en mörk himmel utan måne. */
    val ratePerHour: Int,
    /** Svärmen är aktiv just nu. */
    val activeNow: Boolean,
)

object MeteorShowers {

    private fun md(month: Int, day: Int) = MonthDay.of(month, day)

    val ALL: List<MeteorShower> = listOf(
        MeteorShower("QUA", md(12, 28), md(1, 12), 283.15, 230.0, 49.0, 80, 41),
        MeteorShower("LYR", md(4, 14), md(4, 30), 32.32, 271.0, 34.0, 18, 49),
        MeteorShower("ETA", md(4, 19), md(5, 28), 45.5, 338.0, -1.0, 50, 66),
        MeteorShower("SDA", md(7, 12), md(8, 23), 127.0, 340.0, -16.0, 25, 41),
        MeteorShower("CAP", md(7, 3), md(8, 15), 127.0, 307.0, -10.0, 5, 23),
        MeteorShower("PER", md(7, 17), md(8, 24), 140.0, 48.0, 58.0, 100, 59),
        MeteorShower("DRA", md(10, 6), md(10, 10), 195.4, 262.0, 54.0, 10, 20),
        MeteorShower("ORI", md(10, 2), md(11, 7), 208.0, 95.0, 16.0, 20, 66),
        MeteorShower("STA", md(9, 10), md(11, 20), 197.0, 32.0, 9.0, 5, 27),
        MeteorShower("NTA", md(10, 20), md(12, 10), 230.0, 58.0, 22.0, 5, 29),
        MeteorShower("LEO", md(11, 6), md(11, 30), 235.27, 152.0, 22.0, 15, 71),
        MeteorShower("GEM", md(12, 4), md(12, 20), 262.2, 112.0, 33.0, 150, 35),
        MeteorShower("URS", md(12, 17), md(12, 26), 270.7, 217.0, 76.0, 10, 33),
    )

    /** Solens longitud (J2000), grader. */
    internal fun solarLongitude(millis: Long): Double {
        val time = Time.fromMillisecondsSince1970(millis)
        // Astronomy Engine ger longituden mot dagens vårdagjämningspunkt; den vandrar 50,3″ om året.
        val years = (millis - J2000_MILLIS) / (365.25 * DAY)
        return ((sunPosition(time).elon - 0.013969 * years) % 360.0 + 360.0) % 360.0
    }

    /** Toppen för [shower] inom ett halvår från [aroundMillis]. */
    fun peakNear(shower: MeteorShower, aroundMillis: Long): Long {
        var t = aroundMillis.toDouble()
        repeat(5) {
            var diff = shower.peakSolarLongitudeDeg - solarLongitude(t.toLong())
            diff = ((diff + 540.0) % 360.0) - 180.0
            t += diff / 0.98565 * DAY
        }
        return t.toLong()
    }

    /** Svärmarnas nästa topp (eller den som just varit), i tidsordning. */
    fun upcoming(nowMillis: Long, location: GeoLocation, zone: ZoneId = ZoneId.systemDefault()): List<ShowerPeak> =
        ALL.map { shower ->
            var peak = peakNear(shower, nowMillis)
            // Toppen passerade för mer än ett dygn sedan: nästa års.
            if (peak < nowMillis - DAY) peak = peakNear(shower, peak + 365 * DAY)
            describe(shower, peak, nowMillis, location, zone)
        }.sortedBy { it.peakMillis }

    fun describe(shower: MeteorShower, peakMillis: Long, nowMillis: Long, location: GeoLocation, zone: ZoneId): ShowerPeak {
        // Natten närmast toppen: den vars midnatt ligger närmast.
        val night = Instant.ofEpochMilli(peakMillis + 12 * HOUR).atZone(zone).toLocalDate().minusDays(1)
        val plan = NightPlanner.plan(night, location)
        var bestMillis: Long? = null
        var bestRate = 0.0
        var bestAltitude = -90.0
        // Helst när det är riktigt mörkt; blir det aldrig det (ljusa sommarnätter), i skymningen.
        for (limit in doubleArrayOf(-12.0, -6.0)) {
            for (sample in plan.samples) {
                if (sample.sunAltitudeDeg >= limit) continue
                val altitude = SkyCalculator.skyFrame(sample.timeMillis, location)
                    .horizontal(shower.radiantRaDeg, shower.radiantDecDeg).altitudeDeg
                val rate = shower.zhr * sin(Math.toRadians(max(altitude, 0.0)))
                if (bestMillis == null || rate > bestRate || (bestRate == 0.0 && altitude > bestAltitude)) {
                    bestMillis = sample.timeMillis
                    bestRate = rate
                    bestAltitude = altitude
                }
            }
            if (bestMillis != null) break
        }
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return ShowerPeak(
            shower = shower,
            peakMillis = peakMillis,
            night = night,
            moonIllumination = plan.moonIllumination,
            bestMillis = bestMillis,
            radiantAltitudeDeg = bestAltitude,
            ratePerHour = bestRate.roundToInt(),
            activeNow = isActive(shower, today),
        )
    }

    /** Aktiv det datumet (perioden kan gå över nyår, som Kvadrantiderna). */
    fun isActive(shower: MeteorShower, date: LocalDate): Boolean {
        val d = MonthDay.from(date)
        return if (shower.activeFrom <= shower.activeTo) d >= shower.activeFrom && d <= shower.activeTo
        else d >= shower.activeFrom || d <= shower.activeTo
    }

    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR
    private val J2000_MILLIS = ZonedDateTime.of(2000, 1, 1, 12, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
}
