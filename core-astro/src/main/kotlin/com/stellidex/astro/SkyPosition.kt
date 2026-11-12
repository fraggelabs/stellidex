package com.stellidex.astro

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Direction
import io.github.cosinekitty.astronomy.EquatorEpoch
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Refraction
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.Vector
import io.github.cosinekitty.astronomy.defineStar
import io.github.cosinekitty.astronomy.equator
import io.github.cosinekitty.astronomy.horizon
import io.github.cosinekitty.astronomy.illumination
import io.github.cosinekitty.astronomy.moonPhase
import io.github.cosinekitty.astronomy.searchMoonPhase
import io.github.cosinekitty.astronomy.constellation
import io.github.cosinekitty.astronomy.rotationEqjHor
import io.github.cosinekitty.astronomy.searchRiseSet
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Var observatören står. Latitud/longitud i grader (norr och öst positivt), höjd i meter. */
data class GeoLocation(
    val latitudeDeg: Double,
    val longitudeDeg: Double,
    val heightMeters: Double = 0.0,
)

/**
 * En riktning på himlen sedd från observatören.
 * @param altitudeDeg höjd över horisonten (0 = horisonten, 90 = rakt upp)
 * @param azimuthDeg väderstreck medurs från norr (0 = N, 90 = Ö, 180 = S, 270 = V)
 */
data class HorizontalPosition(
    val altitudeDeg: Double,
    val azimuthDeg: Double,
)

/** Solsystemets kroppar som appen visar. [nameId] är nyckeln i namnlistan. */
enum class SolarBody(val nameId: String, internal val engineBody: Body) {
    SUN("body:sun", Body.Sun),
    MOON("body:moon", Body.Moon),
    MERCURY("body:mercury", Body.Mercury),
    VENUS("body:venus", Body.Venus),
    MARS("body:mars", Body.Mars),
    JUPITER("body:jupiter", Body.Jupiter),
    SATURN("body:saturn", Body.Saturn),
    URANUS("body:uranus", Body.Uranus),
    NEPTUNE("body:neptune", Body.Neptune),
}

/** Var en kropp i solsystemet står just nu och hur den ser ut. */
data class BodyState(
    val body: SolarBody,
    /** Position i samma koordinater som stjärnkatalogen (J2000), sedd från observatören. */
    val raDeg: Double,
    val decDeg: Double,
    val distanceAu: Double,
    /** Skenbar ljusstyrka. Lägre = ljusare. */
    val magnitude: Double,
    /** Andel av skivan som är belyst, 0–1 (för månen: 0 = nymåne, 1 = fullmåne). */
    val illuminatedFraction: Double,
    /** Vinkeln sol–objekt–jorden i grader: 0 = helt belyst sett härifrån, 180 = bara baksidan belyst. */
    val phaseAngleDeg: Double = 0.0,
    /** Bara Saturnus: hur mycket ringarna lutar mot oss, i grader (0 = rakt från kanten). */
    val ringTiltDeg: Double = 0.0,
    /** Bara månen: fasvinkel 0–360° (0 = ny, 90 = första kvarteret, 180 = full, 270 = sista kvarteret). */
    val moonPhaseAngleDeg: Double? = null,
)

/** Nästa upp- och nedgång. null = inträffar inte inom det närmaste dygnet. */
data class RiseSet(val riseEpochMillis: Long?, val setEpochMillis: Long?)

/**
 * Himlens vridning för en viss tid och plats: gör om riktningar i stjärnkatalogens koordinater
 * (J2000) till lokala riktningar där x = öster, y = norr, z = rakt upp.
 *
 * Räknas om ungefär en gång per sekund; grafikkortet använder sedan matrisen för alla stjärnor.
 */
class SkyFrame(
    val epochMillis: Long,
    val location: GeoLocation,
    /** 3×3-matris radvis: [rad0 = öster, rad1 = norr, rad2 = upp]. */
    val equatorialToLocal: DoubleArray,
) {
    /** Lokal riktning (öster, norr, upp) för en punkt på himlen. */
    fun toLocal(raDeg: Double, decDeg: Double): DoubleArray {
        val v = unitVector(raDeg, decDeg)
        val m = equatorialToLocal
        return doubleArrayOf(
            m[0] * v[0] + m[1] * v[1] + m[2] * v[2],
            m[3] * v[0] + m[4] * v[1] + m[5] * v[2],
            m[6] * v[0] + m[7] * v[1] + m[8] * v[2],
        )
    }

    /** Höjd och väderstreck för en punkt på himlen (utan korrektion för luftens ljusbrytning). */
    fun horizontal(raDeg: Double, decDeg: Double): HorizontalPosition {
        val (east, north, up) = toLocal(raDeg, decDeg)
        val altitude = asin(up.coerceIn(-1.0, 1.0)) * RAD_TO_DEG
        val azimuth = (atan2(east, north) * RAD_TO_DEG + 360.0) % 360.0
        return HorizontalPosition(altitude, azimuth)
    }
}

/** Enhetsvektor för en himmelsposition: x mot RA 0°, z mot norra himmelspolen. */
fun unitVector(raDeg: Double, decDeg: Double): DoubleArray {
    val ra = raDeg * DEG_TO_RAD
    val dec = decDeg * DEG_TO_RAD
    return doubleArrayOf(cos(dec) * cos(ra), cos(dec) * sin(ra), sin(dec))
}

