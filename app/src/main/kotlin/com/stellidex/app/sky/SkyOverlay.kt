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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.stellidex.app.ui.SkyColors
import com.stellidex.astro.SolarBody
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
 * Textlagret ovanpå himlen: namn, väderstreck, det valda objektet och siktets ring. Ritas om varje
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
    /** Messier-objekten (utom Andromedagalaxen) och deras typ, för symbolen. */
    deepSkyLabels: List<SkyLabel> = emptyList(),
    deepSkyTypes: Map<String, com.stellidex.astro.DeepSkyType> = emptyMap(),
    /** Satelliterna just nu; de glider mellan uträkningarna (se [SatelliteMark.directionAt]). */
    satellites: List<SatelliteMark>,
    /** Åtta väderstreck medurs från norr, korta ("NV"). */
    compassShort: List<String>,
    selection: ObjectDetails?,
    placed: MutableList<PlacedLabel>,
    /** Där knappar och faktaark ligger; pilen hålls innanför. Pixlar från varje kant. */
    guideInsets: GuideInsets,
    /** Siktesläget: ringen mitt i bild som visar det man pekar på. */
    aiming: Boolean = false,
    /** Tiden himlen visar (tidsreglaget), för satelliternas läge. */
    skyNow: () -> Long = { System.currentTimeMillis() },
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val layouts = remember { HashMap<String, TextLayoutResult>() }

    // Mät upp namnen i förväg, några per bildruta efter starten. Annars mäts ett namn första gången
    // det kommer in i bild – mitt i en snabb vridning, där det kostar en bildruta.
    LaunchedEffect(constellationLabels, starLabels, bodyLabels) {
        val pending = constellationLabels.map { Triple(it.text, SkyLabelStyles.Constellation, "c") } +
            constellationLabels.map { Triple(it.text, SkyLabelStyles.ConstellationLit, "cl") } +
            bodyLabels.map { Triple(it.text, SkyLabelStyles.Wanderer, "w") } +
            starLabels.map { Triple(it.text, SkyLabelStyles.Star, "s") } +
            deepSkyLabels.map { Triple(it.text, SkyLabelStyles.Star, "d") }
        for (batch in pending.chunked(PREMEASURE_PER_FRAME)) {
            withFrameNanos { }
            for ((text, style, key) in batch) layouts.getOrPut(key + text) { measurer.measure(text, style) }
        }
    }

    // En räknare som ändras varje bildruta; att läsa den i ritkoden gör att bara ritningen görs om.
    var frameTick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { frameTick = it }
    }

    // Valet (och siktets ring) landar med en liten studs.
    val lock = remember { Animatable(0f) }
    LaunchedEffect(selection?.obj) {
        lock.snapTo(0f)
        if (selection != null) lock.animateTo(1f, SkyMotion.bouncy())
    }

    // Siktets ring ploppar in när läget slås på och krymper bort när det slås av.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(aiming) {
        appear.animateTo(if (aiming) 1f else 0f, if (aiming) SkyMotion.pop() else SkyMotion.popClose())
    }

    // Pilen gungar sakta fram och tillbaka mot kanten, så att den syns utan att stressa.
    val arrowPulse = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        arrowPulse.animateTo(
            1f,
            androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                androidx.compose.animation.core.RepeatMode.Reverse,
            ),
        )
    }

    // Skenen ritas med dithering (inga ringar); ett eget shader-objekt per sken.
    val chosenGlow = remember { com.stellidex.app.ui.GlowShader() }
    val arrowGlow = remember { com.stellidex.app.ui.GlowShader() }
    val reticleGlow = remember { com.stellidex.app.ui.GlowShader() }
    val satelliteGlow = remember { com.stellidex.app.ui.GlowShader() }

    Canvas(modifier.fillMaxSize()) {
        // Kameran för just den här skärmuppdateringen (inte "den senaste"), så att namnen följer himlen.
        val camera = renderer.cameraAt(frameTick) ?: return@Canvas
        val point = FloatArray(2)
        val nowMillis = skyNow()
        val satDirection = FloatArray(3)
        val aheadDirection = FloatArray(3)
        val ahead = FloatArray(2)

        /** Satellitens färdriktning på skärmen i grader (0 = åt höger), räknat från [from]. */
        fun headingOf(sat: SatelliteMark, from: Offset): Float {
            sat.directionAt(nowMillis + 1000, aheadDirection)
            if (!camera.projectEquatorial(aheadDirection[0], aheadDirection[1], aheadDirection[2], ahead)) return 0f
            return Math.toDegrees(kotlin.math.atan2((ahead[1] - from.y).toDouble(), (ahead[0] - from.x).toDouble())).toFloat()
        }
        val occupied = ArrayList<Rect>(48)
        placed.clear()

        fun layout(text: String, style: TextStyle, key: String): TextLayoutResult =
            layouts.getOrPut(key + text) { measurer.measure(text, style) }

        /** Ritar en etikett om den får plats utan att krocka med en redan ritad. */
        fun label(label: SkyLabel, style: TextStyle, key: String, color: Color, centered: Boolean, offsetPx: Float) {
            // Det valda objektets namn ritas för sig, stort (se nedan).
            if (label.obj == selection?.obj) return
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

        // Det valda objektet: punkten får ett sken i sin egen färg och namnet blir stort. Båda
        // ploppar upp med en liten studs när man trycker. Ritas först, så att namnet alltid får plats.
        val chosen = selection
        val guideArea = Rect(guideInsets.left, guideInsets.top, size.width - guideInsets.right, size.height - guideInsets.bottom)
        var chosenOnScreen = false
        var chosenAt: Offset? = null
        // En vald satellit ritas där den är just nu, inte där den var vid senaste uträkningen.
        val chosenSatellite = (chosen?.obj as? SkyObject.Satellite)?.let { sel -> satellites.firstOrNull { it.obj == sel } }
        if (chosen != null) {
            val d = if (chosenSatellite != null) satDirection.also { chosenSatellite.directionAt(nowMillis, it) } else chosen.direction
            if (camera.projectEquatorial(d[0], d[1], d[2], point) && guideArea.contains(Offset(point[0], point[1]))) {
                chosenOnScreen = true
                val at = Offset(point[0], point[1])
                chosenAt = at
                val pop = 0.55f + 0.45f * lock.value
                val color = when (chosen.kind) {
                    ObjectKind.PLANET, ObjectKind.SUN, ObjectKind.MOON -> SkyColors.Wanderer
                    ObjectKind.CONSTELLATION -> SkyColors.OnSurface
                    ObjectKind.SATELLITE -> SkyColors.Satellite
                    else -> SkyColors.Star
                }
                val isFigure = chosen.kind == ObjectKind.CONSTELLATION
                if (chosenSatellite != null) {
                    val glow = 30.dp.toPx() * pop
                    drawCircle(chosenGlow.brush(at, glow, color, inner = 0.30f, middle = 0.10f, middleAt = 0.4f), glow, at)
                    val heading = headingOf(chosenSatellite, at)
                    if (chosenSatellite.isIss) drawSpaceStation(at, 17.dp.toPx() * pop, heading, 1f)
                    else drawStarlink(at, 11.dp.toPx() * pop, heading, 1f)
                } else if (!isFigure) {
                    drawChosenPoint(at, color, pop, chosenGlow)
                }
                val text = layout(chosen.title, SkyLabelStyles.Selected, "sel")
                val topLeft = if (isFigure) {
                    Offset(at.x - text.size.width / 2f, at.y - text.size.height / 2f)
                } else {
                    // I siktesläget står namnet utanför ringen.
                    Offset(at.x + (if (aiming) RETICLE_RADIUS + 12.dp else if (chosenSatellite != null) 24.dp else 18.dp).toPx(), at.y - text.size.height / 2f)
                }
                val bounds = Rect(topLeft, Size(text.size.width.toFloat(), text.size.height.toFloat())).inflate(4.dp.toPx())
                occupied += bounds
                placed += PlacedLabel(bounds, chosen.obj)
                // Studsen: namnet växer ut från punkten (eller från sin mitt, för en stjärnbild).
                val pivot = if (isFigure) at else Offset(topLeft.x, at.y)
                withTransform({ scale(pop, pop, pivot) }) {
                    drawText(text, color = color.copy(alpha = lock.value.coerceIn(0f, 1f)), topLeft = topLeft)
                }
            }
        }

        // Siktets ring håller sin plats fri, så att inga namn hamnar ovanpå den.
        if (aiming) {
            val ringAt = chosenAt?.takeIf { chosen?.kind != ObjectKind.CONSTELLATION } ?: Offset(size.width / 2f, size.height / 2f)
            val r = (RETICLE_RADIUS + 8.dp).toPx()
            occupied += Rect(ringAt.x - r, ringAt.y - r, ringAt.x + r, ringAt.y + r)
        }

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
                // Solens och månens skivor växer med zoomen och skärmen (se SkyRenderer.drawSprites);
                // namnet ställs utanför skivans kant, inte på ett fast avstånd från mitten.
                val disc = when ((body.obj as? SkyObject.Body)?.body) {
                    SolarBody.SUN -> maxOf(1.1f * camera.pixelsPerDegree, 9.dp.toPx())
                    SolarBody.MOON -> maxOf(0.9f * camera.pixelsPerDegree, 8.dp.toPx())
                    else -> 0f
                }
                val bodyColor = if ((body.obj as? SkyObject.Body)?.body == SolarBody.MOON) SkyColors.Moon else SkyColors.Wanderer
                label(body, SkyLabelStyles.Wanderer, "w", bodyColor, centered = false, offsetPx = maxOf(14.dp.toPx(), disc + 8.dp.toPx()))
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
        // Satelliterna: ISS som en klar prick med namn, Starlink som små prickar utan namn (de är många
        // och ser likadana ut – trycker man på en får man veta vilken). Det som inte syns just nu
        // (i jordens skugga, i dagsljus eller under horisonten) ritas svagt.
        for (sat in satellites) {
            if (sat.obj == chosen?.obj) continue
            sat.directionAt(nowMillis, satDirection)
            if (!camera.projectEquatorial(satDirection[0], satDirection[1], satDirection[2], point)) continue
            if (point[0] < -20f || point[0] > size.width + 20f || point[1] < -20f || point[1] > size.height + 20f) continue
            val at = Offset(point[0], point[1])
            val strength = if (sat.look.visible) 1f else 0.4f
            val heading = headingOf(sat, at)
            if (sat.isIss) {
                // Ett svagt sken bakom, så att den syns mot himlen.
                drawCircle(satelliteGlow.brush(at, 20.dp.toPx(), SkyColors.Satellite, inner = 0.22f * strength, middle = 0.08f * strength, middleAt = 0.4f), 20.dp.toPx(), at)
                drawSpaceStation(at, 13.dp.toPx(), heading, strength)
                label(sat.labelAt(nowMillis), SkyLabelStyles.Wanderer, "sat", SkyColors.Satellite.copy(alpha = 0.55f + 0.45f * strength), centered = false, offsetPx = 18.dp.toPx())
            } else {
                drawStarlink(at, 7.dp.toPx(), heading, 0.95f * strength)
            }
        }
        if (layers.galaxy) {
            label(andromedaLabel, SkyLabelStyles.Star, "s", SkyColors.Star.copy(alpha = 0.7f), centered = false, offsetPx = 16.dp.toPx())
            // Messier-objekten: en liten symbol för typen och namnet bredvid. Som stjärnorna efter
            // ljusstyrka: utzoomad de man ser med blotta ögat eller handkikare, inzoomad även de svaga.
            val limit = deepSkyLimitMagnitude(camera.fovDeg)
            for (dso in deepSkyLabels) {
                if (dso.obj == selection?.obj) continue
                if (dso.magnitude > limit) continue
                if (!camera.projectEquatorial(dso.x, dso.y, dso.z, point)) continue
                if (point[0] < -20f || point[0] > size.width + 20f || point[1] < -20f || point[1] > size.height + 20f) continue
                val at = Offset(point[0], point[1])
                val faded = if (camera.isBelowHorizon(dso.x, dso.y, dso.z)) 0.38f else 1f
                val dsoType = deepSkyTypes[(dso.obj as SkyObject.DeepSky).id]
                val dsoColor = deepSkyColor(dsoType)
                drawDeepSkyMark(at, dsoType, dsoColor.copy(alpha = 0.8f * faded))
                label(dso, SkyLabelStyles.Star, "d", dsoColor.copy(alpha = 0.75f), centered = false, offsetPx = 13.dp.toPx())
            }
        }
        if (layers.constellationNames) {
            for (constellation in constellationLabels) {
                if (constellation in lit) continue
                label(constellation, SkyLabelStyles.Constellation, "c", SkyColors.Constellation.copy(alpha = 0.5f), centered = true, offsetPx = 0f)
            }
        }

        // Siktesläget: ringen mitt i bild, eller på det den fäst vid (dit glider den med studsen).
        if (appear.value > 0.01f) {
            val middle = Offset(size.width / 2f, size.height / 2f)
            val target = chosenAt?.takeIf { aiming && chosen?.kind != ObjectKind.CONSTELLATION }
            val t = lock.value.coerceIn(0f, 1f)
            val at = if (target != null) middle + (target - middle) * t else middle
            drawReticle(at, appear.value, lock.value, locked = target != null, glow = reticleGlow)
        }

        // När det valda inte syns: en pil vid kanten som visar åt vilket håll man ska vända telefonen.
        if (chosen != null && !chosenOnScreen) {
            val d = if (chosenSatellite != null) satDirection.also { chosenSatellite.directionAt(nowMillis, it) } else chosen.direction
            camera.screenDirectionEquatorial(d[0], d[1], d[2], point)
            drawGuideArrow(guideArea, point[0], point[1], arrowPulse.value, arrowGlow)
        }
    }
}

