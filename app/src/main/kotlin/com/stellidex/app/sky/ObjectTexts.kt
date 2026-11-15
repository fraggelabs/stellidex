package com.stellidex.app.sky

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.stellidex.app.R
import com.stellidex.astro.SolarBody
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Allt som gör om objektdata till text på appens språk: typ, beskrivning, faktarubriker och värden.
 * Samlat här så att kortet och faktaarket säger samma sak.
 */

@Composable
fun kindLabel(kind: ObjectKind): String = stringResource(
    when (kind) {
        ObjectKind.STAR -> R.string.kind_star
        ObjectKind.PLANET -> R.string.kind_planet
        ObjectKind.SUN -> R.string.kind_sun_long
        ObjectKind.MOON -> R.string.kind_moon
        ObjectKind.GALAXY -> R.string.kind_galaxy
        ObjectKind.NEBULA -> R.string.kind_nebula
        ObjectKind.CLUSTER -> R.string.kind_cluster
        ObjectKind.CONSTELLATION -> R.string.kind_constellation
        ObjectKind.SATELLITE -> R.string.kind_satellite
    },
)

/** Raden ovanför namnet, t.ex. "Planet i Tvillingarna" eller "Stjärnbild i djurkretsen". */
@Composable
fun chipText(details: ObjectDetails): String = when {
    (details.obj as? SkyObject.Satellite)?.noradId == ISS_NORAD_ID -> stringResource(R.string.kind_space_station)
    details.kind == ObjectKind.CONSTELLATION && details.isZodiac -> stringResource(R.string.chip_zodiac)
    details.inConstellation != null -> stringResource(R.string.chip_in_constellation, kindLabel(details.kind), details.inConstellation)
    else -> kindLabel(details.kind)
}

/** Kort beskrivning: en till två meningar. */
@Composable
fun description(details: ObjectDetails): String {
    val obj = details.obj
    return when {
        obj is SkyObject.Body -> stringResource(
            when (obj.body) {
                SolarBody.SUN -> R.string.desc_sun
                SolarBody.MOON -> R.string.desc_moon
                SolarBody.MERCURY -> R.string.desc_mercury
                SolarBody.VENUS -> R.string.desc_venus
                SolarBody.MARS -> R.string.desc_mars
                SolarBody.JUPITER -> R.string.desc_jupiter
                SolarBody.SATURN -> R.string.desc_saturn
                SolarBody.URANUS -> R.string.desc_uranus
                SolarBody.NEPTUNE -> R.string.desc_neptune
            },
        )
        obj == SkyObject.AndromedaGalaxy -> stringResource(R.string.desc_m31)
        obj is SkyObject.DeepSky -> stringResource(
            when (details.kind) {
                ObjectKind.NEBULA -> R.string.desc_dso_nebula
                ObjectKind.CLUSTER -> R.string.desc_dso_cluster
                else -> R.string.desc_dso_galaxy
            },
        )
        obj is SkyObject.Satellite -> stringResource(
            when {
                obj.noradId == ISS_NORAD_ID -> R.string.desc_iss
                details.title.startsWith("Starlink") -> R.string.desc_starlink
                else -> R.string.desc_satellite
            },
        )
        details.kind == ObjectKind.CONSTELLATION ->
            stringResource(if (details.isZodiac) R.string.desc_constellation_zodiac else R.string.desc_constellation)
        else -> starDescription(details)
    }
}

/** Stjärnor: rang bland de ljusaste och stjärntyp, byggt av uppmätta värden. */
@Composable
private fun starDescription(details: ObjectDetails): String {
    val parts = ArrayList<String>(2)
    val rank = details.brightnessRank
    when {
        rank == 1 -> parts += stringResource(R.string.desc_star_rank_1)
        rank == 2 -> parts += stringResource(R.string.desc_star_rank_2)
        rank != null && rank <= 100 -> parts += stringResource(R.string.desc_star_rank, ordinal(rank))
    }
    details.spectralType?.let { code -> starTypeWords(code)?.let { parts += stringResource(R.string.desc_star_type, it) } }
    return parts.joinToString(" ")
}

