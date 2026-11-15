package com.stellidex.app.sky

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.photo.twilightColor
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.jelly
import com.stellidex.app.ui.jellyPress
import com.stellidex.astro.GeoLocation
import com.stellidex.astro.NightPlan
import com.stellidex.astro.NightPlanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Tidspanelen: välj vilken tid himlen ska visa. Reglagets spår är själva natten – ljust, skymning,
 * mörkt och gryning, med samma toning som i fotoläget – så att man ser var på natten man drar till.
 * Under: dagen bakåt, tillbaka till nu, dagen framåt.
 *
 * @param fixedTime tiden himlen visar, eller null för just nu (då går klockan)
 */
@Composable
fun ColumnScope.TimePanelContent(fixedTime: Long?, location: GeoLocation, onChange: (Long?) -> Unit) {
    val now = fixedTime ?: System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    // Natten som visas: från platsens middag till nästa (samma natt som fotoläget räknar med).
    var night by remember { mutableStateOf(NightPlanner.tonight(now, location)) }
    var plan by remember { mutableStateOf<NightPlan?>(null) }
    LaunchedEffect(night, location) { plan = withContext(Dispatchers.Default) { NightPlanner.plan(night, location) } }
    val currentPlan = plan

    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val timeFormat = remember(locale) { android.text.format.DateFormat.getTimeFormat(context) }
    val shown = Instant.ofEpochMilli(now).atZone(zone)
    val today = LocalDate.now(zone)
    val dayText = when (shown.toLocalDate()) {
        today -> stringResource(R.string.time_today)
        today.plusDays(1) -> stringResource(R.string.time_tomorrow)
        today.minusDays(1) -> stringResource(R.string.time_yesterday)
        else -> shown.format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale)).replaceFirstChar { it.titlecase(locale) }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        // Det man valt, stort: klockslaget och dagen. "Nu" när himlen följer klockan.
        Column(Modifier.weight(1f)) {
            Text(
                if (fixedTime == null) stringResource(R.string.time_now) else timeFormat.format(java.util.Date(now)),
                fontFamily = Nunito, lineHeight = 40.sp, fontWeight = FontWeight(800),
                color = if (fixedTime == null) SkyColors.OnSurface else SkyColors.Aurora, maxLines = 1, softWrap = false,
                // Krymper hellre än att kapas ("10:35 PM" på en smal telefon).
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 36.sp, stepSize = 1.sp),
            )
            Text(dayText, fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(700), color = SkyColors.Muted, maxLines = 1)
        }
        // En dag bakåt eller framåt: samma klockslag, en annan natt. I mitten: tillbaka till nu.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            JellyButton(R.drawable.ic_back, stringResource(R.string.time_prev_day), onClick = {
                night = night.minusDays(1); onChange(now - DAY)
            }, size = 44.dp)
            NowButton(isNow = fixedTime == null, modifier = Modifier.width(64.dp)) {
                night = NightPlanner.tonight(System.currentTimeMillis(), location); onChange(null)
            }
            JellyButton(R.drawable.ic_next, stringResource(R.string.time_next_day), onClick = {
                night = night.plusDays(1); onChange(now + DAY)
            }, size = 44.dp)
        }
      }
        Box(Modifier.padding(top = 12.dp, bottom = 4.dp)) {
            val hourFormat = remember(locale) {
                DateTimeFormatter.ofPattern(if (android.text.format.DateFormat.is24HourFormat(context)) "H" else "h a", locale)
            }
            if (currentPlan != null) NightScrubber(currentPlan, now, { Instant.ofEpochMilli(it).atZone(zone).format(hourFormat) }) { t -> onChange(t) }
            else Box(Modifier.fillMaxWidth().height(SCRUBBER_HEIGHT))
        }
    }
}

private const val DAY = 24 * 3_600_000L
private val SCRUBBER_HEIGHT = 70.dp

/**
 * Reglaget: spåret är nattens himmel från middag till middag, och den mint kulan är tiden himlen
 * visar. Dra eller tryck var som helst; tiden fäster på var femte minut.
 */
