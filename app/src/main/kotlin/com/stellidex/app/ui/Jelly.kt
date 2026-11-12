package com.stellidex.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Gelé: appens material. En tät, upplyst yta med djup:
 *  - toning från ljusare topp till mörkare botten,
 *  - en mjuk glans i övre delen (som ljus som går in i gelén),
 *  - en ljus kant överst och en mörkare kant nederst, så att ytan ser upphöjd ut,
 *  - en färgad (violett, inte grå) skugga under – större ju högre ytan ligger.
 *
 * @param elevation hur högt ytan ligger: knapp ~8 dp, panel ~16 dp, ark ~24 dp
 * @param recessed nedsänkt i stället för upphöjd (strömbrytarens spår, sökfält): skuggan hamnar inuti
 * @param sheen den ljusa fläcken upptill. Regel: bara på ytor som ligger direkt på himlen
 *   (huvudpanelerna, faktaarket, knapparna i hörnen) – de ska få djup. Det som ligger inuti en
 *   panel (faktarutan, piller, strömbrytare) är slätt, så att det inte tävlar med panelen.
 */
fun Modifier.jelly(
    shape: Shape,
    top: Color = SkyColors.JellyTop,
    bottom: Color = SkyColors.JellyBottom,
    elevation: Dp = 8.dp,
    recessed: Boolean = false,
    sheen: Boolean = !recessed,
): Modifier {
    val raised = if (recessed || elevation == 0.dp) this else this.shadow(elevation, shape, clip = false, ambientColor = SkyColors.Shadow, spotColor = SkyColors.Shadow)
    return raised.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = Path().apply { addOutline(outline) }
        // Toning, glansfläck och ljus överkant ritas i en shader med dithering, så att de stora mjuka
        // övergångarna (faktaarket) inte får ränder. Glansfläcken hålls lika stor som på en panel
        // även på stora ytor, annars bleks hela ytan.
        val surface = JellySurfaceShader().brush(
            height = size.height,
            top = top,
            bottom = bottom,
            sheenCenter = if (size.height > 400.dp.toPx()) Offset(size.width * 0.35f, 40.dp.toPx()) else Offset(size.width * 0.35f, size.height * 0.05f),
            sheenRadius = (maxOf(size.width, size.height) * 0.75f).coerceAtMost(220.dp.toPx()),
            sheenAlpha = if (sheen) 0.20f else 0f,
            // Mjuk ljus överkant, som panelernas: gelén fångar ljuset där den böjer sig uppåt.
            glowHeight = minOf(14.dp.toPx(), size.height / 2f),
            glowAlpha = if (sheen) 0.10f else 0f,
        )
        val rimWidth = 1.25.dp.toPx()
        val rim = Brush.verticalGradient(
            if (recessed) {
                listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent, Color.White.copy(alpha = 0.10f))
            } else {
                // Aldrig helt genomskinlig på mitten, så att ramen syns hela vägen runt.
                listOf(Color.White.copy(alpha = 0.34f), SkyColors.OnSurface.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.30f))
            },
        )
        // Nedsänkt: en inre skugga längs överkanten.
        val innerShadow = Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.35f),
            0.35f to Color.Transparent,
        )
        onDrawBehind {
            drawOutline(outline, surface)
            if (recessed) clipPath(path) { drawRect(innerShadow) }
            drawPath(path, rim, style = Stroke(width = rimWidth))
        }
    }
}

private fun Path.addOutline(outline: Outline) {
    when (outline) {
        is Outline.Rectangle -> addRect(outline.rect)
        is Outline.Rounded -> addRoundRect(outline.roundRect)
        is Outline.Generic -> addPath(outline.path)
    }
}

/**
 * Tryck som gelé: ytan trycks ihop (bredare och lägre) medan man håller, och svänger tillbaka när
 * man släpper – förbi viloläget (smalare och högre) och tillbaka några gånger.
 *
 * Ett snabbt tryck hinner inte trycka ihop ytan märkbart innan fingret släpper, så vid släpp görs
 * hoptryckningen klart först. Då studsar knappen likadant oavsett hur kort trycket var.
 */
fun Modifier.jellyPress(interactionSource: InteractionSource, strength: Float = 1f): Modifier = composed {
    val squash = remember { Animatable(0f) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            launch {
                when (interaction) {
                    is PressInteraction.Press -> squash.animateTo(1f, SkyMotion.settle())
                    is PressInteraction.Release -> {
                        if (squash.value < 0.85f) squash.animateTo(1f, tween(70, easing = FastOutSlowInEasing))
                        squash.animateTo(0f, SkyMotion.wobble())
                    }
                    is PressInteraction.Cancel -> squash.animateTo(0f, SkyMotion.wobble())
                }
            }
        }
    }
    graphicsLayer {
        val s = squash.value
        scaleX = 1f + 0.06f * s * strength
        scaleY = 1f - 0.09f * s * strength
    }
}