/** "5:e" / "5th". */
@Composable
private fun ordinal(n: Int): String {
    val swedish = LocalConfiguration.current.locales[0].language == "sv"
    return if (swedish) {
        val lastTwo = n % 100
        val suffix = if ((n % 10 == 1 || n % 10 == 2) && lastTwo != 11 && lastTwo != 12) "a" else "e"
        "$n:$suffix"
    } else {
        val lastTwo = n % 100
        val suffix = when {
            lastTwo in 11..13 -> "th"
            n % 10 == 1 -> "st"
            n % 10 == 2 -> "nd"
            n % 10 == 3 -> "rd"
            else -> "th"
        }
        "$n$suffix"
    }
}

/**
 * Tolkar spektralklassen, t.ex. "M2Ib" → "röd superjätte". Bokstaven ger färgen (temperaturen),
 * romerska siffran ger storleksklassen. Okänd klass ger null.
 */
@Composable
fun starTypeWords(code: String): String? {
    val letter = code.firstOrNull()?.uppercaseChar() ?: return null
    val color = when (letter) {
        'O', 'B' -> R.string.star_color_blue
        'A' -> R.string.star_color_white
        'F' -> R.string.star_color_yellow_white
        'G' -> R.string.star_color_yellow
        'K' -> R.string.star_color_orange
        'M' -> R.string.star_color_red
        else -> return null
    }
    // Luminositetsklassen: den första romerska siffran efter temperaturdelen.
    val lum = Regex("(Ia|Ib|IV|V|III|II|I)").find(code.drop(1))?.value
    val size = when (lum) {
        "Ia", "Ib", "I" -> R.string.star_class_supergiant
        "II" -> R.string.star_class_bright_giant
        "III" -> R.string.star_class_giant
        "IV" -> R.string.star_class_subgiant
        "V" -> R.string.star_class_main
        else -> R.string.star_class_unknown
    }
    return stringResource(R.string.star_type_format, stringResource(color), stringResource(size))
}

/** "22° över horisonten i nordost" eller "Under horisonten just nu, i norr". */
@Composable
fun whereNow(details: ObjectDetails): String {
    val compass = stringArrayResource(R.array.compass_directions)
    val direction = compass[((details.azimuthDeg / 45.0).roundToInt() % 8 + 8) % 8]
    return if (details.altitudeDeg >= 0) {
        stringResource(R.string.where_above_horizon, details.altitudeDeg.roundToInt(), direction)
    } else {
        stringResource(R.string.where_below_horizon, direction)
    }
}

@Composable
fun factLabel(label: FactLabel): String = stringResource(
    when (label) {
        FactLabel.DISTANCE -> R.string.fact_distance
        FactLabel.LIGHT_TRAVEL -> R.string.fact_light_travel
        FactLabel.DIAMETER -> R.string.fact_diameter
        FactLabel.MASS -> R.string.fact_mass
        FactLabel.DAY_LENGTH -> R.string.fact_day_length
        FactLabel.YEAR_LENGTH -> R.string.fact_year_length
        FactLabel.ORBIT_EARTH -> R.string.fact_orbit_earth
        FactLabel.MOONS -> R.string.fact_moons
        FactLabel.TEMPERATURE -> R.string.fact_temperature
        FactLabel.BRIGHTNESS -> R.string.fact_brightness
        FactLabel.STAR_TYPE -> R.string.fact_star_type
        FactLabel.BRIGHTNESS_RANK -> R.string.fact_brightness_rank
        FactLabel.ILLUMINATED -> R.string.fact_illuminated
        FactLabel.NEXT_FULL_MOON -> R.string.fact_next_full_moon
        FactLabel.AGE -> R.string.fact_age
        FactLabel.RISES -> R.string.fact_rises
        FactLabel.SETS -> R.string.fact_sets
        FactLabel.RISE_SET -> R.string.fact_rise_set
        FactLabel.LATIN_NAME -> R.string.fact_latin_name
        FactLabel.BRIGHTEST_STAR -> R.string.fact_brightest_star
        FactLabel.GALAXY_TYPE -> R.string.kind_galaxy
        FactLabel.HEIGHT -> R.string.fact_height
        FactLabel.SPEED -> R.string.fact_speed
        FactLabel.VISIBILITY -> R.string.fact_visibility
        FactLabel.CATALOG -> R.string.fact_catalog
        FactLabel.SIZE -> R.string.fact_size
    },
)

