package com.stellidex.app.photo

import com.stellidex.astro.TimeWindow
import com.stellidex.data.CloudHour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClearNightTest {

    private val hour = 3_600_000L

    /** Prognos per timme från t = 0: värdet för timme i gäller (i−1)…i. */
    private fun hours(vararg octas: Int) = octas.mapIndexed { i, o -> CloudHour((i + 1) * hour, o, o, 0, 0) }

    @Test
    fun `klart hela fonstret ger hela fonstret`() {
        val window = TimeWindow(2 * hour, 8 * hour)
        assertEquals(window, clearStretch(window, hours(8, 8, 0, 1, 0, 2, 0, 0, 8, 8)))
    }

    @Test
    fun `mulet ger ingen notis`() {
        assertNull(clearStretch(TimeWindow(2 * hour, 8 * hour), hours(8, 8, 7, 8, 6, 8, 8, 8, 8)))
    }

    @Test
    fun `en kort glipa racker inte`() {
        // Bara en klar timme mitt i ett sex timmar långt fönster.
        assertNull(clearStretch(TimeWindow(2 * hour, 8 * hour), hours(8, 8, 8, 8, 0, 8, 8, 8, 8)))
    }

    @Test
    fun `langsta klara stunden valjs`() {
        val window = TimeWindow(0, 10 * hour)
        // Klart 1–2, mulet, klart 4–8.
        val stretch = clearStretch(window, hours(8, 0, 8, 8, 1, 0, 0, 2, 8, 8))
        assertEquals(TimeWindow(4 * hour, 8 * hour), stretch)
    }

    @Test
    fun `ett kort fonster racker med 70 procent`() {
        val window = TimeWindow(0, 2 * hour)
        assertEquals(TimeWindow(0, 2 * hour), clearStretch(window, hours(0, 1, 8)))
    }
}
