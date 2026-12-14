package ostie.core.design

import ostie.core.map.MapTheme
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** D-93, pick 6: the values of `docs/DESIGN.md`, once in the core, and the contrast floors they hold. */
class DesignTest {
    @Test
    fun D93_thePanelsHaveTheValuesOfTheDesignPage() {
        // `docs/DESIGN.md`, *Colours of the panels*: panel, raised, ink, muted, line, accent, accentInk, error.
        assertEquals(
            listOf(0xFF14181B, 0xFF232A2F, 0xFFF4F1E8, 0xFFDAD6CC, 0xFF374047, 0xFFFF7A1A, 0xFF14181B, 0xFFFF5A4A),
            roles(Design.day),
        )
        assertEquals(
            listOf(0xFF0A0C0D, 0xFF15191C, 0xFFC9C4B6, 0xFF959184, 0xFF272D32, 0xFFC8600E, 0xFF0A0C0D, 0xFFE5503F),
            roles(Design.night),
        )
        assertEquals(
            listOf(0xFF000000, 0xFF140000, 0xFFFF0000, 0xFFF00000, 0xFF500000, 0xFFFF0000, 0xFF000000, 0xFFFF0000),
            roles(Design.redNight),
        )
        assertEquals(Design.redNight, Design.panels(MapTheme.RED_NIGHT))
    }

    @Test
    fun thePanelRuleHasTheValuesOfTheDesignPage() {
        // `docs/DESIGN.md`, *Panels*: title, section header, row, scroll bar.
        assertEquals(20, TextSize.TITLE)
        assertTrue(TextSize.SMALL < TextSize.LINE && TextSize.LINE < TextSize.TITLE)
        assertEquals(
            listOf(1, 14, 8, 8, 2, 4, 24),
            with(Size) {
                listOf(
                    RULE,
                    SECTION_ABOVE,
                    SECTION_UNDER_RULE,
                    SECTION_INSET,
                    SECTION_BELOW,
                    SCROLL_BAR,
                    SCROLL_BAR_MIN,
                )
            },
        )
        assertTrue(Size.SECTION_INSET < Size.PANEL_PADDING)
        // The group titles of *All actions* (D-101): a rule thicker than a section header's.
        assertEquals(listOf(10, 8, 2), with(Size) { listOf(GROUP_TITLE_ABOVE, GROUP_TITLE_BELOW, GROUP_RULE) })
        assertTrue(Size.GROUP_RULE > Size.RULE)
    }

    @Test
    fun D93_textSizesAndShapesAreThoseOfTheDesignPage() {
        assertEquals(listOf(20, 22, 15, 16, 13), with(TextSize) { listOf(BIG, FIGURE, READOUT, LINE, SMALL) })
        assertEquals(
            listOf(6, 16, 4, 12, 56, 68, 26, 34, 80, 64),
            with(Size) {
                listOf(
                    CORNER,
                    WHEEL_CORNER,
                    READOUT_EDGE_CORNER,
                    READOUT_CORNER,
                    MAP_BUTTON,
                    ACTIONS_BUTTON,
                    ICON,
                    ACTIONS_ICON,
                    WHEEL_ITEM_WIDTH,
                    WHEEL_ITEM_HEIGHT,
                )
            },
        )
        assertEquals(
            listOf(54, 52, 48, 54, 64, 56, 60, 8, 14, 360),
            with(Size) {
                listOf(
                    LINE,
                    HEADER,
                    BUTTON,
                    DRAW_KEY,
                    DRAW_MAIN_KEY,
                    DIGIT_KEY,
                    EYE_WIDTH,
                    GAP,
                    PANEL_PADDING,
                    SIDE_PANEL,
                )
            },
        )
        // Whatever is touched is at least 48 (rule 4).
        for (touched in with(Size) {
            listOf(MAP_BUTTON, ACTIONS_BUTTON, LINE, HEADER, DRAW_KEY, DRAW_MAIN_KEY, DIGIT_KEY, EYE_WIDTH)
        }) {
            assertTrue(touched >= Size.BUTTON)
        }
        // The rim around Actions, in the panel's colour: 2 to 3 dp (audit 3).
        assertTrue(Size.ACTIONS_RIM in 2..3)
    }

