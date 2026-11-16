package com.stellidex.astro

/** En synlig passage: satelliten är solbelyst, över horisonten och himlen är mörk hos observatören. */
data class SatellitePass(
    val startMillis: Long,
    val startAzimuthDeg: Double,
    val peakMillis: Long,
    val peakAltitudeDeg: Double,
    val peakAzimuthDeg: Double,
    val endMillis: Long,
    val endAzimuthDeg: Double,
) {
    val durationMillis: Long get() = endMillis - startMillis
}

/** Letar upp synliga passager för en satellit. */
object SatellitePasses {

    /**
     * Synliga passager mellan [fromMillis] och [toMillis] som når minst [minAltitudeDeg] grader.
     * Grovt steg en minut (bara när solen står under horisonten), sedan fem sekunder runt varje träff.
     */
    fun visible(
        satellite: Sgp4,
        location: GeoLocation,
        fromMillis: Long,
        toMillis: Long,
        minAltitudeDeg: Double = 10.0,
    ): List<SatellitePass> {
        val passes = ArrayList<SatellitePass>()
        var t = fromMillis
        var sunCheckedAt = Long.MIN_VALUE / 2
        var sunDown = false
        while (t < toMillis) {
            if (t - sunCheckedAt >= SUN_STEP) {
                sunCheckedAt = t
                sunDown = SkyCalculator.sunPosition(t, location).altitudeDeg < -3.0
            }
            if (sunDown) {
                val look = SatelliteSky.look(satellite, SatelliteSky.moment(t, location))
                if (look != null && look.visible && look.altitudeDeg >= minAltitudeDeg) {
                    val pass = refine(satellite, location, t, minAltitudeDeg)
                    if (pass != null) {
                        passes += pass
                        t = pass.endMillis
                    }
                }
            }
            t += COARSE_STEP
        }
        return passes
    }

    private fun refine(satellite: Sgp4, location: GeoLocation, around: Long, minAltitudeDeg: Double): SatellitePass? {
        fun lookAt(t: Long) = SatelliteSky.look(satellite, SatelliteSky.moment(t, location))
        fun seen(l: SatelliteLook?) = l != null && l.visible && l.altitudeDeg >= minAltitudeDeg
        var start = around
        var startLook = lookAt(start) ?: return null
        while (around - start < MAX_PASS) {
            val earlier = lookAt(start - FINE_STEP)
            if (earlier == null || !seen(earlier)) break
            start -= FINE_STEP
            startLook = earlier
        }
        var endMillis = start
        var endLook = startLook
        var peak = startLook
        var peakMillis = start
        var t = start
        while (t - start < MAX_PASS) {
            val l = lookAt(t)
            if (l == null || !seen(l)) break
            endMillis = t
            endLook = l
            if (l.altitudeDeg > peak.altitudeDeg) {
                peak = l
                peakMillis = t
            }
            t += FINE_STEP
        }
        return SatellitePass(start, startLook.azimuthDeg, peakMillis, peak.altitudeDeg, peak.azimuthDeg, endMillis, endLook.azimuthDeg)
    }

    private const val COARSE_STEP = 60_000L
    private const val FINE_STEP = 5_000L
    private const val SUN_STEP = 10 * 60_000L
    private const val MAX_PASS = 15 * 60_000L
}
