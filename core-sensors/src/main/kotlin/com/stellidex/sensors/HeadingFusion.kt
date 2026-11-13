package com.stellidex.sensors

import kotlin.math.exp

/**
 * Slår ihop två av Androids riktningssensorer så att himlen varken hoppar eller driver iväg.
 *
 *  - "Game rotation vector" (gyro + accelerometer) följer varje rörelse mjukt och utan ryck, men
 *    vet inte var norr är och glider sakta med tiden.
 *  - "Rotation vector" (dessutom magnetometern) vet var norr är, men när systemet rättar kompassen
 *    gör den det i ett ryck. Inomhus, där armering och elektronik stör, händer det ofta – och
 *    oftast just när man stannat upp, eftersom rättningen väntar tills enheten är stilla.
 *
 * Rörelsen tas därför från gyrot, och skillnaden mot kompassens norr läggs på som en egen vridning
 * som får glida mot sitt nya värde under ett par sekunder. Ett ryck i kompassen blir en lugn glidning
 * i stället för ett hopp; gyrots drift rättas lika lugnt.
 *
 * Ren Kotlin utan Android, så att den kan provas i enhetstester.
 *
 * @param timeConstantSeconds hur fort kompassens rättningar slår igenom (63 % efter så här lång tid)
 */
class HeadingFusion(private val timeConstantSeconds: Float = 1.2f) {
    /** Vridningen från gyrots egen värld till världen med magnetisk norr. */
    private val offset = FloatArray(4)
    private val targetOffset = FloatArray(4)
    private val scratch = FloatArray(4)
    private var hasOffset = false

    fun reset() {
        hasOffset = false
    }

    /**
     * Ny mätning från kompass-sensorn ("rotation vector").
     *
     * @param compass enhet → värld med magnetisk norr
     * @param gyro gyrosensorns senaste värde vid samma tid, enhet → gyrots värld
     * @param dtSeconds tid sedan förra kompassmätningen
     */
    fun onCompass(compass: FloatArray, gyro: FloatArray, dtSeconds: Float) {
        Quaternion.multiply(compass, Quaternion.inverse(gyro, scratch), targetOffset)
        // Första värdet, eller ett så stort språng att gyrots värld måste ha börjat om (t.ex. efter
        // att sensorn startats om): ta det direkt i stället för att glida dit.
        if (!hasOffset || Quaternion.angleBetweenDeg(offset, targetOffset) > SNAP_DEG) {
            targetOffset.copyInto(offset)
            hasOffset = true
            return
        }
        val blend = 1f - exp(-dtSeconds.coerceIn(0f, 0.5f) / timeConstantSeconds)
        Quaternion.slerp(offset, targetOffset, blend, offset)
    }

    /**
     * Riktningen att visa, utifrån gyrosensorns senaste värde.
     * @return false om ingen kompassmätning har kommit än
     */
    fun fused(gyro: FloatArray, out: FloatArray): Boolean {
        if (!hasOffset) return false
        Quaternion.multiply(offset, gyro, out)
        return true
    }

    private companion object {
        const val SNAP_DEG = 60f
    }
}
