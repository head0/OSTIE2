package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log2

/**
 * The relief file of a region map (D-19), read for its altitudes, the same way on both phones. The
 * platform gives the file's bytes (`read(offset, length)`, the file being `size` long), unpacks a
 * directory (`gunzip`) and decodes a tile's PNG into altitudes (`decode`, row by row, `null` if it
 * cannot). The hillshade is drawn by the map library from the same file. Format: `docs/formats/relief-file.md`.
 */
class ReliefReader private constructor(
    private val size: Long,
    private val read: (offset: Long, length: Int) -> ByteArray,
    private val gunzip: (ByteArray) -> ByteArray,
    private val decode: (ByteArray) -> FloatArray?,
    private val header: Relief.Header,
    private val root: List<Relief.Entry>,
) {
    private val leaves = HashMap<Long, List<Relief.Entry>>()

    // The tiles read last, decoded, the latest at the end: moving the crosshair or measuring stays within a few tiles.
    private val tiles = LinkedHashMap<Long, FloatArray?>()

    /** Altitude in metres at `place`, or `null` outside the file. */
    fun elevation(place: LatLon): Double? = elevation(place, header.maxZoom)

    private fun elevation(
        place: LatLon,
        zoom: Int,
    ): Double? {
        val (x, y) = Relief.tilePosition(place, zoom)
        // Between the centres of the four nearest pixels.
        val px = x * Relief.TILE_SIZE - 0.5
        val py = y * Relief.TILE_SIZE - 0.5
        val x0 = floor(px).toInt()
        val y0 = floor(py).toInt()
        val fx = px - x0
        val fy = py - y0
        val a = pixel(zoom, x0, y0) ?: return null
        val b = pixel(zoom, x0 + 1, y0) ?: return null
        val c = pixel(zoom, x0, y0 + 1) ?: return null
        val d = pixel(zoom, x0 + 1, y0 + 1) ?: return null
        return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy
    }

    /**
     * Altitudes at `samples` regular steps from `from` to `to`, or `null` if part of the line is
     * outside the file. A long line is read at a lower zoom, so it never needs many tiles.
     */
    fun profile(
        from: LatLon,
        to: LatLon,
        samples: Int,
    ): List<Double>? {
        val (ax, ay) = Relief.tilePosition(from, header.maxZoom)
        val (bx, by) = Relief.tilePosition(to, header.maxZoom)
        val tilesAcross = hypot(bx - ax, by - ay)
        val coarser = if (tilesAcross > MAX_TILES_ACROSS) log2(tilesAcross / MAX_TILES_ACROSS).toInt() + 1 else 0
        val zoom = (header.maxZoom - coarser).coerceAtLeast(header.minZoom)
        return List(samples) { i ->
            val t = i.toDouble() / (samples - 1)
            // shortcut: straight on the map rather than on the globe; the same within a region.
            val place = LatLon(from.lat + (to.lat - from.lat) * t, from.lon + (to.lon - from.lon) * t)
            elevation(place, zoom) ?: return null
        }
    }

    private fun pixel(
        zoom: Int,
        px: Int,
        py: Int,
    ): Float? {
        val size = Relief.TILE_SIZE
        val side = (1 shl zoom) * size
        if (py < 0 || py >= side) return null
        val wrapped = px.mod(side)
        val tile = tile(zoom, wrapped / size, py / size) ?: return null
        return tile[py % size * size + wrapped % size]
    }

    private fun tile(
        zoom: Int,
        x: Int,
        y: Int,
    ): FloatArray? {
        val id = Relief.tileId(zoom, x, y)
        if (tiles.containsKey(id)) {
            val kept = tiles.remove(id)
            tiles[id] = kept
            return kept
        }
        val decoded =
            try {
                read(id)?.let(decode)
            } catch (e: Exception) {
                // A damaged file or leaf directory: no altitude there rather than a crash (audit, finding 11).
                null
            }
        tiles[id] = decoded
        if (tiles.size > CACHED_TILES) tiles.remove(tiles.keys.first())
        return decoded
    }

    private fun read(tileId: Long): ByteArray? {
        var entry = Relief.find(root, tileId) ?: return null
        // shortcut: one level of leaf directories, what files of this size have; follow more if a file needs it.
        if (entry.runLength == 0) {
            val leaf =
                leaves.getOrPut(entry.offset) {
                    val packed = bounded(read, size, header.leafOffset + entry.offset, entry.length)
                    Relief.directory(inflate(packed, header.gzipDirectories, gunzip))
                }
            entry = Relief.find(leaf, tileId)?.takeIf { it.runLength > 0 } ?: return null
        }
        return bounded(read, size, header.tileOffset + entry.offset, entry.length)
    }

    companion object {
        private const val CACHED_TILES = 24
        private const val MAX_TILES_ACROSS = 4.0

        // A tile or a directory is a few hundred kB at most; more means a damaged file.
        private const val MAX_READ_BYTES = 4 shl 20

        /** `null` if the file is not a relief file this version reads. */
        fun open(
            size: Long,
            read: (offset: Long, length: Int) -> ByteArray,
            gunzip: (ByteArray) -> ByteArray,
            decode: (ByteArray) -> FloatArray?,
        ): ReliefReader? =
            try {
                Relief.header(bounded(read, size, 0, MapFile.FULL_HEADER_BYTES))?.let { header ->
                    val root = bounded(read, size, header.rootOffset, header.rootLength)
                    ReliefReader(
                        size,
                        read,
                        gunzip,
                        decode,
                        header,
                        Relief.directory(inflate(root, header.gzipDirectories, gunzip)),
                    )
                }
            } catch (e: Exception) {
                // A damaged directory: no relief rather than a crash.
                null
            }

        private fun bounded(
            read: (Long, Int) -> ByteArray,
            size: Long,
            offset: Long,
            length: Int,
        ): ByteArray {
            // Sizes come from the file: checked against it before any memory is taken (audit, finding 11).
            if (offset < 0 || length !in 0..MAX_READ_BYTES || offset > size - length) {
                throw IllegalStateException("$length bytes at $offset: outside the relief file")
            }
            val bytes = read(offset, length)
            if (bytes.size != length) throw IllegalStateException("$length bytes at $offset: the file ended")
            return bytes
        }

        private fun inflate(
            bytes: ByteArray,
            gzip: Boolean,
            gunzip: (ByteArray) -> ByteArray,
        ): ByteArray = if (gzip) gunzip(bytes) else bytes
    }
}
