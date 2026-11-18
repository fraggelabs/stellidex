package com.stellidex.render

/**
 * Himlens färger i ett tema (röd, grön, blå, 0–1): rakt upp, vid horisonten och stjärnbildernas
 * linjer. [whiteStars] gör alla stjärnor vita (temat där färg betyder sort).
 *
 * [horizonGlow] räknas fram: är himlen vid horisonten nästan svart (Svart hål, Neon, Kosmos) syns
 * inte den svarta trädlinjen mot den. Då läggs ett svagt sken i linjernas färg längs horisonten,
 * precis så starkt att himlen där når [MIN_HORIZON_LUMINANCE]. Ljusare teman får inget sken.
 */
class SkyPalette(
    val zenith: FloatArray,
    val horizon: FloatArray,
    val line: FloatArray,
    val whiteStars: Boolean = false,
) {
    val horizonGlow: FloatArray = glowFor(horizon, line)

    companion object {
        /** Minsta luminans (relativ, 0–1) på himlen vid horisonten; trädlinjen ligger runt 0,002. */
        const val MIN_HORIZON_LUMINANCE = 0.02f

        private fun linear(c: Float) = if (c <= 0.04045f) c / 12.92f else Math.pow((c + 0.055) / 1.055, 2.4).toFloat()

        private fun luminance(r: Float, g: Float, b: Float) =
            0.2126f * linear(r.coerceIn(0f, 1f)) + 0.7152f * linear(g.coerceIn(0f, 1f)) + 0.0722f * linear(b.coerceIn(0f, 1f))

        /** Skenet: linjefärgen gånger den andel som lyfter horisonten till minsta luminansen. */
        private fun glowFor(horizon: FloatArray, line: FloatArray): FloatArray {
            fun lifted(s: Float) = luminance(horizon[0] + line[0] * s, horizon[1] + line[1] * s, horizon[2] + line[2] * s)
            if (lifted(0f) >= MIN_HORIZON_LUMINANCE) return floatArrayOf(0f, 0f, 0f)
            var lo = 0f
            var hi = 1f
            repeat(20) {
                val mid = (lo + hi) / 2f
                if (lifted(mid) < MIN_HORIZON_LUMINANCE) lo = mid else hi = mid
            }
            return floatArrayOf(line[0] * hi, line[1] * hi, line[2] * hi)
        }

        /** Skymning: violett, som appen alltid sett ut. */
        val DEFAULT = SkyPalette(
            zenith = floatArrayOf(0.047f, 0.047f, 0.141f), // #0C0C24
            horizon = floatArrayOf(0.184f, 0.176f, 0.400f), // #2F2D66
            line = floatArrayOf(0.663f, 0.651f, 0.910f), // #A9A6E8
        )
    }
}
