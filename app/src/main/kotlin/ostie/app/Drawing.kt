package ostie.app

import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ostie.core.Colours
import ostie.core.Kinds
import ostie.core.LineEdit
import ostie.core.MapObject
import ostie.core.ObjectId
import ostie.core.PointSector
import ostie.core.Sector
import ostie.core.Session
import ostie.core.Shapes
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection

/** The buttons of the drawing panel, in the order Volume + and Volume − walk them. */
enum class DrawButton(
    @StringRes val label: Int,
) {
    ADD(R.string.draw_add),

    /** F4: the other side of the sector, for the rare one wider than a half turn; only while a sector is set. */
    FLIP(R.string.sector_flip),
    UNDO(R.string.draw_undo),

    /** F9: deletes the point chosen at the crosshair; only while editing a shape. */
    DELETE(R.string.delete),
    COLOUR(R.string.draw_colour),
    DONE(R.string.draw_done),
}

/** A line or an area being drawn: nothing is stored before it is done. */
data class Drawing(
    val kind: String,
    val points: List<LatLon> = emptyList(),
    val colour: String = Colours.DEFAULT,
    val selected: DrawButton = DrawButton.ADD,
    /** F4: the point whose sector is set, and where it stands; [points] are then the edges set so far. */
    val sectorOf: ObjectId? = null,
    val stand: LatLon? = null,
    /** F4: distance and magnetic bearing from the stand to the crosshair, as the map moves. */
    val aim: Pair<Double, Double>? = null,
    /** F4: the sector is the side wider than a half turn ([PointSector.shortWay]). */
    val wide: Boolean = false,
    /** The point being moved to the crosshair. */
    val moveOf: ObjectId? = null,
    /** F9: the line or area whose points are edited, and the edit so far; [points] follow it. */
    val editOf: ObjectId? = null,
    val edit: LineEdit? = null,
    /** F9: the point chosen near the crosshair and else the side under it. */
    val chosen: Int? = null,
    val side: Int? = null,
    /** F5: a mission's itinerary is drawn or edited: the panel's title and the new line's name, then what follows. */
    @StringRes val title: Int? = null,
    val name: String? = null,
    val then: ((ObjectId?) -> Unit)? = null,
) {
    val sector: Boolean get() = sectorOf != null
    val area: Boolean get() = kind == Kinds.AREA

    // Once per change of the drawing, not at each frame the panel is drawn.
    val length: Double by lazy { Shapes.length(points, closed = area) }
    val surface: Double by lazy { Shapes.surface(points) }
    val enough: Boolean get() = points.size >= if (sector) 2 else Shapes.minPoints(kind)
}

/**
 * *Line* and *Area* of the wheel (F-20, block L1): a shape drawn at the crosshair, point by point, with no
 * drag (D-64, point 9). By touch: the big *Add a point here*, Undo, Colour, Done. With keys: the arrows move
 * the map under the crosshair, OK presses the selected button (it comes back to *Add* after each other
 * one), Volume + and − go from button to button, X undoes, Back finishes. A shape is saved once, when done,
 * as one event of format version 1 ([Shapes.save]).
 */
