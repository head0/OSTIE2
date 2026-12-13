package ostie.app

import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ostie.core.Colours
import ostie.core.Kinds
import ostie.core.Session
import ostie.core.Shapes
import ostie.core.grid.LatLon

/** The buttons of the drawing panel, in the order Volume + and Volume − walk them. */
enum class DrawButton(
    @StringRes val label: Int,
) {
    ADD(R.string.draw_add),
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
) {
    val area: Boolean get() = kind == Kinds.AREA
    val length: Double get() = Shapes.length(points, closed = area)
    val surface: Double get() = Shapes.surface(points)
    val enough: Boolean get() = points.size >= Shapes.minPoints(kind)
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
    }

    var state by mutableStateOf<Drawing?>(null)
        private set

    fun start(kind: String) {
        state = Drawing(kind)
        host.changed()
    }

    fun press(button: DrawButton) {
        val d = state ?: return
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
        }
    }

    /** Back: kept if it has enough points, otherwise there is nothing to keep. */
    fun finish() {
        val d = state ?: return
        state = null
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
        state =
            d.copy(selected = DrawButton.entries[(d.selected.ordinal + by).coerceIn(0, DrawButton.entries.lastIndex)])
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

/** "850 m", "12.4 km". */
fun formatLength(meters: Double): String =
    if (meters < 1000) "${meters.toInt()} m" else "${(meters / 100).toInt() / 10.0} km"
