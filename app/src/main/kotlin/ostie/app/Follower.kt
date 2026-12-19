package ostie.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ostie.core.Following
import ostie.core.ItineraryKind
import ostie.core.Kinds
import ostie.core.Mission
import ostie.core.Missions
import ostie.core.ObjectId
import ostie.core.Place
import ostie.core.Plan
import ostie.core.Session
import ostie.core.app.PathRelief
import ostie.core.grid.LatLon
import java.io.File

/** What the banner of a mission being followed shows (F6a, D-113). */
data class FollowInfo(
    val kind: ItineraryKind,
    val reversed: Boolean,
    /** There is a fix: `false` until the first one, the banner then waits for the GPS. */
    val fix: Boolean,
    /** Over 100 m from the way: the arrow then points at its nearest point. */
    val off: Boolean = false,
    val offMetres: Double = 0.0,
    val arrived: Boolean = false,
    /** Magnetic bearing of the way 100 m ahead, or of its nearest point when off it. */
    val bearing: Double? = null,
    val nextName: String? = null,
    val nextMetres: Double? = null,
    val leftMetres: Double = 0.0,
    /** `null` where the relief does not cover the way. */
    val leftMinutes: Int? = null,
    /** Milliseconds since 1970; `null` without a time of daylight or without the relief. */
    val backAt: Long? = null,
    val darkAt: Long? = null,
    val turnBackAt: Long? = null,
    /** The time is the latest to leave the end of the main (the whole main fits), not a place to turn back at. */
    val turnBackAtEnd: Boolean = false,
    /** Me to the nearest point of the way, for the dashed line; empty when on the way. */
    val guide: List<LatLon> = emptyList(),
    /** The line followed, drawn thicker. */
    val line: ObjectId? = null,
)

/**
 * The mission being followed (F6a): which itinerary, which way, since when, kept in [file] so that it comes back with
 * the track after the process was killed (the track's marker file does the same for the track, [TrackKeeper]).
 * [update] works [info] out from a fix. Main thread only, like the session.
 */
