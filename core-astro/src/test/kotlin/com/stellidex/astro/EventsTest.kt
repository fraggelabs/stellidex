package com.stellidex.astro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class EventsTest {

    private val stockholm = GeoLocation(latitudeDeg = 59.3293, longitudeDeg = 18.0686)
    private val zone = ZoneId.of("Europe/Stockholm")

    @Test
    fun `norrsken kraver hogre kp ju langre soderut`() {
        val kiruna = Aurora.kpNeeded(GeoLocation(67.85, 20.23))
        val umea = Aurora.kpNeeded(GeoLocation(63.83, 20.26))
        val sthlm = Aurora.kpNeeded(stockholm)
        val malmo = Aurora.kpNeeded(GeoLocation(55.60, 13.0))
        assertEquals(1.0, kiruna, 0.01)
        assertEquals(2.5, umea, 0.6) // tabellerna säger 2–3
        assertEquals(4.0, sthlm, 0.01)
        assertEquals(5.0, malmo, 0.01)
        assertEquals(AuroraChance.GOOD, Aurora.chance(6.0, sthlm))
        assertEquals(AuroraChance.UNLIKELY, Aurora.chance(2.0, sthlm))
    }

    @Test
    fun `norrskensnatten tar hogsta kp medan det ar morkt`() {
        val tonight = LocalDate.of(2026, 11, 16)
        val evening = LocalDateTime.of(2026, 11, 16, 21, 0).atZone(ZoneOffset.UTC).toInstant().toEpochMilli()
        val noon = LocalDateTime.of(2026, 11, 16, 12, 0).atZone(ZoneOffset.UTC).toInstant().toEpochMilli()
        val periods = listOf(KpPeriod(noon, 7.0, false), KpPeriod(evening, 5.0, false))
        val night = Aurora.nights(periods, stockholm, tonight, count = 1).single()
        assertEquals(5.0, night.maxKp!!, 1e-9) // Kp 7 mitt på dagen räknas inte
        assertEquals(AuroraChance.POSSIBLE, night.chance)
    }

    @Test
    fun `meteorsvarmarnas toppar hamnar pa ratt datum`() {
        val nov = LocalDateTime.of(2026, 11, 16, 12, 0).atZone(zone).toInstant().toEpochMilli()
        fun peakDate(code: String): LocalDate {
            val shower = MeteorShowers.ALL.first { it.code == code }
            var peak = MeteorShowers.peakNear(shower, nov)
            if (peak < nov) peak = MeteorShowers.peakNear(shower, peak + 365L * 86_400_000L)
            return Instant.ofEpochMilli(peak).atZone(zone).toLocalDate()
        }
        assertEquals(LocalDate.of(2026, 12, 14), peakDate("GEM"))
        assertEquals(LocalDate.of(2027, 8, 13), peakDate("PER"))
        assertEquals(LocalDate.of(2027, 1, 4), peakDate("QUA"))
    }

    @Test
    fun `geminiderna syns bra fran stockholm`() {
        val now = LocalDateTime.of(2026, 11, 16, 12, 0).atZone(zone).toInstant().toEpochMilli()
        val list = MeteorShowers.upcoming(now, stockholm, zone)
        assertEquals(MeteorShowers.ALL.size, list.size)
        assertTrue(list.zipWithNext().all { (a, b) -> a.peakMillis <= b.peakMillis })
        val gem = list.first { it.shower.code == "GEM" }
        assertEquals(LocalDate.of(2026, 12, 14), gem.night)
        assertTrue("radianten högt", gem.radiantAltitudeDeg > 50)
        assertTrue(gem.ratePerHour in 110..150)
        // Eta-akvariderna: radianten når knappt upp innan det ljusnar en majnatt i Stockholm.
        assertTrue(list.first { it.shower.code == "ETA" }.ratePerHour < 15)
        // Leoniderna är aktiva i mitten av november, Perseiderna inte.
        assertTrue(list.first { it.shower.code == "LEO" }.activeNow)
        assertFalse(list.first { it.shower.code == "PER" }.activeNow)
        assertTrue(MeteorShowers.isActive(MeteorShowers.ALL.first { it.code == "QUA" }, LocalDate.of(2027, 1, 2)))
    }

    @Test
    fun `iss passager ar korta och synliga`() {
        // Riktiga banelement från CelesTrak, 15 november 2026.
        val epoch = LocalDateTime.parse("2026-11-15T21:58:28.277").toInstant(ZoneOffset.UTC).toEpochMilli()
        val iss = Sgp4(OrbitalElements("ISS (ZARYA)", 25544, epoch, 15.49402183, 0.0007362, 51.6321, 269.2481, 30.2971, 329.8442, 0.17269e-3))
        val from = epoch
        val passes = SatellitePasses.visible(iss, stockholm, from, from + 5 * 86_400_000L)
        assertTrue("några passager på fem dygn", passes.isNotEmpty())
        for (p in passes) {
            assertTrue(p.peakAltitudeDeg >= 10.0)
            assertTrue(p.durationMillis in 0..(12 * 60_000L))
            assertTrue(p.peakMillis in p.startMillis..p.endMillis)
            assertTrue(SkyCalculator.sunPosition(p.peakMillis, stockholm).altitudeDeg < -6.0)
        }
        assertTrue(passes.zipWithNext().all { (a, b) -> a.endMillis < b.startMillis })
    }
}
