package ostie.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One event of a session's journal. Immutable.
 *
 * Everything the user does becomes an event: create a point, edit a note, delete a track.
 * The displayed state is rebuilt from the journal ([SessionState]). Sharing a session
 * means sending the events the other side does not have (D-05).
 *
 * `fields` is deliberately a plain text → text map: a module can add its own fields
 * without changing the format, and an unknown field is kept as is.
 */
@Serializable
data class Event(
    val id: EventId,
    val session: SessionId,
    val stamp: Stamp,
    val type: String,
    @SerialName("object") val objectId: ObjectId? = null,
    val fields: Map<String, String> = emptyMap(),
) {
    val author: AuthorId get() = stamp.author
}

/** Generic event types understood by the core. Modules can add others. */
object EventTypes {
    /** Creation of an object; `fields` holds at least [Fields.KIND]. */
    const val CREATE = "object.create"

    /** Change of some fields of an object; an empty value clears the field. */
    const val UPDATE = "object.update"

    /** Final deletion of an object. */
    const val DELETE = "object.delete"

    /** Session metadata (name, area…). */
    const val SESSION_META = "session.meta"

    val generic = setOf(CREATE, UPDATE, DELETE, SESSION_META)
}

/** Common field names. */
object Fields {
    const val KIND = "kind"
    const val VISIBILITY = "visibility"
    const val NAME = "name"
    const val NOTE = "note"
    const val LAT = "lat"
    const val LON = "lon"

    /** A point's symbol: an id of [PointSymbols], or [PointSymbols.CUSTOM]. */
    const val SYMBOL = "symbol"

    /** What a custom symbol draws: an emoji or a few letters. */
    const val GLYPH = "glyph"

    /** The colour of a drawn line or area: one of [Colours]. */
    const val COLOUR = "colour"

    /** A point's photo: the SHA-256 of its JPEG file, see [PhotoRef]. Never the image itself. */
    const val PHOTO = "photo"

    /** The rings around a point (F3): radii in whole metres separated by a space, see [PointRings]. */
    const val RINGS = "rings"

    /** The sector drawn from a point (F4, D-98): `from to range`, see [PointSector]. */
    const val SECTOR = "sector"

    /** The other end of a placed measure (F8, D-111): `lat,lon`, see [PlacedMeasures]. Absent: a measure of no length. */
    const val END = "end"

    /** The point a placed measure is tied to (F8, D-111): that point's object id. Absent or empty: not tied. */
    const val TIED = "tied"

    /** A mission's main itinerary (F5, D-110): the object id of one of the user's lines, see [Missions]. */
    const val MAIN = "main"

    /** A mission's alternatives (F5): ids of lines separated by one space. */
    const val ALT = "alt"

    /** A mission's returns to a fallback point (F5): ids of lines separated by one space. */
    const val RETURN = "return"

    /** When a mission leaves (F5): UTC time to the minute, `2026-12-20T07:30Z`. Absent: not set. */
    const val LEAVE = "leave"

    /** A mission's walking pace (F5): `slow`, `normal`, `fast`. Absent or unknown: normal. */
    const val PACE = "pace"
}

/** Basic object kinds. */
object Kinds {
    const val POI = "poi"
    const val NOTE = "note"
    const val TRACK = "track"

    /** A measure placed on the map (F8, D-111), see [PlacedMeasures]. */
    const val MEASURE = "measure"

    /** A line drawn by hand (F-20). Its points are kept like a track's, see [LinePath]. */
    const val LINE = "line"

    /** An area drawn by hand (F-20): a line whose last point joins the first. */
    const val AREA = "area"

    /** A walk prepared in advance (F5, D-110): a name and itineraries that are the user's lines, see [Missions]. */
    const val MISSION = "mission"
}

/** An object is private (never sent) or shared. Private by default (D-06). */
enum class Visibility(
    val code: String,
) {
    PRIVATE("private"),
    SHARED("shared"),
    ;

    companion object {
        fun from(code: String?): Visibility = entries.firstOrNull { it.code == code } ?: PRIVATE
    }
}
