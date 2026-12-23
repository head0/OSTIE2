package ostie.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ostie.core.Itinerary
import ostie.core.ItineraryKind
import ostie.core.Kinds
import ostie.core.Mission
import ostie.core.Missions
import ostie.core.ObjectId
import ostie.core.Session
import ostie.core.app.LibraryTab
import ostie.core.grid.LatLon
import ostie.core.sky.skyDay
import java.util.Calendar

/** The screens of Menu › Missions (F5, D-110, D-113), one step from the one they go back to. */
sealed interface MissionScreen : LibraryScreen {
    data object All : MissionScreen

    data class Open(
        val id: ObjectId,
    ) : MissionScreen

    /** *Add an itinerary*: its kind first, then the way it is made. */
    data class Add(
        val mission: ObjectId,
        val kind: ItineraryKind,
    ) : MissionScreen

    /** *Take one of my lines*. */
    data class Pick(
        val add: Add,
    ) : MissionScreen

    /** An itinerary's sheet. */
    data class Sheet(
        val mission: ObjectId,
        val line: ObjectId,
    ) : MissionScreen

    /** *Before you go*: the answer, then the figures; the arrows walk its blocks. */
    data class BeforeYouGo(
        val mission: ObjectId,
    ) : MissionScreen

    data class Rename(
        val mission: ObjectId,
        val text: String,
    ) : MissionScreen

    /** The question before deleting: line 0 is Cancel, line 1 Delete. */
    data class Delete(
        val mission: ObjectId,
    ) : MissionScreen

    /** The mission being followed (F6a): which way, turn back, end it. */
    data object Following : MissionScreen

    /** The end of a mission: what was walked, in how long, when, and the track kept. */
    data class Done(
        val name: String,
        val metres: Double?,
        val minutes: Int,
        val at: Long,
        val track: String?,
    ) : MissionScreen
}

/** The lines of a mission, top to bottom; the last row the keys reach is *Before you go*, the button under them. */
sealed interface MissionLine {
    data class Way(
        val index: Int,
    ) : MissionLine

    data object AddWay : MissionLine

    /** The day and the time of leaving: left and right, or − and +, a day or a quarter of an hour. */
    data object Day : MissionLine

    data object Time : MissionLine

    /** Each press, the next pace. */
    data object Pace : MissionLine

    /** Whether the maps and the relief cover every itinerary; touched without maps, *My maps*. */
    data object Maps : MissionLine

    data object Relief : MissionLine

    /** *Send the mission* (F6c): its text to paste, copied. */
    data object Send : MissionLine

    data object Rename : MissionLine

    data object Delete : MissionLine

    data object BeforeYouGo : MissionLine
}

/** The lines of an itinerary's sheet, after its figures. */
sealed interface WayLine {
    data object SeeOnMap : WayLine

    data object EditPoints : WayLine

    /** Each press, the next kind. */
    data object Kind : WayLine

    data object Reverse : WayLine

    data class Point(
        val index: Int,
    ) : WayLine

    data object TakeOut : WayLine
}

/**
 * Menu › Missions (F5a): the list, a mission, adding an itinerary, an itinerary's sheet, *Before you go*. Works by
 * touch and with keys only (F-05), as the other screens of the short menu, through [LibraryController]. Every change is
 * written to the session at once and saved through the host.
 */
