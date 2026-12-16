package ostie.core

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.io.SessionFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F8 (D-108, D-111): a measure placed on the map stays there, with its circles, tied to a point or not. */
class PlacedMeasuresTest {
    private val hugo = AuthorId("hugo")
    private var t = 1_000L
    private val session = Session.create("Ernz valley", hugo, HybridClock(hugo) { t++ })
    private val a = LatLon(49.6116, 6.1319)
    private val b = LatLon(49.6200, 6.1400)

    private fun measures() =
        session
            .state()
            .objects.values
            .filter { it.kind == Kinds.MEASURE }

    private fun point(at: LatLon = a) =
        session.createObject(Kinds.POI, mapOf(Fields.LAT to at.lat.toString(), Fields.LON to at.lon.toString()))

    @Test
    fun F8_aPlacedMeasureIsSavedAndReadBackFromTheFile() {
        val id = PlacedMeasures.place(session, a, b, listOf(100, 200), "Measure 1")
        val back = SessionFile.read(SessionFile.backup(session), hugo, HybridClock(hugo) { t++ })
        val o = assertNotNull(back.state().objects[id])
        val objects = back.state().objects

        assertEquals(Kinds.MEASURE, o.kind)
        assertEquals("Measure 1", o.name)
        assertEquals(listOf(100, 200), PlacedMeasures.rings(o))
        assertEquals(a.lat, PlacedMeasures.start(o, objects)?.lat ?: 0.0, 1e-6)
        assertEquals(b.lon, PlacedMeasures.end(o)?.lon ?: 0.0, 1e-6)
        assertEquals(UtmProjection.distanceMeters(a, b), PlacedMeasures.length(o, objects), 0.5)
    }

    @Test
    fun F8_aMeasureOfNoLengthIsCirclesRoundTheStart() {
        val id = PlacedMeasures.place(session, a, null, listOf(300), "Measure 1")
        val o = session.state().objects.getValue(id)

        assertNull(PlacedMeasures.end(o))
        assertEquals(0.0, PlacedMeasures.length(o, session.state().objects), 0.0)
        assertEquals(listOf(300), PlacedMeasures.rings(o))
    }

    @Test
    fun F8_severalMeasuresStayTogetherWithTheirOwnCircles() {
        PlacedMeasures.place(session, a, b, listOf(100, 200), "Measure 1")
        PlacedMeasures.place(session, b, null, listOf(500, 1000), "Measure 2")

        assertEquals(setOf(listOf(100, 200), listOf(500, 1000)), measures().map(PlacedMeasures::rings).toSet())
        assertEquals(3, PlacedMeasures.nextNumber(session.state().objects.values))
    }

    @Test
    fun F8_aDeletedMeasureNeverGivesItsNumberTwice() {
        val one = PlacedMeasures.place(session, a, b, listOf(100), "Measure 1")
        PlacedMeasures.place(session, a, b, listOf(100), "Measure 2")
        session.delete(one)

        assertEquals(3, PlacedMeasures.nextNumber(session.state().objects.values))
    }

    @Test
    fun F8_aTiedMeasureFollowsItsPointAndTheOtherEndStays() {
        val p = point()
        val id = PlacedMeasures.place(session, b, a, listOf(100), "Measure 1")
        PlacedMeasures.tie(session, id, p)
        val moved = LatLon(49.7, 6.2)
        session.update(p, mapOf(Fields.LAT to moved.lat.toString(), Fields.LON to moved.lon.toString()))

        val objects = session.state().objects
        val o = objects.getValue(id)
        assertEquals(p, PlacedMeasures.tiedTo(o, objects)?.id)
        assertEquals(moved.lat, PlacedMeasures.start(o, objects)?.lat ?: 0.0, 1e-6)
        assertEquals(a.lat, PlacedMeasures.end(o)?.lat ?: 0.0, 1e-6)
    }

    @Test
    fun F8_aDeletedPointLeavesTheMeasureWhereThePointWasAndUntied() {
        val p = point()
        val id = PlacedMeasures.place(session, b, a, listOf(100), "Measure 1")
        PlacedMeasures.tie(session, id, p)
        val moved = LatLon(49.7, 6.2)
        session.update(p, mapOf(Fields.LAT to moved.lat.toString(), Fields.LON to moved.lon.toString()))

        PointEdits({ session }) {}.delete(p)

        val objects = session.state().objects
        val o = objects.getValue(id)
        assertNull(PlacedMeasures.tiedTo(o, objects))
        assertNull(o.fields[Fields.TIED])
        assertEquals(moved.lat, PlacedMeasures.start(o, objects)?.lat ?: 0.0, 1e-6)
        assertEquals(moved.lon, PlacedMeasures.start(o, objects)?.lon ?: 0.0, 1e-6)
    }

    @Test
    fun F8_untyingKeepsTheMeasureWhereItIs() {
        val p = point()
        val id = PlacedMeasures.place(session, b, a, listOf(100), "Measure 1")
        PlacedMeasures.tie(session, id, p)
        PlacedMeasures.untie(session, id)

        val objects = session.state().objects
        assertNull(PlacedMeasures.tiedTo(objects.getValue(id), objects))
        assertEquals(a.lat, PlacedMeasures.start(objects.getValue(id), objects)?.lat ?: 0.0, 1e-6)
    }

    @Test
    fun F8_aTieToAPointThatIsGoneReadsAsNoTie() {
        val id = PlacedMeasures.place(session, a, b, listOf(100), "Measure 1")
        session.update(id, mapOf(Fields.TIED to "no-such-point"))

        val objects = session.state().objects
        assertNull(PlacedMeasures.tiedTo(objects.getValue(id), objects))
        assertEquals(a.lat, PlacedMeasures.start(objects.getValue(id), objects)?.lat ?: 0.0, 1e-6)
    }

    @Test
    fun F8_theCirclesOfASheetGoRoundAndTheAutomaticOnesComeLast() {
        val sets = PlacedMeasures.circleChoices(autoStep = 300.0)
        assertEquals(PointRings.choices.drop(1) + listOf(listOf(300, 600, 900, 1200)), sets)
        assertEquals(sets[1], PlacedMeasures.nextCircles(sets[0], 300.0))
        assertEquals(sets[0], PlacedMeasures.nextCircles(sets.last(), 300.0))
        // What the field holds and no set has: the first set.
        assertEquals(sets[0], PlacedMeasures.nextCircles(listOf(7), 300.0))
        // A step too wide keeps the circles in range, at least one.
        assertEquals(listOf(10_000, 20_000), PlacedMeasures.autoCircles(10_000.0))
        assertEquals(listOf(20_000), PlacedMeasures.autoCircles(40_000.0))
    }

    @Test
    fun F8_aFileWithoutMeasuresReadsAsBefore() {
        point()
        val back = SessionFile.read(SessionFile.backup(session), hugo, HybridClock(hugo) { t++ })

        assertTrue(
            back
                .state()
                .objects.values
                .none { it.kind == Kinds.MEASURE },
        )
    }

    @Test
    fun F8_aMeasureIsNotSentInATextButTheFileKeepsIt() {
        val id = PlacedMeasures.place(session, a, b, listOf(100), "Measure 1")

        assertNull(
            ostie.core.paste.PasteObjects
                .element(session.state().objects.getValue(id)),
        )
    }
}
