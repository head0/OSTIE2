package ostie.core.grid

import kotlin.math.roundToInt

/** How bearings are written, the same on both phones: degrees, or mils with 6400 to the turn (D-91). */
enum class AngleUnit(
    private val turn: Int,
    private val digits: Int,
) {
    DEGREES(360, 3),
    MILS(6400, 4),
    ;

    /** A bearing given in degrees (0 to 360), in this unit, a whole number from 0 to under a full turn. */
    fun value(degrees: Double): Int = (degrees * turn / 360).roundToInt().mod(turn)

    /** `045°` or `0800 mil`: always as many figures, as on a hand compass. */
    fun format(degrees: Double): String {
        val figures = value(degrees).toString().padStart(digits, '0')
        return if (this == DEGREES) "$figures°" else "$figures mil"
    }

    companion object {
        fun degreesToMils(degrees: Double): Double = degrees * 6400 / 360

        fun milsToDegrees(mils: Double): Double = mils * 360 / 6400

        /** The bearing the other way along the same line, in degrees. */
        fun back(degrees: Double): Double = (degrees + 180).mod(360.0)

        /** The saved choice, by its name; degrees when none or unknown. */
        fun read(saved: String?): AngleUnit = entries.firstOrNull { it.name == saved } ?: DEGREES
    }
}
