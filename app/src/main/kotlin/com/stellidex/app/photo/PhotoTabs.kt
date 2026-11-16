package com.stellidex.app.photo

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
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
enum class PhotoTab { TONIGHT, TARGETS, MOON, CAMERA, EVENTS }

/**
 * Flikreglaget: ett nedsänkt gelé-spår med en mint-kula under den valda fliken. Varje flik är lika bred
 * som sin text plus samma luft, så att mellanrummen blir lika stora överallt; en svag skiljelinje
 * avgränsar flikarna (men inte bredvid kulan). Får texterna inte plats krymper de alla lika mycket.
 * Kulan glider över och byter bredd med en liten svikt när man byter.
 */
@Composable
fun PhotoTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val position by animateFloatAsState(selected.toFloat(), SkyMotion.bouncy(), label = "flik")
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .jelly(RoundedCornerShape(24.dp), elevation = 0.dp, recessed = true),
    ) {
        val inset = 4.dp
        val inner = maxWidth - inset * 2
        // Största textstorlek där varje flik får minst MIN_GAP luft (halva på var sida).
        val (fontSize, widths) = remember(labels, inner, density) {
            var size = 15f
            var measured: List<Dp>
            while (true) {
                val style = TextStyle(fontFamily = Nunito, fontSize = size.sp, fontWeight = FontWeight(800))
                measured = labels.map { with(density) { measurer.measure(it, style).size.width.toDp() } }
                val room = inner - measured.fold(0.dp) { a, b -> a + b }
                if (room >= MIN_GAP * labels.size || size <= 11f) break
                size -= 0.5f
            }
            val gap = (inner - measured.fold(0.dp) { a, b -> a + b }) / labels.size
            size.sp to measured.map { it + gap }
        }
        val lefts = widths.runningFold(0.dp) { a, b -> a + b }
        // Kulan: läge och bredd mellan de två flikar den glider mellan.
        val i = position.toInt().coerceIn(0, labels.size - 1)
        val j = (i + 1).coerceAtMost(labels.size - 1)
        val t = (position - i).coerceIn(0f, 1f)
        fun lerp(a: Dp, b: Dp) = a + (b - a) * t
        Box(
            Modifier
                .offset(x = inset + lerp(lefts[i], lefts[j]), y = inset)
                .width(lerp(widths[i], widths[j]))
                .height(40.dp)
                .jelly(RoundedCornerShape(20.dp), top = AURORA_TOP, bottom = SkyColors.Aurora, elevation = 4.dp, sheen = false),
        )
        // Skiljelinjerna mellan flikarna, dolda intill kulan.
        for (k in 1 until labels.size) {
            val nearPill = abs(position - (k - 0.5f)).coerceAtMost(1f)
            val alpha = ((nearPill - 0.5f) * 2f).coerceIn(0f, 1f)
            Box(
                Modifier
                    .offset(x = inset + lefts[k] - 0.5.dp, y = 16.dp)
                    .width(1.dp)
                    .height(16.dp)
                    .alpha(alpha)
                    .background(SkyColors.Muted.copy(alpha = 0.45f), RoundedCornerShape(1.dp)),
            )
        }
        Row(Modifier.fillMaxHeight().padding(horizontal = inset)) {
            labels.forEachIndexed { index, label ->
                val interaction = remember { MutableInteractionSource() }
                val color by animateColorAsState(if (index == selected) SkyColors.OnAurora else SkyColors.OnSurfaceVariant, label = "fliktext")
                Box(
                    Modifier
                        .width(widths[index])
                        .fillMaxHeight()
                        .jellyPress(interaction, strength = 0.6f)
                        .clickable(interactionSource = interaction, indication = null, role = Role.Tab) { onSelect(index) }
                        .semantics { this.selected = index == selected },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontFamily = Nunito, fontSize = fontSize, fontWeight = FontWeight(800), color = color, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Minsta luft runt en fliktext (sammanlagt, båda sidor). */
private val MIN_GAP = 18.dp

/** Mintens ljusare topp, så att en mint-yta får samma gelé-toning som de violetta. */
internal val AURORA_TOP: androidx.compose.ui.graphics.Color get() = SkyColors.AuroraTop
