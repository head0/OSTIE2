package ostie.core.paste

import ostie.core.AuthorId
import ostie.core.Colours
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.ItineraryKind
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.Missions
import ostie.core.Pace
import ostie.core.Session
import ostie.core.Shapes
import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** F6c: a mission travels in the text to paste (ADR 0006, `docs/formats/objects.md`). */
class PasteMissionTest {
    private fun session(who: String): Session {
        val me = AuthorId(who)
        var t = 1L
        return Session.create("Test", me, HybridClock(me) { t++ })
    }

    private fun way(
        n: Int,
        lat: Double,
        lon: Double,
    ): List<LatLon> = (0 until n).map { LatLon(lat + it * 0.0009, lon + (it % 5) * 0.0007 + it * 0.0004) }

    private val leave = 1_766_215_800_000L // 2025-12-20T07:30Z

    /** A mission of three itineraries (a main, an alternative, a return) and a point on the main one. */
    private fun prepared(
        s: Session,
        points: Int = 8,
    ) {
        val main = Shapes.save(s, Kinds.LINE, "Main way", Colours.DEFAULT, way(points, 49.60, 6.10))
        val alt = Shapes.save(s, Kinds.LINE, "By the ridge", Colours.ORANGE, way(points, 49.60, 6.1007))
        val back = Shapes.save(s, Kinds.LINE, "Back by the road", Colours.DEFAULT, way(points, 49.60, 6.1014))
        s.createObject(
            Kinds.POI,
            mapOf(Fields.NAME to "Spring", Fields.LAT to "49.60000", Fields.LON to "6.10000"),
        )
        val m = Missions.create(s, "Mission 1")
        Missions.add(s, m, ItineraryKind.MAIN, main)
        Missions.add(s, m, ItineraryKind.ALT, alt)
        Missions.add(s, m, ItineraryKind.RETURN, back)
        Missions.setPace(s, m, Pace.SLOW)
        Missions.setLeave(s, m, leave)
    }

    private fun sent(s: Session): List<String> =
        PasteObjects.text(PasteObjects.forMission(Missions.all(s.state().objects).single(), s.state().objects.values))

    private fun pasted(pieces: List<String>): PasteResult.Complete =
        PasteReader().paste(pieces.joinToString("\n")) as PasteResult.Complete

    private fun receive(
        s: Session,
        pieces: List<String>,
    ): PasteObjects.Preview {
        val preview = PasteObjects.preview(pasted(pieces).elements, s.state().objects.values)
        PasteObjects.add(s, preview.toAdd)
        return preview
    }

    @Test
    fun F6c_aMissionComesBackWithItsItinerariesAndKinds() {
        val a = session("anna")
        prepared(a)
        val b = session("ben")
        receive(b, sent(a))
        val mission = Missions.all(b.state().objects).single()
        assertEquals("Mission 1", mission.name)
        assertEquals(Pace.SLOW, mission.pace)
        assertEquals(leave, mission.leave)
        assertEquals(
            listOf(
                ItineraryKind.MAIN to "Main way",
                ItineraryKind.ALT to "By the ridge",
                ItineraryKind.RETURN to "Back by the road",
            ),
            mission.itineraries.map { it.kind to it.shape?.name },
        )
        assertTrue(mission.itineraries.none { it.missing })
        val sentMain =
            a
                .state()
                .objects.values
                .first { it.name == "Main way" }
        assertEquals(
            LinePath.decode(sentMain.fields).map { PasteFormat.units(it.lat) to PasteFormat.units(it.lon) },
            mission.main!!.path.map { PasteFormat.units(it.lat) to PasteFormat.units(it.lon) },
        )
        // the point on the way travels too
        assertEquals(
            1,
            b
                .state()
                .objects.values
                .count { it.kind == Kinds.POI && it.name == "Spring" },
        )
    }

    @Test
    fun F6c_aMissionWithNoLeaveTimeOrPaceReadsAsDefault() {
        val a = session("anna")
        val line = Shapes.save(a, Kinds.LINE, "Way", Colours.DEFAULT, way(5, 49.6, 6.1))
        val m = Missions.create(a, "Plain")
        Missions.add(a, m, ItineraryKind.MAIN, line)
        val b = session("ben")
        receive(b, sent(a))
        val mission = Missions.all(b.state().objects).single()
        assertEquals(Pace.NORMAL, mission.pace)
        assertEquals(null, mission.leave)
        assertEquals(ItineraryKind.MAIN, mission.itineraries.single().kind)
    }

    @Test
    fun F6c_pastingTwiceAddsNothingTheSecondTime() {
        val a = session("anna")
        prepared(a)
        val b = session("ben")
        val text = sent(a)
        receive(b, text)
        val before = b.state().objects.size
        val second = receive(b, text)
        assertEquals(0, second.toAdd.size)
        assertEquals(before, b.state().objects.size)
        assertEquals(1, Missions.all(b.state().objects).size)
    }