/** Messier-objektens färg: ett svalt, ljust blåviolett – skiljer dem från stjärnornas vita. */
/** Galaxer, nebulosor och stjärnhopar: svagt blåvita, eller sortens egen färg i den färgkodade himlen. */
private fun deepSkyColor(type: com.stellidex.astro.DeepSkyType?): Color = when {
    !com.stellidex.app.ui.ThemeState.current.colorCoded -> DEEP_SKY_COLOR
    type == com.stellidex.astro.DeepSkyType.GALAXY -> SkyColors.Galaxy
    type == com.stellidex.astro.DeepSkyType.NEBULA -> SkyColors.Nebula
    else -> SkyColors.Cluster
}

private val DEEP_SKY_COLOR = Color(0xFFC3CBFF)

/**
 * Ett Messier-objekts symbol, samma som i fotoläget: galax = lutad ellips, nebulosa = mjuk fläck,
 * stjärnhop = ring av prickar.
 */
private fun DrawScope.drawDeepSkyMark(at: Offset, type: com.stellidex.astro.DeepSkyType?, color: Color) {
    val r = 6.dp.toPx()
    when (type) {
        com.stellidex.astro.DeepSkyType.GALAXY -> withTransform({ rotate(-30f, at) }) {
            drawOval(color, topLeft = Offset(at.x - r, at.y - r * 0.45f), size = Size(2 * r, r * 0.9f), style = Stroke(width = 1.4.dp.toPx()))
        }
        com.stellidex.astro.DeepSkyType.NEBULA -> {
            drawCircle(color.copy(alpha = color.alpha * 0.35f), r, at)
            drawCircle(color, r, at, style = Stroke(width = 1.2.dp.toPx()))
        }
        else -> for (i in 0 until 6) {
            val angle = i * Math.PI.toFloat() / 3f
            drawCircle(color, 1.3.dp.toPx(), at + Offset(r * kotlin.math.cos(angle), r * kotlin.math.sin(angle)))
        }
    }
}

