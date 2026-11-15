package com.stellidex.app.photo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyShapes
import com.stellidex.app.ui.jelly
import com.stellidex.app.ui.jellyPress
import com.stellidex.astro.CameraBody
import com.stellidex.astro.DeepSkyType
import com.stellidex.astro.Exposure
import com.stellidex.astro.Target
import kotlin.math.roundToInt

/**
 * Mål: Messier-objekt som står bra till under natten, högt och ljusstarkt först. Varje rad visar en
 * liten kurva över hur högt objektet står genom natten; ett tryck fäller ut tips för just det objektet.
 */
@Composable
fun TargetsTab(night: PhotoNight, camera: CameraBody, names: Map<String, String>, time: (Long) -> String, onShowOnSky: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf<DeepSkyType?>(null) }
    var showAll by rememberSaveable(night.plan.date) { mutableStateOf(false) }
    var open by rememberSaveable(night.plan.date) { mutableStateOf<String?>(null) }
    val all = night.targets.targets
    // Objekt med egna namn (Andromedagalaxen, Plejaderna) först: de är de klassiska målen och lättast
    // att hitta. Inom varje grupp gäller planerarens ordning, högt och ljusstarkt först.
    val shown = all.filter { filter == null || it.obj.type == filter }.sortedByDescending { names.containsKey(it.obj.nameId) }
    val constellations = remember(names) {
        names.filterKeys { it.startsWith("con:") }.mapKeys { it.key.removePrefix("con:").lowercase() }
    }
    val directions = stringArrayResource(R.array.compass_directions)
    val filters = listOf<DeepSkyType?>(null, DeepSkyType.GALAXY, DeepSkyType.NEBULA, DeepSkyType.CLUSTER)
    val filterNames = listOf(
        stringResource(R.string.photo_filter_all),
        stringResource(R.string.photo_filter_galaxies),
        stringResource(R.string.photo_filter_nebulae),
        stringResource(R.string.photo_filter_clusters),
    )

    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(20.dp))
        // Vilka slags mål som visas: en rullgardin (ingen rad som rullar i sidled), med antal i natt.
        var filterOpen by rememberSaveable { mutableStateOf(false) }
        fun filterName(type: DeepSkyType?): String {
            val count = all.count { type == null || it.obj.type == type }
            return "${filterNames[filters.indexOf(type)]} ($count)"
        }
        Box(
            Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .jelly(RoundedCornerShape(SkyShapes.Panel), elevation = 12.dp)
                .padding(vertical = 4.dp),
        ) {
            JellyDropdown(
                stringResource(R.string.photo_filter_label),
                filterName(filter),
                filters,
                filter,
                { filterName(it) },
                filterOpen,
                { filterOpen = !filterOpen },
            ) { filter = it; showAll = false; filterOpen = false }
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            // Nattens förutsättningar, bara när de ändrar vad som är värt att ta.
            when {
                !night.targets.dark -> Note(stringResource(R.string.photo_targets_light_night))
                night.plan.moonIllumination > 0.5 && night.plan.samples.any { it.moonUp && it.sunAltitudeDeg < -18 } -> Note(stringResource(R.string.photo_targets_moon))
            }
            Spacer(Modifier.height(8.dp))
            if (shown.isEmpty()) {
                Note(stringResource(R.string.photo_target_none))
            }
            val visible = if (showAll) shown else shown.take(FIRST)
            visible.forEach { target ->
                TargetRow(
                    target = target,
                    name = names[target.obj.nameId],
                    constellation = constellations[target.obj.constellation.lowercase()] ?: target.obj.constellation,
                    direction = directions[((target.peakAzimuthDeg / 45.0).roundToInt() % 8 + 8) % 8],
                    camera = camera,
                    time = time,
                    expanded = open == target.obj.id,
                    onClick = { open = if (open == target.obj.id) null else target.obj.id },
                    onShowOnSky = { onShowOnSky(target.obj.id) },
                )
            }
            if (!showAll && shown.size > FIRST) {
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .padding(top = 12.dp)
                        .height(44.dp)
                        .jellyPress(interaction)
                        .jelly(RoundedCornerShape(22.dp), elevation = 6.dp, sheen = false)
                        .clickable(interactionSource = interaction, indication = null, role = Role.Button) { showAll = true }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.photo_target_show_all, shown.size), fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

private const val FIRST = 15

@Composable
private fun Note(text: String) {
    Text(text, fontFamily = Nunito, fontSize = 15.sp, lineHeight = 22.sp, color = SkyColors.OnSurfaceVariant, modifier = Modifier.padding(top = 14.dp))
}

@Composable
private fun TargetRow(
    target: Target,
    name: String?,
    constellation: String,
    direction: String,
    camera: CameraBody,
    time: (Long) -> String,
    expanded: Boolean,
    onClick: () -> Unit,
    onShowOnSky: () -> Unit,
) {
    val obj = target.obj
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .jellyPress(interaction, strength = 0.25f)
            .jelly(RoundedCornerShape(SkyShapes.Panel - 6.dp), elevation = 8.dp, sheen = false)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                painterResource(when (obj.type) { DeepSkyType.GALAXY -> R.drawable.ic_galaxy; DeepSkyType.NEBULA -> R.drawable.ic_nebula; DeepSkyType.CLUSTER -> R.drawable.ic_cluster }),
                contentDescription = null,
                tint = SkyColors.Aurora,
                modifier = Modifier.size(24.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(name ?: obj.id, fontFamily = Nunito, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface, maxLines = 1)
                val typeName = stringResource(
                    when (obj.type) { DeepSkyType.GALAXY -> R.string.photo_target_type_galaxy; DeepSkyType.NEBULA -> R.string.photo_target_type_nebula; DeepSkyType.CLUSTER -> R.string.photo_target_type_cluster },
                )
                Text(
                    (if (name != null) "${obj.id}, " else "") + stringResource(R.string.photo_target_in, typeName, constellation),
                    fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = SkyColors.Muted, maxLines = 1,
                )
                Text(
                    stringResource(R.string.photo_target_peak, time(target.peakMillis), target.peakAltitudeDeg.roundToInt(), direction),
                    fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = SkyColors.OnSurfaceVariant,
                )
                if (target.moonInTheWay) {
                    Text(stringResource(R.string.photo_target_moon), fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight(700), color = SkyColors.Wanderer)
                }
            }
            AltitudeCurve(target.altitudes, Modifier.width(64.dp).height(36.dp))
        }
        AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(start = 36.dp, top = 8.dp)) {
                Detail(
                    stringResource(
                        when {
                            obj.magnitude <= 4.5 -> R.string.photo_target_eye
                            obj.magnitude <= 7.5 -> R.string.photo_target_binoculars
                            else -> R.string.photo_target_telescope
                        },
                    ),
                )
                if (!obj.distanceLightYears.isNaN()) Detail(stringResource(R.string.photo_target_distance, distanceText(obj.distanceLightYears)))
                if (obj.sizeArcmin > 0) Detail(stringResource(R.string.photo_target_size, obj.sizeArcmin.roundToInt()))
                val fill = Exposure.focalToFill(camera, obj.sizeArcmin)
                if (fill != null) {
                    if (camera.phone) Detail(stringResource(R.string.photo_target_fill_phone))
                    else Detail(stringResource(R.string.photo_target_fill, (fill / 5.0).roundToInt() * 5))
                }
                Detail(stringResource(if (obj.magnitude <= 5.0 && obj.type == DeepSkyType.CLUSTER) R.string.photo_target_tip_bright else R.string.photo_target_tip_faint))
                // Till himlen: fotoläget stängs och himlen pekar ut objektet.
                val showInteraction = remember { MutableInteractionSource() }
                Row(
                    Modifier
                        .padding(top = 12.dp)
                        .height(44.dp)
                        .jellyPress(showInteraction)
                        .jelly(RoundedCornerShape(22.dp), top = AURORA_TOP, bottom = SkyColors.Aurora, elevation = 6.dp, sheen = false)
                        .clickable(interactionSource = showInteraction, indication = null, role = Role.Button, onClick = onShowOnSky)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_my_direction), contentDescription = null, tint = SkyColors.OnAurora, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.photo_target_show), fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = SkyColors.OnAurora)
                }
            }
        }
    }
}

