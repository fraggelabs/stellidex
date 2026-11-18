package com.stellidex.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.stellidex.app.R
import com.stellidex.render.SkyPalette

/**
 * Ett tema: himlens färger (toning, stjärnbildernas linjer och stjärnornas, planeternas och
 * satelliternas färger) och gränssnittets färgschema ([ui]).
 */
class SkyTheme(
    val id: String,
    val nameRes: Int,
    val free: Boolean,
    val zenith: Color,
    val horizon: Color,
    val constellation: Color,
    val star: Color,
    val wanderer: Color,
    val satellite: Color,
    /** Sorternas egna färger (bara i den färgkodade himlen skiljer de sig från stjärnornas). */
    val moon: Color = wanderer,
    val galaxy: Color = star,
    val nebula: Color = star,
    val cluster: Color = star,
    /** Färg betyder sort: stjärnorna vita och en teckenförklaring i lagerpanelen. */
    val colorCoded: Boolean = false,
    /** Gränssnittets färger, eller null för appens grafit och guld (Skymning). */
    private val ui: UiSeeds?,
) {
    /** Gränssnittets färgschema (alltid mörkt). */
    val scheme: androidx.compose.material3.ColorScheme get() = ui?.scheme ?: GraphiteGold

    val sky: SkyPalette = SkyPalette(zenith.rgb(), horizon.rgb(), constellation.rgb(), whiteStars = colorCoded)

    private fun Color.rgb() = floatArrayOf(red, green, blue)
}

/** Temat som gäller just nu. Läses av [SkyColors], så att allt som ritas byter färg direkt. */
object ThemeState {
    var current: SkyTheme by mutableStateOf(SkyThemes.DUSK)

    /** Ett låst tema man provar medan Utseende-arket är öppet (null = inget). */
    var preview: String? by mutableStateOf(null)

    /** Temat som ska gälla: det man provar, annars det valda om det är upplåst, annars standard. */
    fun resolve(chosenId: String, premium: Boolean): SkyTheme {
        preview?.let { return SkyThemes.byId(it) }
        val chosen = SkyThemes.byId(chosenId)
        return if (chosen.free || premium) chosen else SkyThemes.DUSK
    }
}

object SkyThemes {
    private fun c(hex: Long) = Color(0xFF000000 or hex)

    /** Standard: violett skymning. Ytorna har himlens violetta ton, accenten är en urvattnad pistasch. Lugnt. */
    val DUSK = SkyTheme(
        "dusk", R.string.theme_dusk, free = true,
        zenith = c(0x0C0C24), horizon = c(0x2F2D66), constellation = c(0xA9A6E8),
        star = c(0xECE8F6), wanderer = c(0xF3D79C), satellite = c(0xBFE6F5),
        ui = UiSeeds(primary = c(0xB4C8A2), secondary = c(0xA9A6E8), tertiary = c(0xF2A0B8), neutral = c(0x4A4870), neutralChroma = 6f),
    )

