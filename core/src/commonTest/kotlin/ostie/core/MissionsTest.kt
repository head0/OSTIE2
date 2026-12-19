package ostie.core

import ostie.core.app.PathRelief
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.io.SessionFile
import ostie.core.paste.PasteObjects
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F5 (D-110, D-113): a mission is a name and itineraries that are the user's own lines. */
class MissionsTest {
    private val hugo = AuthorId("hugo")
    private var t = 1_000L
    private val session = Session.create("Col du Hêtre", hugo, HybridClock(hugo) { t++ })

    private fun line(
        vararg points: LatLon,
        name: String = "Line",
    ) = Shapes.save(session, Kinds.LINE, name, Colours.RED, points.toList())

    private fun point(
        at: LatLon,
        name: String,
    ) = session.createObject(
        Kinds.POI,
        mapOf(Fields.NAME to name, Fields.LAT to at.lat.toString(), Fields.LON to at.lon.toString()),
    )

    private fun mission(id: ObjectId) = Missions.read(session.state().objects.getValue(id), session.state().objects)

    private val a = LatLon(45.0, 6.0)
    private val b = LatLon(45.01, 6.0)
    private val c = LatLon(45.02, 6.0)

    @Test
    fun F5_aMissionKeepsItsItinerariesInOrderAndComesBackFromTheFile() {
        val main = line(a, b, name = "Up")
        val alt = line(a, c, name = "Other way")
        val ret = line(b, c, name = "To the farm")
        val id = Missions.create(session, "Col du Hêtre")
        Missions.add(session, id, ItineraryKind.RETURN, ret)
        Missions.add(session, id, ItineraryKind.MAIN, main)
        Missions.add(session, id, ItineraryKind.ALT, alt)

        val back = SessionFile.read(SessionFile.backup(session), hugo, HybridClock(hugo) { t++ })
        val m = Missions.read(back.state().objects.getValue(id), back.state().objects)
        assertEquals("Col du Hêtre", m.name)
        assertEquals(
            listOf(ItineraryKind.MAIN to main, ItineraryKind.ALT to alt, ItineraryKind.RETURN to ret),
            m.itineraries.map { it.kind to it.line },
        )
        assertEquals(listOf("Up", "Other way", "To the farm"), m.itineraries.map { it.shape?.name })
        assertEquals(
            main.value,
            back
                .state()
                .objects
                .getValue(id)
                .fields[Fields.MAIN],
        )
    }

    @Test
    fun F5_aNewMainReplacesTheOldOneAndALineHasOneKindInAMission() {
        val first = line(a, b)
        val second = line(b, c)
        val id = Missions.create(session, "M")
        Missions.add(session, id, ItineraryKind.MAIN, first)
        Missions.add(session, id, ItineraryKind.MAIN, second)
        assertEquals(listOf(ItineraryKind.MAIN to second), mission(id).itineraries.map { it.kind to it.line })

        // Made a return, the main is gone from main; made the main again, it leaves the returns.
        Missions.add(session, id, ItineraryKind.RETURN, second)
        assertNull(mission(id).main)
        assertEquals(listOf(ItineraryKind.RETURN to second), mission(id).itineraries.map { it.kind to it.line })
        Missions.add(session, id, ItineraryKind.MAIN, second)
        assertEquals(listOf(ItineraryKind.MAIN to second), mission(id).itineraries.map { it.kind to it.line })
    }

