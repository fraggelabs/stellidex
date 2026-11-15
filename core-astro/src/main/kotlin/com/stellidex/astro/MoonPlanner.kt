package com.stellidex.astro

import java.time.LocalDate
import kotlin.math.abs

/** Månen en natt, sedd med en fotografs ögon. */
data class MoonNight(
    val date: LocalDate,
    /** Belyst andel mitt i natten, 0–1. */
    val illumination: Double,
    /** Fasvinkel 0–360° (0 = ny, 180 = full). */
    val phaseDeg: Double,
    val riseMillis: Long?,
    val setMillis: Long?,
    /**
     * Månen går upp eller ner i skymningen eller gryningen (solen mellan −8° och +2°) och är minst
     * halv: då syns både landskapet och månen i samma bild. Tiden för passagen, annars null.
     */
    val landscapeMillis: Long?,
    /** Rising (true) eller nedgång (false) vid [landscapeMillis]. */
    val landscapeRising: Boolean,
    /** Månen runt halvmåne och uppe när det är mörkt: skuggkanten ger kratrarna relief. */
    val detail: Boolean,
)

data class MoonMonth(val nights: List<MoonNight>, val nextFullMoonMillis: Long?, val nextNewMoonMillis: Long?)

object MoonPlanner {

    const val NIGHTS = 30

    private const val LANDSCAPE_SUN_MIN = -8.0
    private const val LANDSCAPE_SUN_MAX = 2.0

    /** De kommande [NIGHTS] nätterna från [from], för platsen. */
    fun month(from: LocalDate, location: GeoLocation, nights: Int = NIGHTS): MoonMonth {
        val list = (0 until nights).map { night(NightPlanner.plan(from.plusDays(it.toLong()), location)) }
        val start = NightPlanner.plan(from, location).startMillis
        return MoonMonth(list, SkyCalculator.nextMoonPhase(180.0, start), SkyCalculator.nextMoonPhase(0.0, start))
    }

    fun night(plan: NightPlan): MoonNight {
        fun sunAt(t: Long) = plan.samples.minBy { abs(it.timeMillis - t) }.sunAltitudeDeg
        fun inTwilight(t: Long?) = t != null && sunAt(t) in LANDSCAPE_SUN_MIN..LANDSCAPE_SUN_MAX
        val bigEnough = plan.moonIllumination >= 0.5
        val (landscape, rising) = when {
            !bigEnough -> null to false
            inTwilight(plan.moonRiseMillis) -> plan.moonRiseMillis to true
            inTwilight(plan.moonSetMillis) -> plan.moonSetMillis to false
            else -> null to false
        }
        val half = plan.moonIllumination in 0.25..0.45 || plan.moonIllumination in 0.55..0.75
        val upInDark = plan.samples.any { it.moonUp && it.sunAltitudeDeg < -6.0 }
        return MoonNight(
            date = plan.date,
            illumination = plan.moonIllumination,
            phaseDeg = plan.moonPhaseDeg,
            riseMillis = plan.moonRiseMillis,
            setMillis = plan.moonSetMillis,
            landscapeMillis = landscape,
            landscapeRising = rising,
            detail = half && upInDark,
        )
    }
}
