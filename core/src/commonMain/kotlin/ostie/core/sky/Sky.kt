package ostie.core.sky

import ostie.core.grid.LatLon
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Sun and moon (block F2), from the Astronomical Almanac's low-precision formulas: the sun good to about
 * a hundredth of a degree, the moon to about a third of a degree. Instants are milliseconds since 1970 (UTC).
 */

/** Why there is no time to write. */
enum class NoTime { NONE_TODAY, UP_ALL_DAY, DOWN_ALL_DAY }

/** When something comes up and goes down during one local day. */
data class Passage(
    val rises: Long?,
    val sets: Long?,
    /** Up at the start of the day; with neither time, up all day. */
    val upAtStart: Boolean,
) {
    /** What to say for a time that is null. */
    val noTime: NoTime
        get() =
            when {
                rises != null || sets != null -> NoTime.NONE_TODAY
                upAtStart -> NoTime.UP_ALL_DAY
                else -> NoTime.DOWN_ALL_DAY
            }
}

enum class MoonPhase {
    NEW,
    WAXING_CRESCENT,
    FIRST_QUARTER,
    WAXING_GIBBOUS,
    FULL,
    WANING_GIBBOUS,
    LAST_QUARTER,
    WANING_CRESCENT,
}

data class SkyDay(
    /** Sunrise and sunset. */
    val sun: Passage,
    /** Civil twilight: `rises` is the first light, `sets` the end of daylight. */
    val twilight: Passage,
    val moon: Passage,
    /** Lit part of the moon's disc in the middle of the day, percent. */
    val moonLit: Int,
    val moonPhase: MoonPhase,
) {
    /** The light for hunting: `offsetMinutes` before sunrise and after sunset. It permits nothing. */
    fun huntingLight(offsetMinutes: Int): Passage =
        Passage(
            sun.rises?.minus(offsetMinutes * MINUTE),
            sun.sets?.plus(offsetMinutes * MINUTE),
            sun.upAtStart,
        )
}

/** The sky at `place` between `dayStart` and `dayEnd`, the local midnights the platform gives. */
fun skyDay(
    place: LatLon,
    dayStart: Long,
    dayEnd: Long,
): SkyDay {
    val noon = days(dayStart + (dayEnd - dayStart) / 2)
    val moon = moon(noon)
    val elongation = turn(moon.longitude - sunLongitude(noon))
    val apart = cos(moon.latitude.rad) * cos(elongation.rad)
    return SkyDay(
        sun = passage(dayStart, dayEnd) { sunAltitude(place, it) - SUN_HORIZON },
        twilight = passage(dayStart, dayEnd) { sunAltitude(place, it) - CIVIL_TWILIGHT },
        moon = passage(dayStart, dayEnd) { moonAboveHorizon(place, it) },
        moonLit = ((1 - apart) / 2 * 100).roundToInt(),
        moonPhase = MoonPhase.entries[(elongation / 45).roundToInt() % 8],
    )
}

/** "08:24", for a zone `utcOffsetSeconds` ahead of UTC at that instant. */
fun clockText(
    at: Long,
    utcOffsetSeconds: Int,
): String {
    val minute = (at + utcOffsetSeconds * 1000L + MINUTE / 2).floorDiv(MINUTE).mod(24 * 60)
    return "${two(minute / 60)}:${two(minute % 60)}"
}

/** The choices for the light for hunting, in minutes. */
val HUNTING_OFFSETS = listOf(0, 15, 30, 45, 60, 90, 120)
const val DEFAULT_HUNTING_OFFSET = 60

fun nextHuntingOffset(minutes: Int): Int = HUNTING_OFFSETS.firstOrNull { it > minutes } ?: HUNTING_OFFSETS.first()

fun offsetText(minutes: Int): String =
    when {
        minutes < 60 -> "±$minutes min"
        minutes % 60 == 0 -> "±${minutes / 60} h"
        else -> "±${minutes / 60} h ${two(minutes % 60)}"
    }

private fun two(n: Int) = n.toString().padStart(2, '0')

private const val MINUTE = 60_000L
private const val STEP = 10 * MINUTE

