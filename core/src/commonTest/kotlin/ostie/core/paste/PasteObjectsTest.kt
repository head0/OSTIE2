package ostie.core.paste

import ostie.core.AuthorId
import ostie.core.Colours
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.PointSymbols
import ostie.core.Sector
import ostie.core.Session
import ostie.core.Shapes
import ostie.core.Visibility
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ADR 0006 (F-30): from the phone's objects to the text, and from the text back to new objects. */
class PasteObjectsTest {
    private fun session(who: String): Session {
        val me = AuthorId(who)
        var t = 1L
        return Session.create("Test", me, HybridClock(me) { t++ })
    }

    private val a = LatLon(49.6116, 6.1319)
    private val b = LatLon(49.61248, 6.13301)
    private val c = LatLon(49.61335, 6.13472)

    @Test
    fun F30_objectsBecomeElementsWithTheirNameSymbolAndColour() {
        val s = session("hugo")
        val point =
            s.createObject(
                Kinds.POI,
                mapOf(
                    Fields.NAME to "Source",
                    Fields.LAT to "49.61421",
                    Fields.LON to "6.13553",
                    Fields.SYMBOL to "water",
                    Fields.NOTE to "Gardée",
                ),
            )
        val area = Shapes.save(s, Kinds.AREA, "Zone", Colours.ORANGE, listOf(a, b, c))
        val note = s.createObject(Kinds.NOTE, mapOf(Fields.NOTE to "Rien"))
        val objects = s.state().objects
        assertEquals(
            PasteElement(Kinds.POI, "Source", listOf(LatLon(49.61421, 6.13553)), symbol = "water"),
            PasteObjects.element(objects.getValue(point)),
        )
        assertEquals(
            PasteElement(Kinds.AREA, "Zone", listOf(a, b, c), colour = Colours.ORANGE),
            PasteObjects.element(objects.getValue(area)),
        )
        assertNull(PasteObjects.element(objects.getValue(note)))
    }

    @Test
    fun F30_whatTheOtherPhoneCouldNotDrawIsNotSent() {
        val s = session("hugo")
        val oneFix =
            s.createObject(
                Kinds.TRACK,
                mapOf(
                    Fields.NAME to "Trace",
                    LinePath.field(0) to LinePath.encode(listOf(a)),
                ),
            )
        val twoPointArea =
            s.createObject(
                Kinds.AREA,
                mapOf(
                    Fields.NAME to "Zone",
                    LinePath.field(0) to LinePath.encode(listOf(a, b)),
                ),
            )
        val objects = s.state().objects
        assertNull(PasteObjects.element(objects.getValue(oneFix)))
        assertNull(PasteObjects.element(objects.getValue(twoPointArea)))
    }

    @Test
    fun F30_aTrackIsLightenedToItsBendsOfMoreThan10m() {
        // 200 fixes along a straight line, a 30 m detour in the middle, and 3 m of noise elsewhere.
        val fixes =
            (0 until 200).map { i ->
                val along = UtmProjection.destination(a, 90.0, i * 5.0)
                val aside =
                    if (i == 100) {
                        30.0
                    } else if (i % 2 == 0) {
                        3.0
                    } else {
                        0.0
                    }
                UtmProjection.destination(along, 0.0, aside)
            }
        val s = session("hugo")
        val id = s.createObject(Kinds.TRACK, mapOf(Fields.NAME to "Trace", LinePath.field(0) to LinePath.encode(fixes)))
        val track = PasteObjects.element(s.state().objects.getValue(id))!!
        val stored = LinePath.decode(mapOf(LinePath.field(0) to LinePath.encode(fixes)))
        assertEquals(Kinds.TRACK, track.kind)
        assertTrue(track.points.size in 3..5, "${track.points.size} points")
        assertEquals(stored.first(), track.points.first())
        assertEquals(stored.last(), track.points.last())
        assertTrue(stored[100] in track.points)
    }

