package com.stellidex.astro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class PhotoToolsTest {

    private val stockholm = GeoLocation(latitudeDeg = 59.3293, longitudeDeg = 18.0686)

    private val catalog: List<DeepSkyObject> by lazy {
        // Samma fil som appen läser.
        val file = listOf("../app/src/main/assets/messier.tsv", "app/src/main/assets/messier.tsv").map(::File).first { it.exists() }
        DeepSkyCatalog.parse(file.readText())
    }

    @Test
    fun `katalogen har Messier-objekten utom dubbelstjarnan och asterismen`() {
        assertEquals(107, catalog.size)
        val m31 = catalog.first { it.id == "M31" }
        assertEquals(DeepSkyType.GALAXY, m31.type)
        assertEquals(10.68, m31.raDeg, 0.05)
        assertEquals(41.27, m31.decDeg, 0.05)
        assertTrue(catalog.none { it.id == "M40" || it.id == "M73" })
        // Avstånd finns för alla, i ljusår: M106 ligger 23,7 miljoner ljusår bort, Plejaderna drygt 400.
        assertTrue(catalog.none { it.distanceLightYears.isNaN() })
        assertEquals(23.7e6, catalog.first { it.id == "M106" }.distanceLightYears, 0.1e6)
        assertEquals(425.0, catalog.first { it.id == "M45" }.distanceLightYears, 30.0)
    }

    @Test
    fun `Andromedagalaxen star hogt en hostnatt i Stockholm, M7 kommer aldrig upp`() {
        val plan = NightPlanner.plan(LocalDate.of(2026, 10, 10), stockholm)
        val night = TargetPlanner.tonight(plan, stockholm, catalog)
        val m31 = night.targets.first { it.obj.id == "M31" }
        // Kulminerar på 90 − 59,3 + 41,3 ≈ 72°.
        assertEquals(72.0, m31.peakAltitudeDeg, 1.0)
        // Dec −34,8° på 59,3° N: högst ca −4°.
        assertTrue(night.targets.none { it.obj.id == "M7" })
        // Höga och ljusa först.
        assertTrue(night.targets.indexOf(m31) < 5)
    }

    @Test
    fun `NPF-regeln ger kanda varden`() {
        val ff24 = Exposure.preset("ff24")
        assertEquals(5.98, ff24.pixelPitchUm, 0.1)
        // 20 mm f/2.8 på 24 MP fullformat: (35·2,8 + 30·6,0)/20 ≈ 13,9 s.
        assertEquals(13, Exposure.stars(ff24, 20.0, 2.8).maxSeconds)
        // Längre brännvidd ger kortare tid.
        assertTrue(Exposure.stars(ff24, 50.0, 2.8).maxSeconds < 6)
    }

    @Test
    fun `manen kraver kortare tid ju mer den ar belyst`() {
        val full = Exposure.moon(1.0)
        val crescent = Exposure.moon(0.15)
        assertEquals(1.0 / 250, full.shutterSeconds, 1e-9)
        assertTrue(crescent.shutterSeconds > full.shutterSeconds * 4)
    }

    @Test
    fun `brannvidd som fyller bilden`() {
        val ff = Exposure.preset("ff24")
        // Andromedagalaxen (178′ ≈ 0,052 rad) fyller halva höjden (12 mm) vid ca 230 mm.
        assertEquals(231.0, Exposure.focalToFill(ff, 178.0)!!.toDouble(), 5.0)
    }

    @Test
    fun `manens manad har landskaps- och detaljnatter och nasta fullmane`() {
        val month = MoonPlanner.month(LocalDate.of(2026, 11, 15), stockholm)
        assertEquals(MoonPlanner.NIGHTS, month.nights.size)
        assertNotNull(month.nextFullMoonMillis)
        assertTrue(month.nights.any { it.landscapeMillis != null })
        assertTrue(month.nights.any { it.detail })
        // En landskapsnatt har alltid en minst halv måne.
        month.nights.filter { it.landscapeMillis != null }.forEach { assertTrue(it.illumination >= 0.5) }
        assertFalse(month.nights.first { it.illumination < 0.05 }.detail)
    }
}
