package com.stellidex.app.ui

import android.graphics.ColorMatrixColorFilter
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/*
 * Rött nattläge: ögat behåller sitt mörkerseende i rött ljus. Gränssnittet görs rött på två sätt,
 * med samma matris så att tonen blir exakt densamma:
 *
 *  - Filtret ([nightRenderEffect]) läggs på lager vars innehåll har vanliga färger: himlens
 *    överlager, fotoläget, inställningssidan och innehållet i arken.
 *  - Schemat ([toNight]) används bara för det som ritas utanför filtrerade lager: arkfönstrets yta,
 *    scrim och handtag (Materials ModalBottomSheet öppnas i ett eget fönster som filtret inte når).
 *
 * Varje pixel ska färgas exakt en gång: använd aldrig toNight() inne i ett filtrerat lager.
 * Himlen själv görs röd i renderaren (SkyRenderer.nightMode) med samma viktning.
 */

/** Om nattläget är på (sätts av StellidexTheme). */
val LocalNightMode = staticCompositionLocalOf { false }

/**
 * Matrisen för [amount] 0 (vanliga färger) till 1 (helt rött), i Androids ColorMatrix-form (4 × 5,
 * kanaler 0–255). Rött = ljusheten med samma viktning som himlens shaders, förstärkt och sänkt: text
 * och ljusa detaljer blir klart röda, medan stora mörka ytor blir ännu mörkare och inte lyser upp.
 */
private fun nightMatrix(amount: Float): FloatArray {
    val t = amount.coerceIn(0f, 1f)
    val target = floatArrayOf(
        0.45f * GAIN, 0.45f * GAIN, 0.10f * GAIN, 0f, -DARKEN,
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    return FloatArray(20) { i ->
        val identity = if (i == 0 || i == 6 || i == 12 || i == 18) 1f else 0f
        identity + (target[i] - identity) * t
    }
}

/** Filtret för [amount] 0 (vanliga färger) till 1 (helt rött), eller null när det inte behövs. */
fun nightRenderEffect(amount: Float): RenderEffect? {
    if (amount <= 0.001f) return null
    return android.graphics.RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(nightMatrix(amount))).asComposeRenderEffect()
}

/** En färg genom nattmatrisen, precis som filtret gör med en pixel (kanaler 0–255, avrundat). */
fun Color.toNight(): Color {
    val m = nightMatrix(1f)
    val r = red * 255f
    val g = green * 255f
    val b = blue * 255f
    fun channel(row: Int) = ((m[row * 5] * r + m[row * 5 + 1] * g + m[row * 5 + 2] * b + m[row * 5 + 4]).coerceIn(0f, 255f) / 255f)
    return Color(channel(0), channel(1), channel(2), alpha)
}

/** Hela schemat genom nattmatrisen. Bara för ytor utanför filtrerade lager (se ovan). */
fun ColorScheme.toNight(): ColorScheme = copy(
    primary = primary.toNight(),
    onPrimary = onPrimary.toNight(),
    primaryContainer = primaryContainer.toNight(),
    onPrimaryContainer = onPrimaryContainer.toNight(),
    inversePrimary = inversePrimary.toNight(),
    secondary = secondary.toNight(),
    onSecondary = onSecondary.toNight(),
    secondaryContainer = secondaryContainer.toNight(),
    onSecondaryContainer = onSecondaryContainer.toNight(),
    tertiary = tertiary.toNight(),
    onTertiary = onTertiary.toNight(),
    tertiaryContainer = tertiaryContainer.toNight(),
    onTertiaryContainer = onTertiaryContainer.toNight(),
    background = background.toNight(),
    onBackground = onBackground.toNight(),
    surface = surface.toNight(),
    onSurface = onSurface.toNight(),
    surfaceVariant = surfaceVariant.toNight(),
    onSurfaceVariant = onSurfaceVariant.toNight(),
    surfaceTint = surfaceTint.toNight(),
    inverseSurface = inverseSurface.toNight(),
    inverseOnSurface = inverseOnSurface.toNight(),
    error = error.toNight(),
    onError = onError.toNight(),
    errorContainer = errorContainer.toNight(),
    onErrorContainer = onErrorContainer.toNight(),
    outline = outline.toNight(),
    outlineVariant = outlineVariant.toNight(),
    scrim = scrim.toNight(),
    surfaceBright = surfaceBright.toNight(),
    surfaceDim = surfaceDim.toNight(),
    surfaceContainer = surfaceContainer.toNight(),
    surfaceContainerHigh = surfaceContainerHigh.toNight(),
    surfaceContainerHighest = surfaceContainerHighest.toNight(),
    surfaceContainerLow = surfaceContainerLow.toNight(),
    surfaceContainerLowest = surfaceContainerLowest.toNight(),
)

private const val GAIN = 1.5f

/** Hur mycket mörka toner sänks (0–255). */
private const val DARKEN = 44f
