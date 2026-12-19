package ostie.core

import ostie.core.app.PathRelief
import ostie.core.map.Terrain
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * F5 (D-110, D-113): *Before you go*. Leaving, arriving, back by the return, the end of daylight, the margin, and the
 * latest time to turn back on the main itinerary so as to be back at its start before dark.
 */
class PlanTest {
    private val minute = 60_000L
    private val hour = 60 * minute

    // 20/12/2026 00:00 UTC.
    private val day = 1_797_724_800_000L

    /** A way of [metres], sampled every 25 m, its ground given by [height] at each distance. */
    private fun way(
        metres: Double,
        height: (Double) -> Double = { 0.0 },
    ): PathRelief.Along {
        val d = (0..(metres / 25).toInt()).map { it * 25.0 }
        val e = d.map(height)
        return PathRelief.Along(e, d, Terrain.climb(e), metres)
    }

    private fun near(
        expected: Long,
        actual: Long?,
        minutes: Int = 1,
    ) {
        assertNotNull(actual)
        assertTrue(
            abs(expected - actual) <= minutes * minute,
            "expected ${expected / minute} min, got ${actual / minute}",
        )
    }

    // Flat: 8 km is 2 h, 4 km is 1 h.
    private val main = way(8000.0)
    private val ret = way(4000.0)

    @Test
    fun F5_backBeforeDarkWithItsMargin() {
        val p = Plan.of(day + 8 * hour, main, ret, Pace.NORMAL, day + 17 * hour)
        assertEquals(day + 10 * hour, p.arrive)
        assertEquals(day + 11 * hour, p.back)
        assertTrue(p.hasReturn)
        assertEquals(360, p.marginMinutes)
        assertTrue(p.beforeDark == true)
    }

    @Test
    fun F5_backAfterDarkSaysByHowMuch() {
        val p = Plan.of(day + 14 * hour + 30 * minute, main, ret, Pace.NORMAL, day + 17 * hour)
        assertEquals(day + 17 * hour + 30 * minute, p.back)
        assertEquals(-30, p.marginMinutes)
        assertTrue(p.beforeDark == false)
    }

    @Test
    fun F5_thePaceChangesEveryTime() {
        val p = Plan.of(day + 8 * hour, main, ret, Pace.SLOW, day + 17 * hour)
        assertEquals(day + 10 * hour + 30 * minute, p.arrive)
        assertEquals(day + 11 * hour + 45 * minute, p.back)
    }

    @Test
    fun F5_withNoReturnTheWalkEndsAtTheEndOfTheMain() {
        val p = Plan.of(day + 8 * hour, main, null, Pace.NORMAL, day + 17 * hour)
        assertFalse(p.hasReturn)
        assertEquals(p.arrive, p.back)
        assertEquals(420, p.marginMinutes)
        // With no return, leaving the end is by the same way: 2 h back, so by 15:00.
        near(day + 15 * hour, p.turnBack?.at)
        assertEquals(false, p.turnBack?.byReturn)
    }

    @Test
    fun F5_whenTheWholeMainFitsLeaveItsEndInTimeForTheReturn() {
        // The plan goes back by the return, 1 h: leave the end by 16:00 to be back by 17:00.
        val p = Plan.of(day + 8 * hour, main, ret, Pace.NORMAL, day + 17 * hour)
        val turn = assertNotNull(p.turnBack)
        near(day + 16 * hour, turn.at)
        assertEquals(8000.0, turn.metres, 0.0)
        assertTrue(turn.atTheEnd)
        assertTrue(turn.byReturn)
    }

    @Test
    fun F5_whenTheWholeMainFitsAtTheSlowPaceTheReturnTakesLongerToo() {
        // Slow: the return takes 1 h 15, so leave the end by 15:45.
        val p = Plan.of(day + 6 * hour, main, ret, Pace.SLOW, day + 17 * hour)
        val turn = assertNotNull(p.turnBack)
        assertTrue(turn.atTheEnd)
        near(day + 15 * hour + 45 * minute, turn.at)
    }

    @Test
    fun F5_whenTheMainDoesNotFitTheReturnDoesNotCount() {
        // Not at the end: still the main walked back, a return or not.
        val with = Plan.of(day + 14 * hour + 30 * minute, main, ret, Pace.NORMAL, day + 17 * hour).turnBack
        val without = Plan.of(day + 14 * hour + 30 * minute, main, null, Pace.NORMAL, day + 17 * hour).turnBack
        assertEquals(without, with)
        assertEquals(false, with?.byReturn)
    }

    @Test
    fun F5_whenItDoesNotFitTurnBackWhereGoingOnAndComingBackMeet() {
        // Leaving 14:30 with dark at 17:00: 2 h 30 in all, half out and half back: at 15:45, 5 km out.
        val p = Plan.of(day + 14 * hour + 30 * minute, main, ret, Pace.NORMAL, day + 17 * hour)
        val turn = assertNotNull(p.turnBack)
        near(day + 15 * hour + 45 * minute, turn.at)
        assertEquals(5000.0, turn.metres, 30.0)
        assertFalse(turn.atTheEnd)
    }

    @Test
    fun F5_comingBackDownIsQuickerThanGoingUp() {
        // 6 km climbing 600 m: out 2 h 45 for the whole, back down 2 h 06. Leaving 08:00, dark at 12:00:
        // out 2.75 f hours and back 2.1 f hours meet at f = 4 / 4.85, 4.95 km out, at 10:16.
        val up = way(6000.0) { it / 10 }
        val p = Plan.of(day + 8 * hour, up, null, Pace.NORMAL, day + 12 * hour)
        val turn = assertNotNull(p.turnBack)
        near(day + 10 * hour + 16 * minute, turn.at, 3)
        assertEquals(4948.0, turn.metres, 60.0)
    }

    @Test
    fun F5_alreadyTooLateAtTheStartHasNoTimeToTurnBack() {
        val p = Plan.of(day + 17 * hour + 30 * minute, main, ret, Pace.NORMAL, day + 17 * hour)
        val turn = assertNotNull(p.turnBack)
        assertNull(turn.at)
        assertEquals(0.0, turn.metres, 0.0)
        assertTrue(p.beforeDark == false)
    }

    @Test
    fun F5_withNoEndOfDaylightThereIsNoMarginNorTimeToTurnBack() {
        val p = Plan.of(day + 8 * hour, main, ret, Pace.NORMAL, null)
        assertNull(p.marginMinutes)
        assertNull(p.turnBack)
        assertNull(p.beforeDark)
        assertEquals(day + 11 * hour, p.back)
    }
}
