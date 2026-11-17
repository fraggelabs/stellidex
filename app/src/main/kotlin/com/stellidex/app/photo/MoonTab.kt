package com.stellidex.app.photo

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.stellidex.app.ui.Spacing
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stellidex.app.R
import com.stellidex.astro.MoonMonth
import com.stellidex.astro.MoonNight
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Månen: de kommande 30 nätterna som månskivor (det djärva), och sedan när det är bäst att
 * fotografera månen – i landskapet, för detaljer – och nästa fullmåne och nymåne.
 */
@Composable
fun MoonTab(month: MoonMonth?, time: (Long) -> String) {
    val locale = LocalConfiguration.current.locales[0]
    val weekday = DateTimeFormatter.ofPattern("EEE", locale)
    val dayName = DateTimeFormatter.ofPattern("EEE d MMMM", locale)
    val longDay = DateTimeFormatter.ofPattern("EEEE d MMMM", locale)
    fun cap(s: String) = s.replaceFirstChar { it.titlecase(locale) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        if (month == null) return@Column

        // Kalendern: sex nätter per rad, med veckodag, datum och fasen.
        androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text(stringResource(R.string.photo_moon_calendar), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = Spacing.s, bottom = 8.dp))
                month.nights.chunked(6).forEachIndexed { row, nights ->
                    Row(Modifier.fillMaxWidth()) {
                        nights.forEachIndexed { col, night ->
                            DayCell(night, cap(night.date.format(weekday)).trimEnd('.'), tonight = row == 0 && col == 0, Modifier.weight(1f))
                        }
                        repeat(6 - nights.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                // Prickarnas betydelse, med prickarna själva.
                Column(Modifier.padding(start = Spacing.s, top = Spacing.m), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Mark(MaterialTheme.colorScheme.primary, stringResource(R.string.photo_moon_landscape_title))
                    Mark(detailDot(), stringResource(R.string.photo_moon_detail_title), hollow = true)
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        val landscape = month.nights.filter { it.landscapeMillis != null }.take(3)
        Section(
            stringResource(R.string.photo_moon_landscape_title),
            dot = MaterialTheme.colorScheme.primary,
            stringResource(R.string.photo_moon_landscape_why),
            landscape.map { n ->
                stringResource(
                    if (n.landscapeRising) R.string.photo_moon_landscape_rise else R.string.photo_moon_landscape_set,
                    cap(n.date.format(dayName)),
                    time(n.landscapeMillis!!),
                    (n.illumination * 100).roundToInt(),
                )
            }.ifEmpty { listOf(stringResource(R.string.photo_moon_none)) },
        )
        val detail = month.nights.filter { it.detail }.take(3)
        Section(
            stringResource(R.string.photo_moon_detail_title),
            dot = detailDot(),
            stringResource(R.string.photo_moon_detail_why),
            detail.map { n -> stringResource(R.string.photo_moon_detail_row, cap(n.date.format(dayName)), (n.illumination * 100).roundToInt()) }
                .ifEmpty { listOf(stringResource(R.string.photo_moon_none)) },
            hollow = true,
        )
        val zone = ZoneId.systemDefault()
        month.nextFullMoonMillis?.let {
            Section(stringResource(R.string.photo_moon_full_title), why = stringResource(R.string.photo_moon_full_tip), lines = listOf(cap(Instant.ofEpochMilli(it).atZone(zone).format(longDay))))
        }
        month.nextNewMoonMillis?.let {
            Section(stringResource(R.string.photo_moon_new_title), why = stringResource(R.string.photo_moon_new_tip), lines = listOf(cap(Instant.ofEpochMilli(it).atZone(zone).format(longDay))))
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun DayCell(night: MoonNight, weekday: String, tonight: Boolean, modifier: Modifier) {
    // För TalkBack: dagen som en mening, med det prickarna betyder.
    val description = listOfNotNull(
        stringResource(R.string.photo_moon_cell_desc, weekday, night.date.dayOfMonth, (night.illumination * 100).roundToInt()),
        if (night.landscapeMillis != null) stringResource(R.string.photo_moon_landscape_title) else null,
        if (night.detail) stringResource(R.string.photo_moon_detail_title) else null,
    ).joinToString(", ")
    Column(
        modifier
            .clearAndSetSemantics { contentDescription = description }
            .padding(Spacing.xs)
            .then(if (tonight) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), MaterialTheme.shapes.large) else Modifier)
            .padding(vertical = Spacing.s),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(weekday, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(night.date.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Box(Modifier.padding(top = 4.dp)) { MoonPhase(night.phaseDeg, night.illumination, diameter = 26.dp) }
        // Prickar för nätter som är bra för något särskilt.
        Row(Modifier.height(10.dp).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (night.landscapeMillis != null) Dot(MaterialTheme.colorScheme.primary)
            if (night.detail) Dot(detailDot(), hollow = true)
        }
    }
}

/**
 * Detaljnätternas prick: en ring i textens färg, så att den skiljer sig från landskapsnätternas fyllda
 * guldprick både i färg och i form (också i nattläget, där allt är rött).
 */
@Composable
private fun detailDot() = MaterialTheme.colorScheme.onSurface

@Composable
private fun Dot(color: androidx.compose.ui.graphics.Color, diameter: androidx.compose.ui.unit.Dp = 6.dp, hollow: Boolean = false) {
    Canvas(Modifier.size(diameter)) {
        if (hollow) {
            val stroke = 1.5.dp.toPx()
            drawCircle(color, radius = (size.minDimension - stroke) / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        } else drawCircle(color)
    }
}

/** En prick och vad den betyder. */
@Composable
private fun Mark(color: androidx.compose.ui.graphics.Color, text: String, hollow: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Dot(color, 8.dp, hollow)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Section(title: String, dot: androidx.compose.ui.graphics.Color? = null, why: String, lines: List<String>, hollow: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(top = Spacing.l)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            dot?.let { Dot(it, 8.dp, hollow) }
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
