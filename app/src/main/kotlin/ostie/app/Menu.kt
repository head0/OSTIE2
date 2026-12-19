package ostie.app

import androidx.annotation.StringRes
import ostie.core.module.BuiltinModules

/** A titled group of the menu (D-59). */
class MenuGroup(
    @StringRes val title: Int,
    val actions: List<String>,
)

/**
 * The menu, from top to bottom, in three groups in the order of use: every action of the app
 * (D-44), so that arrows, confirm, close and menu reach everything. A button that does one of
 * these is only a shortcut. Since block I3 there is no expert mode (D-72): every line is for everyone.
 */
private val MENU_GROUPS =
    listOf(
        MenuGroup(
            R.string.menu_group_map,
            listOf(
                BuiltinModules.RECENTER,
                BuiltinModules.SEARCH,
                BuiltinModules.MAP_PANEL,
                BuiltinModules.NEXT_VIEW,
                BuiltinModules.CHOOSE_MAP,
                BuiltinModules.NEXT_MAP,
            ),
        ),
        MenuGroup(
            R.string.menu_group_points,
            listOf(
                BuiltinModules.DROP_POINT,
                BuiltinModules.POINT_SYMBOL,
                BuiltinModules.NAVIGATE,
                BuiltinModules.MEASURE,
                BuiltinModules.MEASURE_PLACE,
                BuiltinModules.TRACK,
            ),
        ),
        MenuGroup(
            R.string.menu_group_settings,
            listOf(
                BuiltinModules.GRID,
                BuiltinModules.NORTH_LOCK,
                BuiltinModules.POSITION_FORMATS,
                BuiltinModules.SETTINGS,
                BuiltinModules.LOCK_SCREEN,
            ),
        ),
    )

fun menuGroups(): List<MenuGroup> = MENU_GROUPS

/** The lines shown, top to bottom: the index of a line is its place in this list. */
fun menuActions(): List<String> = menuGroups().flatMap { it.actions }

/**
 * Longest text of a line, label and state together, that fits on one line at the size of the
 * menu on a 360 dp wide phone (measured on the emulator at the S7's screen size, block 1c).
 */
const val MENU_LINE_MAX = 24

/** What the menu needs to know of the app to word its lines. */
data class MenuState(
    val navigating: Boolean = false,
    val measuring: Boolean = false,
    val tracking: Boolean = false,
    val grid: Boolean = true,
    val lockScreen: Boolean = false,
    val northLock: Boolean = false,
)

/** One line of the menu: its text and, for a setting, its state, written on the right (D-59). */
class MenuLine(
    @StringRes val label: Int,
    @StringRes val state: Int? = null,
)

fun menuLine(
    action: String,
    s: MenuState,
): MenuLine {
    fun setting(
        @StringRes label: Int,
        on: Boolean,
    ) = MenuLine(label, if (on) R.string.state_on else R.string.state_off)
    return when (action) {
        BuiltinModules.RECENTER -> MenuLine(R.string.my_position)
        BuiltinModules.SEARCH -> MenuLine(R.string.search_button)
        BuiltinModules.MAP_PANEL -> MenuLine(R.string.menu_map_panel)
        BuiltinModules.NEXT_VIEW -> MenuLine(R.string.menu_next_view)
        BuiltinModules.CHOOSE_MAP -> MenuLine(R.string.my_maps)
        BuiltinModules.NEXT_MAP -> MenuLine(R.string.menu_next_map)
        BuiltinModules.GRID -> setting(R.string.menu_grid, s.grid)
        BuiltinModules.DROP_POINT -> MenuLine(R.string.drop_point)
        BuiltinModules.POINT_SYMBOL -> MenuLine(R.string.point_symbol)
        BuiltinModules.NAVIGATE -> MenuLine(if (s.navigating) R.string.stop_navigation else R.string.go_there)
        BuiltinModules.MEASURE -> MenuLine(if (s.measuring) R.string.stop_measure else R.string.measure)
        BuiltinModules.MEASURE_PLACE -> MenuLine(R.string.place_measure)
        BuiltinModules.TRACK -> MenuLine(if (s.tracking) R.string.stop_track else R.string.record_track)
        BuiltinModules.POSITION_FORMATS -> MenuLine(R.string.position_formats)
        BuiltinModules.SETTINGS -> MenuLine(R.string.settings)
        BuiltinModules.LOCK_SCREEN -> setting(R.string.menu_lock_screen, s.lockScreen)
        BuiltinModules.NORTH_LOCK -> setting(R.string.menu_north_lock, s.northLock)
        else -> error("No menu label for $action")
    }
}

/**
 * Left and right go to the neighbouring group, on the same row or the last one of a shorter group;
 * up and down walk the lines one by one, across the groups. Returns the new flat index.
 */
fun menuAcross(
    groups: List<MenuGroup>,
    selected: Int,
    step: Int,
): Int {
    var start = 0
    for ((g, group) in groups.withIndex()) {
        val end = start + group.actions.size
        if (selected < end) {
            val to = groups.getOrNull(g + step) ?: return selected
            val toStart = groups.take(g + step).sumOf { it.actions.size }
            return toStart + (selected - start).coerceAtMost(to.actions.lastIndex)
        }
        start = end
    }
    return selected
}
