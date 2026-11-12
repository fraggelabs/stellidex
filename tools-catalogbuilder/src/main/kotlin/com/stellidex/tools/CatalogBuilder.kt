package com.stellidex.tools

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import com.stellidex.catalog.CatalogFormat
import com.stellidex.catalog.Constellation
import com.stellidex.catalog.StarCatalog
import java.io.File
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bygger appens datafiler från källfilerna i tools-catalogbuilder/data:
 *
 *   hipparcos_mag66.tsv            → stars.bin           (stjärnor till magnitud 6,5)
 *   stellarium_western_index.json  → constellations.bin  (linjer för de 88 stjärnbilderna)
 *   IAU-CSN.txt + names.csv        → names_en.tsv, names_sv.tsv
 *
 * Körs på datorn, aldrig i appen.
 */

/** Ljussvagaste stjärnan som tas med (plus alla stjärnor som behövs för stjärnbildslinjer). */
private const val MAGNITUDE_LIMIT = 6.5

/** Hipparcos-positionerna gäller år 1991,25. Vi flyttar fram dem med egenrörelsen till det här året. */
private const val TARGET_EPOCH = 2026.0
private const val HIPPARCOS_EPOCH = 1991.25

private const val LIGHT_YEARS_PER_PARSEC = 3.26156

private class RawStar(
    val hip: Int,
    val mag: Double,
    val raDeg: Double,
    val decDeg: Double,
    val bv: Double,
    val distanceLy: Double,
)

class NameRow(val id: String, val type: String, val english: String, val swedish: String, val status: String)

fun main(args: Array<String>) {
    require(args.size == 2) { "Användning: <källmapp> <målmapp för assets>" }
    val dataDir = File(args[0])
    val assetsDir = File(args[1]).apply { mkdirs() }

    val nameRows = parseNames(File(dataDir, "names.csv").readLines())

    // names.csv har IAU:s officiella skrivsätt ("TrA"); Stellarium skriver vissa annorlunda ("Tra").
    val officialAbbreviation = nameRows.filter { it.id.startsWith("con:") }
        .associate { it.id.removePrefix("con:").lowercase() to it.id.removePrefix("con:") }
    val constellations = parseConstellationLines(File(dataDir, "stellarium_western_index.json").readText())
        .mapKeys { (abbr, _) ->
            requireNotNull(officialAbbreviation[abbr.lowercase()]) { "Stjärnbilden $abbr saknas i names.csv" }
        }
    require(constellations.size == 88) { "Förväntade 88 stjärnbilder, fick ${constellations.size}" }
    val lineStars = constellations.values.flatMap { it.asIterable() }.toSet()

    val allStars = parseHipparcos(File(dataDir, "hipparcos_mag66.tsv").readLines())
    val stars = allStars
        .filter { it.mag <= MAGNITUDE_LIMIT || it.hip in lineStars }
        .sortedBy { it.mag }
    val starByHip = stars.associateBy { it.hip }

    val missing = lineStars.filter { it !in starByHip }
    require(missing.isEmpty()) { "Stjärnbildslinjer använder stjärnor som saknas i katalogen: $missing" }

    val catalog = StarCatalog(
        hip = IntArray(stars.size) { stars[it].hip },
        raDeg = FloatArray(stars.size) { stars[it].raDeg.toFloat() },
        decDeg = FloatArray(stars.size) { stars[it].decDeg.toFloat() },
        magnitude = FloatArray(stars.size) { stars[it].mag.toFloat() },
        colorIndexBV = FloatArray(stars.size) { stars[it].bv.toFloat() },
        distanceLightYears = FloatArray(stars.size) { stars[it].distanceLy.toFloat() },
    )
    File(assetsDir, "stars.bin").writeBytes(CatalogFormat.writeStars(catalog))

    val constellationList = constellations.entries.sortedBy { it.key }.map { (abbr, pairs) ->
        val (ra, dec) = centroid(pairs.toSet().map { starByHip.getValue(it) })
        Constellation(abbr, ra.toFloat(), dec.toFloat(), pairs)
    }
    File(assetsDir, "constellations.bin").writeBytes(CatalogFormat.writeConstellations(constellationList))

    val iauStarNames = parseIauStarNames(File(dataDir, "IAU-CSN.txt").readLines())
        .filterKeys { it in starByHip }
        .mapKeys { "hip:${it.key}" }

    // Engelska: IAU:s stjärnnamn + allt i names.csv. Svenska: samma, men svenskt namn vinner där det finns.
    val english = iauStarNames + nameRows.associate { it.id to it.english }
    val swedish = english + nameRows.filter { it.swedish.isNotBlank() }.associate { it.id to it.swedish }
    File(assetsDir, "names_en.tsv").writeBytes(CatalogFormat.writeNames(english.toSortedMap()))
    File(assetsDir, "names_sv.tsv").writeBytes(CatalogFormat.writeNames(swedish.toSortedMap()))

    // Stjärntyp (spektralklass, t.ex. "M2Ib") för stjärnor med namn – det är bara de som visas i appen.
    val namedHips = english.keys.filter { it.startsWith("hip:") }.map { it.removePrefix("hip:").toInt() }.toSet()
    val spectral = File(dataDir, "hipparcos_sptype.tsv").readLines().mapNotNull { line ->
        val cols = line.split('\t').map { it.trim() }
        val hip = cols.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
        val type = cols.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        if (hip in namedHips) "hip:$hip" to type else null
    }.toMap()
    File(assetsDir, "spectral.tsv").writeBytes(CatalogFormat.writeNames(spectral.toSortedMap()))

    // Orter: bygg om data/places.tsv från GeoNames om råfilerna finns, kopiera sedan till appen.
    val placesFile = File(dataDir, "places.tsv")
    if (PlacesBuilder.buildIfRawAvailable(File(dataDir.parentFile, "raw/geonames"), placesFile)) {
        println("Ortlistan byggd om från GeoNames")
    }
    placesFile.copyTo(File(assetsDir, "places.tsv"), overwrite = true)
    val placeCount = placesFile.useLines { lines -> lines.count { it.isNotEmpty() } }

    println("Klart: ${stars.size} stjärnor, ${constellationList.size} stjärnbilder, ${english.size} namn, $placeCount orter")
    println("Namn att granska: ${nameRows.count { it.status != "ok" }} av ${nameRows.size} rader i names.csv")
    println("Skrivet till: ${assetsDir.absolutePath}")
}

