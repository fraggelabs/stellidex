package com.stellidex.sensors

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Hur mycket vi litar på kompassriktningen just nu. */
enum class HeadingQuality { UNKNOWN, GOOD, FAIR, POOR }

/**
 * Läser telefonens riktning i rummet.
 *
 * Använder Androids "rotation vector": systemet slår ihop gyro (snabba rörelser), accelerometer
 * (vad som är nedåt) och magnetometer (var norr är) till en enda riktning. Resultatet är en vridning
 * från telefonens egna axlar till världen, där x = öster, y = MAGNETISK norr, z = upp.
 * Skillnaden mot sann norr (missvisningen) läggs på i efterhand, se [magneticDeclinationDeg].
 */
class DeviceOrientationSource(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val magnetometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    /** false om enheten saknar de sensorer som behövs – då får man panorera för hand. */
    val isAvailable: Boolean get() = rotationSensor != null

    private val _quality = MutableStateFlow(HeadingQuality.UNKNOWN)
    val quality: StateFlow<HeadingQuality> = _quality

    /**
     * Skärmens aktuella rotation (Surface.ROTATION_0/90/180/270). Måste hållas uppdaterad av UI:t.
     * Sensorns axlar sitter fast i enheten, inte i bilden: när skärminnehållet vrids måste vi vrida med.
     * Surfplattor har ofta liggande som "0", telefoner stående – men Android anger rotationen relativt
     * enhetens naturliga läge, så samma kod fungerar för båda.
     */
    @Volatile
    var displayRotation: Int = Surface.ROTATION_0

    @Volatile
    private var latest: FloatArray? = null

    private var magnetometerAccuracy = -1
    private var headingErrorDeg = Float.NaN

    private val rotationVector = FloatArray(4)
    private val deviceToWorld = FloatArray(9)
    private val remapped = FloatArray(9)

    fun start() {
        rotationSensor?.let { sensorManager.registerListener(this, it, SAMPLING_PERIOD_MICROS) }
        // Magnetometern lyssnar vi på bara för att få veta hur välkalibrerad den är.
        magnetometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        latest = null
    }

    /**
     * Kopierar senaste riktningen (kvaternion: bildens axlar → världen med magnetisk norr) till [out].
     * @return false om inget värde har kommit än
     */
    fun readLatest(out: FloatArray): Boolean {
        val value = latest ?: return false
        value.copyInto(out)
        return true
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return

        // Vissa enheter skickar fem värden; getRotationMatrixFromVector vill ha högst fyra.
        for (i in 0..3) rotationVector[i] = event.values.getOrElse(i) { 0f }
        SensorManager.getRotationMatrixFromVector(deviceToWorld, rotationVector)

        val matrix = when (displayRotation) {
            Surface.ROTATION_90 -> remap(SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X)
            Surface.ROTATION_180 -> remap(SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y)
            Surface.ROTATION_270 -> remap(SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X)
            else -> deviceToWorld
        }
        latest = Quaternion.fromRotationMatrix(matrix)

        // Femte värdet är systemets egen uppskattning av kompassfelet i radianer (−1 = okänt).
        val errorRad = event.values.getOrElse(4) { -1f }
        headingErrorDeg = if (errorRad >= 0f) Math.toDegrees(errorRad.toDouble()).toFloat() else Float.NaN
        updateQuality()
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
        if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
            magnetometerAccuracy = accuracy
            updateQuality()
        }
    }

    private fun remap(newX: Int, newY: Int): FloatArray {
        SensorManager.remapCoordinateSystem(deviceToWorld, newX, newY, remapped)
        return remapped
    }

    private fun updateQuality() {
        val error = headingErrorDeg
        _quality.value = when {
            magnetometerAccuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
                magnetometerAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW ||
                (!error.isNaN() && error > POOR_ERROR_DEG) -> HeadingQuality.POOR

            magnetometerAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM ||
                (!error.isNaN() && error > FAIR_ERROR_DEG) -> HeadingQuality.FAIR

            magnetometerAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_HIGH || !error.isNaN() -> HeadingQuality.GOOD
            else -> HeadingQuality.UNKNOWN
        }
    }

    companion object {
        /** 100 mätningar per sekund. (Över 200/s kräver en särskild behörighet.) */
        private const val SAMPLING_PERIOD_MICROS = 10_000
        private const val POOR_ERROR_DEG = 20f
        private const val FAIR_ERROR_DEG = 10f

        /**
         * Missvisningen: hur många grader öster om sann norr som kompassnålen pekar på den här platsen.
         * (Ca +7° i Stockholm 2026.) Räknas ut med Androids inbyggda modell av jordens magnetfält – offline.
         */
        fun magneticDeclinationDeg(latitudeDeg: Double, longitudeDeg: Double, heightMeters: Double, epochMillis: Long): Float =
            GeomagneticField(latitudeDeg.toFloat(), longitudeDeg.toFloat(), heightMeters.toFloat(), epochMillis).declination
    }
}
