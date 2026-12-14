package ostie.app

import ostie.core.map.MapViewMode
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Block I3 (D-64 points 5 to 7, D-72): the views' names and their setting on Android. The views themselves, the
 * order of the maps and the Map panel's lines are tested in the core (`MapViewsTest`).
 */
class MapViewTest {
    @Test
    fun theFourViewsInOrderInBothLanguages() {
        assertEquals(
            listOf("Map", "Photo", "Lines over photo", "See-through photo"),
            MapViewMode.entries.map { textOf(it.label) },
        )
        assertEquals(
            listOf("Carte", "Photo", "Lignes sur photo", "Photo transparente"),
            MapViewMode.entries.map { textOf(it.label, "values-fr") },
        )
    }

    @Test
    fun theViewReliefAndContoursAreKeptAfterARestart() {
        val dir = Files.createTempDirectory("view").toFile()
        val s = MapViewSetting(dir)
        assertEquals(MapViewMode.MAP, s.mode)
        assertTrue(s.relief)
        assertTrue(s.contours)
        s.mode = MapViewMode.SEE_THROUGH
        s.relief = false
        s.contours = false
        val again = MapViewSetting(dir)
        assertEquals(MapViewMode.SEE_THROUGH, again.mode)
        assertFalse(again.relief)
        assertFalse(again.contours)
        // A value this version does not know falls back to the map.
        dir.resolve("map-view").writeText("SOMETHING")
        assertEquals(MapViewMode.MAP, MapViewSetting(dir).mode)
    }

    @Test
    fun theTextsOfTheMapPanelAreInBothLanguages() {
        for (id in listOf(
            R.string.map_panel_title,
            R.string.what_i_see,
            R.string.photo_visible_at,
            R.string.layer_relief,
            R.string.layer_contours,
            R.string.keep_this_area,
            R.string.all_my_maps,
            R.string.no_photo,
            R.string.view_now,
        )) {
            assertTrue(textOf(id)!!.isNotBlank())
            assertTrue(textOf(id, "values-fr")!!.isNotBlank())
        }
    }
}
