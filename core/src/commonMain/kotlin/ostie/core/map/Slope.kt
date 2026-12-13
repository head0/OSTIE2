package ostie.core.map

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/** The way a slope faces, to an eighth of a turn from north. The platforms write the letters. */
enum class Facing { N, NE, E, SE, S, SW, W, NW }

/** How steep the ground is at a place, and which way it goes down; `facing` is `null` on flat ground. */
data class Slope(
    val degrees: Int,
    val percent: Int,
    val facing: Facing?,
) {
    /** `18° (32 %)`. */
    fun text(): String = "$degrees° ($percent %)"

    companion object {
        /** Metres from the place to the altitudes read around it. */
        private const val STEP_M = 20.0

        /** Under this many degrees the way down is the grain of the data: flat ground faces nowhere. */
        private const val FLAT_DEGREES = 2

        /**
         * The slope at `place` from the eight altitudes 20 m around it (a square of 40 m, 25 m pixels
         * in the ready-made relief files), each side weighed 1, 2, 1 (Horn's formula, the one of GIS
         * tools) so that one noisy cell counts little. `null` if any of the eight has no altitude:
         * no relief here, or its edge. `facing` is from true north.
         */
        fun at(
            place: LatLon,
            elevation: (LatLon) -> Double?,
        ): Slope? {
            // The altitude `east` and `north` steps away from the place.
            fun z(
                east: Int,
                north: Int,
            ): Double? {
                var p = place
                if (north != 0) p = UtmProjection.destination(p, if (north > 0) 0.0 else 180.0, STEP_M)
                if (east != 0) p = UtmProjection.destination(p, if (east > 0) 90.0 else 270.0, STEP_M)
                return elevation(p)
            }
            val nw = z(-1, 1) ?: return null
            val n = z(0, 1) ?: return null
            val ne = z(1, 1) ?: return null
            val w = z(-1, 0) ?: return null
            val e = z(1, 0) ?: return null
            val sw = z(-1, -1) ?: return null
            val s = z(0, -1) ?: return null
            val se = z(1, -1) ?: return null
            val east = (ne + 2 * e + se - (nw + 2 * w + sw)) / (8 * STEP_M)
            val north = (nw + 2 * n + ne - (sw + 2 * s + se)) / (8 * STEP_M)
            val rise = hypot(east, north)
            val degrees = (atan(rise) * 180 / PI).roundToInt()
            val down = atan2(-east, -north) * 180 / PI
            val facing = if (degrees < FLAT_DEGREES) null else Facing.entries[(down / 45).roundToInt().mod(8)]
            return Slope(degrees, (rise * 100).roundToInt(), facing)
        }
    }
}
