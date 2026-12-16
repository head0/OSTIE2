package ostie.core

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F9 (D-109): the points of a drawn line or area changed at the crosshair; nothing written before *Done*. */
class LineEditTest {
    // Five points 100 m apart, going north.
    private val start = LatLon(49.10, 6.20)
    private val five = (0..4).map { UtmProjection.destination(start, 0.0, it * 100.0) }

    private fun east(
        p: LatLon,
        m: Double,
    ) = UtmProjection.destination(p, 90.0, m)

    private fun session(): Session {
        val me = AuthorId("hugo")
        var t = 1L
        return Session.create("Test", me, HybridClock(me) { t++ })
    }

    private fun line() = LineEdit(Kinds.LINE, five)

    @Test
    fun F9_theHandleNearestTheCrosshairWithinReachIsChosen() {
        val e = line()
        assertEquals(2, e.pointNear(east(five[2], 5.0), 20.0))
        assertNull(e.pointNear(east(five[2], 50.0), 20.0))
        // Halfway between two points: no handle, but the side between them.
        val middle = UtmProjection.destination(five[1], 0.0, 50.0)
        assertNull(e.pointNear(middle, 20.0))
        assertEquals(1, e.sideNear(east(middle, 5.0), 20.0))
        assertNull(e.sideNear(east(middle, 50.0), 20.0))
    }

    @Test
    fun F9_aPointIsTakenThenPutAtTheCrosshair() {
        val to = east(five[2], 30.0)
        val e = line().take(2)
        assertEquals(2, e.held)
        // While held it follows the crosshair, but nothing has changed yet.
        assertEquals(to, e.shown(to)[2])
        assertFalse(e.changed)
        val put = e.put(to)
        assertNull(put.held)
        assertEquals(to, put.points[2])
        assertEquals(5, put.points.size)
        assertTrue(put.changed)
    }

    @Test
    fun F9_aPointIsDeletedButALineKeepsTwoAndAnAreaThree() {
        val e = line().delete(0)!!
        assertEquals(five.drop(1), e.points)
        assertNull(LineEdit(Kinds.LINE, five.take(2)).delete(1))
        assertNull(LineEdit(Kinds.AREA, five.take(3)).delete(1))
        assertEquals(3, LineEdit(Kinds.AREA, five.take(4)).delete(3)!!.points.size)
    }

    @Test
    fun F9_aPointIsAddedOnTheSideUnderTheCrosshair() {
        val at = east(UtmProjection.destination(five[3], 0.0, 50.0), 3.0)
        val e = line().insert(3, at)
        assertEquals(6, e.points.size)
        assertEquals(at, e.points[4])
        assertEquals(five[4], e.points[5])
    }

    @Test
    fun F9_anAreaClosingSideTakesAPointAndALineDoesNotHaveOne() {
        val square = listOf(start, five[1], east(five[1], 100.0), east(start, 100.0))
        val closing = east(start, 50.0)
        val area = LineEdit(Kinds.AREA, square)
        assertEquals(3, area.sideNear(closing, 10.0))
        assertEquals(closing, area.insert(3, closing).points.last())
        assertNull(LineEdit(Kinds.LINE, square).sideNear(closing, 10.0))
    }

    @Test
    fun F9_aLineGoesOnFromItsEnd() {
        val beyond = UtmProjection.destination(five[4], 0.0, 100.0)
        val e = line().append(beyond)
        assertEquals(6, e.points.size)
        assertEquals(beyond, e.points.last())
        assertFalse(LineEdit(Kinds.AREA, five).canAppend)
    }

    @Test
    fun F9_undoGoesBackOneStepAtATimeAndFirstLetsGoOfAHeldPoint() {
        val e = line().delete(1)!!.append(east(five[4], 50.0))
        assertEquals(5, e.points.size)
        val held = e.take(0)
        assertEquals(e.points, held.undo().points)
        assertNull(held.undo().held)
        assertEquals(4, e.undo().points.size)
        assertEquals(five, e.undo().undo().points)
        assertFalse(e.undo().undo().canUndo)
        assertFalse(e.undo().undo().changed)
    }

    @Test
    fun F9_doneKeepsAPointStillHeldWhereTheCrosshairIs() {
        val taken = east(five[2], 5.0)
        val to = east(five[2], 40.0)
        // Taken, the map moved, Done without putting it: kept at the crosshair, as the screen shows it.
        val moved = line().take(2, taken).kept(to)
        assertNull(moved.held)
        assertEquals(to, moved.points[2])
        assertTrue(moved.changed)
        // Taken, the map not moved: nothing to write.
        val still = line().take(2, taken).kept(taken)
        assertEquals(five, still.points)
        assertFalse(still.changed)
        // No crosshair: the point stays where it was.
        val none = line().take(2, taken).kept(null)
        assertNull(none.held)
        assertEquals(five, none.points)
        assertFalse(none.changed)
    }

    @Test
    fun F9_aPointPutBackWithTheMapNotMovedStaysWhereItWas() {
        val taken = east(five[2], 5.0)
        val e = line().take(2, taken).put(taken)
        assertNull(e.held)
        assertEquals(five, e.points)
        assertFalse(e.canUndo)
    }

    @Test
    fun F9_doneRewritesThePathAndOldChunksAreEmptiedSoNoOldPointComesBack() {
        val s = session()
        // A line written in three chunks, as a longer path or a received one may be.
        val id =
            s.createObject(
                Kinds.LINE,
                mapOf(
                    Fields.NAME to "Line 1",
                    Fields.COLOUR to Colours.BLUE,
                    Fields.NOTE to "by the river",
                    LinePath.field(0) to LinePath.encode(five.take(2)),
                    LinePath.field(1) to LinePath.encode(five.subList(2, 4)),
                    LinePath.field(4) to LinePath.encode(five.drop(4)),
                ),
            )
        val o = s.state().objects.getValue(id)
        val edit = LineEdit.of(o)!!.delete(4)!!.delete(3)!!
        edit.save(s, id)
        val after = s.state().objects.getValue(id)
        assertEquals(LinePath.decode(o.fields).take(3), LinePath.decode(after.fields))
        assertEquals(
            setOf(LinePath.field(0)),
            after.fields.keys
                .filter { it.startsWith(LinePath.PREFIX) }
                .toSet(),
        )
        // Name, colour, note and id stay.
        assertEquals("Line 1", after.name)
        assertEquals(Colours.BLUE, after.colour)
        assertEquals("by the river", after.fields[Fields.NOTE])
        // One event for the whole edit.
        assertEquals(2, s.log.events().count { it.objectId == id })
    }

    @Test
    fun F9_aRecordedTrackIsNotEdited() {
        val s = session()
        val id = s.createObject(Kinds.TRACK, mapOf(LinePath.field(0) to LinePath.encode(five)))
        assertNull(LineEdit.of(s.state().objects.getValue(id)))
    }
}
