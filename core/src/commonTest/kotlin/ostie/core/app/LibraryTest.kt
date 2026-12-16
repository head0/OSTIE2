package ostie.core.app

import ostie.core.AuthorId
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.ObjectId
import ostie.core.PlacedMeasures
import ostie.core.Session
import ostie.core.grid.LatLon
import ostie.core.io.SessionFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The lists of *My points and tracks* (block I2), shared by both phones since iP6b. */
class LibraryTest {
    private val hugo = AuthorId("hugo")
    private val session =
        run {
            var t = 1_000L
            Session.create("Ernz valley", hugo, HybridClock(hugo) { t++ })
        }
    private val crosshair = LatLon(49.80, 6.30)

    private fun point(
        name: String,
        lat: Double,
        lon: Double,
    ) = session.createObject(
        Kinds.POI,
        mapOf(Fields.NAME to name, Fields.LAT to lat.toString(), Fields.LON to lon.toString()),
    )

    private fun items(
        tab: LibraryTab,
        hidden: Set<ObjectId> = emptySet(),
    ) = libraryItems(session.state().objects.values, tab, crosshair, { _, _ -> 45.0 }, hidden)

    @Test
    fun theListOfPointsGoesFromTheNearestToTheCrosshairOutwards() {
        val far = point("Far", 49.90, 6.30)
        val near = point("Near", 49.801, 6.30)
        session.createObject(Kinds.TRACK, mapOf(Fields.NAME to "Track 1"))

        val list = items(LibraryTab.POINTS)

        assertEquals(listOf(near, far), list.map { it.id })
        assertEquals("Near", list[0].name)
        assertEquals(111.0, list[0].distance!!, 1.0)
        assertEquals(45.0, list[0].bearingDegrees)
        assertNull(list[0].length)
        assertTrue(list.all { it.shown })
    }

    @Test
    fun F8_placedMeasuresAreListedApartFromThePoints() {
        val seat = point("Seat", 49.81, 6.30)
        val m = PlacedMeasures.place(session, LatLon(49.80, 6.30), LatLon(49.81, 6.30), listOf(100, 200), "Measure 1")
        PlacedMeasures.tie(session, m, seat)

        assertEquals(listOf(seat), items(LibraryTab.POINTS).map { it.id })
        val listed = items(LibraryTab.MEASURES).single()
        assertEquals(m, listed.id)
        assertEquals(listOf(100, 200), listed.rings)
        assertEquals("Seat", listed.tiedTo)
        // Tied to the seat, its start is the seat: the other end is the 49.81 it was placed at.
        assertEquals(0.0, listed.length!!, 1.0)
        assertEquals(LibraryTab.MEASURES, LibraryTab.of(Kinds.MEASURE))
    }

    @Test
    fun aTrackShowsItsLengthAndHowFarItsStartIs() {
        val id = session.createObject(Kinds.TRACK, mapOf(Fields.NAME to "Track 1"))
        val path = listOf(LatLon(49.801, 6.30), LatLon(49.802, 6.30), LatLon(49.803, 6.30))
        session.update(id, mapOf(LinePath.field(0) to LinePath.encode(path)))
        // A track started without a single fix yet has nowhere to be: it is listed all the same.
        val empty = session.createObject(Kinds.TRACK, mapOf(Fields.NAME to "Track 2"))
        point("Point 1", 49.80, 6.30)

        val list = items(LibraryTab.TRACKS)

        assertEquals(listOf(id, empty), list.map { it.id })
        assertEquals(222.0, list[0].length!!, 2.0)
        assertEquals(111.0, list[0].distance!!, 1.0)
        assertNull(list[1].distance)
    }

    @Test
    fun anObjectHiddenWithItsEyeIsStillListed() {
        val a = point("A", 49.801, 6.30)
        val list = items(LibraryTab.POINTS, hidden = setOf(a))
        assertEquals(listOf(a), list.map { it.id })
        assertFalse(list[0].shown)
    }

    @Test
    fun aNewPointIsNumberedAfterThePointsOfTheSession() {
        assertEquals(1, nextPointNumber(session))
        point("Point 1", 49.80, 6.30)
        session.createObject(Kinds.TRACK, mapOf(Fields.NAME to "Track 1"))
        assertEquals(2, nextPointNumber(session))
    }

    @Test
    fun aSessionMadeByTheIphoneIsReadAsAndroidReadsIt() {
        val author = Sessions.newAuthor()
        var t = 5_000L
        val clock = Sessions.clock(author) { t++ }
        val mine = Sessions.create("My area", author, clock)
        mine.createObject(Kinds.POI, mapOf(Fields.NAME to "Point 1", Fields.LAT to "49.8", Fields.LON to "6.3"))

        val text = SessionFile.backup(mine)
        val again = Sessions.read(text, author, clock)

        assertEquals(mine.id, again.id)
        assertEquals("${mine.id}.ostie", Sessions.fileName(mine))
        assertEquals(
            listOf("Point 1"),
            again
                .state()
                .objects.values
                .map { it.name },
        )
        // The same author: what the iPhone made, it may still delete (D-42).
        assertTrue(
            again.mayDecide(
                again
                    .state()
                    .objects.keys
                    .single(),
            ),
        )
    }
}