    @Test
    fun F6c_aLineAlreadyThereIsNotDuplicatedAndTheMissionPointsAtIt() {
        val a = session("anna")
        prepared(a)
        val b = session("ben")
        val mine = Shapes.save(b, Kinds.LINE, "Main way", Colours.DEFAULT, way(8, 49.60, 6.10))
        val preview = receive(b, sent(a))
        assertEquals(listOf("Main way"), preview.already.map { it.name })
        assertEquals(
            1,
            b
                .state()
                .objects.values
                .count { it.kind == Kinds.LINE && it.name == "Main way" },
        )
        val mission = Missions.all(b.state().objects).single()
        assertEquals(mine, mission.main?.line)
        assertTrue(mission.itineraries.none { it.missing })
        assertEquals(
            3,
            b
                .state()
                .objects.values
                .count { it.kind == Kinds.LINE },
        )
    }

    @Test
    fun F6c_aMissionWhoseLinesAreAllThereButNotItIsAddedWithoutNewLines() {
        val a = session("anna")
        prepared(a)
        val b = session("ben")
        val text = sent(a)
        receive(b, text)
        // the mission is deleted on the second phone: its lines stay, and a new paste gives the mission back
        b.delete(Missions.all(b.state().objects).single().id)
        val again = receive(b, text)
        assertEquals(listOf(Kinds.MISSION), again.toAdd.map { it.kind })
        assertEquals(
            3,
            b
                .state()
                .objects.values
                .count { it.kind == Kinds.LINE },
        )
        assertTrue(
            Missions
                .all(b.state().objects)
                .single()
                .itineraries
                .none { it.missing },
        )
    }

    @Test
    fun F6c_aMissionWithOtherItinerariesIsAnotherMission() {
        val a = session("anna")
        prepared(a)
        val b = session("ben")
        val text = sent(a)
        receive(b, text)
        val mission = Missions.all(b.state().objects).single()
        Missions.takeOut(b, mission.id, mission.itineraries.last().line)
        assertEquals(listOf(Kinds.MISSION), receive(b, text).toAdd.map { it.kind })
        assertEquals(2, Missions.all(b.state().objects).size)
    }

    @Test
    fun F6c_aLineThatTheTextDoesNotHoldIsLeftOutOfTheMission() {
        val line = PasteElement(Kinds.LINE, "Way", listOf(LatLon(49.6, 6.1), LatLon(49.601, 6.101)))
        val mission =
            PasteElement(
                Kinds.MISSION,
                "M",
                emptyList(),
                mission =
                    PasteMission(
                        Pace.FAST,
                        null,
                        listOf(ItineraryKind.MAIN to line, ItineraryKind.ALT to line.copy(name = "Other")),
                    ),
            )
        val decoded = PasteFormat.decode(PasteFormat.encode(listOf(line, mission))).elements
        assertEquals(Pace.FAST, decoded.last().mission?.pace)
        // "Other" is not among the elements of the text, so the writer leaves it out
        assertEquals(
            listOf(ItineraryKind.MAIN),
            decoded
                .last()
                .mission
                ?.itineraries
                ?.map { it.first },
        )
    }

    @Test
    fun F6c_aTextWithOnlyAMissionStillReads() {
        val mission =
            PasteElement(Kinds.MISSION, "Alone", emptyList(), mission = PasteMission(Pace.NORMAL, null, emptyList()))
        val decoded = PasteFormat.decode(PasteFormat.encode(listOf(mission)))
        assertEquals(listOf("Alone"), decoded.elements.map { it.name })
        assertEquals(0, decoded.unreadable)
    }

    /** What OSTIE before F6c does with a text: the same loop over the same columns, with only four kinds. */
    private fun olderReads(payload: ByteArray): Pair<List<String>, Int> {
        val column = mutableMapOf<Int, MutableList<Long>>()
        val names = mutableListOf<String>()
        var i = 0

        fun varint(): Long {
            var n = 0L
            var shift = 0
            while (true) {
                val byte = payload[i++].toInt()
                n = n or ((byte and 0x7F).toLong() shl shift)
                if (byte and 0x80 == 0) return n
                shift += 7
            }
        }
        while (i < payload.size) {
            val key = varint()
            val number = (key ushr 3).toInt()
            assertEquals(2, (key and 7).toInt())
            val length = varint().toInt()
            if (number == 2 || number == 6) {
                if (number == 2) names += payload.copyOfRange(i, i + length).decodeToString()
                i += length
            } else {
                val end = i + length
                while (i < end) column.getOrPut(number) { mutableListOf() } += varint()
            }
        }
        val kinds = column[1].orEmpty()
        val counts = column[4].orEmpty().iterator()
        val coords = column[5].orEmpty().iterator()
        var unreadable = 0
        val read = mutableListOf<String>()
        names.forEachIndexed { n, name ->
            val kind =
                listOf(
                    Kinds.POI,
                    Kinds.LINE,
                    Kinds.AREA,
                    Kinds.TRACK,
                ).getOrNull(kinds.getOrElse(n) { 0 }.toInt())
            val size = if (kind == Kinds.POI) 1 else counts.next().toInt()
            repeat(size * 2) { coords.next() }
            if (kind == null || size < 2 && kind != Kinds.POI) unreadable++ else read += name
        }
        assertTrue(!coords.hasNext() && !counts.hasNext(), "every column read to its end")
        return read to unreadable
    }

