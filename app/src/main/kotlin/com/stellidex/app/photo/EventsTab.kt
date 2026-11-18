package com.stellidex.app.photo

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.stellidex.app.ui.Spacing
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.sky.SkyIconButton
import com.stellidex.astro.AuroraChance
import com.stellidex.astro.AuroraNight
import com.stellidex.astro.SatellitePass
import com.stellidex.astro.ShowerPeak
import com.stellidex.data.EventAlert
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Händelser: det som bara händer ibland. Överst norrskenet i natt, stort, med Kp-prognosen som ett
 * stapeldiagram över de mörka timmarna – sidans enda djärva del. Under: ISS-passager, meteorsvärmar
 * och notiserna, som lugna rader.
 */
@Composable
fun EventsTab(
    events: PhotoEvents?,
    now: Long,
    time: (Long) -> String,
    alerts: Set<EventAlert>,
    onAlert: (EventAlert, Boolean) -> Unit,
    onShowPass: (Long) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(24.dp))
        if (events == null) {
            Spacer(Modifier.height(240.dp))
            return@Column
        }
        AuroraAnswer(events, time)
        Spacer(Modifier.height(Spacing.l))
        androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp)) {
                if (events.kp != null) {
                    KpChart(events, now)
                    Spacer(Modifier.height(Spacing.s))
                    events.auroraNights.drop(1).forEachIndexed { i, night ->
                        Text(
                            stringResource(if (i == 0) R.string.events_tomorrow else R.string.events_day_after) + ": " + chanceText(night),
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(stringResource(R.string.events_kp_source), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.s))
                } else {
                    Text(stringResource(R.string.events_kp_offline), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        IssSection(events.passes, now, time, onShowPass)
        ShowerSection(events.showers)
        Spacer(Modifier.height(20.dp))
        EventAlertsCard(alerts, onAlert)
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun chanceText(night: AuroraNight): String {
    val chance = night.chance
    val word = when {
        night.dark == null -> stringResource(R.string.events_no_dark)
        chance == null -> stringResource(R.string.events_no_forecast)
        else -> stringResource(chanceRes(chance))
    }
    return if (night.maxKp != null && night.dark != null) "$word (Kp ${EventsWorker.kpText(night.maxKp!!)})" else word
}

private fun chanceRes(chance: AuroraChance) = when (chance) {
    AuroraChance.GOOD -> R.string.events_chance_good
    AuroraChance.POSSIBLE -> R.string.events_chance_possible
    AuroraChance.SLIM -> R.string.events_chance_slim
    AuroraChance.UNLIKELY -> R.string.events_chance_unlikely
}

/** Nattens svar, stort: chansen i natt, och varför. */
@Composable
private fun AuroraAnswer(events: PhotoEvents, time: (Long) -> String) {
    val tonight = events.auroraNights.firstOrNull()
    val chance = tonight?.chance
    val value = when {
        tonight == null || events.kp == null -> stringResource(R.string.events_no_forecast)
        tonight.dark == null -> stringResource(R.string.events_no_dark)
        chance == null -> stringResource(R.string.events_no_forecast)
        else -> stringResource(chanceRes(chance))
    }
    val color = when (chance) {
        AuroraChance.GOOD, AuroraChance.POSSIBLE -> MaterialTheme.colorScheme.primary
        // Liten chans: temats tredje färg, mellan accenten (goda chanser) och vanlig text.
        AuroraChance.SLIM -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Text(stringResource(R.string.events_aurora_label), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
        value, style = MaterialTheme.typography.displayMedium, color = color, maxLines = 1, softWrap = false,
        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 44.sp, stepSize = 2.sp),
    )
    val needed = EventsWorker.kpText(events.kpNeeded)
    val why = buildString {
        if (tonight?.maxKp != null && tonight.peakMillis != null) {
            append(stringResource(R.string.events_kp_peak, EventsWorker.kpText(tonight.maxKp!!), time(tonight.peakMillis!!)))
            append(' ')
        }
        append(stringResource(if (events.location.latitudeDeg >= 0) R.string.events_kp_needed_north else R.string.events_kp_needed_south, needed))
    }
    Text(why, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.s))
}

/**
 * Kp-prognosen: en stapel per tretimmarsperiod. De mörka timmarna ligger som ett djupare band bakom,
 * strecket är det Kp som behövs här, och staplar som når upp till strecket har accentfärgen.
 */
@Composable
private fun KpChart(events: PhotoEvents, now: Long) {
    val cs = MaterialTheme.colorScheme
    val kp = events.kp ?: return
    val zone = ZoneId.systemDefault()
    val locale = LocalConfiguration.current.locales[0]
    val dayFormat = remember(locale) { DateTimeFormatter.ofPattern("EEE d/M", locale) }
    val from = ((now - 6 * HOUR) / (3 * HOUR)) * (3 * HOUR)
    val periods = kp.periods.filter { it.endMillis > from }
    if (periods.isEmpty()) return
    val to = periods.maxOf { it.endMillis }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = cs.onSurfaceVariant)
    // Strecket för det Kp som behövs: temats tredje färg, skilt från accenten på staplarna som når dit.
    val lineStyle = MaterialTheme.typography.labelMedium.copy(color = cs.tertiary)
    val lineLabel = stringResource(R.string.events_kp_line, EventsWorker.kpText(events.kpNeeded))
    // För TalkBack: det högsta Kp-värdet per dygn och det som behövs här.
    val perDay = periods.groupBy { Instant.ofEpochMilli(it.startMillis).atZone(zone).toLocalDate() }
        .map { (date, list) ->
            stringResource(R.string.chart_kp_day, date.format(dayFormat).replaceFirstChar { it.titlecase(locale) }, EventsWorker.kpText(list.maxOf { it.kp }))
        }
    val description = stringResource(R.string.chart_kp_desc, perDay.joinToString(", "), EventsWorker.kpText(events.kpNeeded))
    // Höjden växer med dagarnas text, så att de ryms även med förstorad text.
    val darkBand = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.4f)
    val labelsHeight = with(androidx.compose.ui.platform.LocalDensity.current) { labelStyle.lineHeight.toDp() }
    Canvas(Modifier.fillMaxWidth().height(114.dp + labelsHeight).semantics { contentDescription = description }) {
        val chartH = 100.dp.toPx()
        val top = 8.dp.toPx()
        fun x(t: Long) = ((t - from).toFloat() / (to - from)) * size.width
        fun y(value: Double) = top + chartH - (value / 9.0).toFloat().coerceIn(0f, 1f) * chartH
        // Mörkret bakom: ett svagt mörkare band, lättare i ljust tema så att det inte blir tungt på det ljusa kortet.
        events.auroraNights.forEach { night ->
            val dark = night.dark ?: return@forEach
            val l = x(dark.startMillis).coerceIn(0f, size.width)
            val r = x(dark.endMillis).coerceIn(0f, size.width)
            if (r > l) drawRoundRect(darkBand, Offset(l, top), Size(r - l, chartH), CornerRadius(10.dp.toPx()))
        }
        // Staplarna.
        val slot = x(from + 3 * HOUR) - x(from)
        periods.forEach { p ->
            val left = x(p.startMillis) + slot * 0.15f
            val w = slot * 0.7f
            val yTop = y(maxOf(p.kp, 0.25))
            val reaches = p.kp >= events.kpNeeded
            val color = if (reaches) cs.primary else cs.onSurfaceVariant.copy(alpha = if (p.observed) 0.45f else 0.3f)
            drawRoundRect(color, Offset(left, yTop), Size(w, top + chartH - yTop), CornerRadius(minOf(w / 2f, 4.dp.toPx())))
        }
        // Det som behövs här.
        val lineY = y(events.kpNeeded)
        drawLine(cs.tertiary, Offset(0f, lineY), Offset(size.width, lineY), strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
        val label = measurer.measure(lineLabel, lineStyle)
        val labelY = if (lineY - label.size.height - 2.dp.toPx() >= 0f) lineY - label.size.height - 2.dp.toPx() else lineY + 2.dp.toPx()
        drawText(label, topLeft = Offset(size.width - label.size.width, labelY))
        // Nu.
        if (now in from..to) {
            val nx = x(now)
            drawLine(cs.onSurface.copy(alpha = 0.7f), Offset(nx, top), Offset(nx, top + chartH), strokeWidth = 2.dp.toPx())
        }
        // Dagarna under, vid midnatt.
        var day = Instant.ofEpochMilli(from).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone)
        var lastRight = Float.NEGATIVE_INFINITY
        while (day.toInstant().toEpochMilli() < to) {
            val t = day.toInstant().toEpochMilli()
            val text = measurer.measure(day.format(dayFormat).replaceFirstChar { it.titlecase(locale) }, labelStyle)
            val tx = (x(t) - text.size.width / 2f).coerceIn(0f, size.width - text.size.width)
            drawLine(cs.onSurfaceVariant.copy(alpha = 0.4f), Offset(x(t), top + chartH), Offset(x(t), top + chartH + 4.dp.toPx()), strokeWidth = 1.dp.toPx())
            // En dag som inte ryms bredvid den förra hoppas över, i stället för att skrivas ovanpå.
            if (tx >= lastRight + 8.dp.toPx()) {
                drawText(text, topLeft = Offset(tx, top + chartH + 6.dp.toPx()))
                lastRight = tx + text.size.width
            }
            day = day.plusDays(1)
        }
    }
}

@Composable
private fun SectionTitle(icon: Int, title: String, why: String) {
    Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    }
    Text(why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.xs))
}

