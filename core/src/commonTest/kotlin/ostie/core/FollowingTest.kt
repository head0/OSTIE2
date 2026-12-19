package ostie.core

import ostie.core.app.PathRelief
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.map.Terrain
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F6 (D-110, D-113): where one is on the itinerary followed, what is left, off the way at 100 m, turning back. */
class FollowingTest {
    // Due north, 0.001 degree (about 111 m) a step: a way of about 1.1 km.
    private val path = (0..10).map { LatLon(49.0 + it * 0.001, 6.0) }
    private val total = Following.length(path)

    /** [metres] east of the way, [north] degrees of latitude from its start. */
    private fun at(
        north: Double,
        metres: Double = 0.0,
    ) = LatLon(49.0 + north, 6.0 + metres / 73_000.0)

    @Test
    fun `on the way the distance done is the distance along it`() {
        val p = assertNotNull(Following.locate(path, at(0.005)))
        assertTrue(abs(p.along - total / 2) < 1.0, "along ${p.along}")
        assertTrue(p.off < 1.0)
        assertFalse(Following.offTheWay(p))
    }

    @Test
    fun `off the way begins beyond 100 m and not before`() {
        assertFalse(Following.offTheWay(assertNotNull(Following.locate(path, at(0.005, 90.0)))))
        assertTrue(Following.offTheWay(assertNotNull(Following.locate(path, at(0.005, 110.0)))))
    }

    @Test
    fun `the nearest point of the way is where the dashed line goes`() {
        val p = assertNotNull(Following.locate(path, at(0.005, 300.0)))
        assertTrue(UtmProjection.distanceMeters(p.nearest, at(0.005)) < 1.0, "$p")
        assertTrue(abs(p.off - 300.0) < 5.0)
    }

    @Test
    fun `before the start and past the end the nearest point is the end`() {
        assertEquals(0.0, Following.locate(path, at(-0.002))!!.along, 0.001)
        assertEquals(total, Following.locate(path, at(0.012))!!.along, 0.001)
    }

    @Test
    fun `a way that comes back on itself keeps the progress already made`() {
        // Out 1.1 km north and back along the same line: both halves are the same ground.
        val loop = path + path.reversed().drop(1)
        val len = Following.length(loop)
        val early = Following.locate(loop, at(0.005), near = null)!!
        val late = Following.locate(loop, at(0.005), near = len * 0.75)!!
        assertTrue(early.along < len / 2)
        assertTrue(late.along > len / 2)
    }

    @Test
    fun `at the start of a loop one is at its start and not at its end`() {
        // About 1.1 km north, 0.9 km east, back south, back west: ends where it starts.
        val loop =
            path +
                (1..8).map { LatLon(49.010, 6.0 + it * 0.0015) } +
                path.reversed().map { LatLon(it.lat, 6.012) }.drop(1) +
                (7 downTo 0).map { LatLon(49.0, 6.0 + it * 0.0015) }
        assertEquals(loop.first(), loop.last())
        val noisy = LatLon(49.0 + 0.00005, 6.0 + 0.00005)
        for (near in listOf(0.0, null)) {
            val p = assertNotNull(Following.locate(loop, noisy, near))
            assertTrue(p.along < 20.0, "near $near along ${p.along}")
            assertFalse(Following.arrived(loop, p))
        }
        // Known from where one stood, the end is the end.
        val end = assertNotNull(Following.locate(loop, noisy, Following.length(loop) - 5.0))
        assertTrue(Following.arrived(loop, end))
    }

    @Test
    fun `the point 100 m ahead follows the bends and stops at the end`() {
        val p = Following.locate(path, at(0.002))!!
        val ahead = Following.ahead(path, p)
        assertTrue(abs(UtmProjection.distanceMeters(p.nearest, ahead) - Following.AHEAD_METRES) < 2.0)
        val last = Following.locate(path, at(0.0099))!!
        assertEquals(path.last().lat, Following.ahead(path, last).lat, 1e-9)
    }

    @Test
    fun `what is left is the way from where one is to the end`() {
        val p = Following.locate(path, at(0.005))!!
        val rest = Following.rest(path, p)
        assertEquals(total / 2, Following.length(rest), 1.0)
        assertEquals(path.last(), rest.last())
    }

    @Test
    fun `the end is reached within 30 m of it on the way`() {
        assertTrue(Following.arrived(path, Following.locate(path, at(0.0098))!!))
        assertFalse(Following.arrived(path, Following.locate(path, at(0.008))!!))
        assertFalse(Following.arrived(path, Following.locate(path, at(0.0099, 500.0))!!))
    }

    @Test
    fun `the next point is the first one still ahead`() {
        val p = Following.locate(path, at(0.005))!!
        val points =
            listOf(100.0, 400.0, 800.0).map {
                OnTheWay(
                    MapObject(ObjectId("p$it"), Kinds.POI, emptyMap(), AuthorId("me"), Stamp(0, 0, AuthorId("me"))),
                    it,
                    0.0,
                )
            }
        assertEquals(800.0, Following.next(points, p)!!.along)
        assertNull(Following.next(points, Following.locate(path, at(0.0099))!!))
    }

    @Test
    fun `turning back follows the same way in reverse from where one is`() {
        val back = Following.reversed(path)
        val p = Following.locate(back, at(0.004))!!
        assertEquals(total * 0.6, p.along, 1.0)
        assertEquals(total * 0.4, Following.length(Following.rest(back, p)), 1.0)
        assertEquals(path.first(), Following.rest(back, p).last())
    }

    @Test
    fun `the time left is the walking of what is left at the pace`() {
        val d = (0..44).map { it * 25.0 }
        val flat = PathRelief.Along(d.map { 0.0 }, d, Terrain.Climb(0.0, 0.0), 1100.0)
        val all = Following.minutesLeft(flat, 0.0, Pace.NORMAL)
        assertEquals(all, Missions.minutes(flat, Pace.NORMAL))
        val half = Following.minutesLeft(flat, 550.0, Pace.NORMAL)
        assertTrue(abs(half * 2 - all) <= 2, "half $half all $all")
        assertTrue(Following.minutesLeft(flat, 550.0, Pace.SLOW) > half)
        assertEquals(0, Following.minutesLeft(flat, 1100.0, Pace.NORMAL))
    }

    @Test
    fun `climb left counts only what is ahead`() {
        val d = (0..44).map { it * 25.0 }
        // Up 200 m over the first half, flat after.
        val e = d.map { if (it < 550.0) it * 200.0 / 550.0 else 200.0 }
        val hill = PathRelief.Along(e, d, Terrain.climb(e), 1100.0)
        assertTrue(Following.minutesLeft(hill, 600.0, Pace.NORMAL) < Following.minutesLeft(hill, 0.0, Pace.NORMAL) / 2)
    }

    @Test
    fun `the state of following is written and read as a line and refuses the rest`() {
        val s = Following.State(ObjectId("m1"), ObjectId("l1"), reversed = true, startedAt = 1_797_724_800_000L)
        assertEquals(s, Following.State.read(s.write()))
        assertNull(Following.State.read(""))
        assertNull(Following.State.read("m1 l1 maybe 12"))
        assertNull(Following.State.read("m1 l1 true x"))
    }
}