/**
 * Det valda objektets punkt: ett mjukt sken i objektets egen färg och en större, ljus kärna.
 */
private fun DrawScope.drawChosenPoint(at: Offset, color: Color, pop: Float, shader: com.stellidex.app.ui.GlowShader) {
    val glow = 26.dp.toPx() * pop
    drawCircle(shader.brush(at, glow, color, inner = 0.45f, middle = 0.16f, middleAt = 0.35f), glow, at)
    drawCircle(color, 5.dp.toPx() * pop, at)
    drawCircle(Color.White.copy(alpha = 0.85f), 2.4.dp.toPx() * pop, at)
}

/**
 * Siktesläget: en matt gelé-ring mitt i bilden. Den ploppar in när läget slås på och står svagare
 * medan den letar. När något hamnar i ringen och man håller stilla drar sig ringen åt objektet, blir
 * full mint och landar med en studs – den gungar till en oval ett ögonblick, som en droppe gelé.
 * Ljuset kommer uppifrån som på knapparna: ljus överkant, djupare mint nertill, violett skugga.
 *
 * @param appear 0–1 (med översväng) när läget slås på eller av
 * @param lock 0–1 (med översväng) när ringen just fäst på något
 * @param locked om ringen sitter på ett objekt just nu
 */
private fun DrawScope.drawReticle(center: Offset, appear: Float, lock: Float, locked: Boolean, glow: com.stellidex.app.ui.GlowShader) {
    // Medan den letar är ringen lite större (den "fångar" inom sig), fäst sluter den sig om objektet.
    val l = if (locked) lock else 0f
    val baseRadius = RETICLE_RADIUS.toPx() * (1.12f - 0.12f * l.coerceIn(0f, 1f))
    // Fjädern går förbi 1 och tillbaka: då blir ringen bredare och lägre (och tvärtom).
    val swing = if (locked) lock - 1f else appear - 1f
    val radius = baseRadius * (0.6f + 0.4f * appear)
    val rx = radius * (1f + 0.35f * swing)
    val ry = radius * (1f - 0.35f * swing)
    val alpha = appear.coerceIn(0f, 1f) * (0.55f + 0.45f * l.coerceIn(0f, 1f))
    val ring = (4.dp + 2.dp * l.coerceIn(0f, 1f)).toPx()
    val oval = Rect(center.x - rx, center.y - ry, center.x + rx, center.y + ry)

    // Ett svagt mint-sken kring ringen (dithrat, inga ränder), starkare när den sitter fast.
    val halo = radius * 1.75f
    drawCircle(glow.brush(center, halo, SkyColors.Aurora, inner = 0f, middle = 0.16f * alpha, middleAt = radius / halo), halo, center)
    // Skuggan: en mjuk mörk kant runt ringen, lika på alla sidor.
    drawOval(
        SkyColors.Shadow.copy(alpha = 0.45f * alpha),
        topLeft = oval.topLeft,
        size = oval.size,
        style = Stroke(width = ring + 4.dp.toPx()),
    )
    // Själva ringen: matt gelé, ljusare upptill och djupare mint nertill. Ingen glans.
    drawOval(
        Brush.verticalGradient(
            listOf(SkyColors.AuroraTop.copy(alpha = alpha), SkyColors.Aurora.copy(alpha = alpha), androidx.compose.ui.graphics.lerp(SkyColors.Aurora, SkyColors.Dusk, 0.35f).copy(alpha = alpha)),
            startY = oval.top - ring,
            endY = oval.bottom + ring,
        ),
        topLeft = oval.topLeft,
        size = oval.size,
        style = Stroke(width = ring),
    )
}