/** Läser VizieR-utdraget ur Hipparcos (tabbseparerat: HIP, Vmag, RA, Dec, parallax, pmRA, pmDec, B−V). */
private fun parseHipparcos(lines: List<String>): List<RawStar> {
    val years = TARGET_EPOCH - HIPPARCOS_EPOCH
    return lines.mapNotNull { line ->
        val cols = line.split('\t').map { it.trim() }
        val hip = cols.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null // hoppar över rubriker/kommentarer
        val mag = cols[1].toDoubleOrNull() ?: return@mapNotNull null
        val ra0 = cols[2].toDoubleOrNull() ?: return@mapNotNull null // några få stjärnor saknar position
        val dec0 = cols[3].toDoubleOrNull() ?: return@mapNotNull null
        val parallaxMas = cols[4].toDoubleOrNull()
        val pmRaMasPerYear = cols[5].toDoubleOrNull() ?: 0.0
        val pmDecMasPerYear = cols[6].toDoubleOrNull() ?: 0.0
        val bv = cols.getOrNull(7)?.toDoubleOrNull() ?: Double.NaN

        // Egenrörelse: pmRA är redan multiplicerad med cos(dec), så dela bort den för att få ändring i RA.
        val masToDeg = 1.0 / 3_600_000.0
        val dec = dec0 + pmDecMasPerYear * years * masToDeg
        val ra = (ra0 + pmRaMasPerYear * years * masToDeg / cos(dec0 * PI / 180) + 360.0) % 360.0

        // Avstånd ur parallax. Negativ eller pytteliten parallax = för osäkert för att visa.
        val distanceLy = if (parallaxMas != null && parallaxMas > 0.5) {
            1000.0 / parallaxMas * LIGHT_YEARS_PER_PARSEC
        } else {
            Double.NaN
        }
        RawStar(hip, mag, ra, dec, bv, distanceLy)
    }
}

/**
 * Läser stjärnbildslinjer ur Stellariums "western"-fil.
 * Varje linje är en kedja av Hipparcos-nummer [a, b, c] som här görs om till segment (a,b), (b,c).
 * @return IAU-förkortning → segmentpar
 */
fun parseConstellationLines(json: String): Map<String, IntArray> {
    val root = Json.parseToJsonElement(json).jsonObject
    return root.getValue("constellations").jsonArray.associate { element ->
        val obj = element.jsonObject
        val abbr = obj.getValue("iau").jsonPrimitive.content
        val pairs = ArrayList<Int>()
        obj["lines"]?.jsonArray?.forEach { polyline ->
            // En kedja kan börja med ett stilord ("thin"/"bold") – det hoppar vi över.
            val points = polyline.jsonArray.mapNotNull { it.jsonPrimitive.content.toIntOrNull() }
            for (i in 0 until points.size - 1) {
                pairs += points[i]
                pairs += points[i + 1]
            }
        }
        abbr to pairs.toIntArray()
    }
}

/** IAU:s officiella stjärnnamn. Kolumner separerade med blanksteg; HIP är kolumn 11, namnet kolumn 1. */
fun parseIauStarNames(lines: List<String>): Map<Int, String> {
    val result = HashMap<Int, String>()
    for (line in lines) {
        if (line.startsWith("#") || line.startsWith("$") || line.isBlank()) continue
        // Namnet (med diakritiska tecken) står i fast position: tecken 18–35.
        val name = line.substring(18, minOf(36, line.length)).trim()
        // HIP-numret hittas bakifrån via datumkolumnen (… HIP HD RA Dec DATUM) i stället för fasta
        // index, eftersom beteckningen ("HR 897", "HD 168746") innehåller olika många ord.
        val fields = line.trim().split(Regex("\\s+"))
        val dateIndex = fields.indexOfLast { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
        if (dateIndex < 4) continue
        val hip = fields[dateIndex - 4].toIntOrNull() ?: continue
        result[hip] = name
    }
    return result
}

fun parseNames(lines: List<String>): List<NameRow> =
    lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
        val cols = line.split(';')
        require(cols.size == 6) { "names.csv: raden ska ha 6 kolumner: $line" }
        NameRow(id = cols[0].trim(), type = cols[1].trim(), english = cols[2].trim(), swedish = cols[3].trim(), status = cols[5].trim())
    }

/** Mittpunkt på himlen för en grupp stjärnor (medelvärde av riktningsvektorer – klarar RA 0°/360°). */
private fun centroid(stars: List<RawStar>): Pair<Double, Double> {
    var x = 0.0
    var y = 0.0
    var z = 0.0
    for (s in stars) {
        val ra = s.raDeg * PI / 180
        val dec = s.decDeg * PI / 180
        x += cos(dec) * cos(ra)
        y += cos(dec) * sin(ra)
        z += sin(dec)
    }
    val length = sqrt(x * x + y * y + z * z)
    val ra = (atan2(y, x) * 180 / PI + 360.0) % 360.0
    val dec = asin(z / length) * 180 / PI
    return ra to dec
}
