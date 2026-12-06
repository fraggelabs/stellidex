package com.stellidex.app.sky

import com.stellidex.app.ui.Spacing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.ui.Globe
import com.stellidex.app.ui.SkyColors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Innehållet i arket som glider upp när man trycker på något.
 *
 * Överst syns det korta: typ och stjärnbild, namnet stort, en kort beskrivning och var det står
 * just nu. Drar man arket uppåt kommer resten fram: en bild av objektet (ett snurrande 3D-klot för
 * sol, måne och planeter) och all fakta.
 *
 * @param onPeekHeight den korta delens höjd, så att arket kan stanna precis där från början
 * @param sidePanel visas som en fristående panel vid sidan (liggande läge och bred skärm): rundad
 *   runt om, utan draghandtag, allt på en gång och en mindre bild – himlen ska synas bredvid
 */
@Composable
fun ObjectSheetContent(details: ObjectDetails, onClose: () -> Unit, onPeekHeight: (Dp) -> Unit, sidePanel: Boolean = false, collapsed: Boolean = true) {
    val density = LocalDensity.current
    val shape = if (sidePanel) androidx.compose.material3.MaterialTheme.shapes.extraLarge else androidx.compose.material3.BottomSheetDefaults.ExpandedShape
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (sidePanel) Modifier.fillMaxHeight() else Modifier)
            .clip(shape)
            .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow)
            .verticalScroll(rememberScrollState()),
    ) {
        // Den korta delen: det man ser innan man drar upp arket.
        Column(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { with(density) { onPeekHeight(it.height.toDp()) } }
                .padding(start = 24.dp, end = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            if (sidePanel) {
                Spacer(Modifier.height(16.dp))
            } else {
                androidx.compose.material3.BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally).padding(end = 12.dp))
            }
            // Etiketten får all plats utom stängknappen (inte bara halva raden), annars klipps
            // stjärnbildens namn bort ("Planet i").
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                ObjectChip(details, Modifier.weight(1f, fill = false))
                androidx.compose.material3.IconButton(onClick = onClose) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.close))
                }
            }
            HeroTitle(details.title, Modifier.padding(end = 12.dp))
            // Det latinska namnet hör till namnet, inte till faktan: en lugn rad direkt under rubriken
            // (som egen faktaruta såg det ut som en knapp).
            latinName(details)?.let { latin ->
                Text(latin, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
            }
            val text = description(details)
            if (text.isNotEmpty()) {
                Text(text, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
            }
            Text(whereNow(details), style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
            // Att arket går att dra upp: en pil som gungar sakta och en rad om vad som finns där.
            // Tonas bort när arket är uppdraget.
            if (!sidePanel) MoreBelowHint(visible = collapsed)
        }

        // Resten, som kommer fram när man drar upp arket. Animationerna kör bara när bilden syns.
        val pictureVisible = sidePanel || !collapsed
        Box(Modifier.fillMaxWidth().height(if (sidePanel) 200.dp else 280.dp), contentAlignment = Alignment.Center) {
            ObjectPicture(details, Modifier.fillMaxSize(), animate = pictureVisible)
        }
        val facts = details.facts.filter { it.label != FactLabel.LATIN_NAME }
        if (facts.isNotEmpty()) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) { FactList(facts) }
        }
        Spacer(Modifier.height(16.dp))
        if (!sidePanel) Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

/**
 * Namnet stort. Ett långt ord (Triangelgalaxen) får aldrig brytas mitt i: texten krymper i stället
 * tills det längsta ordet ryms på en rad.
 */
@Composable
private fun HeroTitle(title: String, modifier: Modifier = Modifier) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val longest = remember(title) { title.split(' ').maxByOrNull { it.length } ?: title }
        val hero = MaterialTheme.typography.displaySmall
        val style = remember(title, width) {
            var size = hero.fontSize.value
            var style = hero
            while (size > 26f) {
                style = hero.copy(fontSize = size.sp, lineHeight = (size + 8f).sp)
                val w = measurer.measure(longest, style, softWrap = false, maxLines = 1).size.width
                if (w <= width) break
                size -= 2f
            }
            style
        }
        Text(title, style = style, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
    }
}

