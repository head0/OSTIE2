package ostie.core.sky

import ostie.core.grid.LatLon
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/*
 * Reference values: U.S. Naval Observatory, Astronomical Applications Department, "Complete Sun and Moon
 * Data for One Day" (https://aa.usno.navy.mil/data/RS_OneDay), API version 4.0.1, read on 2026-12-13 for
 * the coordinates and the whole-hour UTC offset written in each test. Times are given to the minute there.
 * "Begin and end civil twilight" are the sun 6 degrees below the horizon.
 *
 * Measured on these values: sun and moon within 1 minute, moon lit part within 1 point. The tests allow
 * 2 minutes (sun) and 3 (moon): the formulas promise no better elsewhere, and less near the poles.
 */
class SkyTest {
    private val luxembourg = LatLon(49.61, 6.13)
    private val singapore = LatLon(1.29, 103.85)
    private val capeTown = LatLon(-33.92, 18.42)
    private val tromso = LatLon(69.65, 18.96)
    private val longyearbyen = LatLon(78.22, 15.63)

    /** Days from 1970-01-01 of a date of the Gregorian calendar. */
    private fun epochDay(
        year: Int,
        month: Int,
        day: Int,
    ): Long {
        val y = if (month <= 2) year - 1 else year
        val era = y / 400
        val ofEra = y - era * 400
        val ofYear = (153 * (if (month > 2) month - 3 else month + 9) + 2) / 5 + day - 1
        return era * 146097L + ofEra * 365 + ofEra / 4 - ofEra / 100 + ofYear - 719468
    }

    /** The sky of a local day, for a zone `utcHours` ahead of UTC. */
    private fun day(
        place: LatLon,
        date: String,
        utcHours: Int,
    ): SkyDay {
        val (y, m, d) = date.split('-').map { it.toInt() }
        val start = epochDay(y, m, d) * DAY - utcHours * HOUR
        return skyDay(place, start, start + DAY)
    }

    private fun assertClock(
        expected: String,
        at: Long?,
        utcHours: Int,
        within: Int,
    ) {
        val actual = at?.let { clockText(it, utcHours * 3600) }

        fun minutes(t: String) = t.substringBefore(':').toInt() * 60 + t.substringAfter(':').toInt()
        assertTrue(
            actual != null && abs(minutes(actual) - minutes(expected)) <= within,
            "expected $expected, was $actual",
        )
    }

    private fun assertSun(
        sky: SkyDay,
        utcHours: Int,
        dawn: String,
        rise: String,
        set: String,
        dusk: String,
    ) {
        assertClock(dawn, sky.twilight.rises, utcHours, 2)
        assertClock(rise, sky.sun.rises, utcHours, 2)
        assertClock(set, sky.sun.sets, utcHours, 2)
        assertClock(dusk, sky.twilight.sets, utcHours, 2)
    }

    /** `rise` or `set` null: the moon does not do it that day. */
    private fun assertMoon(
        sky: SkyDay,
        utcHours: Int,
        rise: String?,
        set: String?,
        lit: Int,
    ) {
        if (rise == null) assertNull(sky.moon.rises) else assertClock(rise, sky.moon.rises, utcHours, 3)
        if (set == null) assertNull(sky.moon.sets) else assertClock(set, sky.moon.sets, utcHours, 3)
        assertTrue(abs(sky.moonLit - lit) <= 2, "expected $lit % lit, was ${sky.moonLit}")
    }

    @Test
    fun luxembourgThroughTheYear() {
        day(luxembourg, "2026-03-20", 1).let {
            assertSun(it, 1, "06:07", "06:39", "18:48", "19:20")
            assertMoon(it, 1, "06:54", "21:04", 3)
        }
        day(luxembourg, "2026-06-21", 1).let {
            assertSun(it, 1, "03:44", "04:28", "20:46", "21:30")
            assertMoon(it, 1, "12:14", "00:08", 45)
        }
        day(luxembourg, "2026-09-23", 1).let {
            assertSun(it, 1, "05:51", "06:23", "18:32", "19:03")
            assertMoon(it, 1, "17:20", "02:19", 89)
        }
        day(luxembourg, "2026-12-13", 1).let {
            assertSun(it, 1, "07:46", "08:24", "16:35", "17:13")
            assertMoon(it, 1, "11:31", "20:43", 17)
        }
        day(luxembourg, "2026-12-21", 1).let {
            assertSun(it, 1, "07:51", "08:30", "16:38", "17:16")
            assertMoon(it, 1, "13:53", "05:31", 90)
        }
    }

