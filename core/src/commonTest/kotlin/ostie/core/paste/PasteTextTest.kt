package ostie.core.paste

import ostie.core.Colours
import ostie.core.Kinds
import ostie.core.PointSymbols
import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** ADR 0006 (F-30): the text to paste, its pieces and the lenient reader. */
class PasteTextTest {
    private val parking = PasteElement(Kinds.POI, "Parking", listOf(LatLon(49.6116, 6.1319)), symbol = "vehicle")
    private val montee =
        PasteElement(
            Kinds.LINE,
            "Montée",
            listOf(LatLon(49.6116, 6.1319), LatLon(49.61248, 6.13301), LatLon(49.61335, 6.13472)),
            colour = Colours.BLUE,
        )
    private val pieces = PasteFormat.write(listOf(parking, montee), pieceBytes = 20)

    @Test
    fun F30_sha256OfAbcIsTheStandardOne() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            PasteFormat
                .sha256(
                    "abc".encodeToByteArray(),
                ).joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') },
        )
    }

    @Test
    fun F30_everyPieceFitsOneSms() {
        val many =
            (0 until 40).map {
                PasteElement(
                    Kinds.POI,
                    "Point numéro $it",
                    listOf(
                        LatLon(
                            -33.0 - it / 100.0,
                            -70.0 + it / 50.0,
                        ),
                    ),
                )
            }
        val text = PasteFormat.write(many)
        assertTrue(text.size > 1)
        assertTrue(text.all { it.length <= 160 && it.all { c -> c.code < 128 } }, text.toString())
        assertEquals(PasteResult.Complete(many, unreadable = 0), PasteReader().paste(text.joinToString("\n")))
    }

    @Test
    fun F30_piecesInAnyOrderWithWordsAroundAndHandCopyMistakes() {
        val last = pieces.last()
        val head = last.split(' ').take(3).joinToString(" ")
        val body =
            last
                .split(' ')
                .drop(3)
                .joinToString("")
                .removeSuffix(".")
        val handCopied =
            "$head " +
                body
                    .lowercase()
                    .replace('0', 'o')
                    .replace('1', 'l')
                    .chunked(5)
                    .joinToString(" ") + "."
        val message =
            "Salut, voilà :\n" + (listOf(handCopied) + pieces.dropLast(1).reversed()).joinToString("\r\n") + " Merci !"
        assertEquals(PasteResult.Complete(listOf(parking, montee), unreadable = 0), PasteReader().paste(message))
    }

    @Test
    fun F30_aMissingPieceIsNamedAndTheBoxKeepsWhatItHas() {
        assertTrue(pieces.size >= 3)
        val reader = PasteReader()
        val firstOnly = reader.paste(pieces.first())
        assertEquals(
            PasteResult.Waiting(pieces.size, missing = (2..pieces.size).toList(), damaged = emptyList()),
            firstOnly,
        )
        val result = reader.paste(pieces.drop(1).joinToString(" "))
        assertEquals(PasteResult.Complete(listOf(parking, montee), unreadable = 0), result)
    }

    @Test
    fun F30_aDamagedPieceIsNamedThenReplaced() {
        val words = pieces[1].split(' ').toMutableList()
        words[3] = (if (words[3][0] == 'Z') "Y" else "Z") + words[3].drop(1)
        val reader = PasteReader()
        val result = reader.paste((listOf(pieces[0], words.joinToString(" ")) + pieces.drop(2)).joinToString("\n"))
        assertEquals(PasteResult.Waiting(pieces.size, missing = emptyList(), damaged = listOf(2)), result)
        assertIs<PasteResult.Complete>(reader.paste(pieces[1]))
    }

    @Test
    fun F30_aNewerVersionOrNoTextIsSaid() {
        assertEquals(PasteResult.NewerVersion, PasteReader().paste(pieces.first().replace("OST1", "OST2")))
        assertEquals(PasteResult.NothingFound, PasteReader().paste("Rendez-vous au parking à 8 h."))
    }

    @Test
    fun F30_everyKindSymbolColourAndAGlyphGoAndComeBack() {
        val all =
            listOf(
                PasteElement(Kinds.POI, "", listOf(LatLon(-45.5, -179.99999))),
                PasteElement(
                    Kinds.POI,
                    "Antenne",
                    listOf(LatLon(89.9, 179.9)),
                    symbol = PointSymbols.CUSTOM,
                    glyph = "📡",
                ),
                PasteElement(Kinds.POI, "Ami", listOf(LatLon(0.0, 0.0)), symbol = "nato.friend.infantry"),
                PasteElement(
                    Kinds.AREA,
                    "Zone",
                    listOf(LatLon(1.0, 1.0), LatLon(1.001, 1.0), LatLon(1.0, 1.001)),
                    colour = Colours.WHITE,
                ),
                PasteElement(Kinds.TRACK, "Trace", listOf(LatLon(1.0, 1.0), LatLon(1.002, 1.003))),
            )
        assertEquals(
            PasteResult.Complete(all, unreadable = 0),
            PasteReader().paste(PasteFormat.write(all).joinToString("\n")),
        )
    }

    @Test
    fun F30_positionsAreRoundedTo1mHalfAwayFromZero() {
        val p = PasteElement(Kinds.POI, "", listOf(LatLon(49.611605, -6.131905)))
        val back = PasteReader().paste(PasteFormat.write(listOf(p)).single()) as PasteResult.Complete
        assertEquals(
            LatLon(49.61161, -6.13191),
            back.elements
                .single()
                .points
                .single(),
        )
    }

    @Test
    fun F30_elementsThatCannotBeDrawnAreCountedNotAdded() {
        val bad =
            listOf(
                PasteElement(Kinds.LINE, "One point", listOf(LatLon(1.0, 1.0))),
                PasteElement(Kinds.AREA, "Two points", listOf(LatLon(1.0, 1.0), LatLon(1.001, 1.0))),
                parking,
            )
        assertEquals(
            PasteResult.Complete(listOf(parking), unreadable = 2),
            PasteReader().paste(PasteFormat.write(bad).joinToString(" ")),
        )
    }

    @Test
    fun F3_aHuntingSymbolTravelsAndAnOlderTableReadsItAsAPlainPoint() {
        val seat = PasteElement(Kinds.POI, "Big oak", listOf(LatLon(49.6116, 6.1319)), symbol = "high-seat")
        val payload = PasteFormat.encode(listOf(seat, parking))
        assertEquals(listOf("high-seat", "vehicle"), PasteFormat.decode(payload).elements.map { it.symbol })
        // Its number is after the 26 of the first table, which an older version reads as a plain point.
        assertEquals(26, PasteFormat.symbols.indexOf("high-seat"))
        assertEquals("vehicle", PasteFormat.symbols[4])
    }
}