@Composable
private fun NightScrubber(plan: NightPlan, value: Long, formatHour: (Long) -> String, onChange: (Long) -> Unit) {
    val measurer = rememberTextMeasurer()
    val hourStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight(700), fontSize = 12.sp, color = SkyColors.Muted)
    val change by rememberUpdatedState(onChange)
    val from = plan.startMillis
    val to = plan.endMillis
    fun timeAt(x: Float, width: Float): Long {
        val t = from + ((x / width).coerceIn(0f, 1f) * (to - from)).toLong()
        return (t / FIVE_MINUTES) * FIVE_MINUTES
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(SCRUBBER_HEIGHT)
            .pointerInput(plan) { detectTapGestures { change(timeAt(it.x, size.width.toFloat())) } }
            .pointerInput(plan) {
                detectHorizontalDragGestures { change2, _ -> change(timeAt(change2.position.x, size.width.toFloat())) }
            },
    ) {
        val trackTop = 8.dp.toPx()
        val trackH = 30.dp.toPx()
        val radius = trackH / 2
        fun x(t: Long) = ((t - from).toFloat() / (to - from)) * size.width
        // Spåret: himlens ton genom natten.
        val stops = plan.samples.map { ((x(it.timeMillis)) / size.width).coerceIn(0f, 1f) to twilightColor(it.sunAltitudeDeg) }.toTypedArray()
        if (stops.size >= 2) {
            drawRoundRect(Brush.horizontalGradient(*stops, startX = 0f, endX = size.width), Offset(0f, trackTop), Size(size.width, trackH), CornerRadius(radius))
        }
        // Klockslag under spåret: så tätt som bredden tillåter, och aldrig ovanpå varandra.
        val zone = ZoneId.systemDefault()
        val widest = measurer.measure(formatHour(from), hourStyle).size.width + 12.dp.toPx()
        val perHour = size.width / ((to - from) / 3_600_000f)
        val step = listOf(1, 2, 3, 4, 6).firstOrNull { it * perHour >= widest } ?: 6
        var lastRight = Float.NEGATIVE_INFINITY
        var tick = Instant.ofEpochMilli(from).atZone(zone).withMinute(0).withSecond(0).withNano(0).plusHours(1)
        while (tick.toInstant().toEpochMilli() < to) {
            if (tick.hour % step == 0) {
                val t = tick.toInstant().toEpochMilli()
                val text = measurer.measure(formatHour(t), hourStyle)
                val tx = x(t) - text.size.width / 2f
                if (tx >= 0f && tx + text.size.width <= size.width && tx >= lastRight + 6.dp.toPx()) {
                    lastRight = tx + text.size.width
                    drawText(text, topLeft = Offset(tx, trackTop + trackH + 6.dp.toPx()))
                }
            }
            tick = tick.plusHours(1)
        }
        // Kulan: mint gelé med ljus överkant och violett skugga.
        val cx = x(value.coerceIn(from, to)).coerceIn(radius, size.width - radius)
        val cy = trackTop + trackH / 2
        val knob = 15.dp.toPx()
        drawCircle(SkyColors.Shadow.copy(alpha = 0.5f), knob + 2.dp.toPx(), Offset(cx, cy + 2.dp.toPx()))
        drawCircle(Brush.verticalGradient(listOf(com.stellidex.app.photo.AURORA_TOP, SkyColors.Aurora), startY = cy - knob, endY = cy + knob), knob, Offset(cx, cy))
        drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f), knob * 0.32f, Offset(cx - knob * 0.25f, cy - knob * 0.35f))
    }
}

private const val FIVE_MINUTES = 5 * 60_000L

/** "Nu": mint när himlen visar just nu. Annars neutral, och ett tryck går tillbaka till nu. */
@Composable
private fun NowButton(isNow: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val text by animateColorAsState(if (isNow) SkyColors.OnAurora else SkyColors.OnSurface, label = "nu")
    Box(
        modifier
            .height(44.dp)
            .jellyPress(interaction)
            .jelly(
                RoundedCornerShape(22.dp),
                top = if (isNow) com.stellidex.app.photo.AURORA_TOP else SkyColors.JellyTop,
                bottom = if (isNow) SkyColors.Aurora else SkyColors.JellyBottom,
                elevation = 6.dp,
                sheen = false,
            )
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = !isNow, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.time_back_to_now), fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = text)
    }
}