/** Ledtråden längst ner i det korta arket: dra upp för bild och fakta. */
@Composable
private fun MoreBelowHint(visible: Boolean) {
    val alpha by androidx.compose.animation.core.animateFloatAsState(if (visible) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "ledtråd")
    // Gungar bara medan ledtråden faktiskt syns – inte när arket är uppdraget.
    val bob = if (visible) {
        val animated by rememberInfiniteTransition(label = "gung").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = androidx.compose.animation.core.FastOutSlowInEasing), RepeatMode.Reverse),
            label = "pil",
        )
        animated
    } else {
        0f
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp, end = 12.dp).alpha(alpha),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_next),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(18.dp)
                .rotate(-90f)
                .graphicsLayer { translationY = -3.dp.toPx() * bob },
        )
        Spacer(Modifier.size(6.dp))
        Text(stringResource(R.string.sheet_more_hint), style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Raden ovanför namnet: "Planet i Tvillingarna". */
@Composable
fun ObjectChip(details: ObjectDetails, modifier: Modifier = Modifier) {
    Text(
        chipText(details),
        style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** Stjärnbildens latinska namn (t.ex. "Ursa Major"), om det skiljer sig från rubriken. */
private fun latinName(details: ObjectDetails): String? =
    (details.facts.firstOrNull { it.label == FactLabel.LATIN_NAME }?.value as? FactValue.Text)?.text

/** Faktan som en grupperad lista: rubriken och värdet under, som i telefonens "Om telefonen". */
@Composable
private fun FactList(facts: List<Fact>) {
    com.stellidex.app.ui.ListGroup(count = facts.size) { shapes ->
        facts.forEachIndexed { index, fact ->
            androidx.compose.material3.SegmentedListItem(
                shapes = shapes(index),
                colors = com.stellidex.app.ui.listRowColors(),
                supportingContent = { Text(factValue(fact.value)) },
                content = { Text(factLabel(fact.label)) },
            )
        }
    }
}

/** Bilden överst i arket, beroende på vad det är. */
@Composable
private fun ObjectPicture(details: ObjectDetails, modifier: Modifier, animate: Boolean) {
    val obj = details.obj
    when {
        obj is SkyObject.Body -> Globe(obj.body, details.bodyState, details.title, modifier, animate = animate)
        details.kind == ObjectKind.CONSTELLATION -> ConstellationFigure(details.figure, modifier)
        details.kind == ObjectKind.GALAXY -> GalaxyPicture(modifier)
        details.kind == ObjectKind.NEBULA -> NebulaPicture(modifier)
        details.kind == ObjectKind.CLUSTER -> ClusterPicture(modifier)
        details.kind == ObjectKind.SATELLITE -> SatellitePicture(modifier, animate = animate)
        else -> StarPicture(details.colorIndexBV, modifier, animate = animate)
    }
}

/**
 * Så här ser en satellit ut på himlen: en stadig prick som glider fram längs en svag båge –
 * till skillnad från en stjärna, som står still och glimtar.
 */
@Composable
private fun SatellitePicture(modifier: Modifier, animate: Boolean) {
    val progress = if (animate) {
        val animated by rememberInfiniteTransition(label = "bana").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "läge",
        )
        animated
    } else {
        0.5f
    }
    val glow = remember { com.stellidex.app.ui.GlowShader() }
    val arc = remember { androidx.compose.ui.graphics.Path() }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // Bågen: från nere till vänster, upp över mitten, ner till höger.
        fun along(t: Float) = Offset(w * (0.12f + 0.76f * t), h * (0.78f - 0.56f * (1f - (2f * t - 1f) * (2f * t - 1f))))
        arc.rewind()
        arc.moveTo(along(0f).x, along(0f).y)
        for (i in 1..40) along(i / 40f).let { arc.lineTo(it.x, it.y) }
        drawPath(arc, SkyColors.Satellite.copy(alpha = 0.18f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()))))
        val at = along(progress)
        val r = 26.dp.toPx()
        drawCircle(glow.brush(at, r, SkyColors.Satellite, inner = 0.5f, middle = 0.16f, middleAt = 0.3f), r, at)
        drawCircle(SkyColors.Satellite, 4.5.dp.toPx(), at)
        drawCircle(Color.White, 2.dp.toPx(), at)
    }
}

