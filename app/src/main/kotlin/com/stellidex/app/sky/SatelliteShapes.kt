package com.stellidex.app.sky

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.stellidex.app.ui.SkyColors

/*
 * Satelliterna ritas som små siluetter, inte som prickar – annars går de inte att skilja från
 * stjärnorna. Samma matta gelé som resten av appen: ljus kropp, djupare blå solpaneler och en
 * violett skugga rakt under.
 *
 * Formerna ritas i enheter (−1…1 längs färdriktningen) och skalas och vrids på plats.
 */

/** Solpanelernas blå: mörkare än kroppen, så att formen läses även när den är liten. */
private val Panel = Color(0xFF7FA9DE)

/** En förenklad bit av formen: en rektangel i enheter och om den är solpanel. */
private class Part(val left: Float, val top: Float, val right: Float, val bottom: Float, val panel: Boolean)

/**
 * ISS: en lång fackverksbalk tvärs över, med fyra par solpaneler ut från den och modulerna i
 * mitten. På riktigt ligger balken vinkelrätt mot färdriktningen, så det gör den här också.
 */
private val ISS_PARTS = buildList {
    add(Part(-1f, -0.07f, 1f, 0.07f, panel = false)) // balken
    for (side in listOf(-1f, 1f)) {
        for ((inner, outer) in listOf(0.50f to 0.70f, 0.78f to 0.98f)) {
            val l = if (side > 0) inner else -outer
            val r = if (side > 0) outer else -inner
            add(Part(l, -0.62f, r, -0.13f, panel = true))
            add(Part(l, 0.13f, r, 0.62f, panel = true))
        }
    }
    add(Part(-0.11f, -0.42f, 0.11f, 0.42f, panel = false)) // modulerna
    add(Part(-0.30f, -0.09f, 0.30f, 0.09f, panel = false)) // noden tvärs
}

/** Starlink: en platt kropp och en enda lång solpanel bakom, som ett litet fyrkantigt segel. */
private val STARLINK_PARTS = listOf(
    Part(0.42f, -0.24f, 1f, 0.24f, panel = false), // kroppen, först i färdriktningen
    Part(0.22f, -0.05f, 0.42f, 0.05f, panel = false), // fästet
    Part(-1f, -0.32f, 0.22f, 0.32f, panel = true), // solpanelen
)

/**
 * Rymdstationen ISS vid [at], [halfLength] px från mitten till balkens ände. [headingDeg] är
 * färdriktningen på skärmen (0 = åt höger); [alpha] tonar ner den när den inte syns.
 */
fun DrawScope.drawSpaceStation(at: Offset, halfLength: Float, headingDeg: Float, alpha: Float) =
    drawParts(ISS_PARTS, at, halfLength, headingDeg + 90f, alpha)

/** En Starlink-satellit, vriden i färdriktningen (de går i rad, som ett pärlband). */
fun DrawScope.drawStarlink(at: Offset, halfLength: Float, headingDeg: Float, alpha: Float) =
    drawParts(STARLINK_PARTS, at, halfLength, headingDeg, alpha)

private fun DrawScope.drawParts(parts: List<Part>, at: Offset, scale: Float, rotationDeg: Float, alpha: Float) {
    // Rundade hörn som skalar med storleken, men aldrig skarpare än en halv pixel.
    val corner = androidx.compose.ui.geometry.CornerRadius((scale * 0.06f).coerceAtLeast(0.5f))
    fun DrawScope.parts(color: (Part) -> Color) {
        for (p in parts) {
            val rect = Rect(p.left * scale, p.top * scale, p.right * scale, p.bottom * scale)
            drawRoundRect(color(p), topLeft = rect.topLeft, size = rect.size, cornerRadius = corner)
        }
    }
    // Skuggan: rakt nedåt på skärmen oavsett hur formen är vriden.
    withTransform({
        translate(at.x, at.y + scale * 0.14f)
        rotate(rotationDeg, pivot = Offset.Zero)
    }) { parts { SkyColors.Shadow.copy(alpha = 0.55f * alpha) } }
    withTransform({
        translate(at.x, at.y)
        rotate(rotationDeg, pivot = Offset.Zero)
    }) { parts { if (it.panel) Panel.copy(alpha = alpha) else SkyColors.Satellite.copy(alpha = alpha) } }
}
