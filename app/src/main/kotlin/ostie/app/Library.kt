package ostie.app

import android.view.KeyEvent
import androidx.annotation.StringRes
import ostie.core.Fields
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.MapObject
import ostie.core.ObjectId
import ostie.core.Shapes
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.math.roundToInt

/**
 * The short menu of the mock-up (block I2). *Missions* will come first (D-76, not in the plan); *All
 * actions* opens the menu of D-59, unchanged, so that nothing loses its way in.
 */
enum class ShortMenuLine(
    @StringRes val label: Int,
) {
    MY_THINGS(R.string.my_things),

    /** Mission elements as a text to paste (F-30, block X1). */
    SEND_PASTE(R.string.send_paste),
    MY_MAPS(R.string.my_maps),
    SETTINGS(R.string.settings),
    ALL_ACTIONS(R.string.all_actions),
}

/** The lines of *Send or paste* (block X1, ADR 0006). */
enum class ExchangeLine(
    @StringRes val label: Int,
) {
    SEND_EVERYTHING(R.string.send_everything),
    CHOOSE(R.string.choose_what_to_send),
    PASTE(R.string.paste_a_text),
}

enum class LibraryTab(
    val kinds: Set<String>,
) {
    POINTS(setOf(Kinds.POI)),
    TRACKS(setOf(Kinds.TRACK)),

    /** Lines and areas drawn by hand (block L1). */
    SHAPES(setOf(Kinds.LINE, Kinds.AREA)),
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
    val bearing: Int?,
    /** The length of a track or a line, the outline of an area. */
    val length: Double?,
    val shown: Boolean,
    /** An area's surface, in square metres. */
    val surface: Double? = null,
    /** A line's or an area's colour, one of the format's. */
    val colour: String? = null,
)

/** Where a point is, or the line of a track. */
fun placesOf(o: MapObject): List<LatLon> =
    if (o.kind == Kinds.POI) {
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
): List<LibraryItem> =
    objects
        .filter { it.kind in tab.kinds }
        // A point without a place cannot be shown, nor gone to: it stays out of the list.
        .mapNotNull { o ->
            val places = placesOf(o)
            if (tab == LibraryTab.POINTS && places.isEmpty()) return@mapNotNull null
            val first = places.firstOrNull()
            LibraryItem(
                id = o.id,
                name = o.name.orEmpty(),
                symbol = o.fields[Fields.SYMBOL],
                glyph = o.fields[Fields.GLYPH],
                distance = first?.let { UtmProjection.distanceMeters(from, it) },
                bearing = first?.let { bearing(from, it).roundToInt() % 360 },
                length =
                    when (tab) {
                        LibraryTab.POINTS -> null
                        LibraryTab.TRACKS -> length(places)
                        LibraryTab.SHAPES -> Shapes.length(places, closed = o.kind == Kinds.AREA)
                    },
                shown = o.id !in hidden,
                surface = if (o.kind == Kinds.AREA) Shapes.surface(places) else null,
                colour = if (tab == LibraryTab.SHAPES) o.colour else null,
            )
        }.sortedBy { it.distance ?: Double.MAX_VALUE }

fun length(line: List<LatLon>): Double = line.zipWithNext { a, b -> UtmProjection.distanceMeters(a, b) }.sum()

/** The lines of an object's sheet, top to bottom, as in the mock-up. Move and Export wait for later blocks. */
enum class SheetAction(
    @StringRes val label: Int,
) {
    GO_THERE(R.string.go_there),
    SEE_ON_MAP(R.string.see_on_map),
    SYMBOL(R.string.change_symbol),
    RENAME(R.string.rename),

    /** A line or an area: each press, the next of the format's colours. */
    COLOUR(R.string.draw_colour),
    COPY_POSITION(R.string.copy_the_position),
    ON_MAP(R.string.on_the_map),
    DELETE(R.string.delete),
}

/** Only its creator deletes an object (D-42): for the others there is no Delete line. */
fun sheetActions(
    tab: LibraryTab,
    canDelete: Boolean,
): List<SheetAction> {
    val all =
        when (tab) {
            LibraryTab.POINTS ->
                listOf(
                    SheetAction.GO_THERE,
                    SheetAction.SEE_ON_MAP,
                    SheetAction.SYMBOL,
                    SheetAction.RENAME,
                    SheetAction.COPY_POSITION,
                    SheetAction.ON_MAP,
                    SheetAction.DELETE,
                )
            LibraryTab.TRACKS ->
                listOf(
                    SheetAction.ON_MAP,
                    SheetAction.SEE_ON_MAP,
                    SheetAction.RENAME,
                    SheetAction.DELETE,
                )
            LibraryTab.SHAPES ->
                listOf(
                    SheetAction.SEE_ON_MAP,
                    SheetAction.RENAME,
                    SheetAction.COLOUR,
                    SheetAction.ON_MAP,
                    SheetAction.DELETE,
                )
        }
    return if (canDelete) all else all - SheetAction.DELETE
}

/** What a key does in the short menu, a list, a sheet or the question before deleting. */
sealed interface ListKey {
    data class Move(
        val by: Int,
    ) : ListKey

    /** Left and right: the other tab of the lists, the other button of a question. */
    data class Tab(
        val by: Int,
    ) : ListKey

    data object Confirm : ListKey

    /** X: the eye of the line selected. */
    data object Eye : ListKey

    /** One screen back. */
    data object Back : ListKey

    /** Menu: closes everything. */
    data object Close : ListKey
}

fun listKey(keyCode: Int): ListKey? =
    when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_VOLUME_UP -> ListKey.Move(-1)
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN -> ListKey.Move(1)
        KeyEvent.KEYCODE_DPAD_LEFT -> ListKey.Tab(-1)
        KeyEvent.KEYCODE_DPAD_RIGHT -> ListKey.Tab(1)
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> ListKey.Confirm
        KeyEvent.KEYCODE_BUTTON_X -> ListKey.Eye
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> ListKey.Back
        KeyEvent.KEYCODE_BUTTON_START -> ListKey.Close
        else -> null
    }
