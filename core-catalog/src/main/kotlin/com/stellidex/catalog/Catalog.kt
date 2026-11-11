package com.stellidex.catalog

/**
 * Stjärnkatalogen i minnet. Kolumnvis lagring (en array per egenskap) i stället för ett objekt per
 * stjärna: snabbt att läsa in och kan skickas direkt till grafikkortet.
 *
 * Stjärnorna är sorterade ljusast först. Positioner är ICRS (≈ J2000-koordinater), i grader.
 */
class StarCatalog(
    /** Hipparcos-nummer – stjärnans id. */
    val hip: IntArray,
    val raDeg: FloatArray,
    val decDeg: FloatArray,
    /** Skenbar ljusstyrka (V-magnitud). Lägre = ljusare. */
    val magnitude: FloatArray,
    /** Färgindex B−V: ca −0,3 (blå) till 2 (röd). NaN om okänt. */
    val colorIndexBV: FloatArray,
    /** Avstånd i ljusår. NaN om okänt. */
    val distanceLightYears: FloatArray,
) {
    val size: Int get() = hip.size

    private val indexByHip: Map<Int, Int> by lazy {
        HashMap<Int, Int>(size * 2).also { map -> hip.forEachIndexed { i, h -> map[h] = i } }
    }

    /** Index för en stjärna utifrån Hipparcos-nummer, eller −1 om den inte finns i katalogen. */
    fun indexOfHip(hipNumber: Int): Int = indexByHip[hipNumber] ?: -1
}

/** En stjärnbild: IAU-förkortning (t.ex. "Ori"), var namnet ska ritas, och linjerna. */
class Constellation(
    val abbreviation: String,
    val labelRaDeg: Float,
    val labelDecDeg: Float,
    /** Linjesegment som par av Hipparcos-nummer: [från0, till0, från1, till1, …]. */
    val lineHipPairs: IntArray,
) {
    /** Id som används i namnlistan, t.ex. "con:Ori". */
    val nameId: String get() = "con:$abbreviation"
}
