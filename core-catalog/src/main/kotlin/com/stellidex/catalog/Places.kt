package com.stellidex.catalog

import java.text.Normalizer

/**
 * En ort man kan välja som observationsplats.
 *
 * @param region län, delstat eller motsvarande (kan vara tomt)
 * @param countryCode tvåbokstavskod, t.ex. "SE"
 * @param otherNames andra namn på orten, t.ex. "Göteborg" för Gothenburg eller "Köpenhamn" för Copenhagen
 */
class Place(
    val name: String,
    val latitudeDeg: Double,
    val longitudeDeg: Double,
    val countryCode: String,
    val region: String,
    val population: Int,
    val otherNames: List<String>,
)

/** En träff i ortsökningen. [displayName] är det namn som matchade, t.ex. "Göteborg". */
class PlaceMatch(val place: Place, val displayName: String)

/**
 * Ortlistan och sökningen i den. Ren Kotlin, så den kan testas på datorn.
 *
 * Filformat (places.tsv, UTF-8): en ort per rad,
 * `namn <TAB> latitud <TAB> longitud <TAB> landskod <TAB> region <TAB> invånare <TAB> andra|namn`.
 */
class PlaceIndex(val places: List<Place>) {

    /** Sökbara nycklar per ort: (normaliserat namn, namnet som ska visas). Huvudnamnet först. */
    private val keys: List<List<Pair<String, String>>> = places.map { place ->
        (listOf(place.name) + place.otherNames).map { normalizeForSearch(it) to it }
    }

    /**
     * Söker efter orter. Träffar där namnet börjar med söktexten kommer först, sedan där ett ord i
     * namnet börjar med den ("york" hittar "New York"). Inom varje grupp kommer orter i
     * [preferCountry] först (telefonens land), sedan större orter före mindre.
     */
    fun search(query: String, limit: Int = 25, preferCountry: String? = null): List<PlaceMatch> {
        val q = normalizeForSearch(query)
        if (q.isEmpty()) return emptyList()

        class Hit(val index: Int, val rank: Int, val display: String)
        val hits = ArrayList<Hit>()
        for (i in places.indices) {
            var bestRank = Int.MAX_VALUE
            var bestDisplay = ""
            for ((key, display) in keys[i]) {
                val rank = when {
                    key == q -> 1 // exakt träff räknas som början: större orter först ("malm" ger Malmö före Malm)
                    key.startsWith(q) -> 1
                    key.contains(" $q") || key.contains("-$q") -> 2
                    else -> continue
                }
                // Vid lika bra träff vinner huvudnamnet (det står först i listan).
                if (rank < bestRank) {
                    bestRank = rank
                    bestDisplay = display
                }
            }
            if (bestRank != Int.MAX_VALUE) hits += Hit(i, bestRank, bestDisplay)
        }
        return hits
            .sortedWith(
                compareBy<Hit> { it.rank }
                    .thenBy { if (preferCountry != null && places[it.index].countryCode.equals(preferCountry, ignoreCase = true)) 0 else 1 }
                    .thenByDescending { places[it.index].population },
            )
            .take(limit)
            .map { PlaceMatch(places[it.index], it.display) }
    }

    companion object {
        fun parse(bytes: ByteArray): PlaceIndex {
            val result = ArrayList<Place>(40_000)
            bytes.toString(Charsets.UTF_8).lineSequence().forEach { line ->
                if (line.isEmpty()) return@forEach
                val cols = line.split('\t')
                if (cols.size < 6) return@forEach
                result += Place(
                    name = cols[0],
                    latitudeDeg = cols[1].toDouble(),
                    longitudeDeg = cols[2].toDouble(),
                    countryCode = cols[3],
                    region = cols[4],
                    population = cols[5].toIntOrNull() ?: 0,
                    otherNames = cols.getOrNull(6)?.takeIf { it.isNotEmpty() }?.split('|') ?: emptyList(),
                )
            }
            return PlaceIndex(result)
        }

        fun format(places: List<Place>): ByteArray = buildString {
            for (p in places) {
                append(p.name).append('\t')
                append("%.4f".format(java.util.Locale.ROOT, p.latitudeDeg)).append('\t')
                append("%.4f".format(java.util.Locale.ROOT, p.longitudeDeg)).append('\t')
                append(p.countryCode).append('\t')
                append(p.region).append('\t')
                append(p.population).append('\t')
                append(p.otherNames.joinToString("|")).append('\n')
            }
        }.toByteArray(Charsets.UTF_8)

        /**
         * Gör söktext jämförbar: små bokstäver och inga accenter, så att "goteborg" hittar
         * "Göteborg" och "malmo" hittar "Malmö".
         */
        fun normalizeForSearch(text: String): String {
            val lower = text.trim().lowercase()
                .replace("ø", "o").replace("æ", "ae").replace("ß", "ss")
                .replace("ł", "l").replace("đ", "d").replace("ð", "d").replace("þ", "th")
            return Normalizer.normalize(lower, Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .replace(Regex("\\s+"), " ")
        }
    }
}
