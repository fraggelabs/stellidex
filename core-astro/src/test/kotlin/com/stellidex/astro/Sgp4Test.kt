package com.stellidex.astro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SGP4 mot Vallados officiella testfall (SGP4-VER.TLE / tcppver.out, "Revisiting Spacetrack
 * Report #3", 2006). Satellit 00005 (Vanguard 1) är en nära-jorden-bana med hög excentricitet –
 * ett krävande fall, så stämmer den stämmer de enkla banorna (ISS, Starlink) också.
 *
 * 1 00005U 58002B   00179.78495062  .00000023  00000-0  28098-4 0  4753
 * 2 00005  34.2682 348.7242 1859667 331.7664  19.3264 10.82419157413667
 */
class Sgp4Test {

    private val vanguard = Sgp4(
        OrbitalElements(
            name = "VANGUARD 1",
            noradId = 5,
            epochMillis = 0L, // testet räknar i minuter efter epoken
            meanMotionRevPerDay = 10.82419157,
            eccentricity = 0.1859667,
            inclinationDeg = 34.2682,
            raanDeg = 348.7242,
            argPerigeeDeg = 331.7664,
            meanAnomalyDeg = 19.3264,
            bstar = 0.28098e-4,
        ),
    )

    private fun check(minutes: Double, r: DoubleArray, v: DoubleArray) {
        val position = DoubleArray(3)
        val velocity = DoubleArray(3)
        assertTrue(vanguard.propagateMinutes(minutes, position, velocity))
        for (i in 0..2) {
            assertEquals("läge $i vid $minutes min", r[i], position[i], 1e-3) // under en meter
            assertEquals("fart $i vid $minutes min", v[i], velocity[i], 1e-6)
        }
    }

    @Test
    fun `Vanguard 1 vid epoken`() = check(
        0.0,
        doubleArrayOf(7022.46529266, -1400.08296755, 0.03995155),
        doubleArrayOf(1.893841015, 6.405893759, 4.534807250),
    )

    @Test
    fun `Vanguard 1 sex timmar senare`() = check(
        360.0,
        doubleArrayOf(-7154.03120202, -3783.17682504, -3536.19412294),
        doubleArrayOf(4.741887409, -4.151817765, -2.093935425),
    )

    @Test
    fun `djuprymdsbanor avvisas`() {
        // En geostationär satellit (ett varv per dygn) ligger utanför det SGP4 här räknar på.
        val geo = Sgp4(OrbitalElements("GEO", 1, 0L, 1.0027, 0.0002, 0.05, 80.0, 90.0, 10.0, 0.0))
        assertFalse(geo.isValid)
        assertFalse(geo.propagateMinutes(0.0, DoubleArray(3), DoubleArray(3)))
    }
}