    val ALL: List<SkyTheme> = listOf(
        DUSK,
        // --- Lugna ---
        // Polarnatt: kallt blått och is, med en mild lavendel.
        SkyTheme(
            "polar", R.string.theme_polar, free = false,
            zenith = c(0x070E1A), horizon = c(0x1F3550), constellation = c(0x9DBBD9),
            star = c(0xF4F8FF), wanderer = c(0xEED9A4), satellite = c(0xCDEBFF),
            ui = UiSeeds(primary = c(0x8FB8E8), secondary = c(0x8E9CB2), tertiary = c(0xB9A7E0), neutral = c(0x5A6B85), neutralChroma = 5f),
        ),
        // Skog: mossgrönt och björk, varmt och dämpat.
        SkyTheme(
            "forest", R.string.theme_forest, free = false,
            zenith = c(0x060E09), horizon = c(0x1E3424), constellation = c(0x9FC49A),
            star = c(0xEEF3E6), wanderer = c(0xF0D79A), satellite = c(0xC6E6E0),
            ui = UiSeeds(primary = c(0x8DC59A), secondary = c(0x98A88F), tertiary = c(0xE0C08A), neutral = c(0x5B6B58), neutralChroma = 5f),
        ),
        // Grafit: nästan utan färg, silver och champagne. Lugnast, med tydligast kontrast.
        SkyTheme(
            "graphite", R.string.theme_graphite, free = false,
            zenith = c(0x060607), horizon = c(0x202226), constellation = c(0xA8ABB2),
            star = c(0xFFFFFF), wanderer = c(0xE8D6A8), satellite = c(0xD0E2EC),
            ui = UiSeeds(primary = c(0xC4C8D0), secondary = c(0xB3B6BD), tertiary = c(0xD6C7A6), neutral = c(0x606368), neutralChroma = 1.5f),
        ),
        // --- Färgglada ---
        // Norrsken: grönt sken vid horisonten, mint och violett.
        SkyTheme(
            "aurora", R.string.theme_aurora, free = false,
            zenith = c(0x02100F), horizon = c(0x0F4A3C), constellation = c(0xC29BFF),
            star = c(0xEFFFF8), wanderer = c(0xFFE08A), satellite = c(0x9FF0FF),
            ui = UiSeeds(primary = c(0x45E0A8), secondary = c(0x6FCFC0), tertiary = c(0xC77DFF), neutral = c(0x3E6B62), neutralChroma = 7f),
        ),
        // Solnedgång: plommon och korall, med bärnsten.
        SkyTheme(
            "sunset", R.string.theme_sunset, free = false,
            zenith = c(0x1A0920), horizon = c(0x6E2B4F), constellation = c(0xFFB38A),
            star = c(0xFFF1E6), wanderer = c(0xFFD36B), satellite = c(0xC9E4FF),
            ui = UiSeeds(primary = c(0xFF9E6E), secondary = c(0xE7A3B6), tertiary = c(0xFFD36B), neutral = c(0x7A5560), neutralChroma = 7f),
        ),
        // Nebulosa: magenta och lila, med cyan som kontrast.
        SkyTheme(
            "nebula", R.string.theme_nebula, free = false,
            zenith = c(0x12061F), horizon = c(0x4B1863), constellation = c(0xFF8FD8),
            star = c(0xFFF4FB), wanderer = c(0xFFD98A), satellite = c(0x8FF3FF),
            ui = UiSeeds(primary = c(0xF48FE0), secondary = c(0xB39CFF), tertiary = c(0x5EE6F0), neutral = c(0x6A4C7A), neutralChroma = 8f),
        ),
        // Lagun: turkos och citron, friskt och glatt.
        SkyTheme(
            "lagoon", R.string.theme_lagoon, free = false,
            zenith = c(0x021317), horizon = c(0x0D4752), constellation = c(0x7FE9E0),
            star = c(0xF2FFFD), wanderer = c(0xF8E36A), satellite = c(0xFFC2A8),
            ui = UiSeeds(primary = c(0x3FD9D0), secondary = c(0x82C3D6), tertiary = c(0xE8E06A), neutral = c(0x3F6870), neutralChroma = 6f),
        ),
        // --- Färgkodade: varje sorts objekt har sin egen färg, stjärnorna vita ---
        // Färgkodad: klara sortfärger på en lugn himmel och ett återhållet gränssnitt.
        SkyTheme(
            "coded", R.string.theme_coded, free = false,
            zenith = c(0x0A0D1C), horizon = c(0x232A48), constellation = c(0x8A93B8),
            star = c(0xFFFFFF), wanderer = c(0xFFD24D), satellite = c(0x4FE3FF),
            moon = c(0xE6E9F0), galaxy = c(0xFF7AC8), nebula = c(0xFF9A4D), cluster = c(0x6FA8FF),
            colorCoded = true,
            ui = UiSeeds(primary = c(0x8FA8FF), secondary = c(0x9AA3C2), tertiary = c(0xFFB86B), neutral = c(0x56607E), neutralChroma = 4f),
        ),
        // Kalejdoskop: samma sorter, mättade färger och ett färgstarkt gränssnitt.
        SkyTheme(
            "kaleido", R.string.theme_kaleido, free = false,
            zenith = c(0x0B0718), horizon = c(0x2A1846), constellation = c(0xB48CFF),
            star = c(0xFFFFFF), wanderer = c(0xFFE45C), satellite = c(0x5CF2FF),
            moon = c(0xF0F0FF), galaxy = c(0xFF5FA2), nebula = c(0xFF8A3D), cluster = c(0x4DA6FF),
            colorCoded = true,
            ui = UiSeeds(primary = c(0xB48CFF), secondary = c(0xFF8FB8), tertiary = c(0x7CFFB0), neutral = c(0x5E4C80), neutralChroma = 7f),
        ),
        // Sorbet: färgglatt i pastell, utan färgkodning.
        SkyTheme(
            "sorbet", R.string.theme_sorbet, free = false,
            zenith = c(0x150C22), horizon = c(0x4A2F5E), constellation = c(0xFFB3D9),
            star = c(0xFFF7FB), wanderer = c(0xFFE08A), satellite = c(0xA8F0E6),
            ui = UiSeeds(primary = c(0xFFA8D2), secondary = c(0xA8D8FF), tertiary = c(0xC8F0A0), neutral = c(0x6E5A80), neutralChroma = 8f),
        ),
        // --- Färgglada och färgkodade ---
        // Korallrev: turkos och korall runt en färgkodad himmel.
        SkyTheme(
            "reef", R.string.theme_reef, free = false,
            zenith = c(0x031418), horizon = c(0x0E4A55), constellation = c(0x6FE3D6),
            star = c(0xFFFFFF), wanderer = c(0xFFD84A), satellite = c(0x5CF0FF),
            moon = c(0xE8EEF2), galaxy = c(0xFF6FB5), nebula = c(0xFF8F4A), cluster = c(0x5C9CFF),
            colorCoded = true,
            ui = UiSeeds(primary = c(0x3FE0CF), secondary = c(0xFF8F7A), tertiary = c(0xFFD84A), neutral = c(0x3F6870), neutralChroma = 7f),
        ),
        // Tivoli: varmt och lekfullt, rosa, orange och gult.
        SkyTheme(
            "tivoli", R.string.theme_tivoli, free = false,
            zenith = c(0x1A0718), horizon = c(0x5A1A45), constellation = c(0xFFA0C8),
            star = c(0xFFFFFF), wanderer = c(0xFFE04D), satellite = c(0x6CF0FF),
            moon = c(0xF2EEF0), galaxy = c(0xFF5FA8), nebula = c(0xFF9440), cluster = c(0x6AA8FF),
            colorCoded = true,
            ui = UiSeeds(primary = c(0xFF7AB8), secondary = c(0xFFB066), tertiary = c(0xFFE04D), neutral = c(0x7A4D68), neutralChroma = 9f),
        ),
        // --- Färgglada och färgkodade, på en riktigt mörk himmel ---
        // Neon: nästan svart himmel och lysande neonfärger.
        SkyTheme(
            "neon", R.string.theme_neon, free = false,
            zenith = c(0x020104), horizon = c(0x0D0818), constellation = c(0x9A6CFF),
            star = c(0xFFFFFF), wanderer = c(0xFFF04D), satellite = c(0x3DF5FF),
            moon = c(0xEDEDF5), galaxy = c(0xFF3D9E), nebula = c(0xFF7A1F), cluster = c(0x3D8BFF),
            colorCoded = true,
            ui = UiSeeds(primary = c(0x3DF5FF), secondary = c(0xFF4DB8), tertiary = c(0xB8FF4D), neutral = c(0x2E2A3A), neutralChroma = 4f),
        ),
        // Svart hål: kolsvart himmel, glödande orange och violett.
        SkyTheme(
            "blackhole", R.string.theme_blackhole, free = false,
            zenith = c(0x000000), horizon = c(0x0A0608), constellation = c(0xC77A4D),
            star = c(0xFFFFFF), wanderer = c(0xFFD24D), satellite = c(0x4DE8FF),
            moon = c(0xE6E6EA), galaxy = c(0xFF5C9A), nebula = c(0xFF8A2E), cluster = c(0x5C94FF),
            colorCoded = true,
            ui = UiSeeds(primary = c(0xFF9A4D), secondary = c(0xB88CFF), tertiary = c(0xFFD24D), neutral = c(0x2A2426), neutralChroma = 3f),
        ),
        // Kosmos: djupaste blå natt, med elektriskt blått och guld.
        SkyTheme(
            "cosmos", R.string.theme_cosmos, free = false,
            zenith = c(0x01020A), horizon = c(0x070D24), constellation = c(0x6F8CFF),
            star = c(0xFFFFFF), wanderer = c(0xFFD966), satellite = c(0x4FF0FF),
            moon = c(0xE8ECF5), galaxy = c(0xFF6BC0), nebula = c(0xFF944D), cluster = c(0x5AA0FF),
            colorCoded = true,
            ui = UiSeeds(primary = c(0x7A9CFF), secondary = c(0xFFD966), tertiary = c(0xFF6BC0), neutral = c(0x262B40), neutralChroma = 5f),
        ),
    )

    fun byId(id: String): SkyTheme = ALL.firstOrNull { it.id == id } ?: DUSK
}
