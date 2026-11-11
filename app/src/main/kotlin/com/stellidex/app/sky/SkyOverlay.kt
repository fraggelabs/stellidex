package com.stellidex.app.sky

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyLabelStyles
import com.stellidex.render.FrameCamera
import com.stellidex.render.SkyRenderer

/** En etikett som faktiskt ritades i senaste bildrutan – används för att känna av tryck på namn. */
class PlacedLabel(val bounds: Rect, val obj: SkyObject)

/**
 * Textlagret ovanpå himlen: namn på stjärnbilder, stjärnor och planeter, väderstreck och siktet runt
 * det valda objektet. Ritas om varje bildruta med kameran från den bildruta OpenGL just ritade.
 *
 * @param placed fylls på med de etiketter som ritades (läses av tryckhanteringen)
 */
@Composable
fun SkyOverlay(
    renderer: SkyRenderer,
    constellationLabels: List<SkyLabel>,
    starLabels: List<SkyLabel>,
    bodyLabels: List<SkyLabel>,
    andromedaLabel: SkyLabel,
    /** Åtta väderstreck medurs från norr: korta ("NV") för horisonten, utskrivna ("nordväst") för avläsningen. */
    compassShort: List<String>,
    compassWords: List<String>,
    /** Höjden på systemfältet högst upp, så att avläsningen hamnar under klockan. */
    topInsetPx: Int,
    selection: ObjectDetails?,
    placed: MutableList<PlacedLabel>,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val layouts = remember { HashMap<String, TextLayoutResult>() }

    // En räknare som ändras varje bildruta; att läsa den i ritkoden gör att bara ritningen görs om.
    var frameTick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { frameTick = it }
    }

    // Siktet "landar" med en liten studs varje gång ett nytt objekt väljs.
    val reticle = remember { Animatable(0f) }
    LaunchedEffect(selection?.obj) {
        reticle.snapTo(0f)
        if (selection != null) {
            reticle.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
        }
    }

    Canvas(modifier.fillMaxSize()) {
        frameTick // läs av för att ritas om varje bildruta
        val camera = renderer.frameCamera ?: return@Canvas
        val point = FloatArray(2)
        val occupied = ArrayList<Rect>(48)
        placed.clear()
        // Håll ytan för väderstrecksavläsningen högst upp fri från andra etiketter.
        occupied += Rect(
            left = size.width / 2f - 96.dp.toPx(),
            top = 0f,
            right = size.width / 2f + 96.dp.toPx(),
            bottom = topInsetPx + 48.dp.toPx(),
        )

        fun layout(text: String, style: TextStyle, key: String): TextLayoutResult =
            layouts.getOrPut(key + text) { measurer.measure(text, style) }

        /** Ritar en etikett om den får plats utan att krocka med en redan ritad. */
        fun label(label: SkyLabel, style: TextStyle, key: String, color: Color, centered: Boolean, offsetPx: Float) {
            if (!camera.projectEquatorial(label.x, label.y, label.z, point)) return
            if (point[0] < -40f || point[0] > size.width + 40f || point[1] < -20f || point[1] > size.height + 20f) return
            val text = layout(label.text, style, key)
            val topLeft = if (centered) {
                Offset(point[0] - text.size.width / 2f, point[1] - text.size.height / 2f)
            } else {
                Offset(point[0] + offsetPx, point[1] - text.size.height / 2f)
            }
            val bounds = Rect(topLeft, androidx.compose.ui.geometry.Size(text.size.width.toFloat(), text.size.height.toFloat()))
            val padded = bounds.inflate(4.dp.toPx())
            if (occupied.any { it.overlaps(padded) }) return
            occupied += padded
            placed += PlacedLabel(padded, label.obj)
            // Det som står under horisonten tonas ner, så att blicken dras till det som faktiskt syns.
            val visible = if (camera.isBelowHorizon(label.x, label.y, label.z)) 0.38f else 1f
            drawText(text, color = color.copy(alpha = color.alpha * visible), topLeft = topLeft)
        }

        // Ordningen avgör vem som vinner när etiketter krockar: viktigast först.
        for (body in bodyLabels) {
            label(body, SkyLabelStyles.Wanderer, "w", SkyColors.Wanderer, centered = false, offsetPx = 14.dp.toPx())
        }

        // Ju mer inzoomat, desto fler stjärnor får namn.
        val starNameLimit = 1.6f + (60f / camera.fovDeg) * 0.9f
        for (star in starLabels) {
            if (star.magnitude > starNameLimit) break // listan är sorterad ljusast först
            label(star, SkyLabelStyles.Star, "s", SkyColors.StarLabel.copy(alpha = 0.82f), centered = false, offsetPx = 9.dp.toPx())
        }
        label(andromedaLabel, SkyLabelStyles.Star, "s", SkyColors.StarLabel.copy(alpha = 0.7f), centered = false, offsetPx = 16.dp.toPx())

        for (constellation in constellationLabels) {
            label(constellation, SkyLabelStyles.Constellation, "c", SkyColors.ConstellationLabel.copy(alpha = 0.72f), centered = true, offsetPx = 0f)
        }

        drawCompassPoints(camera, compassShort, measurer, layouts)
        drawHeadingReadout(camera, compassWords, topInsetPx, measurer, layouts)
        selection?.let { drawReticle(camera, it, reticle.value) }
    }
}

