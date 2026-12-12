package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The start of a written PMTiles file (cut F-25, import C7b), on both phones: read back by the map check. */
class PmtilesHeadTest {
    // The check unpacks with the same function the writer packs with: no compression is needed to test the layout.
    private val same: (ByteArray) -> ByteArray = { it }

    private fun file(count: Int): ByteArray {
        val tile = byteArrayOf(1, 2, 3)
        val entries = List(count) { Relief.Entry(it.toLong(), it * 3L, 3, 1) }
        val head =
            PmtilesWriter.head(
                entries,
                PmtilesWriter.TILES_PNG,
                0,
                14,
                LatLon(49.4, 5.7),
                LatLon(50.2, 6.5),
                tilesLength = count * 3L,
                gzip = same,
            )
        return head + ByteArray(count * 3) { tile[it % 3] }
    }

    private fun check(bytes: ByteArray) =
        MapFile.check(
            bytes.size.toLong(),
            { offset, length -> bytes.copyOfRange(offset.toInt(), offset.toInt() + length) },
            same,
        )

    private fun leaves(bytes: ByteArray) = Relief.header(bytes)!!.let { it.tileOffset - it.leafOffset }

    @Test
    fun aFewTilesHoldTogetherWithTheirRootTable() {
        val bytes = file(10)
        assertNull(check(bytes))
        assertEquals(0L, leaves(bytes))
    }

    @Test
    fun manyTilesGoInLeafTablesAndStillHoldTogether() {
        val bytes = file(20_000)
        assertNull(check(bytes))
        assertEquals(true, leaves(bytes) > 0)
        val info = MapFile.info(bytes)!!
        assertEquals(listOf(0, 14), listOf(info.minZoom, info.maxZoom))
        assertEquals(false, info.vector)
    }

    @Test
    fun anOpenedFileIsToldApartByItsStart() {
        assertEquals(MapFile.Opened.SOURCE, MapFile.opened("  <customMapSource>".encodeToByteArray()))
        assertEquals(MapFile.Opened.MBTILES, MapFile.opened("SQLite format 3".encodeToByteArray() + byteArrayOf(0)))
        assertEquals(MapFile.Opened.MAP, MapFile.opened("PMTiles".encodeToByteArray() + byteArrayOf(3)))
        assertEquals(MapFile.Opened.MAP, MapFile.opened(ByteArray(0)))
    }
}
