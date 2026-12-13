package ostie.core.app

import ostie.core.grid.AngleUnit
import ostie.core.search.Search
import kotlin.test.Test
import kotlin.test.assertEquals

/** Block U3 (finding 7 of the design audit): numbers are written in the language of the phone's words. */
class NumbersTest {
    @Test
    fun U3_frenchWritesADecimalComma() {
        try {
            Numbers.decimalMark = ','
            assertEquals("1,9 km", Search.distanceText(1_940.0))
            assertEquals("350 m", Search.distanceText(350.4))
            assertEquals("3,2 ha", formatSurface(32_499.0))
            assertEquals("1,25 km²", formatSurface(1_250_000.0))
        } finally {
            Numbers.decimalMark = '.'
        }
    }

    @Test
    fun U3_englishKeepsThePoint() {
        assertEquals("1.9 km", Search.distanceText(1_940.0))
    }

    @Test
    fun F3_aLengthIsRoundedTheSameWhileDrawnAndOnceSaved() {
        // One rule, Search.distanceText, for the drawing panel, the lists, the sheets and the iPhone: the nearest
        // value, so a line of 1.86 km reads 1.9 km while it is drawn and once saved (it read 1.8 km, then 1.9 km).
        assertEquals("1.9 km", Search.distanceText(1_860.0))
        assertEquals("1.8 km", Search.distanceText(1_840.0))
        assertEquals("851 m", Search.distanceText(850.9))
    }

    @Test
    fun U3_aBearingInDegreesAlwaysHasThreeFigures() {
        assertEquals("096°", AngleUnit.DEGREES.format(96.0))
        assertEquals("007°", AngleUnit.DEGREES.format(7.4))
        assertEquals("0105 mil", AngleUnit.MILS.format(5.9))
    }
}
