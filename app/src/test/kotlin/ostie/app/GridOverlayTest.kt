package ostie.app

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The grid's setting; which lines a view shows is tested in the core (`GridViewTest`). */
class GridOverlayTest {
    @Test
    fun D48_theHiddenGridIsStillHiddenAfterARestart() {
        val dir = Files.createTempDirectory("grid").toFile()
        try {
            assertTrue(GridSetting(dir).shown)
            GridSetting(dir).shown = false
            assertFalse(GridSetting(dir).shown)
            GridSetting(dir).shown = true
            assertTrue(GridSetting(dir).shown)
        } finally {
            dir.deleteRecursively()
        }
    }
}
