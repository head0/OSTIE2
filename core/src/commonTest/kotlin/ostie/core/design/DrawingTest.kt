package ostie.core.design

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** U5 on iPhone: the drawings are read from their SVG text, the same files Android builds from. */
class DrawingTest {
    @Test
    fun aMoveALineAndTheShortForms() {
        assertEquals(
            listOf(Step("M", 1.0, 2.0), Step("L", 4.0, 2.0), Step("L", 4.0, 7.0), Step("L", 5.0, 8.0), Step("Z")),
            Drawing.steps("M1 2h3v5l1,1z"),
        )
        // Pairs after a move are lines; a relative move after `z` starts from the path's start.
        assertEquals(
            listOf(Step("M", 1.0, 1.0), Step("L", 3.0, 3.0), Step("Z"), Step("M", 2.0, 1.0)),
            Drawing.steps("M1 1 3 3Zm1 0"),
        )
    }

    @Test
    fun aSmoothCubicMirrorsTheControlBeforeIt() {
        val second = Drawing.steps("M0 0C1 0 2 1 2 2S4 4 6 4")[2]
        assertEquals(Step("C", 6.0, 4.0, 2.0, 3.0, 4.0, 4.0), second)
    }

    @Test
    fun aCircleDrawnAsTwoArcsStaysOnItsCircle() {
        val steps = Drawing.steps("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0")
        assertEquals(5, steps.size)
        for (step in steps) assertTrue(abs(hypot(step.x - 12, step.y - 12) - 9) < 1e-6, "$step")
    }

    @Test
    fun aDrawingTakesItsFillStrokeAndWidthFromThePathThenTheRoot() {
        val svg =
            """<svg viewBox="0 0 24 24" fill="none" stroke="#000" stroke-width="2"><!-- <circle/> -->
               <path d="M1 1h2" fill="#000" stroke="none"/><path d="M1 1h2" stroke-width="3"/></svg>"""
        val (filled, wide) = Drawing.parse(svg)
        assertTrue(filled.fill && !filled.stroke)
        assertTrue(!wide.fill && wide.stroke && wide.width == 3.0)
        assertFailsWith<IllegalArgumentException> {
            Drawing.parse("""<svg fill="none" stroke="#000" stroke-width="2"><circle r="2"/></svg>""")
        }
    }
}
