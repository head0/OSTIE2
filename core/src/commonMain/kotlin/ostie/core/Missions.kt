package ostie.core

import ostie.core.app.PathRelief
import ostie.core.app.Walking
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.log.isoUtc
import ostie.core.log.parseIsoUtc
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt

/** The three kinds of itinerary of a mission (D-110): the way planned, another way to its end, a way to a fallback. */
enum class ItineraryKind(
    val field: String,
) {
    MAIN(Fields.MAIN),
    ALT(Fields.ALT),
    RETURN(Fields.RETURN),
    ;

    fun next(): ItineraryKind = entries[(ordinal + 1) % entries.size]
}

/** The walking pace of a mission (D-113, pick 8): its walking times are those of `Walking` times [factor]. */
enum class Pace(
    val code: String,
    val factor: Double,
) {
    SLOW("slow", 1.25),
    NORMAL("normal", 1.0),
    FAST("fast", 0.8),
    ;

    fun next(): Pace = entries[(ordinal + 1) % entries.size]

    companion object {
        fun from(code: String?): Pace = entries.firstOrNull { it.code == code } ?: NORMAL
    }
}

/** One itinerary: the id of a line, and that line when it is still one of the session. */
data class Itinerary(
    val kind: ItineraryKind,
    val line: ObjectId,
    val shape: MapObject?,
) {
    /** The line was deleted, or the id is not a line: the mission says so. */
    val missing: Boolean get() = shape == null

    val path: List<LatLon> get() = shape?.let { LinePath.decode(it.fields) }.orEmpty()
}

/** A mission as it reads now: its itineraries in the order main, alternatives, returns. */
data class Mission(
    val id: ObjectId,
    val name: String,
    val note: String,
    val pace: Pace,
    /** Milliseconds since 1970; `null` when not set. */
    val leave: Long?,
    val itineraries: List<Itinerary>,
) {
    /** The main itinerary, `null` when there is none or its line is gone. */
    val main: Itinerary? get() = itineraries.firstOrNull { it.kind == ItineraryKind.MAIN && !it.missing }

    /** The first return that is still a line: the one *Before you go* counts. */
    val firstReturn: Itinerary? get() = itineraries.firstOrNull { it.kind == ItineraryKind.RETURN && !it.missing }
}

/** What an itinerary measures, at the mission's pace. Lengths and heights in metres. */
data class Figures(
    val length: Double,
    val up: Double,
    val down: Double,
    val minutes: Int,
    /** The steep parts, in metres from the start. */
    val steep: List<Stretch>,
)

/** A part of a way, in metres from its start. */
data class Stretch(
    val from: Double,
    val to: Double,
)

/** One of the user's points beside an itinerary: [along] it from its start, [off] it to the side, in metres. */
data class OnTheWay(
    val point: MapObject,
    val along: Double,
    val off: Double,
)

/**
 * Missions (F5, D-110, D-113): a walk prepared in advance. An object of kind `mission` holds a name and the ids of its
 * itineraries, which are the user's own lines (`docs/formats/objects.md`). Both phones read and write it here.
 */
object Missions {
    /** A point within this of an itinerary is on the way (D-113, pick 5). */
    const val ON_THE_WAY_METRES = 50.0

    /** A part as steep as this or more, kept over [STEEP_OVER_METRES], is a steep part (pick 7). */
    const val STEEP_GRADE = 0.20
    const val STEEP_OVER_METRES = 100.0

    /** Places of a way looked at for coverage: its points, and one every so many metres between them. */
    const val COVERAGE_STEP_METRES = 100.0

    fun all(objects: Map<ObjectId, MapObject>): List<Mission> =
        objects.values
            .filter { it.kind == Kinds.MISSION }
            .map { read(it, objects) }
            .sortedBy { it.name.lowercase() }

    fun read(
        o: MapObject,
        objects: Map<ObjectId, MapObject>,
    ): Mission {
        val itineraries =
            ItineraryKind.entries.flatMap { kind ->
                ids(o, kind).map { id -> Itinerary(kind, id, objects[id]?.takeIf { it.kind == Kinds.LINE }) }
            }
        return Mission(
            o.id,
            o.name.orEmpty(),
            o.fields[Fields.NOTE].orEmpty(),
            Pace.from(o.fields[Fields.PACE]),
            readLeave(o.fields[Fields.LEAVE]),
            itineraries,
        )
    }

    fun create(
        session: Session,
        name: String,
    ): ObjectId = session.createObject(Kinds.MISSION, mapOf(Fields.NAME to name))

