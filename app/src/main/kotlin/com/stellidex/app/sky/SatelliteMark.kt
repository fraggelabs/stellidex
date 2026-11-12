package com.stellidex.app.sky

import com.stellidex.astro.SatelliteLook
import kotlin.math.sqrt

/**
 * En satellit på himlen just nu. Läget räknas om en gång per sekund i bakgrunden; mellan
 * uträkningarna flyttas den med sin egen fart ([directionAt]), så att den glider mjukt över
 * himlen i stället för att hoppa – ISS rör sig upp till en grad per sekund.
 */
class SatelliteMark(
    val obj: SkyObject.Satellite,
    val name: String,
    val isIss: Boolean,
    val look: SatelliteLook,
    /** När [look] räknades ut (ms sedan 1970). */
    val atMillis: Long,
) {
    /** Var satelliten står vid [nowMillis], som enhetsvektor i stjärnkatalogens koordinater. */
    fun directionAt(nowMillis: Long, out: FloatArray) {
        val seconds = ((nowMillis - atMillis) / 1000.0).coerceIn(0.0, 3.0)
        val x = look.direction[0] + look.driftPerSecond[0] * seconds
        val y = look.direction[1] + look.driftPerSecond[1] * seconds
        val z = look.direction[2] + look.driftPerSecond[2] * seconds
        val l = sqrt(x * x + y * y + z * z)
        out[0] = (x / l).toFloat()
        out[1] = (y / l).toFloat()
        out[2] = (z / l).toFloat()
    }

    /** En etikett vid satellitens läge just nu (för tryck och sökning). */
    fun labelAt(nowMillis: Long): SkyLabel {
        val d = FloatArray(3)
        directionAt(nowMillis, d)
        return SkyLabel(name, d[0], d[1], d[2], if (isIss) -2f else 5f, obj)
    }
}

/** "STARLINK-1234" → "Starlink-1234", "ISS (ZARYA)" → "ISS". */
internal fun satelliteDisplayName(catalogName: String, noradId: Int): String = when {
    noradId == ISS_NORAD_ID -> "ISS"
    catalogName.startsWith("STARLINK") -> "Starlink" + catalogName.removePrefix("STARLINK")
    else -> catalogName
}

const val ISS_NORAD_ID = 25544