    @Test
    fun F6c_anOlderOstieReadsTheLinesAndThePointsAndSkipsTheMission() {
        val a = session("anna")
        prepared(a)
        val text = sent(a)
        val elements = pasted(text).elements
        val (read, unreadable) = olderReads(PasteFormat.encode(elements))
        assertEquals(setOf("Main way", "By the ridge", "Back by the road", "Spring"), read.toSet())
        assertEquals(1, unreadable)
    }

    @Test
    fun F6c_aRealisticMissionFitsInFewMessages() {
        val a = session("anna")
        val main = Shapes.save(a, Kinds.LINE, "Main way", Colours.DEFAULT, way(40, 49.60, 6.10))
        val alt = Shapes.save(a, Kinds.LINE, "By the ridge", Colours.ORANGE, way(40, 49.60, 6.1007))
        val back = Shapes.save(a, Kinds.LINE, "Back by the road", Colours.DEFAULT, way(40, 49.60, 6.1014))
        val m = Missions.create(a, "Mission 1")
        Missions.add(a, m, ItineraryKind.MAIN, main)
        Missions.add(a, m, ItineraryKind.ALT, alt)
        Missions.add(a, m, ItineraryKind.RETURN, back)
        val pieces = sent(a)
        // 3 lines of 40 points: 1050 characters, 7 messages of at most 160 (measured, see docs/STATUS.md)
        assertEquals(7, pieces.size)
        assertTrue(pieces.all { it.length <= 160 })
    }

    private fun varint(v: Long): List<Byte> {
        val out = mutableListOf<Byte>()
        var n = v
        do {
            val low = (n and 0x7F).toInt()
            n = n ushr 7
            out += (if (n != 0L) low or 0x80 else low).toByte()
        } while (n != 0L)
        return out
    }

    private fun field(
        number: Int,
        vararg values: Long,
    ): ByteArray {
        val inner = values.flatMap { varint(it) }
        return (varint((number shl 3 or 2).toLong()) + varint(inner.size.toLong()) + inner).toByteArray()
    }

    private fun named(
        number: Int,
        text: String,
    ): ByteArray =
        (
            varint((number shl 3 or 2).toLong()) + varint(text.length.toLong()) +
                text.encodeToByteArray().toList()
        ).toByteArray()

    @Test
    fun F6c_aSlowMissionWithNoItineraryComesBackSlow() {
        val m = PasteElement(Kinds.MISSION, "Slow", emptyList(), mission = PasteMission(Pace.SLOW, null, emptyList()))
        assertEquals(
            Pace.SLOW,
            PasteFormat
                .decode(PasteFormat.encode(listOf(m)))
                .elements
                .single()
                .mission
                ?.pace,
        )
    }

    @Test
    fun F6c_aHugeCountOfItinerariesReturnsAtOnce() {
        val payload = field(1, 4) + named(2, "M") + field(9, 1, 2_000_000_000L, 0, 0)
        val m =
            PasteFormat
                .decode(payload)
                .elements
                .single()
                .mission!!
        assertEquals(Pace.NORMAL, m.pace)
        assertEquals(0, m.itineraries.size)
    }

    @Test
    fun F6c_aHugeCountOfRingsReturnsAtOnce() {
        val payload = named(2, "P") + field(5, 0, 0) + field(7, 2_000_000_000L, 100)
        assertEquals(
            listOf(100),
            PasteFormat
                .decode(payload)
                .elements
                .single()
                .rings,
        )
    }

    @Test
    fun F6c_aHugeCountOfSectorsReturnsAtOnce() {
        val payload = named(2, "P") + field(5, 0, 0) + field(8, 2_000_000_000L, 0, 900, 250)
        PasteFormat.decode(payload).elements.single()
    }

    @Test
    fun F6c_aLeavingTimeOutsideTheYears2000To2100IsNotSet() {
        for (minutes in listOf(9_000_000_000_000L, 1L)) {
            val payload = field(1, 4) + named(2, "M") + field(9, 1, 0) + field(10, minutes)
            assertEquals(
                null,
                PasteFormat
                    .decode(payload)
                    .elements
                    .single()
                    .mission
                    ?.leave,
            )
        }
    }
}
