package com.stellidex.render

/**
 * Himlens färger i ett tema (röd, grön, blå, 0–1): rakt upp, vid horisonten och stjärnbildernas
 * linjer. [whiteStars] gör alla stjärnor vita (temat där färg betyder sort).
 */
class SkyPalette(
    val zenith: FloatArray,
    val horizon: FloatArray,
    val line: FloatArray,
    val whiteStars: Boolean = false,
) {
    companion object {
        /** Skymning: violett, som appen alltid sett ut. */
        val DEFAULT = SkyPalette(
            zenith = floatArrayOf(0.047f, 0.047f, 0.141f), // #0C0C24
            horizon = floatArrayOf(0.184f, 0.176f, 0.400f), // #2F2D66
            line = floatArrayOf(0.663f, 0.651f, 0.910f), // #A9A6E8
        )
    }
}
