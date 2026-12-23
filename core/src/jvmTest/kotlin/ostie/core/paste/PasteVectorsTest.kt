package ostie.core.paste

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ostie.core.Colours
import ostie.core.ItineraryKind
import ostie.core.Kinds
import ostie.core.Pace
import ostie.core.PointSymbols
import ostie.core.Sector
import ostie.core.grid.LatLon
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/** ADR 0006: the writer and the reader reproduce `tools/paste/vectors.json`, made by its Python script. */
class PasteVectorsTest {
    private val vectors: JsonObject = Json.parseToJsonElement(findVectors().readText()).jsonObject
    private val example = vectors.getValue("example").jsonObject

    private fun findVectors(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, "tools/paste/vectors.json")
            if (candidate.isFile) return candidate
            dir = dir.parentFile
        }
        fail("tools/paste/vectors.json not found above ${File("").absolutePath}")
    }

    private fun strings(
        key: String,
        from: JsonObject = vectors,
    ): List<String> = from.getValue(key).jsonArray.map { it.jsonPrimitive.content }

    private fun elements(
        key: String,
        from: JsonObject = example,
    ): List<PasteElement> =
        from.getValue(key).jsonArray.map { e ->
            val o = e.jsonObject

            fun text(k: String) = o[k]?.jsonPrimitive?.content
            PasteElement(
                kind = text("kind")!!,
                name = text("name")!!,
                points =
                    (o.getValue("points") as JsonArray).map { p ->
                        LatLon(
                            p.jsonArray[0]
                                .jsonPrimitive.content
                                .toDouble(),
                            p.jsonArray[1]
                                .jsonPrimitive.content
                                .toDouble(),
                        )
                    },
                symbol = text("symbol") ?: PointSymbols.POINT,
                colour = text("colour") ?: Colours.DEFAULT,
                glyph = text("glyph"),
                rings = o["rings"]?.jsonArray?.map { it.jsonPrimitive.content.toInt() }.orEmpty(),
                sector =
                    o["sector"]?.jsonObject?.let { v ->
                        fun n(k: String) = v.getValue(k).jsonPrimitive.content
                        Sector(n("from").toDouble(), n("to").toDouble(), n("range").toInt())
                    },
            )
        }

    @Test
    fun F30_theTablesAreInTheOrderOfTheVectors() {
        assertEquals(strings("symbols"), PasteFormat.symbols)
        assertEquals(strings("colours"), PasteFormat.colours)
        assertEquals(strings("kinds"), PasteFormat.kinds)
        assertEquals(vectors.getValue("alphabet").jsonPrimitive.content, PasteFormat.ALPHABET)
    }

    @Test
    fun F30_theExampleIsWrittenByteForByte() {
        val payload = PasteFormat.encode(elements("elements"))
        assertEquals(
            example.getValue("payload_hex").jsonPrimitive.content,
            payload.joinToString("") { "%02x".format(it) },
        )
        assertEquals(example.getValue("text_id").jsonPrimitive.content, PasteFormat.textId(payload))
        assertEquals(strings("pieces", example), PasteFormat.cut(payload))
        assertEquals(strings("pieces_of_40_bytes", example), PasteFormat.cut(payload, pieceBytes = 40))
    }

    @Test
    fun F30_theExampleReadsBackAsTheDecodedElements() {
        val expected = elements("decoded")
        for (pieces in listOf(strings("pieces", example), strings("pieces_of_40_bytes", example).reversed())) {
            val result = PasteReader().paste(pieces.joinToString("\n"))
            assertEquals(PasteResult.Complete(expected, unreadable = 0), result)
        }
    }

    @Test
    fun F3_ringsTravelInTheirOwnFieldAndAnOlderReaderDropsOnlyThem() {
        val rings = vectors.getValue("rings").jsonObject
        val payload = PasteFormat.encode(elements("elements", rings))
        assertEquals(
            rings.getValue("payload_hex").jsonPrimitive.content,
            payload.joinToString("") { "%02x".format(it) },
        )
        assertEquals(elements("decoded", rings), PasteFormat.decode(payload).elements)
        // What a version before F3 reads: the same points, without their rings.
        assertEquals(
            elements("decoded_by_a_version_before_rings", rings),
            PasteFormat.decode(payload).elements.map { it.copy(rings = emptyList()) },
        )
        assertEquals(strings("pieces", rings), PasteFormat.cut(payload))
    }

    @Test
    fun F4_aSectorTravelsInItsOwnFieldAndAnOlderReaderDropsOnlyIt() {
        val sector = vectors.getValue("sector").jsonObject
        val payload = PasteFormat.encode(elements("elements", sector))
        assertEquals(
            sector.getValue("payload_hex").jsonPrimitive.content,
            payload.joinToString("") { "%02x".format(it) },
        )
        assertEquals(elements("decoded", sector), PasteFormat.decode(payload).elements)
        // What a version before F4 reads: the same points, without their sector.
        assertEquals(
            elements("decoded_by_a_version_before_sectors", sector),
            PasteFormat.decode(payload).elements.map { it.copy(sector = null) },
        )
        assertEquals(strings("pieces", sector), PasteFormat.cut(payload))
    }

    /** The lines of the vectors' mission are named by their place among its elements (the mission is last). */
    private fun withMissions(
        key: String,
        from: JsonObject,
    ): List<PasteElement> {
        val plain = elements(key, from).filter { it.kind != Kinds.MISSION }
        return plain +
            from
                .getValue(key)
                .jsonArray
                .map { it.jsonObject }
                .filter {
                    it.getValue("kind").jsonPrimitive.content ==
                        "mission"
                }.map { o ->
                    PasteElement(
                        Kinds.MISSION,
                        o.getValue("name").jsonPrimitive.content,
                        emptyList(),
                        mission =
                            PasteMission(
                                Pace.from(o.getValue("pace").jsonPrimitive.content),
                                o
                                    .getValue("leave")
                                    .jsonPrimitive.content
                                    .toLong()
                                    .takeIf { it > 0 }
                                    ?.times(60_000),
                                o.getValue("itineraries").jsonArray.map { i ->
                                    ItineraryKind.valueOf(
                                        i.jsonArray[0]
                                            .jsonPrimitive.content
                                            .uppercase(),
                                    ) to
                                        plain[
                                            i.jsonArray[1]
                                                .jsonPrimitive.content
                                                .toInt(),
                                        ]
                                },
                            ),
                    )
                }
    }

    @Test
    fun F6c_aMissionTravelsInItsOwnKindAndFieldsAndAnOlderReaderSkipsOnlyIt() {
        val mission = vectors.getValue("mission").jsonObject
        val expected = withMissions("elements", mission)
        val payload = PasteFormat.encode(expected)
        assertEquals(
            mission.getValue("payload_hex").jsonPrimitive.content,
            payload.joinToString("") { "%02x".format(it) },
        )
        assertEquals(expected, PasteFormat.decode(payload).elements)
        assertEquals(strings("pieces", mission), PasteFormat.cut(payload))
        // What a version before F6c reads: every element but the mission (its kind is one it does not know).
        assertEquals(
            elements("decoded_by_a_version_before_missions", mission).map { it.name },
            expected.filter { it.kind != Kinds.MISSION }.map { it.name },
        )
    }
}