class Follower(
    private val file: File,
    private val session: () -> Session,
    private val along: (List<LatLon>) -> PathRelief.Along?,
    private val dark: (LatLon, Long) -> Long?,
    private val bearing: (LatLon, LatLon) -> Double,
) {
    var state by mutableStateOf<Following.State?>(null)
        private set
    var info by mutableStateOf<FollowInfo?>(null)
        private set

    /** The banner is tucked to the edge of the screen by its small arrow (D-113). */
    var tucked by mutableStateOf(false)

    /** The distance done on the way, so that a way that passes twice by a place keeps the progress made. */
    private var done: Double? = null
    private var plan: Plan? = null

    /** When the plan was last tried: the relief may not be read yet when following comes back at start. */
    private var planTried = 0L
    private var lastMe: LatLon? = null

    /** The mission and the itinerary now followed, with its places in the direction walked. */
    fun way(): Triple<Mission, ostie.core.Itinerary, List<LatLon>>? {
        val s = state ?: return null
        val objects = session().state().objects
        val m =
            objects[s.mission]?.takeIf { it.kind == Kinds.MISSION }?.let { Missions.read(it, objects) } ?: return null
        val it = m.itineraries.firstOrNull { it.line == s.line && !it.missing } ?: return null
        return Triple(m, it, if (s.reversed) Following.reversed(it.path) else it.path)
    }

    /** Starts following the main itinerary of [mission]; `false` when it has none. */
    fun start(
        mission: ObjectId,
        now: Long,
    ): Boolean {
        val objects = session().state().objects
        val m =
            objects[mission]?.takeIf { it.kind == Kinds.MISSION }?.let { Missions.read(it, objects) } ?: return false
        val main = m.main ?: return false
        set(Following.State(mission, main.line, false, now))
        // Starting on a loop one stands at its start: the end of it is not where one is (switching or turning back
        // joins the way from where one is, so `done` stays unknown there).
        done = 0.0
        return true
    }

    /** After the process came back: following goes on until it is ended, as long as the mission is still there. */
    fun restore() {
        val read = file.takeIf { it.exists() }?.readText()?.let(Following.State::read)
        if (read == null) return file.delete().let { }
        state = read
        if (way() == null) gone() else refreshPlan()
    }

    /** Runs when following ended by itself: the itinerary or the mission is no longer there (the screen says so). */
    var onGone: () -> Unit = {}

    private fun gone() {
        end()
        onGone()
    }

    fun end() {
        state = null
        info = null
        done = null
        plan = null
        file.delete()
    }

    fun switchTo(line: ObjectId) {
        val s = state ?: return
        set(s.copy(line = line, reversed = false))
    }

    /** The same itinerary the other way, from where one is. */
    fun turnBack() {
        val s = state ?: return
        set(s.copy(reversed = !s.reversed))
    }

    /** How far the nearest point of [line] is from the last fix, in metres; `null` without a fix or a missing line. */
    fun distanceTo(line: ObjectId): Double? {
        val me = lastMe ?: return null
        val path =
            way()
                ?.first
                ?.itineraries
                ?.firstOrNull { it.line == line && !it.missing }
                ?.path ?: return null
        return Following.locate(path, me)?.off
    }

    private fun set(s: Following.State) {
        state = s
        done = null
        file.writeText(s.write())
        refreshPlan()
    }

    /** The end of daylight and the latest time to turn back, from the time following started (D-113). */
    private fun refreshPlan(now: Long = System.currentTimeMillis()) {
        planTried = now
        val s = state ?: return
        val (m, _, _) = way() ?: return
        val main = m.main
        val start = main?.path?.firstOrNull()
        val mainAlong = main?.let { along(it.path) }
        plan =
            if (start == null || mainAlong == null) {
                null
            } else {
                Plan.of(
                    s.startedAt,
                    mainAlong,
                    m.firstReturn?.let { along(it.path) },
                    m.pace,
                    dark(start, s.startedAt),
                )
            }
    }

    /** Works [info] out for a fix; [now] comes from the phone. */
    fun update(
        me: LatLon?,
        now: Long,
    ) {
        val s = state ?: return
        lastMe = me
        val (m, it, path) = way() ?: return gone()
        if (me == null) {
            info = FollowInfo(it.kind, s.reversed, false, line = it.line)
            return
        }
        if (plan == null && now - planTried > PLAN_RETRY_MS) refreshPlan(now)
        val p: Place = Following.locate(path, me, done) ?: return
        val off = Following.offTheWay(p)
        if (!off) done = p.along
        val target = if (off) p.nearest else Following.ahead(path, p)
        val way = along(path)
        val minutes = way?.let { w -> Following.minutesLeft(w, p.along, m.pace) }
        val next = Following.next(Missions.onTheWay(path, session().state().objects.values), p)
        // Back by the return when following the main on, else by the end of this way.
        val ret = if (it.kind == ItineraryKind.MAIN && !s.reversed) m.firstReturn?.let { r -> along(r.path) } else null
        val back = minutes?.let { now + (it + (ret?.let { r -> Missions.minutes(r, m.pace) } ?: 0)) * MINUTE }
        info =
            FollowInfo(
                it.kind,
                s.reversed,
                true,
                off,
                p.off,
                Following.arrived(path, p),
                bearing(me, target),
                next?.point?.name,
                next?.let { n -> n.along - p.along },
                Following.length(path) - p.along,
                minutes,
                back,
                plan?.dark,
                plan?.takeIf { _ -> it.kind == ItineraryKind.MAIN && !s.reversed }?.turnBack?.at,
                plan?.turnBack?.atTheEnd == true,
                if (off) listOf(me, p.nearest) else emptyList(),
                it.line,
            )
    }

    private companion object {
        const val MINUTE = 60_000L
        const val PLAN_RETRY_MS = 10_000L
    }
}
