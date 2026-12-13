package ostie.core.design

import ostie.core.Colours
import ostie.core.map.MapTheme

// Every colour and size of the interface, written once for both phones (D-93, pick 6): the tables of
// `docs/DESIGN.md`, in the same order. Plain numbers only, so that Swift reads them as they are: a colour of
// a panel is an ARGB number (0xAARRGGBB), a colour drawn on the map is "#RRGGBB" as the map library takes
// it, sizes are dp on Android and points on iPhone, text sizes sp on Android. A value changes here, with
// `docs/DESIGN.md`, and nowhere else: `ColoursOnlyInTheCoreTest` fails on a colour typed in an app.

/** The roles of the panels in one theme (`docs/DESIGN.md`, *Colours of the panels*), ARGB. */
data class PanelColours(
    /** Panels, the readout, map buttons. */
    val panel: Long,
    /** Buttons, tabs and fields inside a panel. */
    val raised: Long,
    /** Text and icons. */
    val ink: Long,
    /** Secondary text, section labels. */
    val muted: Long,
    /** The rule between two lines of a list. */
    val line: Long,
    /** What is active (rule 7). */
    val accent: Long,
    /** Text and icon on the accent. */
    val accentInk: Long,
    /** The selected line. */
    val selected: Long,
    /** *Delete* and messages of failure. */
    val error: Long,
    /** Not a role: the veil laid over a colour shown in a panel (the swatch of a drawing, the icon of a line). */
    val mapFilter: Long,
)

object Design {
    val day =
        PanelColours(
            panel = 0xFF14181B,
            raised = 0xFF232A2F,
            ink = 0xFFF4F1E8,
            muted = 0xFFDAD6CC,
            line = 0xFF374047,
            accent = 0xFFFF7A1A,
            accentInk = 0xFF14181B,
            // White at 25 %: a grey, no colour of the map can be taken for it (D-59).
            selected = 0x40FFFFFF,
            error = 0xFFFFB4AB,
            mapFilter = 0x00000000,
        )

    val night =
        PanelColours(
            panel = 0xFF0A0C0D,
            raised = 0xFF15191C,
            ink = 0xFFC9C4B6,
            muted = 0xFF959184,
            line = 0xFF272D32,
            accent = 0xFFB9590C,
            accentInk = 0xFF0A0C0D,
            // Ink at 20 %.
            selected = 0x33C9C4B6,
            error = 0xFFD9958D,
            // shortcut: the map is only darkened; a true night map (inverted, as in the mock-up) needs
            // night colours in the map style or a colour filter on the map view, to measure on the S7.
            mapFilter = 0x8C000000,
        )

    val redNight =
        PanelColours(
            panel = 0xFF000000,
            raised = 0xFF1C0403,
            ink = 0xFFE3251B,
            muted = 0xFFA11C14,
            line = 0xFF4D0D09,
            accent = 0xFFE3251B,
            accentInk = 0xFF000000,
            selected = 0xFF4D0D09,
            error = 0xFFE3251B,
            // shortcut: a dark red veil, not a red filter: the map keeps a little of its own colours under it.
            mapFilter = 0xC4500000,
        )

    fun panels(theme: MapTheme): PanelColours =
        when (theme) {
            MapTheme.DAY -> day
            MapTheme.NIGHT -> night
            MapTheme.RED_NIGHT -> redNight
        }

    // Fixed, outside the themes.

    /** Under the wheel: black at 73 %. */
    const val VEIL: Long = 0xBB000000

    /** Opacity of the ink in the ring around an action of the wheel. */
    const val WHEEL_RING_ALPHA = 0.33f

    /** Opacity of the ink in the ground of the terrain profile. */
    const val GROUND_ALPHA = 0.4f

    /** The line of sight of the profile, clear and blocked; in red night `ink` and `muted` instead. */
    const val SIGHT_CLEAR: Long = 0xFF7CFC9A
    const val SIGHT_BLOCKED: Long = 0xFFFFD166

    /** Opacity of the eye of a list when the thing is hidden on the map. */
    const val HIDDEN_ALPHA = 0.35f
}

/** `docs/DESIGN.md`, *Type*: sp on Android, points on iPhone. */
object TextSize {
    /** The position, first line of the readout. */
    const val BIG = 20

    /** The main figure of a banner: a bearing, a distance. */
    const val FIGURE = 22

    /** The other lines of a banner. */
    const val READOUT = 15

    /** Lines, buttons, fields, titles of panels. */
    const val LINE = 16

    /** Text under a label, section labels, labels of the wheel, the lower lines of the readout. */
    const val SMALL = 13
}

/** `docs/DESIGN.md`, *Shape and size*: dp on Android, points on iPhone. */
object Size {
    /** Panels and everything inside them. */
    const val CORNER = 6

    /** An action of the wheel. */
    const val WHEEL_CORNER = 16

