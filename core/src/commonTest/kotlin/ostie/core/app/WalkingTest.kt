package ostie.core.app

import ostie.core.map.Terrain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** F3 (D-91 point 3): the hiking clubs' rule, each case worked out by hand in its comment. */
class WalkingTest {
    private fun climb(
        up: Double,
        down: Double,
    ) = Terrain.Climb(up, down)

    @Test
    fun F3_onTheFlatItIsFourKilometresAnHour() {
        // 6 km / 4 = 1.5 h; no climb: 1.5 + 0 / 2 = 90 min.
        assertEquals(90, Walking.minutes(6_000.0, climb(0.0, 0.0)))
        assertEquals("≈ 1 h 30", Walking.text(90))
    }

    @Test
    fun F3_theAdrsCheckReadsAboutTwoHours() {
        // 6 km, 400 m up: flat 1.5 h, climb 400 / 300 = 1.333 h; 1.5 + 1.333 / 2 = 2.167 h = 130 min.
        assertEquals(130, Walking.minutes(6_000.0, climb(400.0, 0.0)))
        assertEquals("≈ 2 h 10", Walking.text(130))
    }

    @Test
    fun F3_aSteepClimbIsCountedByItsHeight() {
        // 1 km, 600 m up: flat 0.25 h, climb 2 h; 2 + 0.25 / 2 = 2.125 h = 127.5 min, rounded to 128.
        assertEquals(128, Walking.minutes(1_000.0, climb(600.0, 0.0)))
        assertEquals("≈ 2 h 10", Walking.text(128))
    }

    @Test
    fun F3_theDescentAddsItsHoursToTheClimb() {
        // 10 km, 600 m up and 500 m down: flat 2.5 h; climb 600 / 300 + 500 / 500 = 3 h; 3 + 2.5 / 2 = 4.25 h.
        assertEquals(255, Walking.minutes(10_000.0, climb(600.0, 500.0)))
        assertEquals("≈ 4 h 15", Walking.text(255))
        // Down only: 2 km, 250 m down: flat 0.5 h, climb 0.5 h; 0.5 + 0.25 = 45 min.
        assertEquals(45, Walking.minutes(2_000.0, climb(0.0, 250.0)))
    }

    @Test
    fun F3_outsideTheReliefThereIsNoTime() {
        assertNull(Walking.minutes(6_000.0, null))
    }

    @Test
    fun F3_shortWalksInMinutesLongOnesToFiveMinutes() {
        assertEquals("≈ 12 min", Walking.text(12))
        assertEquals("≈ 1 min", Walking.text(0))
        assertEquals("≈ 59 min", Walking.text(59))
        assertEquals("≈ 1 h", Walking.text(61))
        assertEquals("≈ 1 h 05", Walking.text(63))
    }
}
