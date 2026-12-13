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
        // `docs/DESIGN.md`, *Colours of the panels*, as it stood on 13/12/2026: U1 moves them, it changes none.
        assertEquals(
            listOf(
                0xFF14181B,
                0xFF232A2F,
                0xFFF4F1E8,
                0xFFDAD6CC,
                0xFF374047,
                0xFFFF7A1A,
                0xFF14181B,
                0x40FFFFFF,
                0xFFFFB4AB,
            ),
            roles(Design.day),
        )
        assertEquals(
            listOf(
                0xFF0A0C0D,
                0xFF15191C,
                0xFFC9C4B6,
                0xFF959184,
                0xFF272D32,
                0xFFB9590C,
                0xFF0A0C0D,
                0x33C9C4B6,
                0xFFD9958D,
            ),
            roles(Design.night),
        )
        assertEquals(
            listOf(
                0xFF000000,
                0xFF1C0403,
                0xFFE3251B,
                0xFFA11C14,
                0xFF4D0D09,
                0xFFE3251B,
                0xFF000000,
                0xFF4D0D09,
                0xFFE3251B,
            ),
            roles(Design.redNight),
        )
        assertEquals(Design.redNight, Design.panels(MapTheme.RED_NIGHT))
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
    }

    @Test
    fun D93_whatIsDrawnOnTheMapHasTheValuesOfTheDesignPage() {
        with(MapColours) {
            assertEquals(
                listOf("#C2006B", "#1E6FD9", "#1E6FD9", "#A3154F", "#F5A623", "#FF7A1A"),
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
     * `docs/DESIGN.md`: text on its ground at 4.5 to 1 or more, in every theme; secondary text too by day and at night.
     * What is under its floor today is listed with the audit's finding (`docs/DESIGN-AUDIT-2026-12.md`); block U2
     * changes those values and takes them off the list. A value of the list that comes over its floor fails too, so
     * that the list never keeps a line that no longer holds.
     */
    @Test
    fun D93_textHoldsItsContrastFloorsSaveTheKnownExceptions() {
        val known =
            setOf(
                // Finding 9: red night's secondary red is too dark (2.7 to 1).
                "RED_NIGHT muted on panel",
                // Finding 2: the selected line is a tint, and in the dark themes its text loses contrast.
                "NIGHT muted on selected",
                "RED_NIGHT ink on selected",
                "RED_NIGHT muted on selected",
                "RED_NIGHT error on selected",
                // Not in the audit, found by this test: in red night the raised ground (buttons, tabs, fields) is
                // dark red, and every red text on it falls under 4.5 (finding 9 is the closest: its reds change the ground).
                "RED_NIGHT ink on raised",
                "RED_NIGHT muted on raised",
                "RED_NIGHT error on raised",
                // Not in the audit, found by this test: the night accent is dark; the Actions button holds a large
                // icon and the chosen action of the wheel bold text, which `ThemeTest` holds at 3 to 1 (finding 2).
                "NIGHT accentInk on accent",
            )
        val under = mutableSetOf<String>()
        for (theme in MapTheme.entries) {
            val p = Design.panels(theme)
            val grounds =
                mapOf(
                    "panel" to p.panel,
                    "raised" to over(p.raised, p.panel),
                    "selected" to over(p.selected, p.panel),
                )
            val texts = mapOf("ink" to p.ink, "muted" to p.muted, "error" to p.error)
            for ((g, ground) in grounds) {
                for ((t, text) in texts) {
                    if (contrast(text, ground) < FLOOR) under += "$theme $t on $g"
                }
            }
            if (contrast(p.accentInk, p.accent) < FLOOR) under += "$theme accentInk on accent"
        }
        assertEquals(known, under)
    }

    @Test
    fun contrastMatchesKnownValues() {
        assertEquals(21.0, contrast(0xFFFFFFFF, 0xFF000000), 0.01)
        // #767676 on white is the classic 4.54 to 1.
        assertEquals(4.54, contrast(0xFF767676, 0xFFFFFFFF), 0.01)
        // The audit's figures (`tools/design/colours.py`): text on its panel by day, at night, in red night.
        assertEquals(15.8, contrast(Design.day.ink, Design.day.panel), 0.05)
        assertEquals(11.3, contrast(Design.night.ink, Design.night.panel), 0.05)
        assertEquals(4.6, contrast(Design.redNight.ink, Design.redNight.panel), 0.06)
    }

    private fun roles(p: PanelColours) =
        with(p) {
            listOf(panel, raised, ink, muted, line, accent, accentInk, selected, error)
        }

    private fun channel(
        argb: Long,
        shift: Int,
    ) = (argb shr shift and 0xFF) / 255.0

    /** `top`, maybe see-through, laid over an opaque `bottom`, as an opaque ARGB colour. */
    private fun over(
        top: Long,
        bottom: Long,
    ): Long {
        val a = channel(top, 24)
        return (0..2).fold(0xFF000000) { acc, i ->
            val s = 16 - 8 * i
            val c = channel(top, s) * a + channel(bottom, s) * (1 - a)
            acc or ((c * 255 + 0.5).toLong() shl s)
        }
    }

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