    /** The position readout: on the side of its accent edge, and on the other. */
    const val READOUT_EDGE_CORNER = 4
    const val READOUT_CORNER = 12

    /** Buttons that float on the map, and Actions; their icons. */
    const val MAP_BUTTON = 56
    const val ACTIONS_BUTTON = 68
    const val ICON = 26
    const val ACTIONS_ICON = 34

    /** An action of the wheel. */
    const val WHEEL_ITEM_WIDTH = 80
    const val WHEEL_ITEM_HEIGHT = 64

    /** Heights: a line, a header (its back and close are square), a tab or button at least. */
    const val LINE = 54
    const val HEADER = 52
    const val BUTTON = 48

    /** The keys of a drawing and its main key; a key of the digit pad; the eye of a list (wide). */
    const val DRAW_KEY = 54
    const val DRAW_MAIN_KEY = 64
    const val DIGIT_KEY = 56
    const val EYE_WIDTH = 60

    /** Between and around what floats on the map; inside a panel. */
    const val GAP = 8
    const val PANEL_PADDING = 14

    /** A side panel in landscape; in portrait, the most of the height a panel takes. */
    const val SIDE_PANEL = 360
    const val PORTRAIT_PANEL_MAX = 0.72f

    /** The crosshair across; its dark line over its light one. */
    const val CROSSHAIR = 32
    const val CROSSHAIR_DARK_WIDTH = 1.5f
    const val CROSSHAIR_LIGHT_WIDTH = 4

    /** A point symbol on the map. */
    const val SYMBOL = 36
}

/** `docs/DESIGN.md`, *On the map*: day colours, "#RRGGBB"; widths in the map library's pixels. */
object MapColours {
    /** The crosshair, as ARGB: black on white (on the theme's ink at night). */
    const val CROSSHAIR_DARK: Long = 0xFF000000
    const val CROSSHAIR_LIGHT: Long = 0xFFFFFFFF

    const val GRID = "#C2006B"
    const val GRID_WIDTH = 1.2f
    const val GRID_OPACITY = 0.65f
    const val SUB_GRID_WIDTH = 0.8f
    const val SUB_GRID_OPACITY = 0.5f
    const val GRID_JUNCTION_WIDTH = 4f
    const val GRID_JUNCTION_OPACITY = 0.85f
    const val GRID_NUMBER_SIZE = 14f
    const val GRID_NUMBER_HALO = 2f

    const val POSITION = "#1E6FD9"
    const val TRACK = "#1E6FD9"
    const val TRACK_WIDTH = 3f
    const val MEASURE = "#A3154F"
    const val MEASURE_WIDTH = 2.5f
    const val TARGET = "#F5A623"
    const val FRAME = "#FF7A1A"
    const val FRAME_WIDTH = 3f

    /** A round mark: my position, the target; white ring. */
    const val DOT_RADIUS = 7f
    const val DOT_RING = 2f

    /** The light and the dark of rings, halos and casings. */
    const val WHITE = "#FFFFFF"
    const val BLACK = "#000000"

    /** A line or an area drawn by hand: its line, its casing, its fill, the dots of a drawing. */
    const val SHAPE_WIDTH = 3f
    const val CASING_WIDTH = 6f
    const val CASING_OPACITY = 0.5f
    const val AREA_FILL = 0.18f
    const val DRAFT_DOT_RADIUS = 5f

    /** The eight colours of a drawing, by their name in the objects format. */
    val DRAWING =
        mapOf(
            Colours.RED to "#E53935",
            Colours.ORANGE to "#FB8C00",
            Colours.YELLOW to "#FDD835",
            Colours.GREEN to "#43A047",
            Colours.BLUE to "#1E88E5",
            Colours.PURPLE to "#8E24AA",
            Colours.BLACK to "#212121",
            Colours.WHITE to "#FAFAFA",
        )

    /** The drawing colours that take a white casing; the others take a black one. */
    val WHITE_CASING = setOf(Colours.BLACK, Colours.BLUE, Colours.PURPLE)

    /** A plain point; the letters of one's own symbol; the frame of a NATO unit. As ARGB, drawn in a picture. */
    const val PLAIN_POINT: Long = 0xFFE5484D
    const val LETTERS: Long = 0xFF222222
    const val SYMBOL_GROUND: Long = 0xFFFFFFFF
    const val NATO_LINE: Long = 0xFF000000

    /** The fills of APP-6 for the four affiliations, ARGB. */
    val NATO_FILLS =
        mapOf(
            "friend" to 0xFF80E0FF,
            "hostile" to 0xFFFF8080,
            "neutral" to 0xFFAAFFAA,
            "unknown" to 0xFFFFFF80,
        )

    /** Laid over a symbol at night (black at 24 %). */
    const val SYMBOL_NIGHT_SHADE: Long = 0x3C000000

    /** The ground of the map while no map is found. */
    const val NO_MAP = "#EDEAE2"
}
