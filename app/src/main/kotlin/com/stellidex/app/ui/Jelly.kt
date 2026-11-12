package com.stellidex.app.ui

import androidx.compose.animation.core.Animatable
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
 */
fun Modifier.jelly(
    shape: Shape,
    top: Color = SkyColors.JellyTop,
    bottom: Color = SkyColors.JellyBottom,
    elevation: Dp = 8.dp,
    recessed: Boolean = false,
): Modifier {
    val raised = if (recessed || elevation == 0.dp) this else this.shadow(elevation, shape, clip = false, ambientColor = SkyColors.Shadow, spotColor = SkyColors.Shadow)
    return raised.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = Path().apply { addOutline(outline) }
        val body = Brush.verticalGradient(listOf(top, bottom))
        val sheen = Brush.radialGradient(
            0f to Color.White.copy(alpha = if (recessed) 0f else 0.20f),
            1f to Color.Transparent,
            center = Offset(size.width * 0.35f, size.height * 0.05f),
            radius = maxOf(size.width, size.height) * 0.75f,
        )
        val rimWidth = 1.25.dp.toPx()
        val rim = Brush.verticalGradient(
            if (recessed) {
                listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent, Color.White.copy(alpha = 0.10f))
            } else {
                listOf(Color.White.copy(alpha = 0.32f), Color.Transparent, Color.Black.copy(alpha = 0.28f))
            },
        )
        // Nedsänkt: en inre skugga längs överkanten.
        val innerShadow = Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.35f),
            0.35f to Color.Transparent,
        )
        onDrawBehind {
            drawOutline(outline, body)
            clipPath(path) {
                drawRect(sheen)
                if (recessed) drawRect(innerShadow)
            }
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
 * man släpper.
 */
fun Modifier.jellyPress(interactionSource: InteractionSource): Modifier = composed {
    val squash = remember { Animatable(0f) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            launch {
                when (interaction) {
                    is PressInteraction.Press -> squash.animateTo(1f, SkyMotion.settle())
                    is PressInteraction.Release, is PressInteraction.Cancel -> squash.animateTo(0f, SkyMotion.wobble())
                }
            }
        }
    }
    graphicsLayer {
        val s = squash.value
        scaleX = 1f + 0.06f * s
        scaleY = 1f - 0.09f * s
    }
}
