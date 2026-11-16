package com.stellidex.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceIndexTest {

    private fun place(name: String, population: Int, vararg other: String, country: String = "SE") =
        Place(name, 59.0, 18.0, country, "", population, other.toList())

    private val index = PlaceIndex(
        listOf(
            place("Gothenburg", 608_000, "Göteborg", "Goteborg"),
            place("Malmö", 362_000),
            place("Stockholm", 1_515_000),
            place("Stora Höga", 2_000),
            place("Göta", 1_200),
            place("New York City", 8_000_000, "New York", country = "US"),
        ),
    )

    @Test
    fun `svenska tecken behover inte skrivas`() {
        assertEquals("Malmö", index.search("malmo").first().displayName)
    }

    @Test
    fun `andra namn hittas och visas som de skrevs`() {
        val hit = index.search("göteb").first()
        assertEquals("Gothenburg", hit.place.name)
        assertEquals("Göteborg", hit.displayName)
    }

    @Test
    fun `storre orter kommer forst vid lika bra traff`() {
        val names = index.search("göt").map { it.place.name }
        assertEquals(listOf("Gothenburg", "Göta"), names)
    }

    @Test
    fun `exakt traff slar storre ort med samma borjan`() {
        assertEquals("Göta", index.search("göta").first().place.name)
    }

    @Test
    fun `ett ord inne i namnet hittas`() {
        assertTrue(index.search("höga").any { it.place.name == "Stora Höga" })
        assertEquals("New York City", index.search("york").first().place.name)
    }

    @Test
    fun `orter i telefonens land kommer forst`() {
        val withAbroad = PlaceIndex(index.places + place("Malmesbury", 900_000, country = "ZA"))
        assertEquals("Malmesbury", withAbroad.search("malm").first().place.name)
        assertEquals("Malmö", withAbroad.search("malm", preferCountry = "SE").first().place.name)
    }

    @Test
    fun `tom sokning ger inga traffar`() {
        assertTrue(index.search("  ").isEmpty())
    }

    @Test
    fun `filformatet overlever skrivning och lasning`() {
        val copy = PlaceIndex.parse(PlaceIndex.format(index.places))
        assertEquals(index.places.size, copy.places.size)
        assertEquals(listOf("Göteborg", "Goteborg"), copy.places[0].otherNames)
        assertEquals(59.0, copy.places[0].latitudeDeg, 1e-9)
        assertTrue(copy.places[1].otherNames.isEmpty())
    }
}
