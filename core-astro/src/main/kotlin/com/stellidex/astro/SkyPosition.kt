package com.stellidex.astro

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.EquatorEpoch
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Refraction
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.equator
import io.github.cosinekitty.astronomy.horizon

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

/** Tunn fasad över Astronomy Engine så att resten av appen slipper känna till biblioteket. */
object SkyCalculator {

    /** Solens position på himlen vid en tidpunkt (millisekunder sedan 1970, UTC). */
    fun sunPosition(epochMillis: Long, location: GeoLocation): HorizontalPosition =
        bodyPosition(Body.Sun, epochMillis, location)

    private fun bodyPosition(body: Body, epochMillis: Long, location: GeoLocation): HorizontalPosition {
        val time = Time.fromMillisecondsSince1970(epochMillis)
        val observer = Observer(location.latitudeDeg, location.longitudeDeg, location.heightMeters)
        val equatorial = equator(body, time, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        val topocentric = horizon(time, observer, equatorial.ra, equatorial.dec, Refraction.Normal)
        return HorizontalPosition(topocentric.altitude, topocentric.azimuth)
    }
}
