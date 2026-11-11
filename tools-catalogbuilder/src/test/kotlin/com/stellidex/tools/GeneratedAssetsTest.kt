package com.stellidex.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.stellidex.catalog.CatalogFormat
import java.io.File

/**
 * Kontrollerar de genererade datafilerna i app/src/main/assets – alltså det som faktiskt följer
 * med i appen. Kör catalogbuilder (Gradle-task "run") först om filerna saknas.
 */
class GeneratedAssetsTest {

    private val assets = File("../app/src/main/assets")
    private val stars = CatalogFormat.readStars(File(assets, "stars.bin").readBytes())
    private val constellations = CatalogFormat.readConstellations(File(assets, "constellations.bin").readBytes())
    private val english = CatalogFormat.readNames(File(assets, "names_en.tsv").readBytes())
    private val swedish = CatalogFormat.readNames(File(assets, "names_sv.tsv").readBytes())

    @Test
    fun `katalogen har rimligt antal stjarnor sorterade ljusast forst`() {
        assertTrue("antal: ${stars.size}", stars.size in 8500..9500)
        for (i in 1 until stars.size) {
            assertTrue(stars.magnitude[i - 1] <= stars.magnitude[i])
        }
    }

    @Test
    fun `Sirius ar ljusast och ligger pa ratt plats`() {
        assertEquals(32349, stars.hip[0])
        assertEquals(-1.44f, stars.magnitude[0], 0.01f)
        assertEquals(101.29f, stars.raDeg[0], 0.05f)
        assertEquals(-16.72f, stars.decDeg[0], 0.05f)
        assertEquals(8.6f, stars.distanceLightYears[0], 0.1f)
    }

    @Test
    fun `Polstjarnan ligger nara himmelspolen`() {
        val polaris = stars.indexOfHip(11767)
        assertTrue(polaris >= 0)
        assertTrue(stars.decDeg[polaris] > 89f)
    }

    @Test
    fun `alla 88 stjarnbilder finns och deras linjer pekar pa stjarnor i katalogen`() {
        assertEquals(88, constellations.size)
        assertEquals(88, constellations.map { it.abbreviation }.toSet().size)
        for (c in constellations) {
            assertTrue("${c.abbreviation} saknar linjer", c.lineHipPairs.isNotEmpty())
            for (hip in c.lineHipPairs) {
                assertTrue("${c.abbreviation}: HIP $hip saknas", stars.indexOfHip(hip) >= 0)
            }
        }
    }

    @Test
    fun `stjarnbildernas namnetiketter hamnar ratt pa himlen`() {
        val orion = constellations.first { it.abbreviation == "Ori" }
        assertEquals(84f, orion.labelRaDeg, 6f)
        assertEquals(1f, orion.labelDecDeg, 8f)
    }

    @Test
    fun `alla stjarnbilder har namn pa bada spraken`() {
        for (c in constellations) {
            assertTrue("engelskt namn saknas: ${c.nameId}", !english[c.nameId].isNullOrBlank())
            assertTrue("svenskt namn saknas: ${c.nameId}", !swedish[c.nameId].isNullOrBlank())
        }
    }

    @Test
    fun `svenska namn anvands dar de finns och engelska annars`() {
        assertEquals("Vågen", swedish["con:Lib"])
        assertEquals("Libra", english["con:Lib"])
        assertEquals("Karlavagnen", swedish["ast:big_dipper"])
        assertEquals("Polstjärnan", swedish["hip:11767"])
        assertEquals("Polaris", english["hip:11767"])
        // Stjärnor utan eget svenskt namn behåller det internationella.
        assertEquals("Vega", swedish["hip:91262"])
        assertEquals("Betelgeuse", english["hip:27989"])
        assertEquals(english.keys, swedish.keys)
    }

    @Test
    fun `inga dubbletter bland namnen inom samma objekttyp`() {
        for (names in listOf(english, swedish)) {
            val constellationNames = names.filterKeys { it.startsWith("con:") }.values
            assertEquals(constellationNames.size, constellationNames.toSet().size)
        }
    }

    @Test
    fun `namnlistan har ratt format och kanda statusvarden`() {
        val rows = parseNames(File("data/names.csv").readLines())
        assertEquals(rows.size, rows.map { it.id }.toSet().size)
        for (row in rows) {
            assertTrue("engelska saknas: ${row.id}", row.english.isNotBlank())
            assertTrue("okänd status: ${row.id}", row.status in setOf("ok", "granska", "osäker"))
        }
    }
}
