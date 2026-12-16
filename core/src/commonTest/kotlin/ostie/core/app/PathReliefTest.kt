package ostie.core.app

import ostie.core.grid.LatLon
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F7 (D-108): climb and profile along a bent path, read leg by leg. */
class PathReliefTest {
    // The ground rises 10 m for each 0.001 degree of latitude north of 45.
    private fun alt(p: LatLon) = (p.lat - 45.0) * 10_000

    private val ramp: (LatLon, LatLon, Int) -> List<Double>? = { a, b, n ->
        List(n) { i -> alt(a) + (alt(b) - alt(a)) * i / (n - 1) }
    }

    @Test
    fun F7_aBentPathCountsEachLegNotStartToEnd() {
        // Up 100 m, along the flat, down 100 m: start and end are level, a straight line would read nothing.
        val path = listOf(LatLon(45.0, 6.0), LatLon(45.01, 6.0), LatLon(45.01, 6.01), LatLon(45.0, 6.01))
        val along = assertNotNull(PathRelief.along(path, ramp))
        assertEquals(100.0, along.climb.up, 6.0)
        assertEquals(100.0, along.climb.down, 6.0)
        assertEquals(along.elevations.size, along.distances.size)
        assertEquals(0.0, along.distances.first())
        assertEquals(length(path), along.distances.last(), 1.0)
        assertEquals(length(path), along.lengthMeters, 0.001)
    }

    @Test
    fun F7_aLegOutsideTheReliefGivesNoFigure() {
        val path = listOf(LatLon(45.0, 6.0), LatLon(45.01, 6.0), LatLon(45.02, 6.0))
        val calls = mutableListOf<Int>()
        val holes: (LatLon, LatLon, Int) -> List<Double>? = { a, b, n ->
            calls += n
            if (b.lat > 45.015) null else ramp(a, b, n)
        }
        assertNull(PathRelief.along(path, holes))
    }

    @Test
    fun F7_aPathOfOnePointHasNoProfile() {
        assertNull(PathRelief.along(listOf(LatLon(45.0, 6.0)), ramp))
    }

    @Test
    fun F7_aLongTrackIsReadWithAFewSamples() {
        val track = List(10_000) { LatLon(45.0 + it * 0.00001, 6.0 + (it % 2) * 0.00001) }
        var read = 0
        val counting: (LatLon, LatLon, Int) -> List<Double>? = { a, b, n ->
            read += n
            ramp(a, b, n)
        }
        val along = assertNotNull(PathRelief.along(track, counting))
        assertTrue(read <= PathRelief.MAX_SAMPLES + PathRelief.MAX_LEGS, "read $read")
        assertTrue(abs(along.climb.up - 1000.0) < 20, "up ${along.climb.up}")
        assertEquals(length(track), along.lengthMeters, 0.001)
    }
}
