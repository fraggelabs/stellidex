package com.stellidex.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Stellidex utseende. Förebilden är tryckta stjärnatlaser: djupblå natt, kallvita stjärnor och
 * EN varm accentfärg (bärnsten) som är reserverad för "vandrarna" – sol, måne, planeter – och för
 * det man har valt. Himlen har alltid samma färger; därför används inte systemets dynamiska färger här.
 */
object SkyColors {
    /** Fixstjärnornas namn. */
    val StarLabel = Color(0xFFDCE3F5)

    /** Stjärnbildernas namn och linjer. */
    val ConstellationLabel = Color(0xFF8FA6E0)

    /** Sol, måne, planeter och markering. */
    val Wanderer = Color(0xFFF2C078)

    /** Väderstrecken längs horisonten. */
    val Horizon = Color(0xFF9DB4D6)
}

private val NightSky: ColorScheme = darkColorScheme(
    primary = SkyColors.Wanderer,
    onPrimary = Color(0xFF3B2700),
    primaryContainer = Color(0xFF54390A),
    onPrimaryContainer = Color(0xFFFFDDB0),
    secondary = SkyColors.ConstellationLabel,
    onSecondary = Color(0xFF0E1D45),
    secondaryContainer = Color(0xFF263563),
    onSecondaryContainer = Color(0xFFDCE3FF),
    background = Color(0xFF03040A),
    onBackground = Color(0xFFE4E8F5),
    surface = Color(0xFF0B0F1E),
    onSurface = Color(0xFFE4E8F5),
    surfaceVariant = Color(0xFF1C2238),
    onSurfaceVariant = Color(0xFFAEB7D0),
    surfaceContainerLowest = Color(0xFF060814),
    surfaceContainerLow = Color(0xFF0E1223),
    surfaceContainer = Color(0xFF12172B),
    surfaceContainerHigh = Color(0xFF1A2038),
    surfaceContainerHighest = Color(0xFF232A45),
    outline = Color(0xFF5B6585),
    outlineVariant = Color(0xFF2B3350),
    error = Color(0xFFFFB4AB),
)

/** Titlar i serif (som i en atlas), all löptext i systemets vanliga typsnitt. */
private val SkyTypography = Typography().let { base ->
    base.copy(
        headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp),
        headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
        titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif),
    )
}

/** Textstilar för etiketterna som ritas direkt på himlen. */
object SkyLabelStyles {
    val Constellation = TextStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 13.sp, letterSpacing = 1.6.sp)
    val Star = TextStyle(fontSize = 11.sp, letterSpacing = 0.2.sp)
    val Wanderer = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
    val Cardinal = TextStyle(fontFamily = FontFamily.Serif, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    val CardinalMinor = TextStyle(fontFamily = FontFamily.Serif, fontSize = 12.sp)
    val Heading = TextStyle(fontFamily = FontFamily.Serif, fontSize = 16.sp, letterSpacing = 0.3.sp)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StellidexTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = NightSky,
        motionScheme = MotionScheme.expressive(),
        typography = SkyTypography,
        content = content,
    )
}