    @Test
    fun F30_whatIsAlreadyOnThePhoneIsSkippedTheRestBecomesThePhonesOwn() {
        val mine = session("hugo")
        Shapes.save(mine, Kinds.LINE, "Montée", Colours.BLUE, listOf(a, b, c))
        val pasted =
            listOf(
                // the same line, as it comes back from the text: rounded to 1/100000 degree
                PasteElement(Kinds.LINE, "Montée", listOf(a, b, c), colour = Colours.BLUE),
                PasteElement(Kinds.LINE, "Montée", listOf(a, b, LatLon(49.6134, 6.13472)), colour = Colours.BLUE),
                PasteElement(Kinds.POI, "Antenne", listOf(a), symbol = PointSymbols.CUSTOM, glyph = "📡"),
                PasteElement(Kinds.TRACK, "Trace", listOf(a, c)),
            )
        val preview = PasteObjects.preview(pasted, mine.state().objects.values)
        assertEquals(pasted.drop(1), preview.toAdd)
        assertEquals(pasted.take(1), preview.already)

        val ids = PasteObjects.add(mine, preview.toAdd)
        val objects = mine.state().objects
        assertEquals(3, ids.size)
        for (id in ids) {
            assertTrue(mine.mayDecide(id), "the phone is the creator")
            assertEquals(Visibility.PRIVATE, objects.getValue(id).visibility)
        }
        val antenna = objects.getValue(ids[1]).fields
        assertEquals("custom", antenna[Fields.SYMBOL])
        assertEquals("📡", antenna[Fields.GLYPH])
        assertEquals("49.6116", antenna[Fields.LAT])
        assertEquals("49.6116,6.1319 49.61335,6.13472", objects.getValue(ids[2]).fields[LinePath.field(0)])

        // Pasting the same text again adds nothing.
        assertEquals(emptyList(), PasteObjects.preview(pasted, mine.state().objects.values).toAdd)

        // Undo: the phone deletes what it added.
        ids.forEach(mine::delete)
        assertEquals(1, mine.state().objects.size)
    }

    @Test
    fun F30_theTextToSendIsMadeOrEmptyWhenTooLong() {
        val s = session("hugo")
        s.createObject(Kinds.POI, mapOf(Fields.NAME to "Source", Fields.LAT to "49.61421", Fields.LON to "6.13553"))
        s.createObject(Kinds.NOTE, mapOf(Fields.NOTE to "Rien"))
        val pieces = PasteObjects.text(s.state().objects.values)
        val read = PasteReader().paste(pieces.joinToString("\n")) as PasteResult.Complete
        assertEquals(listOf("Source"), read.elements.map { it.name })
        repeat(400) { i ->
            s.createObject(
                Kinds.POI,
                mapOf(Fields.NAME to "A rather long point name number $i", Fields.LAT to "49.$i", Fields.LON to "6.$i"),
            )
        }
        assertTrue(PasteObjects.text(s.state().objects.values).isEmpty())
    }

    @Test
    fun F4_aStandKeepsItsSectorFromOnePhoneToTheOther() {
        val mine = session("hugo")
        val stand =
            mine.createObject(
                Kinds.POI,
                mapOf(
                    Fields.NAME to "Big oak",
                    Fields.LAT to "49.6116",
                    Fields.LON to "6.1319",
                    Fields.SECTOR to "299.8 20 250",
                ),
            )
        val element = PasteObjects.element(mine.state().objects.getValue(stand))!!
        assertEquals(Sector(299.8, 20.0, 250), element.sector)
        val theirs = session("margaux")
        val added = PasteObjects.add(theirs, PasteFormat.decode(PasteFormat.encode(listOf(element))).elements)
        assertEquals(
            "299.8 20 250",
            theirs
                .state()
                .objects
                .getValue(added.single())
                .fields[Fields.SECTOR],
        )
    }

    @Test
    fun F3_aStandKeepsItsRingsFromOnePhoneToTheOther() {
        val mine = session("hugo")
        val stand =
            mine.createObject(
                Kinds.POI,
                mapOf(
                    Fields.NAME to "Big oak",
                    Fields.LAT to "49.6116",
                    Fields.LON to "6.1319",
                    Fields.SYMBOL to "high-seat",
                    Fields.RINGS to "100 200",
                ),
            )
        val element = PasteObjects.element(mine.state().objects.getValue(stand))!!
        assertEquals(listOf(100, 200), element.rings)
        val payload = PasteFormat.encode(listOf(element))
        val theirs = session("margaux")
        val added = PasteObjects.add(theirs, PasteFormat.decode(payload).elements)
        assertEquals(
            "100 200",
            theirs
                .state()
                .objects
                .getValue(added.single())
                .fields[Fields.RINGS],
        )
        // A point without rings writes no field, and a text without rings no field 7.
        val plain = PasteElement(Kinds.POI, "Parking", listOf(a), symbol = "vehicle")
        val again = PasteObjects.add(theirs, listOf(plain))
        assertNull(
            theirs
                .state()
                .objects
                .getValue(again.single())
                .fields[Fields.RINGS],
        )
        assertTrue(PasteFormat.encode(listOf(plain)).none { it == (7 shl 3 or 2).toByte() })
    }
}
