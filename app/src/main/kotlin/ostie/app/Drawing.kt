package ostie.app

import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ostie.core.Colours
import ostie.core.Kinds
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
) {
    val sector: Boolean get() = sectorOf != null
    val area: Boolean get() = kind == Kinds.AREA
    val length: Double get() = Shapes.length(points, closed = area)
    val surface: Double get() = Shapes.surface(points)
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

        /** F4: keeps the sector on the point, or removes it (null). */
        fun setSector(
            point: ObjectId,
            sector: Sector?,
        )
    }

    var state by mutableStateOf<Drawing?>(null)
        private set

    fun start(kind: String) {
        state = Drawing(kind)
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

    /** F4: the map moved; the panel follows the crosshair from the stand. */
    fun aim() {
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

    fun press(button: DrawButton) {
        val d = state ?: return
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
            DrawButton.FLIP -> Unit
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
        }
    }

    /** Back: kept if it has enough points, otherwise there is nothing to keep; a sector half set is dropped. */
    fun finish() {
        val d = state ?: return
        state = null
        if (d.moveOf != null) return host.changed()
        if (d.sector) {
            val sector =
                d.stand?.let { stand ->
                    if (d.enough) PointSector.of(stand, d.points[0], d.points[1], d.wide) else null
                }
            if (sector != null) d.sectorOf?.let { host.setSector(it, sector) }
            return host.changed()
        }
        if (d.enough) Shapes.save(session(), d.kind, host.newName(d.kind), d.colour, d.points)
        host.changed()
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
        val keys = DrawButton.entries.filter { it != DrawButton.FLIP || d.sector }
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
