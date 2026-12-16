package ostie.core.design

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Block U3 on iPhone: Android's `OneLookTest`, as a scan of `ios/OSTIE` that needs neither Xcode nor the Android SDK. */
class IphoneOneLookTest {
    private val sources = File("../ios/OSTIE").listFiles()!!.filter { it.extension == "swift" }

    @Test
    fun U3_noLabelIsWrittenInCapitalsOnIphone() {
        val capitals = Regex("""\.uppercased\(|\.textCase\(\s*\.uppercase|\.tracking\(|\.kerning\(""")
        // `prefix(1).uppercased()` makes a sentence, as Android's `replaceFirstChar`: it stays.
        val found =
            sources
                .filter { capitals.containsMatchIn(it.readText().replace("prefix(1).uppercased()", "")) }
                .map { it.name }
        assertTrue(found.isEmpty(), "written in capitals or spaced out: $found")
    }

    @Test
    fun U3_theAccentNeverDecoratesOnIphone() {
        // D-93, pick 2. A new use of the accent fails here until it is said why.
        val allowed =
            mapOf(
                "MapScreen.swift" to 1, // the ring of the compass while the map is locked (F7): what is active
                "Menu.swift" to 2, // the outline of a chosen tab, the main button of a panel
                "MapsPanel.swift" to 1, // the bar of a download that is running
                "Position.swift" to 1, // the edge of the readout, the one edge left
                "Tools.swift" to 1, // the main key of the drawing panel
                "Wheel.swift" to 1, // Actions
            )
        val accent = Regex("""\b(?:p|palette)\.accent\b""")
        val found =
            sources
                .associate { it.name to accent.findAll(it.readText()).count() }
                .filterValues { it > 0 }
        assertEquals(allowed, found)
    }

    @Test
    fun U5_noSystemSymbolIsDrawn() {
        // D-93, pick 5: the icons and symbols are the drawings of `drawings/`, on both phones. No exception today.
        val system = Regex("""\bsystem(?:Name|Image):""")
        val found = sources.filter { system.containsMatchIn(it.readText()) }.map { it.name }
        assertTrue(found.isEmpty(), "Apple's system symbols: $found")
    }
}
