package ostie.app

import ostie.core.PointSymbols
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * U5: one set of one-colour drawings in `drawings/`, read by both phones. Android makes its drawables from them at
 * build time (`app/build.gradle.kts`, task `drawables`), so it has no copy of its own to drift.
 */
class DrawingsTest {
    private val drawings = File("../drawings")

    private fun svg(dir: String) =
        File(drawings, dir).listFiles { f -> f.extension == "svg" }.orEmpty().sortedBy {
            it.name
        }

    @Test
    fun U5_everySymbolOfTheCoreHasItsDrawingAndAndroidDrawsIt() {
        val ids = PointSymbols.all.map { it.id }.filter { it != PointSymbols.POINT && !it.startsWith("nato.") }
        assertEquals(16, ids.size)
        val files = svg("symbols").map { it.nameWithoutExtension }
        assertEquals(ids.map { "sym_" + it.replace('-', '_') }.sorted(), files.sorted())
        val code = File("src/main/kotlin/ostie/app/SymbolIcons.kt").readText()
        for (id in ids) assertTrue("\"$id\" to R.drawable.sym_${id.replace('-', '_')}" in code, id)
    }

    @Test
    fun U5_theSeventeenIconsAreDrawingsAndNoCopyIsLeftInTheResources() {
        assertEquals(17, svg("icons").size)
        assertTrue(File("src/main/res/drawable").listFiles().isNullOrEmpty())
    }

    @Test
    fun U5_everyDrawingKeepsTheMockUpsRules() {
        for (file in svg("icons") + svg("symbols")) {
            val root =
                DocumentBuilderFactory
                    .newInstance()
                    .newDocumentBuilder()
                    .parse(file)
                    .documentElement
            assertEquals("0 0 24 24", root.getAttribute("viewBox"), file.name)
            assertEquals("2", root.getAttribute("stroke-width"), file.name)
            assertEquals("round", root.getAttribute("stroke-linecap"), file.name)
            assertEquals("#000", root.getAttribute("stroke"), file.name)
            val children = root.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i)
                if (node is org.w3c.dom.Element) {
                    // Only paths, in one colour: what the build turns into a drawable and the iPhone into a shape.
                    assertEquals("path", node.tagName, file.name)
                    assertTrue(node.getAttribute("fill") in setOf("", "#000"), file.name)
                    assertTrue(node.getAttribute("stroke") in setOf("", "none"), file.name)
                }
            }
        }
    }
}
