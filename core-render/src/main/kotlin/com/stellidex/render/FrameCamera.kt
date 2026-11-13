package com.stellidex.render

import kotlin.math.atan2

/**
 * Bestämmer åt vilket håll vi tittar. Anropas av renderaren en gång per bildruta (på grafiktråden).
 */
interface CameraController {
    /**
     * Fyll [outWorldToEye] (3×3 radvis) med vridningen från världen (x = öster, y = norr, z = upp)
     * till ögat (x = höger, y = uppåt på skärmen, −z = in i skärmen).
     * @return synfältet i grader längs skärmens kortaste sida
     */
    fun onFrame(frameTimeNanos: Long, outWorldToEye: FloatArray): Float
}

/**
 * En ögonblicksbild av kameran för exakt en bildruta. Renderaren publicerar en ny varje gång den
 * ritat, så att textlagret ovanpå (Compose) kan räkna ut var på skärmen saker hamnade.
 * Oföränderlig – säker att läsa från vilken tråd som helst.
 *
 * Använder samma stereografiska projektion som shaders (se [Shaders]).
 */
class FrameCamera(
    internal val worldToEye: FloatArray,
    internal val equatorialToEye: FloatArray,
    /** Riktningen "rakt upp" uttryckt i stjärnkatalogens koordinater. */
    private val upInEquatorial: FloatArray,
    val width: Int,
    val height: Int,
    /** Bildens halva bredd och höjd i projektionens enheter. */
    internal val halfX: Float,
    internal val halfY: Float,
    val fovDeg: Float,
) {
    /** Hur många pixlar en grad på himlen motsvarar mitt i bilden. */
    val pixelsPerDegree: Float get() = (width / 2f) / halfX * (Math.PI / 180.0).toFloat()

    /** Skärmposition för en riktning i stjärnkatalogens koordinater. false = bakom oss. */
    fun projectEquatorial(x: Float, y: Float, z: Float, out: FloatArray): Boolean =
        project(equatorialToEye, x, y, z, out)

    /** Skärmposition för en lokal riktning (öster, norr, upp). false = bakom oss. */
    fun projectWorld(x: Float, y: Float, z: Float, out: FloatArray): Boolean =
        project(worldToEye, x, y, z, out)

    /**
     * Åt vilket håll på skärmen en riktning ligger, även när den är bakom oss: (höger, nedåt) i
     * skärmens riktning, inte normerad. (0, 0) betyder rakt fram eller rakt bakom.
     */
    fun screenDirectionEquatorial(x: Float, y: Float, z: Float, out: FloatArray) {
        val m = equatorialToEye
        out[0] = m[0] * x + m[1] * y + m[2] * z
        out[1] = -(m[3] * x + m[4] * y + m[5] * z)
    }

    /** true om en riktning (stjärnkatalogens koordinater) ligger under horisonten. */
    fun isBelowHorizon(x: Float, y: Float, z: Float): Boolean =
        upInEquatorial[0] * x + upInEquatorial[1] * y + upInEquatorial[2] * z < 0f

    /** Riktningen vi tittar åt just nu, som (öster, norr, upp). */
    fun forwardWorld(): FloatArray = floatArrayOf(-worldToEye[6], -worldToEye[7], -worldToEye[8])

    /** Riktningen vi tittar åt just nu, i stjärnkatalogens koordinater (RA/Dec som enhetsvektor). */
    fun forwardEquatorial(): FloatArray = floatArrayOf(-equatorialToEye[6], -equatorialToEye[7], -equatorialToEye[8])

    /** Väderstrecket vi tittar mot, i grader medurs från norr (0 = N, 90 = Ö). */
    fun headingDeg(): Float {
        val heading = Math.toDegrees(atan2(-worldToEye[6].toDouble(), -worldToEye[7].toDouble())).toFloat()
        return (heading + 360f) % 360f
    }

    private fun project(m: FloatArray, x: Float, y: Float, z: Float, out: FloatArray): Boolean {
        val ez = m[6] * x + m[7] * y + m[8] * z
        if (ez > BEHIND_LIMIT) return false
        val ex = m[0] * x + m[1] * y + m[2] * z
        val ey = m[3] * x + m[4] * y + m[5] * z
        val scale = 2f / (1f - ez)
        out[0] = (ex * scale / halfX * 0.5f + 0.5f) * width
        out[1] = (0.5f - ey * scale / halfY * 0.5f) * height
        return true
    }

    companion object {
        /** Riktningar med större z än så här (i ögats koordinater) ligger bakom oss och ritas inte. */
        const val BEHIND_LIMIT = 0.5f
    }
}