const val DEG_TO_RAD = PI / 180.0
const val RAD_TO_DEG = 180.0 / PI
const val KM_PER_AU = 149_597_870.7
const val LIGHT_YEARS_PER_AU = 1.0 / 63_241.077

/**
 * Tunn fasad över Astronomy Engine så att resten av appen slipper känna till biblioteket.
 * Alla tider är millisekunder sedan 1970 (UTC), alla vinklar i grader.
 */
object SkyCalculator {

    fun skyFrame(epochMillis: Long, location: GeoLocation): SkyFrame {
        val time = Time.fromMillisecondsSince1970(epochMillis)
        val rotation = rotationEqjHor(time, location.toObserver())
        // Biblioteket ger lokala axlar (norr, väster, upp). Vi vill ha (öster, norr, upp).
        // Matrisen byggs kolumn för kolumn genom att vrida de tre koordinataxlarna.
        val m = DoubleArray(9)
        for (column in 0..2) {
            val axis = Vector(
                if (column == 0) 1.0 else 0.0,
                if (column == 1) 1.0 else 0.0,
                if (column == 2) 1.0 else 0.0,
                time,
            )
            val local = rotation.rotate(axis)
            m[0 + column] = -local.y // öster = −väster
            m[3 + column] = local.x // norr
            m[6 + column] = local.z // upp
        }
        return SkyFrame(epochMillis, location, m)
    }

    /** Alla kroppar i solsystemet vid en tidpunkt. */
    fun solarSystem(epochMillis: Long, location: GeoLocation): List<BodyState> {
        val time = Time.fromMillisecondsSince1970(epochMillis)
        val observer = location.toObserver()
        return SolarBody.entries.map { body ->
            val position = equator(body.engineBody, time, observer, EquatorEpoch.J2000, Aberration.Corrected)
            val light = illumination(body.engineBody, time)
            BodyState(
                body = body,
                raDeg = position.ra * 15.0, // biblioteket anger RA i timmar
                decDeg = position.dec,
                distanceAu = position.dist,
                magnitude = light.mag,
                illuminatedFraction = if (body == SolarBody.SUN) 1.0 else light.phaseFraction,
                phaseAngleDeg = if (body == SolarBody.SUN) 0.0 else light.phaseAngle,
                ringTiltDeg = if (body == SolarBody.SATURN) light.ringTilt else 0.0,
                moonPhaseAngleDeg = if (body == SolarBody.MOON) moonPhase(time) else null,
            )
        }
    }

    /** Solens position på himlen, med korrektion för luftens ljusbrytning. */
    fun sunPosition(epochMillis: Long, location: GeoLocation): HorizontalPosition {
        val time = Time.fromMillisecondsSince1970(epochMillis)
        val observer = location.toObserver()
        val equatorial = equator(Body.Sun, time, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        val topocentric = horizon(time, observer, equatorial.ra, equatorial.dec, Refraction.Normal)
        return HorizontalPosition(topocentric.altitude, topocentric.azimuth)
    }

    /** Nästa upp- och nedgång för en kropp i solsystemet. */
    fun riseSet(body: SolarBody, fromEpochMillis: Long, location: GeoLocation): RiseSet =
        riseSet(body.engineBody, fromEpochMillis, location)

    /** Nästa upp- och nedgång för en fast punkt på himlen (stjärna, galax). */
    fun riseSet(raDeg: Double, decDeg: Double, fromEpochMillis: Long, location: GeoLocation): RiseSet =
        synchronized(starLock) {
            // Biblioteket har åtta "egna stjärnor" man kan definiera. Vi lånar en i taget, därav låset.
            defineStar(Body.Star1, raDeg / 15.0, decDeg, 1000.0)
            riseSet(Body.Star1, fromEpochMillis, location)
        }

    private fun riseSet(body: Body, fromEpochMillis: Long, location: GeoLocation): RiseSet {
        val start = Time.fromMillisecondsSince1970(fromEpochMillis)
        val observer = location.toObserver()
        val rise = searchRiseSet(body, observer, Direction.Rise, start, SEARCH_DAYS)
        val set = searchRiseSet(body, observer, Direction.Set, start, SEARCH_DAYS)
        return RiseSet(rise?.toMillisecondsSince1970(), set?.toMillisecondsSince1970())
    }

    /** IAU-förkortningen ("Ori") för stjärnbilden som en punkt på himlen (J2000) ligger i. */
    fun constellationOf(raDeg: Double, decDeg: Double): String = constellation(raDeg / 15.0, decDeg).symbol

    /**
     * Nästa gång månen når en viss fas efter [fromEpochMillis].
     * @param phaseDeg 0 = nymåne, 90 = första kvarteret, 180 = fullmåne, 270 = sista kvarteret
     */
    fun nextMoonPhase(phaseDeg: Double, fromEpochMillis: Long): Long? =
        searchMoonPhase(phaseDeg, Time.fromMillisecondsSince1970(fromEpochMillis), 40.0)?.toMillisecondsSince1970()

    private fun GeoLocation.toObserver() = Observer(latitudeDeg, longitudeDeg, heightMeters)

    private const val SEARCH_DAYS = 1.0
    private val starLock = Any()
}
