package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TileSourceTest {
    @Test
    fun F24_aSourceGivesTheAddressOfATile() {
        val source = TileSource("Example", "https://{s}.example.invalid/tiles/{z}/{x}/{y}.png")
        assertTrue(source.isValid)
        assertEquals("https://a.example.invalid/tiles/12/2109/1500.png", source.url(12, 2109, 1500))
        val query = TileSource("Query", "https://example.invalid/wmts?TILEMATRIX={z}&TILEROW={y}&TILECOL={x}")
        assertEquals("https://example.invalid/wmts?TILEMATRIX=7&TILEROW=46&TILECOL=66", query.url(7, 66, 46))
    }

    @Test
    fun F24_anAddressThatCannotWorkIsRefused() {
        assertFalse(TileSource("", "https://example.invalid/{z}/{x}/{y}.png").isValid)
        assertFalse(TileSource("No row", "https://example.invalid/{z}/{x}.png").isValid)
        assertFalse(TileSource("Not secure", "http://example.invalid/{z}/{x}/{y}.png").isValid)
    }

    @Test
    fun D101_aSavedSourceIsRenamedInPlaceUnderAFreeName() {
        val first = TileSource("Topo", "https://tiles.example.invalid/topo/{z}/{x}/{y}.png", 6, 16)
        val second = TileSource("Photo", "https://tiles.example.invalid/photo/{z}/{x}/{y}.jpg")
        val saved = listOf(first, second)
        // Its place, address and zooms stay.
        assertEquals(listOf(first.copy(name = "Topo 1:25k"), second), saved.renamed(first, "  Topo 1:25k "))
        assertEquals(saved, saved.renamed(first, "Topo"))
        assertNull(saved.renamed(first, " "))
        assertNull(saved.renamed(first, "Photo"))
    }

    @Test
    fun F25_anAreaListsItsTilesInFileOrder() {
        // Around Marseille: one tile at zoom 12, its four children at zoom 13.
        val area = TileArea(LatLon(43.28, 5.30), LatLon(43.32, 5.36), 12, 13)
        assertEquals(5L, area.count())
        val tiles = area.tiles()
        assertEquals(Tile(12, 2108, 1500), tiles.first())
        assertEquals(setOf(4216, 4217), tiles.drop(1).map { it.x }.toSet())
        assertEquals(setOf(3000, 3001), tiles.drop(1).map { it.y }.toSet())
        assertEquals(tiles.sortedBy { it.id }, tiles)
        assertEquals(area.count(), tiles.size.toLong())
    }

    @Test
    fun F25_aDirectoryComesBackAsItWasWritten() {
        val entries =
            listOf(
                Relief.Entry(5, 0, 100, 1),
                Relief.Entry(6, 100, 50, 1),
                Relief.Entry(20, 150, 70_000, 1),
                Relief.Entry(300_000_000_000, 9_000_000_000, 40, 0),
            )
        assertEquals(entries, Relief.directory(PmtilesWriter.directory(entries)))
        assertEquals(emptyList(), Relief.directory(PmtilesWriter.directory(emptyList())))
    }

    @Test
    fun F25_aHeaderIsReadBackByTheReaders() {
        val layout =
            PmtilesWriter.Layout(
                rootLength = 300,
                metadataLength = 22,
                leavesLength = 5_000,
                tilesLength = 6_000_000_000,
                tileCount = 1234,
                tileType = PmtilesWriter.TILES_JPEG,
                minZoom = 11,
                maxZoom = 16,
                southWest = LatLon(-33.95, -70.7),
                northEast = LatLon(-33.4, 18.5),
            )
        val bytes = PmtilesWriter.header(layout)
        val header = Relief.header(bytes)!!
        assertEquals(127L, header.rootOffset)
        assertEquals(300, header.rootLength)
        assertEquals(127L + 300 + 22, header.leafOffset)
        assertEquals(127L + 300 + 22 + 5_000, header.tileOffset)
        assertTrue(header.gzipDirectories)
        val info = MapFile.info(bytes)!!
        assertEquals(11 to 16, info.minZoom to info.maxZoom)
        assertEquals(LatLon(-33.95, -70.7), info.southWest)
        assertEquals(LatLon(-33.4, 18.5), info.northEast)
        assertFalse(info.vector)
    }

    @Test
    fun F25_theKindOfImageIsReadFromItsFirstBytes() {
        fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }
        assertEquals(PmtilesWriter.TILES_PNG, PmtilesWriter.imageType(bytes(0x89, 0x50, 0x4E, 0x47, 0x0D)))
        assertEquals(PmtilesWriter.TILES_JPEG, PmtilesWriter.imageType(bytes(0xFF, 0xD8, 0xFF)))
        assertEquals(PmtilesWriter.TILES_WEBP, PmtilesWriter.imageType("RIFFxxxxWEBP".encodeToByteArray()))
        assertNull(PmtilesWriter.imageType("<html>Not found".encodeToByteArray()))
        assertNull(PmtilesWriter.imageType(ByteArray(0)))
    }

    @Test
    fun C8_mapIsClusteredOnlyWhenItsTilesLieInTableOrder() {
        // In table order, one after the other: a cut where every tile came the first time.
        val inOrder = listOf(Relief.Entry(1, 0, 10, 1), Relief.Entry(2, 10, 5, 1), Relief.Entry(7, 15, 8, 1))
        assertTrue(PmtilesWriter.clustered(inOrder))
        assertTrue(PmtilesWriter.clustered(emptyList()))
        // Tile 2 was tried again (block A5): its bytes come last, after tile 7's.
        val retried = listOf(Relief.Entry(1, 0, 10, 1), Relief.Entry(2, 18, 5, 1), Relief.Entry(7, 10, 8, 1))
        assertFalse(PmtilesWriter.clustered(retried))
        // A gap between two tiles is not the order of the table either.
        assertFalse(PmtilesWriter.clustered(listOf(Relief.Entry(1, 0, 10, 1), Relief.Entry(2, 12, 5, 1))))
    }
}
