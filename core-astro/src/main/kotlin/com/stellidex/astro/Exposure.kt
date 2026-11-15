package com.stellidex.astro

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** En kamera, förenklad till det som avgör hur länge man kan exponera stjärnor. */
data class CameraBody(
    val id: String,
    /** Sensorns bredd i mm. */
    val sensorWidthMm: Double,
    /** Upplösning i miljoner pixlar. */
    val megapixels: Double,
    /** Sensorns bredd delat med höjden (3:2 eller 4:3). */
    val aspect: Double,
    /** Telefon: fast brännvidd och bländare, och tipsen blir andra. */
    val phone: Boolean = false,
) {
    val sensorHeightMm: Double get() = sensorWidthMm / aspect

    /** En pixels bredd i mikrometer. */
    val pixelPitchUm: Double get() = sensorWidthMm * 1000.0 / sqrt(megapixels * 1e6 * aspect)

    /** Hur mycket smalare bildvinkeln är än fullformat vid samma brännvidd. */
    val cropFactor: Double get() = 36.0 / sensorWidthMm
}

/** Förslag för en stjärnbild med en viss kamera, brännvidd och bländare. */
data class StarExposure(
    /** Längsta slutartid innan stjärnorna blir streck (NPF-regeln), avrundat nedåt till hela sekunder. */
    val maxSeconds: Int,
    val iso: Int,
)

/** Förslag för månen: den är solbelyst och kräver kort tid, oavsett hur mörk natten är. */
data class MoonExposure(val fNumber: Double, val shutterSeconds: Double, val iso: Int)

object Exposure {

    /** Vanliga kameror. Telefonen räknas på huvudkameran med sammanslagna pixlar (nattläge). */
    val presets: List<CameraBody> = listOf(
        CameraBody("ff24", 35.9, 24.0, 1.5),
        CameraBody("ff45", 35.9, 45.0, 1.5),
        CameraBody("ff61", 35.7, 61.0, 1.5),
        CameraBody("apsc24", 23.5, 24.0, 1.5),
        CameraBody("apsc40", 23.5, 40.0, 1.5),
        CameraBody("m43", 17.3, 20.0, 4.0 / 3.0),
        CameraBody("phone", 9.8, 12.0, 4.0 / 3.0, phone = true),
    )

    /** Telefonens huvudkamera: verklig brännvidd och bländare. */
    const val PHONE_FOCAL_MM = 6.3
    const val PHONE_F_NUMBER = 1.8

    val focalLengths = listOf(14, 20, 24, 35, 50, 85, 135, 200, 300)
    val fNumbers = listOf(1.4, 1.8, 2.0, 2.8, 4.0, 5.6)

    fun preset(id: String?): CameraBody = presets.firstOrNull { it.id == id } ?: presets.first()

    /**
     * NPF-regeln (Frédéric Michaud, Société Astronomique de France): t = (35·N + 30·p) / f, där N är
     * bländartalet, p pixelstorleken i µm och f den verkliga brännvidden i mm. Strängare än den gamla
     * 500-regeln, som ger synliga streck på dagens täta sensorer.
     */
    fun stars(camera: CameraBody, focalMm: Double, fNumber: Double): StarExposure {
        val seconds = (35.0 * fNumber + 30.0 * camera.pixelPitchUm) / focalMm
        // ISO: ljusstarkare objektiv klarar sig med lägre. Telefonens små pixlar brusar tidigt.
        val iso = when {
            camera.phone -> 800
            fNumber <= 2.0 -> 1600
            fNumber <= 2.8 -> 3200
            else -> 6400
        }
        return StarExposure(seconds.toInt().coerceAtLeast(1), iso)
    }

    /**
     * Månen enligt "Looney 11"-regeln: vid fullmåne f/11 och 1/ISO sekund. Här vid f/8 och ISO 100, ett
     * steg mer ljus (1/200 s). Mindre belyst måne är också mörkare längs kanterna: ett steg till vid
     * halvmåne, två vid en smal skära. Avrundat till kamerans vanliga tider.
     */
    fun moon(illumination: Double): MoonExposure {
        val stops = when {
            illumination > 0.85 -> 0.0
            illumination > 0.6 -> 1.0
            illumination > 0.35 -> 2.0
            else -> 3.0
        }
        val seconds = (1.0 / 200.0) * 2.0.pow(stops)
        return MoonExposure(8.0, standardShutter(seconds), 100)
    }

    /**
     * Brännvidd (verklig, mm) där objektet fyller ungefär halva bildens höjd. För stora objekt
     * (Andromedagalaxen) blir det en kort tele, för små (Ringnebulosan) långt mer än man har.
     */
    fun focalToFill(camera: CameraBody, sizeArcmin: Double): Int? {
        if (sizeArcmin <= 0.0) return null
        val radians = Math.toRadians(sizeArcmin / 60.0)
        return (camera.sensorHeightMm * 0.5 / radians).roundToInt()
    }

    private val shutters = listOf(1.0 / 4000, 1.0 / 2000, 1.0 / 1000, 1.0 / 500, 1.0 / 250, 1.0 / 125, 1.0 / 60, 1.0 / 30, 1.0 / 15, 1.0 / 8)

    private fun standardShutter(seconds: Double): Double =
        shutters.minBy { kotlin.math.abs(ln(it) - ln(seconds)) }
}
