package ostie.core.search

import ostie.core.app.Numbers
import ostie.core.grid.LatLon
import ostie.core.grid.Mgrs
import ostie.core.grid.ShortRef
import ostie.core.grid.ShortRefResolver
import ostie.core.grid.UtmProjection
import kotlin.math.abs
import kotlin.math.roundToInt

/** Something with a name that can be searched: one of the user's points, later a place of the region. */
data class Place(
    val name: String,
    val position: LatLon,
)

/**
 * One search result. `distanceMeters` is measured from the centre of the view. `rank` orders kinds
 * of results from several names files (places before streets); lower comes first.
 */
data class Hit(
    val title: String,
    val position: LatLon,
    val distanceMeters: Double,
    val rank: Int = 0,
)

/**
 * Search and go to (F-21), offline. Reads, typed or pasted: full MGRS, the short reference near
 * the view ("47 12-7"), decimal latitude/longitude, degrees-minutes-seconds; then names.
 */
object Search {
    /**
     * Coordinates first, then the places whose name contains the text, nearest first.
     * A text that can be read in more than one way gives every reading: the user chooses.
     * An empty text lists every place.
     */
    fun find(
        query: String,
        near: LatLon,
        places: List<Place> = emptyList(),
    ): List<Hit> {
        val q = query.trim()
        val named =
            places
                .filter { it.name.contains(q, ignoreCase = true) }
                .map { hit(it.name, it.position, near) }
                .sortedBy { it.distanceMeters }
        return if (q.isEmpty()) named else coordinates(q, near) + named
    }

    /**
     * The results of the names file of each installed map (D-53) as one list: by rank, then nearest
     * first. A place found in two maps (same name, less than [SAME_PLACE_METERS] apart) is kept once,
     * from the map that comes first in `perMap`, which is the upper one.
     */
    fun merge(
        perMap: List<List<Hit>>,
        limit: Int,
    ): List<Hit> {
        val kept = mutableListOf<Hit>()
        for (hit in perMap.flatten()) {
            val twin =
                kept.any {
                    it.title.equals(hit.title, ignoreCase = true) &&
                        UtmProjection.distanceMeters(it.position, hit.position) < SAME_PLACE_METERS
                }
            if (!twin) kept += hit
        }
        return kept.sortedWith(compareBy({ it.rank }, { it.distanceMeters })).take(limit)
    }

    private const val SAME_PLACE_METERS = 1000.0

    /** "350 m", "4.2 km" (or "4,2 km", see [Numbers]), "128 km". */
    fun distanceText(meters: Double): String =
        when {
            meters < 1000 -> "${meters.roundToInt()} m"
            meters < 10_000 -> Numbers.mark("${(meters / 100).roundToInt() / 10.0} km")
            else -> "${(meters / 1000).roundToInt()} km"
        }

    private fun coordinates(
        q: String,
        near: LatLon,
    ): List<Hit> {
        val hits = mutableListOf<Hit>()
        runCatching { ShortRef.parse(q) }.getOrNull()?.let { ref ->
            ShortRefResolver.candidates(ref, near).forEach {
                hits += Hit("${it.mgrs.format(0)} ${ref.format()}", it.position, it.distanceMeters)
            }
        }
        runCatching { Mgrs.parse(q).let { hit(it.format(), it.toLatLon(), near) } }.getOrNull()?.let { hits += it }
        readLatLon(q)?.let { p ->
            val title = runCatching { Mgrs.from(p).format() }.getOrElse { "${p.lat}, ${p.lon}" }
            hits += hit(title, p, near)
        }
        return hits
    }

    private fun hit(
        title: String,
        position: LatLon,
        near: LatLon,
    ) = Hit(title, position, UtmProjection.distanceMeters(near, position))

    private val TOKEN = Regex("""-?\d+(?:\.\d+)?|[NSEWO]""")
    private val DECIMAL_COMMA = Regex("""(\d),(\d)""")
    private val ALL_COMMAS = Regex("""(-?\d+),(\d+),(-?\d+),(\d+)""")
    private const val PUNCTUATION = " \t,;:°º'’′\"″"

    /**
     * Latitude then longitude, as decimal degrees ("49.6116, 6.1319", "49,6116 6,1319"),
     * degrees-minutes or degrees-minutes-seconds ("49°36'42\"N 6°07'55\"E"), with or without
     * N/S/E/W letters (O, French for west, is read as W). `null` if the text is not a position.
     */
    fun readLatLon(text: String): LatLon? {
        val t = text.trim().uppercase()
        // "49,6116,6,1319": decimal commas and a comma between the two, no space to tell them apart.
        ALL_COMMAS.matchEntire(t)?.destructured?.let { (a, b, c, d) -> parse("$a.$b $c.$d")?.let { return it } }
        // "49,6116 6,1319": French decimal commas, when no dot says otherwise.
        if ('.' !in t && DECIMAL_COMMA.containsMatchIn(t)) {
            parse(DECIMAL_COMMA.replace(t, "$1.$2"))?.let { return it }
        }
        return parse(t)
    }

    private fun parse(t: String): LatLon? {
        if (!TOKEN.replace(t, "").all { it in PUNCTUATION }) return null
        val tokens = TOKEN.findAll(t).map { it.value }.toList()
        val letters = tokens.filter { it[0].isLetter() }
        val groups: List<List<String>> =
            when (letters.size) {
                0 -> {
                    if (tokens.size !in setOf(2, 4, 6)) return null
                    tokens.chunked(tokens.size / 2)
                }

                2 -> {
                    // Letters before ("N 49 36 E 6 7") or after ("49 36 N 6 7 E") their numbers.
                    val before = tokens.first()[0].isLetter()
                    if (before == tokens.last()[0].isLetter()) return null
                    val second = if (before) tokens.lastIndexOf(letters[1]) else tokens.indexOf(letters[0]) + 1
                    listOf(tokens.subList(0, second), tokens.subList(second, tokens.size))
                        .map { g -> g.filter { !it[0].isLetter() } }
                }

                else -> {
                    return null
                }
            }
        val values = groups.map { degrees(it) ?: return null }
        if (letters.isEmpty()) return runCatching { LatLon(values[0], values[1]) }.getOrNull()

        if (values.any { it < 0 } || letters.count { it in "NS" } != 1) return null
        val signed = values.zip(letters) { v, l -> if (l in "SWO") -v else v }
        val latFirst = letters[0] in "NS"
        return runCatching { LatLon(signed[if (latFirst) 0 else 1], signed[if (latFirst) 1 else 0]) }.getOrNull()
    }

    /** "49", "49 36.7" or "49 36 42" to decimal degrees. */
    private fun degrees(parts: List<String>): Double? {
        if (parts.size !in 1..3) return null
        val n = parts.map { it.toDouble() }
        if (n.drop(1).any { it < 0 || it >= 60 }) return null
        val magnitude = abs(n[0]) + n.getOrElse(1) { 0.0 } / 60 + n.getOrElse(2) { 0.0 } / 3600
        return if (parts[0].startsWith("-")) -magnitude else magnitude
    }
}
