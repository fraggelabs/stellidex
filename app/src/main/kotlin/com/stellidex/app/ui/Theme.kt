package com.stellidex.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.stellidex.data.ThemeMode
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
 * Färgerna är Stellidex egna, grafit och guld, i ett mörkt och ett ljust schema. Mörkt är standard
 * eftersom appen används ute på natten. Med [dynamicColor] används telefonens färger (Material You)
 * i stället. Nattläget tvingar alltid fram det mörka schemat, som sedan färgas rött (se NightMode.kt).
 */
@Composable
fun StellidexTheme(
    mode: ThemeMode = ThemeMode.DARK,
    dynamicColor: Boolean = false,
    night: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = night || when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    // Telefonens färger finns från Android 12; i nattläget gäller alltid Stellidex mörka schema,
    // så att den röda tonen blir densamma oavsett bakgrundsbild.
    val scheme = when {
        dynamicColor && !night && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> GraphiteGold
        else -> GraphiteGoldLight
    }
    CompositionLocalProvider(LocalDarkTheme provides dark, LocalNightMode provides night) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            typography = Typography(),
            shapes = Shapes(),
            content = content,
        )
    }
}

/** Om gränssnittet just nu är mörkt (MaterialTheme säger det inte själv), t.ex. för systemfältens ikoner. */
val LocalDarkTheme = staticCompositionLocalOf { true }

/**
 * Systemfältens ikoner på en sida med gränssnittets yta (inställningarna, fotoläget): mörka ikoner på
 * ljust tema, ljusa på mörkt. Himlen är alltid mörk och sköter sina egna; när sidan stängs återställs
 * det som gällde innan.
 */
@Composable
fun SurfaceSystemBars() {
    val view = androidx.compose.ui.platform.LocalView.current
    val lightSurface = !LocalDarkTheme.current
    androidx.compose.runtime.DisposableEffect(view, lightSurface) {
        val window = (view.context as? android.app.Activity)?.window ?: return@DisposableEffect onDispose { }
        val bars = androidx.core.view.WindowCompat.getInsetsController(window, view)
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = lightSurface
        bars.isAppearanceLightNavigationBars = lightSurface
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }
}

/**
 * Grafit och guld, ljust: samma tonpaletter som det mörka schemat, med Materials ljusa tonroller
 * (accent i ton 40, text på accent i ton 100, behållare i ton 90 med text i ton 30, ytor i ton 98–90).
 */
private val GraphiteGoldLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF775A21),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDFA8),
    onPrimaryContainer = Color(0xFF5B4416),
    inversePrimary = Color(0xFFE6C27E),
    secondary = Color(0xFF6B5C3F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF3E0BC),
    onSecondaryContainer = Color(0xFF51452B),
    tertiary = Color(0xFF785640),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCC6),
    onTertiaryContainer = Color(0xFF5D402A),
    background = Color(0xFFFCF9F8),
    onBackground = Color(0xFF1C1B1B),
    surface = Color(0xFFFCF9F8),
    onSurface = Color(0xFF1C1B1B),
    surfaceVariant = Color(0xFFE6E2DC),
    onSurfaceVariant = Color(0xFF4A4741),
    surfaceTint = Color(0xFF775A21),
    inverseSurface = Color(0xFF313030),
    inverseOnSurface = Color(0xFFF3F0EF),
    outline = Color(0xFF7B7771),
    outlineVariant = Color(0xFFCBC6BF),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFCF9F8),
    surfaceDim = Color(0xFFDCD9D8),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F3F2),
    surfaceContainer = Color(0xFFF0EDEC),
    surfaceContainerHigh = Color(0xFFEAE7E6),
    surfaceContainerHighest = Color(0xFFE5E2E1),
)

/**
 * Grafit och guld, mörkt: neutrala grå ytor och en guldbrun accent, med Materials mörka tonroller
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
