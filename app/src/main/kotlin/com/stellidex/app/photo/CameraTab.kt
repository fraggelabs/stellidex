package com.stellidex.app.photo

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stellidex.app.R
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.Spacing
import com.stellidex.app.ui.StellidexDropdownMenu
import androidx.compose.foundation.layout.Arrangement
import com.stellidex.astro.CameraBody
import com.stellidex.astro.Exposure
import com.stellidex.data.CameraChoice
import kotlin.math.roundToInt

/**
 * Kamera: välj kamera, brännvidd och bländare, och få svaret stort – hur länge man kan exponera innan
 * stjärnorna blir streck – och en startpunkt för månen i natt.
 */
@Composable
fun CameraTab(choice: CameraChoice, onChange: ((CameraChoice) -> CameraChoice) -> Unit, moonIllumination: Double) {
    val body = Exposure.preset(choice.bodyId)
    val focal = if (body.phone) Exposure.PHONE_FOCAL_MM else choice.focalMm
    val fNumber = if (body.phone) Exposure.PHONE_F_NUMBER else choice.fNumber
    val stars = Exposure.stars(body, focal, fNumber)
    val edge = PaddingValues(horizontal = 20.dp)
    val bodyNames = Exposure.presets.associateWith { bodyName(it) }

    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(24.dp))
        // Svaret först, som i I natt-fliken.
        Column(Modifier.padding(edge)) {
            Text(stringResource(R.string.photo_camera_max), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.photo_camera_seconds, stars.maxSeconds), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                if (body.phone) stringResource(R.string.photo_camera_phone_tip, stars.maxSeconds, stars.iso)
                else stringResource(R.string.photo_camera_settings, stars.iso, fNumberText(fNumber)),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(20.dp))

        // Valen: kamera, och för en riktig kamera brännvidd och bländare. Materials rullgardiner.
        Column(Modifier.padding(edge).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            OptionDropdown(stringResource(R.string.photo_camera_body), bodyNames.getValue(body), Exposure.presets, body, { bodyNames.getValue(it) }) { b ->
                onChange { it.copy(bodyId = b.id) }
            }
            if (!body.phone) {
                val focalNow = choice.focalMm.roundToInt()
                OptionDropdown(stringResource(R.string.photo_camera_focal), "$focalNow mm", Exposure.focalLengths, focalNow, { "$it mm" }) { f ->
                    onChange { it.copy(focalMm = f.toDouble()) }
                }
                OptionDropdown(stringResource(R.string.photo_camera_aperture), "f/${fNumberText(choice.fNumber)}", Exposure.fNumbers, choice.fNumber, { "f/${fNumberText(it)}" }) { n ->
                    onChange { it.copy(fNumber = n) }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Column(Modifier.padding(edge)) {
            if (!body.phone) Body(stringResource(R.string.photo_camera_tip))
            Text(stringResource(R.string.photo_camera_rule), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }

        // Månen är något helt annat än stjärnorna: solbelyst och ljus. Ett eget kort, i månens guld.
        moonIllumination.let { lit ->
            val moon = Exposure.moon(lit)
            Spacer(Modifier.height(24.dp))
            androidx.compose.material3.Card(modifier = Modifier.padding(edge).fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(stringResource(R.string.photo_camera_moon_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    if (!body.phone) {
                        Text(stringResource(R.string.photo_camera_moon, shutterText(moon.shutterSeconds)), style = MaterialTheme.typography.headlineMedium, color = SkyColors.Wanderer)
                        Body(stringResource(R.string.photo_camera_moon_why))
                    } else {
                        Body(stringResource(R.string.photo_camera_moon_phone))
                    }
                    Text(stringResource(R.string.photo_camera_moon_lit, (lit * 100).roundToInt()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.s))
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}


@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun bodyName(body: CameraBody): String = stringResource(
    when (body.id) {
        "ff45" -> R.string.photo_body_ff45
        "ff61" -> R.string.photo_body_ff61
        "apsc24" -> R.string.photo_body_apsc24
        "apsc40" -> R.string.photo_body_apsc40
        "m43" -> R.string.photo_body_m43
        "phone" -> R.string.photo_body_phone
        else -> R.string.photo_body_ff24
    },
)

/** "2.8", "2", "1.4" – som på objektivet. */
internal fun fNumberText(n: Double): String = if (n % 1.0 == 0.0) n.toInt().toString() else n.toString()

/** "1/250 s" eller "1 s". */
internal fun shutterText(seconds: Double): String =
    if (seconds >= 1.0) "${seconds.roundToInt()} s" else "1/${(1.0 / seconds).roundToInt()} s"

/**
 * Ett val som Materials rullgardin: ett skrivskyddat fält med namnet och det valda, och en meny med
 * alternativen där det valda är markerat. Ett val stänger menyn.
 */
@Composable
internal fun <T> OptionDropdown(
    label: String,
    value: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    androidx.compose.material3.ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        androidx.compose.material3.TextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { androidx.compose.material3.ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            colors = androidx.compose.material3.ExposedDropdownMenuDefaults.textFieldColors(),
            modifier = Modifier
                .menuAnchor(androidx.compose.material3.ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        StellidexDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { i, option ->
                androidx.compose.material3.SelectableDropdownMenuItem(
                    selected = option == selected,
                    onClick = { onSelect(option); expanded = false },
                    text = { Text(optionLabel(option)) },
                    shapes = androidx.compose.material3.MenuDefaults.itemShape(i, options.size),
                    selectedLeadingIcon = { Icon(painterResource(R.drawable.ic_check), contentDescription = null) },
                )
            }
        }
    }
}
