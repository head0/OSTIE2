package ostie.core.map

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SlopeTest {
    private val here = LatLon(49.6, 6.1)
    private val metresPerDegree = 6_371_008.8 * PI / 180

    /** A flat tilted ground: `north` and `east` are the metres of height gained per metre that way. */
    private fun plane(
        north: Double,
        east: Double,
    ): (LatLon) -> Double? =
        {
            300 +
                (it.lat - here.lat) * metresPerDegree * north +
                (it.lon - here.lon) * metresPerDegree * cos(here.lat * PI / 180) * east
        }

    @Test
    fun groundRisingNorthFacesSouth() {
        val slope = Slope.at(here, plane(tan(30 * PI / 180), 0.0))
        assertEquals(Slope(30, 58, Facing.S), slope)
        assertEquals("30° (58 %)", slope?.text())
    }

    @Test
    fun theFacingIsTheWayDown() {
        assertEquals(Facing.W, Slope.at(here, plane(0.0, 0.5))?.facing)
        assertEquals(Facing.E, Slope.at(here, plane(0.0, -0.5))?.facing)
        assertEquals(Facing.N, Slope.at(here, plane(-0.5, 0.0))?.facing)
        assertEquals(Facing.NE, Slope.at(here, plane(-0.3, -0.3))?.facing)
    }

    @Test
    fun flatGroundFacesNowhere() {
        assertEquals(Slope(0, 0, null), Slope.at(here, plane(0.0, 0.0)))
        assertEquals(Slope(1, 2, null), Slope.at(here, plane(0.02, 0.0)))
    }

    @Test
    fun noSlopeWhereAnyOfTheGroundAroundIsMissing() {
        val level = plane(0.0, 0.0)
        assertNull(Slope.at(here) { null })
        assertNull(Slope.at(here) { if (it.lon > here.lon + 0.0001) null else level(it) })
    }

    @Test
    fun theGroundIsReadTwentyMetresAround() {
        var furthest = 0.0
        Slope.at(here) {
            furthest = maxOf(furthest, UtmProjection.distanceMeters(here, it))
            0.0
        }
        assertEquals(28.3, furthest, 0.1)
    }
}
