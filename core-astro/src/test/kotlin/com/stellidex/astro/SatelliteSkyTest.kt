package com.stellidex.astro

import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.siderealTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

class SatelliteSkyTest {

    private val epoch = ZonedDateTime.of(2026, 11, 12, 18, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

    // En ISS-lik bana (ungefär 420 km upp, 51,6° lutning).
    private val iss = Sgp4(OrbitalElements("ISS", 25544, epoch, 15.50, 0.0006, 51.64, 120.0, 80.0, 280.0, 0.00025))

    @Test
    fun `satelliten star nastan rakt upp for den som star under den`() {
        val at = epoch + 20 * 60_000L
        val r = DoubleArray(3)
        assertTrue(iss.propagate(at, r, DoubleArray(3)))
        // Punkten på jorden rakt under satelliten: TEME vrids med jordens rotation (stjärntiden).
        val gast = siderealTime(Time.fromMillisecondsSince1970(at)) * 15.0
        val lat = asin(r[2] / sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2])) * RAD_TO_DEG
        val lon = ((atan2(r[1], r[0]) * RAD_TO_DEG - gast) % 360.0 + 540.0) % 360.0 - 180.0
        val look = SatelliteSky.look(iss, SatelliteSky.moment(at, GeoLocation(lat, lon)))
        assertNotNull(look)
        // Inte exakt 90°: jordens avplattning skiljer geocentrisk och geodetisk latitud åt lite.
        assertTrue("höjd ${look!!.altitudeDeg}", look.altitudeDeg > 85.0)
        assertEquals(420.0, look.heightKm, 40.0)
        assertEquals(look.heightKm, look.rangeKm, 30.0)
        assertEquals(7.66, look.speedKmS, 0.1)
    }

    @Test
    fun `riktningen andras lagom mycket per sekund`() {
        val look = SatelliteSky.look(iss, SatelliteSky.moment(epoch, GeoLocation(59.33, 18.07)))!!
        val drift = sqrt(look.driftPerSecond.sumOf { it * it }) * RAD_TO_DEG
        // Från marken rör sig ISS högst ungefär en grad per sekund.
        assertTrue("drift $drift°/s", drift > 0.0 && drift < 1.2)
    }

    @Test
    fun `jordens skugga`() {
        val sun = doubleArrayOf(1.0, 0.0, 0.0)
        assertFalse(SatelliteSky.inEarthShadow(doubleArrayOf(6800.0, 0.0, 0.0), sun)) // på solsidan
        assertTrue(SatelliteSky.inEarthShadow(doubleArrayOf(-6800.0, 0.0, 0.0), sun)) // rakt bakom jorden
        assertFalse(SatelliteSky.inEarthShadow(doubleArrayOf(-6800.0, 0.0, 6600.0), sun)) // bakom men vid sidan av skuggan
    }
}