/** "23 miljoner ljusår" eller "1 300 ljusår", två värdesiffror. */
@Composable
private fun distanceText(lightYears: Double): String {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val step = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(lightYears)) - 1)
    val rounded = kotlin.math.round(lightYears / step) * step
    val format = java.text.NumberFormat.getInstance(locale).apply { maximumFractionDigits = 1 }
    return if (rounded >= 1_000_000) stringResource(R.string.photo_distance_mly, format.format(rounded / 1_000_000))
    else stringResource(R.string.photo_distance_ly, format.format(rounded))
}

@Composable
private fun Detail(text: String) {
    Text(text, fontFamily = Nunito, fontSize = 15.sp, lineHeight = 22.sp, color = SkyColors.OnSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
}

/**
 * Hur högt objektet står genom nattens mörka del: en mjuk kulle i mint. Linjen i mitten är 45°, så att
 * man ser om det står högt hela natten eller bara en stund.
 */
@Composable
private fun AltitudeCurve(altitudes: FloatArray, modifier: Modifier) {
    Canvas(modifier) {
        if (altitudes.size < 2) return@Canvas
        fun y(alt: Float) = size.height * (1f - (alt.coerceIn(0f, 90f) / 90f))
        val step = size.width / (altitudes.size - 1)
        val line = Path().apply {
            altitudes.forEachIndexed { i, a -> if (i == 0) moveTo(0f, y(a)) else lineTo(i * step, y(a)) }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawLine(SkyColors.Muted.copy(alpha = 0.35f), Offset(0f, y(45f)), Offset(size.width, y(45f)), strokeWidth = 1.dp.toPx())
        drawPath(fill, SkyColors.Aurora.copy(alpha = 0.22f))
        drawPath(line, SkyColors.Aurora, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}
