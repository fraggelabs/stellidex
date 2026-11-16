package com.stellidex.app.sky

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import kotlin.math.roundToInt
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyMotion
import com.stellidex.app.ui.jelly
import com.stellidex.app.ui.jellyPress

/*
 * Knappar och reglage i gelé. Allt trycks ihop när man håller och svänger tillbaka när man släpper.
 */

/**
 * Rund gelé-knapp som ligger direkt på himlen.
 * @param merged knappen är just nu en del av en utfälld panel – då ritar panelen gelén och
 *   knappen bara sin ikon, så att de blir ett enda stycke
 */
@Composable
fun JellyButton(
    icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    merged: Float = 0f,
    size: Dp = 52.dp,
    /** Ikonen lyser mint medan panelen är öppen. Av för knappar där mint betyder ett läge (tiden). */
    highlightWhenOpen: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val tint by animateColorAsState(if (active || (highlightWhenOpen && merged > 0.5f)) SkyColors.Aurora else SkyColors.OnSurfaceVariant, label = "ikon")
    Box(
        modifier
            .size(size)
            .jellyPress(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        // Knappens egen gelé tonas bort medan den är en del av en panel (se PopoutState.mergeAmount).
        Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - merged }.jelly(CircleShape, elevation = 10.dp))
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
    }
}

/**
 * Kompassen uppe till vänster, som också är följ-knappen (som i Google Maps).
 * När appen följer telefonen lyser den i norrskensmint; när man dragit runt himlen själv blir den
 * neutral och visar en "följ"-ikon. Ett tryck börjar följa telefonen igen.
 */
@Composable
fun CompassButton(heading: () -> Float, words: List<String>, following: Boolean, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // Riktningen läses här inne, inte av den som anropar: den ändras hela tiden när man vrider, och
    // då ska bara kompassknappen ritas om – inte hela himmelsvyn runt den.
    val headingDeg = heading()
    val word = words[((headingDeg / 45f).roundToInt() % 8 + 8) % 8]
    val interaction = remember { MutableInteractionSource() }
    val top by animateColorAsState(if (following) androidx.compose.ui.graphics.lerp(SkyColors.JellyTop, SkyColors.Aurora, 0.3f) else SkyColors.JellyTop, label = "topp")
    val bottom by animateColorAsState(if (following) androidx.compose.ui.graphics.lerp(SkyColors.JellyBottom, SkyColors.Aurora, 0.18f) else SkyColors.JellyBottom, label = "botten")
    val iconTint by animateColorAsState(if (following) SkyColors.Aurora else SkyColors.OnSurfaceVariant, label = "ikon")
    Row(
        modifier
            .height(48.dp)
            .jellyPress(interaction)
            .jelly(RoundedCornerShape(24.dp), top = top, bottom = bottom, elevation = 10.dp)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(start = 12.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (following) {
            // Nålen i ikonen pekar snett uppåt höger (45°); vrid så att den alltid pekar mot norr.
            Icon(painterResource(R.drawable.ic_compass), contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp).rotate(-headingDeg - 45f))
        } else {
            Icon(painterResource(R.drawable.ic_my_direction), contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        }
        // Förkortningen (N, NO, SV …) och graderna står tillsammans, centrerade i ett fack som rymmer
        // det längsta ("NV 359°"), med siffror av samma bredd – så att knappen aldrig ändrar storlek
        // medan man vrider telefonen. Graderna är ljusa nog att läsas mot både den gröna och den
        // violetta knappen, men svagare än väderstrecket.
        val degrees = "${((headingDeg.roundToInt() % 360) + 360) % 360}°"
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                withStyle(androidx.compose.ui.text.SpanStyle(fontSize = 16.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)) { append(word) }
                append(" ")
                withStyle(androidx.compose.ui.text.SpanStyle(fontSize = 15.sp, fontWeight = FontWeight(700), color = SkyColors.OnSurface.copy(alpha = 0.78f))) { append(degrees) }
            },
            fontFamily = Nunito,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(76.dp),
        )
    }
}

/** Strömbrytare i gelé: nedsänkt spår, en glansig kula som studsar över och spåret fylls med mint. */
@Composable
fun JellySwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val trackTop by animateColorAsState(if (checked) androidx.compose.ui.graphics.lerp(SkyColors.Aurora, SkyColors.JellyBottom, 0.25f) else androidx.compose.ui.graphics.lerp(SkyColors.Dusk, SkyColors.JellyBottom, 0.4f), label = "spår")
    val trackBottom by animateColorAsState(if (checked) SkyColors.Aurora else SkyColors.JellyBottom, label = "spår2")
    val thumbX by animateDpAsState(if (checked) 22.dp else 2.dp, SkyMotion.wobble(), label = "kula")
    Box(
        modifier
            .size(width = 52.dp, height = 32.dp)
            .jelly(CircleShape, top = trackTop, bottom = trackBottom, recessed = true),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = thumbX)
                .size(28.dp)
                .jelly(CircleShape, top = SkyColors.OnSurface, bottom = SkyColors.OnSurfaceVariant, elevation = 4.dp, sheen = false),
        )
    }
}

/** En rad med ikon, namn och strömbrytare – hela raden går att trycka på. */
@Composable
fun JellyToggleRow(icon: Int, label: String, checked: Boolean, onToggle: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val tint by animateColorAsState(if (checked) SkyColors.Aurora else SkyColors.Muted, label = "ikon")
    Row(
        Modifier
            .jellyPress(interaction, strength = 0.3f)
            .toggleable(value = checked, interactionSource = interaction, indication = null, role = Role.Switch, onValueChange = { onToggle() })
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight(700), color = SkyColors.OnSurface, modifier = Modifier.weight(1f))
        // Raden trycks bara lite; strömbrytaren gungar tydligt.
        JellySwitch(checked, Modifier.jellyPress(interaction, strength = 1.4f))
    }
}

/** Liten statusrad i gelé (kalibrera kompassen, välj plats). */
@Composable
fun StatusPill(text: String, icon: Int, onClick: () -> Unit, modifier: Modifier = Modifier, merged: Float = 0f) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(40.dp)
            .jellyPress(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
    ) {
        // Egen gelé som tonas bort medan pillret är en del av en panel (se PopoutState.mergeAmount).
        Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - merged }.jelly(RoundedCornerShape(20.dp), elevation = 6.dp))
        Row(
            Modifier.fillMaxHeight().padding(start = 12.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = SkyColors.Aurora, modifier = Modifier.size(20.dp))
            Text(text, fontFamily = Nunito, fontSize = 14.sp, fontWeight = FontWeight(700), color = SkyColors.OnSurface, maxLines = 1)
        }
    }
}
