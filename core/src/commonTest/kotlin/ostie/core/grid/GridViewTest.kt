package ostie.core.grid

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GridViewTest {
    private val southWest = LatLon(49.59, 6.10)
    private val northEast = LatLon(49.63, 6.16)

    private fun steps(lines: List<GridLine>) = lines.map { it.value % 10_000 == 0 }.toSet()

    @Test
    fun F15_wideViewHasTenKilometreLines() {
        val grid = gridFor(LatLon(49.3, 5.7), LatLon(49.9, 6.5), 40_000.0)
        assertTrue(grid.lines.isNotEmpty())
        assertEquals(setOf(true), steps(grid.lines))
        assertTrue(grid.subLines.isEmpty())
    }

    @Test
    fun F15_mediumViewHasKilometreSquares() {
        val grid = gridFor(southWest, northEast, 5_000.0)
        assertTrue(grid.lines.all { it.value % 1_000 == 0 })
        assertTrue(grid.lines.any { it.value % 10_000 != 0 })
        assertTrue(grid.subLines.isEmpty())
    }

    @Test
    fun F15_closeViewAlsoCutsEachSquareInNine() {
        val grid = gridFor(southWest, northEast, 2_000.0)
        assertTrue(grid.lines.all { it.value % 1_000 == 0 })
        assertTrue(grid.subLines.isNotEmpty())
        assertTrue(grid.subLines.all { it.value % 1_000 == 334 || it.value % 1_000 == 667 })
    }

    @Test
    fun F15_aVeryWideViewFallsBackThenGivesUp() {
        val country = gridFor(LatLon(46.0, 2.0), LatLon(52.0, 11.0), 600_000.0)
        assertTrue(country.lines.all { it.value % 100_000 == 0 })
        assertTrue(country.lines.isNotEmpty())
        assertTrue(gridFor(LatLon(30.0, -20.0), LatLon(70.0, 40.0), 4_000_000.0).lines.isEmpty())
    }

    @Test
    fun F15_noLineCrossesTheZoneLimit() {
        val metre = 1 / (111_320.0 * cos(49.6 * PI / 180))
        for (width in listOf(40_000.0, 5_000.0, 2_000.0)) {
            val grid = gridFor(LatLon(49.58, 5.97), LatLon(49.62, 6.03), width).let { it.lines + it.subLines }
            assertEquals(setOf(31, 32), grid.map { it.zone }.toSet(), "at $width m")
            for (line in grid) {
                val onItsSide = line.points.all { if (line.zone == 31) it.lon <= 6 + metre else it.lon >= 6 - metre }
                assertTrue(onItsSide, "$line")
            }
        }
    }

    @Test
    fun F15_squareNumbersAreThoseOfTheShortReference() {
        val here = LatLon(49.6116, 6.1319)
        val ref = ShortRef.of(Mgrs.from(here))
        val utm = UtmProjection.toUtm(here, 32)
        val lines = gridFor(southWest, northEast, 5_000.0).lines

        // The label of the line at the west (south) side of the square the point is in.
        fun labelBelow(
            kind: GridLine.Kind,
            coordinate: Double,
        ) = lines
            .filter { it.kind == kind && it.value <= coordinate }
            .maxBy { it.value }
            .label
            .toInt()

        assertEquals(ref.kmEasting, labelBelow(GridLine.Kind.EASTING, utm.easting))
        assertEquals(ref.kmNorthing, labelBelow(GridLine.Kind.NORTHING, utm.northing))
    }

    @Test
    fun F15_everyLineIsNumberedNearTheEdgeOfTheScreenAndTheJunctionIsThere() {
        val sw = LatLon(49.58, 5.95)
        val ne = LatLon(49.64, 6.05)
        val (paddedSw, paddedNe) = padded(sw, ne)
        val grid = gridFor(paddedSw, paddedNe, 7_000.0)
        assertEquals(listOf(6.0), grid.junctions.map { it.lon })

        val labels = labelsFor(grid.lines, sw, ne)
        val tiny = 1e-6
        assertTrue(labels.all { it.path.first() == it.at && it.path.size == 2 })
        assertTrue(labels.all { it.at.lat in sw.lat..ne.lat && it.at.lon in sw.lon..ne.lon })
        val topBand = ne.lat - CORNER * (ne.lat - sw.lat)

        // Vertical lines: numbered at the top of the screen, in both zones.
        val vertical = labels.filter { it.kind == GridLine.Kind.EASTING }
        assertEquals(setOf(31, 32), vertical.map { it.zone }.toSet())
        assertTrue(vertical.all { abs(it.at.lat - ne.lat) < tiny })

        // Horizontal lines: at the left edge, or, for the pieces that stop at the junction, at its end.
        val horizontal = labels.filter { it.kind == GridLine.Kind.NORTHING }
        assertTrue(horizontal.any { it.zone == 31 && abs(it.at.lon - sw.lon) < tiny })
        val atJunction = horizontal.filter { abs(it.at.lon - sw.lon) >= tiny }
        assertTrue(atJunction.isNotEmpty())
        assertTrue(atJunction.all { it.zone == 32 && abs(it.at.lon - 6.0) < 1e-4 })
        // A horizontal number is never in the row of the vertical numbers.
        assertTrue(horizontal.all { it.at.lat <= topBand })
    }

    // D-58: the panels at the top left hide a corner of the view. `occupied` is its south-east corner:
    // the latitude of the panels' bottom edge and the longitude of their right edge.
    private val viewSw = LatLon(49.58, 5.95)
    private val viewNe = LatLon(49.64, 6.05)
    private val occupied = LatLon(49.62, 5.99)

    private fun lines7km(): List<GridLine> {
        val (paddedSw, paddedNe) = padded(viewSw, viewNe)
        return gridFor(paddedSw, paddedNe, 7_000.0).lines
    }

    private fun under(
        p: LatLon,
        zone: LatLon,
    ) = p.lat > zone.lat + 1e-9 && p.lon < zone.lon - 1e-9

    private fun GridLabel.key() = Triple(kind, zone, text)

    @Test
    fun D58_aHorizontalNumberUnderThePanelsIsWrittenJustToTheirRight() {
        val lines = lines7km()
        val before = labelsFor(lines, viewSw, viewNe).filter { it.kind == GridLine.Kind.NORTHING }
        val after = labelsFor(lines, viewSw, viewNe, occupied).associateBy { it.key() }
        val moved = before.filter { it.at.lat > occupied.lat && it.at.lon < occupied.lon }
        assertTrue(moved.isNotEmpty())
        for (b in moved) {
            val a = after.getValue(b.key())
            assertEquals(occupied.lon, a.at.lon, 1e-9)
            // The line is a little slanted (grid convergence), so its height changes a bit along the way.
            assertEquals(b.at.lat, a.at.lat, 0.05 * (viewNe.lat - viewSw.lat))
            assertTrue(a.path.last().lon > a.at.lon)
        }
    }

    @Test
    fun D58_aVerticalNumberUnderThePanelsIsWrittenJustBelowThem() {
        val lines = lines7km()
        val before = labelsFor(lines, viewSw, viewNe).filter { it.kind == GridLine.Kind.EASTING }
        val after = labelsFor(lines, viewSw, viewNe, occupied).associateBy { it.key() }
        val moved = before.filter { it.at.lon < occupied.lon }
        assertTrue(moved.isNotEmpty())
        for (b in moved) {
            val a = after.getValue(b.key())
            assertEquals(occupied.lat, a.at.lat, 1e-9)
            assertTrue(a.path.last().lat < a.at.lat)
        }
    }

    @Test
    fun D58_aLineThatMissesThePanelsKeepsItsPlace() {
        val lines = lines7km()
        val before = labelsFor(lines, viewSw, viewNe)
        val after = labelsFor(lines, viewSw, viewNe, occupied).associateBy { it.key() }
        val kept = before.filter { !under(it.at, occupied) }
        assertTrue(kept.isNotEmpty())
        for (b in kept) assertEquals(b, after.getValue(b.key()))
    }

    @Test
    fun D58_withoutPanelsTheNumbersAreThoseOfBefore() {
        val lines = lines7km()
        assertEquals(labelsFor(lines, viewSw, viewNe), labelsFor(lines, viewSw, viewNe, null))
    }

    @Test
    fun D58_noNumberIsUnderThePanelsOnARealGridAtTheZoneJunction() {
        val lines = lines7km()
        assertEquals(setOf(31, 32), lines.map { it.zone }.toSet())
        for (zone in listOf(occupied, LatLon(49.60, 6.0), LatLon(49.635, 6.04))) {
            val labels = labelsFor(lines, viewSw, viewNe, zone)
            assertTrue(labels.isNotEmpty())
            for (l in labels) {
                assertFalse(under(l.at, zone), "$l under $zone")
                assertFalse(under(l.path.last(), zone), "$l under $zone")
            }
        }
    }

    @Test
    fun D58_aLineTooShortOnceOutOfThePanelsGivesNoNumberOffTheScreen() {
        val lines = lines7km()
        // The panels reach past the right edge of the view: no horizontal line has a visible part left.
        val wide = LatLon(49.60, viewNe.lon + 0.01)
        val labels = labelsFor(lines, viewSw, viewNe, wide)
        assertTrue(labels.none { it.kind == GridLine.Kind.NORTHING && it.at.lat > wide.lat })
        assertTrue(labels.isNotEmpty())
        assertTrue(
            labels.all { l ->
                l.path.all { it.lat in viewSw.lat..viewNe.lat && it.lon in viewSw.lon..viewNe.lon }
            },
        )
        // Panels that reach the bottom: no vertical line is left under them.
        val tall = LatLon(viewSw.lat - 0.01, 5.99)
        assertTrue(
            labelsFor(lines, viewSw, viewNe, tall).none {
                it.kind == GridLine.Kind.EASTING &&
                    it.at.lon < tall.lon
            },
        )
    }

    // D-58 on iPhone: the buttons at the top right hide the other corner. `buttons` is its south-west corner.
    private val buttons = LatLon(49.62, 6.02)

    private fun underButtons(p: LatLon) = p.lat > buttons.lat + 1e-9 && p.lon > buttons.lon + 1e-9

    @Test
    fun D58_aVerticalNumberUnderTheTopRightButtonsIsWrittenJustBelowThem() {
        val lines = lines7km()
        val before = labelsFor(lines, viewSw, viewNe).filter { it.kind == GridLine.Kind.EASTING }
        val after = labelsFor(lines, viewSw, viewNe, buttons = buttons).associateBy { it.key() }
        val moved = before.filter { it.at.lon > buttons.lon }
        // A line that leaves the view under the buttons (grid convergence) has no number left.
        val kept = moved.mapNotNull { after[it.key()] }
        assertTrue(kept.isNotEmpty())
        for (a in kept) {
            assertEquals(buttons.lat, a.at.lat, 1e-9)
            assertTrue(a.path.last().lat < a.at.lat)
        }
    }

    @Test
    fun D58_noNumberIsUnderEitherCorner() {
        val lines = lines7km()
        val labels = labelsFor(lines, viewSw, viewNe, occupied, buttons)
        assertTrue(labels.isNotEmpty())
        for (l in labels) {
            for (p in listOf(l.at, l.path.last())) {
                assertFalse(under(p, occupied), "$l under the panels")
                assertFalse(underButtons(p), "$l under the buttons")
            }
        }
        // The numbers that miss the buttons keep their place.
        val before = labelsFor(lines, viewSw, viewNe, occupied).filter { !underButtons(it.at) }
        val after = labels.associateBy { it.key() }
        for (b in before) assertEquals(b, after.getValue(b.key()))
    }
}