/** Refraction and the sun's radius: the upper edge is on the horizon. */
private const val SUN_HORIZON = -0.833
private const val CIVIL_TWILIGHT = -6.0

/** The first rise and set in the day. A body that grazes the horizon for less than 10 minutes is missed. */
private fun passage(
    from: Long,
    to: Long,
    above: (days: Double) -> Double,
): Passage {
    fun up(at: Long) = above(days(at)) > 0
    var rises: Long? = null
    var sets: Long? = null
    val upAtStart = up(from)
    var before = from
    var wasUp = upAtStart
    while (before < to) {
        val after = minOf(before + STEP, to)
        val isUp = up(after)
        if (isUp != wasUp) {
            var low = before
            var high = after
            while (high - low > 1000) {
                val middle = (low + high) / 2
                if (up(middle) == wasUp) low = middle else high = middle
            }
            if (isUp) rises = rises ?: high else sets = sets ?: high
        }
        before = after
        wasUp = isUp
    }
    return Passage(rises, sets, upAtStart)
}

/** Days since 2000-01-01 12:00. */
private fun days(at: Long): Double = at / 86_400_000.0 - 10_957.5

private val Double.rad get() = this * PI / 180

private fun turn(degrees: Double) = degrees - 360 * floor(degrees / 360)

private fun obliquity(n: Double) = 23.439 - 0.0000004 * n

private fun sunLongitude(n: Double): Double {
    val anomaly = (357.528 + 0.9856003 * n).rad
    return 280.460 + 0.9856474 * n + 1.915 * sin(anomaly) + 0.020 * sin(2 * anomaly)
}

private fun sunAltitude(
    place: LatLon,
    n: Double,
): Double = altitude(place, n, sunLongitude(n), 0.0)

private class Moon(
    val longitude: Double,
    val latitude: Double,
    val parallax: Double,
)

private fun moon(n: Double): Moon {
    val t = n / 36_525

    fun s(
        a: Double,
        b: Double,
    ) = sin((a + b * t).rad)

    fun c(
        a: Double,
        b: Double,
    ) = cos((a + b * t).rad)
    return Moon(
        longitude =
            218.32 + 481267.881 * t + 6.29 * s(135.0, 477198.87) - 1.27 * s(259.3, -413335.36) +
                0.66 * s(235.7, 890534.22) + 0.21 * s(269.9, 954397.74) - 0.19 * s(357.5, 35999.05) -
                0.11 * s(186.5, 966404.03),
        latitude =
            5.13 * s(93.3, 483202.02) + 0.28 * s(228.2, 960400.89) - 0.28 * s(318.3, 6003.15) -
                0.17 * s(217.6, -407332.21),
        parallax =
            0.9508 + 0.0518 * c(135.0, 477198.87) + 0.0095 * c(259.3, -413335.36) +
                0.0078 * c(235.7, 890534.22) + 0.0028 * c(269.9, 954397.74),
    )
}

/** Degrees the moon's upper edge is above the horizon, with refraction and parallax. */
private fun moonAboveHorizon(
    place: LatLon,
    n: Double,
): Double {
    val moon = moon(n)
    return altitude(place, n, moon.longitude, moon.latitude) - (0.7275 * moon.parallax - 0.5667)
}

/** Degrees above the horizon, seen from the centre of the Earth, of a point given on the ecliptic. */
private fun altitude(
    place: LatLon,
    n: Double,
    longitude: Double,
    latitude: Double,
): Double {
    val tilt = obliquity(n).rad
    val l = longitude.rad
    val b = latitude.rad
    val x = cos(b) * cos(l)
    val y = cos(tilt) * cos(b) * sin(l) - sin(tilt) * sin(b)
    val z = sin(tilt) * cos(b) * sin(l) + cos(tilt) * sin(b)
    val rightAscension = atan2(y, x)
    val declination = asin(z)
    val hourAngle = (280.46061837 + 360.98564736629 * n + place.lon).rad - rightAscension
    return asin(
        sin(place.lat.rad) * sin(declination) + cos(place.lat.rad) * cos(declination) * cos(hourAngle),
    ) * 180 / PI
}