@Composable
private fun IssSection(passes: List<SatellitePass>?, now: Long, time: (Long) -> String, onShowPass: (Long) -> Unit) {
    SectionTitle(R.drawable.ic_satellite, stringResource(R.string.events_iss_title), stringResource(R.string.events_iss_why))
    when {
        passes == null -> Quiet(stringResource(R.string.events_iss_no_orbit))
        passes.isEmpty() -> Quiet(stringResource(R.string.events_iss_none))
        else -> {
            val directions = stringArrayResource(R.array.compass_directions)
            fun direction(az: Double) = directions[((az / 45.0).roundToInt() % 8 + 8) % 8]
            passes.take(5).forEach { pass ->
                androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth().padding(top = Spacing.s)) {
                    Row(Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.s, top = Spacing.m, bottom = Spacing.m), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        Column(Modifier.width(92.dp)) {
                            Text(
                                time(pass.startMillis), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false,
                                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 15.sp, maxFontSize = 22.sp, stepSize = 1.sp),
                            )
                            Text(dayText(pass.startMillis, now), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.events_iss_path, direction(pass.startAzimuthDeg), direction(pass.endAzimuthDeg), pass.peakAltitudeDeg.roundToInt()),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val minutes = ((pass.durationMillis + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                            val bright = pass.peakAltitudeDeg >= BRIGHT_PASS_DEG
                            Text(
                                stringResource(R.string.events_iss_minutes, minutes) + if (bright) ", " + stringResource(R.string.events_iss_bright).lowercase() else "",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (bright) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SkyIconButton(R.drawable.ic_my_direction, stringResource(R.string.events_iss_show), onClick = { onShowPass(pass.peakMillis) }, size = 40.dp)
                    }
                }
            }
        }
    }
}

/** "I kväll", "I morgon" eller "tor 19/11". */
@Composable
private fun dayText(millis: Long, now: Long): String {
    val zone = ZoneId.systemDefault()
    val locale = LocalConfiguration.current.locales[0]
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when (date) {
        today -> stringResource(R.string.time_today)
        today.plusDays(1) -> stringResource(R.string.time_tomorrow)
        else -> date.format(DateTimeFormatter.ofPattern("EEE d/M", locale)).trimEnd('.').replaceFirstChar { it.titlecase(locale) }
    }
}

@Composable
private fun ShowerSection(showers: List<ShowerPeak>) {
    SectionTitle(R.drawable.ic_meteor, stringResource(R.string.events_meteors_title), stringResource(R.string.events_meteors_why))
    var showAll by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateTimeFormatter.ofPattern("d MMMM", locale) }
    (if (showAll) showers else showers.take(FIRST_SHOWERS)).forEach { peak ->
        androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth().padding(top = Spacing.s)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(showerName(peak.shower.code)),
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1, modifier = Modifier.weight(1f),
                    )
                    if (peak.activeNow) {
                        androidx.compose.material3.Badge(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.primary) {
                            Text(stringResource(R.string.events_meteor_active), modifier = Modifier.padding(horizontal = 4.dp))
                        }
                    }
                }
                Text(
                    stringResource(R.string.events_meteor_peak, peak.night.plusDays(1).format(dateFormat)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (peak.ratePerHour >= 1) stringResource(R.string.events_meteor_rate, peak.ratePerHour) else stringResource(R.string.events_meteor_low),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (peak.ratePerHour >= 20) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val moon = (peak.moonIllumination * 100).roundToInt()
                Text(
                    stringResource(if (peak.moonIllumination >= 0.5) R.string.events_meteor_moon else R.string.events_meteor_dark_moon, moon),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (peak.moonIllumination >= 0.5) com.stellidex.app.ui.SkyColors.Wanderer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (!showAll && showers.size > FIRST_SHOWERS) {
        androidx.compose.material3.FilledTonalButton(onClick = { showAll = true }, modifier = Modifier.padding(top = 12.dp)) {
            Text(stringResource(R.string.events_meteor_show_all))
        }
    }
}

@Composable
private fun Quiet(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.s))
}

