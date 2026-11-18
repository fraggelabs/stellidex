package com.stellidex.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Ett temas gränssnittsfärger, som frön. Av varje frö byggs en tonpalett (färgton och mättnad från
 * fröet, ljusheten 0–100), och det mörka schemat tar sina roller ur paletterna med Materials toner:
 * accent i ton 80, behållare i ton 30, ytor i ton 4–24.
 *
 * Tonen är L* i CIELAB, precis som tonen i Materials HCT, så kontrasten mellan rollerna blir
 * densamma som i Materials egna scheman. Färgtonen räknas också i CIELAB (inte CAM16 som i HCT),
 * vilket räcker för att hålla fröets färg.
 *
 * @param primary accenten (knappar, valda saker, kompassen)
 * @param secondary tonade knappar, valda flikar och chips
 * @param tertiary en tredje färg för kontraster
 * @param neutral ytornas färgton; mättnaden anges av [neutralChroma]
 * @param neutralChroma hur färgade ytorna är: 0 grå, runt 4 som Material, högre mer färgade
 */
class UiSeeds(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val neutral: Color,
    val neutralChroma: Float,
) {
    private val p = TonalPalette.of(primary)
    private val s = TonalPalette.of(secondary)
    private val t = TonalPalette.of(tertiary)
    private val n = TonalPalette(TonalPalette.hueOf(neutral), neutralChroma)
    private val nv = TonalPalette(TonalPalette.hueOf(neutral), neutralChroma * 2f)

    val scheme: ColorScheme by lazy {
        darkColorScheme(
            primary = p[80], onPrimary = p[20], primaryContainer = p[30], onPrimaryContainer = p[90], inversePrimary = p[40],
            secondary = s[80], onSecondary = s[20], secondaryContainer = s[30], onSecondaryContainer = s[90],
            tertiary = t[80], onTertiary = t[20], tertiaryContainer = t[30], onTertiaryContainer = t[90],
            background = n[6], onBackground = n[90], surface = n[6], onSurface = n[90],
            surfaceVariant = nv[30], onSurfaceVariant = nv[80], surfaceTint = p[80],
            inverseSurface = n[90], inverseOnSurface = n[20], outline = nv[60], outlineVariant = nv[30],
            scrim = Color.Black, surfaceBright = n[24], surfaceDim = n[6],
            surfaceContainerLowest = n[4], surfaceContainerLow = n[10], surfaceContainer = n[12],
            surfaceContainerHigh = n[17], surfaceContainerHighest = n[22],
            primaryFixed = p[90], primaryFixedDim = p[80], onPrimaryFixed = p[10], onPrimaryFixedVariant = p[30],
            secondaryFixed = s[90], secondaryFixedDim = s[80], onSecondaryFixed = s[10], onSecondaryFixedVariant = s[30],
            tertiaryFixed = t[90], tertiaryFixedDim = t[80], onTertiaryFixed = t[10], onTertiaryFixedVariant = t[30],
        )
    }

}

/**
 * En tonpalett: en färgton och en mättnad, i alla ljusheter. [get] med ton 0–100 ger färgen; går
 * mättnaden inte att visa i den tonen (utanför sRGB) sänks den tills färgen går.
 */
internal class TonalPalette(private val hue: Float, private val chroma: Float) {
    operator fun get(tone: Int): Color = lch(tone.toFloat(), chroma, hue)

    companion object {
        fun of(seed: Color): TonalPalette {
            val (_, a, b) = lab(seed)
            return TonalPalette(atan2(b, a), hypot(a, b))
        }

        fun hueOf(seed: Color): Float {
            val (_, a, b) = lab(seed)
            return atan2(b, a)
        }
    }
}

// --- sRGB ↔ CIELAB (D65) ---

private const val EPS = 216f / 24389f
private const val KAPPA = 24389f / 27f
private const val XN = 0.95047f
private const val ZN = 1.08883f

private fun linear(c: Float) = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

private fun gamma(c: Float) = if (c <= 0.0031308f) 12.92f * c else 1.055f * c.pow(1f / 2.4f) - 0.055f

/** En färg i CIELAB: L*, a*, b*. */
internal fun lab(color: Color): Triple<Float, Float, Float> {
    val r = linear(color.red)
    val g = linear(color.green)
    val b = linear(color.blue)
    val x = (0.4124564f * r + 0.3575761f * g + 0.1804375f * b) / XN
    val y = 0.2126729f * r + 0.7151522f * g + 0.0721750f * b
    val z = (0.0193339f * r + 0.1191920f * g + 0.9503041f * b) / ZN
    fun f(t: Float) = if (t > EPS) cbrt(t) else (KAPPA * t + 16f) / 116f
    val fx = f(x)
    val fy = f(y)
    val fz = f(z)
    return Triple(116f * fy - 16f, 500f * (fx - fy), 200f * (fy - fz))
}

/** Linjärt sRGB för L*, a*, b* (kan hamna utanför 0–1). */
private fun linearRgb(l: Float, a: Float, b: Float): FloatArray {
    val fy = (l + 16f) / 116f
    val fx = fy + a / 500f
    val fz = fy - b / 200f
    val xr = if (fx * fx * fx > EPS) fx * fx * fx else (116f * fx - 16f) / KAPPA
    val yr = if (l > KAPPA * EPS) fy * fy * fy else l / KAPPA
    val zr = if (fz * fz * fz > EPS) fz * fz * fz else (116f * fz - 16f) / KAPPA
    val x = xr * XN
    val z = zr * ZN
    return floatArrayOf(
        3.2404542f * x - 1.5371385f * yr - 0.4985314f * z,
        -0.9692660f * x + 1.8760108f * yr + 0.0415560f * z,
        0.0556434f * x - 0.2040259f * yr + 1.0572252f * z,
    )
}

/** En färg med ljusheten [l] (0–100), mättnaden [chroma] och färgtonen [hue] (radianer); mättnaden sänks tills den ryms i sRGB. */
internal fun lch(l: Float, chroma: Float, hue: Float): Color {
    fun rgb(c: Float) = linearRgb(l, c * cos(hue), c * sin(hue))
    fun fits(v: FloatArray) = v.all { it in -0.0001f..1.0001f }
    var c = chroma
    var v = rgb(c)
    if (!fits(v)) {
        var lo = 0f
        var hi = chroma
        repeat(24) {
            val mid = (lo + hi) / 2f
            if (fits(rgb(mid))) lo = mid else hi = mid
        }
        c = lo
        v = rgb(c)
    }
    return Color(gamma(v[0].coerceIn(0f, 1f)), gamma(v[1].coerceIn(0f, 1f)), gamma(v[2].coerceIn(0f, 1f)))
}
