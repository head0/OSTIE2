package ostie.core.app

import ostie.core.Colours
import kotlin.test.Test
import kotlin.test.assertEquals

/** Block L1 (F-20) on both phones: how a surface is written and how each colour is drawn. */
class DrawnTest {
    @Test
    fun L1_aSurfaceIsWrittenInSquareMetresThenHectaresThenSquareKilometres() {
        assertEquals("4200 m²", formatSurface(4_200.4))
        assertEquals("9999 m²", formatSurface(9_999.9))
        assertEquals("1.0 ha", formatSurface(10_000.0))
        assertEquals("3.2 ha", formatSurface(32_499.0))
        assertEquals("1.0 km²", formatSurface(1_000_000.0))
        assertEquals("1.25 km²", formatSurface(1_250_000.0))
    }

    @Test
    fun L1_eachColourOfTheFormatHasItsOwnInkAndAnUnknownOneIsRed() {
        assertEquals(
            Colours.all.size,
            Colours.all
                .map(::colourHex)
                .toSet()
                .size,
        )
        assertEquals("#E53935", colourHex(Colours.RED))
        assertEquals("#E53935", colourHex("teal"))
        assertEquals("#1E88E5", colourHex(Colours.BLUE))
    }
}
