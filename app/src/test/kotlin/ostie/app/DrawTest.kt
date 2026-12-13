package ostie.app

import android.view.KeyEvent
import ostie.core.AuthorId
import ostie.core.Colours
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.Session
import ostie.core.app.colourHex
import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Block L1 (F-20): a line or an area drawn at the crosshair, point by point, with the keys only. */
class DrawTest {
    private val hugo = AuthorId("hugo")
    private val session = Session.create("Test", hugo, HybridClock(hugo) { 1L })
    private var here = LatLon(49.10, 6.20)
    private val pans = mutableListOf<Pair<Int, Int>>()
    private var redraws = 0

    private val draw =
        DrawController(
            { session },
            object : DrawController.Host {
                override fun crosshair() = here

                override fun pan(
                    dx: Int,
                    dy: Int,
                ) {
                    pans += dx to dy
                    here = LatLon(here.lat - dy * 0.001, here.lon + dx * 0.001)
                }

                override fun changed() {
                    redraws++
                }

                override fun newName(kind: String) = if (kind == Kinds.AREA) "Area 1" else "Line 1"
            },
        )

    private fun keys(vararg codes: Int) = codes.forEach { draw.handleKey(it) }

    private fun shapes() =
        session
            .state()
            .objects.values
            .filter { it.kind == Kinds.LINE || it.kind == Kinds.AREA }

    @Test
    fun L1_aLineWithTheArrowsOkAndTheVolumeKeysOnly() {
        draw.start(Kinds.LINE)
        assertEquals(DrawButton.ADD, draw.state?.selected)
        // OK adds the crosshair; the arrows move the map under it, not the selection.
        keys(
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_ENTER,
        )
        assertEquals(listOf(1 to 0, 0 to -1), pans)
        assertEquals(2, draw.state?.points?.size)
        // X takes the last point back; OK puts one again.
        keys(KeyEvent.KEYCODE_BUTTON_X)
        assertEquals(1, draw.state?.points?.size)
        keys(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER)
        // Volume − goes to Colour: one press, the next colour, and the selection comes back to Add.
        keys(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(Colours.ORANGE, draw.state?.colour)
        assertEquals(DrawButton.ADD, draw.state?.selected)
        // Done saves it, under its default name.
        keys(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN)
        assertEquals(DrawButton.DONE, draw.state?.selected)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertNull(draw.state)
        val line = shapes().single()
        assertEquals("Line 1", line.name)
        assertEquals(Colours.ORANGE, line.colour)
        assertEquals(2, LinePath.decode(line.fields).size)
        assertTrue(redraws > 0)
    }

    @Test
    fun L1_anAreaIsNotDoneBeforeItsThirdPoint() {
        draw.start(Kinds.AREA)
        keys(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER)
        draw.press(DrawButton.DONE)
        assertEquals(2, draw.state?.points?.size)
        assertEquals(emptyList(), shapes())
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(draw.state!!.surface > 0)
        // Back finishes: three points are enough, the area is kept.
        keys(KeyEvent.KEYCODE_BACK)
        assertNull(draw.state)
        assertEquals(Kinds.AREA, shapes().single().kind)
    }

    @Test
    fun L1_backWithTooFewPointsKeepsNothing() {
        draw.start(Kinds.LINE)
        keys(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BACK)
        assertNull(draw.state)
        assertEquals(emptyList(), shapes())
    }

    @Test
    fun L1_theButtonsAndColoursAreWordedInBothLanguages() {
        for (dir in listOf("values", "values-fr")) {
            for (b in DrawButton.entries) assertTrue(textOf(b.label, dir)!!.isNotBlank(), "$b in $dir")
            for (c in Colours.all) assertTrue(textOf(colourLabel(c), dir)!!.isNotBlank(), "$c in $dir")
        }
        assertEquals(
            Colours.all.size,
            Colours.all
                .map(::colourHex)
                .toSet()
                .size,
        )
    }
}
