package ostie.core.app

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.map.Terrain

/**
 * Climb, descent and elevation profile along a bent path, a line or a recorded track (F7, D-108), the same way on
 * both phones. The relief is read ON the path: samples at regular distances along its real legs, never along chords
 * across the bends. The platform gives `elevation(place)`, `null` outside the relief.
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

    /** Most samples read for one path: a path over `(MAX_SAMPLES - 1) * STEP_METERS` = 50 km gets a longer step. */
    const val MAX_SAMPLES = 2000

    /**
     * `null` for less than two places, or when any sample is outside the relief: no figure rather than a wrong one.
     * The step is 25 m, so a 30 km track is read every 25 m (1,201 samples); it only grows above 50 km (100 km: 50 m).
     * Every sample lies on the path, so switchbacks count in the climb.
     */
    fun along(
        path: List<LatLon>,
        elevation: (LatLon) -> Double?,
    ): Along? {
        if (path.size < 2) return null
        val legs = path.zipWithNext { a, b -> UtmProjection.distanceMeters(a, b) }
        val total = legs.sum()
        val n = (total / STEP_METERS).toInt().plus(1).coerceIn(2, MAX_SAMPLES)
        val step = total / (n - 1)
        val elevations = ArrayList<Double>(n)
        val distances = ArrayList<Double>(n)
        var leg = 0
        var legStart = 0.0
        for (i in 0 until n) {
            val at = if (i == n - 1) total else i * step
            while (leg < legs.lastIndex && legStart + legs[leg] < at) legStart += legs[leg++]
            val t = if (legs[leg] > 0) ((at - legStart) / legs[leg]).coerceIn(0.0, 1.0) else 0.0
            val a = path[leg]
            val b = path[leg + 1]
            elevations += elevation(LatLon(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t)) ?: return null
            distances += at
        }
        return Along(elevations, distances, Terrain.climb(elevations), total)
    }
}
