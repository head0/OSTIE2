package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.exp

/**
 * An MBTiles file made on a computer (Mobile Atlas Creator, QGIS, GDAL; C7b, D-54, ADR 0005): an
 * SQLite database whose `tiles` table holds one image per zoom, column and row, rows counted
 * from the south. The platform reads the database; this turns its rows into the table of a
 * PMTiles file, the one map format OSTIE draws (D-09). The file comes from outside: every number
 * is checked before it is used.
 */
object MbTiles {
    /** More tiles than this is refused before any is read: about 25 MB of table in memory. */
    const val MAX_TILES = 500_000

    enum class Problem {
        NOT_MBTILES,
        NO_TILES,
        VECTOR,
        UNKNOWN_TYPE,
        MIXED_TYPES,
        BAD_ZOOMS,
        BAD_BOUNDS,
        TOO_MANY,
        DAMAGED,
        NO_SPACE,
    }

    class Refused(
        val problem: Problem,
    ) : Exception(problem.name)

    private val MAGIC = "SQLite format 3".encodeToByteArray() + 0

    /** Whether a file starts like an SQLite database, the container of an MBTiles file. */
    fun isSqlite(start: ByteArray): Boolean = start.size >= MAGIC.size && MAGIC.indices.all { start[it] == MAGIC[it] }

    /** The PMTiles number of a tile given with its row from the south; `null` outside the world or the zooms. */
    fun tileId(
        z: Int,
        column: Int,
        row: Int,
    ): Long? {
        if (z !in 0..TileSource.MAX_ZOOM) return null
        val last = (1 shl z) - 1
        if (column !in 0..last || row !in 0..last) return null
        return Tile(z, column, last - row).id
    }

    /** The map's name from the file's metadata, cleaned; `null` when it has none worth showing. */
    fun name(raw: String?): String? =
        raw
            ?.filterNot { it.isISOControl() }
            ?.trim()
            ?.replace(Regex("\\s+"), " ")
            ?.take(SourceFile.MAX_NAME)
            ?.trim()
            ?.ifEmpty { null }

    /** Refuses a file before its tiles are read: none, or too many to hold their table in memory. */
    @Throws(Refused::class)
    fun checkCount(count: Long) {
        if (count <= 0) throw Refused(Problem.NO_TILES)
        if (count > MAX_TILES) throw Refused(Problem.TOO_MANY)
    }

    /** What a converted map is: its table in file order, and what its header says. */
    class Converted(
        val entries: List<Relief.Entry>,
        val tilesLength: Long,
        val tileType: Int,
        val minZoom: Int,
        val maxZoom: Int,
        val southWest: LatLon,
        val northEast: LatLon,
    )

    /** A [Converter], for Swift: `@Throws` lets a refusal reach it as an error instead of stopping the app. */
    @Throws(Refused::class)
    fun converter(format: String?): Converter = Converter(format)

    /**
     * Gathers the tiles of one file as the database gives them, in any order: [type] for each
     * image, then [add] with its length, the image itself being written by the caller right after
     * the previous one. [finish] gives the map. Throws [Refused] on the first thing wrong.
     */
    class Converter(
        format: String?,
    ) {
        init {
            // OSTIE's style draws its own kind of vector tiles only (formats/map-tiles.md), not these.
            if (format?.trim()?.lowercase() == "pbf") throw Refused(Problem.VECTOR)
        }

        private val entries = ArrayList<Relief.Entry>()
        private var offset = 0L
        private var tileType: Int? = null
        private var minZoom = Int.MAX_VALUE
        private var maxZoom = Int.MIN_VALUE

        // The extent of the tiles at the widest zoom, numbered from the north, for a file without bounds.
        private var west = 0
        private var east = 0
        private var north = 0
        private var south = 0

        /** Checks one image: PNG, JPEG or WebP, and the same kind as the others. */
        @Throws(Refused::class)
        fun type(image: ByteArray) {
            val type =
                PmtilesWriter.imageType(image)
                    ?: throw Refused(
                        if (image.size >= 2 &&
                            image[0] == 0x1F.toByte() &&
                            image[1] == 0x8B.toByte()
                        ) {
                            Problem.VECTOR
                        } else {
                            Problem.UNKNOWN_TYPE
                        },
                    )
            if (tileType != null && tileType != type) throw Refused(Problem.MIXED_TYPES)
            tileType = type
        }

        /** One tile of [length] bytes, its row counted from the south. */
        @Throws(Refused::class)
        fun add(
            z: Int,
            column: Int,
            row: Int,
            length: Int,
        ): Relief.Entry {
            if (z !in 0..TileSource.MAX_ZOOM) throw Refused(Problem.BAD_ZOOMS)
            val id = tileId(z, column, row) ?: throw Refused(Problem.BAD_BOUNDS)
            if (length <= 0) throw Refused(Problem.DAMAGED)
            val fromNorth = (1 shl z) - 1 - row
            if (z < minZoom) {
                minZoom = z
                west = column
                east = column
                north = fromNorth
                south = fromNorth
            } else if (z == minZoom) {
                west = minOf(west, column)
                east = maxOf(east, column)
                north = minOf(north, fromNorth)
                south = maxOf(south, fromNorth)
            }
            maxZoom = maxOf(maxZoom, z)
            return Relief.Entry(id, offset, length, 1).also {
                entries += it
                offset += length
            }
        }

        /** The map, with the area of [bounds] ("west,south,east,north" in degrees) or else of the tiles. */
        @Throws(Refused::class)
        fun finish(bounds: String?): Converted {
            if (entries.isEmpty()) throw Refused(Problem.NO_TILES)
            entries.sortBy { it.tileId }
            for (i in 1 until entries.size) {
                if (entries[i].tileId ==
                    entries[i - 1].tileId
                ) {
                    throw Refused(Problem.DAMAGED)
                }
            }
            val (southWest, northEast) = area(bounds)
            return Converted(
                entries,
                offset,
                tileType ?: PmtilesWriter.TILES_PNG,
                minZoom,
                maxZoom,
                southWest,
                northEast,
            )
        }

        private fun area(bounds: String?): Pair<LatLon, LatLon> {
            if (bounds.isNullOrBlank()) {
                val n = (1 shl minZoom).toDouble()
                return LatLon(lat((south + 1) / n), west / n * 360 - 180) to
                    LatLon(lat(north / n), (east + 1) / n * 360 - 180)
            }
            val d = bounds.split(",").map { it.trim().toDoubleOrNull() }
            if (d.size != 4 || d.any { it == null }) throw Refused(Problem.BAD_BOUNDS)
            val (w, s, e, n) = d.map { it!! }
            if (w < -180 || e > 180 || s < -90 || n > 90 || w >= e || s >= n) throw Refused(Problem.BAD_BOUNDS)
            return LatLon(s, w) to LatLon(n, e)
        }

        // Latitude of a line of tiles, given as a fraction of the world from the north (Web Mercator).
        private fun lat(fromNorth: Double): Double = atan(sinh(PI * (1 - 2 * fromNorth))) * 180 / PI

        private fun sinh(x: Double) = (exp(x) - exp(-x)) / 2
    }
}
