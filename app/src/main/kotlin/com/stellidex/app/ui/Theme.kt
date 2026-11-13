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
    /** Djupaste ytan (inställningssidan, under arket). */
    val Dusk = Color(0xFF1C1D3F)

    /** Gelé: ljusare upptill, mörkare nedtill. Används via [jelly]. */
    val JellyTop = Color(0xFF3E3F75)
    val JellyBottom = Color(0xFF2A2B57)

    /** Inre gelé, en nivå ner: faktarader, sökfält. */
    val JellyInnerTop = Color(0xFF34356A)
    val JellyInnerBottom = Color(0xFF2B2C5A)

    /** Norrsken: det som är på eller valt. */
    val Aurora = Color(0xFF8FE3C9)
    val OnAurora = Color(0xFF0F2C25)

    /** Stjärnor och deras namn: vitt med en aning lavendel. */
    val Star = Color(0xFFECE8F6)

    /** Stjärnbildernas namn och linjer. */
    val Constellation = Color(0xFFA9A6E8)

    /** Sol, måne och planeter på himlen. */
    val Wanderer = Color(0xFFF3D79C)

    /** Satelliter: kallt, isblått vitt – byggt av människor, inte en stjärna eller planet. */
    val Satellite = Color(0xFFBFE6F5)

    val OnSurface = Color(0xFFEDEBFC)
    val OnSurfaceVariant = Color(0xFFC9C5F5)
    val Muted = Color(0xFF8C89C4)
    val Divider = Color(0x1FC9C5F5)

    /** Liten etikett på gelé ("Planet i Oxen"). */
    val Chip = Color(0xFF4A4B8E)
    val OnChip = Color(0xFFE2DFFC)

    /** Färgad skugga under gelé – djupt violett i stället för grått. */
    val Shadow = Color(0xFF0A0A24)

    // Namn som används på flera ställen i appen.
    val Accent = Aurora
    val OnAccent = OnAurora
    val SurfaceHigh = JellyTop
    val Sheet = Brush.verticalGradient(listOf(JellyTop, JellyBottom, Dusk))
    val Panel = Brush.verticalGradient(listOf(JellyInnerTop, JellyInnerBottom))
}

/** Nunito är ett variabelt typsnitt: en fil med alla vikter. Helt rundade ändar, som gelé-formerna. */
@OptIn(ExperimentalTextApi::class)
val Nunito = FontFamily(
    listOf(400, 500, 600, 700, 800).map { w ->
        Font(R.font.nunito, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private val NightSky: ColorScheme = darkColorScheme(
    primary = SkyColors.Aurora,
    onPrimary = SkyColors.OnAurora,
    primaryContainer = Color(0xFF235A4C),
    onPrimaryContainer = Color(0xFFC4F5E5),
    secondary = SkyColors.Constellation,
    onSecondary = Color(0xFF1E1E4A),
    secondaryContainer = SkyColors.Chip,
    onSecondaryContainer = SkyColors.OnChip,
    background = SkyColors.Dusk,
    onBackground = SkyColors.OnSurface,
    surface = SkyColors.JellyBottom,
    onSurface = SkyColors.OnSurface,
    surfaceVariant = SkyColors.JellyInnerTop,
    onSurfaceVariant = SkyColors.OnSurfaceVariant,
    surfaceContainerLowest = SkyColors.Dusk,
    surfaceContainerLow = Color(0xFF232450),
    surfaceContainer = SkyColors.JellyBottom,
    surfaceContainerHigh = SkyColors.JellyTop,
    surfaceContainerHighest = Color(0xFF4A4B85),
    outline = SkyColors.Muted,
    outlineVariant = Color(0xFF45467E),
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
        colorScheme = NightSky,
        motionScheme = MotionScheme.expressive(),
        typography = SkyTypography,
        shapes = MaterialShapes,
    ) {
        // Inga grå Android-markeringar (ripple) någonstans i appen: allt man trycker på svarar som gelé.
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalRippleConfiguration provides null, content = content)
    }
}
