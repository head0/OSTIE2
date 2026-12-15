package ostie.app

import ostie.core.map.LayerList
import ostie.core.map.MapViewMode
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * D-104: the list of layers and its setting on Android. The list itself, its order and the carry-over of the view
 * are tested in the core (`MapLayerListTest`).
 */
class MapViewTest {
    @Test
    fun theListOfLayersIsKeptAfterARestartAndFirstComesFromTheOldView() {
        val dir = Files.createTempDirectory("view").toFile()
        // The see-through view and its 30 %, kept by the app before D-104.
        dir.resolve("map-view").writeText("SEE_THROUGH")
        val first = MapLayersSetting(dir, { MapViewSetting(dir).mode }, { 30 })
        assertEquals(LayerList.fromView(MapViewMode.SEE_THROUGH, 30), first.list)
        first.list = first.list.withSources(listOf(LayerList.imagesKey("BD ORTHO"))).percent(LayerList.MAP, -2)
        // After a restart the list is read back; the old view is no longer read.
        dir.resolve("map-view").writeText("MAP")
        assertEquals(first.list, MapLayersSetting(dir, { MapViewSetting(dir).mode }, { 50 }).list)
        assertTrue(dir.resolve("map-view").exists(), "the old files stay")
    }

    @Test
    fun reliefAndContoursAreKeptAfterARestart() {
        val dir = Files.createTempDirectory("view").toFile()
        val s = MapViewSetting(dir)
        assertTrue(s.relief)
        assertTrue(s.contours)
        s.relief = false
        s.contours = false
        val again = MapViewSetting(dir)
        assertFalse(again.relief)
        assertFalse(again.contours)
        // A view this version does not know falls back to the map.
        dir.resolve("map-view").writeText("SOMETHING")
        assertEquals(MapViewMode.MAP, MapViewSetting(dir).mode)
    }

    @Test
    fun theTextsOfTheMapPanelAreInBothLanguages() {
        for (id in listOf(
            R.string.map_panel_title,
            R.string.what_i_see,
            R.string.layer_map,
            R.string.layer_map_lines,
            R.string.layer_drag,
            R.string.layer_relief,
            R.string.layer_contours,
            R.string.keep_this_area,
            R.string.all_my_maps,
            R.string.no_photo,
            R.string.on_top_now,
        )) {
            assertTrue(textOf(id)!!.isNotBlank())
            assertTrue(textOf(id, "values-fr")!!.isNotBlank())
        }
        assertEquals(listOf("Map", "Map lines"), listOf(textOf(R.string.layer_map), textOf(R.string.layer_map_lines)))
        assertEquals(
            listOf("Carte", "Lignes de la carte"),
            listOf(textOf(R.string.layer_map, "values-fr"), textOf(R.string.layer_map_lines, "values-fr")),
        )
    }
}
