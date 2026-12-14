package ostie.core.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Block I3 (D-64 points 5 to 7, D-72): one chosen view for all the maps, and the Map panel; moved from Android. */
class MapViewsTest {
    // Top first, as the maps are listed: a drawn map, a photo, another drawn map.
    private val drawnPhotoDrawn = listOf(true, false, true)

    @Test
    fun theFourViewsInOrder() {
        assertEquals(
            listOf("MAP", "PHOTO", "LINES_OVER_PHOTO", "SEE_THROUGH"),
            MapViewMode.entries.map { it.name },
        )
    }

    @Test
    fun theStyleMapsLowestFirstWithTheLookOfTheView() {
        val maps = listOf(StyleMap("drawn-top"), StyleMap("photo", vector = false), StyleMap("drawn-low"))
        val out = arranged(maps, MapViewMode.SEE_THROUGH, 30)
        assertEquals(listOf("drawn-low", "drawn-top", "photo"), out.map { it.file })
        assertEquals(listOf(MapLook(), MapLook(), MapLook(opacity = 0.3)), out.map { it.look })
    }

    @Test
    fun theKeptViewIsReadByItsNameAndAnUnknownOneIsTheMap() {
        assertEquals(MapViewMode.SEE_THROUGH, MapViewMode.stored("SEE_THROUGH\n"))
        assertEquals(MapViewMode.MAP, MapViewMode.stored(null))
        assertEquals(MapViewMode.MAP, MapViewMode.stored("SOMETHING"))
    }

    @Test
    fun thePhotoPercentGoesBy10From10To90() {
        assertEquals(60, PhotoPercent.pressed(50))
        assertEquals(10, PhotoPercent.pressed(90))
        assertEquals(40, PhotoPercent.by(50, -1))
        assertEquals(10, PhotoPercent.by(10, -1))
        assertEquals(90, PhotoPercent.by(90, 1))
    }

    @Test
    fun mapView_theDrawnMapsOverThePhotos() {
        // Lowest first: the photo, then the two drawn maps, the first of the list on top.
        assertEquals(
            listOf(1 to MapLook(), 2 to MapLook(), 0 to MapLook()),
            arrange(drawnPhotoDrawn, MapViewMode.MAP, 50),
        )
    }

    @Test
    fun photoView_thePhotosOverTheDrawnMaps() {
        assertEquals(
            listOf(2 to MapLook(), 0 to MapLook(), 1 to MapLook()),
            arrange(drawnPhotoDrawn, MapViewMode.PHOTO, 50),
        )
    }

    @Test
    fun linesOverPhoto_theDrawnMapsAsLinesOnlyOverThePhotos() {
        val lines = MapLook(linesOnly = true)
        assertEquals(
            listOf(1 to MapLook(), 2 to lines, 0 to lines),
            arrange(drawnPhotoDrawn, MapViewMode.LINES_OVER_PHOTO, 50),
        )
    }

    @Test
    fun seeThroughPhoto_thePhotosOverTheDrawnMapsAtTheChosenPercent() {
        assertEquals(
            listOf(2 to MapLook(), 0 to MapLook(), 1 to MapLook(opacity = 0.3)),
            arrange(drawnPhotoDrawn, MapViewMode.SEE_THROUGH, 30),
        )
    }

    @Test
    fun withoutAPhotoEveryViewIsTheMap() {
        for (mode in MapViewMode.entries) {
            assertEquals(listOf(1 to MapLook(), 0 to MapLook()), arrange(listOf(true, true), mode, 50))
        }
    }

    @Test
    fun volumeDownGoesRoundTheViewsOnlyWithAPhoto() {
        assertEquals(MapViewMode.PHOTO, nextView(MapViewMode.MAP, hasPhoto = true))
        assertEquals(MapViewMode.MAP, nextView(MapViewMode.SEE_THROUGH, hasPhoto = true))
        assertNull(nextView(MapViewMode.MAP, hasPhoto = false))
    }

    @Test
    fun theMapPanelLines() {
        val now = MapLayers(MapViewMode.MAP, alpha = 50, grid = true, relief = true, contours = false, hasPhoto = true)
        assertEquals(
            listOf(
                LayerLine.View(MapViewMode.MAP),
                LayerLine.View(MapViewMode.PHOTO),
                LayerLine.View(MapViewMode.LINES_OVER_PHOTO),
                LayerLine.View(MapViewMode.SEE_THROUGH),
                LayerLine.Grid,
                LayerLine.Relief,
                LayerLine.Contours,
                LayerLine.KeepArea,
                LayerLine.AllMyMaps,
            ),
            layerLines(now),
        )
        // The percent of the photo comes under the views, only in the see-through view.
        assertEquals(LayerLine.Alpha, layerLines(now.copy(view = MapViewMode.SEE_THROUGH))[4])
        // Without a photo only the map can be chosen.
        assertEquals(
            listOf(LayerLine.View(MapViewMode.MAP)),
            layerLines(now.copy(hasPhoto = false)).filterIsInstance<LayerLine.View>(),
        )
    }
}