/** Hur långt in från varje kant pilen ska hållas (pixlar). */
class GuideInsets(val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * Pilen som guidar till ett valt objekt utanför bild: en riktig pil (spets och skaft) i matt mint-gelé,
 * vid kanten av [area] i riktning ([dx], [dy]) från mitten (skärmens riktningar, y nedåt).
 * Den gungar sakta utåt mot målet.
 */
private fun DrawScope.drawGuideArrow(area: Rect, dx: Float, dy: Float, pulse: Float, glowShader: com.stellidex.app.ui.GlowShader) {
    val length = kotlin.math.hypot(dx, dy)
    // Rakt bakom oss finns ingen bästa riktning – vänd dig om, säger en pil nedåt.
    val ux = if (length < 1e-4f) 0f else dx / length
    val uy = if (length < 1e-4f) 1f else dy / length
    val center = area.center
    val halfW = area.width / 2f - 34.dp.toPx()
    val halfH = area.height / 2f - 34.dp.toPx()
    // Där strålen från mitten möter kanten.
    val reach = minOf(
        if (abs(ux) > 1e-4f) halfW / abs(ux) else Float.MAX_VALUE,
        if (abs(uy) > 1e-4f) halfH / abs(uy) else Float.MAX_VALUE,
    )
    val tip = center + Offset(ux, uy) * (reach + 7.dp.toPx() * pulse)
    val angle = Math.toDegrees(kotlin.math.atan2(uy, ux).toDouble()).toFloat()

    // Pilen ritas liggande med spetsen i origo och pekande åt höger, och vrids sedan på plats.
    val head = 22.dp.toPx()
    val halfHead = 17.dp.toPx()
    val shaft = 20.dp.toPx()
    val halfShaft = 6.dp.toPx()
    val arrow = Path().apply {
        moveTo(0f, 0f)
        lineTo(-head, -halfHead)
        lineTo(-head, -halfShaft)
        lineTo(-head - shaft, -halfShaft)
        lineTo(-head - shaft, halfShaft)
        lineTo(-head, halfShaft)
        lineTo(-head, halfHead)
        close()
    }
    // Rundade hörn: samma form ritas också med en tjock, rund kantlinje.
    val round = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)

    // Ett svagt sken, så att pilen syns mot himlen utan att bli en grumlig fläck.
    val glowCenter = tip - Offset(ux, uy) * (head * 0.9f)
    drawCircle(glowShader.brush(glowCenter, head * 2.2f, SkyColors.Aurora, inner = 0.18f, middle = 0.09f, middleAt = 0.5f), head * 2.2f, glowCenter)
    val shadowDrop = 4.dp.toPx()
    // Skuggan: rakt nedåt på skärmen, oavsett vart pilen pekar.
    withTransform({
        translate(tip.x, tip.y + shadowDrop)
        rotate(angle, pivot = Offset.Zero)
    }) {
        drawPath(arrow, SkyColors.Shadow.copy(alpha = 0.6f))
        drawPath(arrow, SkyColors.Shadow.copy(alpha = 0.6f), style = round)
    }
    withTransform({
        translate(tip.x, tip.y)
        rotate(angle, pivot = Offset.Zero)
    }) {
        // Matt gelé: ljusare längs ena sidan och djupare mint längs den andra, ingen glans.
        val body = Brush.verticalGradient(
            listOf(SkyColors.AuroraTop, SkyColors.Aurora, androidx.compose.ui.graphics.lerp(SkyColors.Aurora, SkyColors.Dusk, 0.35f)),
            startY = -halfHead,
            endY = halfHead,
        )
        drawPath(arrow, body)
        drawPath(arrow, body, style = round)
    }
}
private fun abs(v: Float) = kotlin.math.abs(v)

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

/** Så många namn som mäts upp i förväg per bildruta (litet nog att aldrig kosta en bildruta). */
private const val PREMEASURE_PER_FRAME = 6

private val LABEL_SIN = sin(Math.toRadians(-4.0)).toFloat()
private val LABEL_COS = cos(Math.toRadians(-4.0)).toFloat()

/** Siktets radie runt en stjärna eller planet. */
private val RETICLE_RADIUS = 26.dp
