package ostie.app

import android.view.KeyEvent
import ostie.core.map.CatalogueEntry
import ostie.core.map.InstalledMap
import ostie.core.map.TileSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** U1: what is on the phone apart from what can be downloaded, official maps apart from one's own. */
class MapMenuTest {
    private val lux = region("lux", emptyList())
    private val grandEst = region("grand-est", listOf("france"))
    private val source = TileSource("Aerial", "https://x/{z}/{x}/{y}.png")

    private fun region(
        id: String,
        group: List<String>,
    ) = CatalogueEntry(id, id, "$id.pmtiles", "https://x/$id", 1, "00", listOf(5.0, 49.0, 7.0, 50.0), 14, group = group)

    private fun onPhone(
        stem: String,
        regionId: String? = null,
    ) = OnPhone(InstalledMap(stem, stem, regionId), emptySet(), 1)

    private val browsing =
        ChooserState.Browsing(
            regions = listOf(lux, grandEst),
            // Drawing order: one's own maps between the official ones.
            installed = listOf(onPhone("photo"), onPhone("lux", "lux"), onPhone("file"), onPhone("ge", "grand-est")),
            sources = listOf(source),
            selected = 0,
        )

    private fun ChooserState.Browsing.names() =
        rows.map {
            when (it) {
                is MapRow.Installed -> it.map.stem
                is MapRow.Group -> "group ${it.id}"
                is MapRow.Region -> "region ${it.entry.id}"
                is MapRow.Source -> "source"
                MapRow.Import -> "import"
                MapRow.AddSource -> "add source"
            }
        }

    @Test
    fun U1_myMapsHoldsWhatIsOnThePhone_officialFirst_eachFamilyInDrawingOrder() {
        assertEquals(MapTab.MINE, browsing.shown)
        assertEquals(listOf("lux", "ge", "photo", "file", "import"), browsing.names())
        // The map drawn on top keeps saying so wherever its family puts it.
        assertEquals(
            listOf("photo"),
            browsing.rows
                .filterIsInstance<MapRow.Installed>()
                .filter { it.top }
                .map { it.map.stem },
        )
    }

    @Test
    fun U1_downloadHoldsTheCatalogueAndTheWaysToCutAMap() {
        val download = browsing.copy(tab = MapTab.DOWNLOAD)
        assertEquals(listOf("group france", "region lux", "source", "add source"), download.names())
        // Inside a group, only that level.
        assertEquals(listOf("region grand-est"), download.copy(path = listOf("france")).names())
    }

    @Test
    fun U1_withNoMapOnThePhoneTheMenuOpensOnDownload() {
        val fresh = browsing.copy(installed = emptyList())
        assertEquals(MapTab.DOWNLOAD, fresh.shown)
        assertEquals(MapTab.MINE, fresh.copy(regions = null).shown, "the catalogue has not answered yet")
        assertEquals(MapTab.MINE, fresh.copy(tab = MapTab.MINE).shown, "the user's tab stays")
    }

    @Test
    fun U1_theTitlesAreWrittenInBothLanguages() {
        for (dir in listOf("values", "values-fr")) {
            for (id in listOf(
                R.string.choose_map_title,
                R.string.download,
                R.string.maps_official,
                R.string.maps_own,
                R.string.maps_sources,
            )) {
                assertNotNull(textOf(id, dir), dir)
            }
        }
    }

    @Test
    fun U1_backLeavesTheAddSourceScreen_theOtherKeysBelongToTheText() {
        assertFalse(belongsToText(KeyEvent.KEYCODE_BACK))
        assertFalse(belongsToText(KeyEvent.KEYCODE_BUTTON_B))
        assertFalse(belongsToText(KeyEvent.KEYCODE_BUTTON_A))
        assertTrue(belongsToText(KeyEvent.KEYCODE_DPAD_LEFT))
    }
}