    @Test
    fun nearTheEquatorAndSouthOfIt() {
        day(singapore, "2026-04-15", 8).let {
            assertSun(it, 8, "06:40", "07:00", "19:09", "19:30")
            assertMoon(it, 8, "04:55", "17:17", 7)
        }
        day(capeTown, "2026-01-10", 2).let {
            assertSun(it, 2, "05:18", "05:46", "20:01", "20:30")
            assertMoon(it, 2, null, "12:54", 52)
        }
        day(capeTown, "2026-07-05", 2).let {
            assertSun(it, 2, "07:24", "07:52", "17:50", "18:18")
            assertMoon(it, 2, "23:07", "11:05", 74)
        }
    }

    @Test
    fun polarDay() {
        val sky = day(tromso, "2026-06-21", 1)
        assertEquals(NoTime.UP_ALL_DAY, sky.sun.noTime)
        assertEquals(NoTime.UP_ALL_DAY, sky.twilight.noTime)
        assertMoon(sky, 1, "11:18", "23:14", 45)
    }

    @Test
    fun polarNight() {
        val sky = day(tromso, "2026-12-21", 1)
        assertEquals(NoTime.DOWN_ALL_DAY, sky.sun.noTime)
        // No sunrise, but the sky still gets light for a few hours.
        assertClock("09:31", sky.twilight.rises, 1, 3)
        assertClock("13:53", sky.twilight.sets, 1, 3)
        assertEquals(NoTime.UP_ALL_DAY, sky.moon.noTime)

        val north = day(longyearbyen, "2026-12-21", 1)
        assertEquals(NoTime.DOWN_ALL_DAY, north.sun.noTime)
        assertEquals(NoTime.DOWN_ALL_DAY, north.twilight.noTime)
    }

    @Test
    fun aDayWithoutMoonriseSaysNoneToday() {
        assertEquals(NoTime.NONE_TODAY, day(capeTown, "2026-01-10", 2).moon.noTime)
    }

    @Test
    fun moonPhaseNames() {
        assertEquals(MoonPhase.WAXING_CRESCENT, day(luxembourg, "2026-12-13", 1).moonPhase)
        assertEquals(MoonPhase.WANING_CRESCENT, day(singapore, "2026-04-15", 8).moonPhase)
        assertEquals(MoonPhase.WANING_GIBBOUS, day(capeTown, "2026-07-05", 2).moonPhase)
        assertEquals(MoonPhase.WAXING_GIBBOUS, day(luxembourg, "2026-09-23", 1).moonPhase)
    }

    @Test
    fun lightForHuntingIsTheOffsetAroundSunriseAndSunset() {
        val sky = day(luxembourg, "2026-12-13", 1)
        val light = sky.huntingLight(60)
        assertEquals(sky.sun.rises!! - HOUR, light.rises)
        assertEquals(sky.sun.sets!! + HOUR, light.sets)
        assertEquals(NoTime.DOWN_ALL_DAY, day(tromso, "2026-12-21", 1).huntingLight(60).noTime)
    }

    @Test
    fun theOffsetGoesRoundItsChoices() {
        assertEquals(90, nextHuntingOffset(60))
        assertEquals(0, nextHuntingOffset(120))
        assertEquals("±0 min", offsetText(0))
        assertEquals("±30 min", offsetText(30))
        assertEquals("±1 h", offsetText(60))
        assertEquals("±1 h 30", offsetText(90))
    }

    @Test
    fun clockTextRoundsToTheMinuteAndWraps() {
        assertEquals("08:24", clockText(8 * HOUR + 23 * MINUTE + 31_000, 0))
        assertEquals("00:30", clockText(23 * HOUR + 30 * MINUTE, 3600))
        assertEquals("23:30", clockText(30 * MINUTE, -3600))
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
    }
}
