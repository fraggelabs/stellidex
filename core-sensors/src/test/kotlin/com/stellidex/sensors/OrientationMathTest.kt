package com.stellidex.sensors

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class OrientationMathTest {

    /** Vridning [deg] grader runt z-axeln, som kvaternion. */
    private fun aroundZ(deg: Float): FloatArray {
        val half = Math.toRadians(deg.toDouble()).toFloat() / 2f
        return floatArrayOf(0f, 0f, sin(half), cos(half))
    }

    @Test
    fun `matris till kvaternion och tillbaka ger samma matris`() {
        // 90° runt z: x-axeln hamnar på y.
        val matrix = floatArrayOf(
            0f, -1f, 0f,
            1f, 0f, 0f,
            0f, 0f, 1f,
        )
        val back = Quaternion.toRotationMatrix(Quaternion.fromRotationMatrix(matrix))
        assertArrayEquals(matrix, back, 1e-5f)
    }

    @Test
    fun `matris till kvaternion fungerar aven for 180 graders vridningar`() {
        // 180° runt x – det besvärliga fallet där matrisens spår är negativt.
        val matrix = floatArrayOf(
            1f, 0f, 0f,
            0f, -1f, 0f,
            0f, 0f, -1f,
        )
        val back = Quaternion.toRotationMatrix(Quaternion.fromRotationMatrix(matrix))
        assertArrayEquals(matrix, back, 1e-5f)
    }

    @Test
    fun `vinkeln mellan tva vridningar`() {
        assertEquals(30f, Quaternion.angleBetweenDeg(aroundZ(10f), aroundZ(40f)), 0.01f)
        assertEquals(0f, Quaternion.angleBetweenDeg(aroundZ(10f), aroundZ(10f)), 0.01f)
    }

    @Test
    fun `slerp halvvags hamnar mitt emellan`() {
        val mid = Quaternion.slerp(aroundZ(0f), aroundZ(90f), 0.5f)
        assertEquals(45f, Quaternion.angleBetweenDeg(aroundZ(0f), mid), 0.01f)
    }

    @Test
    fun `utjamningen tar forsta vardet direkt`() {
        val smoother = OrientationSmoother()
        val result = smoother.update(aroundZ(123f), 0.016f)
        assertEquals(0f, Quaternion.angleBetweenDeg(aroundZ(123f), result), 0.001f)
    }

    @Test
    fun `stora rorelser foljs snabbt`() {
        val smoother = OrientationSmoother()
        smoother.update(aroundZ(0f), 0.008f)
        // Telefonen vrids 60° i ett svep. Efter 0,15 s (18 bildrutor i 120 Hz) ska vi i stort sett vara framme.
        var result = FloatArray(4)
        repeat(18) { result = smoother.update(aroundZ(60f), 1f / 120f) }
        assertTrue(Quaternion.angleBetweenDeg(aroundZ(60f), result) < 3f)
    }

    @Test
    fun `sma darrningar dampas kraftigt`() {
        val smoother = OrientationSmoother()
        smoother.update(aroundZ(0f), 0.008f)
        // Sensorbrus: ±0,2° varannan bildruta. Den utjämnade bilden ska röra sig mycket mindre än så.
        var maxDeviation = 0f
        repeat(240) { i ->
            val noisy = aroundZ(if (i % 2 == 0) 0.2f else -0.2f)
            val result = smoother.update(noisy, 1f / 120f)
            maxDeviation = maxOf(maxDeviation, Quaternion.angleBetweenDeg(aroundZ(0f), result))
        }
        assertTrue("största avvikelse $maxDeviation°", maxDeviation < 0.03f)
    }

    @Test
    fun `utjamningen ar oberoende av bildfrekvens`() {
        fun angleAfter(seconds: Float, fps: Int): Float {
            val smoother = OrientationSmoother()
            smoother.update(aroundZ(0f), 1f / fps)
            var result = FloatArray(4)
            repeat((seconds * fps).toInt()) { result = smoother.update(aroundZ(2f), 1f / fps) }
            return Quaternion.angleBetweenDeg(aroundZ(0f), result)
        }
        assertEquals(angleAfter(0.1f, 60), angleAfter(0.1f, 120), 0.15f)
    }
}
