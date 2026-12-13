package ostie.app

import androidx.compose.ui.graphics.Color
import ostie.core.design.MapColours
import java.io.File
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** D-59, point 5: the menu, the panels and the panels on the map share one look, written once in `Look.kt`. */
class OneLookTest {
    private val dir = File("src/main/kotlin/ostie/app")

    /** The menu and the panels that open over the map. */
    private val sheets =
        listOf(
            "MenuPanel.kt",
            "SearchPanel.kt",
            "FormatsPanel.kt",
            "SymbolPanel.kt",
            "MapChooser.kt",
            "LibraryPanel.kt",
        )

    /** The panels and buttons on the map: the reference look (D-58). */
    private val onMap = listOf("MapScreen.kt", "NavPanel.kt", "MeasurePanel.kt")

    private fun source(name: String) = File(dir, name).readText()

    @Test
    fun D59_noPanelWritesAColourASizeOrACornerOfItsOwn() {
        val written = Regex("""Color\(0x|\d\.sp\b|RoundedCornerShape\(""")
        val named = Regex("""Color\.(White|Black|Gray|DarkGray|LightGray|Red|Blue|Green)\b""")
        for (name in sheets + onMap) {
            val found = written.findAll(source(name)).map { it.value }.toList()
            assertTrue(found.isEmpty(), "$name writes $found itself: take it from Look.kt")
        }
        // The crosshair in MapScreen.kt is drawn on the map, not in a panel: it keeps its black and white.
        for (name in sheets) {
            val found = named.findAll(source(name)).map { it.value }.toList()
            assertTrue(found.isEmpty(), "$name writes $found itself: take it from Look.kt")
        }
    }

    @Test
    fun D76_thePanelsWriteInThePlainFontWithDigitsOfOneWidth() {
        for (name in sheets + onMap) assertTrue("Monospace" !in source(name), "$name still writes in a monospace font")
        for (name in onMap) assertTrue("Look.DIGITS" in source(name), "$name lets its digits change width")
    }

    @Test
    fun D59_theMenuAndThePanelsUseTwoFontSizes() {
        val sizes =
            Regex("""val (\w+) = TextSize\.\w+\.sp""")
                .findAll(File(dir, "Look.kt").readText())
                .map { it.groupValues[1] }
                .toSet()
        val used =
            sheets
                // The one exception: the keys of the search's digit pad are big, for gloves (block I4).
                .map { source(it).replace(PAD_SIZE, "") }
                .flatMap { text -> Regex("""Look\.(\w+)""").findAll(text).map { it.groupValues[1] }.toList() }
                .filter { it in sizes }
                .toSet()
        assertEquals(setOf("LINE", "SMALL"), used)
        assertTrue(Look.LINE != Look.SMALL)
    }

    @Test
    fun D59_textCanBeReadOnAPanelOverAPaleMapOrWhite() {
        val grounds = listOf(hex(MapColours.NO_MAP), Color.White)
        val fills = listOf(Color.Transparent, Look.RAISED, Look.SELECTED)
        for (ground in grounds) {
            val sheet = over(Look.SHEET, ground)
            for (fill in fills) {
                val behind = over(fill, sheet)
                for (text in listOf(Look.TEXT, Look.MUTED, Look.ERROR)) {
                    val ratio = contrast(text, behind)
                    assertTrue(ratio >= 4.5, "text $text on $fill over $ground: $ratio")
                }
            }
            // A menu group is a raised block; its lines, selected or not, hold white text only.
            val group = over(Look.RAISED, sheet)
            for (fill in listOf(Color.Transparent, Look.SELECTED)) {
                assertTrue(contrast(Look.TEXT, over(fill, group)) >= 4.5, "menu line on $fill over $ground")
            }
            // The panels on the map hold white text only.
            assertTrue(contrast(Look.TEXT, over(Look.PANEL, ground)) >= 4.5)
        }
    }

    @Test
    fun D59_theSelectedLineIsNoColourOfTheMap() {
        val map =
            mapOf(
                "grid" to MapColours.GRID,
                "track and position" to MapColours.TRACK,
                "target" to MapColours.TARGET,
                "measure" to MapColours.MEASURE,
            ).mapValues { hex(it.value) }
        // A grey has no hue: it cannot be taken for a line or a dot of the map, which all have one.
        assertTrue(Look.SELECTED.red == Look.SELECTED.green && Look.SELECTED.green == Look.SELECTED.blue)
        for ((what, colour) in map) {
            assertTrue(colour.red != colour.green || colour.green != colour.blue, "$what is grey")
        }
    }

    @Test
    fun contrastMatchesKnownValues() {
        assertEquals(21.0, contrast(Color.White, Color.Black), 0.01)
        assertEquals(1.0, contrast(Color.White, Color.White), 0.01)
        // #767676 on white is the classic 4.54:1.
        assertEquals(4.54, contrast(Color(0xFF767676), Color.White), 0.01)
        assertEquals(Color(0xFF808080).red, over(Color(0x80000000), Color.White).red, 0.01f)
    }

    /** A colour of the map, "#RRGGBB". */
    private fun hex(rgb: String) = Color(("FF" + rgb.drop(1)).toLong(16))

    /** `top`, maybe see-through, laid over an opaque `bottom`. */
    private fun over(
        top: Color,
        bottom: Color,
    ): Color {
        val a = top.alpha
        return Color(
            red = top.red * a + bottom.red * (1 - a),
            green = top.green * a + bottom.green * (1 - a),
            blue = top.blue * a + bottom.blue * (1 - a),
        )
    }

    /** WCAG 2 contrast ratio between two opaque colours, from 1 to 21. */
    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        fun channel(c: Float) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

        fun luminance(c: Color) = 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
        val (dark, light) = listOf(luminance(a), luminance(b)).sorted()
        return (light + 0.05) / (dark + 0.05)
    }
}

/** The search pad's keys, the one big text of the panels. */
private const val PAD_SIZE = "Look.BIG * 1.3f"
