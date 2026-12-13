package ostie.core.design

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * D-93, pick 6: a colour is a role of `docs/DESIGN.md`, written in `Design.kt` and nowhere else. Fails on a colour
 * typed in an app's sources: a hex colour, `Color(0x…)`, `Color.rgb(…)`, or a named colour of the platform.
 */
class ColoursOnlyInTheCoreTest {
    /** The sources scanned, and whether the scan is on for them. */
    private val roots =
        mapOf(
            "../app/src/main" to true,
            "../ios/OSTIE" to true,
        )

    private val typed =
        listOf(
            Regex("""#[0-9A-Fa-f]{6}(?:[0-9A-Fa-f]{2})?\b"""),
            Regex("""\bColor\(\s*0x"""),
            Regex("""\bColor\.(?:rgb|argb)\("""),
            Regex("""\bColor\.(?:White|Black|Red|Green|Blue|Yellow|Cyan|Magenta|Gray|DarkGray|LightGray)\b"""),
            Regex("""\bColor\.(?:WHITE|BLACK|RED|GREEN|BLUE|YELLOW|CYAN|MAGENTA|GRAY|DKGRAY|LTGRAY)\b"""),
            // Swift: `Color(red:…)`, `UIColor(red:…)`, `Color.white`, `.black`.
            Regex("""\b(?:UI)?Color\(\s*(?:red|white|hue):"""),
            Regex(
                """\b(?:UI)?Color\.(?:white|black|red|green|blue|yellow|orange|pink|purple|gray|cyan|mint|teal|indigo|brown)\b""",
            ),
        )

    /**
     * What may stay: a file name pattern and the text of the line, each with its reason. Kept short: a line here
     * is a colour nobody looked at against the map.
     */
    private val allowed =
        listOf(
            // The drawn icons (`res/drawable/ic_*.xml`) are drawn in white, tinted in code with the theme's ink.
            Regex("""ic_\w+\.xml""") to "Color=\"#FFFFFFFF\"",
            // Red night on the iPhone's own sheets and pickers: a filter that keeps only their red, not a colour drawn.
            Regex("""Position\.swift""") to "colorMultiply(Color(red: 1, green: 0, blue: 0))",
        )

    private val extensions = setOf("kt", "swift", "xml")

    @Test
    fun D93_noColourIsTypedOutsideTheCore() {
        val found =
            roots
                .filterValues { it }
                .keys
                .flatMap { root ->
                    File(root)
                        .walkTopDown()
                        .filter { it.isFile && it.extension in extensions }
                        .flatMap { file -> file.readLines().mapIndexed { i, line -> Triple(file, i + 1, line) } }
                        .filter { (file, _, line) -> typed.any { it.containsMatchIn(line) } && !isAllowed(file, line) }
                        .map { (file, n, line) -> "${file.invariantSeparatorsPath}:$n ${line.trim()}" }
                        .toList()
                }
        assertTrue(
            found.isEmpty(),
            "Colours typed outside `Design.kt`; take them from the core:\n" + found.joinToString("\n"),
        )
    }

    @Test
    fun theScanFindsWhatItLooksFor() {
        val lines =
            listOf(
                "val a = Color(0xFF14181B)",
                """it.addLine(ID, "#1E6FD9", 3f)""",
                "fill(Color.rgb(229, 72, 77))",
                "drawLine(Color.Black, a, b)",
                "stroke(Color.WHITE, 2f)",
                ".foregroundStyle(Color(red: 0.9, green: 0.2, blue: 0.1))",
                ".fill(Color.white)",
            )
        for (line in lines) assertTrue(typed.any { it.containsMatchIn(line) }, line)
        for (line in listOf("Color.Transparent", "Look.palette.ink", "colourHex(d.colour)", "// issue #123")) {
            assertTrue(typed.none { it.containsMatchIn(line) }, line)
        }
    }

    private fun isAllowed(
        file: File,
        line: String,
    ) = allowed.any { (name, text) -> name.matches(file.name) && text in line }
}