    /**
     * Makes [line] an itinerary of [kind]: it leaves the kind it had in the mission, a line being one itinerary at a
     * time. A new main replaces the old one, which stays one of the user's lines. One event.
     */
    fun add(
        session: Session,
        mission: ObjectId,
        kind: ItineraryKind,
        line: ObjectId,
    ) {
        val o = session.state().objects[mission] ?: return
        val lists = ItineraryKind.entries.associateWith { k -> ids(o, k).filter { it != line } }.toMutableMap()
        lists[kind] = if (kind == ItineraryKind.MAIN) listOf(line) else lists.getValue(kind) + line
        write(session, mission, lists)
    }

    /**
     * The line of the mission takes another kind. Becoming the main while there is another one, the two trade places:
     * the old main takes the kind and the place the line had, in the same event, so that no line ever leaves the
     * mission by a change of kind. Returns the old main when it moved, else `null`.
     */
    fun setKind(
        session: Session,
        mission: ObjectId,
        line: ObjectId,
        kind: ItineraryKind,
    ): ObjectId? {
        val o = session.state().objects[mission] ?: return null
        val was = ItineraryKind.entries.firstOrNull { line in ids(o, it) } ?: return null
        if (was == kind) return null
        val lists = ItineraryKind.entries.associateWith { ids(o, it) }.toMutableMap()
        val old = lists.getValue(ItineraryKind.MAIN).firstOrNull()
        if (kind == ItineraryKind.MAIN && old != null) {
            lists[was] = lists.getValue(was).map { if (it == line) old else it }
            lists[ItineraryKind.MAIN] = listOf(line)
            write(session, mission, lists)
            return old
        }
        lists[was] = lists.getValue(was) - line
        lists[kind] = lists.getValue(kind) + line
        write(session, mission, lists)
        return null
    }

    /** The line leaves the mission; it stays one of the user's lines. */
    fun takeOut(
        session: Session,
        mission: ObjectId,
        line: ObjectId,
    ) {
        val o = session.state().objects[mission] ?: return
        write(session, mission, ItineraryKind.entries.associateWith { k -> ids(o, k).filter { it != line } })
    }

    fun setPace(
        session: Session,
        mission: ObjectId,
        pace: Pace,
    ) = session.update(mission, mapOf(Fields.PACE to pace.code))

    /** Kept to the minute, in UTC. */
    fun setLeave(
        session: Session,
        mission: ObjectId,
        at: Long,
    ) = session.update(mission, mapOf(Fields.LEAVE to leaveText(at)))

    /** The field's text for [at]: `2026-12-20T07:30Z`. */
    fun leaveText(at: Long): String = isoUtc(at.floorDiv(MINUTE) * MINUTE).take(16) + "Z"

    /** `2026-12-20T07:30Z`; `null` for anything else. */
    fun readLeave(text: String?): Long? {
        if (text == null || !LEAVE.matches(text)) return null
        val (month, day, hour, minute) = listOf(5, 8, 11, 14).map { text.substring(it, it + 2).toInt() }
        if (month !in 1..12 || day !in 1..31 || hour > 23 || minute > 59) return null
        return parseIsoUtc(text.dropLast(1) + ":00.000Z")
    }

    /** *Reverse it*: the line runs the other way, in one event that leaves no old chunk behind (as F9 saves). */
    fun reverse(
        session: Session,
        line: ObjectId,
    ) {
        val fields = session.state().objects[line]?.fields ?: return
        val emptied = fields.keys.filter { it.startsWith(LinePath.PREFIX) }.associateWith { "" }
        session.update(line, emptied + (LinePath.field(0) to LinePath.encode(LinePath.decode(fields).reversed())))
    }

    /** *Mission 3*: one more than the highest number a mission's name ends with. */
    fun nextNumber(objects: Collection<MapObject>): Int =
        (
            objects
                .filter { it.kind == Kinds.MISSION }
                .maxOfOrNull {
                    it.name
                        .orEmpty()
                        .takeLastWhile(Char::isDigit)
                        .toIntOrNull() ?: 0
                } ?: 0
        ) + 1

    /** Minutes to walk [along] at [pace]: `Walking` (D-91 point 3) times the pace's factor. */
    fun minutes(
        along: PathRelief.Along,
        pace: Pace,
    ): Int = ((Walking.minutes(along.lengthMeters, along.climb) ?: 0) * pace.factor).roundToInt()

