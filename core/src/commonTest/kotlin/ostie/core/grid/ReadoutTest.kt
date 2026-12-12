package ostie.core.grid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReadoutTest {
    private val luxembourgCity = LatLon(49.6116, 6.1319)

    private fun around(
        p: LatLon,
        d: Double,
    ) = listOf(
        LatLon(p.lat + d, p.lon - d),
        LatLon(p.lat + d, p.lon + d),
        LatLon(p.lat - d, p.lon - d),
        LatLon(
            p.lat - d,
            p.lon + d,
        ),
    )

    @Test
    fun F15_shortReferenceWhenTheScreenIsInOneSquare() {
        val r = Readout.at(luxembourgCity, around(luxembourgCity, 0.002), CoordinateFormat.MGRS)
        assertEquals(Readout("32U KV 92814 99399", "92 99-6"), r)
    }

    @Test
    fun F15_noShortReferenceWhenTheScreenSpansTwoSquares() {
        // 99399 m north: 1 km further north is the next 100 km square.
        val r = Readout.at(luxembourgCity, around(luxembourgCity, 0.02), CoordinateFormat.MGRS)
        assertEquals(Readout("32U KV 92814 99399", null), r)
    }

    @Test
    fun F15_noShortReferenceWithoutTheScreen() {
        assertNull(Readout.at(luxembourgCity, null, CoordinateFormat.MGRS)?.shortRef)
    }

    @Test
    fun F23_firstLineInTheChosenFormatShortReferenceStaysTheGrids() {
        val r = Readout.at(luxembourgCity, around(luxembourgCity, 0.002), CoordinateFormat.DECIMAL)
        assertEquals(Readout("49.61160, 6.13190", "92 99-6"), r)
    }

    @Test
    fun F15_nothingWhereMgrsDoesNotExist() {
        assertNull(Readout.at(LatLon(85.0, 10.0), null, CoordinateFormat.MGRS))
    }
}