/** En stjärna som lyser och glimtar svagt, i sin egen färg. */
@Composable
private fun StarPicture(bv: Float, modifier: Modifier, animate: Boolean) {
    val twinkle = if (animate) {
        val animated by rememberInfiniteTransition(label = "glimt").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
            label = "fas",
        )
        animated
    } else {
        0f
    }
    val color = starColorFor(bv)
    val glow = remember { com.stellidex.app.ui.GlowShader() }
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val flicker = 0.92f + 0.08f * sin(twinkle * 2f * PI.toFloat()) * sin(twinkle * 6f * PI.toFloat())
        val halo = 120.dp.toPx() * flicker
        // Skenet med dithering, så att det inte får ringar.
        drawCircle(glow.brush(c, halo, color, inner = 0.55f, middle = 0.16f, middleAt = 0.25f), halo, c)
        // Fyra tunna strålar, som när man ser en ljus stjärna genom ett objektiv.
        for (angle in listOf(0f, 90f)) {
            rotate(angle, c) {
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, color.copy(alpha = 0.5f * flicker), Color.Transparent), startX = c.x - halo, endX = c.x + halo),
                    topLeft = Offset(c.x - halo, c.y - 0.75.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(halo * 2, 1.5.dp.toPx()),
                )
            }
        }
        drawCircle(Brush.radialGradient(0f to Color.White, 0.5f to color, 1f to color.copy(alpha = 0f), center = c, radius = 14.dp.toPx()), 14.dp.toPx(), c)
    }
}

/** Andromedagalaxen: en avlång, mjuk dimfläck med ljusare kärna. */
@Composable
private fun GalaxyPicture(modifier: Modifier) {
    val glow = remember { com.stellidex.app.ui.GlowShader() }
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        rotate(-35f, c) {
            scale(1f, 0.32f, c) {
                drawCircle(glow.brush(c, 130.dp.toPx(), Color(0xFFD4DCFC), inner = 0.6f, middle = 0.25f, middleAt = 0.3f), 130.dp.toPx(), c)
            }
        }
        drawCircle(Brush.radialGradient(0f to Color(0xFFFFF3DC), 1f to Color.Transparent, center = c, radius = 16.dp.toPx()), 16.dp.toPx(), c)
    }
}

/** En nebulosa: ett mjukt, ojämnt moln av gas i rosa och blått, med en stjärna inuti. */
@Composable
private fun NebulaPicture(modifier: Modifier) {
    val glow = remember { com.stellidex.app.ui.GlowShader() }
    val glow2 = remember { com.stellidex.app.ui.GlowShader() }
    val glow3 = remember { com.stellidex.app.ui.GlowShader() }
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val a = c + Offset(-28.dp.toPx(), 10.dp.toPx())
        val b = c + Offset(30.dp.toPx(), -14.dp.toPx())
        drawCircle(glow.brush(a, 95.dp.toPx(), Color(0xFFE7A6D8), inner = 0.45f, middle = 0.18f, middleAt = 0.35f), 95.dp.toPx(), a)
        drawCircle(glow2.brush(b, 85.dp.toPx(), Color(0xFF9FB6FF), inner = 0.40f, middle = 0.16f, middleAt = 0.35f), 85.dp.toPx(), b)
        drawCircle(glow3.brush(c, 50.dp.toPx(), Color(0xFFFFE6F4), inner = 0.35f, middle = 0.12f, middleAt = 0.4f), 50.dp.toPx(), c)
        drawCircle(Brush.radialGradient(0f to Color.White, 1f to Color.Transparent, center = c, radius = 7.dp.toPx()), 7.dp.toPx(), c)
    }
}

