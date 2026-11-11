package com.stellidex.catalog

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogFormatTest {

    @Test
    fun `stjarnor overlever skrivning och lasning`() {
        val original = StarCatalog(
            hip = intArrayOf(32349, 11767),
            raDeg = floatArrayOf(101.287f, 37.95f),
            decDeg = floatArrayOf(-16.716f, 89.26f),
            magnitude = floatArrayOf(-1.44f, 1.97f),
            colorIndexBV = floatArrayOf(0.009f, Float.NaN),
            distanceLightYears = floatArrayOf(8.6f, 433f),
        )
        val copy = CatalogFormat.readStars(CatalogFormat.writeStars(original))

        assertArrayEquals(original.hip, copy.hip)
        assertArrayEquals(original.raDeg, copy.raDeg, 0f)
        assertArrayEquals(original.magnitude, copy.magnitude, 0f)
        assertTrue(copy.colorIndexBV[1].isNaN())
        assertEquals(1, copy.indexOfHip(11767))
        assertEquals(-1, copy.indexOfHip(1))
    }

    @Test
    fun `stjarnbilder overlever skrivning och lasning`() {
        val original = listOf(
            Constellation("Ori", 83.8f, -5.4f, intArrayOf(26727, 26311, 26311, 25930)),
            Constellation("UMa", 165f, 55f, intArrayOf()),
        )
        val copy = CatalogFormat.readConstellations(CatalogFormat.writeConstellations(original))

        assertEquals(2, copy.size)
        assertEquals("Ori", copy[0].abbreviation)
        assertEquals("con:Ori", copy[0].nameId)
        assertArrayEquals(original[0].lineHipPairs, copy[0].lineHipPairs)
        assertEquals(0, copy[1].lineHipPairs.size)
    }

    @Test
    fun `namn med svenska tecken overlever skrivning och lasning`() {
        val names = mapOf("con:Lib" to "Vågen", "hip:11767" to "Polstjärnan")
        assertEquals(names, CatalogFormat.readNames(CatalogFormat.writeNames(names)))
    }
}
