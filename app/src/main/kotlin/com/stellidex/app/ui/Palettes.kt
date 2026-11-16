package com.stellidex.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.stellidex.app.R
import com.stellidex.render.SkyPalette

/**
 * Ett färgtema: gelén, texten, accenten och himlen. De inre gelé-nivåerna, etiketterna och
 * skiljelinjerna räknas fram ur grundfärgerna, så att varje tema bara behöver sina tolv färger.
 */
class SkyTheme(
    val id: String,
    val nameRes: Int,
    val free: Boolean,
    val dusk: Color,
    val jellyTop: Color,
    val jellyBottom: Color,
    val accent: Color,
    val onAccent: Color,
    val accentTop: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val muted: Color,
    val shadow: Color,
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
    val jellyInnerTop: Color = lerp(jellyTop, jellyBottom, 0.45f)
    val jellyInnerBottom: Color = lerp(jellyBottom, dusk, 0.1f)
    val chip: Color = lerp(jellyTop, muted, 0.28f)
    val onChip: Color = lerp(onSurface, onSurfaceVariant, 0.4f)
    val divider: Color = onSurfaceVariant.copy(alpha = 0.12f)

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
        dusk = c(0x1C1D3F), jellyTop = c(0x3E3F75), jellyBottom = c(0x2A2B57),
        accent = c(0x8FE3C9), onAccent = c(0x0F2C25), accentTop = c(0xB4F0DC),
        onSurface = c(0xEDEBFC), onSurfaceVariant = c(0xC9C5F5), muted = c(0x8C89C4), shadow = c(0x0A0A24),
        zenith = c(0x0C0C24), horizon = c(0x2F2D66), constellation = c(0xA9A6E8),
        star = c(0xECE8F6), wanderer = c(0xF3D79C), satellite = c(0xBFE6F5),
    )

    val ALL: List<SkyTheme> = listOf(
        DUSK,
        SkyTheme(
            "coded", R.string.theme_coded, free = false,
            dusk = c(0x1C1D3F), jellyTop = c(0x3E3F75), jellyBottom = c(0x2A2B57),
            accent = c(0x8FE3C9), onAccent = c(0x0F2C25), accentTop = c(0xB4F0DC),
            onSurface = c(0xEDEBFC), onSurfaceVariant = c(0xC9C5F5), muted = c(0x8C89C4), shadow = c(0x0A0A24),
            zenith = c(0x0C0C24), horizon = c(0x2F2D66), constellation = c(0xA9A6E8),
            star = c(0xFFFFFF), wanderer = c(0xF6D77E), satellite = c(0x8FE8FF),
            moon = c(0xD9DEE8), galaxy = c(0xF28FD0), nebula = c(0xF5A26B), cluster = c(0x8FB4FF),
            colorCoded = true,
        ),
        SkyTheme(
            "deepsea", R.string.theme_deepsea, free = false,
            dusk = c(0x0E1E2E), jellyTop = c(0x1F4A63), jellyBottom = c(0x15334A),
            accent = c(0x7FE7E0), onAccent = c(0x06302E), accentTop = c(0xB5F4EF),
            onSurface = c(0xE6F6FB), onSurfaceVariant = c(0xB4DCE8), muted = c(0x6F9DB0), shadow = c(0x04111C),
            zenith = c(0x06121E), horizon = c(0x173D55), constellation = c(0x8FC6DC),
            star = c(0xE8F4F8), wanderer = c(0xF2D69A), satellite = c(0xC7ECF7),
        ),
        SkyTheme(
            "sunset", R.string.theme_sunset, free = false,
            dusk = c(0x2A1730), jellyTop = c(0x5A2F5C), jellyBottom = c(0x3F2145),
            accent = c(0xFFB38A), onAccent = c(0x3A1608), accentTop = c(0xFFD2B8),
            onSurface = c(0xFCEEF2), onSurfaceVariant = c(0xEBC6D6), muted = c(0xB0849E), shadow = c(0x14070F),
            zenith = c(0x1A0B1F), horizon = c(0x5C2A4E), constellation = c(0xE3A9C6),
            star = c(0xFBEDEA), wanderer = c(0xFFD98F), satellite = c(0xD6E4F5),
        ),
        SkyTheme(
            "graphite", R.string.theme_graphite, free = false,
            dusk = c(0x141518), jellyTop = c(0x34363C), jellyBottom = c(0x24262A),
            accent = c(0xA6D8FF), onAccent = c(0x0B2233), accentTop = c(0xCFEAFF),
            onSurface = c(0xEDEDEF), onSurfaceVariant = c(0xC3C5CB), muted = c(0x8A8D95), shadow = c(0x050506),
            zenith = c(0x08090B), horizon = c(0x26282D), constellation = c(0x9A9CA3),
            star = c(0xF0F0F0), wanderer = c(0xE6D3A3), satellite = c(0xC9DDE8),
        ),
        SkyTheme(
            "aurora", R.string.theme_aurora, free = false,
            dusk = c(0x0C1A1A), jellyTop = c(0x1F4140), jellyBottom = c(0x152E2E),
            accent = c(0x7CF5A6), onAccent = c(0x06301A), accentTop = c(0xB8FAD0),
            onSurface = c(0xE8FAF1), onSurfaceVariant = c(0xBFE6D4), muted = c(0x79A898), shadow = c(0x031010),
            zenith = c(0x041010), horizon = c(0x163A35), constellation = c(0xB39DF0),
            star = c(0xE9F7F0), wanderer = c(0xF2DA9A), satellite = c(0xC4ECF5),
        ),
        SkyTheme(
            "polar", R.string.theme_polar, free = false,
            dusk = c(0x16202E), jellyTop = c(0x3A4D66), jellyBottom = c(0x27364A),
            accent = c(0xCDEBFF), onAccent = c(0x0F2436), accentTop = c(0xEAF6FF),
            onSurface = c(0xF2F8FF), onSurfaceVariant = c(0xCCDCEC), muted = c(0x8EA3BA), shadow = c(0x070D16),
            zenith = c(0x0A1220), horizon = c(0x2B415C), constellation = c(0xA7C4E0),
            star = c(0xFFFFFF), wanderer = c(0xF0DCA8), satellite = c(0xD9F1FF),
        ),
        SkyTheme(
            "observatory", R.string.theme_observatory, free = false,
            dusk = c(0x12141F), jellyTop = c(0x2E3247), jellyBottom = c(0x1F2233),
            accent = c(0xE3B45C), onAccent = c(0x2E1E04), accentTop = c(0xF2D49A),
            onSurface = c(0xF3EEE2), onSurfaceVariant = c(0xD6CDB8), muted = c(0x9A9283), shadow = c(0x06070D),
            zenith = c(0x080A12), horizon = c(0x262A40), constellation = c(0xC9B07A),
            star = c(0xF4EFE2), wanderer = c(0xF2D69A), satellite = c(0xC8DCE8),
        ),
        SkyTheme(
            "rose", R.string.theme_rose, free = false,
            dusk = c(0x2A1E2E), jellyTop = c(0x5C4466), jellyBottom = c(0x43304C),
            accent = c(0xF4B6D2), onAccent = c(0x3B0E24), accentTop = c(0xFAD5E6),
            onSurface = c(0xFCF0F7), onSurfaceVariant = c(0xE6CFE6), muted = c(0xAE92B3), shadow = c(0x120A14),
            zenith = c(0x180F1C), horizon = c(0x4E3758), constellation = c(0xD3B6E8),
            star = c(0xFBF1F6), wanderer = c(0xF5DCA4), satellite = c(0xD4E6F5),
        ),
        SkyTheme(
            "forest", R.string.theme_forest, free = false,
            dusk = c(0x121C16), jellyTop = c(0x2E4535), jellyBottom = c(0x1F3126),
            accent = c(0xB9E07A), onAccent = c(0x1C2A08), accentTop = c(0xD6F0AE),
            onSurface = c(0xEEF4EA), onSurfaceVariant = c(0xC9DBC4), muted = c(0x8AA08A), shadow = c(0x050A07),
            zenith = c(0x07100A), horizon = c(0x22382A), constellation = c(0xA3C4A0),
            star = c(0xEFF3E8), wanderer = c(0xF2D69A), satellite = c(0xC8E6E6),
        ),
    )

    fun byId(id: String): SkyTheme = ALL.firstOrNull { it.id == id } ?: DUSK
}