    @Test
    fun D93_whatIsDrawnOnTheMapHasTheValuesOfTheDesignPage() {
        with(MapColours) {
            assertEquals(
                listOf("#C2006B", "#1E6FD9", "#1E6FD9", "#141414", "#FF7A1A", "#FF7A1A"),
                listOf(GRID, POSITION, TRACK, MEASURE, TARGET, FRAME),
            )
            assertEquals(
                listOf("#E53935", "#FB8C00", "#FDD835", "#43A047", "#1E88E5", "#8E24AA", "#212121", "#FAFAFA"),
                DRAWING.values.toList(),
            )
            assertEquals(listOf(0xFF80E0FF, 0xFFFF8080, 0xFFAAFFAA, 0xFFFFFF80), NATO_FILLS.values.toList())
            assertEquals(0xFFE5484D, PLAIN_POINT)
            assertEquals(0xFF222222, LETTERS)
        }
        assertEquals(
            listOf(0xBB000000, 0xFF7CFC9A, 0xFFFFD166),
            listOf(Design.VEIL, Design.SIGHT_CLEAR, Design.SIGHT_BLOCKED),
        )
    }

    /**
     * `docs/DESIGN.md`: text on its ground at 4.5 to 1 or more, in every theme, secondary text included (U2 settled the
     * exceptions U1 listed: audit 2 and 9, red text on `raised` in red night, `accentInk` on the night accent). The
     * grounds are those of *States*: a panel, a button, the line the keys are on (inverted: `panel` on `ink`), a button
     * that destroys while the keys are on it (`panel` on `error`), the main button (`accentInk` on `accent`).
     */
    @Test
    fun D93_textHoldsItsContrastFloorsInEveryTheme() {
        for (theme in MapTheme.entries) {
            val p = Design.panels(theme)
            for ((t, text) in mapOf("ink" to p.ink, "muted" to p.muted, "error" to p.error)) {
                for ((g, ground) in mapOf("panel" to p.panel, "raised" to p.raised)) {
                    assertTrue(contrast(text, ground) >= FLOOR, "$theme $t on $g: ${contrast(text, ground)}")
                }
            }
            assertTrue(contrast(p.panel, p.ink) >= FLOOR, "$theme: the line the keys are on")
            assertTrue(contrast(p.panel, p.error) >= FLOOR, "$theme: Delete with the keys on it")
            assertTrue(contrast(p.accentInk, p.accent) >= FLOOR, "$theme: the main button")
            // The outline of the chosen tab is a shape that carries a meaning: 3 to 1 against the button.
            assertTrue(contrast(p.accent, p.raised) >= 3.0, "$theme: the outline of the chosen tab")
        }
    }

    @Test
    fun D93_redNightGivesOffRedLightOnly() {
        // Audit 9: no green and no blue at all in the panels, as on the map (`MapNight.red`).
        with(Design.redNight) {
            for (c in listOf(panel, raised, ink, muted, line, accent, accentInk, error, mapFilter)) {
                assertEquals(0L, c and 0xFFFF, "${c.toString(16)} has green or blue")
            }
        }
    }

    @Test
    fun contrastMatchesKnownValues() {
        assertEquals(21.0, contrast(0xFFFFFFFF, 0xFF000000), 0.01)
        // #767676 on white is the classic 4.54 to 1.
        assertEquals(4.54, contrast(0xFF767676, 0xFFFFFFFF), 0.01)
        // Text on its panel by day, at night, and in red night, where pure red on black is the most a red can give.
        assertEquals(15.8, contrast(Design.day.ink, Design.day.panel), 0.05)
        assertEquals(11.3, contrast(Design.night.ink, Design.night.panel), 0.05)
        assertEquals(5.25, contrast(Design.redNight.ink, Design.redNight.panel), 0.01)
    }

    private fun roles(p: PanelColours) =
        with(p) {
            listOf(panel, raised, ink, muted, line, accent, accentInk, error)
        }

    private fun channel(
        argb: Long,
        shift: Int,
    ) = (argb shr shift and 0xFF) / 255.0

    /** WCAG 2 contrast ratio between two opaque colours, from 1 to 21. */
    private fun contrast(
        a: Long,
        b: Long,
    ): Double {
        fun linear(c: Double) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

        fun luminance(c: Long) =
            0.2126 * linear(channel(c, 16)) + 0.7152 * linear(channel(c, 8)) + 0.0722 * linear(channel(c, 0))
        val (dark, light) = listOf(luminance(a), luminance(b)).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    private companion object {
        const val FLOOR = 4.5
    }
}