/**
 * Notiserna: en strömbrytare per slag. Behörigheten att visa notiser frågas första gången man slår
 * på en; säger man nej förblir den avslagen.
 */
@Composable
private fun EventAlertsCard(on: Set<EventAlert>, onChange: (EventAlert, Boolean) -> Unit) {
    var pending by remember { mutableStateOf<EventAlert?>(null) }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted -> pending?.let { if (granted) onChange(it, true) }; pending = null }
    val context = LocalContext.current
    fun toggle(alert: EventAlert) {
        when {
            alert in on -> onChange(alert, false)
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED -> onChange(alert, true)
            else -> { pending = alert; permission.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
    com.stellidex.app.ui.ListGroupHeader(stringResource(R.string.events_alerts_title))
    val rows = listOf(
        Triple(EventAlert.AURORA, R.drawable.ic_aurora, R.string.events_alert_aurora),
        Triple(EventAlert.ISS, R.drawable.ic_satellite, R.string.events_alert_iss),
        Triple(EventAlert.METEORS, R.drawable.ic_meteor, R.string.events_alert_meteors),
    )
    com.stellidex.app.ui.ListGroup(count = rows.size) { shapes ->
        rows.forEachIndexed { i, (alert, icon, label) ->
            com.stellidex.app.ui.SwitchRow(icon, stringResource(label), alert in on, shapes(i)) { toggle(alert) }
        }
    }
    Text(
        stringResource(R.string.events_alerts_explain),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
    )
}

private const val HOUR = 3_600_000L
private const val FIRST_SHOWERS = 5
private const val BRIGHT_PASS_DEG = 40.0
