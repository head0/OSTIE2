package ostie.core.map

import ostie.core.grid.LatLon

/** What a map file says about itself in its header. */
data class MapInfo(
    val minZoom: Int,
    val maxZoom: Int,
    val southWest: LatLon,
    val northEast: LatLon,
    /** Vector tiles, drawn with OSTIE's own style; otherwise images, drawn as they are (F-24). */
    val vector: Boolean = true,
    /** Images in JPEG (photos); PNG and the other kinds are `false`. Tells an old cut of BD ORTHO from Plan IGN (D-104). */
    val jpeg: Boolean = false,
) {
    /**
     * The rectangle to frame the map on, south-west then north-east, the corners put back in order:
     * a map installed before block A2 may have them swapped, and the map library crashes on those
     * (audit, finding 1). `null` when they make no rectangle (one point or one line): centre on [centre].
     */
    val frame: Pair<LatLon, LatLon>?
        get() {
            val south = minOf(southWest.lat, northEast.lat)
            val north = maxOf(southWest.lat, northEast.lat)
            val west = minOf(southWest.lon, northEast.lon)
            val east = maxOf(southWest.lon, northEast.lon)
            return if (south < north && west < east) LatLon(south, west) to LatLon(north, east) else null
        }

    val centre: LatLon get() = LatLon((southWest.lat + northEast.lat) / 2, (southWest.lon + northEast.lon) / 2)
}

/** Why a file is not installed as a map (D-63, block A2). */
enum class MapFault {
    /** Not a PMTiles version 3 file at all. */
    NOT_PMTILES,

    /** Its north is south of its south, or its east west of its west: the map library crashes on it. */
    CORNERS,

    /** A part the header announces does not fit in the file: a copy that stopped, or a nonsense header. */
    CUT,

    /** The first table, which says where the tiles are, cannot be read or points outside the file. */
    TABLE,
}

/** OSTIE reads maps in one format only: PMTiles version 3 (D-09). */
object MapFile {
    /** Number of bytes [isPmtiles] needs from the start of a file. */
    const val HEADER_BYTES = 8

    /** Size of the full PMTiles v3 header, read by [info]. */
    const val FULL_HEADER_BYTES = 127

    private val MAGIC = "PMTiles".encodeToByteArray()
    private const val VERSION: Byte = 3
    private const val VECTOR_TILES = 1
    private const val JPEG_TILES = 3

    /**
     * True if `header` starts like a PMTiles version 3 file. Checked before copying a file the
     * user opened: Android offers OSTIE for any file of unknown type, so most will not be maps.
     */
    fun isPmtiles(header: ByteArray): Boolean =
        header.size >= HEADER_BYTES &&
            MAGIC.indices.all { header[it] == MAGIC[it] } &&
            header[MAGIC.size] == VERSION

    /**
     * Zoom range and area covered, read from the header, or `null` if this is not a PMTiles v3
     * header. Used to open the map on the area it covers. Layout: PMTiles v3 specification,
     * little-endian, coordinates in degrees × 10⁷.
     */
    fun info(header: ByteArray): MapInfo? {
        if (header.size < FULL_HEADER_BYTES || !isPmtiles(header)) return null

        fun degrees(offset: Int): Double = int32(header, offset) / 10_000_000.0
        return MapInfo(
            minZoom = header[100].toInt() and 0xFF,
            maxZoom = header[101].toInt() and 0xFF,
            southWest = LatLon(degrees(106).coerceIn(-90.0, 90.0), degrees(102).coerceIn(-180.0, 180.0)),
            northEast = LatLon(degrees(114).coerceIn(-90.0, 90.0), degrees(110).coerceIn(-180.0, 180.0)),
            vector = header[99].toInt() == VECTOR_TILES,
            jpeg = header[99].toInt() == JPEG_TILES,
        )
    }

    /**
     * What is wrong with a map file before it is installed, or `null` when it holds together (D-63,
     * audit findings 1 and 2): the header, the corners, the size of each part against the file, and
     * the first table. The map library reads the table itself and stops the whole app, beyond
     * reach, when it is rubbish. `read(offset, length)` gives bytes of the file, which is `size`
     * long; `gunzip` unpacks a table, the platform's job. Reads 127 bytes and at most 16 kB.
     */
    fun check(
        size: Long,
        read: (offset: Long, length: Int) -> ByteArray,
        gunzip: (ByteArray) -> ByteArray,
    ): MapFault? {
        val header = read(0, minOf(size, FULL_HEADER_BYTES.toLong()).toInt())
        if (!isPmtiles(header)) return MapFault.NOT_PMTILES
        if (header.size < FULL_HEADER_BYTES) return MapFault.CUT
        val info = info(header) ?: return MapFault.NOT_PMTILES
        if (info.southWest.lat > info.northEast.lat || info.southWest.lon > info.northEast.lon) return MapFault.CORNERS

        // Root table, metadata, leaf tables, tiles: where each starts and how long it is.
        val parts = listOf(8, 24, 40, 56).map { uint64(header, it) to uint64(header, it + 8) }
        if (parts.any { (offset, length) -> offset < 0 || length < 0 || offset > size - length }) return MapFault.CUT
        val (rootOffset, rootLength) = parts[0]
        if (rootLength == 0L || rootLength > PmtilesWriter.MAX_ROOT_BYTES) return MapFault.TABLE
        val entries =
            try {
                val packed = read(rootOffset, rootLength.toInt())
                when (header[97].toInt()) {
                    NOT_COMPRESSED -> Relief.directory(packed)
                    GZIP -> Relief.directory(gunzip(packed))
                    // Brotli and zstd: the map library cannot read them either.
                    else -> return MapFault.TABLE
                }
            } catch (e: Exception) {
                return MapFault.TABLE
            }
        val leaves = parts[2].second
        val tiles = parts[3].second
        var last = -1L
        for (e in entries) {
            val room = if (e.runLength == 0) leaves else tiles
            if (e.tileId <= last || e.length <= 0 || e.offset < 0 || e.offset > room - e.length) return MapFault.TABLE
            last = e.tileId
        }
        return if (entries.isEmpty()) MapFault.TABLE else null
    }

    /** What a file the user opened with OSTIE is, from its start (C7a, C7b): read [SourceFile.MAX_BYTES] + 1 bytes. */
    enum class Opened { SOURCE, MBTILES, MAP }

    /** A map source file is a small text file, an MBTiles file an SQLite database; anything else is tried as a map. */
    fun opened(start: ByteArray): Opened =
        when {
            SourceFile.looksLikeXml(start) -> Opened.SOURCE
            MbTiles.isSqlite(start) -> Opened.MBTILES
            else -> Opened.MAP
        }

    private const val NOT_COMPRESSED = 1
    private const val GZIP = 2

    private fun uint64(
        bytes: ByteArray,
        offset: Int,
    ): Long = (0..7).fold(0L) { sum, i -> sum or ((bytes[offset + i].toLong() and 0xFF) shl (8 * i)) }

    private fun int32(
        bytes: ByteArray,
        offset: Int,
    ): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
}