/** En stjärnhop: många stjärnor tätt samlade, tätast i mitten (samma mönster varje gång). */
@Composable
private fun ClusterPicture(modifier: Modifier) {
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val random = java.util.Random(7)
        repeat(90) {
            // Tätare mot mitten: radien dras som kvadraten av ett slumptal.
            val r = 90.dp.toPx() * random.nextFloat().let { it * it }
            val angle = random.nextFloat() * 2f * Math.PI.toFloat()
            val at = c + Offset(r * kotlin.math.cos(angle), r * kotlin.math.sin(angle))
            val big = 1.2f + 2.6f * random.nextFloat().let { it * it * it }
            drawCircle(Color(0xFFFFF6E8).copy(alpha = 0.55f + 0.45f * random.nextFloat()), big.dp.toPx(), at)
        }
    }
}

/**
 * Stjärnbildens figur: linjerna projiceras runt figurens mittpunkt (gnomonisk projektion) och
 * skalas så att de fyller bilden.
 */
@Composable
private fun ConstellationFigure(segments: List<FloatArray>, modifier: Modifier) {
    Canvas(modifier) {
        if (segments.size < 2) return@Canvas
        var cx = 0f
        var cy = 0f
        var cz = 0f
        segments.forEach { cx += it[0]; cy += it[1]; cz += it[2] }
        val len = sqrt(cx * cx + cy * cy + cz * cz)
        val f = floatArrayOf(cx / len, cy / len, cz / len)
        // Bas på tangentplanet: "öster" och "norr" sett från mittpunkten.
        var ex = -f[1]
        var ey = f[0]
        val el = sqrt(ex * ex + ey * ey).coerceAtLeast(1e-6f)
        ex /= el
        ey /= el
        val nx = -f[2] * ey
        val ny = f[2] * ex
        val nz = f[0] * ey - f[1] * ex
        val projected = segments.map { v ->
            val d = v[0] * f[0] + v[1] * f[1] + v[2] * f[2]
            // Öster åt vänster, som när man tittar upp mot himlen.
            Offset(-(v[0] * ex + v[1] * ey) / d, -(v[0] * nx + v[1] * ny + v[2] * nz) / d)
        }
        val minX = projected.minOf { it.x }
        val maxX = projected.maxOf { it.x }
        val minY = projected.minOf { it.y }
        val maxY = projected.maxOf { it.y }
        val scale = minOf(size.width * 0.72f / (maxX - minX).coerceAtLeast(1e-4f), size.height * 0.72f / (maxY - minY).coerceAtLeast(1e-4f))
        val mid = Offset((minX + maxX) / 2f, (minY + maxY) / 2f)
        fun toScreen(p: Offset) = Offset(size.width / 2f + (p.x - mid.x) * scale, size.height / 2f + (p.y - mid.y) * scale)
        for (i in 0 until projected.size - 1 step 2) {
            drawLine(SkyColors.Constellation.copy(alpha = 0.55f), toScreen(projected[i]), toScreen(projected[i + 1]), 1.5.dp.toPx())
        }
        projected.distinct().forEach { drawStarDot(toScreen(it)) }
    }
}

private fun DrawScope.drawStarDot(at: Offset) {
    drawCircle(Brush.radialGradient(0f to SkyColors.Star.copy(alpha = 0.5f), 1f to Color.Transparent, center = at, radius = 9.dp.toPx()), 9.dp.toPx(), at)
    drawCircle(SkyColors.Star, 2.6.dp.toPx(), at)
}

/** Stjärnans färg från färgindex B−V, samma skala som på himlen. */
private fun starColorFor(bv: Float): Color {
    if (bv.isNaN()) return SkyColors.Star
    val t = ((bv + 0.3f) / 2.3f).coerceIn(0f, 1f)
    val blue = Color(0xFFBFD0FF)
    val white = Color(0xFFF4F1EA)
    val orange = Color(0xFFFFB46A)
    return if (t < 0.25f) lerp(blue, white, t / 0.25f) else lerp(white, orange, (t - 0.25f) / 0.75f)
}

private fun lerp(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t,
    a.green + (b.green - a.green) * t,
    a.blue + (b.blue - a.blue) * t,
)
