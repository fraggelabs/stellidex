package com.stellidex.app.photo

import androidx.compose.foundation.layout.Column
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import com.stellidex.app.ui.SkyMotion
import com.stellidex.app.ui.jellyPress
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyShapes
import com.stellidex.app.ui.jelly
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
            Text(stringResource(R.string.photo_camera_max), fontFamily = Nunito, fontSize = 17.sp, fontWeight = FontWeight(700), color = SkyColors.OnSurfaceVariant)
            Text(stringResource(R.string.photo_camera_seconds, stars.maxSeconds), fontFamily = Nunito, fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight(800), color = SkyColors.Aurora)
            Text(
                if (body.phone) stringResource(R.string.photo_camera_phone_tip, stars.maxSeconds, stars.iso)
                else stringResource(R.string.photo_camera_settings, stars.iso, fNumberText(fNumber)),
                fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, color = SkyColors.OnSurfaceVariant,
            )
        }
        Spacer(Modifier.height(20.dp))

        // Valen i ett gelékort: kamera, och för en riktig kamera brännvidd och bländare.
        Column(
            Modifier
                .padding(edge)
                .fillMaxWidth()
                .jelly(RoundedCornerShape(SkyShapes.Panel), elevation = 16.dp)
                .padding(vertical = 6.dp),
        ) {
            // Rullgardiner: ett fält per val, som fälls ut på plats (inte i ett eget fönster, så att
            // det röda nattläget gäller även listan). Bara en är öppen åt gången.
            var open by rememberSaveable { mutableStateOf<Int?>(null) }
            fun toggle(i: Int) { open = if (open == i) null else i }
            JellyDropdown(stringResource(R.string.photo_camera_body), bodyNames.getValue(body), Exposure.presets, body, { bodyNames.getValue(it) }, open == 0, { toggle(0) }) { b ->
                onChange { it.copy(bodyId = b.id) }; open = null
            }
            if (!body.phone) {
                DropdownDivider()
                val focalNow = choice.focalMm.roundToInt()
                JellyDropdown(stringResource(R.string.photo_camera_focal), "$focalNow mm", Exposure.focalLengths, focalNow, { "$it mm" }, open == 1, { toggle(1) }) { f ->
                    onChange { it.copy(focalMm = f.toDouble()) }; open = null
                }
                DropdownDivider()
                JellyDropdown(stringResource(R.string.photo_camera_aperture), "f/${fNumberText(choice.fNumber)}", Exposure.fNumbers, choice.fNumber, { "f/${fNumberText(it)}" }, open == 2, { toggle(2) }) { n ->
                    onChange { it.copy(fNumber = n) }; open = null
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Column(Modifier.padding(edge)) {
            if (!body.phone) Body(stringResource(R.string.photo_camera_tip))
            Text(stringResource(R.string.photo_camera_rule), fontFamily = Nunito, fontSize = 13.sp, lineHeight = 18.sp, color = SkyColors.Muted, modifier = Modifier.padding(top = 8.dp))
        }

        // Månen är något helt annat än stjärnorna: solbelyst och ljus. Ett eget kort, i månens guld.
        moonIllumination.let { lit ->
            val moon = Exposure.moon(lit)
            Spacer(Modifier.height(24.dp))
            Column(
                Modifier
                    .padding(edge)
                    .fillMaxWidth()
                    .jelly(RoundedCornerShape(SkyShapes.Panel), elevation = 16.dp)
                    .padding(20.dp),
            ) {
                Text(stringResource(R.string.photo_camera_moon_title), fontFamily = Nunito, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
                if (!body.phone) {
                    Text(stringResource(R.string.photo_camera_moon, shutterText(moon.shutterSeconds)), fontFamily = Nunito, fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight(800), color = SkyColors.Wanderer)
                    Body(stringResource(R.string.photo_camera_moon_why))
                } else {
                    Body(stringResource(R.string.photo_camera_moon_phone))
                }
                Text(stringResource(R.string.photo_camera_moon_lit, (lit * 100).roundToInt()), fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = SkyColors.Muted, modifier = Modifier.padding(top = 6.dp))
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}


@Composable
private fun Body(text: String) {
    Text(text, fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, color = SkyColors.OnSurfaceVariant)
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
 * Ett val som rullgardin: namnet till vänster, det valda till höger med en pil. Ett tryck fäller ut
 * alternativen under, där det valda är mint; ett val fäller ihop listan igen.
 */
@Composable
internal fun <T> JellyDropdown(
    label: String,
    value: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSelect: (T) -> Unit,
) {
    val turn by animateFloatAsState(if (expanded) 180f else 0f, SkyMotion.settle(), label = "pil")
    val interaction = remember { MutableInteractionSource() }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .jellyPress(interaction, strength = 0.25f)
                .clickable(interactionSource = interaction, indication = null, role = Role.DropdownList, onClick = onToggle)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight(700), color = SkyColors.OnSurfaceVariant, modifier = Modifier.weight(1f))
            Text(value, fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface, maxLines = 1)
            Icon(
                painterResource(R.drawable.ic_next),
                contentDescription = null,
                tint = SkyColors.Aurora,
                modifier = Modifier.padding(start = 8.dp).size(20.dp).rotate(90f + turn),
            )
        }
        AnimatedVisibility(expanded, enter = expandVertically(SkyMotion.settle()) + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(
                Modifier
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                    .fillMaxWidth()
                    .jelly(RoundedCornerShape(20.dp), elevation = 0.dp, recessed = true)
                    .padding(vertical = 6.dp),
            ) {
                options.forEach { option ->
                    val on = option == selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.RadioButton) { onSelect(option) }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            optionLabel(option),
                            fontFamily = Nunito, fontSize = 16.sp,
                            fontWeight = FontWeight(if (on) 800 else 600),
                            color = if (on) SkyColors.Aurora else SkyColors.OnSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (on) Canvas(Modifier.size(8.dp)) { drawCircle(SkyColors.Aurora) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DropdownDivider() {
    Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(1.dp).background(SkyColors.OnSurface.copy(alpha = 0.08f)))
}
