package com.stellidex.astro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class SkyCalculatorTest {

    private val stockholm = GeoLocation(latitudeDeg = 59.3293, longitudeDeg = 18.0686)

    private fun utcMillis(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
        ZonedDateTime.of(y, mo, d, h, mi, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun `solen star i soder pa ratt hojd vid sommarsolstandet i Stockholm`() {
        // Sann middag i Stockholm 21 juni är ca 10:49 UTC.
        // Förväntad höjd: 90° − latitud + solens deklination = 90 − 59,33 + 23,44 ≈ 54,1°.
        val pos = SkyCalculator.sunPosition(utcMillis(2026, 6, 21, 10, 49), stockholm)
        assertEquals(54.1, pos.altitudeDeg, 0.2)
        assertEquals(180.0, pos.azimuthDeg, 1.5)
    }

    @Test
    fun `solen ar under horisonten vid midnatt i december`() {
        val pos = SkyCalculator.sunPosition(utcMillis(2026, 12, 21, 23, 0), stockholm)
        assertTrue("höjd var ${pos.altitudeDeg}", pos.altitudeDeg < -40.0)
    }
}
