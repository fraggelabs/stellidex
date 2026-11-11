package com.stellidex.tools

import com.stellidex.catalog.Place
import com.stellidex.catalog.PlaceIndex
import java.io.File

/**
 * Bygger ortlistan (data/places.tsv) från GeoNames råfiler, om de finns i raw/geonames.
 * Råfilerna är stora och checkas inte in; places.tsv checkas in så att bygget fungerar utan dem.
 *
 * Ladda ner till tools-catalogbuilder/raw/geonames (från https://download.geonames.org/export/dump/):
 * cities15000.zip och cities1000.zip (packa upp), samt admin1CodesASCII.txt.
 *
 * Urval: alla orter i världen med minst 15 000 invånare, och i Norden alla med minst 1 000.
 */
object PlacesBuilder {

    private val NORDIC = setOf("SE", "NO", "DK", "FI", "IS", "AX")

    /** Orter med färre invånare än så här (utanför Norden) får inga alternativa namn – annars blir filen för stor. */
    private const val ALTERNATE_NAMES_MIN_POPULATION = 100_000

    fun buildIfRawAvailable(rawDir: File, output: File): Boolean {
        val big = File(rawDir, "cities15000.txt")
        val small = File(rawDir, "cities1000.txt")
        val admin = File(rawDir, "admin1CodesASCII.txt")
        if (!big.exists() || !small.exists() || !admin.exists()) return false

        // "SE.26" → "Stockholm"
        val regions = admin.readLines().mapNotNull { line ->
            val cols = line.split('\t')
            if (cols.size >= 2) cols[0] to cols[1] else null
        }.toMap()

        val byId = LinkedHashMap<String, Place>()
        fun read(file: File, accept: (country: String) -> Boolean) {
            file.forEachLine { line ->
                val c = line.split('\t')
                if (c.size < 15) return@forEachLine
                val id = c[0]
                val country = c[8]
                if (id in byId || !accept(country)) return@forEachLine
                val population = c[14].toIntOrNull() ?: 0
                val name = c[1]
                val keepAlternates = country in NORDIC || population >= ALTERNATE_NAMES_MIN_POPULATION
                byId[id] = Place(
                    name = name,
                    latitudeDeg = c[4].toDouble(),
                    longitudeDeg = c[5].toDouble(),
                    countryCode = country,
                    region = regions["$country.${c[10]}"]?.takeIf { it != name } ?: "",
                    population = population,
                    otherNames = if (keepAlternates) usefulAlternates(name, c[3]) else emptyList(),
                )
            }
        }
        read(big) { true }
        read(small) { it in NORDIC }

        output.writeBytes(PlaceIndex.format(byId.values.sortedByDescending { it.population }))
        return true
    }

    /**
     * GeoNames listar dussintals namn per ort, de flesta translittereringar. Vi behåller bara namn i
     * latinska bokstäver som börjar med versal (t.ex. "Göteborg", "Köpenhamn", "Rom") och som inte
     * bara är en variant av huvudnamnet med andra accenter. Förkortningar som "CPH" tas bort.
     */
    private fun usefulAlternates(name: String, alternates: String): List<String> {
        val nameKey = PlaceIndex.normalizeForSearch(name)
        // Apostrofer förekommer nästan bara i translittereringar ("Mal'mjo") – de tas bort.
        val latinName = Regex("^[\\p{IsLatin}][\\p{IsLatin} .-]{1,38}$")
        return alternates.split(',')
            .filter { alt -> alt.isNotEmpty() && alt[0].isUpperCase() && alt != alt.uppercase() && latinName.matches(alt) }
            .groupBy { PlaceIndex.normalizeForSearch(it) }
            .filterKeys { it != nameKey }
            // Av "Goteborg" och "Göteborg" behålls det med flest svenska/accenttecken, så att rätt stavning visas.
            .map { (_, variants) -> variants.maxBy { v -> v.count { it.code > 127 } } }
    }
}
