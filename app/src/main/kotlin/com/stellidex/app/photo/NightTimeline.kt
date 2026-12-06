package com.stellidex.app.photo

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.ui.SkyColors
import com.stellidex.astro.NightPlan
import com.stellidex.data.CloudHour
import java.time.Instant
import java.time.ZoneId

/** Vilken del av natten som tidslinjen visar: från strax före solnedgången till strax efter soluppgången. */
internal fun timelineRange(plan: NightPlan): Pair<Long, Long> {
    val hour = 3_600_000L
    val from = (plan.sunsetMillis ?: (plan.darkestMillis - 5 * hour)) - hour
    val to = (plan.sunriseMillis ?: (plan.darkestMillis + 5 * hour)) + hour
    return from.coerceAtLeast(plan.startMillis) to to.coerceAtMost(plan.endMillis)
}

/**
 * Nattens tidslinje som tre namngivna rader på samma tidsaxel, så att den går att läsa utan förklaring:
 *  - Himlen: ljust, skymning och mörkt, med orden direkt i fälten.
 *  - Månen: en guldstapel när den är uppe.
 *  - Bäst: nattens svar i accentfärgen, där det är mörkt och månen inte stör.
 * Ett lodrätt streck genom alla tre visar just nu.
 */
@Composable
fun NightTimeline(
    plan: NightPlan,
    nowMillis: Long,
    formatTime: (Long) -> String,
    formatHour: (Long) -> String,
    modifier: Modifier = Modifier,
    /** Molnprognosens timmar; null = ingen molnrad (ingen prognos för natten). */
    clouds: List<CloudHour>? = null,
) {
    val cs = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val (from, to) = remember(plan) { timelineRange(plan) }
    val samples = remember(plan) { plan.samples.filter { it.timeMillis in from..to } }
    val zone = ZoneId.systemDefault()

    val laneSky = stringResource(R.string.photo_lane_sky)
    val laneMoon = stringResource(R.string.photo_lane_moon)
    val laneBest = stringResource(R.string.photo_lane_best)
    val light = stringResource(R.string.photo_seg_light)
    val twilight = stringResource(R.string.photo_seg_twilight)
    val dark = stringResource(R.string.photo_seg_dark)
    val moonUp = stringResource(R.string.photo_seg_moon_up)
    val moonDown = stringResource(R.string.photo_seg_moon_down)
    val bestNone = stringResource(R.string.photo_seg_best_none)
    val laneClouds = stringResource(R.string.photo_lane_clouds)
    val clear = stringResource(R.string.photo_seg_clear)
    val partly = stringResource(R.string.photo_seg_partly)
    val overcast = stringResource(R.string.photo_seg_overcast)
    val showClouds = clouds != null
    // Molnen: ljusa på mörkt tema, mörkgrå på ljust, så att de syns mot kortet.
    val cloud = CLOUD

    // När månen är uppe: sammanhängande perioder.
    val moonRuns = remember(samples) {
        buildList {
            var start: Long? = null
            samples.forEachIndexed { i, s ->
                if (s.moonUp && start == null) start = s.timeMillis
                if ((!s.moonUp || i == samples.lastIndex) && start != null) {
                    add(start!! to s.timeMillis); start = null
                }
            }
        }
    }
    // För TalkBack: raderna i ord, med samma ord och tider som står i dem.
    fun span(a: Long, b: Long) = "${formatTime(a)}–${formatTime(b)}"
    val description = buildString {
        val dusk = plan.astronomicalDuskMillis
        val dawn = plan.astronomicalDawnMillis
        val sunset = plan.sunsetMillis
        val sunrise = plan.sunriseMillis
        append(laneSky).append(": ")
        append(
            when {
                dusk != null && dawn != null -> "$dark ${span(dusk, dawn)}"
                sunset != null && sunrise != null -> "$twilight ${span(sunset, sunrise)}"
                else -> light
            },
        )
        if (clouds != null) {
            val hours = clouds.filter { it.timeMillis + HOUR > from && it.timeMillis < to }
            val runs = cloudRuns(hours)
            if (runs.isNotEmpty()) {
                append(". ").append(laneClouds).append(": ")
                append(runs.joinToString(", ") { (a, b, kind) -> "${when (kind) { 0 -> clear; 1 -> partly; else -> overcast }} ${span(a.coerceAtLeast(from), b.coerceAtMost(to))}" })
            }
        }
        append(". ").append(laneMoon).append(": ")
        append(if (moonRuns.isEmpty()) moonDown else moonRuns.joinToString(", ") { (a, b) -> "$moonUp ${span(a, b)}" })
        append(". ").append(laneBest).append(": ")
        append(plan.bestWindow?.let { span(it.startMillis, it.endMillis) } ?: bestNone)
    }

    val laneStyle = MaterialTheme.typography.labelLarge.copy(color = cs.onSurfaceVariant)
    val inStyle = MaterialTheme.typography.labelMedium
    val hourStyle = MaterialTheme.typography.labelMedium.copy(color = cs.onSurfaceVariant)

    // Raderna växer med texten i dem, så att orden ryms även med förstorad text.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val barDp = with(density) { maxOf(24.dp, inStyle.lineHeight.toDp() + 4.dp) }
    val skyDp = barDp + 8.dp
    val gapDp = 10.dp
    val hoursDp = with(density) { hourStyle.lineHeight.toDp() } + 12.dp
    val totalDp = skyDp + gapDp + (if (showClouds) barDp + gapDp else 0.dp) + barDp + gapDp + barDp + hoursDp
    Canvas(modifier.fillMaxWidth().height(totalDp).semantics { contentDescription = description }) {
        val skyH = skyDp.toPx()
        val barH = barDp.toPx()
        val gap = gapDp.toPx()
        val skyY = 0f
        // Molnen direkt under himlen: de hör ihop – moln skymmer den mörka himlen.
        val cloudY = skyH + gap
        val moonY = if (showClouds) cloudY + barH + gap else skyH + gap
        val bestY = moonY + barH + gap
        val lanesBottom = bestY + barH

        // Radnamnen i en egen spalt till vänster, lika bred som det längsta namnet.
        val rows = buildList {
            add(laneSky to skyY + skyH / 2)
            if (showClouds) add(laneClouds to cloudY + barH / 2)
            add(laneMoon to moonY + barH / 2)
            add(laneBest to bestY + barH / 2)
        }
        val names = rows.map { measurer.measure(it.first, laneStyle) }
        val gutter = names.maxOf { it.size.width } + 12.dp.toPx()
        rows.forEachIndexed { i, (_, cy) ->
            drawText(names[i], topLeft = Offset(0f, cy - names[i].size.height / 2f))
        }
        val left = gutter
        val width = size.width - gutter
        fun x(t: Long) = left + ((t - from).toFloat() / (to - from)) * width
        fun lane(y: Float, h: Float) = Path().apply { addRoundRect(RoundRect(left, y, left + width, y + h, CornerRadius(h / 2))) }

        // Himlen: en enda toning efter solens höjd, från ljust genom skymningen till helt mörkt och tillbaka.
        clipPath(lane(skyY, skyH)) {
            if (samples.size >= 2) {
                val stops = samples.map { s ->
                    val f = ((x(s.timeMillis) - left) / width).coerceIn(0f, 1f)
                    f to twilightColor(s.sunAltitudeDeg)
                }.toTypedArray()
                drawRect(Brush.horizontalGradient(*stops, startX = left, endX = left + width), Offset(left, skyY), Size(width, skyH))
            }
            // Orden i fälten, där de får plats.
            val dusk = plan.astronomicalDuskMillis
            val dawn = plan.astronomicalDawnMillis
            val sunset = plan.sunsetMillis ?: from
            val sunrise = plan.sunriseMillis ?: to
            val segments = buildList {
                add(Triple(from, sunset, light))
                if (dusk != null && dawn != null) {
                    add(Triple(sunset, dusk, twilight))
                    add(Triple(dusk, dawn, dark))
                    add(Triple(dawn, sunrise, twilight))
                } else {
                    add(Triple(sunset, sunrise, twilight))
                }
                add(Triple(sunrise, to, light))
            }
            segments.forEach { (a, b, word) ->
                // Himlens fält är alltid mörka (natten) eller grå (dagen): ljus text i båda temana.
                labelIn(measurer, word, inStyle.copy(color = SKY_TEXT), x(a), x(b), skyY, skyH)
            }
        }

        // Moln: ljusa fält, tätare ju mer molnigt, med orden där de får plats.
        if (clouds != null) clipPath(lane(cloudY, barH)) {
            drawRect(TRACK, Offset(left, cloudY), Size(width, barH))
            val hours = clouds.filter { it.timeMillis + HOUR > from && it.timeMillis < to }
            // Varje värde gäller timmen fram till sin tid ([timeMillis - 1 h, timeMillis]).
            hours.forEach { h ->
                // Kanterna på hela pixlar: annars blir det ljusa eller mörka glipor mellan timmarna.
                val a = kotlin.math.round(x(h.timeMillis - HOUR).coerceAtLeast(left))
                val b = kotlin.math.round(x(h.timeMillis).coerceAtMost(left + width))
                if (b > a) drawRect(cloud.copy(alpha = 0.08f + 0.8f * h.total / 8f), Offset(a, cloudY), Size(b - a, barH))
            }
            cloudRuns(hours).forEach { (a, b, kind) ->
                val word = when (kind) { 0 -> clear; 1 -> partly; else -> overcast }
                val color = if (kind == 2) cs.surface else cs.onSurface
                // (mulet: ljus text på det täta fältet, som är ljust i mörkt tema och mörkt i ljust)
                labelIn(measurer, word, inStyle.copy(color = color), x(a).coerceAtLeast(left), x(b).coerceAtMost(left + width), cloudY, barH)
            }
        }

        // Månen: spåret svagt, guld där den är uppe.
        clipPath(lane(moonY, barH)) {
            drawRect(TRACK, Offset(left, moonY), Size(width, barH))
            val runs = moonRuns
            val gold = SkyColors.Wanderer.copy(alpha = 0.55f + 0.45f * plan.moonIllumination.toFloat())
            runs.forEach { (a, b) ->
                drawRoundRect(gold, Offset(x(a), moonY), Size(x(b) - x(a), barH), CornerRadius(barH / 2))
                labelIn(measurer, moonUp, inStyle.copy(color = ON_GOLD), x(a), x(b), moonY, barH)
            }
            if (runs.isEmpty()) labelIn(measurer, moonDown, inStyle.copy(color = cs.onSurfaceVariant), left, left + width, moonY, barH)
        }

        // Bäst: nattens svar, med tiderna i stapeln när de får plats.
        clipPath(lane(bestY, barH)) {
            drawRect(TRACK, Offset(left, bestY), Size(width, barH))
            val w = plan.bestWindow
            if (w != null) {
                val a = x(w.startMillis)
                val b = x(w.endMillis)
                drawRoundRect(cs.primary, Offset(a, bestY), Size(b - a, barH), CornerRadius(barH / 2))
                labelIn(measurer, "${formatTime(w.startMillis)}–${formatTime(w.endMillis)}", inStyle.copy(color = cs.onPrimary), a, b, bestY, barH)
            } else {
                labelIn(measurer, bestNone, inStyle.copy(color = cs.onSurfaceVariant), left, left + width, bestY, barH)
            }
        }

        // Just nu: ett streck genom alla tre raderna.
        if (nowMillis in from..to) {
            val nx = x(nowMillis)
            drawLine(cs.onSurface, Offset(nx, -3.dp.toPx()), Offset(nx, lanesBottom + 3.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }

        // Klockslag under raderna: bara timmen, så glest att etiketterna aldrig krockar.
        val hours = (to - from) / 3_600_000.0
        val widest = measurer.measure(formatHour(from), hourStyle).size.width + 14.dp.toPx()
        val perHour = width / hours.toFloat()
        val stepHours = listOf(1, 2, 3, 4, 6).firstOrNull { it * perHour >= widest } ?: 6
        var tick = Instant.ofEpochMilli(from).atZone(zone).withMinute(0).withSecond(0).withNano(0).plusHours(1)
        var lastRight = Float.NEGATIVE_INFINITY
        while (tick.toInstant().toEpochMilli() < to) {
            val t = tick.toInstant().toEpochMilli()
            val text = if (tick.hour % stepHours == 0) measurer.measure(formatHour(t), hourStyle) else null
            val tx = text?.let { x(t) - it.size.width / 2f } ?: 0f
            // Bara klockslag som får stå mitt under sin timme, utan att krocka med grannen.
            if (text != null && tx >= left - 2.dp.toPx() && tx + text.size.width <= size.width + 2.dp.toPx() && tx >= lastRight + 8.dp.toPx()) {
                lastRight = tx + text.size.width
                drawLine(cs.onSurfaceVariant.copy(alpha = 0.5f), Offset(x(t), lanesBottom + 4.dp.toPx()), Offset(x(t), lanesBottom + 8.dp.toPx()), strokeWidth = 1.dp.toPx())
                drawText(text, topLeft = Offset(tx, lanesBottom + 9.dp.toPx()))
            }
            tick = tick.plusHours(1)
        }
    }
}

/** Ett ord mitt i ett fält, bara om det får plats med luft runt sig. */
private fun DrawScope.labelIn(measurer: TextMeasurer, word: String, style: TextStyle, x0: Float, x1: Float, y: Float, h: Float) {
    val text = measurer.measure(word, style)
    if (x1 - x0 < text.size.width + 16.dp.toPx()) return
    drawText(text, topLeft = Offset((x0 + x1) / 2f - text.size.width / 2f, y + h / 2f - text.size.height / 2f))
}

/**
 * Himlens ton efter solens höjd: ljus ovanför horisonten, mörknande genom skymningen och helt mörk
 * när solen är 18° under horisonten. Mjukt hela vägen, utan steg.
 */
internal fun twilightColor(sunAltitudeDeg: Double): Color {
    val depth = -0.833 - sunAltitudeDeg
    return if (depth <= 11.2) {
        lerp(DAY, DUSK_END, (depth / 11.2).coerceIn(0.0, 1.0).toFloat())
    } else {
        lerp(DUSK_END, DARK, ((depth - 11.2) / 6.0).coerceIn(0.0, 1.0).toFloat())
    }
}

/** Sammanhängande timmar av samma slag: 0 = klart (0–2 åttondelar), 1 = halvklart, 2 = mulet (6–8). */
internal fun cloudRuns(hours: List<CloudHour>): List<Triple<Long, Long, Int>> {
    fun kind(h: CloudHour) = when { h.total <= 2 -> 0; h.total <= 5 -> 1; else -> 2 }
    val runs = mutableListOf<Triple<Long, Long, Int>>()
    hours.forEach { h ->
        val k = kind(h)
        val last = runs.lastOrNull()
        if (last != null && last.third == k && last.second == h.timeMillis - HOUR) {
            runs[runs.lastIndex] = Triple(last.first, h.timeMillis, k)
        } else {
            runs += Triple(h.timeMillis - HOUR, h.timeMillis, k)
        }
    }
    return runs
}

private const val HOUR = 3_600_000L

/** Molnens färg: ljust grå. */
private val CLOUD = Color(0xFFE5E2E1)

/** Text i himlens fält (alltid mörka eller grå). */
private val SKY_TEXT = Color(0xFFE5E2E1)

/** Total höjd: raderna plus klockslagen under dem. */

/** Himlens ton i dagsljus. */
private val DAY = Color(0xFF6F6D6A)

/** Himlens ton när solen är ungefär 12° under horisonten (nautisk skymning slut). */
private val DUSK_END = Color(0xFF353534)

/** Helt mörkt. */
private val DARK = Color(0xFF050505)

/** Spåret under månen och bästa tiden. */
private val TRACK = Color(0x33000000)

/** Text på guld. */
private val ON_GOLD = Color(0xFF3A2C0C)
