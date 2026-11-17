package com.stellidex.app.sky

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stellidex.app.R
import com.stellidex.app.ui.ListGroup
import com.stellidex.app.ui.SheetTitle
import com.stellidex.app.ui.SwitchRow
import com.stellidex.data.Layers

/**
 * Lagren: vad som visas på himlen, en rad per sak med en strömbrytare. Valen sparas till nästa gång.
 */
@Composable
fun ColumnScope.LayersPanelContent(layers: Layers, onChange: ((Layers) -> Layers) -> Unit) {
    SheetTitle(stringResource(R.string.layers_title))
    val rows: List<Triple<Int, Int, Pair<Boolean, (Layers) -> Layers>>> = listOf(
        Triple(R.drawable.ic_constellation, R.string.layer_constellation_lines, layers.constellationLines to { it: Layers -> it.copy(constellationLines = !it.constellationLines) }),
        Triple(R.drawable.ic_label, R.string.layer_constellation_names, layers.constellationNames to { it: Layers -> it.copy(constellationNames = !it.constellationNames) }),
        Triple(R.drawable.ic_star, R.string.layer_stars, layers.stars to { it: Layers -> it.copy(stars = !it.stars) }),
        Triple(R.drawable.ic_planet, R.string.layer_solar_system, layers.solarSystem to { it: Layers -> it.copy(solarSystem = !it.solarSystem) }),
        Triple(R.drawable.ic_galaxy, R.string.layer_milky_way, layers.milkyWay to { it: Layers -> it.copy(milkyWay = !it.milkyWay) }),
        Triple(R.drawable.ic_nebula, R.string.layer_galaxy, layers.galaxy to { it: Layers -> it.copy(galaxy = !it.galaxy) }),
        Triple(R.drawable.ic_satellite, R.string.layer_iss, layers.iss to { it: Layers -> it.copy(iss = !it.iss) }),
        Triple(R.drawable.ic_starlink, R.string.layer_starlink, layers.starlink to { it: Layers -> it.copy(starlink = !it.starlink) }),
    )
    ListGroup(count = rows.size, modifier = Modifier.padding(horizontal = 16.dp)) { shapes ->
        rows.forEachIndexed { i, (icon, label, state) ->
            SwitchRow(icon, stringResource(label), state.first, shapes(i)) { onChange(state.second) }
        }
    }
}
