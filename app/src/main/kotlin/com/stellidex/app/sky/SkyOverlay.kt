package com.stellidex.app.sky

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.stellidex.app.ui.SkyMotion
import com.stellidex.data.Layers
import com.stellidex.render.FrameCamera
import com.stellidex.render.SkyRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** En etikett som faktiskt ritades i senaste bildrutan – används för att känna av tryck på namn. */
class PlacedLabel(val bounds: Rect, val obj: SkyObject)

/**
 * Textlagret ovanpå himlen: namn, väderstreck och siktet runt det man valt. Ritas om varje
 * bildruta med kameran från den bildruta OpenGL just ritade.
 *
 * Stjärnbilden mitt i bild tonas upp tillsammans med sina linjer (se [SkyRenderer]); övriga
 * stjärnbildsnamn står kvar svagt.
 *
 * @param placed fylls på med de etiketter som ritades (läses av tryckhanteringen)
 */
@Composable
fun SkyOverlay(
    renderer: SkyRenderer,
    layers: Layers,
    constellationLabels: List<SkyLabel>,
    starLabels: List<SkyLabel>,
    bodyLabels: List<SkyLabel>,
    andromedaLabel: SkyLabel,
    /** Åtta väderstreck medurs från norr, korta ("NV"). */
    compassShort: List<String>,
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

    // Siktet landar med en liten studs och morfar från cirkel till "kaka" (M3 Expressive-form).
    val lock = remember { Animatable(0f) }
    LaunchedEffect(selection?.obj) {
        lock.snapTo(0f)
        if (selection != null) lock.animateTo(1f, SkyMotion.bouncy())
    }

    Canvas(modifier.fillMaxSize()) {
        frameTick // läs av för att ritas om varje bildruta
        val camera = renderer.frameCamera ?: return@Canvas
        val point = FloatArray(2)
        val occupied = ArrayList<Rect>(48)
        placed.clear()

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
            val bounds = Rect(topLeft, Size(text.size.width.toFloat(), text.size.height.toFloat()))
            val padded = bounds.inflate(4.dp.toPx())
            if (occupied.any { it.overlaps(padded) }) return
            occupied += padded
            placed += PlacedLabel(padded, label.obj)
            // Det som står under horisonten tonas ner, så att blicken dras till det som faktiskt syns.
            val visible = if (camera.isBelowHorizon(label.x, label.y, label.z)) 0.38f else 1f
            drawText(text, color = color.copy(alpha = color.alpha * visible), topLeft = topLeft)
        }

        // Väderstrecken på marken. De reserverar sin plats så att inga namn hamnar ovanpå dem.
        drawCompassPoints(camera, compassShort, measurer, layouts, occupied)

        // Den upptonade stjärnbildens namn först, så att det alltid får plats.
        val lit = constellationLabels.filter { renderer.constellationHighlight((it.obj as SkyObject.ConstellationFigure).index) > 0.02f }
        if (layers.constellationNames) {
            for (c in lit) {
                val h = renderer.constellationHighlight((c.obj as SkyObject.ConstellationFigure).index)
                label(c, SkyLabelStyles.ConstellationLit, "cl", SkyColors.Constellation.copy(alpha = 0.6f + 0.4f * h), centered = true, offsetPx = 0f)
            }
        }

        // Ordningen avgör vem som vinner när etiketter krockar: viktigast först.
        if (layers.solarSystem) {
            for (body in bodyLabels) {
                label(body, SkyLabelStyles.Wanderer, "w", SkyColors.Wanderer, centered = false, offsetPx = 14.dp.toPx())
            }
        }
        if (layers.stars) {
            // Ju mer inzoomat, desto fler stjärnor får namn.
            val starNameLimit = 1.6f + (60f / camera.fovDeg) * 0.9f
            for (star in starLabels) {
                if (star.magnitude > starNameLimit) break // listan är sorterad ljusast först
                label(star, SkyLabelStyles.Star, "s", SkyColors.Star.copy(alpha = 0.8f), centered = false, offsetPx = 9.dp.toPx())
            }
        }
        if (layers.galaxy) {
            label(andromedaLabel, SkyLabelStyles.Star, "s", SkyColors.Star.copy(alpha = 0.7f), centered = false, offsetPx = 16.dp.toPx())
        }
        if (layers.constellationNames) {
            for (constellation in constellationLabels) {
                if (constellation in lit) continue
                label(constellation, SkyLabelStyles.Constellation, "c", SkyColors.Constellation.copy(alpha = 0.5f), centered = true, offsetPx = 0f)
            }
        }

        // Siktet runt det valda objektet.
        val target = selection?.direction
        if (target != null && camera.projectEquatorial(target[0], target[1], target[2], point)) {
            drawReticle(Offset(point[0], point[1]), lock.value, big = selection.kind == ObjectKind.CONSTELLATION)
        }
    }
}

/**
 * Siktet: en nio-flikig "kaka" som växer fram ur en cirkel när man väljer något, med en svag
 * glöd bakom. Formen räknas fram punkt för punkt, så att den kan morfa mjukt.
 */
private fun DrawScope.drawReticle(center: Offset, lock: Float, big: Boolean) {
    val baseRadius = (if (big) 40.dp else 26.dp).toPx()
    val radius = baseRadius * (0.86f + 0.14f * lock)
    val amplitude = 0.085f * lock
    val glow = radius * 1.8f
    drawCircle(
        Brush.radialGradient(0f to SkyColors.Aurora.copy(alpha = 0.22f * lock), 1f to Color.Transparent, center = center, radius = glow),
        glow,
        center,
    )
    val path = Path()
    val points = 90
    for (i in 0..points) {
        val t = (2 * PI * i / points - PI / 2).toFloat()
        val r = radius * (1f + amplitude * cos(9f * t))
        val p = center + Offset(r * cos(t), r * sin(t))
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, SkyColors.Aurora.copy(alpha = 0.55f + 0.45f * lock), style = Stroke(width = (1.25f + 0.5f * lock).dp.toPx()))
}

/** Väderstrecken strax under horisonten, nedanför trädlinjen: N, Ö, S, V tydligt och NO, SO, SV, NV lite svagare. */
private fun DrawScope.drawCompassPoints(
    camera: FrameCamera,
    labels: List<String>,
    measurer: TextMeasurer,
    layouts: HashMap<String, TextLayoutResult>,
    occupied: MutableList<Rect>,
) {
    val point = FloatArray(2)
    for (i in labels.indices) {
        val azimuth = Math.toRadians(i * 45.0)
        // Ritas 4° under horisonten: på marken, nedanför trädlinjen.
        val x = sin(azimuth).toFloat() * LABEL_COS
        val y = cos(azimuth).toFloat() * LABEL_COS
        if (!camera.projectWorld(x, y, LABEL_SIN, point)) continue
        val main = i % 2 == 0
        val style = if (main) SkyLabelStyles.Cardinal else SkyLabelStyles.CardinalMinor
        val text = layouts.getOrPut((if (main) "k" else "m") + labels[i]) { measurer.measure(labels[i], style) }
        val topLeft = Offset(point[0] - text.size.width / 2f, point[1] - text.size.height / 2f)
        occupied += Rect(topLeft, Size(text.size.width.toFloat(), text.size.height.toFloat())).inflate(4.dp.toPx())
        drawText(text, color = SkyColors.Constellation.copy(alpha = if (main) 0.95f else 0.55f), topLeft = topLeft)
    }
}

private val LABEL_SIN = sin(Math.toRadians(-4.0)).toFloat()
private val LABEL_COS = cos(Math.toRadians(-4.0)).toFloat()