    @Test
    fun F5_changingTheKindNeverLosesTheMainTheyTradePlaces() {
        val main = line(a, b, name = "Up")
        val alt = line(a, c, name = "Other way")
        val ret = line(b, c, name = "To the farm")
        val id = Missions.create(session, "Col")
        Missions.add(session, id, ItineraryKind.MAIN, main)
        Missions.add(session, id, ItineraryKind.ALT, alt)
        Missions.add(session, id, ItineraryKind.RETURN, ret)

        // The alternative becomes a return: nothing else moves.
        assertNull(Missions.setKind(session, id, alt, ItineraryKind.RETURN))
        assertEquals(
            listOf(ItineraryKind.MAIN to main, ItineraryKind.RETURN to ret, ItineraryKind.RETURN to alt),
            mission(id).itineraries.map { it.kind to it.line },
        )
        // The return becomes the main, in one event: the old main takes the kind the line had, in its place.
        val before = session.log.events().size
        assertEquals(main, Missions.setKind(session, id, ret, ItineraryKind.MAIN))
        assertEquals(before + 1, session.log.events().size)
        assertEquals(
            listOf(ItineraryKind.MAIN to ret, ItineraryKind.RETURN to main, ItineraryKind.RETURN to alt),
            mission(id).itineraries.map { it.kind to it.line },
        )
        // Round the three kinds: every line is still in the mission.
        repeat(3) {
            Missions.setKind(
                session,
                id,
                alt,
                mission(id)
                    .itineraries
                    .first { it.line == alt }
                    .kind
                    .next(),
            )
        }
        assertEquals(setOf(main, alt, ret), mission(id).itineraries.map { it.line }.toSet())
        assertTrue(mission(id).itineraries.count { it.kind == ItineraryKind.MAIN } <= 1)
    }

    @Test
    fun F5_takenOutOfTheMissionTheLineStays() {
        val l = line(a, b)
        val id = Missions.create(session, "M")
        Missions.add(session, id, ItineraryKind.ALT, l)
        Missions.takeOut(session, id, l)
        assertTrue(mission(id).itineraries.isEmpty())
        assertNotNull(session.state().objects[l])
    }

    @Test
    fun F5_anIdThatIsNoLongerALineReadsAsAMissingItinerary() {
        val l = line(a, b)
        val p = point(a, "Parking")
        val id = Missions.create(session, "M")
        Missions.add(session, id, ItineraryKind.MAIN, l)
        session.update(id, mapOf(Fields.ALT to p.value + " nowhere"))
        session.delete(l)

        val m = mission(id)
        assertEquals(3, m.itineraries.size)
        assertTrue(m.itineraries.all { it.missing })
        assertTrue(m.itineraries.all { it.path.isEmpty() })
        assertNull(m.main)
    }

    @Test
    fun F5_thePaceIsNormalWhenAbsentOrUnknown() {
        val id = Missions.create(session, "M")
        assertEquals(Pace.NORMAL, mission(id).pace)
        session.update(id, mapOf(Fields.PACE to "running"))
        assertEquals(Pace.NORMAL, mission(id).pace)
        Missions.setPace(session, id, Pace.SLOW)
        assertEquals(
            "slow",
            session
                .state()
                .objects
                .getValue(id)
                .fields[Fields.PACE],
        )
        assertEquals(Pace.SLOW, mission(id).pace)
        assertEquals(Pace.FAST, Pace.SLOW.next().next())
    }

    @Test
    fun F5_theLeavingTimeIsWrittenInUtcToTheMinute() {
        val id = Missions.create(session, "M")
        assertNull(mission(id).leave)
        // 20/12/2026 07:30 UTC.
        val at = 1_797_751_800_000L
        Missions.setLeave(session, id, at + 25_000)
        assertEquals(
            "2026-12-20T07:30Z",
            session
                .state()
                .objects
                .getValue(id)
                .fields[Fields.LEAVE],
        )
        assertEquals(at, mission(id).leave)
        session.update(id, mapOf(Fields.LEAVE to "tomorrow"))
        assertNull(mission(id).leave)
        assertNull(Missions.readLeave("2026-13-40T07:30Z"))
    }

    @Test
    fun F5_reversedTheLineRunsTheOtherWayInOneEvent() {
        val l = line(a, b, c)
        val before = session.log.events().size
        Missions.reverse(session, l)
        assertEquals(before + 1, session.log.events().size)
        val points =
            LinePath.decode(
                session
                    .state()
                    .objects
                    .getValue(l)
                    .fields,
            )
        assertEquals(listOf(c, b, a).map { it.lat }, points.map { it.lat })
    }

    @Test
    fun F5_theMissionsAreListedByName() {
        Missions.create(session, "b walk")
        Missions.create(session, "Mission 2")
        Missions.create(session, "A walk")
        line(a, b)
        assertEquals(
            listOf("A walk", "b walk", "Mission 2"),
            Missions.all(session.state().objects).map { it.name },
        )
        assertEquals(3, Missions.nextNumber(session.state().objects.values))
    }

