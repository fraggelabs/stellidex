package com.stellidex.app.sky

import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Faktakortet på en bred, låg skärm (telefonen liggande, surfplattan): en fristående panel
 * vid högerkanten i stället för ett ark nerifrån – annars täcker kortet det man just tryckt på.
 *
 * Den glider in från kanten med Materials fjäder. Dra den åt höger, tryck på krysset eller på tom
 * himmel för att stänga.
 *
 * @param panelWidth panelens bredd; [SkyScreen] håller pilen och knapparna fria från den
 */
@Composable
fun BoxScope.ObjectSidePanel(
    details: ObjectDetails?,
    insets: WindowInsets,
    panelWidth: Dp,
    onClose: () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    // Hur långt inne panelen är: 0 = utanför kanten, 1 = på plats (strax över 1 under svikten).
    val progress = remember { Animatable(0f) }
    // Hur långt man dragit den åt höger med fingret (pixlar).
    val drag = remember { Animatable(0f) }
    val openSpec = androidx.compose.material3.MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    var shown by remember { mutableStateOf<ObjectDetails?>(null) }
    if (details != null) shown = details

    LaunchedEffect(details != null) {
        if (details != null) {
            drag.snapTo(0f)
            progress.animateTo(1f, openSpec)
        } else {
            // Ut med ökande fart och hela vägen förbi kanten (även skuggan), så att den inte kryper
            // sista biten och sedan blinkar bort.
            progress.animateTo(0f, tween(CLOSE_MS, easing = FastOutLinearInEasing))
            shown = null
        }
    }
    val content = shown ?: return
    val travel = with(density) { (panelWidth + PANEL_MARGIN * 2 + SHADOW_ROOM).toPx() }

    Box(
        Modifier
            .align(Alignment.CenterEnd)
            .windowInsetsPadding(insets)
            .padding(PANEL_MARGIN)
            .width(panelWidth)
            .fillMaxHeight()
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta -> scope.launch { drag.snapTo((drag.value + delta).coerceAtLeast(0f)) } },
                onDragStopped = { velocity ->
                    // Långt nog eller snabbt nog åt höger: stäng. Annars studsar den tillbaka.
                    if (drag.value > travel * 0.3f || velocity > 1500f) onClose() else drag.animateTo(0f, openSpec)
                },
            )
            .graphicsLayer {
                val p = progress.value
                translationX = (1f - p.coerceAtMost(1f)) * travel + drag.value
            },
    ) {
        ObjectSheetContent(content, onClose = onClose, onPeekHeight = {}, sidePanel = true)
    }
}

/** Luften mellan panelen och skärmens kanter. */
val PANEL_MARGIN = 12.dp

/** Så långt skuggan breder ut sig runt panelen; den ska också ut ur bild när panelen stängs. */
private val SHADOW_ROOM = 40.dp

private const val CLOSE_MS = 260