class DrawController(
    private val session: () -> Session,
    private val host: Host,
) {
    interface Host {
        fun crosshair(): LatLon?

        /** Moves the map by steps: `dx` to the east, `dy` to the south, as the arrows go. */
        fun pan(
            dx: Int,
            dy: Int,
        )

        /** The drawing or the saved shapes changed: draw them again. */
        fun changed()

        /** "Line 3", "Area 2": the name a new shape gets, changed later from its sheet. */
        fun newName(kind: String): String

        /** Magnetic bearing, in degrees. */
        fun bearing(
            from: LatLon,
            to: LatLon,
        ): Double

        /** Puts the point at [to]. */
        fun movePoint(
            point: ObjectId,
            to: LatLon,
        )

        /** F9: how far from the crosshair a point or a side is still chosen, in metres at this zoom. */
        fun reach(): Double

        /** F9: a short message, as a toast. */
        fun say(
            @StringRes text: Int,
        )

        /** F4: keeps the sector on the point, or removes it (null). */
        fun setSector(
            point: ObjectId,
            sector: Sector?,
        )
    }

    var state by mutableStateOf<Drawing?>(null)
        private set

    fun start(
        kind: String,
        @StringRes title: Int? = null,
        name: String? = null,
        then: ((ObjectId?) -> Unit)? = null,
    ) {
        state = Drawing(kind, title = title, name = name, then = then)
        host.changed()
    }

    /** F4: sets the sector of a point at the crosshair: its first edge, then its second at the range. */
    fun startSector(
        point: ObjectId,
        stand: LatLon,
    ) {
        state = Drawing(Kinds.POI, sectorOf = point, stand = stand)
        aim()
        host.changed()
    }

    /** Moves a point: the map is taken to it, then *Put it here* puts it at the crosshair. */
    fun startMove(point: ObjectId) {
        state = Drawing(Kinds.POI, moveOf = point)
        host.changed()
    }

    /** F9: the points of a line or an area, edited at the crosshair (D-109); a track gives nothing. */
    fun startEdit(
        o: MapObject,
        then: ((ObjectId?) -> Unit)? = null,
    ) {
        val edit = LineEdit.of(o) ?: return
        state = Drawing(o.kind, edit.points, o.colour, editOf = o.id, edit = edit, then = then)
        aim()
        host.changed()
    }

    /** F4: the map moved; the panel follows the crosshair from the stand. F9: the point or side near it is chosen. */
    fun aim() {
        state?.edit?.let { return aimEdit(it) }
        val d = state?.takeIf { it.sector } ?: return
        val stand = d.stand ?: return
        val c = host.crosshair() ?: return
        state = d.copy(aim = UtmProjection.distanceMeters(stand, c) to host.bearing(stand, c))
    }

    /** F4: the sector the edges set so far give with the crosshair; null while it has no width or range. */
    fun sectorNow(): Sector? {
        val d = state?.takeIf { it.sector } ?: return null
        val stand = d.stand ?: return null
        val first = d.points.firstOrNull() ?: return null
        return PointSector.of(stand, first, d.points.getOrNull(1) ?: host.crosshair() ?: return null, d.wide)
    }

    private fun aimEdit(e: LineEdit) {
        val d = state ?: return
        val c = host.crosshair()
        val reach = host.reach()
        val chosen = if (e.held != null) e.held else c?.let { e.pointNear(it, reach) }
        val side = if (chosen != null || c == null) null else e.sideNear(c, reach)
        // Set only when it changes: the panel is not drawn again at each move of the map.
        if (chosen != d.chosen || side != d.side) state = d.copy(chosen = chosen, side = side)
    }

    private fun setEdit(e: LineEdit) {
        state = state?.copy(points = e.points, edit = e, selected = DrawButton.ADD)
        aim()
        host.changed()
    }

    /**
     * F9, the main key: puts the point held; else takes the point chosen; else adds one on the side under the
     * crosshair; else a line goes on from its end. Delete, Undo, Done; Back or the cross leave without keeping.
     */
    private fun pressEdit(
        d: Drawing,
        e: LineEdit,
        button: DrawButton,
    ) {
        val c = host.crosshair()
        when (button) {
            DrawButton.ADD -> {
                if (c == null) return
                val held = e.held
                val chosen = d.chosen
                val side = d.side
                when {
                    held != null -> setEdit(e.put(c))
                    chosen != null -> setEdit(e.take(chosen, c))
                    side != null -> setEdit(e.insert(side, c))
                    e.canAppend -> setEdit(e.append(c))
                    else -> host.say(R.string.edit_aim)
                }
            }
            DrawButton.DELETE -> {
                val chosen = d.chosen?.takeIf { e.held == null } ?: return host.say(R.string.edit_aim_point)
                e.delete(chosen)?.let(::setEdit)
                    ?: host.say(if (e.area) R.string.edit_area_keeps else R.string.edit_line_keeps)
            }
            DrawButton.UNDO -> setEdit(e.undo())
            DrawButton.DONE -> {
                state = null
                // What the screen shows: a point still held goes where the crosshair is.
                val kept = e.kept(c)
                if (kept.changed) d.editOf?.let { kept.save(session(), it) }
                host.changed()
                d.then?.invoke(d.editOf)
            }
            DrawButton.COLOUR, DrawButton.FLIP -> Unit
        }
    }

    fun press(button: DrawButton) {
        val d = state ?: return
        // F9: on what is under the crosshair now; the map's moves look for it only every 50 ms.
        d.edit?.let {
            aimEdit(it)
            return pressEdit(state ?: return, it, button)
        }
        if (d.moveOf != null) {
            if (button == DrawButton.ADD) host.crosshair()?.let { host.movePoint(d.moveOf, it) }
            if (button == DrawButton.ADD || button == DrawButton.DONE) finish()
            return
        }
        if (d.sector) return pressSector(d, button)
        when (button) {
            DrawButton.ADD -> host.crosshair()?.let { set(d.copy(points = d.points + it, selected = DrawButton.ADD)) }
            DrawButton.UNDO -> set(d.copy(points = d.points.dropLast(1), selected = DrawButton.ADD))
            DrawButton.COLOUR ->
                set(
                    d.copy(
                        colour = Colours.all[(Colours.all.indexOf(d.colour) + 1) % Colours.all.size],
                        selected = DrawButton.ADD,
                    ),
                )
            DrawButton.DONE -> if (d.enough) finish() else set(d.copy(selected = DrawButton.ADD))
            DrawButton.FLIP, DrawButton.DELETE -> Unit
        }
    }

    private fun pressSector(
        d: Drawing,
        button: DrawButton,
    ) {
        when (button) {
            DrawButton.ADD -> {
                val c = host.crosshair() ?: return
                // The second edge must give a sector: a width and a range.
                if (d.points.size == 1 && PointSector.of(d.stand ?: return, d.points[0], c) == null) return
                set(d.copy(points = d.points + c, selected = DrawButton.ADD))
                if (state?.enough == true) finish()
            }
            DrawButton.UNDO -> set(d.copy(points = d.points.dropLast(1), selected = DrawButton.ADD))
            DrawButton.FLIP -> set(d.copy(wide = !d.wide, selected = DrawButton.ADD))
            DrawButton.COLOUR -> {
                state = null
                d.sectorOf?.let { host.setSector(it, null) }
                host.changed()
            }
            DrawButton.DONE -> finish()
            DrawButton.DELETE -> Unit
        }
    }

    /** Back: kept if it has enough points, otherwise there is nothing to keep; a sector half set is dropped. */
    fun finish() {
        val d = state ?: return
        state = null
        if (d.moveOf != null) return host.changed()
        // F9: leaving an edit keeps the shape as it was.
        if (d.edit != null) {
            if (d.edit.kept(host.crosshair()).changed) host.say(R.string.edit_not_kept)
            host.changed()
            d.then?.invoke(d.editOf)
            return
        }
        if (d.sector) {
            val sector =
                d.stand?.let { stand ->
                    if (d.enough) PointSector.of(stand, d.points[0], d.points[1], d.wide) else null
                }
            if (sector != null) d.sectorOf?.let { host.setSector(it, sector) }
            return host.changed()
        }
        val saved =
            if (d.enough) {
                Shapes.save(
                    session(),
                    d.kind,
                    d.name ?: host.newName(d.kind),
                    d.colour,
                    d.points,
                )
            } else {
                null
            }
        host.changed()
        d.then?.invoke(saved)
    }

    fun handleKey(keyCode: Int): Boolean {
        val d = state ?: return false
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> host.pan(-1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> host.pan(1, 0)
            KeyEvent.KEYCODE_DPAD_UP -> host.pan(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> host.pan(0, 1)
            KeyEvent.KEYCODE_VOLUME_UP -> select(d, -1)
            KeyEvent.KEYCODE_VOLUME_DOWN -> select(d, 1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> press(d.selected)
            KeyEvent.KEYCODE_BUTTON_X -> press(DrawButton.UNDO)
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_START -> finish()
            else -> return false
        }
        return true
    }

    private fun select(
        d: Drawing,
        by: Int,
    ) {
        val keys =
            if (d.edit != null) {
                listOf(DrawButton.ADD, DrawButton.DELETE, DrawButton.UNDO, DrawButton.DONE)
            } else {
                DrawButton.entries.filter { (it != DrawButton.FLIP || d.sector) && it != DrawButton.DELETE }
            }
        state = d.copy(selected = keys[(keys.indexOf(d.selected) + by).coerceIn(0, keys.lastIndex)])
    }

    private fun set(d: Drawing) {
        state = d
        host.changed()
    }
}

@StringRes
fun colourLabel(colour: String): Int =
    when (colour) {
        Colours.ORANGE -> R.string.colour_orange
        Colours.YELLOW -> R.string.colour_yellow
        Colours.GREEN -> R.string.colour_green
        Colours.BLUE -> R.string.colour_blue
        Colours.PURPLE -> R.string.colour_purple
        Colours.BLACK -> R.string.colour_black
        Colours.WHITE -> R.string.colour_white
        else -> R.string.colour_red
    }