@Composable
fun factValue(value: FactValue): String {
    val locale = LocalConfiguration.current.locales[0]
    fun num(x: Double, decimals: Int): String = NumberFormat.getInstance(locale).apply {
        maximumFractionDigits = decimals
        minimumFractionDigits = 0
    }.format(x)

    /** Lagom antal decimaler: 0,0123 → "0,012", 1,9 → "1,9", 317,8 → "318". */
    fun smart(x: Double): String = when {
        abs(x) < 0.1 -> num(x, 3)
        abs(x) < 10 -> num(x, 1)
        else -> num(x, 0)
    }

    return when (value) {
        is FactValue.Kilometers -> stringResource(R.string.value_km, num(roundSignificant(value.km), 0))
        is FactValue.MillionKilometers -> stringResource(R.string.value_million_km, smart(value.millionKm))
        is FactValue.LightYears -> stringResource(R.string.value_light_years, smart(value.lightYears))
        is FactValue.MillionLightYears -> stringResource(R.string.value_million_light_years, smart(value.millionLightYears))
        is FactValue.LightSeconds -> when {
            value.seconds < 90 -> stringResource(R.string.value_seconds, num(value.seconds, 1))
            value.seconds < 2 * 3600 -> stringResource(R.string.value_minutes, num(value.seconds / 60, 0))
            else -> stringResource(R.string.value_hours, num(value.seconds / 3600, 1))
        }
        is FactValue.LightLeftInYear -> stringResource(R.string.value_light_left_in_year, value.year)
        is FactValue.LightYearsAgo -> stringResource(R.string.value_light_years_ago, num(roundSignificant(value.years), 0))
        is FactValue.Magnitude -> stringResource(R.string.value_magnitude, num(value.magnitude, 1))
        is FactValue.EarthMasses -> stringResource(R.string.value_earth_masses, if (value.masses < 100) num(value.masses, if (value.masses < 0.1) 3 else 1) else num(value.masses, 0))
        is FactValue.Hours -> stringResource(R.string.value_hours, num(value.hours, 1))
        is FactValue.Days -> if (value.days > 700) {
            stringResource(R.string.value_years, num(value.days / 365.25, 1))
        } else {
            stringResource(R.string.value_days, smart(value.days))
        }
        is FactValue.Count -> if (value.atLeast) stringResource(R.string.value_count_at_least, value.count) else value.count.toString()
        is FactValue.Celsius -> stringResource(R.string.value_celsius, value.degrees)
        is FactValue.Percent -> stringResource(R.string.value_percent, value.percent)
        is FactValue.Clock -> DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
            .format(Instant.ofEpochMilli(value.epochMillis).atZone(ZoneId.systemDefault()))
        is FactValue.Date -> DateTimeFormatter.ofPattern("EEEE d MMMM", locale)
            .format(Instant.ofEpochMilli(value.epochMillis).atZone(ZoneId.systemDefault()))
            .replaceFirstChar { it.titlecase(locale) }
        is FactValue.BillionYears -> stringResource(R.string.value_billion_years, num(value.billions, 1))
        is FactValue.SpectralType -> (starTypeWords(value.code)?.replaceFirstChar { it.titlecase(locale) } ?: "") +
            " (${value.code.substringBefore(' ')})"
        is FactValue.BrightnessRank -> stringResource(R.string.value_rank, value.rank)
        is FactValue.KmPerSecond -> stringResource(R.string.value_km_per_second, num(value.kmPerSecond, 1))
        is FactValue.Visibility -> stringResource(
            when (value.state) {
                SatelliteVisibility.VISIBLE -> R.string.value_visible_now
                SatelliteVisibility.IN_SHADOW -> R.string.value_in_shadow
                SatelliteVisibility.DAYLIGHT -> R.string.value_too_bright
                SatelliteVisibility.BELOW_HORIZON -> R.string.value_below_horizon
            },
        )
        is FactValue.Text -> value.text
        is FactValue.Arcminutes -> stringResource(R.string.value_arcmin, num(value.arcminutes, 0))
        FactValue.NeverSets -> stringResource(R.string.value_never_sets)
        FactValue.NeverRises -> stringResource(R.string.value_never_rises)
    }
}

/** Avrundar till tre värdesiffror, så att 384 401 km blir 384 000 km och 2 537 000 blir 2 540 000. */
private fun roundSignificant(x: Double): Double {
    if (x < 1000) return x
    val magnitude = Math.pow(10.0, Math.floor(Math.log10(x)) - 2)
    return Math.round(x / magnitude) * magnitude
}

