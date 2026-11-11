package com.stellidex.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stellidex.astro.GeoLocation
import com.stellidex.astro.SkyCalculator
import com.stellidex.catalog.CatalogFormat
import java.util.Locale

/**
 * Etapp 0: en tom app som bevisar att alla delar hänger ihop – modulerna bygger, den inbakade
 * katalogen går att läsa och astronomibiblioteket räknar. Ersätts av himmelsvyn i etapp 1.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = Color.Black)) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    FoundationCheckScreen()
                }
            }
        }
    }
}

@Composable
private fun FoundationCheckScreen() {
    val context = LocalContext.current
    val starCount = remember {
        CatalogFormat.readStars(context.assets.open("stars.bin").use { it.readBytes() }).size
    }
    val constellationCount = remember {
        CatalogFormat.readConstellations(context.assets.open("constellations.bin").use { it.readBytes() }).size
    }
    val sunAltitude = remember {
        val stockholm = GeoLocation(latitudeDeg = 59.3293, longitudeDeg = 18.0686)
        SkyCalculator.sunPosition(System.currentTimeMillis(), stockholm).altitudeDeg
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall)
        Text(stringResource(R.string.stage0_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.stage0_star_count, starCount))
        Text(stringResource(R.string.stage0_constellation_count, constellationCount))
        Text(stringResource(R.string.stage0_sun_altitude, String.format(Locale.getDefault(), "%.1f", sunAltitude)))
    }
}
