package com.stellidex.app.photo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import com.stellidex.app.R
import com.stellidex.app.ui.Spacing

/** Fotolägets flikar. */
enum class PhotoTab { TONIGHT, TARGETS, MOON, CAMERA, EVENTS }

private val TAB_ICONS = listOf(R.drawable.ic_star, R.drawable.ic_galaxy, R.drawable.ic_night, R.drawable.ic_camera, R.drawable.ic_aurora)

/** Flikarna som Materials navigeringsrad längst ner, som i telefonens egna appar. */
@Composable
fun PhotoTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    ShortNavigationBar(modifier) {
        labels.forEachIndexed { index, label ->
            ShortNavigationBarItem(
                selected = index == selected,
                onClick = { onSelect(index) },
                icon = { Icon(painterResource(TAB_ICONS[index]), contentDescription = null) },
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

/**
 * Flikarna som Materials navigeringsräls till vänster, på skärmar från medium (plattan, telefonen
 * liggande). Hopfälld: ikon med namnet under, som navigeringsraden. På en låg skärm (telefonen
 * liggande, eller med förstorad text) ryms inte alla fem flikarna: då går rälsen att rulla.
 */
@Composable
fun PhotoRail(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    WideNavigationRail(modifier) {
        Column(
            Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            labels.forEachIndexed { index, label ->
                WideNavigationRailItem(
                    selected = index == selected,
                    onClick = { onSelect(index) },
                    icon = { Icon(painterResource(TAB_ICONS[index]), contentDescription = null) },
                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    railExpanded = false,
                )
            }
        }
    }
}
