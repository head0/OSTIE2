package ostie.core.search

import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** F-21: how a row of a names file becomes a result, the same on both phones. */
class NamesRowTest {
    private val near = LatLon(49.6116, 6.1319)
    private val house = LatLon(49.5, 6.1)

    private fun hit(
        typed: String,
        kind: Int,
        name: String,
        town: String?,
        houses: (Long, String) -> LatLon? = { street, number -> house.takeIf { street == 7L && number == "31" } },
    ) = Names.hit(Names.query(typed)!!, 7, kind, name, town, 49_611_600, 6_131_900, near, houses)

    @Test
    fun F21_aPlaceIsItsNameAndTown() {
        val h = hit("bettembourg", 1, "Bettembourg", "")
        assertEquals(Hit("Bettembourg", near, 0.0, rank = 1), h)
        assertEquals("Peppange, Roeser", hit("peppange", 1, "Peppange", "Roeser").title)
        assertEquals("Peppange", hit("peppange", 1, "Peppange", null).title)
    }

    @Test
    fun F21_aStreetWithAHouseNumberGoesToTheHouse() {
        val h = hit("31 route de peppange", 5, "Route de Peppange", "Bettembourg")
        assertEquals("31 Route de Peppange, Bettembourg", h.title)
        assertEquals(house, h.position)
        assertEquals(5, h.rank)
        assertTrue(h.distanceMeters > 1000)
    }

    @Test
    fun F21_aHouseNumberNotInTheFileLeavesTheStreet() {
        val h = hit("99 route de peppange", 5, "Route de Peppange", "Bettembourg")
        assertEquals("Route de Peppange, Bettembourg", h.title)
        assertEquals(near, h.position)
    }

    @Test
    fun F21_aNumberThatIsPartOfTheNameIsNotAHouse() {
        var asked = false
        val h = hit("31 rue du 31 decembre", 5, "Rue du 31 Décembre", "") { _, _ -> house.also { asked = true } }
        assertEquals("Rue du 31 Décembre", h.title)
        assertFalse(asked)
    }

    @Test
    fun F21_onlyStreetsHaveHouseNumbers() {
        assertEquals("Peppange", hit("31 peppange", 1, "Peppange", "").title)
    }

    @Test
    fun F21_theLookupIsTheAndroidOne() {
        // Frozen from the Android app before the code moved: places before streets, nearest first, longitude weighed.
        val sql = Names.findSql(LatLon(0.0, 6.1319), 20)
        assertEquals(
            "SELECT p.id, p.kind, p.name, p.town, p.lat, p.lon FROM words JOIN place p ON p.id = words.docid " +
                "WHERE words MATCH ? " +
                "ORDER BY p.kind, (p.lat - 0) * (p.lat - 0) + (p.lon - 6131900) * (p.lon - 6131900) * 1.0 " +
                "LIMIT 20",
            sql,
        )
        assertEquals("SELECT lat, lon FROM house WHERE street = 7 AND number = ?", Names.houseSql(7))
        assertTrue(Names.readable(mapOf("format" to "ostie-names", "version" to "1")))
        assertFalse(Names.readable(mapOf("format" to "ostie-names", "version" to "2")))
    }

    @Test
    fun I4_theKeysOfThePadTypeDigitsASpaceAndRubOut() {
        assertEquals("1234567890.${SearchPad.SPACE}${SearchPad.ERASE}", SearchPad.ROWS.flatten().joinToString(""))
        assertEquals("7", SearchPad.typed("", "7"))
        assertEquals("47 ", SearchPad.typed("47", SearchPad.SPACE))
        assertEquals("47 1", SearchPad.typed("47 12", SearchPad.ERASE))
        assertEquals("", SearchPad.typed("", SearchPad.ERASE))
        assertEquals("49.1", SearchPad.typed("49", ".") + "1")
    }

    @Test
    fun F21_distancesAreWrittenShort() {
        assertEquals("350 m", Search.distanceText(350.4))
        assertEquals("4.2 km", Search.distanceText(4_180.0))
        assertEquals("128 km", Search.distanceText(128_400.0))
    }
}
