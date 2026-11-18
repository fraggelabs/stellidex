package com.stellidex.app.ui

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.sp

/**
 * Stellidex tema: Material 3 Expressive rakt av, med telefonens typsnitt och Materials former och
 * rörelser (MotionScheme.expressive) i hela appen.
 *
 * Färgerna kommer från det valda temat ([ThemeState], Palettes.kt), alltid i ett mörkt schema, eftersom appen används ute på natten.
 * Med [dynamicColor] används telefonens färger (Material You) i stället. Nattläget tvingar alltid
 * fram grafit och guld, som sedan färgas rött (se NightMode.kt), så att den röda tonen blir
 * densamma i alla teman.
 */
@Composable
fun StellidexTheme(
    dynamicColor: Boolean = false,
    night: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // Telefonens färger finns från Android 12; i nattläget gäller alltid grafit och guld,
    // så att den röda tonen blir densamma oavsett tema och bakgrundsbild.
    val scheme = when {
        night -> GraphiteGold
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            dynamicDarkColorScheme(context)
        else -> ThemeState.current.scheme
    }
    CompositionLocalProvider(LocalNightMode provides night) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            typography = Typography(),
            shapes = Shapes(),
            content = content,
        )
    }
}

/**
 * Systemfältens ikoner på en sida med gränssnittets yta (inställningarna, fotoläget): ljusa, eftersom
 * gränssnittet alltid är mörkt. Himlen sköter sina egna; när sidan stängs återställs det som gällde innan.
 */
@Composable
fun SurfaceSystemBars() {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view) {
        val window = (view.context as? android.app.Activity)?.window ?: return@DisposableEffect onDispose { }
        val bars = androidx.core.view.WindowCompat.getInsetsController(window, view)
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }
}

/**
 * Grafit och guld: neutrala grå ytor och en guldbrun accent, med Materials mörka tonroller
 * (accent i ton 80, text på accent i ton 20, behållare i ton 30 med text i ton 90, ytor i ton 4–24).
 */
internal val GraphiteGold: ColorScheme = darkColorScheme(
    primary = Color(0xFFE6C27E),
    onPrimary = Color(0xFF3F2E04),
    primaryContainer = Color(0xFF5B4416),
    onPrimaryContainer = Color(0xFFFFDFA8),
    inversePrimary = Color(0xFF775A21),
    secondary = Color(0xFFD6C4A2),
    onSecondary = Color(0xFF3A2F17),
    secondaryContainer = Color(0xFF51452B),
    onSecondaryContainer = Color(0xFFF3E0BC),
    tertiary = Color(0xFFE8BEA2),
    onTertiary = Color(0xFF442A16),
    tertiaryContainer = Color(0xFF5D402A),
    onTertiaryContainer = Color(0xFFFFDCC6),
    background = Color(0xFF131313),
    onBackground = Color(0xFFE5E2E1),
    surface = Color(0xFF131313),
    onSurface = Color(0xFFE5E2E1),
    surfaceVariant = Color(0xFF474644),
    onSurfaceVariant = Color(0xFFCAC6C0),
    surfaceTint = Color(0xFFE6C27E),
    inverseSurface = Color(0xFFE5E2E1),
    inverseOnSurface = Color(0xFF313030),
    outline = Color(0xFF94908A),
    outlineVariant = Color(0xFF494744),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF3A3939),
    surfaceDim = Color(0xFF131313),
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = Color(0xFF1C1B1B),
    surfaceContainer = Color(0xFF201F1F),
    surfaceContainerHigh = Color(0xFF2A2A29),
    surfaceContainerHighest = Color(0xFF353534),
)

/**
 * Himlens färger: stjärnor, stjärnbilder, planeter och de andra sorternas egna färger. De följer
 * himmelstemat ([ThemeState]), inte gränssnittets färgschema.
 */
object SkyColors {
    private val t get() = ThemeState.current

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
}

/**
 * Textstilar för etiketterna som ritas direkt på himlen. TextMotion.Animated: texten får ligga
 * mellan hela pixlar, så att namnen glider lika mjukt som stjärnorna i stället för att stega en
 * pixel i taget och se darriga ut när man vrider runt.
 */
object SkyLabelStyles {
    val Constellation = TextStyle(textMotion = TextMotion.Animated, fontWeight = FontWeight.Medium, fontSize = 15.sp, letterSpacing = 0.4.sp)
    val ConstellationLit = TextStyle(textMotion = TextMotion.Animated, fontWeight = FontWeight.Medium, fontSize = 19.sp, letterSpacing = 0.4.sp)
    val Star = TextStyle(textMotion = TextMotion.Animated, fontWeight = FontWeight.Medium, fontSize = 12.sp)
    val Wanderer = TextStyle(textMotion = TextMotion.Animated, fontWeight = FontWeight.Medium, fontSize = 16.sp)

    /** Det man tryckt på: namnet blir stort, så att det syns vad som är valt. */
    val Selected = TextStyle(textMotion = TextMotion.Animated, fontWeight = FontWeight.Medium, fontSize = 22.sp)
    val Cardinal = TextStyle(textMotion = TextMotion.Animated, fontWeight = FontWeight.Medium, fontSize = 15.sp)
    val CardinalMinor = TextStyle(textMotion = TextMotion.Animated, fontWeight = FontWeight.Medium, fontSize = 12.sp)
}
