package ostie.core.app

import ostie.core.map.Terrain
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Walking time by the hiking clubs' rule (D-91 point 3, ADR 0009): 4 km/h on the flat, 300 m an hour up,
 * 500 m an hour down; the longer of the flat time and the climbing time, plus half the shorter.
 *
 * How the descent enters, as the ADR writes it ("300 m an hour up, 500 m an hour down"): the climbing time is
 * the hours up plus the hours down, `up / 300 + down / 500`, and that sum is what is set against the flat time.
 * The rule is an estimate for a walker with a light bag on paths; it is shown with "≈".
 */
object Walking {
    const val FLAT_METERS_AN_HOUR = 4000.0
    const val UP_METERS_AN_HOUR = 300.0
    const val DOWN_METERS_AN_HOUR = 500.0

    /**
     * Minutes for [lengthMeters] with the height gained and lost of [climb]; `null` when the climb is not known
     * (outside the relief): no time rather than a wrong one.
     */
    fun minutes(
        lengthMeters: Double,
        climb: Terrain.Climb?,
    ): Int? {
        if (climb == null) return null
        val flat = lengthMeters / FLAT_METERS_AN_HOUR
        val vertical = climb.up / UP_METERS_AN_HOUR + climb.down / DOWN_METERS_AN_HOUR
        return ((max(flat, vertical) + min(flat, vertical) / 2) * 60).roundToInt()
    }

    /** "≈ 12 min" under an hour; "≈ 2 h 10" above, to five minutes, since the rule is no finer than that. */
    fun text(minutes: Int): String {
        if (minutes < 60) return "≈ ${max(minutes, 1)} min"
        val rounded = (minutes / 5.0).roundToInt() * 5
        val left = rounded % 60
        return if (left == 0) "≈ ${rounded / 60} h" else "≈ ${rounded / 60} h ${left.toString().padStart(2, '0')}"
    }
}
