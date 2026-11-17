package com.stellidex.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.stellidex.app.R
import com.stellidex.render.SkyPalette

/**
 * Ett himmelstema: himlens toning, stjärnbildernas linjer och stjärnornas, planeternas och
 * satelliternas färger. Gränssnittet har sitt eget färgschema (se StellidexTheme).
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
) {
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

    val DUSK = SkyTheme(
        "dusk", R.string.theme_dusk, free = true,
        zenith = c(0x0C0C24), horizon = c(0x2F2D66), constellation = c(0xA9A6E8),
        star = c(0xECE8F6), wanderer = c(0xF3D79C), satellite = c(0xBFE6F5),
    )

    val ALL: List<SkyTheme> = listOf(
        DUSK,
        SkyTheme(
            "coded", R.string.theme_coded, free = false,
            zenith = c(0x0C0C24), horizon = c(0x2F2D66), constellation = c(0xA9A6E8),
            star = c(0xFFFFFF), wanderer = c(0xF6D77E), satellite = c(0x8FE8FF),
            moon = c(0xD9DEE8), galaxy = c(0xF28FD0), nebula = c(0xF5A26B), cluster = c(0x8FB4FF),
            colorCoded = true,
        ),
        SkyTheme(
            "deepsea", R.string.theme_deepsea, free = false,
            zenith = c(0x06121E), horizon = c(0x173D55), constellation = c(0x8FC6DC),
            star = c(0xE8F4F8), wanderer = c(0xF2D69A), satellite = c(0xC7ECF7),
        ),
        SkyTheme(
            "sunset", R.string.theme_sunset, free = false,
            zenith = c(0x1A0B1F), horizon = c(0x5C2A4E), constellation = c(0xE3A9C6),
            star = c(0xFBEDEA), wanderer = c(0xFFD98F), satellite = c(0xD6E4F5),
        ),
        SkyTheme(
            "graphite", R.string.theme_graphite, free = false,
            zenith = c(0x08090B), horizon = c(0x26282D), constellation = c(0x9A9CA3),
            star = c(0xF0F0F0), wanderer = c(0xE6D3A3), satellite = c(0xC9DDE8),
        ),
        SkyTheme(
            "aurora", R.string.theme_aurora, free = false,
            zenith = c(0x041010), horizon = c(0x163A35), constellation = c(0xB39DF0),
            star = c(0xE9F7F0), wanderer = c(0xF2DA9A), satellite = c(0xC4ECF5),
        ),
        SkyTheme(
            "polar", R.string.theme_polar, free = false,
            zenith = c(0x0A1220), horizon = c(0x2B415C), constellation = c(0xA7C4E0),
            star = c(0xFFFFFF), wanderer = c(0xF0DCA8), satellite = c(0xD9F1FF),
        ),
        SkyTheme(
            "observatory", R.string.theme_observatory, free = false,
            zenith = c(0x080A12), horizon = c(0x262A40), constellation = c(0xC9B07A),
            star = c(0xF4EFE2), wanderer = c(0xF2D69A), satellite = c(0xC8DCE8),
        ),
        SkyTheme(
            "rose", R.string.theme_rose, free = false,
            zenith = c(0x180F1C), horizon = c(0x4E3758), constellation = c(0xD3B6E8),
            star = c(0xFBF1F6), wanderer = c(0xF5DCA4), satellite = c(0xD4E6F5),
        ),
        SkyTheme(
            "forest", R.string.theme_forest, free = false,
            zenith = c(0x07100A), horizon = c(0x22382A), constellation = c(0xA3C4A0),
            star = c(0xEFF3E8), wanderer = c(0xF2D69A), satellite = c(0xC8E6E6),
        ),
    )

    fun byId(id: String): SkyTheme = ALL.firstOrNull { it.id == id } ?: DUSK
}
