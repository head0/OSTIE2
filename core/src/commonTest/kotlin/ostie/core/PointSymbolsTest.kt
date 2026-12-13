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
        assertEquals(PointSymbols.all.size + 1, PointSymbols.choices.size)
        assertEquals(PointSymbols.POINT, PointSymbols.choices.first())
        assertEquals(PointSymbols.CUSTOM, PointSymbols.choices.last())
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
