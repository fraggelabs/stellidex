package com.stellidex.app.sky

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.data.Layers

/**
 * Filterpanelens innehåll: vad som visas på himlen, en rad per sak med en strömbrytare.
 * Bara det som syns på himlen – inga andra inställningar. Valen sparas till nästa gång.
 * Vintergatan hamnar här när den byggs.
 */
@Composable
fun ColumnScope.LayersPanelContent(layers: Layers, onChange: ((Layers) -> Layers) -> Unit) {
    Text(
        stringResource(R.string.layers_title),
        fontFamily = Nunito,
        fontSize = 20.sp,
        fontWeight = FontWeight(800),
        color = SkyColors.OnSurface,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 6.dp),
    )
    JellyToggleRow(R.drawable.ic_constellation, stringResource(R.string.layer_constellation_lines), layers.constellationLines) {
        onChange { it.copy(constellationLines = !it.constellationLines) }
    }
    JellyToggleRow(R.drawable.ic_label, stringResource(R.string.layer_constellation_names), layers.constellationNames) {
        onChange { it.copy(constellationNames = !it.constellationNames) }
    }
    JellyToggleRow(R.drawable.ic_star, stringResource(R.string.layer_stars), layers.stars) {
        onChange { it.copy(stars = !it.stars) }
    }
    JellyToggleRow(R.drawable.ic_planet, stringResource(R.string.layer_solar_system), layers.solarSystem) {
        onChange { it.copy(solarSystem = !it.solarSystem) }
    }
    JellyToggleRow(R.drawable.ic_galaxy, stringResource(R.string.layer_milky_way), layers.milkyWay) {
        onChange { it.copy(milkyWay = !it.milkyWay) }
    }
    JellyToggleRow(R.drawable.ic_nebula, stringResource(R.string.layer_galaxy), layers.galaxy) {
        onChange { it.copy(galaxy = !it.galaxy) }
    }
    JellyToggleRow(R.drawable.ic_satellite, stringResource(R.string.layer_iss), layers.iss) {
        onChange { it.copy(iss = !it.iss) }
    }
    JellyToggleRow(R.drawable.ic_starlink, stringResource(R.string.layer_starlink), layers.starlink) {
        onChange { it.copy(starlink = !it.starlink) }
    }
}