    // --- Figures ---

    // The ground rises 10 m for each 0.001 degree of latitude north of 45: 9 % or so.
    private fun ground(p: LatLon) = (p.lat - 45.0) * 10_000

    @Test
    fun F5_theFiguresOfAnItineraryFollowThePace() {
        val path = listOf(a, b)
        val along = assertNotNull(PathRelief.along(path, ::ground))
        val normal = Missions.figures(along, Pace.NORMAL)
        val slow = Missions.figures(along, Pace.SLOW)
        val fast = Missions.figures(along, Pace.FAST)
        assertEquals(UtmProjection.distanceMeters(a, b), normal.length, 0.5)
        assertEquals(100.0, normal.up, 6.0)
        assertEquals(0.0, normal.down, 0.0)
        assertEquals(normal.minutes * 1.25, slow.minutes.toDouble(), 1.0)
        assertEquals(normal.minutes * 0.8, fast.minutes.toDouble(), 1.0)
    }

    @Test
    fun F5_aSteepPartIsTwentyPercentAndMoreOverAHundredMetres() {
        // 0-500 m flat, 500-800 m up 30 %, 800-1500 m flat; then 1500-1540 m up 40 %, too short; then flat to 2000 m.
        val d = (0..80).map { it * 25.0 }
        val e =
            d.map {
                when {
                    it <= 500 -> 0.0
                    it <= 800 -> (it - 500) * 0.3
                    it <= 1500 -> 90.0
                    it <= 1540 -> 90 + (it - 1500) * 0.4
                    else -> 106.0
                }
            }
        val steep = Missions.steepParts(d, e)
        assertEquals(1, steep.size)
        assertTrue(steep[0].from in 475.0..525.0, "starts at ${steep[0].from}")
        assertTrue(steep[0].to in 775.0..825.0, "ends at ${steep[0].to}")
        // Down counts as much as up; 15 % is not steep.
        assertEquals(1, Missions.steepParts(d, e.reversed()).size)
        assertTrue(Missions.steepParts(d, d.map { it * 0.15 }).isEmpty())
    }

    @Test
    fun F5_pointsOnTheWayAreTheUsersPointsWithinFiftyMetresInOrderAlongIt() {
        val path = listOf(a, c)
        val far = point(UtmProjection.destination(b, 90.0, 60.0), "Too far")
        val spring = point(UtmProjection.destination(b, 90.0, 40.0), "Spring")
        val parking = point(UtmProjection.destination(a, 270.0, 10.0), "Parking")
        val col = point(c, "Col")
        val on = Missions.onTheWay(path, session.state().objects.values)
        assertEquals(listOf(parking, spring, col), on.map { it.point.id })
        assertEquals(UtmProjection.distanceMeters(a, b), on[1].along, 2.0)
        assertEquals(40.0, on[1].off, 1.0)
        assertFalse(on.any { it.point.id == far })
    }

    @Test
    fun F5_aWayIsCoveredWhenEveryPlaceAlongItIs() {
        val path = listOf(a, c)
        assertTrue(Missions.covered(path) { true })
        // A gap between the two ends, where no point of the line was drawn, is found too.
        assertFalse(Missions.covered(path) { it.lat !in 45.009..45.011 })
        assertFalse(Missions.covered(emptyList()) { true })
    }

    // --- The format ---

    @Test
    fun F5_anUnknownKindIsKeptAndPassedOnAndTheTextToPasteLeavesAMissionOut() {
        // What an older version does with a mission, or this one with a kind of the future.
        val future = session.createObject("expedition", mapOf(Fields.NAME to "Next", "legs" to "3"))
        session.setVisibility(future, Visibility.SHARED)
        val id = Missions.create(session, "M")

        val back = SessionFile.read(SessionFile.backup(session), hugo, HybridClock(hugo) { t++ })
        val kept = back.state().objects.getValue(future)
        assertEquals("expedition", kept.kind)
        assertEquals("3", kept.fields["legs"])
        assertTrue(back.shareableEvents().any { it.objectId == future })
        assertNull(PasteObjects.element(back.state().objects.getValue(id)))
        assertNull(PasteObjects.element(kept))
    }
}
