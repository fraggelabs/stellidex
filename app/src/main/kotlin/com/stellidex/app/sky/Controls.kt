package com.stellidex.app.sky

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedAssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import com.stellidex.app.ui.Spacing
import androidx.compose.ui.unit.dp
import com.stellidex.app.R
import kotlin.math.roundToInt

/*
 * Knapparna ovanpå himlen: Materials egna komponenter (tonade ikonknappar, chips, strömbrytare).
 */

/**
 * Rund ikonknapp som ligger direkt på himlen: tonad, och fylld när det den styr är på. En mindre knapp
 * (under 48 dp) får ändå en tryckyta på 48 × 48 dp runt sig.
 */
@Composable
fun SkyIconButton(
    icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    size: Dp = 56.dp,
) {
    if (active) {
        FilledIconButton(onClick = onClick, modifier = modifier.minimumInteractiveComponentSize().size(size)) {
            Icon(painterResource(icon), contentDescription = description, modifier = Modifier.size(24.dp))
        }
    } else {
        FilledTonalIconButton(onClick = onClick, modifier = modifier.minimumInteractiveComponentSize().size(size)) {
            Icon(painterResource(icon), contentDescription = description, modifier = Modifier.size(24.dp))
        }
    }
}

/**
 * Kompassen uppe till vänster, som också är följ-knappen (som i Google Maps). Fylld när appen följer
 * telefonen; tonad med en "följ"-ikon när man dragit runt himlen själv.
 */
@Composable
fun CompassButton(heading: () -> Float, words: List<String>, following: Boolean, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // Riktningen läses här inne, så att bara kompassknappen ritas om när man vrider.
    val headingDeg = heading()
    val word = words[((headingDeg / 45f).roundToInt() % 8 + 8) % 8]
    val degrees = "${((headingDeg.roundToInt() % 360) + 360) % 360}°"
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
        colors = if (following) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
        contentPadding = ButtonDefaults.contentPaddingFor(48.dp),
    ) {
        if (following) {
            // Nålen i ikonen pekar snett uppåt höger (45°); vrid så att den alltid pekar mot norr.
            Icon(painterResource(R.drawable.ic_compass), contentDescription = null, modifier = Modifier.size(20.dp).rotate(-headingDeg - 45f))
        } else {
            Icon(painterResource(R.drawable.ic_my_direction), contentDescription = null, modifier = Modifier.size(20.dp))
        }
        // Väderstreck och grader i ett fack med fast bredd och lika breda siffror, så att knappen
        // inte ändrar storlek medan man vrider telefonen. Bredden mäts för den bredaste texten i
        // aktuell textstorlek, så att den räcker även med förstorad text.
        val style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val slot = remember(words, style, density) {
            with(density) { words.maxOf { measurer.measure("$it 888°", style, softWrap = false).size.width }.toDp() }
        }
        Text(
            "$word $degrees",
            style = style,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = Spacing.s).width(slot),
        )
    }
}

/** Litet chip på himlen (kalibrera kompassen, vald tid, vald ort). */
@Composable
fun StatusPill(text: String, icon: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ElevatedAssistChip(
        onClick = onClick,
        label = { Text(text, maxLines = 1) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp)) },
        modifier = modifier,
    )
}
