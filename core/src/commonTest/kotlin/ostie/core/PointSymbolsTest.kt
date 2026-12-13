package ostie.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PointSymbolsTest {
    @Test
    fun D14_everySymbolHasItsOwnId() {
        val ids = PointSymbols.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(PointSymbols.CUSTOM !in ids)
    }

    @Test
    fun D14_natoSymbolsCarryTheir2525Code() {
        assertEquals(16, PointSymbols.nato.size)
        assertEquals("SFGPUCI--------", PointSymbols.find("nato.friend.infantry")?.sidc)
        assertEquals("SHGPUCA--------", PointSymbols.find("nato.hostile.armour")?.sidc)
        assertEquals("SNGPU----------", PointSymbols.find("nato.neutral.unit")?.sidc)
        assertEquals("SUGPUSM--------", PointSymbols.find("nato.unknown.medical")?.sidc)
        for (symbol in PointSymbols.nato) assertEquals(15, symbol.sidc?.length, symbol.id)
    }

    @Test
    fun D14_anUnknownSymbolIsNotFound() {
        assertNull(PointSymbols.find("nato.friend.submarine"))
        assertNull(PointSymbols.find(null))
    }

    @Test
    fun F03_thePanelOffersEverySymbolThenTheUsersOwn() {
        // Every symbol once, the vehicle twice (everyday and hunt), then the user's own.
        assertEquals(PointSymbols.all.size + 2, PointSymbols.choices.size)
        assertEquals(PointSymbols.all.map { it.id }.toSet() + PointSymbols.CUSTOM, PointSymbols.choices.toSet())
        assertEquals(PointSymbols.POINT, PointSymbols.choices.first())
        assertEquals(PointSymbols.CUSTOM, PointSymbols.choices.last())
    }

    @Test
    fun F3_theSevenHuntingSymbolsHaveAGroupOfTheirOwn() {
        val hunt = PointSymbols.groups.single { it.name == SymbolGroup.HUNT }.ids
        assertEquals(listOf("high-seat", "hide", "game-seen", "shot", "blood", "found", "vehicle"), hunt)
        assertEquals(
            listOf(SymbolGroup.EVERYDAY, SymbolGroup.HUNT, SymbolGroup.NATO, SymbolGroup.OWN),
            PointSymbols.groups.map { it.name },
        )
    }

    @Test
    fun F3_theHuntingSymbolsGoAtTheEndSoThatOlderTextsAndVersionsStillRead() {
        val ids = PointSymbols.all.map { it.id }
        // The first 25 keep their place for ever (ADR 0006); the new ones follow.
        assertEquals(
            listOf("point", "danger", "rally", "resource", "vehicle", "person", "water", "medical"),
            ids.take(8),
        )
        assertEquals("nato.unknown.medical", ids[24])
        assertEquals(listOf("high-seat", "hide", "game-seen", "shot", "blood", "found"), ids.drop(25))
    }

    @Test
    fun U5_upAndDownKeepTheColumnAndEachGroupStartsARow() {
        // Rows of 6: everyday 0-5 / 6-8, hunt 9-14 / 15, NATO 16-21 / 22-27 / 28-31, own 32.
        assertEquals(6, PointSymbols.move(0, 1, 6))
        assertEquals(8, PointSymbols.move(5, 1, 6))
        assertEquals(9, PointSymbols.move(6, 1, 6))
        assertEquals(15, PointSymbols.move(13, 1, 6))
        assertEquals(16, PointSymbols.move(15, 1, 6))
        assertEquals(32, PointSymbols.move(31, 1, 6))
        assertEquals(32, PointSymbols.move(32, 1, 6))
        assertEquals(28, PointSymbols.move(32, -1, 6))
        assertEquals(3, PointSymbols.move(3, -1, 6))
    }

    @Test
    fun F03_eachPointNamesTheImageItIsDrawnWith() {
        assertEquals("danger", PointSymbols.imageName("danger", null))
        assertEquals("custom:AB", PointSymbols.imageName(PointSymbols.CUSTOM, "AB"))
        assertEquals(PointSymbols.POINT, PointSymbols.imageName(PointSymbols.CUSTOM, " "))
        assertEquals(PointSymbols.POINT, PointSymbols.imageName("nato.friend.submarine", null))
        assertEquals(PointSymbols.POINT, PointSymbols.imageName(null, null))
    }

    @Test
    fun F03_aChosenSymbolBecomesThePointsFields() {
        assertEquals(emptyMap(), PointSymbols.fields(PointSymbols.POINT, "", change = false))
        assertEquals(mapOf(Fields.SYMBOL to "rally"), PointSymbols.fields("rally", "", change = false))
        assertEquals(
            mapOf(Fields.SYMBOL to PointSymbols.CUSTOM, Fields.GLYPH to "AB"),
            PointSymbols.fields(PointSymbols.CUSTOM, "AB", change = false),
        )
        // On a point that had a symbol, a plain point clears it.
        val cleared = PointSymbols.fields(PointSymbols.POINT, "", change = true)
        assertEquals(mapOf(Fields.SYMBOL to "", Fields.GLYPH to ""), cleared)
        assertEquals(
            mapOf(Fields.SYMBOL to "rally", Fields.GLYPH to ""),
            PointSymbols.fields("rally", "", change = true),
        )
    }
}
