package com.stellidex.app.sky

import com.stellidex.astro.RiseSet
import com.stellidex.astro.SolarBody

/** Något på himlen som går att trycka på. */
sealed interface SkyObject {
    /** En stjärna; [index] pekar in i stjärnkatalogen. */
    data class Star(val index: Int) : SkyObject

    data class Body(val body: SolarBody) : SkyObject

    /** En stjärnbild; [index] pekar in i listan över stjärnbilder. */
    data class ConstellationFigure(val index: Int) : SkyObject

    data object AndromedaGalaxy : SkyObject
}

enum class ObjectKind { STAR, PLANET, SUN, MOON, GALAXY, CONSTELLATION }

/** Ett avstånd i den enhet som är naturlig för objektet. Texten sätts ihop i gränssnittet. */
sealed interface Distance {
    data class Kilometers(val value: Double) : Distance
    data class MillionKilometers(val value: Double) : Distance
    data class LightYears(val value: Double) : Distance
    data class MillionLightYears(val value: Double) : Distance
}

/** Allt som visas på kortet för ett valt objekt. */
data class ObjectDetails(
    val obj: SkyObject,
    val title: String,
    val kind: ObjectKind,
    /** Extra rad under titeln: stjärnbildens latinska namn eller stjärnans katalognummer. */
    val secondary: String?,
    val magnitude: Double?,
    val distance: Distance?,
    /** null = ej tillämpligt (stjärnbilder) eller inte uträknat än. */
    val riseSet: RiseSet?,
    val riseSetKnown: Boolean,
    val altitudeDeg: Double,
    val azimuthDeg: Double,
    /** Månens belysta andel 0–1, annars null. */
    val illuminatedFraction: Double?,
    /** Enhetsvektor i stjärnkatalogens koordinater – var siktet ska ritas. */
    val direction: FloatArray,
)

/** En namnetikett på himlen. */
class SkyLabel(
    val text: String,
    /** Enhetsvektor i stjärnkatalogens koordinater. */
    val x: Float,
    val y: Float,
    val z: Float,
    val magnitude: Float,
    val obj: SkyObject,
)

/** Andromedagalaxen (M31): fast position och kända värden. */
internal object Andromeda {
    const val RA_DEG = 10.6847
    const val DEC_DEG = 41.2687
    const val MAGNITUDE = 3.4
    const val DISTANCE_MILLION_LY = 2.5
    const val ANGULAR_SIZE_DEG = 3.0f
    const val NAME_ID = "dso:m31"
}
