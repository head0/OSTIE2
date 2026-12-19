package ostie.core

import ostie.core.app.PathRelief
import ostie.core.app.Walking
import ostie.core.map.Terrain
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The latest time to turn back on the main itinerary (D-113): from there, walking the main back the same way to its
 * start gets there by the end of daylight. [metres] is how far along the main that is. [at] is `null` when it is
 * already dark, or past it, at the leaving time: there is no time to turn back.
 *
 * The time holds for someone at the planned pace or behind it. Someone ahead of it is farther along at that time,
 * with a longer way back: for them it is late.
 */
data class TurnBack(
    val at: Long?,
    val metres: Double,
    /**
     * The whole main fits: [at] is the latest time to leave its end, by the first return when there is one
     * ([byReturn]), else by the main walked back. With a return longer than the time left, it can be before arriving.
     */
    val atTheEnd: Boolean,
    val byReturn: Boolean,
)

/**
 * *Before you go* (F5, D-110, D-113): leaving, arriving at the end of the main, back by the first return, the end of
 * daylight and the margin. Times are milliseconds since 1970.
 *
 * - **Back** is the end of the main then the whole return; with no return, the end of the main.
 * - **Margin** is the end of daylight minus *back*, in minutes; below zero, how late.
 * - **Turning back:** at a place `x` along the main, walking on to it takes `out(x)` from the start and walking back
 *   to the start takes `back(x)`, both by `Walking` at the pace, the climb of the way back being the descent of the
 *   way out and the other way round. Turning back at `x` is in time if `leave + out(x) <= dark - back(x)`. The latest
 *   time to turn back is where the two meet: `leave + out(x)` at the farthest `x` that is still in time. When the end
 *   of the main is in time, it is the latest time to leave the end: `dark` minus the first return's walking time when
 *   there is a return, since that is the way the plan goes back, else `dark - back(end)`.
 * - With no end of daylight (the sun does not set, or no time is known), no margin and no time to turn back.
 */
data class Plan(
    val leave: Long,
    val arrive: Long,
    val back: Long,
    val hasReturn: Boolean,
    val dark: Long?,
    val marginMinutes: Int?,
    val turnBack: TurnBack?,
) {
    /** `null` with no end of daylight. */
    val beforeDark: Boolean? get() = dark?.let { back <= it }

    companion object {
        fun of(
            leave: Long,
            main: PathRelief.Along,
            ret: PathRelief.Along?,
            pace: Pace,
            dark: Long?,
        ): Plan {
            val arrive = leave + Missions.minutes(main, pace) * MINUTE
            val back = arrive + (ret?.let { Missions.minutes(it, pace) } ?: 0) * MINUTE
            return Plan(
                leave,
                arrive,
                back,
                ret != null,
                dark,
                dark?.let { ((it - back) / MINUTE).toInt() },
                dark?.let { turnBack(leave, main, ret, pace, it) },
            )
        }

        private fun turnBack(
            leave: Long,
            main: PathRelief.Along,
            ret: PathRelief.Along?,
            pace: Pace,
            dark: Long,
        ): TurnBack {
            if (leave >= dark) return TurnBack(null, 0.0, false, false)
            val end = ret?.let { dark - Missions.minutes(it, pace) * MINUTE }
            val d = main.distances
            val e = main.elevations

            fun minutes(
                metres: Double,
                up: Double,
                down: Double,
            ) = ((Walking.minutes(metres, Terrain.Climb(up, down)) ?: 0) * pace.factor).roundToInt() * MINUTE

            // The climb of the way so far, as `Terrain.climb` counts it, one sample at a time.
            var up = 0.0
            var down = 0.0
            var reference = e.first()
            var lastOut = leave
            for (i in d.indices) {
                val change = e[i] - reference
                if (abs(change) >= Terrain.CLIMB_THRESHOLD) {
                    if (change > 0) up += change else down -= change
                    reference = e[i]
                }
                val out = leave + minutes(d[i], up, down)
                val latest = dark - minutes(d[i], down, up)
                if (out > latest) return TurnBack(lastOut, d[(i - 1).coerceAtLeast(0)], false, false)
                if (i == d.lastIndex) return TurnBack(end ?: latest, d[i], true, end != null)
                lastOut = out
            }
            return TurnBack(end ?: lastOut, d.last(), true, end != null)
        }

        private const val MINUTE = 60_000L
    }
}
