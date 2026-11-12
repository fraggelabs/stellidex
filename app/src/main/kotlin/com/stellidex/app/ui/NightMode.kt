package com.stellidex.app.ui

import android.graphics.ColorMatrixColorFilter
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/*
 * Rött nattläge: ögat behåller sitt mörkerseende i rött ljus. Hela gränssnittet ovanpå himlen
 * filtreras till rött i ett enda steg – samma ljushet, inget grönt eller blått – så att varje
 * gelé-yta, glöd, pil och text följer med utan egna nattfärger. Himlen själv görs röd i
 * renderaren (SkyRenderer.nightMode) med samma viktning, så att allt passar ihop.
 */

/** Filtret för [amount] 0 (vanliga färger) till 1 (helt rött), eller null när det inte behövs. */
fun nightRenderEffect(amount: Float): RenderEffect? {
    if (amount <= 0.001f) return null
    val t = amount.coerceIn(0f, 1f)
    val target = floatArrayOf(
        // Rött = ljusheten (samma viktning som i himlens shaders). Förstärkt och sänkt: text och ljusa
        // detaljer blir klart röda (rent rött uppfattas mörkt), medan stora mörka ytor som panelerna
        // och arket blir ännu mörkare – de får inte lysa upp ansiktet och förstöra mörkerseendet.
        0.45f * GAIN, 0.45f * GAIN, 0.10f * GAIN, 0f, -DARKEN,
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    val matrix = FloatArray(20) { i ->
        val identity = if (i == 0 || i == 6 || i == 12 || i == 18) 1f else 0f
        identity + (target[i] - identity) * t
    }
    return android.graphics.RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix)).asComposeRenderEffect()
}

private const val GAIN = 1.5f

/** Hur mycket mörka toner sänks (0–255). */
private const val DARKEN = 44f
