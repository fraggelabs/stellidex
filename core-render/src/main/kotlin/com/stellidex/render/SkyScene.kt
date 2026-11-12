package com.stellidex.render

/**
 * Det som ändras över tid på himlen. Appen bygger en ny scen ungefär en gång per sekund och
 * lämnar den till renderaren; stjärnorna själva ligger kvar på grafikkortet hela tiden.
 */
class SkyScene(
    /** Himlens vridning just nu: stjärnkatalogens koordinater → (öster, norr, upp). 3×3 radvis. */
    val equatorialToLocal: FloatArray,
    val sprites: List<SkySprite>,
    /** Riktningen till solen (katalogkoordinater) – behövs för att vrida månskäran rätt. */
    val sunDirection: FloatArray?,
)

/** Ett objekt som ritas som en egen liten bild: planet, sol, måne eller galax. */
class SkySprite(
    val kind: Kind,
    /** Enhetsvektor i stjärnkatalogens koordinater. */
    val direction: FloatArray,
    val magnitude: Float,
    /** Färg som (röd, grön, blå), 0–1. */
    val color: FloatArray,
    /** Verklig skenbar diameter i grader (används för sol, måne och galax). */
    val angularDiameterDeg: Float = 0f,
    /** Belyst andel 0–1 (månens fas). */
    val illuminatedFraction: Float = 1f,
) {
    enum class Kind(internal val shaderId: Int) { PLANET(0), SUN(1), MOON(2), GALAXY(3) }
}

/**
 * Ungefärlig färg för en stjärna utifrån färgindex B−V: blåvit (hett) → gulvit → orangeröd (svalt).
 * Färgen blandas till hälften med appens varmvita stjärnfärg (#EDE6D6), så att himlen håller ihop
 * men man ändå ser att Betelgeuse är orange och Rigel blåvit.
 */
internal fun starColor(bv: Float): FloatArray {
    val warmWhite = floatArrayOf(0.929f, 0.902f, 0.839f)
    if (bv.isNaN()) return warmWhite
    val x = bv.coerceIn(BV_STOPS.first(), BV_STOPS.last())
    var i = 0
    while (i < BV_STOPS.size - 2 && x > BV_STOPS[i + 1]) i++
    val t = (x - BV_STOPS[i]) / (BV_STOPS[i + 1] - BV_STOPS[i])
    val a = BV_COLORS[i]
    val b = BV_COLORS[i + 1]
    return FloatArray(3) { (a[it] + (b[it] - a[it]) * t) * 0.5f + warmWhite[it] * 0.5f }
}

private val BV_STOPS = floatArrayOf(-0.4f, 0.0f, 0.3f, 0.6f, 1.0f, 1.5f, 2.0f)
private val BV_COLORS = arrayOf(
    floatArrayOf(0.62f, 0.72f, 1.00f),
    floatArrayOf(0.80f, 0.86f, 1.00f),
    floatArrayOf(0.97f, 0.96f, 1.00f),
    floatArrayOf(1.00f, 0.95f, 0.86f),
    floatArrayOf(1.00f, 0.84f, 0.66f),
    floatArrayOf(1.00f, 0.72f, 0.48f),
    floatArrayOf(1.00f, 0.62f, 0.38f),
)
