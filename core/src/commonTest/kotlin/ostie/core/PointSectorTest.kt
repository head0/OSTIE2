package ostie.core

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F4 (D-98): a sector from a stand, kept on the point in a field any version passes on. */
class PointSectorTest {
    private val stand = LatLon(49.6116, 6.1319)

    @Test
    fun F4_theFieldIsFromToAndRangeEdgesToOneDecimal() {
        assertEquals("300 20 250", PointSector.write(Sector(300.0, 20.0, 250)))
        assertEquals("299.8 20.3 250", PointSector.write(Sector(299.83, 20.26, 250)))
        assertEquals(Sector(300.0, 20.0, 250), PointSector.read("300 20 250"))
        assertEquals("", PointSector.write(null))
    }

    @Test
    fun F4_aDamagedFieldGivesNoSector() {
        assertNull(PointSector.read(null))
        assertNull(PointSector.read(""))
        assertNull(PointSector.read("300 20"))
        assertNull(PointSector.read("300 abc 250"))
        assertNull(PointSector.read("300 20 0"))
        assertNull(PointSector.read("300 20 20001"))
        // No width: nothing to draw.
        assertNull(PointSector.read("20 20 250"))
        // 360 is north, like 0.
        assertEquals(Sector(0.0, 90.0, 100), PointSector.read("360 90 100"))
    }

    @Test
    fun F4_theArcRunsClockwiseFromTheFirstEdge() {
        assertEquals(80.0, Sector(300.0, 20.0, 250).width, 1e-9)
        assertEquals(280.0, Sector(20.0, 300.0, 250).width, 1e-9)
    }

    @Test
    fun F4_twoPlacesAtTheCrosshairGiveTheSector() {
        val first = UtmProjection.destination(stand, 300.0, 100.0)
        val second = UtmProjection.destination(stand, 20.0, 250.0)
        val s = PointSector.of(stand, first, second)!!
        assertEquals(300.0, s.from, 0.11)
        assertEquals(20.0, s.to, 0.11)
        assertEquals(250, s.range)
        // The second place on the stand itself gives no range.
        assertNull(PointSector.of(stand, first, stand))
    }

    @Test
    fun F4_theOutlineGoesFromTheStandAlongTheArcAndBack() {
        val s = Sector(300.0, 20.0, 250)
        val outline = PointSector.outline(stand, s)
        assertEquals(stand, outline.first())
        assertEquals(stand, outline.last())
        val arc = outline.drop(1).dropLast(1)
        assertTrue(arc.all { abs(UtmProjection.distanceMeters(stand, it) - 250) < 0.5 })
        assertEquals(300.0, UtmProjection.bearingDegrees(stand, arc.first()), 0.01)
        assertEquals(20.0, UtmProjection.bearingDegrees(stand, arc.last()), 0.01)
    }
}
