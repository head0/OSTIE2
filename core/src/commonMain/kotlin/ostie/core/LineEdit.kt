package ostie.core

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

/**
 * F9 (D-109): the points of a drawn line or area, changed at the crosshair with no drag. Each step gives a new
 * edit; nothing is written before [save], so leaving keeps the shape as it was. Recorded tracks are not edited.
 */
data class LineEdit(
    val kind: String,
    val points: List<LatLon>,
    /** The point taken, which follows the crosshair until it is put. */
    val held: Int? = null,
    /** The points before each change, the last one first undone. */
    val before: List<List<LatLon>> = emptyList(),
    /** Where the crosshair was when the point was taken: put there again, the point has not moved. */
    val takenAt: LatLon? = null,
) {
    val area: Boolean get() = kind == Kinds.AREA
    val changed: Boolean get() = before.isNotEmpty() && points != before.first()
    val canUndo: Boolean get() = held != null || before.isNotEmpty()
    val canDelete: Boolean get() = points.size > Shapes.minPoints(kind)

    /** Only a line goes on from its end; an area has none. */
    val canAppend: Boolean get() = !area

    /** The points as drawn now: the held one at the crosshair. */
    fun shown(crosshair: LatLon?): List<LatLon> {
        val i = held ?: return points
        return if (crosshair == null) points else points.toMutableList().apply { set(i, crosshair) }
    }

    /** The point nearest [at] within [reach] metres, or none. */
    fun pointNear(
        at: LatLon,
        reach: Double,
    ): Int? =
        points.indices
            .map { it to UtmProjection.distanceMeters(at, points[it]) }
            .filter { it.second <= reach }
            .minByOrNull { it.second }
            ?.first

    /** The side nearest [at] within [reach] metres, by its first point; an area's closing side is the last. */
    fun sideNear(
        at: LatLon,
        reach: Double,
    ): Int? {
        val sides = if (area) points.indices else 0 until points.size - 1
        return sides
            .map { it to distanceToSide(at, points[it], points[(it + 1) % points.size]) }
            .filter { it.second <= reach }
            .minByOrNull { it.second }
            ?.first
    }

    fun take(i: Int): LineEdit = copy(held = i, takenAt = null)

    /** Takes the point with the crosshair at [at]: put back with the map not moved, it stays where it was. */
    fun take(
        i: Int,
        at: LatLon,
    ): LineEdit = copy(held = i, takenAt = at)

    fun put(at: LatLon): LineEdit {
        val i = held ?: return this
        if (at == takenAt) return copy(held = null, takenAt = null)
        return changedTo(points.toMutableList().apply { set(i, at) })
    }

    /**
     * What *Done* keeps, as the screen shows it: a point still held is put at the crosshair; with no crosshair it
     * stays where it was. Leaving compares this one's [changed] to say that something is not kept.
     */
    fun kept(crosshair: LatLon?): LineEdit = if (held != null && crosshair != null) put(crosshair) else undoHeld()

    private fun undoHeld() = if (held != null) copy(held = null, takenAt = null) else this

    /** Null when the shape would keep fewer points than it needs: the screen says so and nothing changes. */
    fun delete(i: Int): LineEdit? = if (canDelete) changedTo(points.filterIndexed { j, _ -> j != i }) else null

    /** A new point at [at], after the first point of [side]. */
    fun insert(
        side: Int,
        at: LatLon,
    ): LineEdit = changedTo(points.toMutableList().apply { add(side + 1, at) })

    fun append(at: LatLon): LineEdit {
        require(canAppend) { "An area has no end" }
        return changedTo(points + at)
    }

    /** First lets go of a held point, then undoes one change. */
    fun undo(): LineEdit =
        when {
            held != null -> undoHeld()
            before.isEmpty() -> this
            else -> copy(points = before.last(), before = before.dropLast(1))
        }

    /**
     * *Done*: the whole path in `path.0`, every other chunk written empty, so that none of the old points comes
     * back (`docs/formats/objects.md`). One event; name, colour, note and id stay.
     */
    fun save(
        session: Session,
        id: ObjectId,
    ) {
        val old = session.state().objects[id]?.fields ?: return
        val emptied = old.keys.filter { it.startsWith(LinePath.PREFIX) }.associateWith { "" }
        session.update(id, emptied + (LinePath.field(0) to LinePath.encode(points)))
    }

    private fun changedTo(next: List<LatLon>) =
        copy(points = next, held = null, takenAt = null, before = before + listOf(points))

    companion object {
        /** A line or an area; null for anything else, a recorded track first of all. */
        fun of(o: MapObject): LineEdit? =
            if (o.kind == Kinds.LINE || o.kind == Kinds.AREA) LineEdit(o.kind, LinePath.decode(o.fields)) else null

        /** In metres, on a flat piece of map round [at]: enough within a reach of some tens of metres. */
        private fun distanceToSide(
            at: LatLon,
            a: LatLon,
            b: LatLon,
        ): Double {
            val k = cos(at.lat * PI / 180)

            fun x(p: LatLon) = (p.lon - at.lon) * k * METRES_PER_DEGREE

            fun y(p: LatLon) = (p.lat - at.lat) * METRES_PER_DEGREE
            val (ax, ay, bx, by) = listOf(x(a), y(a), x(b), y(b))
            val dx = bx - ax
            val dy = by - ay
            val l2 = dx * dx + dy * dy
            val t = if (l2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / l2).coerceIn(0.0, 1.0)
            return hypot(ax + t * dx, ay + t * dy)
        }

        private const val METRES_PER_DEGREE = 111_320.0
    }
}
