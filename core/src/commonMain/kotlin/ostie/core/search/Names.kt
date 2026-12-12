package ostie.core.search

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToLong

/** What to look up in a names file: the full-text expression, and the house number if one was typed. */
data class NameQuery(
    val match: String,
    val houseNumber: String?,
)

/**
 * Places, streets and addresses of a region, searched by name (F-21). This is the part shared by
 * every platform: how a typed text becomes a lookup. Format: `docs/formats/names-file.md`.
 */
object Names {
    const val FORMAT = "ostie-names"
    const val VERSION = "1"

    // The same table as the tool that writes the file: both must cut a text into the same words.
    private val ACCENTS: Map<Char, String> =
        buildMap {
            fun all(
                letters: String,
                plain: String,
            ) = letters.forEach { put(it, plain) }
            all("àáâãäå", "a")
            all("èéêë", "e")
            all("ìíîï", "i")
            all("òóôõö", "o")
            all("ùúûü", "u")
            all("ýÿ", "y")
            all("ç", "c")
            all("ñ", "n")
            all("ß", "ss")
            all("œ", "oe")
            all("æ", "ae")
        }

    /** "Route de Peppange, à Bettembourg" → route, de, peppange, a, bettembourg. */
    fun words(text: String): List<String> {
        val plain =
            buildString {
                for (c in text.lowercase()) append(ACCENTS[c] ?: if (c in 'a'..'z' || c in '0'..'9') c else ' ')
            }
        return plain.split(' ').filter { it.isNotEmpty() }
    }

    /**
     * "31 route de peppange a bettembourg" → every word must start a word of the name (so a name
     * half typed is found), and 31 is the house number. `null` when there is nothing to look up.
     */
    fun query(text: String): NameQuery? {
        val all = words(text)
        // A number alone is not an address; one-letter words ("à", "l'") say nothing.
        val number = all.firstOrNull { it[0].isDigit() }.takeIf { all.size > 1 }
        val named = (if (number == null) all else all - number).filter { it.length > 1 }
        // Numbers alone are coordinates, not a name.
        if (named.none { it[0].isLetter() }) return null
        return NameQuery(named.joinToString(" ") { "$it*" }, number)
    }

    private const val MICRO = 1e6
    private const val STREET = 5

    /** What a names file's `meta` table is read with. */
    const val META_SQL = "SELECT key, value FROM meta"

    /** `true` for a version 1 names file. */
    fun readable(meta: Map<String, String>): Boolean = meta["format"] == FORMAT && meta["version"] == VERSION

    /**
     * Finds the [NameQuery.match] given as its one parameter: places first (cities, towns, villages…),
     * then streets; nearest first within each kind. Columns: id, kind, name, town, lat, lon.
     */
    fun findSql(
        near: LatLon,
        limit: Int,
    ): String {
        val lat = (near.lat * MICRO).roundToLong()
        val lon = (near.lon * MICRO).roundToLong()
        // A degree of longitude is shorter than one of latitude: weigh it, squared like the rest.
        val narrow = cos(near.lat * (PI / 180.0)).let { it * it }
        return "SELECT p.id, p.kind, p.name, p.town, p.lat, p.lon FROM words JOIN place p ON p.id = words.docid " +
            "WHERE words MATCH ? " +
            "ORDER BY p.kind, (p.lat - $lat) * (p.lat - $lat) + (p.lon - $lon) * (p.lon - $lon) * $narrow " +
            "LIMIT $limit"
    }

    /** The position of a house of `street`; its one parameter is the house number. Columns: lat, lon. */
    fun houseSql(street: Long): String = "SELECT lat, lon FROM house WHERE street = $street AND number = ?"

    /**
     * One row of [findSql] as a result. `house` reads [houseSql]: the house number typed, on a street,
     * moves the result to that house.
     */
    fun hit(
        query: NameQuery,
        id: Long,
        kind: Int,
        name: String,
        town: String?,
        latMicro: Long,
        lonMicro: Long,
        near: LatLon,
        house: (street: Long, number: String) -> LatLon?,
    ): Hit {
        var title = if (town.isNullOrEmpty()) name else "$name, $town"
        var position = LatLon(latMicro / MICRO, lonMicro / MICRO)
        // "Rue du 8 Mai 1945": that 8 is part of the name, not a house number.
        val number = query.houseNumber?.takeIf { kind == STREET && it !in words(name) }
        if (number != null) {
            house(id, number)?.let {
                title = "$number $title"
                position = it
            }
        }
        return Hit(title, position, UtmProjection.distanceMeters(near, position), rank = kind)
    }
}
