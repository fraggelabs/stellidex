package com.stellidex.astro

/**
 * Fasta fakta om solsystemets kroppar, från NASA:s Planetary Fact Sheet
 * (nssdc.gsfc.nasa.gov/planetary/factsheet). Avrundade till det som är meningsfullt att visa.
 *
 * Antal månar ändras när nya upptäcks; [moonsAtLeast] anger därför "minst" för de stora planeterna.
 */
data class BodyFacts(
    val diameterKm: Double,
    /** Massa i jordmassor. */
    val massEarths: Double,
    /** Ett varv runt egen axel, i timmar (stjärndygn). Negativt = roterar baklänges. */
    val rotationHours: Double,
    /** Ett varv runt solen (för månen: runt jorden), i dygn. 0 = ej tillämpligt (solen). */
    val orbitDays: Double,
    val moons: Int,
    val moonsAtLeast: Boolean = false,
    /** Medeltemperatur vid ytan (för gasjättar: vid 1 bars tryck), i °C. */
    val meanTemperatureC: Int?,
    /** Axelns lutning i grader – används för att rita klotet rätt. */
    val axialTiltDeg: Double,
)

object SolarSystemFacts {
    val facts: Map<SolarBody, BodyFacts> = mapOf(
        SolarBody.SUN to BodyFacts(1_392_700.0, 333_000.0, 609.12, 0.0, 0, meanTemperatureC = 5_500, axialTiltDeg = 7.25),
        SolarBody.MOON to BodyFacts(3_475.0, 0.0123, 655.7, 27.3, 0, meanTemperatureC = null, axialTiltDeg = 6.7),
        SolarBody.MERCURY to BodyFacts(4_879.0, 0.055, 1_407.6, 88.0, 0, meanTemperatureC = 167, axialTiltDeg = 0.03),
        SolarBody.VENUS to BodyFacts(12_104.0, 0.815, -5_832.5, 224.7, 0, meanTemperatureC = 464, axialTiltDeg = 177.4),
        SolarBody.MARS to BodyFacts(6_792.0, 0.107, 24.6, 687.0, 2, meanTemperatureC = -65, axialTiltDeg = 25.2),
        SolarBody.JUPITER to BodyFacts(142_984.0, 317.8, 9.9, 4_331.0, 95, moonsAtLeast = true, meanTemperatureC = -110, axialTiltDeg = 3.1),
        SolarBody.SATURN to BodyFacts(120_536.0, 95.2, 10.7, 10_747.0, 270, moonsAtLeast = true, meanTemperatureC = -140, axialTiltDeg = 26.7),
        SolarBody.URANUS to BodyFacts(51_118.0, 14.5, -17.2, 30_589.0, 28, meanTemperatureC = -195, axialTiltDeg = 97.8),
        SolarBody.NEPTUNE to BodyFacts(49_528.0, 17.1, 16.1, 59_800.0, 16, meanTemperatureC = -200, axialTiltDeg = 28.3),
    )

    /** Solens ålder i miljarder år. */
    const val SUN_AGE_BILLION_YEARS = 4.6
}

/** Ljusets hastighet i km/s. */
const val SPEED_OF_LIGHT_KM_S = 299_792.458
