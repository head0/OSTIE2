package ostie.core

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.math.roundToInt

/**
 * A measure placed on the map (F8, D-108, D-111): a start, maybe an end, circles round the start, maybe a point it is
 * tied to. An object of kind `measure`, kept in the session like the others (`docs/formats/objects.md`). Both phones
 * read and write it through this object.
 */
object PlacedMeasures {
    /** An object's place when it is tied: where the point is, now. Otherwise the place it keeps itself. */
    fun start(
        o: MapObject,
        objects: Map<ObjectId, MapObject>,
    ): LatLon? = (tiedTo(o, objects) ?: o).let { place(it.lat, it.lon) }

    /** The other end; `null` for a measure of no length: circles only. */
    fun end(o: MapObject): LatLon? =
        o.fields[Fields.END]?.let { LinePath.decode(mapOf(LinePath.field(0) to it)).firstOrNull() }

    /** The point the measure follows; `null` when it is tied to none, or to one that is no longer there. */
    fun tiedTo(
        o: MapObject,
        objects: Map<ObjectId, MapObject>,
    ): MapObject? =
        o.fields[Fields.TIED]
            ?.let { objects[ObjectId(it)] }
            ?.takeIf { it.kind == Kinds.POI && place(it.lat, it.lon) != null }

    fun rings(o: MapObject): List<Int> = PointRings.read(o.fields[Fields.RINGS])

    /** In metres; 0 for a measure of no length. */
    fun length(
        o: MapObject,
        objects: Map<ObjectId, MapObject>,
    ): Double {
        val from = start(o, objects) ?: return 0.0
        val to = end(o) ?: return 0.0
        return UtmProjection.distanceMeters(from, to)
    }

    /** Places a measure: [to] is `null` for none. */
    fun place(
        session: Session,
        from: LatLon,
        to: LatLon?,
        rings: List<Int>,
        name: String,
    ): ObjectId =
        session.createObject(
            Kinds.MEASURE,
            mapOf(
                Fields.NAME to name,
                Fields.LAT to from.lat.toString(),
                Fields.LON to from.lon.toString(),
                Fields.RINGS to PointRings.write(rings),
            ) + (to?.let { mapOf(Fields.END to LinePath.encode(listOf(it))) } ?: emptyMap()),
        )

    /** The start becomes the point's place and follows it; the other end stays. */
    fun tie(
        session: Session,
        id: ObjectId,
        point: ObjectId,
    ) {
        val p = session.state().objects[point]?.let { place(it.lat, it.lon) } ?: return
        session.update(
            id,
            mapOf(
                Fields.TIED to point.value,
                Fields.LAT to p.lat.toString(),
                Fields.LON to p.lon.toString(),
            ),
        )
    }

    /** Stays where the point is now, no longer tied. */
    fun untie(
        session: Session,
        id: ObjectId,
    ) {
        val objects = session.state().objects
        val o = objects[id] ?: return
        val at = start(o, objects)
        session.update(
            id,
            mapOf(Fields.TIED to "") +
                (at?.let { mapOf(Fields.LAT to it.lat.toString(), Fields.LON to it.lon.toString()) } ?: emptyMap()),
        )
    }

    /** To call before a point is deleted: what was tied to it stays at its last place (D-111). */
    fun release(
        session: Session,
        point: ObjectId,
    ) {
        session
            .state()
            .objects.values
            .filter { it.kind == Kinds.MEASURE && it.fields[Fields.TIED] == point.value }
            .forEach { untie(session, it.id) }
    }

    /** *Measure 3*: one more than the highest number a measure name ends with. */
    fun nextNumber(objects: Collection<MapObject>): Int =
        (
            objects.filter { it.kind == Kinds.MEASURE }.maxOfOrNull {
                it.fields[Fields.NAME]
                    .orEmpty()
                    .takeLastWhile(Char::isDigit)
                    .toIntOrNull()
                    ?: 0
            }
                ?: 0
        ) +
            1

    /**
     * The circles a placed measure goes through, one press after the other: the sets of a point's rings (50 m to 1 km),
     * then the automatic spacing of the running measure, every [autoStep] metres.
     */
    fun circleChoices(autoStep: Double): List<List<Int>> = PointRings.choices.drop(1) + listOf(autoCircles(autoStep))

    fun nextCircles(
        now: List<Int>,
        autoStep: Double,
    ): List<Int> = circleChoices(autoStep).let { it[(it.indexOf(now) + 1) % it.size] }

    /** Four circles [step] metres apart; the ones past the format's longest are left out, one stays at least. */
    fun autoCircles(step: Double): List<Int> =
        (1..PointRings.MOST)
            .map {
                (it * step).roundToInt()
            }.filter { it in 1..PointRings.LONGEST }
            .ifEmpty { listOf(PointRings.LONGEST) }

    private fun place(
        lat: Double?,
        lon: Double?,
    ): LatLon? = if (lat == null || lon == null) null else runCatching { LatLon(lat, lon) }.getOrNull()
}
