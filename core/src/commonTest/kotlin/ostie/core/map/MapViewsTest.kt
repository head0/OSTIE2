package ostie.core.map

import kotlin.test.Test
import kotlin.test.assertEquals

/** The four views of before D-104: `MapLayerListTest` checks that the list carries each of them over. */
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
}
