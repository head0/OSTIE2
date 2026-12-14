package ostie.app

import android.view.KeyEvent
import ostie.core.AuthorId
import ostie.core.Colours
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.ObjectId
import ostie.core.Sector
import ostie.core.Session
import ostie.core.app.colourHex
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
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
    private val sectors = mutableListOf<Pair<ObjectId, Sector?>>()
    private val moves = mutableListOf<Pair<ObjectId, LatLon>>()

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

                override fun bearing(
                    from: LatLon,
                    to: LatLon,
                ) = UtmProjection.bearingDegrees(from, to)

                override fun setSector(
                    point: ObjectId,
                    sector: Sector?,
                ) {
                    sectors += point to sector
                }

                override fun movePoint(
                    point: ObjectId,
                    to: LatLon,
                ) {
                    moves += point to to
                }
            },
        )

    private fun keys(vararg codes: Int) = codes.forEach { draw.handleKey(it) }

    @Test
    fun F4_aSectorIsSetAtTheCrosshairFirstEdgeThenSecondAtTheRange() {
        val stand = LatLon(49.10, 6.20)
        val oak = ObjectId("oak")
        here = UtmProjection.destination(stand, 300.0, 120.0)
        draw.startSector(oak, stand)
        assertTrue(draw.state!!.sector)
        // OK sets the first edge; the second, on the stand itself, gives no range and is not taken.
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        here = stand
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(1, draw.state?.points?.size)
        // At 20 degrees and 250 m it is: the sector is kept on the point and the setting ends.
        here = UtmProjection.destination(stand, 20.0, 250.0)
        draw.aim()
        assertEquals(250.0, draw.state!!.aim!!.first, 0.5)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertNull(draw.state)
        val (point, sector) = sectors.single()
        assertEquals(oak, point)
        assertEquals(300.0, sector!!.from, 0.11)
        assertEquals(20.0, sector.to, 0.11)
        assertEquals(250, sector.range)
        assertTrue(shapes().isEmpty())
    }

    /** Hugo, 14/12/2026: the right edge first gave the 270° arc. The small side is kept; *Other side* gives the wide one. */
    @Test
    fun F4_theRightEdgeFirstGivesTheSmallSectorAndOtherSideTheWideOne() {
        val stand = LatLon(49.10, 6.20)
        val oak = ObjectId("oak")
        here = UtmProjection.destination(stand, 20.0, 120.0)
        draw.startSector(oak, stand)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        here = UtmProjection.destination(stand, 350.0, 250.0)
        // The preview while aiming is the side that will be kept.
        assertEquals(30.0, draw.sectorNow()!!.width, 0.2)
        draw.press(DrawButton.FLIP)
        assertEquals(330.0, draw.sectorNow()!!.width, 0.2)
        draw.press(DrawButton.FLIP)
        draw.press(DrawButton.ADD)
        assertEquals(30.0, sectors.single().second!!.width, 0.2)
        sectors.clear()
        draw.startSector(oak, stand)
        here = UtmProjection.destination(stand, 20.0, 120.0)
        draw.press(DrawButton.ADD)
        draw.press(DrawButton.FLIP)
        here = UtmProjection.destination(stand, 350.0, 250.0)
        draw.press(DrawButton.ADD)
        assertEquals(330.0, sectors.single().second!!.width, 0.2)
        // Volume walks onto *Other side* only while a sector is set.
        draw.start(Kinds.LINE)
        keys(KeyEvent.KEYCODE_VOLUME_DOWN)
        assertEquals(DrawButton.UNDO, draw.state?.selected)
    }

    @Test
    fun F4_noSectorRemovesItAndBackLeavesItAsItWas() {
        val oak = ObjectId("oak")
        draw.startSector(oak, here)
        // Volume − walks Other side, Undo, then No sector.
        keys(
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
        )
        assertEquals(listOf<Pair<ObjectId, Sector?>>(oak to null), sectors)
        assertNull(draw.state)
        draw.startSector(oak, here)
        keys(KeyEvent.KEYCODE_BACK)
        assertNull(draw.state)
        assertEquals(1, sectors.size)
    }

    // Hugo, 13/12/2026: "on peut pas déplacer un point". Moved to the crosshair; Back leaves it where it was.
    @Test
    fun aPointIsMovedToTheCrosshairAndBackLeavesItWhereItWas() {
        val oak = ObjectId("oak")
        draw.startMove(oak)
        keys(KeyEvent.KEYCODE_BACK)
        assertNull(draw.state)
        assertEquals(emptyList(), moves)
        draw.startMove(oak)
        keys(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(oak to here), moves)
        assertNull(draw.state)
    }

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
