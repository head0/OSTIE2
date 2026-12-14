package ostie.core.map

import ostie.core.grid.LatLon

/**
 * A map source (F-24): a server of map images cut in tiles, given as an address with `{z}`, `{x}`
 * and `{y}` where the zoom, column and row of a tile go, as most map servers publish it. The user's
 * own, added by its address or a source file (D-24, D-29), or one of the [OpenSources] (D-103). The
 * zooms are those the source serves, when it says (a source file, C7a); a cut stays inside them.
 * [attribution] is what the provider asks to be shown with its images: kept with a cut and shown with it.
 */
data class TileSource(
    val name: String,
    val template: String,
    val minZoom: Int = 0,
    val maxZoom: Int = MAX_ZOOM,
    val attribution: String? = null,
) {
    /** The signature before D-103, for Swift, which does not see Kotlin's default arguments. */
    constructor(
        name: String,
        template: String,
        minZoom: Int,
        maxZoom: Int,
    ) : this(name, template, minZoom, maxZoom, null)

    /** A name, a secure address, and the three places a tile's numbers go. */
    val isValid: Boolean
        get() = name.isNotBlank() && template.startsWith("https://") && PLACES.all { it in template }

    /** The address of one tile. `{s}`, a server letter some addresses carry, becomes "a". */
    fun url(
        z: Int,
        x: Int,
        y: Int,
    ): String =
        template
            .replace("{z}", z.toString())
            .replace("{x}", x.toString())
            .replace("{y}", y.toString())
            .replace("{s}", "a")

    companion object {
        /** The most detailed zoom a source may claim: about 4 cm per point at the equator. */
        const val MAX_ZOOM = 22
        private val PLACES = listOf("{z}", "{x}", "{y}")
    }
}

/**
 * The saved sources with `source` named `name` (D-101), in its place in the list; `null` when the name is blank or
 * another source has it already: two sources of one name could not be told apart, and adding one replaces the other.
 */
fun List<TileSource>.renamed(
    source: TileSource,
    name: String,
): List<TileSource>? {
    val new = name.trim()
    if (new.isEmpty() || any { it != source && it.name == new }) return null
    return map { if (it == source) it.copy(name = new) else it }
}

/** One tile: zoom, column, row. */
data class Tile(
    val z: Int,
    val x: Int,
    val y: Int,
) {
    val id: Long get() = Relief.tileId(z, x, y)
}

/** An area to cut out of a source (F-25): a rectangle and the zooms wanted. */
data class TileArea(
    val southWest: LatLon,
    val northEast: LatLon,
    val minZoom: Int,
    val maxZoom: Int,
) {
    /** How many tiles the area takes: known at once, before anything is listed or downloaded. */
    fun count(): Long = (minZoom..maxZoom).sumOf { z -> columns(z).count().toLong() * rows(z).count() }

    /** Every tile of the area, in the order a PMTiles file stores them. */
    fun tiles(): List<Tile> =
        (minZoom..maxZoom)
            .flatMap { z -> columns(z).flatMap { x -> rows(z).map { y -> Tile(z, x, y) } } }
            .sortedBy { it.id }

    private fun columns(z: Int): IntRange = at(southWest, z).first..at(northEast, z).first

    // Rows are counted from the north.
    private fun rows(z: Int): IntRange = at(northEast, z).second..at(southWest, z).second

    private fun at(
        place: LatLon,
        z: Int,
    ): Pair<Int, Int> {
        val last = (1 shl z) - 1
        val (x, y) = Relief.tilePosition(place, z)
        return x.toInt().coerceIn(0, last) to y.toInt().coerceIn(0, last)
    }
}
