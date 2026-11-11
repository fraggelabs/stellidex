package com.stellidex.app.sky

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stellidex.app.R
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

/**
 * Kortet som visas när man trycker på något: namn, typ, var det står just nu och några fakta.
 */
@Composable
fun ObjectCard(details: ObjectDetails, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 3.dp,
    ) {
        Column(Modifier.padding(start = 24.dp, end = 8.dp, top = 12.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(top = 8.dp)) {
                    Text(details.title, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = listOfNotNull(kindLabel(details.kind), details.secondary).joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.close))
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = whereNow(details),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 16.dp),
            )

            val facts = facts(details)
            if (facts.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                // Två fakta per rad.
                Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(end = 16.dp)) {
                    facts.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth()) {
                            pair.forEach { (label, value) -> Fact(label, value, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun kindLabel(kind: ObjectKind): String = stringResource(
    when (kind) {
        ObjectKind.STAR -> R.string.kind_star
        ObjectKind.PLANET -> R.string.kind_planet
        ObjectKind.SUN -> R.string.kind_sun
        ObjectKind.MOON -> R.string.kind_moon
        ObjectKind.GALAXY -> R.string.kind_galaxy
        ObjectKind.CONSTELLATION -> R.string.kind_constellation
    },
)

/** "34° över horisonten i sydväst" eller "Under horisonten just nu". */
@Composable
private fun whereNow(details: ObjectDetails): String {
    val compass = stringArrayResource(R.array.compass_directions)
    val direction = compass[((details.azimuthDeg / 45.0).roundToInt() % 8 + 8) % 8]
    val altitude = details.altitudeDeg.roundToInt()
    return if (details.altitudeDeg >= 0) {
        stringResource(R.string.where_above_horizon, altitude, direction)
    } else {
        stringResource(R.string.where_below_horizon, direction)
    }
}

@Composable
private fun facts(details: ObjectDetails): List<Pair<String, String>> {
    val result = ArrayList<Pair<String, String>>(4)
    val number = NumberFormat.getInstance()

    details.magnitude?.let {
        number.minimumFractionDigits = 1
        number.maximumFractionDigits = 1
        result += stringResource(R.string.fact_brightness) to stringResource(R.string.value_magnitude, number.format(it))
    }
    details.distance?.let { result += stringResource(R.string.fact_distance) to distanceText(it) }
    details.illuminatedFraction?.let {
        result += stringResource(R.string.fact_illuminated) to stringResource(R.string.value_percent, (it * 100).roundToInt())
    }

    if (details.kind != ObjectKind.CONSTELLATION) {
        val riseSet = details.riseSet
        val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        fun clock(millis: Long) = time.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
        when {
            !details.riseSetKnown -> Unit // räknas ut; raden dyker upp om ett ögonblick
            riseSet?.riseEpochMillis == null && riseSet?.setEpochMillis == null -> {
                val text = if (details.altitudeDeg > 0) R.string.value_never_sets else R.string.value_never_rises
                result += stringResource(R.string.fact_rise_set) to stringResource(text)
            }
            else -> {
                result += stringResource(R.string.fact_rises) to (riseSet.riseEpochMillis?.let(::clock) ?: "–")
                result += stringResource(R.string.fact_sets) to (riseSet.setEpochMillis?.let(::clock) ?: "–")
            }
        }
    }
    return result
}

@Composable
private fun distanceText(distance: Distance): String {
    val number = NumberFormat.getInstance()
    return when (distance) {
        is Distance.Kilometers -> {
            number.maximumFractionDigits = 0
            // Avrunda till närmaste tusental: månens avstånd ändras hela tiden.
            stringResource(R.string.value_km, number.format((distance.value / 1000).roundToInt() * 1000))
        }
        is Distance.MillionKilometers -> {
            number.maximumFractionDigits = if (distance.value < 100) 1 else 0
            stringResource(R.string.value_million_km, number.format(distance.value))
        }
        is Distance.LightYears -> {
            number.maximumFractionDigits = if (distance.value < 100) 1 else 0
            stringResource(R.string.value_light_years, number.format(distance.value))
        }
        is Distance.MillionLightYears -> {
            number.maximumFractionDigits = 1
            stringResource(R.string.value_million_light_years, number.format(distance.value))
        }
    }
}
