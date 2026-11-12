package com.stellidex.astro

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.EquatorEpoch
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.Vector
import io.github.cosinekitty.astronomy.geoVector
import io.github.cosinekitty.astronomy.rotationEqdEqj
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

/** Var en satellit syns från observatören just nu. */
class SatelliteLook(
    /** Enhetsvektor i stjärnkatalogens koordinater (J2000). */
    val direction: DoubleArray,
    /** Hur [direction] ändras per sekund – så att den kan ritas mjukt mellan uträkningarna. */
    val driftPerSecond: DoubleArray,
    val altitudeDeg: Double,
    val azimuthDeg: Double,
    val rangeKm: Double,
    val heightKm: Double,
    val speedKmS: Double,
    /** Solen lyser på satelliten (den är inte i jordens skugga). */
    val sunlit: Boolean,
    /** Satelliten syns med blotta ögat: solbelyst, över horisonten och mörkt hos observatören. */
    val visible: Boolean,
)

/**
 * Räknar om satelliters banor (SGP4, i TEME) till riktningar på observatörens himmel.
 *
 * TEME följer jordens ekvator vid tidpunkten, nästan exakt samma ram som "ekvatorn vid datum" i
 * Astronomy Engine (skillnaden är under en bågsekund). Observatörens läge tas därför därifrån, och
 * riktningen vrids sedan till J2000 som resten av himlen.
 */
object SatelliteSky {

    /** Det som är gemensamt för alla satelliter vid en tidpunkt – räknas ut en gång. */
    class Moment internal constructor(
        val epochMillis: Long,
        internal val frame: SkyFrame,
        internal val observerNow: DoubleArray,
        internal val observerNext: DoubleArray,
        internal val ofDateToJ2000: DoubleArray,
        internal val sunJ2000: DoubleArray,
        /** Solens höjd över horisonten hos observatören, grader. */
        val sunAltitudeDeg: Double,
    )

    fun moment(epochMillis: Long, location: GeoLocation): Moment {
        val time = Time.fromMillisecondsSince1970(epochMillis)
        val next = Time.fromMillisecondsSince1970(epochMillis + 1000)
        val observer = Observer(location.latitudeDeg, location.longitudeDeg, location.heightMeters)
        val rotation = rotationEqdEqj(time)
        val m = DoubleArray(9)
        for (column in 0..2) {
            val v = rotation.rotate(Vector(if (column == 0) 1.0 else 0.0, if (column == 1) 1.0 else 0.0, if (column == 2) 1.0 else 0.0, time))
            m[column] = v.x
            m[3 + column] = v.y
            m[6 + column] = v.z
        }
        val sun = geoVector(Body.Sun, time, Aberration.Corrected)
        val sunLength = sqrt(sun.x * sun.x + sun.y * sun.y + sun.z * sun.z)
        return Moment(
            epochMillis = epochMillis,
            frame = SkyCalculator.skyFrame(epochMillis, location),
            observerNow = observer.toVector(time, EquatorEpoch.OfDate).km(),
            observerNext = observer.toVector(next, EquatorEpoch.OfDate).km(),
            ofDateToJ2000 = m,
            sunJ2000 = doubleArrayOf(sun.x / sunLength, sun.y / sunLength, sun.z / sunLength),
            sunAltitudeDeg = SkyCalculator.sunPosition(epochMillis, location).altitudeDeg,
        )
    }

    /** Var [satellite] syns vid [moment], eller null om banan inte går att räkna ut. */
    fun look(satellite: Sgp4, moment: Moment): SatelliteLook? {
        val r = DoubleArray(3)
        val v = DoubleArray(3)
        if (!satellite.propagate(moment.epochMillis, r, v)) return null

        val now = unit(moment.ofDateToJ2000, r[0] - moment.observerNow[0], r[1] - moment.observerNow[1], r[2] - moment.observerNow[2])
        // En sekund senare: satelliten har flyttat sig med sin fart, observatören med jordens rotation.
        val next = unit(
            moment.ofDateToJ2000,
            r[0] + v[0] - moment.observerNext[0],
            r[1] + v[1] - moment.observerNext[1],
            r[2] + v[2] - moment.observerNext[2],
        )
        val range = length(r[0] - moment.observerNow[0], r[1] - moment.observerNow[1], r[2] - moment.observerNow[2])

        val ra = (atan2(now[1], now[0]) * RAD_TO_DEG + 360.0) % 360.0
        val dec = asin(now[2].coerceIn(-1.0, 1.0)) * RAD_TO_DEG
        val horizontal = moment.frame.horizontal(ra, dec)

        val geocentric = rotate(moment.ofDateToJ2000, r[0], r[1], r[2])
        val sunlit = !inEarthShadow(geocentric, moment.sunJ2000)
        val altitude = horizontal.altitudeDeg
        return SatelliteLook(
            direction = now,
            driftPerSecond = doubleArrayOf(next[0] - now[0], next[1] - now[1], next[2] - now[2]),
            altitudeDeg = altitude,
            azimuthDeg = horizontal.azimuthDeg,
            rangeKm = range,
            heightKm = length(r[0], r[1], r[2]) - MEAN_EARTH_RADIUS_KM,
            speedKmS = length(v[0], v[1], v[2]),
            sunlit = sunlit,
            visible = sunlit && altitude > 0.0 && moment.sunAltitudeDeg < DARK_ENOUGH_SUN_ALTITUDE_DEG,
        )
    }

    /**
     * Jordens skugga som en cylinder bakom jorden, bort från solen. Halvskuggan och atmosfärens
     * böjning av ljuset spelar bara roll de sekunder satelliten passerar gränsen.
     */
    internal fun inEarthShadow(position: DoubleArray, sunDirection: DoubleArray): Boolean {
        val along = position[0] * sunDirection[0] + position[1] * sunDirection[1] + position[2] * sunDirection[2]
        if (along > 0) return false // på solsidan
        val px = position[0] - along * sunDirection[0]
        val py = position[1] - along * sunDirection[1]
        val pz = position[2] - along * sunDirection[2]
        return px * px + py * py + pz * pz < MEAN_EARTH_RADIUS_KM * MEAN_EARTH_RADIUS_KM
    }

    private fun Vector.km() = doubleArrayOf(x * KM_PER_AU, y * KM_PER_AU, z * KM_PER_AU)

    private fun rotate(m: DoubleArray, x: Double, y: Double, z: Double) = doubleArrayOf(
        m[0] * x + m[1] * y + m[2] * z,
        m[3] * x + m[4] * y + m[5] * z,
        m[6] * x + m[7] * y + m[8] * z,
    )

    private fun unit(m: DoubleArray, x: Double, y: Double, z: Double): DoubleArray {
        val r = rotate(m, x, y, z)
        val l = length(r[0], r[1], r[2])
        return doubleArrayOf(r[0] / l, r[1] / l, r[2] / l)
    }

    private fun length(x: Double, y: Double, z: Double) = sqrt(x * x + y * y + z * z)

    const val MEAN_EARTH_RADIUS_KM = 6371.0

    /** Solen minst 6° under horisonten (borgerlig skymning slut): mörkt nog att se satelliter. */
    const val DARK_ENOUGH_SUN_ALTITUDE_DEG = -6.0
}
