package ostie.core.app

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.map.Terrain
import kotlin.math.roundToInt

/**
 * Climb, descent and elevation profile along a bent path, a line or a recorded track (F7, D-108), read leg by leg,
 * the same way on both phones. The platform gives `profile(from, to, samples)`, altitudes at regular steps on one
 * straight leg, `null` where the relief does not cover it.
 */
object PathRelief {
    /** What the relief says along a path; [distances] is metres from the start, one per altitude. */
    data class Along(
        val elevations: List<Double>,
        val distances: List<Double>,
        val climb: Terrain.Climb,
        val lengthMeters: Double,
    )

    const val STEP_METERS = 25.0
    const val MAX_LEG_SAMPLES = 120
    const val MAX_LEGS = 100
    const val MAX_SAMPLES = 400

    /**
     * `null` for less than two places, or when any leg is outside the relief: no figure rather than a wrong one.
     * A path of more than [MAX_LEGS] legs is thinned evenly (a recorded track has thousands of points) and the
     * samples stay near [MAX_SAMPLES], so a long track costs about as much as a short one.
     */
    fun along(
        path: List<LatLon>,
        profile: (from: LatLon, to: LatLon, samples: Int) -> List<Double>?,
    ): Along? {
        if (path.size < 2) return null
        val kept =
            if (path.size - 1 <=
                MAX_LEGS
            ) {
                path
            } else {
                List(MAX_LEGS + 1) { path[(it * (path.size - 1).toDouble() / MAX_LEGS).roundToInt()] }
            }
        val perLeg = (MAX_SAMPLES / (kept.size - 1)).coerceIn(2, MAX_LEG_SAMPLES)
        val elevations = mutableListOf<Double>()
        val distances = mutableListOf<Double>()
        var done = 0.0
        for ((a, b) in kept.zipWithNext()) {
            val leg = UtmProjection.distanceMeters(a, b)
            val n = (leg / STEP_METERS).toInt().coerceIn(2, perLeg)
            val part = profile(a, b, n) ?: return null
            // The leg's first sample is the previous leg's last.
            for (i in (if (elevations.isEmpty()) 0 else 1) until n) {
                elevations += part[i]
                distances += done + leg * i / (n - 1)
            }
            done += leg
        }
        return Along(elevations, distances, Terrain.climb(elevations), length(path))
    }
}
