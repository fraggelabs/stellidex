package com.stellidex.app.photo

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyShapes
import com.stellidex.app.ui.jelly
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
        Column(
            Modifier
                .fillMaxWidth()
                .jelly(RoundedCornerShape(SkyShapes.Panel), elevation = 16.dp)
                .padding(12.dp),
        ) {
            Text(stringResource(R.string.photo_moon_calendar), fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurfaceVariant, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
            month.nights.chunked(6).forEachIndexed { row, nights ->
                Row(Modifier.fillMaxWidth()) {
                    nights.forEachIndexed { col, night ->
                        DayCell(night, cap(night.date.format(weekday)).trimEnd('.'), tonight = row == 0 && col == 0, Modifier.weight(1f))
                    }
                    repeat(6 - nights.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            // Prickarnas betydelse, med prickarna själva.
            Column(Modifier.padding(start = 6.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Mark(SkyColors.Aurora, stringResource(R.string.photo_moon_landscape_title))
                Mark(SkyColors.Wanderer, stringResource(R.string.photo_moon_detail_title))
            }
        }
        Spacer(Modifier.height(8.dp))

        val landscape = month.nights.filter { it.landscapeMillis != null }.take(3)
        Section(
            stringResource(R.string.photo_moon_landscape_title),
            dot = SkyColors.Aurora,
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
            dot = SkyColors.Wanderer,
            stringResource(R.string.photo_moon_detail_why),
            detail.map { n -> stringResource(R.string.photo_moon_detail_row, cap(n.date.format(dayName)), (n.illumination * 100).roundToInt()) }
                .ifEmpty { listOf(stringResource(R.string.photo_moon_none)) },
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
    Column(
        modifier
            .padding(2.dp)
            .then(if (tonight) Modifier.border(1.5.dp, SkyColors.Aurora.copy(alpha = 0.7f), RoundedCornerShape(14.dp)) else Modifier)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(weekday, fontFamily = Nunito, fontSize = 11.sp, fontWeight = FontWeight(700), color = SkyColors.Muted, maxLines = 1)
        Text(night.date.dayOfMonth.toString(), fontFamily = Nunito, fontSize = 14.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
        Box(Modifier.padding(top = 4.dp)) { MoonPhase(night.phaseDeg, night.illumination, diameter = 26.dp) }
        // Prickar för nätter som är bra för något särskilt.
        Row(Modifier.height(10.dp).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (night.landscapeMillis != null) Dot(SkyColors.Aurora)
            if (night.detail) Dot(SkyColors.Wanderer)
        }
    }
}

@Composable
private fun Dot(color: androidx.compose.ui.graphics.Color, diameter: androidx.compose.ui.unit.Dp = 6.dp) {
    Canvas(Modifier.size(diameter)) { drawCircle(color) }
}

/** En prick och vad den betyder. */
@Composable
private fun Mark(color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Dot(color, 8.dp)
        Text(text, fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = SkyColors.OnSurfaceVariant)
    }
}

@Composable
private fun Section(title: String, dot: androidx.compose.ui.graphics.Color? = null, why: String, lines: List<String>) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            dot?.let { Dot(it, 8.dp) }
            Text(title, fontFamily = Nunito, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
        }
        Text(why, fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = SkyColors.Muted, modifier = Modifier.padding(bottom = 4.dp))
        lines.forEach { Text(it, fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, color = SkyColors.OnSurfaceVariant) }
    }
}
