package ostie.core.app

import ostie.core.grid.LatLon
import ostie.core.map.Terrain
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

    private val ground: (LatLon) -> Double? = { alt(it) }

    @Test
    fun F7_aBentPathCountsEachLegNotStartToEnd() {
        // Up 100 m, along the flat, down 100 m: start and end are level, a straight line would read nothing.
        val path = listOf(LatLon(45.0, 6.0), LatLon(45.01, 6.0), LatLon(45.01, 6.01), LatLon(45.0, 6.01))
        val along = assertNotNull(PathRelief.along(path, ground))
        assertEquals(100.0, along.climb.up, 6.0)
        assertEquals(100.0, along.climb.down, 6.0)
        assertEquals(along.elevations.size, along.distances.size)
        assertEquals(0.0, along.distances.first())
        assertEquals(length(path), along.distances.last(), 1.0)
        assertEquals(length(path), along.lengthMeters, 0.001)
    }

    @Test
    fun F7_aPlaceOutsideTheReliefGivesNoFigure() {
        val path = listOf(LatLon(45.0, 6.0), LatLon(45.01, 6.0), LatLon(45.02, 6.0))
        assertNull(PathRelief.along(path) { if (it.lat > 45.015) null else alt(it) })
    }

    @Test
    fun F7_aPathOfOnePointHasNoProfile() {
        assertNull(PathRelief.along(listOf(LatLon(45.0, 6.0))) { alt(it) })
    }

    @Test
    fun F7_aZigzagTrackIsReadOnThePathNotAlongChords() {
        // Switchbacks: 300 m legs going 60 m up the slope, then 60 m back down, twelve times, a point every ~10 m.
        // The ground is a ridge line: it rises with latitude only; the zigzag crosses it 24 times.
        val track = mutableListOf<LatLon>()
        val corners = List(25) { LatLon(45.0 + (it % 2) * 0.006, 6.0 + it * 0.0001) }
        for ((a, b) in corners.zipWithNext()) {
            for (k in 0 until 30) {
                track += LatLon(a.lat + (b.lat - a.lat) * k / 30, a.lon + (b.lon - a.lon) * k / 30)
            }
        }
        track += corners.last()
        // 12 climbs of 60 m and 12 descents of 60 m.
        val along = assertNotNull(PathRelief.along(track, ground))
        assertEquals(720.0, along.climb.up, 100.0)
        assertEquals(720.0, along.climb.down, 100.0)
        // Thinned to 100 legs of ~7 chords' worth, the chords would skip most corners: the real answer is not that.
        val chords = track.filterIndexed { i, _ -> i % 100 == 0 }
        val thinned = Terrain.climb(chords.map(::alt))
        assertTrue(thinned.up < 600.0, "thinned ${thinned.up}")
    }

    @Test
    fun F7_aVeryLongPathStaysUnderTheCapWithSamplesOnThePath() {
        val track = List(10_000) { LatLon(45.0 + it * 0.00002, 6.0) }
        var read = 0
        val along =
            assertNotNull(
                PathRelief.along(track) {
                    read++
                    alt(it)
                },
            )
        assertTrue(read <= PathRelief.MAX_SAMPLES, "read $read")
        assertEquals(length(track), along.distances.last(), 0.001)
        assertTrue(abs(along.climb.up - 2000.0) < 20, "up ${along.climb.up}")
    }
}
