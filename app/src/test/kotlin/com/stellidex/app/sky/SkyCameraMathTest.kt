package com.stellidex.app.sky

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.atan2

/**
 * Kontrollerar kamerans matematik – särskilt att kompassriktningen hamnar rätt. Ett teckenfel här
 * skulle ge en himmel som är spegelvänd eller vriden åt fel håll.
 */
class SkyCameraMathTest {

    private val view = FloatArray(9)

    /** Riktningen kameran tittar åt, som (öster, norr, upp). */
    private fun forward() = floatArrayOf(-view[6], -view[7], -view[8])

    /** Det som är åt höger i bilden, som (öster, norr, upp). */
    private fun right() = floatArrayOf(view[0], view[1], view[2])

    private fun azimuthOf(v: FloatArray) = (Math.toDegrees(atan2(v[0].toDouble(), v[1].toDouble())) + 360.0) % 360.0

    /**
     * Sensorvärdet när telefonen hålls upprätt framför en med baksidan mot magnetisk norr:
     * telefonens x (höger) = öster, y (uppåt på skärmen) = upp, z (ut ur skärmen) = söder.
     * Rader = världens (öster, norr, upp) uttryckta i telefonens axlar.
     */
    private val uprightFacingNorth = floatArrayOf(
        1f, 0f, 0f,
        0f, 0f, -1f,
        0f, 1f, 0f,
    )

    @Test
    fun `telefon upprat mot norr ger en kamera som tittar mot norr med oster till hoger`() {
        SkyCameraController.deviceRotationToView(uprightFacingNorth, 0f, view)
        assertEquals(0.0, azimuthOf(forward()), 0.01)
        assertEquals(0f, forward()[2], 1e-5f) // tittar mot horisonten
        assertEquals(90.0, azimuthOf(right()), 0.01)
        assertEquals(1f, view[5], 1e-5f) // uppåt i bilden = uppåt i världen
    }

    @Test
    fun `missvisningen laggs till vaderstrecket`() {
        // Kompassen säger norr, men magnetisk norr ligger 7° öster om sann norr (som i Stockholm).
        // Då tittar vi i själva verket mot 7°.
        SkyCameraController.deviceRotationToView(uprightFacingNorth, 7f, view)
        assertEquals(7.0, azimuthOf(forward()), 0.01)
    }

    @Test
    fun `negativ korrektion vrider at vaster`() {
        SkyCameraController.deviceRotationToView(uprightFacingNorth, -20f, view)
        assertEquals(340.0, azimuthOf(forward()), 0.01)
    }

    @Test
    fun `manuell kamera tittar dit man ber den`() {
        SkyCameraController.lookAt(azimuthDeg = 135f, altitudeDeg = 30f, out = view)
        assertEquals(135.0, azimuthOf(forward()), 0.01)
        assertEquals(0.5f, forward()[2], 1e-4f) // sin(30°)
        // Höger i bilden ligger 90° medurs från tittriktningen och är vågrät.
        assertEquals(225.0, azimuthOf(right()), 0.01)
        assertEquals(0f, right()[2], 1e-5f)
    }

    @Test
    fun `manuell kamera och sensorkamera ar overens`() {
        val manual = FloatArray(9)
        SkyCameraController.lookAt(azimuthDeg = 0f, altitudeDeg = 0f, out = manual)
        SkyCameraController.deviceRotationToView(uprightFacingNorth, 0f, view)
        for (i in 0..8) assertEquals(manual[i], view[i], 1e-5f)
    }
}
