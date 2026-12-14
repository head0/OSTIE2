package ostie.app

import ostie.core.map.CatalogueEntry
import ostie.core.map.ChooserState
import ostie.core.map.InstalledMap
import ostie.core.map.MapRow
import ostie.core.map.MapTab
import ostie.core.map.OnPhone
import ostie.core.map.OpenSources
import ostie.core.map.TileSource
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExpertModeTest {
    private val region =
        CatalogueEntry("lux", "Luxembourg", "lux.pmtiles", "https://x/lux", 1, "00", listOf(5.0, 49.0, 7.0, 50.0), 14)
    private val source = TileSource("Aerial", "https://x.invalid/{z}/{x}/{y}.png")
    private val onPhone = OnPhone(InstalledMap("cut", "A cut area"), emptySet(), 1_000_000)

    private fun browsing() =
        ChooserState.Browsing(
            regions = listOf(region),
            installed = listOf(onPhone),
            sources = listOf(source),
            selected = 0,
        )

    @Test
    fun D72_myMapsShowsEveryWayToGetAMapToEveryone() {
        assertEquals(listOf(MapRow.Installed::class, MapRow.Import::class), browsing().rows.map { it::class })
        assertEquals(
            listOf(MapRow.Region::class) + List(OpenSources.all.size) { MapRow.Open::class } +
                listOf(MapRow.Source::class, MapRow.AddSource::class),
            browsing().copy(tab = MapTab.DOWNLOAD).rows.map { it::class },
        )
    }

    @Test
    fun D72_withNoMapAndNoCatalogueOnesOwnMapsAreStillThere() {
        val empty = ChooserState.Browsing(regions = null, installed = emptyList(), sources = emptyList(), selected = 0)
        assertEquals(listOf(MapRow.Import), empty.rows)
        // The open sources (D-103) need no catalogue either.
        assertEquals(OpenSources.all.map(MapRow::Open) + MapRow.AddSource, empty.copy(tab = MapTab.DOWNLOAD).rows)
    }

    @Test
    fun I4_aFreshInstallOpensMyMapsOnTheRegions() {
        val fresh =
            ChooserState.Browsing(
                regions = listOf(region),
                installed = emptyList(),
                sources = emptyList(),
                selected = 0,
            )
        assertEquals(MapRow.Region::class, fresh.current!!::class)
    }

    @Test
    fun D72_noExpertLineAnyMore() {
        assertTrue(menuActions().none { it.contains("expert") })
    }

    @Test
    fun D55_theOwnValueIsKeptAfterARestartAndStartsAtFiftyPercent() {
        val dir = Files.createTempDirectory("own").toFile()
        try {
            assertEquals(50, SeeThroughOwnSetting(dir).percent)
            SeeThroughOwnSetting(dir).percent = 30
            assertEquals(30, SeeThroughOwnSetting(dir).percent)
        } finally {
            dir.deleteRecursively()
        }
    }
}
