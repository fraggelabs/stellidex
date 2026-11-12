package com.stellidex.astro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.abs

class SkyCalculatorTest {

    private val stockholm = GeoLocation(latitudeDeg = 59.3293, longitudeDeg = 18.0686)

    private fun utcMillis(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
        ZonedDateTime.of(y, mo, d, h, mi, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

    // Kända stjärnpositioner (J2000).
    private val polarisRa = 37.95
    private val polarisDec = 89.26
    private val siriusRa = 101.287
    private val siriusDec = -16.716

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

    @Test
    fun `Polstjarnan star i norr pa en hojd som motsvarar latituden`() {
        val frame = SkyCalculator.skyFrame(utcMillis(2026, 11, 11, 20, 0), stockholm)
        val pos = frame.horizontal(polarisRa, polarisDec)
        assertEquals(stockholm.latitudeDeg, pos.altitudeDeg, 1.0)
        val azimuthFromNorth = minOf(pos.azimuthDeg, 360.0 - pos.azimuthDeg)
        assertTrue("azimut var ${pos.azimuthDeg}", azimuthFromNorth < 2.0)
    }

    @Test
    fun `himlens vridning stammer med bibliotekets egen berakning for solen`() {
        // Två oberoende vägar till solens position ska ge samma svar (så när som på ljusbrytningen).
        val time = utcMillis(2026, 3, 15, 9, 30)
        val sun = SkyCalculator.solarSystem(time, stockholm).first { it.body == SolarBody.SUN }
        val viaFrame = SkyCalculator.skyFrame(time, stockholm).horizontal(sun.raDeg, sun.decDeg)
        val direct = SkyCalculator.sunPosition(time, stockholm)
        assertEquals(direct.altitudeDeg, viaFrame.altitudeDeg, 0.1)
        assertEquals(direct.azimuthDeg, viaFrame.azimuthDeg, 0.1)
    }

    @Test
    fun `lokala riktningar ar enhetsvektorer`() {
        val frame = SkyCalculator.skyFrame(utcMillis(2026, 11, 11, 20, 0), stockholm)
        val (e, n, u) = frame.toLocal(siriusRa, siriusDec)
        assertEquals(1.0, e * e + n * n + u * u, 1e-9)
    }

    @Test
    fun `solsystemet innehaller alla kroppar med rimliga varden`() {
        val bodies = SkyCalculator.solarSystem(utcMillis(2026, 11, 11, 20, 0), stockholm).associateBy { it.body }
        assertEquals(SolarBody.entries.size, bodies.size)

        assertEquals(1.0, bodies.getValue(SolarBody.SUN).distanceAu, 0.02)
        assertEquals(-26.7, bodies.getValue(SolarBody.SUN).magnitude, 0.2)
        // Månen: 356 000–407 000 km bort.
        val moonKm = bodies.getValue(SolarBody.MOON).distanceAu * KM_PER_AU
        assertTrue("månavstånd $moonKm km", moonKm in 350_000.0..410_000.0)
        // Jupiter: alltid 4–6,5 AU bort och mycket ljus.
        val jupiter = bodies.getValue(SolarBody.JUPITER)
        assertTrue(jupiter.distanceAu in 3.9..6.5)
        assertTrue(jupiter.magnitude in -3.0..-1.5)
        // Neptunus syns aldrig för blotta ögat.
        assertTrue(bodies.getValue(SolarBody.NEPTUNE).magnitude > 7.0)
    }

    @Test
    fun `manen ar full den 24 november 2026`() {
        val moon = SkyCalculator.solarSystem(utcMillis(2026, 11, 24, 15, 0), stockholm)
            .first { it.body == SolarBody.MOON }
        assertTrue("belyst andel ${moon.illuminatedFraction}", moon.illuminatedFraction > 0.99)
        assertEquals(180.0, moon.moonPhaseAngleDeg!!, 3.0)
    }

    @Test
    fun `manen ar ny ungefar tva veckor fore fullmanen`() {
        val moon = SkyCalculator.solarSystem(utcMillis(2026, 11, 9, 8, 0), stockholm)
            .first { it.body == SolarBody.MOON }
        assertTrue("belyst andel ${moon.illuminatedFraction}", moon.illuminatedFraction < 0.02)
    }

    @Test
    fun `solen gar upp och ner vid rimliga tider i november`() {
        // Stockholm 11 november: soluppgång ca 07:20 och solnedgång ca 15:30 lokal tid (UTC+1).
        val midnight = utcMillis(2026, 11, 10, 23, 0)
        val result = SkyCalculator.riseSet(SolarBody.SUN, midnight, stockholm)
        assertEquals(utcMillis(2026, 11, 11, 6, 20).toDouble(), result.riseEpochMillis!!.toDouble(), 15 * 60_000.0)
        assertEquals(utcMillis(2026, 11, 11, 14, 30).toDouble(), result.setEpochMillis!!.toDouble(), 15 * 60_000.0)
    }

    @Test
    fun `Sirius gar upp och ner och star da vid horisonten`() {
        val start = utcMillis(2026, 11, 11, 12, 0)
        val result = SkyCalculator.riseSet(siriusRa, siriusDec, start, stockholm)
        assertNotNull(result.riseEpochMillis)
        assertNotNull(result.setEpochMillis)
        val atRise = SkyCalculator.skyFrame(result.riseEpochMillis!!, stockholm).horizontal(siriusRa, siriusDec)
        assertTrue("höjd vid uppgång ${atRise.altitudeDeg}", abs(atRise.altitudeDeg) < 1.0)
    }

    @Test
    fun `stjarnbilden for kanda stjarnor`() {
        assertEquals("UMi", SkyCalculator.constellationOf(polarisRa, polarisDec))
        assertEquals("CMa", SkyCalculator.constellationOf(siriusRa, siriusDec))
        assertEquals("Ori", SkyCalculator.constellationOf(88.79, 7.41)) // Betelgeuse
    }

    @Test
    fun `nasta fullmane efter den 11 november 2026 ar den 24 november`() {
        val next = SkyCalculator.nextMoonPhase(180.0, utcMillis(2026, 11, 11, 0, 0))!!
        assertEquals(utcMillis(2026, 11, 24, 15, 0).toDouble(), next.toDouble(), 24 * 3600_000.0)
    }

    @Test
    fun `Saturnus har ringlutning och fasvinklar ar rimliga`() {
        val bodies = SkyCalculator.solarSystem(utcMillis(2026, 11, 11, 20, 0), stockholm).associateBy { it.body }
        assertTrue(kotlin.math.abs(bodies.getValue(SolarBody.SATURN).ringTiltDeg) < 30.0)
        // De yttre planeterna ses nästan helt belysta från jorden.
        assertTrue(bodies.getValue(SolarBody.JUPITER).phaseAngleDeg < 12.0)
    }

    @Test
    fun `Polstjarnan gar aldrig ner i Stockholm`() {
        val result = SkyCalculator.riseSet(polarisRa, polarisDec, utcMillis(2026, 11, 11, 12, 0), stockholm)
        assertNull(result.riseEpochMillis)
        assertNull(result.setEpochMillis)
    }
}
