package ostie.core.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsTest {
    // D-89: three choices, always on by default; the iPhone cannot show OSTIE without the code.
    @Test
    fun screenChoicesAndDefault() {
        assertEquals(ScreenMode.STAYS_ON, ScreenMode.DEFAULT)
        assertEquals(ScreenMode.entries, ScreenMode.choices(overLockScreen = true))
        assertEquals(listOf(ScreenMode.NORMAL, ScreenMode.STAYS_ON), ScreenMode.choices(overLockScreen = false))
    }

    @Test
    fun aSavedScreenChoiceIsReadBackAndAnUnknownOneIsTheDefault() {
        for (m in ScreenMode.entries) assertEquals(m, ScreenMode.read(m.name))
        assertEquals(ScreenMode.DEFAULT, ScreenMode.read(null))
        assertEquals(ScreenMode.DEFAULT, ScreenMode.read("bogus"))
    }

    // Hugo, 13/12/2026: OSTIE opens where it was left, at the same zoom and bearing.
    @Test
    fun theLastViewIsKeptAndADamagedOneIsNone() {
        val v = LastView(49.21, 6.17, 14.5, 32.0)
        assertEquals(v, LastView.read(v.write()))
        assertEquals("49.21 6.17 14.5 32.0", v.write())
        assertEquals(null, LastView.read(null))
        assertEquals(null, LastView.read("49.2 6.1"))
        assertEquals(null, LastView.read("95 6.1 14 0"))
        assertEquals(null, LastView.read("49.2 6.1 x 0"))
    }

    // D-90: everyone is credited in About, the map data and every library shipped in the app.
    @Test
    fun creditsNameTheMapDataAndTheLibraries() {
        val data = Credits.mapData.joinToString("\n") { it.text }
        for (who in listOf("OpenStreetMap", "IGN", "Protomaps", "cadastre")) assertTrue(who in data, who)
        val software = Credits.software.joinToString("\n") { it.text }
        for (what in listOf("MapLibre Native", "Kotlin", "kotlinx.serialization", "Noto Sans")) {
            assertTrue(
                what in software,
                what,
            )
        }
        assertEquals("MapLibre Native · BSD 2-Clause", Credits.software.first().text)
    }
}