class MissionController(
    private val session: () -> Session,
    private val lib: LibraryController,
    private val host: LibraryController.Host,
) {
    // A change written to the session draws the screen again.
    private var changes by mutableStateOf(0)

    fun all(): List<Mission> = changes.let { Missions.all(session().state().objects) }

    fun mission(id: ObjectId): Mission? =
        changes.let {
            val objects = session().state().objects
            objects[id]?.takeIf { it.kind == Kinds.MISSION }?.let { Missions.read(it, objects) }
        }

    fun open(id: ObjectId) = lib.show(MissionScreen.Open(id), 0)

    /** The mission being followed (F6a), when there is one. */
    val follower: Follower? get() = host.follower

    /** Menu › Missions: the mission being followed first, else the list. */
    fun entry(): MissionScreen = if (follower?.state != null) MissionScreen.Following else MissionScreen.All

    /** The itineraries of the mission followed that are still lines. */
    fun followWays(): List<Itinerary> =
        follower
            ?.way()
            ?.first
            ?.itineraries
            ?.filter { !it.missing }
            .orEmpty()

    /** *Start*: follows the main itinerary and records the track (F6a). */
    fun start(m: Mission) {
        if (m.main == null) return host.say(host.text(R.string.no_main_yet))
        host.startMission(m.id)
    }

    /** The sheet of an itinerary, after its points were edited. */
    fun openWay(
        mission: ObjectId,
        line: ObjectId,
    ) = lib.show(MissionScreen.Sheet(mission, line), 0)

    fun lines(m: Mission): List<MissionLine> =
        m.itineraries.indices.map { MissionLine.Way(it) } +
            listOf(
                MissionLine.AddWay,
                MissionLine.Day,
                MissionLine.Time,
                MissionLine.Pace,
                MissionLine.Maps,
                MissionLine.Relief,
                MissionLine.Send,
                MissionLine.Rename,
            ) + (if (session().mayDecide(m.id)) listOf(MissionLine.Delete) else emptyList()) +
            MissionLine.BeforeYouGo

    fun wayLines(
        m: Mission,
        line: ObjectId,
    ): List<WayLine> {
        val way = m.itineraries.firstOrNull { it.line == line } ?: return emptyList()
        if (way.missing) return listOf(WayLine.TakeOut)
        return listOf(WayLine.SeeOnMap, WayLine.EditPoints, WayLine.Kind, WayLine.Reverse) +
            pointsOnTheWay(way.path).indices.map { WayLine.Point(it) } + WayLine.TakeOut
    }

    fun pointsOnTheWay(path: List<LatLon>) = Missions.onTheWay(path, session().state().objects.values)

    /** The lines of the session not yet in the mission: what *Take one of my lines* offers, nearest first. */
    fun lineChoices(mission: ObjectId): List<ostie.core.app.LibraryItem> {
        val inIt =
            mission(mission)
                ?.itineraries
                ?.map { it.line }
                .orEmpty()
                .toSet()
        val objects = session().state().objects
        return lib.items(LibraryTab.SHAPES).filter { objects[it.id]?.kind == Kinds.LINE && it.id !in inIt }
    }

    /** When the mission leaves: its own time, or the next quarter of an hour. */
    fun leave(m: Mission): Long = m.leave ?: (System.currentTimeMillis() / QUARTER + 1) * QUARTER

    /** The end of daylight (civil twilight) at [place] on the local day of [at]; `null` when the sun does not set. */
    fun dark(
        place: LatLon,
        at: Long,
    ): Long? {
        val day = Calendar.getInstance().apply { timeInMillis = at }
        day.set(Calendar.HOUR_OF_DAY, 0)
        day.set(Calendar.MINUTE, 0)
        day.set(Calendar.SECOND, 0)
        day.set(Calendar.MILLISECOND, 0)
        val start = day.timeInMillis
        day.add(Calendar.DAY_OF_MONTH, 1)
        return skyDay(place, start, day.timeInMillis).twilight.sets
    }

    /** Whether the maps on the phone cover every itinerary; `null` for a mission with none. */
    fun mapsCover(m: Mission): Boolean? =
        m.itineraries
            .filter { !it.missing }
            .takeIf { it.isNotEmpty() }
            ?.all { Missions.covered(it.path, host::mapsCover) }

    fun rows(s: MissionScreen): Int =
        when (s) {
            MissionScreen.All -> all().size + 1
            is MissionScreen.Open -> mission(s.id)?.let { lines(it).size } ?: 0
            is MissionScreen.Add -> 5
            is MissionScreen.Pick -> lineChoices(s.add.mission).size
            is MissionScreen.Sheet -> mission(s.mission)?.let { wayLines(it, s.line).size } ?: 0
            is MissionScreen.BeforeYouGo -> BEFORE_YOU_GO_BLOCKS
            is MissionScreen.Rename -> 0
            is MissionScreen.Delete -> 2
            MissionScreen.Following -> followWays().size + 2
            is MissionScreen.Done -> 0
        }

    fun back(s: MissionScreen) {
        when (s) {
            MissionScreen.All -> lib.show(LibraryScreen.Menu, ShortMenuLine.MISSIONS.ordinal)
            is MissionScreen.Open -> lib.show(MissionScreen.All, all().indexOfFirst { it.id == s.id }.coerceAtLeast(0))
            is MissionScreen.Add -> backTo(s.mission, MissionLine.AddWay)
            is MissionScreen.Pick -> lib.show(s.add, ADD_TAKE)
            is MissionScreen.Sheet -> {
                val m = mission(s.mission) ?: return lib.show(MissionScreen.All, 0)
                backTo(s.mission, MissionLine.Way(m.itineraries.indexOfFirst { it.line == s.line }))
            }
            is MissionScreen.BeforeYouGo -> backTo(s.mission, MissionLine.BeforeYouGo)
            is MissionScreen.Rename -> backTo(s.mission, MissionLine.Rename)
            is MissionScreen.Delete -> backTo(s.mission, MissionLine.Delete)
            MissionScreen.Following, is MissionScreen.Done -> lib.close()
        }
    }

    fun confirm(s: MissionScreen) {
        val selected = lib.selected
        when (s) {
            MissionScreen.All -> {
                val all = all()
                if (selected < all.size) return open(all[selected].id)
                val number = Missions.nextNumber(session().state().objects.values)
                val id = Missions.create(session(), host.text(R.string.new_mission_name, number))
                changed()
                open(id)
            }
            is MissionScreen.Open -> {
                val m = mission(s.id) ?: return back(s)
                when (val line = lines(m).getOrNull(selected)) {
                    is MissionLine.Way -> lib.show(MissionScreen.Sheet(m.id, m.itineraries[line.index].line), 0)
                    MissionLine.AddWay -> lib.show(MissionScreen.Add(m.id, kindToAdd(m)), kindToAdd(m).ordinal)
                    MissionLine.Day, MissionLine.Time -> step(s, 1)
                    MissionLine.Pace -> {
                        Missions.setPace(session(), m.id, m.pace.next())
                        changed()
                    }
                    MissionLine.Maps -> if (mapsCover(m) == false) host.openMaps()
                    MissionLine.Relief -> Unit
                    MissionLine.Send -> lib.sendMission(m.id)
                    MissionLine.Rename -> lib.show(MissionScreen.Rename(m.id, m.name), 0)
                    MissionLine.Delete -> lib.show(MissionScreen.Delete(m.id), 0)
                    MissionLine.BeforeYouGo -> lib.show(MissionScreen.BeforeYouGo(m.id), 0)
                    null -> Unit
                }
            }
            is MissionScreen.Add ->
                when (selected) {
                    in ItineraryKind.entries.indices ->
                        lib.show(
                            s.copy(kind = ItineraryKind.entries[selected]),
                            selected,
                        )
                    ADD_DRAW -> {
                        lib.close()
                        host.drawItinerary(s.mission, s.kind)
                    }
                    ADD_TAKE -> lib.show(MissionScreen.Pick(s), 0)
                }
            is MissionScreen.Pick -> {
                val line = lineChoices(s.add.mission).getOrNull(selected) ?: return
                Missions.add(session(), s.add.mission, s.add.kind, line.id)
                changed()
                backTo(s.add.mission, MissionLine.AddWay)
            }
            is MissionScreen.Sheet -> sheet(s)
            is MissionScreen.BeforeYouGo -> Unit
            is MissionScreen.Rename -> {
                val name = s.text.trim()
                if (name.isEmpty()) return
                session().update(s.mission, mapOf(ostie.core.Fields.NAME to name))
                changed()
                back(s)
            }
            MissionScreen.Following -> {
                val f = follower ?: return back(s)
                val ways = followWays()
                when {
                    selected < ways.size -> f.switchTo(ways[selected].line)
                    selected == ways.size -> f.turnBack()
                    else -> return host.endMission()
                }
                host.followChanged()
            }
            is MissionScreen.Done -> back(s)
            is MissionScreen.Delete -> {
                if (selected == 0) return back(s)
                val name = mission(s.mission)?.name.orEmpty()
                session().delete(s.mission)
                changed()
                host.say(host.text(R.string.mission_deleted, name))
                lib.show(MissionScreen.All, 0)
            }
        }
    }

    /** Left and right: the day or the time of leaving; the buttons of the question before deleting. */
    fun tab(
        s: MissionScreen,
        by: Int,
    ) {
        when (s) {
            is MissionScreen.Open -> step(s, by)
            is MissionScreen.Delete -> lib.select((lib.selected + by).coerceIn(0, 1))
            else -> Unit
        }
    }

    /** − and + of the day or the time, also by touch on the line [line]. */
    fun step(
        s: MissionScreen.Open,
        by: Int,
        line: Int = lib.selected,
    ) {
        val m = mission(s.id) ?: return
        // A day on the phone's calendar, so that the clock time stays when the summer time changes.
        val at = Calendar.getInstance().apply { timeInMillis = leave(m) }
        when (lines(m).getOrNull(line)) {
            MissionLine.Day -> at.add(Calendar.DAY_OF_MONTH, by)
            MissionLine.Time -> at.add(Calendar.MINUTE, by * 15)
            else -> return
        }
        lib.select(line)
        Missions.setLeave(session(), m.id, at.timeInMillis)
        changed()
    }

    fun say(text: String) = host.say(text)

    fun setName(
        s: MissionScreen.Rename,
        text: String,
    ) = lib.show(s.copy(text = text), 0)

    private fun sheet(s: MissionScreen.Sheet) {
        val m = mission(s.mission) ?: return back(s)
        val way = m.itineraries.firstOrNull { it.line == s.line } ?: return back(s)
        when (val line = wayLines(m, s.line).getOrNull(lib.selected)) {
            WayLine.SeeOnMap -> {
                lib.close()
                host.seeOnMap(way.path)
            }
            WayLine.EditPoints -> {
                val shape = way.shape ?: return
                lib.close()
                host.editItinerary(m.id, shape)
            }
            WayLine.Kind -> {
                val old = Missions.setKind(session(), m.id, way.line, way.kind.next())
                changed()
                val name =
                    m.itineraries
                        .firstOrNull { it.line == old }
                        ?.shape
                        ?.name
                if (old != null) host.say(host.text(R.string.main_swapped, name ?: "", host.text(kindOf(way.kind))))
            }
            WayLine.Reverse -> {
                Missions.reverse(session(), way.line)
                changed()
                host.say(host.text(R.string.way_reversed))
            }
            is WayLine.Point -> {
                val p = pointsOnTheWay(way.path).getOrNull(line.index)?.point ?: return
                val at = runCatching { LatLon(p.lat ?: return, p.lon ?: return) }.getOrNull() ?: return
                lib.close()
                host.seeOnMap(listOf(at))
            }
            WayLine.TakeOut -> {
                Missions.takeOut(session(), m.id, way.line)
                changed()
                lib.show(MissionScreen.Open(m.id), 0)
            }
            null -> Unit
        }
    }

    /** The kind a new itinerary starts on: the main first, then a return, then an alternative. */
    private fun kindToAdd(m: Mission): ItineraryKind =
        when {
            m.itineraries.none { it.kind == ItineraryKind.MAIN } -> ItineraryKind.MAIN
            m.itineraries.none { it.kind == ItineraryKind.RETURN } -> ItineraryKind.RETURN
            else -> ItineraryKind.ALT
        }

    fun backToSend(mission: ObjectId) = backTo(mission, MissionLine.Send)

    private fun backTo(
        mission: ObjectId,
        line: MissionLine,
    ) {
        val m = mission(mission) ?: return lib.show(MissionScreen.All, 0)
        lib.show(MissionScreen.Open(mission), lines(m).indexOf(line).coerceAtLeast(0))
    }

    private fun changed() {
        host.objectsChanged()
        changes++
    }

    companion object {
        /** The lines of *Add an itinerary* after the three kinds. */
        const val ADD_DRAW = 3
        const val ADD_TAKE = 4

        /** The answer, the main, the return, the alternatives, the maps. */
        const val BEFORE_YOU_GO_BLOCKS = 5

        private const val QUARTER = 15 * 60_000L
    }
}
