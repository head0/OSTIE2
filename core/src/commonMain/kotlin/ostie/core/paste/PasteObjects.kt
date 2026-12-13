package ostie.core.paste

import ostie.core.Fields
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.MapObject
import ostie.core.ObjectId
import ostie.core.PointRings
import ostie.core.PointSector
import ostie.core.PointSymbols
import ostie.core.Session
import ostie.core.Shapes
import ostie.core.grid.LatLon
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot

/** From the phone's objects to a text, and from a pasted text to new objects (ADR 0006). */
object PasteObjects {
    /** A track is lightened before it goes: every bend wider than this is kept. */
    const val TRACK_TOLERANCE_M = 10.0

    /** The element an object becomes in a text, or `null` for what a text does not carry (notes, measures). */
    fun element(
        o: MapObject,
        lightenTracks: Boolean = true,
    ): PasteElement? {
        val name = o.name.orEmpty()
        return when (o.kind) {
            Kinds.POI -> {
                val lat = o.lat ?: return null
                val lon = o.lon ?: return null
                val point = runCatching { LatLon(lat, lon) }.getOrNull() ?: return null
                val symbol =
                    PointSymbols.find(o.fields[Fields.SYMBOL])?.id
                        ?: o.fields[Fields.SYMBOL].takeIf { it == PointSymbols.CUSTOM }
                PasteElement(
                    Kinds.POI,
                    name,
                    listOf(point),
                    symbol = symbol ?: PointSymbols.POINT,
                    glyph = if (symbol == PointSymbols.CUSTOM) o.fields[Fields.GLYPH].orEmpty() else null,
                    rings = PointRings.read(o.fields[Fields.RINGS]),
                    sector = PointSector.read(o.fields[Fields.SECTOR]),
                )
            }
            // What the other phone could not draw is not sent: a line or a track of one point, an area of two.
            Kinds.LINE, Kinds.AREA ->
                PasteElement(o.kind, name, LinePath.decode(o.fields), colour = o.colour).takeIf {
                    it.points.size >= Shapes.minPoints(o.kind)
                }
            Kinds.TRACK -> {
                val points = LinePath.decode(o.fields)
                PasteElement(
                    Kinds.TRACK,
                    name,
                    if (lightenTracks) lighten(points) else points,
                ).takeIf { it.points.size >= 2 }
            }
            else -> null
        }
    }

    /** The text that carries [objects], cut in pieces; empty when it would take more than 99 messages. */
    fun text(objects: Collection<MapObject>): List<String> =
        runCatching { PasteFormat.write(objects.mapNotNull { element(it) }) }.getOrDefault(emptyList())

    /** Pasted elements split into what would be added and what the phone already has. */
    data class Preview(
        val toAdd: List<PasteElement>,
        val already: List<PasteElement>,
    )

    fun preview(
        pasted: List<PasteElement>,
        existing: Collection<MapObject>,
    ): Preview {
        val mine = existing.mapNotNull { element(it, lightenTracks = false) }
        val (already, toAdd) = pasted.partition { p -> mine.any { same(it, p) } }
        return Preview(toAdd, already)
    }

    /**
     * Equal as ADR 0006 says: same kind, same name, same number of points, and the same points
     * once rounded to 1/100000 degree.
     */
    fun same(
        a: PasteElement,
        b: PasteElement,
    ): Boolean =
        a.kind == b.kind &&
            a.name == b.name &&
            a.points.size == b.points.size &&
            a.points.zip(b.points).all { (p, q) ->
                PasteFormat.units(p.lat) == PasteFormat.units(q.lat) &&
                    PasteFormat.units(p.lon) == PasteFormat.units(q.lon)
            }

    /** Writes the elements as new objects: the phone is their creator, they are private (D-06, D-42). */
    fun add(
        session: Session,
        elements: List<PasteElement>,
    ): List<ObjectId> =
        elements.map { e ->
            val fields =
                if (e.kind == Kinds.POI) {
                    val p = e.points.single()
                    mapOf(Fields.NAME to e.name, Fields.LAT to p.lat.toString(), Fields.LON to p.lon.toString()) +
                        (if (e.symbol != PointSymbols.POINT) mapOf(Fields.SYMBOL to e.symbol) else emptyMap()) +
                        (e.glyph?.let { mapOf(Fields.GLYPH to it) } ?: emptyMap()) +
                        mapOf(Fields.RINGS to PointRings.write(e.rings), Fields.SECTOR to PointSector.write(e.sector))
                } else {
                    mapOf(Fields.NAME to e.name, LinePath.field(0) to LinePath.encode(e.points)) +
                        (if (e.kind != Kinds.TRACK) mapOf(Fields.COLOUR to e.colour) else emptyMap())
                }
            session.createObject(e.kind, fields.filterValues { it.isNotEmpty() })
        }

    /** Douglas-Peucker on a flat projection around the first point, good to a metre over a few km. */
    fun lighten(
        points: List<LatLon>,
        toleranceM: Double = TRACK_TOLERANCE_M,
    ): List<LatLon> {
        if (points.size < 3) return points
        val metresPerDegree = 111_320.0
        val cosLat = cos(points.first().lat * kotlin.math.PI / 180)
        val x = points.map { (it.lon - points.first().lon) * metresPerDegree * cosLat }
        val y = points.map { (it.lat - points.first().lat) * metresPerDegree }
        val keep =
            BooleanArray(points.size).also {
                it[0] = true
                it[points.lastIndex] = true
            }
        val stack = ArrayDeque(listOf(0 to points.lastIndex))
        while (stack.isNotEmpty()) {
            val (a, b) = stack.removeLast()
            val length = hypot(x[b] - x[a], y[b] - y[a]).coerceAtLeast(1e-9)
            var far = a
            var farDistance = 0.0
            for (i in a + 1 until b) {
                val d = abs((x[b] - x[a]) * (y[a] - y[i]) - (x[a] - x[i]) * (y[b] - y[a])) / length
                if (d > farDistance) {
                    far = i
                    farDistance = d
                }
            }
            if (farDistance > toleranceM) {
                keep[far] = true
                stack += a to far
                stack += far to b
            }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }
}
