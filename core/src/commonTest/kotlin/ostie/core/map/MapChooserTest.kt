package ostie.core.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** U1: the Maps screen's lines, headings and buttons, the same on both phones. */
class MapChooserTest {
    private val lux = region("lux", emptyList())
    private val grandEst = region("grand-est", listOf("france"))
    private val source = TileSource("Aerial", "https://x.invalid/{z}/{x}/{y}.png")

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
                is MapRow.Open -> "open ${it.open.country}"
                is MapRow.Source -> "source"
                MapRow.Import -> "import"
                MapRow.AddSource -> "add source"
            }
        }

    private fun ChooserState.Browsing.headings() =
        rows.mapIndexed { i, row -> headingAbove(row, rows.getOrNull(i - 1)) }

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
        // D-103: the open sources by country, then one's own.
        assertEquals(
            listOf(
                "group france",
                "region lux",
                "open france",
                "open france",
                "open luxembourg",
                "source",
                "add source",
            ),
            download.names(),
        )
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
    fun U1_aHeadingAboveTheFirstLineOfEachFamily() {
        val o = MapHeading.OFFICIAL
        val own = MapHeading.OWN
        assertEquals(listOf(o, null, own, null, null), browsing.headings())
        // With none of one's own yet, the line that opens a file still has its heading.
        assertEquals(listOf(o, own), browsing.copy(installed = listOf(onPhone("lux", "lux"))).headings())
        val a = MapHeading.AVAILABLE
        val s = MapHeading.SOURCES
        val open = MapHeading.OPEN
        // One heading per country of the open sources.
        assertEquals(listOf(a, null, open, null, open, s, null), browsing.copy(tab = MapTab.DOWNLOAD).headings())
        assertEquals(
            listOf(a, open, null, open, s),
            browsing.copy(tab = MapTab.DOWNLOAD, sources = emptyList(), regions = listOf(lux)).headings(),
        )
    }

    @Test
    fun U1_theButtonsFollowTheSelectedLine() {
        // The map on top has nothing to put on top; the others have.
        assertEquals(listOf(MapAction.PUT_ON_TOP, null), listOf(0, 2).map { browsing.copy(selected = it).action })
        assertEquals(MapAction.CHOOSE, browsing.copy(selected = 4).action)
        val download = browsing.copy(tab = MapTab.DOWNLOAD)
        assertEquals(
            listOf(MapAction.OPEN_GROUP, MapAction.DOWNLOAD) + List(4) { MapAction.CUT } + MapAction.CHOOSE,
            (0..6).map { download.copy(selected = it).action },
        )
        assertNull(browsing.copy(installed = emptyList(), regions = null, selected = 5).action, "no line selected")
    }

    @Test
    fun U1_aMapLackingFilesOrOutdatedOffersToFixIt() {
        // The catalogue's map file is "00"; the copy on the phone was installed as "old".
        val old =
            OnPhone(InstalledMap("lux", "lux", "lux", catalogued = mapOf(MapPart.MAP to "old")), setOf(MapPart.MAP), 1)
        val row = browsing.copy(installed = listOf(old)).rows.first() as MapRow.Installed
        assertEquals(MapFix.UPDATE, row.fix)
        assertEquals(lux.downloadBytes, row.fixBytes)
        val plain = browsing.copy(installed = listOf(onPhone("file"))).rows.first() as MapRow.Installed
        assertNull(plain.fix)
    }
}
