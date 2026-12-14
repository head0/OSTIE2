package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F-25: what a cut takes, the same on both phones; only the download is the phone's. */
class CutPlanTest {
    private val sw = LatLon(49.60, 6.10)
    private val ne = LatLon(49.62, 6.14)
    private val any = TileSource("Aerial", "https://x.invalid/{z}/{x}/{y}.png")

    @Test
    fun F25_theAreaIsTheViewFromItsZoomToThreeLevelsCloser() {
        val area = CutPlan.area(any, sw, ne, 12.7)
        assertEquals(TileArea(sw, ne, 12, 15), area)
    }

    @Test
    fun C7a_theAreaStaysInsideTheZoomsTheSourceServes() {
        assertEquals(12 to 14, CutPlan.area(any.copy(maxZoom = 14), sw, ne, 12.7).let { it.minZoom to it.maxZoom })
        assertEquals(16 to 19, CutPlan.area(any.copy(minZoom = 16), sw, ne, 10.0).let { it.minZoom to it.maxZoom })
        // Never closer than zoom 19, whatever the source says.
        assertEquals(19 to 19, CutPlan.area(any, sw, ne, 21.0).let { it.minZoom to it.maxZoom })
    }

    @Test
    fun F25_moreOrLessDetailStaysBetweenTheFirstZoomAndTheFinest() {
        val area = CutPlan.area(any, sw, ne, 12.0)
        assertEquals(16, CutPlan.detail(area, any, 1).maxZoom)
        assertEquals(12, CutPlan.detail(area, any, -9).maxZoom)
        assertEquals(19, CutPlan.detail(area, any, 9).maxZoom)
        assertEquals(14, CutPlan.detail(area, any.copy(maxZoom = 14), 1).maxZoom)
    }

    @Test
    fun F25_aFewTilesOfTheFinestZoomAreWeighedFirst() {
        val area = CutPlan.area(any, sw, ne, 12.0)
        val samples = CutPlan.samples(area)
        assertEquals(CutPlan.SAMPLES, samples.size)
        assertTrue(samples.all { it.z == area.maxZoom })
        assertEquals(area.copy(minZoom = area.maxZoom).tiles().first(), samples.first())
        assertEquals(1, CutPlan.samples(TileArea(sw, sw, 3, 3)).size, "an area of one tile")
        assertEquals(1500L, CutPlan.tileBytes(listOf(1000, 2000)))
        assertNull(CutPlan.tileBytes(emptyList()), "no tile came")
    }

    @Test
    fun F25_tooLargeAnAreaIsRefused() {
        assertTrue(CutPlan.tooMany(TileArea(LatLon(45.0, 0.0), LatLon(50.0, 8.0), 12, 15)))
        assertTrue(!CutPlan.tooMany(CutPlan.area(any, sw, ne, 13.0)))
        assertEquals(20_000L, CutPlan.MAX_TILES)
    }
}
