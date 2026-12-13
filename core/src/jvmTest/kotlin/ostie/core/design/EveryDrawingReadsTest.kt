package ostie.core.design

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** U5: what the iPhone reads at run time is checked here on the real files of `drawings/`. */
class EveryDrawingReadsTest {
    @Test
    fun everyDrawingOfTheFolderIsReadAndStaysOnItsGrid() {
        val files =
            File("../drawings")
                .walkTopDown()
                .filter { it.extension == "svg" }
                .toList()
        assertTrue(files.size >= 31)
        for (file in files) {
            val paths = Drawing.parse(file.readText())
            assertTrue(paths.isNotEmpty(), file.name)
            for (step in paths.flatMap { it.steps }.filter { it.verb != "Z" }) {
                assertTrue(step.x in 0.0..Drawing.GRID && step.y in 0.0..Drawing.GRID, "${file.name}: $step")
            }
        }
    }

    @Test
    fun everySymbolOfTheAppHasTheNameTheIphoneAsksFor() {
        val ids = ostie.core.PointSymbols.simple + ostie.core.PointSymbols.hunt
        for (id in ids.map { it.id } - ostie.core.PointSymbols.POINT) {
            assertEquals(true, File("../drawings/symbols/sym_${id.replace('-', '_')}.svg").exists(), id)
        }
    }
}
