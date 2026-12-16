package ostie.core.module

import ostie.core.Kinds

/**
 * Modules shipped with the app. The V0.1 ones are solo; the group ones are declared
 * to reserve their buttons, their logic arrives with their version.
 */
object BuiltinModules {
    /** V0.1: points of interest, notes, tracks, measures. */
    object Notebook : OstieModule {
        override val id = "notebook"
        override val objectKinds = setOf(Kinds.POI, Kinds.NOTE, Kinds.TRACK, Kinds.MEASURE)
        override val actions =
            listOf(
                Action(DROP_POINT, "Drop a point here", Button.VOLUME_UP),
                Action(TRACK, "Record my track, or stop"),
                Action(POINT_SYMBOL, "Drop a point with a symbol, or change the point under the crosshair"),
                Action(HUNT_POINT, "Drop a hunting point and open its rings and sector"),
            )
    }

    /** V0.1: maps, compass, grid. */
    object Navigation : OstieModule {
        override val id = "navigation"
        override val actions =
            listOf(
                // Volume − short: the next view; long: the Map panel (D-64, point 7).
                Action(
                    NEXT_VIEW,
                    "Next view of the maps: map, photo, lines over photo, see-through photo",
                    Button.VOLUME_DOWN,
                ),
                Action(MAP_PANEL, "The Map panel: view, grid, relief, contours", Button.Y),
                Action(NEXT_MAP, "Put the top map under the others, so the next one comes up"),
                Action(RECENTER, "Back to my position", Button.A),
                Action(CHOOSE_MAP, "My maps: on the phone, regions, my own maps"),
                Action(SEARCH, "Search and go to", Button.X),
                Action(NAVIGATE, "Navigate to the crosshair, or stop", Button.B),
                Action(POSITION_FORMATS, "Position: formats and copy", Button.FN),
                Action(MEASURE, "Measure from the crosshair, or stop"),
                Action(GRID, "Show or hide the grid"),
                // Since block I4 the theme is chosen in Settings, with the position format and the rest.
                Action(SETTINGS, "Settings: theme, position format, grid, over the lock screen, about"),
                // Expert mode is gone (D-72): what it hid is there for everyone.
                Action(LOCK_SCREEN, "Stay usable over the lock screen, or not"),
                Action(NORTH_LOCK, "Lock the map with north up, or not (long press on the compass)"),
                // There are more actions than buttons: the others are in a menu.
                Action(MENU, "More actions", Button.HOME),
            )
    }

    /** V0.2: priority alert on every channel. */
    object Sos : OstieModule {
        override val id = "sos"
        override val eventTypes = setOf("sos.alert", "sos.cancel")
        override val actions = listOf(Action(SOS_TRIGGER, "SOS (long press)", Button.SOS))
        override val groupOnly = true
    }

    /** V0.2: members' positions. */
    object Positions : OstieModule {
        override val id = "positions"
        override val eventTypes = setOf("position.report")
        override val groupOnly = true
    }

    /** V0.4: voice. */
    object Ptt : OstieModule {
        override val id = "ptt"
        override val actions = listOf(Action(PTT_TALK, "Talk (hold)", Button.PTT))
        override val groupOnly = true
    }

    const val DROP_POINT = "notebook.drop-point"
    const val NEXT_MAP = "navigation.next-map"
    const val NEXT_VIEW = "navigation.next-view"
    const val MAP_PANEL = "navigation.map-panel"
    const val RECENTER = "navigation.recenter"
    const val CHOOSE_MAP = "navigation.choose-map"
    const val SEARCH = "navigation.search"
    const val NAVIGATE = "navigation.navigate"
    const val POSITION_FORMATS = "navigation.position-formats"
    const val MEASURE = "navigation.measure"
    const val MENU = "navigation.menu"
    const val GRID = "navigation.grid"
    const val SETTINGS = "navigation.settings"
    const val LOCK_SCREEN = "navigation.lock-screen"
    const val NORTH_LOCK = "navigation.north-lock"
    const val TRACK = "notebook.track"
    const val POINT_SYMBOL = "notebook.point-symbol"

    /** Its words (*Stand*, *Affût*) may change (Hugo, 14/12/2026): they live in the strings only. */
    const val HUNT_POINT = "notebook.hunt-point"
    const val SOS_TRIGGER = "sos.trigger"
    const val PTT_TALK = "ptt.talk"

    fun registry(): ModuleRegistry =
        ModuleRegistry().apply {
            listOf(Notebook, Navigation, Sos, Positions, Ptt).forEach(::register)
        }
}