/** Väderstrecken strax ovanför horisontlinjen: N, Ö, S, V tydligt och NO, SO, SV, NV lite svagare. */
private fun DrawScope.drawCompassPoints(
    camera: FrameCamera,
    labels: List<String>,
    measurer: TextMeasurer,
    layouts: HashMap<String, TextLayoutResult>,
) {
    val point = FloatArray(2)
    for (i in labels.indices) {
        val azimuth = Math.toRadians(i * 45.0)
        // Ritas 4° under horisonten: på marken, nedanför trädlinjen.
        val x = kotlin.math.sin(azimuth).toFloat() * LABEL_COS
        val y = kotlin.math.cos(azimuth).toFloat() * LABEL_COS
        if (!camera.projectWorld(x, y, LABEL_SIN, point)) continue
        val main = i % 2 == 0
        val style = if (main) SkyLabelStyles.Cardinal else SkyLabelStyles.CardinalMinor
        val text = layouts.getOrPut((if (main) "k" else "m") + labels[i]) { measurer.measure(labels[i], style) }
        drawText(
            text,
            color = SkyColors.Horizon.copy(alpha = if (main) 1f else 0.6f),
            topLeft = Offset(point[0] - text.size.width / 2f, point[1] - text.size.height / 2f),
        )
    }
}

private val LABEL_SIN = kotlin.math.sin(Math.toRadians(-4.0)).toFloat()
private val LABEL_COS = kotlin.math.cos(Math.toRadians(-4.0)).toFloat()

/**
 * Högst upp: åt vilket väderstreck telefonen pekar just nu, t.ex. "312° nordväst", med en liten
 * markering som visar att det gäller bildens mitt.
 */
private fun DrawScope.drawHeadingReadout(
    camera: FrameCamera,
    words: List<String>,
    topInsetPx: Int,
    measurer: TextMeasurer,
    layouts: HashMap<String, TextLayoutResult>,
) {
    val heading = camera.headingDeg()
    val degrees = heading.toInt() % 360
    val word = words[((heading / 45f + 0.5f).toInt()) % 8]
    val label = "$degrees° $word"
    val text = layouts.getOrPut("h$label") { measurer.measure(label, SkyLabelStyles.Heading) }
    val top = topInsetPx + 10.dp.toPx()
    val centerX = size.width / 2f
    drawLine(SkyColors.Wanderer, Offset(centerX, top), Offset(centerX, top + 7.dp.toPx()), 1.5.dp.toPx())
    drawText(text, color = SkyColors.StarLabel, topLeft = Offset(centerX - text.size.width / 2f, top + 10.dp.toPx()))
}

/** Siktet: en tunn ring med fyra skalstreck, som i en stjärnatlas. */
private fun DrawScope.drawReticle(camera: FrameCamera, selection: ObjectDetails, progress: Float) {
    val point = FloatArray(2)
    val d = selection.direction
    if (!camera.projectEquatorial(d[0], d[1], d[2], point)) return
    val center = Offset(point[0], point[1])
    // Startar stort och drar ihop sig mot objektet.
    val radius = (if (selection.kind == ObjectKind.CONSTELLATION) 34.dp else 20.dp).toPx() * (2f - progress)
    val color = SkyColors.Wanderer.copy(alpha = progress.coerceIn(0f, 1f))
    val stroke = 1.25.dp.toPx()
    drawCircle(color, radius, center, style = Stroke(stroke))
    val tick = 7.dp.toPx()
    val gap = 3.dp.toPx()
    drawLine(color, center + Offset(0f, -radius - gap), center + Offset(0f, -radius - gap - tick), stroke)
    drawLine(color, center + Offset(0f, radius + gap), center + Offset(0f, radius + gap + tick), stroke)
    drawLine(color, center + Offset(-radius - gap, 0f), center + Offset(-radius - gap - tick, 0f), stroke)
    drawLine(color, center + Offset(radius + gap, 0f), center + Offset(radius + gap + tick, 0f), stroke)
}
