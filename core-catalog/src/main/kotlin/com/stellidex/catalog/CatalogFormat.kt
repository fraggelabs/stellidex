package com.stellidex.catalog

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Appens binära filformat för katalogdata. Samma kod skriver filerna (tools-catalogbuilder)
 * och läser dem (appen), så de kan aldrig komma i otakt.
 *
 * Binärt i stället för t.ex. JSON eftersom det läses in på någon millisekund vid appstart.
 */
object CatalogFormat {
    private const val STARS_MAGIC = 0x53544152 // "STAR"
    private const val CONSTELLATIONS_MAGIC = 0x434F4E53 // "CONS"
    private const val VERSION = 1
    private const val HEADER_BYTES = 12
    private const val STAR_BYTES = 24

    fun writeStars(catalog: StarCatalog): ByteArray {
        val buffer = ByteBuffer.allocate(HEADER_BYTES + catalog.size * STAR_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(STARS_MAGIC).putInt(VERSION).putInt(catalog.size)
        for (i in 0 until catalog.size) {
            buffer.putInt(catalog.hip[i])
            buffer.putFloat(catalog.raDeg[i])
            buffer.putFloat(catalog.decDeg[i])
            buffer.putFloat(catalog.magnitude[i])
            buffer.putFloat(catalog.colorIndexBV[i])
            buffer.putFloat(catalog.distanceLightYears[i])
        }
        return buffer.array()
    }

    fun readStars(bytes: ByteArray): StarCatalog {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val count = readHeader(buffer, STARS_MAGIC, "stars.bin")
        require(buffer.remaining() == count * STAR_BYTES) { "stars.bin har fel längd" }
        val hip = IntArray(count)
        val ra = FloatArray(count)
        val dec = FloatArray(count)
        val mag = FloatArray(count)
        val bv = FloatArray(count)
        val dist = FloatArray(count)
        for (i in 0 until count) {
            hip[i] = buffer.getInt()
            ra[i] = buffer.getFloat()
            dec[i] = buffer.getFloat()
            mag[i] = buffer.getFloat()
            bv[i] = buffer.getFloat()
            dist[i] = buffer.getFloat()
        }
        return StarCatalog(hip, ra, dec, mag, bv, dist)
    }

    fun writeConstellations(constellations: List<Constellation>): ByteArray {
        val size = HEADER_BYTES + constellations.sumOf { 3 + 4 + 4 + 4 + it.lineHipPairs.size * 4 }
        val buffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(CONSTELLATIONS_MAGIC).putInt(VERSION).putInt(constellations.size)
        for (c in constellations) {
            val abbr = c.abbreviation.toByteArray(Charsets.US_ASCII)
            require(abbr.size == 3) { "Förkortningen ska vara tre tecken: ${c.abbreviation}" }
            require(c.lineHipPairs.size % 2 == 0) { "Linjer ska anges som par: ${c.abbreviation}" }
            buffer.put(abbr)
            buffer.putFloat(c.labelRaDeg)
            buffer.putFloat(c.labelDecDeg)
            buffer.putInt(c.lineHipPairs.size)
            c.lineHipPairs.forEach { buffer.putInt(it) }
        }
        return buffer.array()
    }

    fun readConstellations(bytes: ByteArray): List<Constellation> {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val count = readHeader(buffer, CONSTELLATIONS_MAGIC, "constellations.bin")
        return List(count) {
            val abbr = ByteArray(3).also { buffer.get(it) }.toString(Charsets.US_ASCII)
            val ra = buffer.getFloat()
            val dec = buffer.getFloat()
            val pairs = IntArray(buffer.getInt()) { buffer.getInt() }
            Constellation(abbr, ra, dec, pairs)
        }
    }

    /** Namnfil: en rad per objekt, "id<TAB>namn", UTF-8. */
    fun writeNames(names: Map<String, String>): ByteArray =
        names.entries.joinToString(separator = "\n", postfix = "\n") { "${it.key}\t${it.value}" }
            .toByteArray(Charsets.UTF_8)

    fun readNames(bytes: ByteArray): Map<String, String> {
        val result = HashMap<String, String>()
        bytes.toString(Charsets.UTF_8).lineSequence().forEach { line ->
            val tab = line.indexOf('\t')
            if (tab > 0) result[line.substring(0, tab)] = line.substring(tab + 1)
        }
        return result
    }

    private fun readHeader(buffer: ByteBuffer, expectedMagic: Int, fileName: String): Int {
        require(buffer.remaining() >= HEADER_BYTES) { "$fileName är för kort" }
        require(buffer.getInt() == expectedMagic) { "$fileName har fel filtyp" }
        val version = buffer.getInt()
        require(version == VERSION) { "$fileName har version $version, appen förväntar $VERSION" }
        return buffer.getInt()
    }
}
