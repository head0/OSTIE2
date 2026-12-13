package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** D-19: altitudes read from a relief file, the same way on both phones. */
class ReliefReaderTest {
    private val same: (ByteArray) -> ByteArray = { it }
    private val luxembourg = LatLon(49.61, 6.13)

    // Each tile holds its own number; "decoding" it gives a flat tile at that altitude.
    private fun file(
        maxZoom: Int,
        count: Int,
    ): ByteArray {
        val entries = List(count) { Relief.Entry(it.toLong(), it * 8L, 8, 1) }
        val head =
            PmtilesWriter.head(
                entries,
                PmtilesWriter.TILES_PNG,
                0,
                maxZoom,
                LatLon(-80.0, -179.0),
                LatLon(80.0, 179.0),
                tilesLength = count * 8L,
                gzip = same,
            )
        val tiles = ByteArray(count * 8)
        repeat(count) { i -> repeat(8) { b -> tiles[i * 8 + b] = (i.toLong() ushr (8 * b)).toByte() } }
        return head + tiles
    }

    private fun decode(tile: ByteArray): FloatArray {
        val id = (0..7).fold(0L) { sum, b -> sum or ((tile[b].toLong() and 0xFF) shl (8 * b)) }
        return FloatArray(Relief.TILE_SIZE * Relief.TILE_SIZE) { id.toFloat() }
    }

    private fun open(
        bytes: ByteArray,
        size: Long = bytes.size.toLong(),
    ) = ReliefReader.open(
        size,
        { offset, length -> bytes.copyOfRange(offset.toInt(), offset.toInt() + length) },
        same,
        ::decode,
    )

    private fun tileOf(
        place: LatLon,
        zoom: Int,
    ): Long {
        val (x, y) = Relief.tilePosition(place, zoom)
        // Well inside its tile: the four pixels read around it are in the same one.
        assertTrue(x - floor(x) in 0.05..0.95 && y - floor(y) in 0.05..0.95)
        return Relief.tileId(zoom, floor(x).toInt(), floor(y).toInt())
    }

    @Test
    fun D19_theAltitudeIsReadFromTheTileUnderThePlace() {
        val relief = assertNotNull(open(file(4, 341)))
        assertEquals(tileOf(luxembourg, 4).toDouble(), relief.elevation(luxembourg))
    }

    @Test
    fun D19_tilesListedInLeafDirectoriesAreFoundToo() {
        val bytes = file(7, 20_000)
        assertTrue(Relief.header(bytes)!!.let { it.tileOffset > it.leafOffset }, "the file has leaf directories")
        val relief = assertNotNull(open(bytes))
        assertEquals(tileOf(luxembourg, 7).toDouble(), relief.elevation(luxembourg))
    }

    @Test
    fun D19_aProfileGoesFromOneEndToTheOther() {
        val relief = assertNotNull(open(file(4, 341)))
        val paris = LatLon(48.86, 2.35)
        val profile = assertNotNull(relief.profile(paris, luxembourg, 5))
        assertEquals(5, profile.size)
        assertEquals(relief.elevation(paris), profile.first())
        assertEquals(relief.elevation(luxembourg), profile.last())
    }

    @Test
    fun D19_noAltitudeWhereTheFileHasNoTile() {
        // Zoom 1 only: the tiles of zoom 2 to 4 are not in the file.
        val relief = assertNotNull(open(file(4, 5)))
        assertNull(relief.elevation(luxembourg))
        assertNull(relief.profile(LatLon(48.86, 2.35), luxembourg, 5))
    }

    @Test
    fun A11_aFileShorterThanItsDirectoriesSayGivesNoAltitudeRatherThanACrash() {
        val bytes = file(4, 341)
        // The file ends where its tiles should start: every tile lies past the end, refused before it is read.
        val relief = assertNotNull(open(bytes, size = Relief.header(bytes)!!.tileOffset))
        assertNull(relief.elevation(luxembourg))
        assertNull(open(ByteArray(10)), "not a relief file")
    }
}
