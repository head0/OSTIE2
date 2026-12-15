package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MapLayerListTest {
    private val bdOrtho = LayerList.imagesKey("BD ORTHO")
    private val luxPhotos = LayerList.imagesKey("Orthophoto ACT")

    private fun drawn(f: String) = SourcedMap(StyleMap(f), "")

    private fun photo(
        f: String,
        source: String,
        sw: LatLon? = null,
        ne: LatLon? = null,
    ) = SourcedMap(StyleMap(f, vector = false, southWest = sw, northEast = ne), source)

    private fun keys(l: LayerList) = l.layers.map { it.key }

    private fun drawnAs(maps: List<StyleMap>) = maps.map { Triple(it.file, it.look.opacity, it.look.linesOnly) }

    @Test
    fun theOldViewIsCarriedOverToTheLayers() {
        val maps = listOf(drawn("lux"), photo("p1", bdOrtho), drawn("metz"))

        fun drawnIn(view: MapViewMode) = drawnAs(LayerList.fromView(view, 30).arranged(maps))
        // Lowest first, as the style draws them: the same as the four views before D-104.
        assertEquals(
            listOf(Triple("p1", 1.0, false), Triple("metz", 1.0, false), Triple("lux", 1.0, false)),
            drawnIn(MapViewMode.MAP),
        )
        assertEquals(
            listOf(Triple("metz", 1.0, false), Triple("lux", 1.0, false), Triple("p1", 1.0, false)),
            drawnIn(MapViewMode.PHOTO),
        )
        assertEquals(
            listOf(Triple("p1", 1.0, false), Triple("metz", 1.0, true), Triple("lux", 1.0, true)),
            drawnIn(MapViewMode.LINES_OVER_PHOTO),
        )
        assertEquals(
            listOf(Triple("metz", 1.0, false), Triple("lux", 1.0, false), Triple("p1", 0.3, false)),
            drawnIn(MapViewMode.SEE_THROUGH),
        )
        for (view in MapViewMode.entries) {
            assertEquals(
                arranged(maps.map { it.map }, view, 30).map { Triple(it.file, it.look.opacity, it.look.linesOnly) },
                drawnIn(view),
                "$view",
            )
        }
    }

    @Test
    fun theDrawnMapsAreOneLineAndEachSourceOfImagesOneLine() {
        val maps =
            listOf(photo("p2", bdOrtho), drawn("lux"), photo("p1", bdOrtho), photo("q", luxPhotos), drawn("metz"))
        val list = LayerList.fromView(MapViewMode.PHOTO, 50).withSources(listOf(bdOrtho, luxPhotos, bdOrtho))
        assertEquals(listOf(bdOrtho, luxPhotos, LayerList.ANCHOR, LayerList.MAP, LayerList.LINES), keys(list))
        // Within a line the maps keep the phone's order (top first: p2 above p1).
        assertEquals(listOf("metz", "lux", "q", "p1", "p2"), list.arranged(maps).map { it.file })
        // Map lines on top, shown: the same drawn maps again, as lines only.
        val lines = list.shown(LayerList.LINES, true).moved(setOf(bdOrtho, luxPhotos), 3, 0)
        assertEquals(LayerList.LINES, lines.layers.first().key)
        assertEquals(
            listOf("metz", "lux", "q", "p1", "p2", "metz", "lux"),
            lines.arranged(maps).map { it.file },
        )
        assertEquals(
            listOf(false, false, false, false, false, true, true),
            lines.arranged(maps).map { it.look.linesOnly },
        )
    }

    @Test
    fun aHiddenLineIsNotDrawnAndThePercentGoesBy10From10To100() {
        val maps = listOf(drawn("lux"), photo("p1", bdOrtho))
        val list = LayerList.fromView(MapViewMode.MAP, 50).withSources(listOf(bdOrtho))
        assertEquals(listOf("lux"), list.shown(bdOrtho, false).arranged(maps).map { it.file })
        var l = list
        repeat(3) { l = l.percent(LayerList.MAP, -1) }
        assertEquals(70, l.layers.first { it.key == LayerList.MAP }.percent)
        repeat(20) { l = l.percent(LayerList.MAP, -1) }
        assertEquals(10, l.layers.first { it.key == LayerList.MAP }.percent)
        repeat(20) { l = l.percent(LayerList.MAP, 1) }
        assertEquals(100, l.layers.first { it.key == LayerList.MAP }.percent)
        assertEquals(
            0.4,
            list
                .percent(LayerList.MAP, -6)
                .arranged(maps)
                .last()
                .look.opacity,
            1e-9,
        )
    }

    @Test
    fun aSourceOffTheScreenIsNotListedAndKeepsItsPlaceAndSettings() {
        val metz = photo("p1", bdOrtho, LatLon(48.9, 6.1), LatLon(49.0, 6.2))
        val lux = photo("q", luxPhotos, LatLon(49.5, 6.0), LatLon(49.7, 6.3))
        val maps = listOf(metz, lux, drawn("all"))
        assertEquals(setOf(luxPhotos), LayerList.onScreen(maps, LatLon(49.55, 6.1), LatLon(49.65, 6.2)))
        var list =
            LayerList
                .fromView(
                    MapViewMode.PHOTO,
                    50,
                ).withSources(listOf(bdOrtho, luxPhotos))
                .percent(bdOrtho, -2)
        // At Luxembourg: the Metz photos are not listed; Map is moved above the Luxembourg photos.
        val atLux = setOf(luxPhotos)
        assertEquals(listOf(luxPhotos, LayerList.MAP, LayerList.LINES), list.listed(atLux).map { it.key })
        list = list.moved(atLux, 1, 0)
        assertEquals(listOf(LayerList.MAP, luxPhotos, LayerList.LINES), list.listed(atLux).map { it.key })
        // Back at Metz: its photos come back first, at 80 %.
        val atMetz = setOf(bdOrtho)
        assertEquals(listOf(bdOrtho, LayerList.MAP, LayerList.LINES), list.listed(atMetz).map { it.key })
        assertEquals(80, list.listed(atMetz).first().percent)
    }

    @Test
    fun theListIsKeptAsTextAndABadTextGivesNothing() {
        val list =
            LayerList
                .fromView(
                    MapViewMode.LINES_OVER_PHOTO,
                    50,
                ).withSources(listOf(bdOrtho))
                .percent(bdOrtho, -3)
        assertEquals(list, LayerList.decode(list.encode()))
        assertNull(LayerList.decode(null))
        assertNull(LayerList.decode(""))
        assertNull(LayerList.decode("map\t1\t100\nlines\t0"))
        assertNull(LayerList.decode("map\t1\t100\nlines\t0\t100"))
    }

    @Test
    fun volumeDownGoesMapThenPhotosThenMapLines() {
        val on = setOf(bdOrtho)
        val map = LayerList.fromView(MapViewMode.MAP, 50).withSources(listOf(bdOrtho))
        val photos = map.next(on)!!
        assertEquals(bdOrtho, photos.listed(on).first { it.shown }.key)
        val lines = photos.next(on)!!
        assertEquals(listOf(LayerList.LINES, bdOrtho), lines.listed(on).filter { it.shown }.map { it.key })
        assertEquals(
            LayerList.MAP,
            lines
                .next(on)!!
                .listed(on)
                .first { it.shown }
                .key,
        )
        assertNull(map.next(emptySet()))
    }
}

class OldCutLineTest {
    @Test
    fun aCutMadeBeforeItsSourceWasKeptGoesOnTheLineOfItsOpenSource() {
        val ign = "IGN – Géoplateforme"
        val old = InstalledMap("region-1", "Dec 14, 2026 7:52 PM", attribution = ign)
        assertEquals(LayerList.imagesKey("BD ORTHO"), old.imagesKey(jpeg = true))
        assertEquals(LayerList.imagesKey("Plan IGN"), old.imagesKey(jpeg = false))
        assertEquals(
            LayerList.imagesKey("Orthophoto ACT"),
            InstalledMap("region-2", "x", attribution = "ACT – geoportail.lu").imagesKey(jpeg = true),
        )
        // A new cut keeps its source; an imported file, with neither, is a line of its own.
        assertEquals(
            LayerList.imagesKey("Mine"),
            InstalledMap("region-3", "x", attribution = ign, source = "Mine").imagesKey(true),
        )
        assertEquals(LayerList.imagesKey("region-4"), InstalledMap("region-4", "file.mbtiles").imagesKey(true))
    }
}
