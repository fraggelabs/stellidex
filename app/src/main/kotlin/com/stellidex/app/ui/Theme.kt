package com.stellidex.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R

/**
 * Stellidex utseende: "jelly". Mjukt, upplyst gelé som ligger ovanpå natten – djup, glans och lite
 * fysik – medan himlen själv förblir lugn och skarp.
 *
 * Färgerna är förankrade i ämnet: skymningens violett, lavendelljus, norrskensmint för det som är
 * på eller valt, och planetguld som bara används för sol, måne och planeter ute på himlen.
 */
object SkyColors {
    // Alla färger läses ur det valda temat ([ThemeState]), så att appen byter färg direkt.
    private val t get() = ThemeState.current

    /** Djupaste ytan (inställningssidan, under arket). */
    val Dusk: Color get() = t.dusk

    /** Gelé: ljusare upptill, mörkare nedtill. Används via [jelly]. */
    val JellyTop: Color get() = t.jellyTop
    val JellyBottom: Color get() = t.jellyBottom

    /** Inre gelé, en nivå ner: faktarader, sökfält. */
    val JellyInnerTop: Color get() = t.jellyInnerTop
    val JellyInnerBottom: Color get() = t.jellyInnerBottom

    /** Accenten (norrskensmint i standardtemat): det som är på eller valt. */
    val Aurora: Color get() = t.accent
    val OnAurora: Color get() = t.onAccent
    val AuroraTop: Color get() = t.accentTop

    /** Stjärnor och deras namn. */
    val Star: Color get() = t.star

    /** Stjärnbildernas namn och linjer. */
    val Constellation: Color get() = t.constellation

    /** Sol och planeter på himlen. */
    val Wanderer: Color get() = t.wanderer

    /** Månen, galaxer, nebulosor och stjärnhopar (egna färger i den färgkodade himlen). */
    val Moon: Color get() = t.moon
    val Galaxy: Color get() = t.galaxy
    val Nebula: Color get() = t.nebula
    val Cluster: Color get() = t.cluster

    /** Satelliter: kallt, isblått vitt – byggt av människor, inte en stjärna eller planet. */
    val Satellite: Color get() = t.satellite

    val OnSurface: Color get() = t.onSurface
    val OnSurfaceVariant: Color get() = t.onSurfaceVariant
    val Muted: Color get() = t.muted
    val Divider: Color get() = t.divider

    /** Liten etikett på gelé. */
    val Chip: Color get() = t.chip
    val OnChip: Color get() = t.onChip

    /** Färgad skugga under gelé – temats djupaste ton i stället för grått. */
    val Shadow: Color get() = t.shadow

    // Namn som används på flera ställen i appen.
    val Accent: Color get() = Aurora
    val OnAccent: Color get() = OnAurora
    val SurfaceHigh: Color get() = JellyTop
    val Sheet: Brush get() = Brush.verticalGradient(listOf(JellyTop, JellyBottom, Dusk))
    val Panel: Brush get() = Brush.verticalGradient(listOf(JellyInnerTop, JellyInnerBottom))
}

