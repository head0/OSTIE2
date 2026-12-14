package ostie.app

import android.view.KeyEvent
import androidx.annotation.StringRes
import ostie.core.app.LibraryTab

/**
 * The short menu of the mock-up (block I2). *Missions* will come first (D-76, not in the plan); *All
 * actions* opens the menu of D-59, unchanged, so that nothing loses its way in.
 */
enum class ShortMenuLine(
    @StringRes val label: Int,
) {
    MY_THINGS(R.string.my_things),

    /** A point for the hunting tools, its sheet open on them (Hugo found none on either phone, 14/12/2026). */
    HUNT_POINT(R.string.hunt_point),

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

/** The lines of an object's sheet, top to bottom, as in the mock-up. Move and Export wait for later blocks. */
enum class SheetAction(
    @StringRes val label: Int,
) {
    GO_THERE(R.string.go_there),
    SEE_ON_MAP(R.string.see_on_map),
    SYMBOL(R.string.change_symbol),
    RENAME(R.string.rename),

    /** A point: put again at the crosshair, the map first taken to it. */
    MOVE(R.string.move_point),

    /** A line or an area: each press, the next of the format's colours. */
    COLOUR(R.string.draw_colour),
    COPY_POSITION(R.string.copy_the_position),

    /** A point: each press, the next rings of `PointRings.choices`, none after the last (F3). */
    RINGS(R.string.rings),

    /** A point: sets its sector at the crosshair, as the drawing of a line does (F4, D-98). */
    SECTOR(R.string.sector),
    ON_MAP(R.string.on_the_map),
    DELETE(R.string.delete),
}

/** Only its creator deletes an object (D-42): for the others there is no Delete line. */
fun sheetActions(
    tab: LibraryTab,
    canDelete: Boolean,
    huntFirst: Boolean = false,
): List<SheetAction> {
    val all =
        when (tab) {
            LibraryTab.POINTS ->
                listOf(
                    SheetAction.GO_THERE,
                    SheetAction.SEE_ON_MAP,
                    SheetAction.SYMBOL,
                    SheetAction.RINGS,
                    SheetAction.SECTOR,
                    SheetAction.RENAME,
                    SheetAction.MOVE,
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
    val first = if (huntFirst) listOf(SheetAction.RINGS, SheetAction.SECTOR).filter { it in all } else emptyList()
    return (first + (all - first.toSet())).let { if (canDelete) it else it - SheetAction.DELETE }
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
