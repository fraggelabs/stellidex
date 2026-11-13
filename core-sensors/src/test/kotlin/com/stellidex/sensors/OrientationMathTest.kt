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

    @Test
    fun `kvaternionprodukt motsvarar matrisprodukt`() {
        val a = Quaternion.fromRotationMatrix(floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)) // 90° runt x
        val b = aroundZ(30f)
        val ma = Quaternion.toRotationMatrix(a)
        val mb = Quaternion.toRotationMatrix(b)
        val expected = FloatArray(9) { i -> (0..2).sumOf { k -> (ma[(i / 3) * 3 + k] * mb[k * 3 + i % 3]).toDouble() }.toFloat() }
        assertArrayEquals(expected, Quaternion.toRotationMatrix(Quaternion.multiply(a, b)), 1e-5f)
    }

    @Test
    fun `ett ryck i kompassen glider in i stället för att hoppa`() {
        val fusion = HeadingFusion(timeConstantSeconds = 1.2f)
        val gyro = aroundZ(10f)
        val out = FloatArray(4)
        // Kompassen och gyrot överens från början (gyrots värld = världen).
        fusion.onCompass(aroundZ(10f), gyro, 0f)
        fusion.fused(gyro, out)
        assertEquals(0f, Quaternion.angleBetweenDeg(out, aroundZ(10f)), 0.25f)
        // Enheten står still, men kompassen rättar sig plötsligt 8°.
        fusion.onCompass(aroundZ(18f), gyro, 0.01f)
        fusion.fused(gyro, out)
        assertTrue("ska inte hoppa", Quaternion.angleBetweenDeg(out, aroundZ(10f)) < 0.5f)
        // Efter några sekunder har rättningen slagit igenom.
        repeat(500) { fusion.onCompass(aroundZ(18f), gyro, 0.01f) }
        fusion.fused(gyro, out)
        assertEquals(0f, Quaternion.angleBetweenDeg(out, aroundZ(18f)), 0.25f)
    }

    @Test
    fun `rörelser från gyrot syns direkt`() {
        val fusion = HeadingFusion()
        val out = FloatArray(4)
        fusion.onCompass(aroundZ(0f), aroundZ(0f), 0f)
        fusion.fused(aroundZ(25f), out)
        assertEquals(0f, Quaternion.angleBetweenDeg(out, aroundZ(25f)), 0.25f)
    }

    @Test
    fun `tidslinjen blandar mellan sensorvärdena för bildrutans tid`() {
        val timeline = OrientationTimeline()
        val out = FloatArray(4)
        assertTrue(!timeline.sample(0L, out))
        timeline.add(1_000L, aroundZ(0f))
        timeline.add(2_000L, aroundZ(10f))
        timeline.add(3_000L, aroundZ(20f))
        timeline.sample(2_500L, out)
        assertEquals(0f, Quaternion.angleBetweenDeg(out, aroundZ(15f)), 0.25f)
        // Strax efter det senaste: framräknat i samma fart.
        timeline.sample(3_500L, out)
        assertEquals(0f, Quaternion.angleBetweenDeg(out, aroundZ(25f)), 0.25f)
        // Långt efter, eller före det äldsta: det senaste.
        timeline.sample(1_000_000_000L, out)
        assertEquals(0f, Quaternion.angleBetweenDeg(out, aroundZ(20f)), 0.25f)
        timeline.sample(0L, out)
        assertEquals(0f, Quaternion.angleBetweenDeg(out, aroundZ(20f)), 0.25f)
    }

    @Test
    fun `sent framkomna sensorvärden ger ändå jämna steg`() {
        // Sensorn var 9,53 ms, men varje värde kommer fram 0–9 ms sent; skärmen var 8,33 ms.
        val timeline = OrientationTimeline()
        val out = FloatArray(4)
        val delays = longArrayOf(2, 9, 4, 7, 1, 8, 3, 6)
        var nextSample = 0
        fun deliverUntil(now: Long) {
            while (true) {
                val t = nextSample * 9_530_000L
                if (t + delays[nextSample % delays.size] * 1_000_000L > now) return
                timeline.add(t, aroundZ(t / 1e9f * 120f))
                nextSample++
            }
        }
        val angles = (0 until 30).map { frame ->
            val now = 60_000_000L + frame * 8_333_333L
            deliverUntil(now)
            timeline.sample(now, out)
            Quaternion.angleBetweenDeg(out, aroundZ(0f))
        }
        // 120° per sekund = 1° per bildruta, varje bildruta.
        angles.zipWithNext { a, b -> b - a }.forEach { assertEquals(1f, it, 0.2f) }
    }

    @Test
    fun `jämn rörelse ger jämna steg trots att sensorn och skärmen går i olika takt`() {
        // Sensorn var 9,5 ms (som Tab S9+), skärmen var 8,33 ms; vridning 60° per sekund.
        val timeline = OrientationTimeline()
        var t = 0L
        while (t < 200_000_000L) { timeline.add(t, aroundZ(t / 1e9f * 60f)); t += 9_530_000L }
        val out = FloatArray(4)
        val steps = (0 until 15).map { frame ->
            val time = 50_000_000L + frame * 8_333_333L
            timeline.sample(time, out)
            Quaternion.angleBetweenDeg(out, aroundZ(0f))
        }.zipWithNext { a, b -> b - a }
        // Varje bildruta ska flytta sig lika långt (0,5°), aldrig stå still.
        steps.forEach { assertEquals(0.5f, it, 0.15f) }
    }
}
