package com.stellidex.sensors

import kotlin.math.exp

/**
 * Jämnar ut telefonens riktning så att himlen inte darrar.
 *
 * Idén: hur hårt vi filtrerar beror på hur långt ifrån målet vi är.
 *  - Håller man telefonen stilla är skillnaden mellan mätningarna bara brus → filtrera hårt (lugn bild).
 *  - Sveper man över himlen är skillnaden stor → följ med nästan direkt (ingen seghet).
 *
 * Anropas en gång per bildruta. Eftersom sensorn levererar ~100 värden/s och skärmen ritar upp till
 * 120 bilder/s fyller filtret också i mellanrummen, så rörelsen blir mjuk i full bildfrekvens.
 */
class OrientationSmoother(
    /** Tidskonstant (sekunder) när telefonen hålls stilla. Större = lugnare men segare. */
    private val calmTimeConstant: Float = 0.16f,
    /** Tidskonstant när telefonen rör sig snabbt. */
    private val fastTimeConstant: Float = 0.03f,
    /** Skillnad (grader) under vilken allt räknas som brus. */
    private val calmAngleDeg: Float = 0.4f,
    /** Skillnad (grader) över vilken vi följer med i full fart. */
    private val fastAngleDeg: Float = 4f,
) {
    private val current = FloatArray(4)
    private var initialized = false

    fun reset() {
        initialized = false
    }

    /**
     * @param target senaste riktningen från sensorn (kvaternion)
     * @param dtSeconds tid sedan förra bildrutan
     * @return den utjämnade riktningen (samma array återanvänds mellan anrop)
     */
    fun update(target: FloatArray, dtSeconds: Float): FloatArray {
        if (!initialized) {
            target.copyInto(current)
            initialized = true
            return current
        }
        val angle = Quaternion.angleBetweenDeg(current, target)
        val speed = ((angle - calmAngleDeg) / (fastAngleDeg - calmAngleDeg)).coerceIn(0f, 1f)
        val timeConstant = calmTimeConstant + (fastTimeConstant - calmTimeConstant) * speed
        // Exponentiell utjämning som är oberoende av bildfrekvens (samma känsla i 60 och 120 Hz).
        val blend = 1f - exp(-dtSeconds / timeConstant)
        Quaternion.slerp(current, target, blend, current)
        return current
    }
}