    fun figures(
        along: PathRelief.Along,
        pace: Pace,
    ): Figures =
        Figures(
            along.lengthMeters,
            along.climb.up,
            along.climb.down,
            minutes(along, pace),
            steepParts(along.distances, along.elevations),
        )

    /**
     * Where the ground rises or falls by [STEEP_GRADE] or more over [STEEP_OVER_METRES]: each sample is set against
     * the first one at least that far on, and the parts that overlap are joined. Down counts as up.
     */
    fun steepParts(
        distances: List<Double>,
        elevations: List<Double>,
    ): List<Stretch> {
        val parts = mutableListOf<Stretch>()
        var j = 0
        for (i in distances.indices) {
            if (j <= i) j = i + 1
            while (j < distances.size && distances[j] - distances[i] < STEEP_OVER_METRES) j++
            if (j >= distances.size) break
            val grade = abs(elevations[j] - elevations[i]) / (distances[j] - distances[i])
            if (grade < STEEP_GRADE) continue
            val last = parts.lastOrNull()
            if (last != null && distances[i] <= last.to) {
                parts[parts.lastIndex] = Stretch(last.from, distances[j])
            } else {
                parts += Stretch(distances[i], distances[j])
            }
        }
        return parts
    }

    /** The user's points within [ON_THE_WAY_METRES] of [path], in their order along it (pick 5). */
    fun onTheWay(
        path: List<LatLon>,
        objects: Collection<MapObject>,
    ): List<OnTheWay> {
        if (path.size < 2) return emptyList()
        val starts = path.zipWithNext { a, b -> UtmProjection.distanceMeters(a, b) }.runningFold(0.0, Double::plus)
        return objects
            .filter { it.kind == Kinds.POI }
            .mapNotNull { o ->
                val p =
                    runCatching { LatLon(o.lat ?: return@mapNotNull null, o.lon ?: return@mapNotNull null) }
                        .getOrNull() ?: return@mapNotNull null
                (0 until path.lastIndex)
                    .map { i ->
                        val (t, off) = onSide(p, path[i], path[i + 1])
                        OnTheWay(o, starts[i] + t * (starts[i + 1] - starts[i]), off)
                    }.minBy { it.off }
                    .takeIf { it.off <= ON_THE_WAY_METRES }
            }.sortedBy { it.along }
    }

    /** Whether every place along [path] is covered: its points, and one every [COVERAGE_STEP_METRES] between them. */
    fun covered(
        path: List<LatLon>,
        covers: (LatLon) -> Boolean,
    ): Boolean {
        if (path.isEmpty()) return false
        if (!covers(path.first())) return false
        return path.zipWithNext().all { (a, b) ->
            val n = (UtmProjection.distanceMeters(a, b) / COVERAGE_STEP_METRES).toInt() + 1
            (1..n).all { k ->
                val t = k.toDouble() / n
                covers(LatLon(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t))
            }
        }
    }

    private fun ids(
        o: MapObject,
        kind: ItineraryKind,
    ): List<ObjectId> =
        o.fields[kind.field]
            .orEmpty()
            .split(' ')
            .filter { it.isNotEmpty() }
            .map(::ObjectId)
            .let { if (kind == ItineraryKind.MAIN) it.take(1) else it }
            .distinct()

    private fun write(
        session: Session,
        mission: ObjectId,
        lists: Map<ItineraryKind, List<ObjectId>>,
    ) = session.update(mission, lists.entries.associate { (k, ids) -> k.field to ids.joinToString(" ") { it.value } })

    /** Where [p] falls on the side a-b (0 to 1) and how far from it, in metres, on a flat piece of map round [p]. */
    internal fun onSide(
        p: LatLon,
        a: LatLon,
        b: LatLon,
    ): Pair<Double, Double> {
        val k = cos(p.lat * PI / 180)
        val ax = (a.lon - p.lon) * k * METRES_PER_DEGREE
        val ay = (a.lat - p.lat) * METRES_PER_DEGREE
        val dx = (b.lon - p.lon) * k * METRES_PER_DEGREE - ax
        val dy = (b.lat - p.lat) * METRES_PER_DEGREE - ay
        val l2 = dx * dx + dy * dy
        val t = if (l2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / l2).coerceIn(0.0, 1.0)
        return t to hypot(ax + t * dx, ay + t * dy)
    }

    private val LEAVE = Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}Z""")
    private const val MINUTE = 60_000L
    private const val METRES_PER_DEGREE = 111_320.0
}
