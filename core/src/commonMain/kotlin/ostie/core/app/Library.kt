package ostie.core.app

import ostie.core.AuthorId
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.MapObject
import ostie.core.ObjectId
import ostie.core.PlacedMeasures
import ostie.core.Session
import ostie.core.Shapes
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.io.SessionFile

/** The tabs of *My points and tracks* (block I2), the same on both phones. */
enum class LibraryTab(
    val kinds: Set<String>,
) {
    POINTS(setOf(Kinds.POI)),
    TRACKS(setOf(Kinds.TRACK)),

    /** Lines and areas drawn by hand (block L1). */
    SHAPES(setOf(Kinds.LINE, Kinds.AREA)),

    /** Measures placed on the map (F8, D-111): a list of their own, apart from the points. */
    MEASURES(setOf(Kinds.MEASURE)),
    ;

    companion object {
        fun of(kind: String): LibraryTab = entries.firstOrNull { kind in it.kinds } ?: POINTS
    }
}

/** One line of a list: what it shows of the object. Distances in metres, bearing in degrees. */
data class LibraryItem(
    val id: ObjectId,
    val name: String,
    val symbol: String?,
    val glyph: String?,
    /** From the crosshair to the point, or to the start of the track; `null` for a track with no point yet. */
    val distance: Double?,
    /** The length of a track or a line, the outline of an area. */
    val length: Double?,
    val shown: Boolean,
    /** An area's surface, in square metres. */
    val surface: Double? = null,
    /** A line's or an area's colour, one of the format's. */
    val colour: String? = null,
    /** Magnetic bearing to the same place, for [ostie.core.grid.AngleUnit] to write in degrees or mils. */
    val bearingDegrees: Double? = null,
    /** A placed measure's circles, in metres; empty for the other kinds. */
    val rings: List<Int> = emptyList(),
    /** A placed measure: the name of the point it follows. */
    val tiedTo: String? = null,
)

/** The one-argument form, for Swift, which does not see default arguments: no tied measure is followed. */
fun placesOf(o: MapObject): List<LatLon> = placesOf(o, emptyMap())

/**
 * Where a point is, or the line of a track; a placed measure's start then its end, where [objects] tell the point
 * it is tied to.
 */
fun placesOf(
    o: MapObject,
    objects: Map<ObjectId, MapObject>,
): List<LatLon> =
    if (o.kind == Kinds.MEASURE) {
        listOfNotNull(PlacedMeasures.start(o, objects), PlacedMeasures.end(o))
    } else if (o.kind == Kinds.POI) {
        val lat = o.lat
        val lon = o.lon
        if (lat == null || lon == null) emptyList() else listOfNotNull(runCatching { LatLon(lat, lon) }.getOrNull())
    } else {
        LinePath.decode(o.fields)
    }

/**
 * The objects of one tab, the nearest to the crosshair first. `bearing` gives the magnetic bearing
 * from the first place to the second; `hidden` are the objects whose eye is closed.
 */
fun libraryItems(
    objects: Collection<MapObject>,
    tab: LibraryTab,
    from: LatLon,
    bearing: (LatLon, LatLon) -> Double,
    hidden: Set<ObjectId>,
): List<LibraryItem> {
    val byId = objects.associateBy { it.id }
    return objects
        .filter { it.kind in tab.kinds }
        // A point without a place cannot be shown, nor gone to: it stays out of the list.
        .mapNotNull { o ->
            val places = placesOf(o, byId)
            if ((tab == LibraryTab.POINTS || tab == LibraryTab.MEASURES) && places.isEmpty()) return@mapNotNull null
            val first = places.firstOrNull()
            val direction = first?.let { bearing(from, it) }
            LibraryItem(
                id = o.id,
                name = o.name.orEmpty(),
                symbol = o.fields[Fields.SYMBOL],
                glyph = o.fields[Fields.GLYPH],
                distance = first?.let { UtmProjection.distanceMeters(from, it) },
                length =
                    when (tab) {
                        LibraryTab.POINTS -> null
                        LibraryTab.MEASURES -> PlacedMeasures.length(o, byId)
                        LibraryTab.TRACKS -> length(places)
                        LibraryTab.SHAPES -> Shapes.length(places, closed = o.kind == Kinds.AREA)
                    },
                shown = o.id !in hidden,
                surface = if (o.kind == Kinds.AREA) Shapes.surface(places) else null,
                colour = if (tab == LibraryTab.SHAPES) o.colour else null,
                bearingDegrees = direction,
                rings = if (tab == LibraryTab.MEASURES) PlacedMeasures.rings(o) else emptyList(),
                tiedTo = if (tab == LibraryTab.MEASURES) PlacedMeasures.tiedTo(o, byId)?.name else null,
            )
        }.sortedBy { it.distance ?: Double.MAX_VALUE }
}

fun length(line: List<LatLon>): Double = line.zipWithNext { a, b -> UtmProjection.distanceMeters(a, b) }.sum()

/** The number of the next point dropped, for its name (*Point 3*): one more than the points of the session. */
fun nextPointNumber(session: Session): Int =
    session
        .state()
        .objects.values
        .count { it.kind == Kinds.POI } + 1

/**
 * The session files for an app that cannot build the core's ids itself (the iPhone's Swift): the author
 * is kept as its plain text, the files are the same `.ostie` as Android's (F-16).
 */
object Sessions {
    fun newAuthor(): String = AuthorId.new().value

    fun clock(
        author: String,
        wallClock: () -> Long,
    ): HybridClock = HybridClock(AuthorId(author), wallClock)

    fun create(
        name: String,
        author: String,
        clock: HybridClock,
    ): Session = Session.create(name, AuthorId(author), clock)

    /** The session of a file's text; throws for a file that is not one, as [SessionFile.read]. */
    @Throws(Exception::class) // Swift catches it: an unreadable file is skipped, never fatal
    fun read(
        text: String,
        author: String,
        clock: HybridClock,
    ): Session = SessionFile.read(text, AuthorId(author), clock)

    /** The file name of a session, as Android writes it. */
    fun fileName(session: Session): String = "${session.id.value}.ostie"
}
