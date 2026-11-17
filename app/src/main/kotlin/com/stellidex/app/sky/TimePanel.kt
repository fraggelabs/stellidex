package com.stellidex.app.sky

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToLong
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.photo.twilightColor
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

    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        // Det man valt, stort: klockslaget och dagen. "Nu" när himlen följer klockan.
        Column(Modifier.weight(1f)) {
            Text(
                if (fixedTime == null) stringResource(R.string.time_now) else timeFormat.format(java.util.Date(now)),
                style = androidx.compose.material3.MaterialTheme.typography.displaySmall,
                color = if (fixedTime == null) androidx.compose.material3.MaterialTheme.colorScheme.onSurface else androidx.compose.material3.MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false,
                // Krymper hellre än att kapas ("10:35 PM" på en smal telefon).
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 36.sp, stepSize = 1.sp),
            )
            Text(dayText, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        // En dag bakåt eller framåt: samma klockslag, en annan natt. I mitten: tillbaka till nu.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SkyIconButton(R.drawable.ic_back, stringResource(R.string.time_prev_day), onClick = {
                night = night.minusDays(1); onChange(now - DAY)
            }, size = 40.dp)
            NowButton(isNow = fixedTime == null, modifier = Modifier) {
                night = NightPlanner.tonight(System.currentTimeMillis(), location); onChange(null)
            }
            SkyIconButton(R.drawable.ic_next, stringResource(R.string.time_next_day), onClick = {
                night = night.plusDays(1); onChange(now + DAY)
            }, size = 40.dp)
        }
      }
        Box(Modifier.padding(top = 4.dp)) {
            val hourFormat = remember(locale) {
                DateTimeFormatter.ofPattern(if (android.text.format.DateFormat.is24HourFormat(context)) "H" else "h a", locale)
            }
            val spoken = "${timeFormat.format(java.util.Date(now))}, $dayText"
            if (currentPlan != null) NightScrubber(currentPlan, now, { Instant.ofEpochMilli(it).atZone(zone).format(hourFormat) }, spoken) { t -> onChange(t) }
            else Box(Modifier.fillMaxWidth().height(SCRUBBER_HEIGHT))
        }
    }
}

private const val DAY = 24 * 3_600_000L
/** Reglagets höjd med klockslagen, medan natten räknas fram. */
private val SCRUBBER_HEIGHT = 64.dp

/**
 * Reglaget: Materials Slider, där spåret är nattens himmel från middag till middag (ljust, skymning,
 * mörkt, gryning) med klockslagen under. Dra eller tryck var som helst; tiden fäster på var femte
 * minut. TalkBack läser upp klockslaget.
 */
@Composable
private fun NightScrubber(plan: NightPlan, value: Long, formatHour: (Long) -> String, spoken: String, onChange: (Long) -> Unit) {
    val measurer = rememberTextMeasurer()
    val hourStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    // Glappet runt handtaget har samma färg som ytan under reglaget.
    val handleGap = com.stellidex.app.ui.currentBackground()
    val from = plan.startMillis
    val to = plan.endMillis
    // I minuter från nattens början: epokens millisekunder ryms inte exakt i en Float.
    val length = ((to - from) / 60_000L).toFloat()
    val current = (value.coerceIn(from, to) - from) / 60_000f
    val state = remember(plan) { androidx.compose.material3.SliderState(current, trackRange = 0f..length) }
    state.value = current
    androidx.compose.material3.Slider(
        state = state,
        // Fäster på hela fem minuter på klockan (nattens början ligger sällan på en sådan).
        onValueChange = { minutes ->
            val t = from + (minutes * 60_000f).roundToLong()
            onChange((((t + FIVE_MINUTES / 2) / FIVE_MINUTES) * FIVE_MINUTES).coerceIn(from, to))
        },
        // Plats under spåret för klockslagen, som spåret ritar där.
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = HOURS_HEIGHT)
            .semantics { stateDescription = spoken },
        track = { sliderState ->
            Canvas(Modifier.fillMaxWidth().height(TRACK_HEIGHT)) {
                val radius = size.height / 2
                fun x(t: Long) = ((t - from).toFloat() / (to - from)) * size.width
                // Spåret: himlens ton genom natten.
                val stops = plan.samples.map { (x(it.timeMillis) / size.width).coerceIn(0f, 1f) to twilightColor(it.sunAltitudeDeg) }.toTypedArray()
                if (stops.size >= 2) {
                    drawRoundRect(Brush.horizontalGradient(*stops, startX = 0f, endX = size.width), Offset.Zero, size, CornerRadius(radius))
                }
                // Glipan mellan spåret och Materials handtag.
                val cx = sliderState.coercedValueAsFraction * size.width
                val gap = 6.dp.toPx()
                drawRect(handleGap, Offset(cx - gap, 0f), Size(gap * 2, size.height))
                // Klockslag under spåret: så tätt som bredden tillåter, och aldrig ovanpå varandra.
                val zone = ZoneId.systemDefault()
                val widest = measurer.measure(formatHour(from), hourStyle).size.width + 12.dp.toPx()
                val perHour = size.width / ((to - from) / 3_600_000f)
                val step = listOf(1, 2, 3, 4, 6).firstOrNull { it * perHour >= widest } ?: 6
                var lastRight = Float.NEGATIVE_INFINITY
                var tick = Instant.ofEpochMilli(from).atZone(zone).withMinute(0).withSecond(0).withNano(0).plusHours(1)
                // Spårets mitt ligger mitt i reglaget: klockslagen under reglagets nederkant.
                val labelsTop = size.height / 2 + SLIDER_HALF_HEIGHT.toPx() - 2.dp.toPx()
                while (tick.toInstant().toEpochMilli() < to) {
                    if (tick.hour % step == 0) {
                        val t = tick.toInstant().toEpochMilli()
                        val text = measurer.measure(formatHour(t), hourStyle)
                        val tx = x(t) - text.size.width / 2f
                        if (tx >= 0f && tx + text.size.width <= size.width && tx >= lastRight + 6.dp.toPx()) {
                            lastRight = tx + text.size.width
                            drawText(text, topLeft = Offset(tx, labelsTop))
                        }
                    }
                    tick = tick.plusHours(1)
                }
            }
        },
    )
}

/** Spårets höjd: nattens himmel ska synas. */
private val TRACK_HEIGHT = 30.dp

/** Halva reglagets höjd (Materials handtag är 44 dp högt). */
private val SLIDER_HALF_HEIGHT = 22.dp

/** Utrymmet för klockslagen under reglaget. */
private val HOURS_HEIGHT = 20.dp

private const val FIVE_MINUTES = 5 * 60_000L

/** "Nu": tillbaka till just nu. Avstängd när himlen redan visar nu. */
@Composable
private fun NowButton(isNow: Boolean, modifier: Modifier, onClick: () -> Unit) {
    androidx.compose.material3.Button(onClick = onClick, enabled = !isNow, modifier = modifier) {
        Text(stringResource(R.string.time_back_to_now))
    }
}
