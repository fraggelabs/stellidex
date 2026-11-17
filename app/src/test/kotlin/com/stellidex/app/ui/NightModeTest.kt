package com.stellidex.app.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/** Nattschemat ska ge exakt samma röda ton som filtret (samma matris), och bara rött. */
class NightModeTest {

    private fun assertRed(expected255: Float, color: Color) {
        assertEquals("rött", expected255 / 255f, color.red, 0.002f)
        assertEquals("grönt", 0f, color.green, 0f)
        assertEquals("blått", 0f, color.blue, 0f)
    }

    @Test
    fun vittBlirFulltRott() = assertRed(255f, Color.White.toNight())

    @Test
    fun svartForblirSvart() = assertRed(0f, Color.Black.toNight())

    @Test
    fun graFoljerMatrisen() {
        // 128 · (0.45 + 0.45 + 0.10) · 1.5 − 44 = 148
        assertRed(148f, Color(128, 128, 128).toNight())
    }

    @Test
    fun morkaYtorBlirSvarta() {
        // En mörk yta (surfaceContainerLow i mörkt schema, 0x1C1B1B) hamnar under sänkningen och blir svart, som i filtret.
        assertRed(0f, Color(0xFF1C1B1B).toNight())
    }

    @Test
    fun alfaBehalls() {
        // Färgen lagrar alfa i 8 bitar, så en tolerans på ett steg (1/255).
        val scrim = Color.Black.copy(alpha = 0.32f)
        assertEquals(scrim.alpha, scrim.toNight().alpha, 1f / 255f)
    }
}
