package com.stellidex.astro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

class NightPlannerTest {

    private val stockholm = GeoLocation(latitudeDeg = 59.3293, longitudeDeg = 18.0686)
    private val zone = ZoneId.of("Europe/Stockholm")

    private fun minutesApart(a: Long, b: Long) = abs(a - b) / 60_000.0

    @Test
    fun `lang mork natt i december med alla skymningar`() {
        val plan = NightPlanner.plan(LocalDate.of(2026, 12, 21), stockholm)
        listOf(
            plan.sunsetMillis, plan.civilDuskMillis, plan.nauticalDuskMillis, plan.astronomicalDuskMillis,
            plan.astronomicalDawnMillis, plan.nauticalDawnMillis, plan.civilDawnMillis, plan.sunriseMillis,
        ).forEach { assertNotNull(it) }
        // Ordningen: solnedgång → borgerlig → nautisk → astronomisk, och tvärtom på morgonen.
        assertTrue(plan.sunsetMillis!! < plan.civilDuskMillis!!)
        assertTrue(plan.civilDuskMillis!! < plan.nauticalDuskMillis!!)
        assertTrue(plan.nauticalDuskMillis!! < plan.astronomicalDuskMillis!!)
        assertTrue(plan.astronomicalDawnMillis!! < plan.nauticalDawnMillis!!)
        assertTrue(plan.nauticalDawnMillis!! < plan.civilDawnMillis!!)
        assertTrue(plan.civilDawnMillis!! < plan.sunriseMillis!!)
        // Astronomiskt mörkt i över tolv timmar vid midvinter.
        val dark = assertNotNullAndGet(plan.darkWindow)
        assertTrue("mörkt ${dark.durationMillis / 3_600_000.0} h", dark.durationMillis > 12 * 3_600_000L)
    }

    @Test
    fun `solnedgang och soluppgang stammer med bibliotekets egen sokning`() {
        val date = LocalDate.of(2026, 12, 21)
        val plan = NightPlanner.plan(date, stockholm)
        val reference = SkyCalculator.riseSet(SolarBody.SUN, plan.startMillis, stockholm)
        assertEquals(0.0, minutesApart(plan.sunsetMillis!!, reference.setEpochMillis!!), 2.0)
        assertEquals(0.0, minutesApart(plan.sunriseMillis!!, reference.riseEpochMillis!!), 2.0)
    }

    @Test
    fun `ingen astronomisk natt i Stockholm vid midsommar`() {
        val plan = NightPlanner.plan(LocalDate.of(2026, 6, 21), stockholm)
        assertNull(plan.astronomicalDuskMillis)
        assertNull(plan.nauticalDuskMillis) // solen når bara ca −7°
        assertNotNull(plan.civilDuskMillis)
        assertNull(plan.darkWindow)
        assertNull(plan.bestWindow)
        // Lägsta solhöjd: −(90 − 59,33 − 23,44) ≈ −7,2°.
        assertEquals(-7.2, plan.darkestSunAltitudeDeg, 0.3)
    }

    @Test
    fun `nasta morka natt efter midsommar kommer i augusti`() {
        val next = NightPlanner.nextAstronomicalNight(LocalDate.of(2026, 6, 21), stockholm)!!
        assertEquals(8, next.monthValue)
        // Kvällen före ska fortfarande sakna astronomisk natt.
        assertNull(NightPlanner.plan(next.minusDays(1), stockholm).darkWindow)
        assertNotNull(NightPlanner.plan(next, stockholm).darkWindow)
    }

    @Test
    fun `vid nymane ar hela den morka natten anvandbar`() {
        val newMoon = SkyCalculator.nextMoonPhase(0.0, java.time.ZonedDateTime.of(2026, 11, 20, 0, 0, 0, 0, zone).toInstant().toEpochMilli())!!
        val date = Instant.ofEpochMilli(newMoon).atZone(zone).toLocalDate()
        val plan = NightPlanner.plan(date, stockholm)
        assertTrue(plan.moonIllumination < 0.05)
        assertEquals(plan.darkWindow!!.durationMillis.toDouble(), plan.bestWindow!!.durationMillis.toDouble(), 4 * 60_000.0)
    }

    @Test
    fun `vid fullmane i vintern finns inget bra fonster`() {
        val fullMoon = SkyCalculator.nextMoonPhase(180.0, java.time.ZonedDateTime.of(2026, 12, 1, 0, 0, 0, 0, zone).toInstant().toEpochMilli())!!
        val date = Instant.ofEpochMilli(fullMoon).atZone(zone).toLocalDate()
        val plan = NightPlanner.plan(date, stockholm)
        assertTrue(plan.moonIllumination > 0.95)
        // Vinterns fullmåne står uppe hela natten på våra breddgrader.
        val best = plan.bestWindow
        assertTrue("bästa fönstret var ${best?.durationMillis?.div(60_000)} min", best == null || best.durationMillis < 60 * 60_000L)
    }

    @Test
    fun `i Sverige ar det Svanens del av Vintergatan som visas, inte karnan`() {
        val plan = NightPlanner.plan(LocalDate.of(2026, 9, 15), stockholm)
        val mw = plan.milkyWay!!
        assertEquals(MilkyWayPart.CYGNUS, mw.part)
        assertTrue(mw.altitudeDeg > 40.0)
    }

    @Test
    fun `i sodra Europa pa sommaren syns karnan`() {
        val tenerife = GeoLocation(latitudeDeg = 28.3, longitudeDeg = -16.5)
        val plan = NightPlanner.plan(LocalDate.of(2026, 7, 10), tenerife)
        val mw = plan.milkyWay!!
        assertEquals(MilkyWayPart.CORE, mw.part)
        assertTrue(mw.altitudeDeg > 25.0)
    }

    private fun assertNotNullAndGet(window: TimeWindow?): TimeWindow {
        assertNotNull(window)
        return window!!
    }

    @Test
    fun `natten foljer platsen, inte telefonens tidszon`() {
        // Klockan 22 i Stockholm (21 UTC) den 13 november: natten som började samma eftermiddag.
        val now = java.time.ZonedDateTime.of(2026, 11, 13, 21, 0, 0, 0, java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(LocalDate.of(2026, 11, 13), NightPlanner.tonight(now, stockholm))
        // Klockan 05 på morgonen hör till natten som började dagen före.
        val morning = java.time.ZonedDateTime.of(2026, 11, 14, 4, 0, 0, 0, java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(LocalDate.of(2026, 11, 13), NightPlanner.tonight(morning, stockholm))
        // Solnedgången ligger efter nattens början och soluppgången före slutet.
        val plan = NightPlanner.plan(LocalDate.of(2026, 11, 13), stockholm)
        assertTrue(plan.sunsetMillis!! > plan.startMillis && plan.sunriseMillis!! < plan.endMillis)
        assertTrue(plan.sunsetMillis!! < plan.sunriseMillis!!)
    }
}
