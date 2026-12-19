package ostie.core

import ostie.core.app.PathRelief
import ostie.core.app.Walking
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.map.Terrain
import kotlin.math.roundToInt

/** Where a position falls on a way: [along] it from its start, [off] it in metres, and the [nearest] point of it. */
data class Place(
    val along: Double,
    val off: Double,
    val nearest: LatLon,
)

/**
 * Following a mission (F6, D-110, D-113): pure maths on the itinerary followed, a list of places from its start to its
 * end. Turning back is the same list in reverse ([reversed]); an alternative or a return is another list. The phone
 * keeps the rest: which itinerary, which way, since when ([State]).
 */
object Following {
    /** Beyond this from the way, one is off it (D-113: 100 m, since the GPS wanders under trees). */
    const val OFF_THE_WAY_METRES = 100.0

    /** The banner's arrow points at the way this far ahead, so that it turns with the bends (design, pick 4). */
    const val AHEAD_METRES = 100.0

    /** At the end of the way, within this of it. */
    const val ARRIVED_METRES = 30.0

    /** Two places this near the nearest are both taken for it: a way that crosses itself keeps the progress made. */
    private const val TIE_METRES = 10.0

    fun length(path: List<LatLon>): Double = path.zipWithNext { a, b -> UtmProjection.distanceMeters(a, b) }.sum()

    fun reversed(path: List<LatLon>): List<LatLon> = path.reversed()

    /**
     * Where [me] is on [path]; `null` for less than two places. [near] is the distance already done: when the way
     * passes twice by the same place (out and back, or a loop ending at its start), the one nearest to it is taken, else the first.
     */
    fun locate(
        path: List<LatLon>,
        me: LatLon,
        near: Double? = null,
    ): Place? {
        if (path.size < 2) return null
        var start = 0.0
        val all =
            (0 until path.lastIndex).map { i ->
                val len = UtmProjection.distanceMeters(path[i], path[i + 1])
                val (t, off) = Missions.onSide(me, path[i], path[i + 1])
                val at =
                    LatLon(
                        path[i].lat + (path[i + 1].lat - path[i].lat) * t,
                        path[i].lon + (path[i + 1].lon - path[i].lon) * t,
                    )
                Place(start + t * len, off, at).also { start += len }
            }
        val best = all.minOf { it.off }
        val ties = all.filter { it.off <= best + TIE_METRES }
        return if (near == null) ties.first() else ties.minBy { kotlin.math.abs(it.along - near) }
    }

    fun offTheWay(p: Place): Boolean = p.off > OFF_THE_WAY_METRES

    /** At the end of [path] and on it. */
    fun arrived(
        path: List<LatLon>,
        p: Place,
    ): Boolean = !offTheWay(p) && length(path) - p.along <= ARRIVED_METRES

    /** The place [AHEAD_METRES] farther along [path] from [p], or its end. */
    fun ahead(
        path: List<LatLon>,
        p: Place,
    ): LatLon {
        var left = AHEAD_METRES
        var from = p.nearest
        for (to in rest(path, p).drop(1)) {
            val d = UtmProjection.distanceMeters(from, to)
            if (d >= left && d > 0) {
                val t = left / d
                return LatLon(from.lat + (to.lat - from.lat) * t, from.lon + (to.lon - from.lon) * t)
            }
            left -= d
            from = to
        }
        return path.last()
    }

    /** The way from [p] to the end: [p]'s nearest point, then the places after it. */
    fun rest(
        path: List<LatLon>,
        p: Place,
    ): List<LatLon> {
        var start = 0.0
        val after =
            path.drop(1).filterIndexed { i, _ ->
                start += UtmProjection.distanceMeters(path[i], path[i + 1])
                start > p.along
            }
        return listOf(p.nearest) + after
    }

    /** The first of [points] (in order along the way) that is still ahead of [p]. */
    fun next(
        points: List<OnTheWay>,
        p: Place,
    ): OnTheWay? = points.firstOrNull { it.along > p.along + 1.0 }

    /**
     * Minutes to walk what is left of [way] from [done] metres, at [pace]: `Walking` over the climb of the samples
     * still ahead (D-91 point 3), so that a hill already climbed no longer counts.
     */
    fun minutesLeft(
        way: PathRelief.Along,
        done: Double,
        pace: Pace,
    ): Int {
        val left = (way.lengthMeters - done).coerceAtLeast(0.0)
        if (left == 0.0) return 0
        val ahead = way.elevations.filterIndexed { i, _ -> way.distances[i] >= done }
        return ((Walking.minutes(left, Terrain.climb(ahead)) ?: 0) * pace.factor).roundToInt()
    }

    /**
     * What the phone keeps of a mission being followed (a line in a small file): the mission, the itinerary, whether
     * it is walked back ([reversed]) and when it started, milliseconds since 1970.
     */
    data class State(
        val mission: ObjectId,
        val line: ObjectId,
        val reversed: Boolean,
        val startedAt: Long,
    ) {
        fun write(): String = "${mission.value} ${line.value} $reversed $startedAt"

        companion object {
            fun read(text: String): State? {
                val w = text.trim().split(' ')
                if (w.size != 4 || w[2] !in setOf("true", "false")) return null
                return State(ObjectId(w[0]), ObjectId(w[1]), w[2] == "true", w[3].toLongOrNull() ?: return null)
            }
        }
    }
}
