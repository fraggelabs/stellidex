package com.stellidex.app.sky

import com.stellidex.astro.BodyState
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

    /** Ett Messier-objekt (utom Andromedagalaxen, som har en egen bild på himlen); [id] är t.ex. "M13". */
    data class DeepSky(val id: String) : SkyObject

    /** En satellit (ISS eller Starlink); [noradId] är dess nummer i satellitkatalogen. */
    data class Satellite(val noradId: Int) : SkyObject
}

enum class ObjectKind { STAR, PLANET, SUN, MOON, GALAXY, NEBULA, CLUSTER, CONSTELLATION, SATELLITE }

/** Kan man se satelliten just nu, och om inte – varför? */
enum class SatelliteVisibility { VISIBLE, IN_SHADOW, DAYLIGHT, BELOW_HORIZON }

/**
 * Ett faktavärde. Texten sätts ihop i gränssnittet, så att samma data kan visas på båda språken.
 * Bara uppmätta eller väletablerade värden – inget gissat (se [SolarSystemFacts][com.stellidex.astro.SolarSystemFacts]).
 */
sealed interface FactValue {
    data class Kilometers(val km: Double) : FactValue
    data class MillionKilometers(val millionKm: Double) : FactValue
    data class LightYears(val lightYears: Double) : FactValue
    data class MillionLightYears(val millionLightYears: Double) : FactValue

    /** Ljusets restid hit i sekunder (för solsystemet). */
    data class LightSeconds(val seconds: Double) : FactValue

    /** Ljuset vi ser nu lämnade objektet det här året (för närliggande stjärnor). */
    data class LightLeftInYear(val year: Int) : FactValue

    /** Ljuset vi ser nu lämnade objektet för så här många år sedan. */
    data class LightYearsAgo(val years: Double) : FactValue

    data class Magnitude(val magnitude: Double) : FactValue
    data class EarthMasses(val masses: Double) : FactValue
    data class Hours(val hours: Double) : FactValue
    data class Days(val days: Double) : FactValue
    data class Count(val count: Int, val atLeast: Boolean) : FactValue
    data class Celsius(val degrees: Int) : FactValue
    data class Percent(val percent: Int) : FactValue
    data class Clock(val epochMillis: Long) : FactValue
    data class Date(val epochMillis: Long) : FactValue
    data class BillionYears(val billions: Double) : FactValue

    /** Stjärntyp enligt spektralklassning, t.ex. "M2Ib" (tolkas till ord i gränssnittet). */
    data class SpectralType(val code: String) : FactValue

    /** Plats i listan över himlens ljusaste stjärnor (1 = Sirius). */
    data class BrightnessRank(val rank: Int) : FactValue

    data class KmPerSecond(val kmPerSecond: Double) : FactValue

    /** Utsträckning på himlen i bågminuter (fullmånen är ungefär 31′). */
    data class Arcminutes(val arcminutes: Double) : FactValue
    data class Visibility(val state: SatelliteVisibility) : FactValue

    data class Text(val text: String) : FactValue
    data object NeverSets : FactValue
    data object NeverRises : FactValue
}

enum class FactLabel {
    DISTANCE, LIGHT_TRAVEL, DIAMETER, MASS, DAY_LENGTH, YEAR_LENGTH, ORBIT_EARTH, MOONS, TEMPERATURE,
    BRIGHTNESS, STAR_TYPE, BRIGHTNESS_RANK, ILLUMINATED, NEXT_FULL_MOON, AGE, RISES, SETS, RISE_SET,
    LATIN_NAME, BRIGHTEST_STAR, GALAXY_TYPE, HEIGHT, SPEED, VISIBILITY, CATALOG, SIZE,
}

data class Fact(val label: FactLabel, val value: FactValue)

/** Allt som visas om ett valt objekt: på kortet, i faktaarket och i siktet. */
data class ObjectDetails(
    val obj: SkyObject,
    val title: String,
    val kind: ObjectKind,
    /** Stjärnbilden objektet står i (namn på appens språk), eller null för stjärnbilder. */
    val inConstellation: String?,
    /** Bara stjärnbilder: ingår den i djurkretsen? */
    val isZodiac: Boolean = false,
    val altitudeDeg: Double,
    val azimuthDeg: Double,
    /** Enhetsvektor i stjärnkatalogens koordinater – var siktet ska ritas. */
    val direction: FloatArray,
    /** Fakta i den ordning de ska visas. Upp-/nedgång läggs till när de är uträknade. */
    val facts: List<Fact>,
    /** Kroppar i solsystemet: aktuellt läge (fas, ringlutning) för 3D-klotet. */
    val bodyState: BodyState? = null,
    /** Stjärnor: färgindex B−V, för att färga stjärnan i faktaarket. */
    val colorIndexBV: Float = Float.NaN,
    /** Stjärnor: plats bland himlens ljusaste stjärnor. */
    val brightnessRank: Int? = null,
    /** Stjärnor: spektralklass, t.ex. "M2Ib". */
    val spectralType: String? = null,
    /** Stjärnbilder: linjesegmenten som riktningar, för den lilla figuren i faktaarket. */
    val figure: List<FloatArray> = emptyList(),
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

/**
 * Hur ljussvaga Messier-objekt som visas på himlen vid ett visst synfält, som för stjärnorna:
 * utzoomad bara de man ser med blotta ögat eller en handkikare (magnitud 6), inzoomad även de svaga
 * galaxerna som kräver ett litet teleskop. Andromedagalaxen visas alltid (den har sin egen bild).
 */
internal fun deepSkyLimitMagnitude(fovDeg: Float): Float {
    val zoomedIn = ((60f - fovDeg) / (60f - 15f)).coerceIn(0f, 1f)
    return 6.0f + (10.5f - 6.0f) * zoomedIn
}

/** Djurkretsens tolv stjärnbilder (solens bana går genom dem). */
internal val ZODIAC = setOf("Ari", "Tau", "Gem", "Cnc", "Leo", "Vir", "Lib", "Sco", "Sgr", "Cap", "Aqr", "Psc")

/**
 * Bara säkra stjärntyper visas. Hipparcos markerar osäkra klassningar med ":" och sammansatta
 * dubbelstjärnor med "comp" (Capella står t.ex. som "M1: comp", fast den är gul). Sådana, och koder
 * utan siffra efter bokstaven ("Am", "O..."), hoppas över hellre än att visa något som kan vara fel.
 */
internal fun isReliableSpectralType(code: String): Boolean =
    Regex("^[OBAFGKM][0-9]").containsMatchIn(code) && ':' !in code && "comp" !in code
