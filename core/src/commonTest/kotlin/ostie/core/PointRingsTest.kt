package ostie.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** F3 (D-91 point 6): rings are kept on the point, in a field any version can pass on. */
class PointRingsTest {
    @Test
    fun F3_theFieldIsRadiiInMetresSeparatedByASpace() {
        assertEquals("100 200", PointRings.write(listOf(200, 100)))
        assertEquals(listOf(100, 200), PointRings.read("100 200"))
        assertEquals("", PointRings.write(emptyList()))
    }

    @Test
    fun F3_aDamagedFieldGivesWhatCanBeRead() {
        assertEquals(emptyList(), PointRings.read(null))
        assertEquals(listOf(100), PointRings.read("100 abc -5 0 99999 100"))
        assertEquals(listOf(1, 2, 3, 4), PointRings.read("5 4 3 2 1"))
    }

    @Test
    fun F3_theyReadAsTheAdrDrawsThem() {
        assertEquals("100 · 200 m", PointRings.text(listOf(100, 200)))
        assertEquals("500 m · 1 km", PointRings.text(listOf(500, 1000)))
        assertEquals(emptyList(), PointRings.choices.first())
    }
}
