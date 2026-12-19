package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asinh
import kotlin.math.tan

/**
 * The relief file of a region (D-19): elevation tiles in a PMTiles version 3 file. This is the
 * part every platform shares: where a tile is in the file, and what its pixels mean. Reading the
 * file and decoding the images is the platform's job. Format: `docs/formats/relief-file.md`.
 */
object Relief {
    /** Pixels along one side of a tile. */
    const val TILE_SIZE = 256

    /** One line of a PMTiles directory. `runLength` 0 means `offset` points to a leaf directory. */
    data class Entry(
        val tileId: Long,
        val offset: Long,
        val length: Int,
        val runLength: Int,
    )

    /** Where things are in the file, from its 127-byte header. */
    data class Header(
        val rootOffset: Long,
        val rootLength: Int,
        val leafOffset: Long,
        val tileOffset: Long,
        val gzipDirectories: Boolean,
        val minZoom: Int,
        val maxZoom: Int,
    )

    /** `null` if these bytes are not a PMTiles version 3 header. */
    fun header(bytes: ByteArray): Header? {
        if (bytes.size < MapFile.FULL_HEADER_BYTES || !MapFile.isPmtiles(bytes)) return null

        fun uint64(offset: Int): Long =
            (0..7).fold(0L) { sum, i -> sum or ((bytes[offset + i].toLong() and 0xFF) shl (8 * i)) }
        return Header(
            rootOffset = uint64(8),
            rootLength = uint64(16).toInt(),
            leafOffset = uint64(40),
            tileOffset = uint64(56),
            gzipDirectories = bytes[97].toInt() == 2,
            minZoom = bytes[100].toInt() and 0xFF,
            maxZoom = bytes[101].toInt() and 0xFF,
        )
    }

    /** The number PMTiles gives a tile: zoom levels one after the other, each along a Hilbert curve. */
    fun tileId(
        z: Int,
        x: Int,
        y: Int,
    ): Long {
        var id = ((1L shl (2 * z)) - 1) / 3
        var tx = x
        var ty = y
        for (a in z - 1 downTo 0) {
            val s = 1 shl a
            val rx = s and tx
            val ry = s and ty
            id += ((3L * rx) xor ry.toLong()) shl a
            if (ry == 0) {
                if (rx != 0) {
                    tx = s - 1 - tx
                    ty = s - 1 - ty
                }
                val swap = tx
                tx = ty
                ty = swap
            }
        }
        return id
    }

    /**
     * Reads a directory, already decompressed: four columns of variable-length integers. Throws
     * on bytes that are not one (IllegalArgumentException, IndexOutOfBoundsException).
     */
    fun directory(bytes: ByteArray): List<Entry> {
        var at = 0

        fun varint(): Long {
            var value = 0L
            var shift = 0
            while (true) {
                val b = bytes[at++].toInt()
                value = value or ((b and 0x7F).toLong() shl shift)
                if (b and 0x80 == 0) return value
                shift += 7
            }
        }
        val count = varint().toInt()
        // Each line takes at least four bytes: a damaged count must not reserve memory (audit, finding 11).
        require(count in 0..bytes.size) { "a directory of $count lines in ${bytes.size} bytes" }
        val ids = LongArray(count)
        var last = 0L
        for (i in 0 until count) {
            last += varint()
            ids[i] = last
        }
        val runs = IntArray(count) { varint().toInt() }
        val lengths = IntArray(count) { varint().toInt() }
        val offsets = LongArray(count)
        for (i in 0 until count) {
            val v = varint()
            // 0 means "right after the previous one".
            offsets[i] = if (v == 0L && i > 0) offsets[i - 1] + lengths[i - 1] else v - 1
        }
        return List(count) { Entry(ids[it], offsets[it], lengths[it], runs[it]) }
    }

    /** The line of a directory that covers `tileId`: the tile itself, or the leaf directory to look in. */
    fun find(
        entries: List<Entry>,
        tileId: Long,
    ): Entry? {
        val index = entries.binarySearch { it.tileId.compareTo(tileId) }
        if (index >= 0) return entries[index]
        val before = entries.getOrNull(-index - 2) ?: return null
        return before.takeIf { it.runLength == 0 || tileId - it.tileId < it.runLength }
    }

    /** Where a place falls at zoom `z`, in tiles from the top-left of the world (Web Mercator). */
    fun tilePosition(
        p: LatLon,
        z: Int,
    ): Pair<Double, Double> {
        val n = (1 shl z).toDouble()
        val lat = p.lat.coerceIn(-MAX_LATITUDE, MAX_LATITUDE) * PI / 180
        return (p.lon + 180) / 360 * n to (1 - asinh(tan(lat)) / PI) / 2 * n
    }

    /** Altitude in metres of a pixel ("terrarium" encoding): red × 256 + green + blue / 256 − 32768. */
    fun meters(
        red: Int,
        green: Int,
        blue: Int,
    ): Double = red * 256 + green + blue / 256.0 - 32768

    private const val MAX_LATITUDE = 85.0511
}

/** What the ground does along a straight line (F-04, F-19): climb and line of sight. */
object Terrain {
    /** Height gained and lost, in metres. */
    data class Climb(
        val up: Double,
        val down: Double,
    )

    /** Can one end see the other? If not, how far from the start the ground first gets in the way. */
    data class Sight(
        val visible: Boolean,
        val blockedAtMeters: Double? = null,
    )

    /**
     * Height gain and loss along altitudes taken at regular steps. Changes smaller than
     * `threshold` are ignored: they are the grain of the data, not hills.
     */
    /** Height changes smaller than this are the grain of the data, not hills. */
    const val CLIMB_THRESHOLD = 5.0

    fun climb(
        elevations: List<Double>,
        threshold: Double = CLIMB_THRESHOLD,
    ): Climb {
        var up = 0.0
        var down = 0.0
        var reference = elevations.firstOrNull() ?: return Climb(0.0, 0.0)
        for (e in elevations) {
            val change = e - reference
            if (abs(change) < threshold) continue
            if (change > 0) up += change else down -= change
            reference = e
        }
        return Climb(up, down)
    }

    /**
     * Line of sight between the two ends of a line `lengthMeters` long, from altitudes taken at
     * regular steps. Both ends stand `eyeMeters` above the ground. The Earth's curve is counted,
     * with the usual allowance for the bending of light in air.
     */
    fun lineOfSight(
        elevations: List<Double>,
        lengthMeters: Double,
        eyeMeters: Double = EYE_METERS,
    ): Sight {
        if (elevations.size < 3) return Sight(true)
        val from = elevations.first() + eyeMeters
        val to = elevations.last() + eyeMeters
        val last = elevations.lastIndex
        for (i in 1 until last) {
            val along = lengthMeters * i / last
            val sight = from + (to - from) * i / last
            // Seen from the straight line between the two ends, the ground in between bulges up.
            val bulge = along * (lengthMeters - along) / (2 * EFFECTIVE_EARTH_RADIUS_M)
            if (elevations[i] + bulge > sight) return Sight(false, along)
        }
        return Sight(true)
    }

    /** Height of the eyes, and of what is looked at, above the ground. */
    const val EYE_METERS = 2.0

    // Mean radius of the Earth, enlarged for the standard refraction of light (coefficient 0.13).
    private const val EFFECTIVE_EARTH_RADIUS_M = 6_371_008.8 / (1 - 0.13)
}
