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
    /** *Delete* and messages of failure: one red (D-93, pick 1). */
    val error: Long,
    /** Not a role: the veil laid over a point symbol shown in a panel; a colour of a drawing goes through `MapNight.overlay`. */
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
            // The mock-up's red (D-93, pick 1).
            error = 0xFFFF5A4A,
            mapFilter = 0x00000000,
        )

    val night =
        PanelColours(
            panel = 0xFF0A0C0D,
            raised = 0xFF15191C,
            ink = 0xFFC9C4B6,
            muted = 0xFF959184,
            line = 0xFF272D32,
            // A little lighter than the mock-up's #B9590C, so that `accentInk` on it holds 4.5 to 1 (U2).
            accent = 0xFFC8600E,
            accentInk = 0xFF0A0C0D,
            // The day red, dimmed: 4.5 to 1 or more on `panel` and `raised`.
            error = 0xFFE5503F,
            // shortcut: the map is only darkened; a true night map (inverted, as in the mock-up) needs
            // night colours in the map style or a colour filter on the map view, to measure on the S7.
            mapFilter = 0x8C000000,
        )

    val redNight =
        PanelColours(
            panel = 0xFF000000,
            // Reds with no green and no blue (D-93, pick 7; audit 9). Secondary text is smaller, not fainter
            // (rule 2): `muted` is just under `ink`, so that both hold 4.5 to 1 on `panel` and on `raised`.
            raised = 0xFF140000,
            ink = 0xFFFF0000,
            muted = 0xFFF00000,
            line = 0xFF500000,
            accent = 0xFFFF0000,
            accentInk = 0xFF000000,
            error = 0xFFFF0000,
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

    /** Opacity of a whole button that cannot act now (`docs/DESIGN.md`, *States*). */
    const val DISABLED_ALPHA = 0.35f
}

/** `docs/DESIGN.md`, *Type*: sp on Android, points on iPhone. */
object TextSize {
    /** The title of a panel, as prominent as the back and close buttons beside it. */
    const val TITLE = 20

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

    /** A rim in the panel's colour around Actions: orange alone fades into an orange road (audit 3). */
    const val ACTIONS_RIM = 3
    const val ICON = 26
    const val ACTIONS_ICON = 34

    /** An action of the wheel. */
    const val WHEEL_ITEM_WIDTH = 80
    const val WHEEL_ITEM_HEIGHT = 64

    /** Heights: a line, a header (its back and close are square). */
    const val LINE = 54
    const val HEADER = 52

    /** The least width and height of whatever is touched (rule 4): a button, a tab, a tile, a line. */
    const val BUTTON = 48

    /** The accent outline of the value chosen in a set: a tab, a view, a theme. */
    const val OUTLINE = 3

    /** The keys of a drawing and its main key; a key of the digit pad; the eye of a list (wide). */
    const val DRAW_KEY = 54
    const val DRAW_MAIN_KEY = 64
    const val DIGIT_KEY = 56
    const val EYE_WIDTH = 60

    /** Between and around what floats on the map; inside a panel. */
    const val GAP = 8
    const val PANEL_PADDING = 14

    /**
     * A section header of a panel: a rule [RULE] thick with [SECTION_ABOVE] above it (no rule above the first header),
     * then the label [SECTION_UNDER_RULE] under it, set [SECTION_INSET] from the edge (the rows are at
     * [PANEL_PADDING]), and [SECTION_BELOW] before its first row.
     */
    const val RULE = 1
    const val SECTION_ABOVE = 14
    const val SECTION_UNDER_RULE = 8
    const val SECTION_INSET = 8
    const val SECTION_BELOW = 2

    /**
     * A group title of *All actions* (D-101), a screen of blocks where a section header did not stand out from the
     * lines: [TextSize.TITLE], bold, `ink`, [GROUP_TITLE_ABOVE] from the top of its block, then [GROUP_TITLE_BELOW]
     * under the words a rule [GROUP_RULE] thick in `muted` across the block, right over the first line.
     */
    const val GROUP_TITLE_ABOVE = 10
    const val GROUP_TITLE_BELOW = 8
    const val GROUP_RULE = 2

    /** The bar at the right of a panel whose content is longer than it: always there then, never when all is seen. */
    const val SCROLL_BAR = 4
    const val SCROLL_BAR_MIN = 24

    /**
     * The short menu in landscape (Hugo, 14/12/2026): its six lines fit without scrolling on the smallest screen, the
     * Galaxy S7's [SMALLEST_LANDSCAPE] dp under its status bar. Header and lines at the touch minimum [BUTTON], no gap
     * above or below the panel: 48 + 6 × 48 = 336. In portrait it keeps [HEADER] and [LINE].
     */
    const val SHORT_MENU_HEADER = BUTTON
    const val SHORT_MENU_LINE = BUTTON
    const val SHORT_MENU_GAP = 0
    const val SMALLEST_LANDSCAPE = 336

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

    /**
     * My position (U4): a disc with a white ring in a pale halo, and, while the compass runs, a wedge where the phone
     * points. The wedge as the iPhone draws it: its tip [HEADING_TIP] above the centre, its base [HEADING_BASE] above,
     * [HEADING_HALF_WIDTH] to each side, in dp (points on the iPhone). Told from a plain point by the halo and the wedge.
     */
    const val POSITION = "#1E6FD9"
    const val POSITION_HALO_RADIUS = 14f
    const val POSITION_HALO_OPACITY = 0.25f
    const val HEADING_TIP = 28f
    const val HEADING_BASE = 11f
    const val HEADING_HALF_WIDTH = 10f

