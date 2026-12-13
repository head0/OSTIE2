package ostie.core.grid

import kotlin.test.Test
import kotlin.test.assertEquals

class AngleUnitTest {
    @Test
    fun aQuarterTurnIs1600Mils() {
        assertEquals(1600.0, AngleUnit.degreesToMils(90.0))
        assertEquals(90.0, AngleUnit.milsToDegrees(1600.0))
        assertEquals(1600, AngleUnit.MILS.value(90.0))
        assertEquals(90, AngleUnit.DEGREES.value(90.0))
    }

    @Test
    fun aFullTurnReadsZero() {
        assertEquals(0, AngleUnit.MILS.value(359.99))
        assertEquals(0, AngleUnit.DEGREES.value(359.6))
        assertEquals(6399, AngleUnit.MILS.value(359.944))
    }

    @Test
    fun writtenLikeACompass() {
        assertEquals("045°", AngleUnit.DEGREES.format(45.0))
        assertEquals("0924 mil", AngleUnit.MILS.format(52.0))
        assertEquals("0000 mil", AngleUnit.MILS.format(0.0))
    }

    @Test
    fun backBearingIsHalfATurnAway() {
        assertEquals(270.0, AngleUnit.back(90.0))
        assertEquals(20.0, AngleUnit.back(200.0))
        assertEquals("4800 mil", AngleUnit.MILS.format(AngleUnit.back(90.0)))
    }

    @Test
    fun theSavedChoiceIsReadByName() {
        assertEquals(AngleUnit.MILS, AngleUnit.read("MILS"))
        assertEquals(AngleUnit.DEGREES, AngleUnit.read(null))
        assertEquals(AngleUnit.DEGREES, AngleUnit.read("grads"))
    }
}
