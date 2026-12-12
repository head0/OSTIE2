package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.math.roundToLong

/**
 * The parts of a PMTiles version 3 file that OSTIE writes itself when it cuts an area out of a
 * map source (F-25): the header and the directories. Compressing a directory and writing the
 * file is the platform's job. Layout: the PMTiles v3 specification; [Relief] reads it back.
 */
object PmtilesWriter {
    /** Kind of tiles, as the header names them. */
    const val TILES_VECTOR = 1
    const val TILES_PNG = 2
    const val TILES_JPEG = 3
    const val TILES_WEBP = 4

    /** A root directory must fit in the first 16 kB of the file, header included. */
    const val MAX_ROOT_BYTES = 16_384 - MapFile.FULL_HEADER_BYTES

    /** Where each part of the file is, and what the file holds. Offsets from the start of the file. */
    data class Layout(
        val rootLength: Int,
        val metadataLength: Int,
        val leavesLength: Long,
        val tilesLength: Long,
        val tileCount: Long,
        val tileType: Int,
        val minZoom: Int,
        val maxZoom: Int,
        val southWest: LatLon,
        val northEast: LatLon,
        /** Whether the tiles lie in the order of the table, one after the other: see [clustered]. */
        val clustered: Boolean = true,
    )

    /** The image format of a tile, from its first bytes; `null` when it is not an image OSTIE knows. */
    fun imageType(tile: ByteArray): Int? =
        when {
            tile.startsWith(0x89, 'P'.code, 'N'.code, 'G'.code) -> TILES_PNG
            tile.startsWith(0xFF, 0xD8) -> TILES_JPEG
            tile.startsWith('R'.code, 'I'.code, 'F'.code, 'F'.code) -> TILES_WEBP
            else -> null
        }

    private fun ByteArray.startsWith(vararg bytes: Int): Boolean =
        size >= bytes.size && bytes.indices.all { this[it] == bytes[it].toByte() }

    /**
     * Whether tiles listed by [entries] (in tile order) lie in that order in the data, one after the
     * other: what the header's clustered flag promises. False after tiles were tried again (A5) or
     * when an import (C7b) read them in another order.
     */
    fun clustered(entries: List<Relief.Entry>): Boolean {
        var next = 0L
        for (entry in entries) {
            if (entry.offset != next) return false
            next += entry.length
        }
        return true
    }

    /** A directory, not yet compressed: the reverse of [Relief.directory]. Entries in tile order. */
    fun directory(entries: List<Relief.Entry>): ByteArray {
        val out = ArrayList<Byte>(entries.size * 6 + 8)

        fun varint(value: Long) {
            var rest = value
            while (rest >= 0x80) {
                out += ((rest and 0x7F) or 0x80).toByte()
                rest = rest ushr 7
            }
            out += rest.toByte()
        }
        varint(entries.size.toLong())
        var last = 0L
        for (e in entries) {
            varint(e.tileId - last)
            last = e.tileId
        }
        for (e in entries) varint(e.runLength.toLong())
        for (e in entries) varint(e.length.toLong())
        entries.forEachIndexed { i, e ->
            val previous = entries.getOrNull(i - 1)
            // 0 means "right after the previous one".
            varint(if (previous != null && e.offset == previous.offset + previous.length) 0 else e.offset + 1)
        }
        return out.toByteArray()
    }

    /**
     * The 127-byte header of a file laid out as: header, root directory, metadata, leaf
     * directories, tiles. Directories and metadata are gzip-compressed, tiles are stored as they are.
     */
    fun header(layout: Layout): ByteArray {
        val bytes = ByteArray(MapFile.FULL_HEADER_BYTES)
        "PMTiles".encodeToByteArray().copyInto(bytes)
        bytes[7] = 3

        fun uint64(
            offset: Int,
            value: Long,
        ) = repeat(8) { bytes[offset + it] = (value ushr (8 * it)).toByte() }

        fun degrees(
            offset: Int,
            value: Double,
        ) = repeat(4) { bytes[offset + it] = ((value * 10_000_000).roundToLong() ushr (8 * it)).toByte() }
        val rootOffset = MapFile.FULL_HEADER_BYTES.toLong()
        val metadataOffset = rootOffset + layout.rootLength
        val leavesOffset = metadataOffset + layout.metadataLength
        uint64(8, rootOffset)
        uint64(16, layout.rootLength.toLong())
        uint64(24, metadataOffset)
        uint64(32, layout.metadataLength.toLong())
        uint64(40, leavesOffset)
        uint64(48, layout.leavesLength)
        uint64(56, leavesOffset + layout.leavesLength)
        uint64(64, layout.tilesLength)
        // Tiles addressed, directory entries, different tile contents: one each, nothing is shared.
        uint64(72, layout.tileCount)
        uint64(80, layout.tileCount)
        uint64(88, layout.tileCount)
        bytes[96] = if (layout.clustered) 1 else 0 // tiles stored in directory order, or not
        bytes[97] = 2 // directories and metadata: gzip
        bytes[98] = 1 // tiles: not compressed again
        bytes[99] = layout.tileType.toByte()
        bytes[100] = layout.minZoom.toByte()
        bytes[101] = layout.maxZoom.toByte()
        degrees(102, layout.southWest.lon)
        degrees(106, layout.southWest.lat)
        degrees(110, layout.northEast.lon)
        degrees(114, layout.northEast.lat)
        bytes[118] = layout.minZoom.toByte()
        degrees(119, (layout.southWest.lon + layout.northEast.lon) / 2)
        degrees(123, (layout.southWest.lat + layout.northEast.lat) / 2)
        return bytes
    }

    /**
     * Everything of the file before its tiles: header, root directory, metadata and leaf directories.
     * [entries] (in file order) point into the tiles, [tilesLength] bytes written right after this.
     * `gzip` packs a directory, the platform's job. Used by a cut (F-25) and an import (C7b).
     */
    fun head(
        entries: List<Relief.Entry>,
        tileType: Int,
        minZoom: Int,
        maxZoom: Int,
        southWest: LatLon,
        northEast: LatLon,
        tilesLength: Long,
        gzip: (ByteArray) -> ByteArray,
    ): ByteArray {
        var root = gzip(directory(entries))
        var leaves = ByteArray(0)
        // Too many tiles for one directory at the head of the file: the root then lists smaller ones.
        if (root.size > MAX_ROOT_BYTES) {
            val packed = mutableListOf<ByteArray>()
            var offset = 0L
            val pointers =
                entries.chunked(LEAF_ENTRIES).map { chunk ->
                    val leaf = gzip(directory(chunk))
                    packed += leaf
                    Relief.Entry(chunk.first().tileId, offset, leaf.size, 0).also { offset += leaf.size }
                }
            leaves = packed.fold(ByteArray(0)) { all, leaf -> all + leaf }
            root = gzip(directory(pointers))
        }
        val metadata = gzip("{}".encodeToByteArray())
        val layout =
            Layout(
                rootLength = root.size,
                metadataLength = metadata.size,
                leavesLength = leaves.size.toLong(),
                tilesLength = tilesLength,
                tileCount = entries.size.toLong(),
                tileType = tileType,
                minZoom = minZoom,
                maxZoom = maxZoom,
                southWest = southWest,
                northEast = northEast,
                clustered = clustered(entries),
            )
        return header(layout) + root + metadata + leaves
    }

    private const val LEAF_ENTRIES = 4096
}
