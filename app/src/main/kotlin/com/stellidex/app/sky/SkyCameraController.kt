package com.stellidex.app.sky

import com.stellidex.render.CameraController
import com.stellidex.render.FrameCamera
import com.stellidex.sensors.DeviceOrientationSource
import com.stellidex.sensors.OrientationSmoother
import com.stellidex.sensors.Quaternion
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bestämmer åt vilket håll vi tittar på himlen. Två lägen:
 *
 *  - Följ telefonen: riktningen kommer från sensorerna, utjämnas och korrigeras till sann norr.
 *  - Manuellt: användaren drar runt himlen med fingret.
 *
 * Allt anropas från UI-tråden ([onFrame] en gång per skärmuppdatering); fälten är @Volatile för att
 * grafiktråden och sensortråden också läser dem.
 */
class SkyCameraController(private val orientation: DeviceOrientationSource) : CameraController {

    @Volatile
    var followDevice: Boolean = orientation.isAvailable
        private set

    /** Synfält i grader längs skärmens kortaste sida. */
    @Volatile
    var fovDeg: Float = DEFAULT_FOV
        private set

    /** Missvisningen på platsen: grader som magnetisk norr ligger öster om sann norr. */
    @Volatile
    var declinationDeg: Float = 0f

    /** Användarens egen finjustering i sidled (två fingrar i sidled), i grader. */
    @Volatile
    var headingAdjustDeg: Float = 0f
        private set

    @Volatile
    private var manualAzimuthDeg = 180f

    @Volatile
    private var manualAltitudeDeg = 25f

    // Används bara i onFrame.
    private val smoother = OrientationSmoother()
    private val target = FloatArray(4)
    private val deviceToWorld = FloatArray(9)
    private var lastFrameNanos = 0L

    override fun onFrame(frameTimeNanos: Long, outWorldToEye: FloatArray): Float {
        val dt = if (lastFrameNanos == 0L) 0.016f else ((frameTimeNanos - lastFrameNanos) / 1e9f).coerceIn(0.001f, 0.1f)
        lastFrameNanos = frameTimeNanos

        if (followDevice && orientation.readAt(frameTimeNanos, target)) {
            Quaternion.toRotationMatrix(smoother.update(target, dt), deviceToWorld)
            deviceRotationToView(deviceToWorld, declinationDeg + headingAdjustDeg, outWorldToEye)
        } else {
            smoother.reset()
            lookAt(manualAzimuthDeg, manualAltitudeDeg, outWorldToEye)
        }
        return fovDeg
    }

    /** Tillbaka till att följa telefonens riktning. */
    fun follow() {
        if (orientation.isAvailable) followDevice = true
    }

    /** Dra runt himlen med ett finger. Första draget byter till manuellt läge, med start där vi tittar nu. */
    fun pan(dxPixels: Float, dyPixels: Float, frame: FrameCamera) {
        if (followDevice) {
            val forward = frame.forwardWorld()
            manualAzimuthDeg = Math.toDegrees(atan2(forward[0].toDouble(), forward[1].toDouble())).toFloat()
            manualAltitudeDeg = Math.toDegrees(asin(forward[2].coerceIn(-1f, 1f).toDouble())).toFloat()
            followDevice = false
        }
        val degreesPerPixel = 1f / frame.pixelsPerDegree
        val altitude = (manualAltitudeDeg + dyPixels * degreesPerPixel).coerceIn(-89f, 89f)
        // Nära zenit motsvarar en grad i sidled en större ändring i väderstreck.
        val azimuthScale = 1f / cos(Math.toRadians(altitude.toDouble())).toFloat().coerceAtLeast(0.2f)
        manualAzimuthDeg = (manualAzimuthDeg - dxPixels * degreesPerPixel * azimuthScale + 360f) % 360f
        manualAltitudeDeg = altitude
    }

    /** Två fingrar i sidled när vi följer telefonen: skjut kartan så att den stämmer med verkligheten. */
    fun adjustHeading(dxPixels: Float, frame: FrameCamera) {
        headingAdjustDeg = (headingAdjustDeg - dxPixels / frame.pixelsPerDegree).coerceIn(-MAX_HEADING_ADJUST, MAX_HEADING_ADJUST)
    }

    fun resetHeadingAdjust() {
        headingAdjustDeg = 0f
    }

    /** Nyp för att zooma. factor > 1 = zooma in. */
    fun zoom(factor: Float) {
        fovDeg = (fovDeg / factor).coerceIn(MIN_FOV, MAX_FOV)
    }

    companion object {
        const val DEFAULT_FOV = 50f
        const val MIN_FOV = 18f
        const val MAX_FOV = 70f
        private const val MAX_HEADING_ADJUST = 60f

        /**
         * Gör om sensorns vridning (bildens axlar → världen med MAGNETISK norr) till kamerans
         * vridning (världen med SANN norr → ögat).
         *
         * @param headingCorrectionDeg grader att lägga till väderstrecket (missvisning + finjustering)
         */
        internal fun deviceRotationToView(deviceToWorld: FloatArray, headingCorrectionDeg: Float, out: FloatArray) {
            // Att öka väderstrecket (som räknas medurs) = vrida runt upp-axeln åt negativt håll.
            val angle = -Math.toRadians(headingCorrectionDeg.toDouble())
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            val r = deviceToWorld
            // corrected = Rz(angle) · r, och ögats vridning är inversen = transponatet.
            // Därför skrivs raderna i "corrected" in som kolumner i out.
            for (col in 0..2) {
                out[col * 3] = c * r[col] - s * r[3 + col]
                out[col * 3 + 1] = s * r[col] + c * r[3 + col]
                out[col * 3 + 2] = r[6 + col]
            }
        }

        /** Kamerans vridning när man tittar mot ett visst väderstreck och en viss höjd, utan lutning. */
        internal fun lookAt(azimuthDeg: Float, altitudeDeg: Float, out: FloatArray) {
            val az = Math.toRadians(azimuthDeg.toDouble())
            val alt = Math.toRadians(altitudeDeg.toDouble())
            val fx = (sin(az) * cos(alt)).toFloat()
            val fy = (cos(az) * cos(alt)).toFloat()
            val fz = sin(alt).toFloat()
            val rx = cos(az).toFloat()
            val ry = -sin(az).toFloat()
            // uppåt i bilden = höger × framåt
            val ux = ry * fz
            val uy = -rx * fz
            val uz = rx * fy - ry * fx
            out[0] = rx; out[1] = ry; out[2] = 0f
            out[3] = ux; out[4] = uy; out[5] = uz
            out[6] = -fx; out[7] = -fy; out[8] = -fz
        }
    }
}
