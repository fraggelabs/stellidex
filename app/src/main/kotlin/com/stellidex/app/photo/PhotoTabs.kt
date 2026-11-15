package com.stellidex.app.photo

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyMotion
import com.stellidex.app.ui.jelly
import com.stellidex.app.ui.jellyPress

/** Fotolägets flikar. */
enum class PhotoTab { TONIGHT, TARGETS, MOON, CAMERA }

/**
 * Flikreglaget: ett nedsänkt gelé-spår med en mint-kula under den valda fliken. Kulan glider över
 * med en liten svikt när man byter.
 */
@Composable
fun PhotoTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val position by animateFloatAsState(selected.toFloat(), SkyMotion.bouncy(), label = "flik")
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .jelly(RoundedCornerShape(24.dp), elevation = 0.dp, recessed = true),
    ) {
        val inset = 4.dp
        val segment = (maxWidth - inset * 2) / labels.size
        Box(
            Modifier
                .offset(x = inset + segment * position, y = inset)
                .width(segment)
                .height(40.dp)
                .jelly(RoundedCornerShape(20.dp), top = AURORA_TOP, bottom = SkyColors.Aurora, elevation = 4.dp, sheen = false),
        )
        Row(Modifier.fillMaxHeight().padding(horizontal = inset)) {
            labels.forEachIndexed { i, label ->
                val interaction = remember { MutableInteractionSource() }
                val color by animateColorAsState(if (i == selected) SkyColors.OnAurora else SkyColors.OnSurfaceVariant, label = "fliktext")
                Box(
                    Modifier
                        .width(segment)
                        .fillMaxHeight()
                        .jellyPress(interaction, strength = 0.6f)
                        .clickable(interactionSource = interaction, indication = null, role = Role.Tab) { onSelect(i) }
                        .semantics { this.selected = i == selected },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = color, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/**
 * En rad valbara piller (kamera, brännvidd, bländare, filter). Raden rullar i sidled om den inte får
 * plats; det valda pillret är mint.
 */
@Composable
fun <T> ChoiceRow(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            val interaction = remember { MutableInteractionSource() }
            val text by animateColorAsState(if (on) SkyColors.OnAurora else SkyColors.OnSurface, label = "val")
            Box(
                Modifier
                    .height(40.dp)
                    .jellyPress(interaction, strength = 0.8f)
                    .jelly(
                        RoundedCornerShape(20.dp),
                        top = if (on) AURORA_TOP else SkyColors.JellyTop,
                        bottom = if (on) SkyColors.Aurora else SkyColors.JellyBottom,
                        elevation = 4.dp,
                        sheen = false,
                    )
                    .clickable(interactionSource = interaction, indication = null, role = Role.RadioButton) { onSelect(option) }
                    .semantics { this.selected = on }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(option), fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = text, maxLines = 1)
            }
        }
    }
}

/** Mintens ljusare topp, så att en mint-yta får samma gelé-toning som de violetta. */
internal val AURORA_TOP = androidx.compose.ui.graphics.Color(0xFFB4F0DC)