    /** Tracks (U4, as the mock-up): on a white casing; the one being recorded solid, a saved one dotted. */
    const val TRACK = "#1E6FD9"
    const val TRACK_WIDTH = 3f
    const val TRACK_CASING_WIDTH = 6f
    const val TRACK_DOT = 0.1f
    const val TRACK_DOT_GAP = 2f

    /**
     * The measure (U4, as the mock-up): black on a white casing, which leaves magenta to the grid; its rings dashed on
     * a casing too. Its dashes are long: about twice the map's paths, three times a point's rings ([POINT_RING]), which carry numbers.
     */
    const val MEASURE = "#141414"
    const val MEASURE_WIDTH = 2.5f
    const val MEASURE_CASING_WIDTH = 5.5f
    const val MEASURE_RING_WIDTH = 1.5f
    const val MEASURE_RING_CASING = 4f
    const val MEASURE_RING_DASH = 10f
    const val MEASURE_RING_GAP = 4f

    /**
     * A measure placed on the map (F8, D-111): dark teal, which no other thing on the map is (the running measure is
     * black, the grid magenta, tracks blue, a point's rings grey, a sector red, an area's colours are the user's). A
     * solid line with a dot at its start, circles dashed at a medium length (the running measure's are long, a point's
     * short), each written at its top, and the length of the line at its middle, so that it is told in red night by
     * its shape, its dot and its numbers (rule 3), whatever the colour becomes.
     */
    const val PLACED = "#00695C"
    const val PLACED_WIDTH = 2.5f
    const val PLACED_CASING_WIDTH = 5.5f
    const val PLACED_RING_WIDTH = 1.5f
    const val PLACED_RING_CASING = 4f
    const val PLACED_RING_DASH = 6f
    const val PLACED_RING_GAP = 3f
    const val PLACED_DOT_RADIUS = 5f
    const val PLACED_DOT_RING = 2f

    /** The target of *Go there* (U4): a ring in the accent on a white casing, no longer a second orange disc. */
    const val TARGET = "#FF7A1A"
    const val TARGET_RADIUS = 10f
    const val TARGET_RING = 3f
    const val TARGET_CASING = 6f

    /** The frame of *Keep the map* (U4, as the mock-up): dashed. */
    const val FRAME = "#FF7A1A"
    const val FRAME_WIDTH = 3f
    const val FRAME_DASH = 3f
    const val FRAME_GAP = 2f

    /** A round mark: my position, a plain point; white ring. */
    const val DOT_RADIUS = 7f
    const val DOT_RING = 2f

    /** The light and the dark of rings, halos and casings. */
    const val WHITE = "#FFFFFF"
    const val BLACK = "#000000"

    /** A line or an area drawn by hand: its line, its casing, its fill, the dots of a drawing. */
    const val SHAPE_WIDTH = 3f

    /**
     * The itineraries of a mission (D-110, pictures 4 and 5 of the missions design): the main solid, an alternative
     * in dashes, a return in dash and dot; lengths in line widths, the casing showing in the gaps.
     */
    const val WAY_DASH = 3f
    const val WAY_GAP = 1.5f
    const val WAY_DOT = 0.5f
    const val CASING_WIDTH = 8f

    /** F6a: the way followed is drawn thicker; the line from me to its nearest point, dashed, in red like the notice. */
    const val FOLLOWED_WIDTH = 6f
    const val FOLLOW_GUIDE = "#C0392B"
    const val FOLLOW_GUIDE_WIDTH = 3f

    const val CASING_OPACITY = 0.9f
    const val AREA_FILL = 0.18f
    const val DRAFT_DOT_RADIUS = 5f

    /** F9: the point chosen at the crosshair while a shape is edited, a ring round its dot (told by shape). */
    const val EDIT_CHOSEN_RADIUS = 13f
    const val EDIT_CHOSEN_RING = 3f

    /**
     * Rings around a point (F3): a dark dashed line over a white casing, its distance written at its top. The dashes
     * and the casing tell it from the map's black paths and from the measure's long-dashed rings (rule 3).
     */
    const val POINT_RING = "#222222"
    const val POINT_RING_WIDTH = 1.5f
    const val POINT_RING_CASING = 4f
    const val POINT_RING_DASH = 3f
    const val POINT_RING_GAP = 2f
    const val POINT_RING_TEXT_SIZE = 13f

    /**
     * A sector from a point (F4, D-98): a closed wedge from the stand, its outline solid on a white casing, its inside
     * hatched with thin diagonal lines [SECTOR_HATCH] apart. Told from the measure (one open line) and from the rings
     * (dashed circles) by its shape, and from a drawn area (an even see-through fill) by the hatching (rule 3), in
     * every theme. Deep red: the colour hunters give a shooting angle.
     */
    const val SECTOR = "#B3261E"
    const val SECTOR_WIDTH = 2.5f
    const val SECTOR_CASING = 5.5f
    const val SECTOR_HATCH = 14f
    const val SECTOR_HATCH_WIDTH = 1f

    /** Each line of the hatching on a white casing, as the outline: without it, red night loses the hatching. */
    const val SECTOR_HATCH_CASING = 3f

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