/** Nunito är ett variabelt typsnitt: en fil med alla vikter. Helt rundade ändar, som gelé-formerna. */
@OptIn(ExperimentalTextApi::class)
val Nunito = FontFamily(
    listOf(400, 500, 600, 700, 800).map { w ->
        Font(R.font.nunito, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private fun nightSky(): ColorScheme = darkColorScheme(
    primary = SkyColors.Aurora,
    onPrimary = SkyColors.OnAurora,
    primaryContainer = androidx.compose.ui.graphics.lerp(SkyColors.Aurora, SkyColors.Dusk, 0.6f),
    onPrimaryContainer = SkyColors.AuroraTop,
    secondary = SkyColors.Constellation,
    onSecondary = SkyColors.Dusk,
    secondaryContainer = SkyColors.Chip,
    onSecondaryContainer = SkyColors.OnChip,
    background = SkyColors.Dusk,
    onBackground = SkyColors.OnSurface,
    surface = SkyColors.JellyBottom,
    onSurface = SkyColors.OnSurface,
    surfaceVariant = SkyColors.JellyInnerTop,
    onSurfaceVariant = SkyColors.OnSurfaceVariant,
    surfaceContainerLowest = SkyColors.Dusk,
    surfaceContainerLow = androidx.compose.ui.graphics.lerp(SkyColors.Dusk, SkyColors.JellyBottom, 0.5f),
    surfaceContainer = SkyColors.JellyBottom,
    surfaceContainerHigh = SkyColors.JellyTop,
    surfaceContainerHighest = SkyColors.Chip,
    outline = SkyColors.Muted,
    outlineVariant = SkyColors.Chip,
    error = Color(0xFFFFB4AB),
)

/** En familj; kontrasten kommer från vikten. */
private val SkyTypography = Typography().let { base ->
    fun TextStyle.n(weight: Int) = copy(fontFamily = Nunito, fontWeight = FontWeight(weight))
    base.copy(
        displayLarge = base.displayLarge.n(800),
        displayMedium = base.displayMedium.n(800),
        displaySmall = base.displaySmall.n(800),
        headlineLarge = base.headlineLarge.n(800),
        headlineMedium = base.headlineMedium.n(800),
        headlineSmall = base.headlineSmall.n(800).copy(fontSize = 26.sp),
        titleLarge = base.titleLarge.n(700),
        titleMedium = base.titleMedium.n(700),
        titleSmall = base.titleSmall.n(700),
        bodyLarge = base.bodyLarge.n(400).copy(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = base.bodyMedium.n(400).copy(fontSize = 15.sp, lineHeight = 22.sp),
        bodySmall = base.bodySmall.n(400),
        labelLarge = base.labelLarge.n(700).copy(fontSize = 16.sp),
        labelMedium = base.labelMedium.n(600),
        labelSmall = base.labelSmall.n(600),
    )
}

/** Stora objektnamn på arket. */
object SkyType {
    val Hero = TextStyle(fontFamily = Nunito, fontWeight = FontWeight(800), fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.5).sp)
    val SheetTitle = Hero
}

/**
 * Textstilar för etiketterna som ritas direkt på himlen. TextMotion.Animated: texten får ligga
 * mellan hela pixlar, så att namnen glider lika mjukt som stjärnorna i stället för att stega en
 * pixel i taget och se darriga ut när man vrider runt.
 */
object SkyLabelStyles {
    val Constellation = TextStyle(textMotion = TextMotion.Animated, fontFamily = Nunito, fontWeight = FontWeight(600), fontSize = 15.sp, letterSpacing = 0.4.sp)
    val ConstellationLit = TextStyle(textMotion = TextMotion.Animated, fontFamily = Nunito, fontWeight = FontWeight(700), fontSize = 19.sp, letterSpacing = 0.4.sp)
    val Star = TextStyle(textMotion = TextMotion.Animated, fontFamily = Nunito, fontWeight = FontWeight(600), fontSize = 12.sp)
    val Wanderer = TextStyle(textMotion = TextMotion.Animated, fontFamily = Nunito, fontWeight = FontWeight(700), fontSize = 16.sp)

    /** Det man tryckt på: namnet blir stort, så att det syns vad som är valt. */
    val Selected = TextStyle(textMotion = TextMotion.Animated, fontFamily = Nunito, fontWeight = FontWeight(800), fontSize = 22.sp)
    val Cardinal = TextStyle(textMotion = TextMotion.Animated, fontFamily = Nunito, fontWeight = FontWeight(800), fontSize = 15.sp)
    val CardinalMinor = TextStyle(textMotion = TextMotion.Animated, fontFamily = Nunito, fontWeight = FontWeight(700), fontSize = 12.sp)
}

/** Rörelser. Jelly svänger lite mer än vanliga Expressive-fjädrar: tryck ihop, studsa tillbaka. */
object SkyMotion {
    /** Något som sväller ut ur sin knapp (filterpanelen, inställningssidan): rapp, med en svikt förbi. */
    fun <T> pop() = spring<T>(dampingRatio = 0.62f, stiffness = 620f)

    /** Samma sak på väg tillbaka in i knappen: utan svikt. */
    fun <T> popClose() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1000f)

    /** Gelé som svänger: när en yta trycks ihop eller sväller ut. */
    fun <T> wobble() = spring<T>(dampingRatio = 0.42f, stiffness = 600f)
    fun <T> bouncy() = spring<T>(dampingRatio = 0.62f, stiffness = 600f)
    fun <T> settle() = spring<T>(dampingRatio = 0.85f, stiffness = 600f)
}

/** Rundning efter roll – inte samma radie överallt. */
object SkyShapes {
    val Panel = 28.dp
    val Sheet = 36.dp
    val Inner = 18.dp
    val Chip = 12.dp
}

private val MaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(SkyShapes.Inner),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(SkyShapes.Panel),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StellidexTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = nightSky(),
        motionScheme = MotionScheme.expressive(),
        typography = SkyTypography,
        shapes = MaterialShapes,
    ) {
        // Inga grå Android-markeringar (ripple) någonstans i appen: allt man trycker på svarar som gelé.
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalRippleConfiguration provides null, content = content)
    }
}
