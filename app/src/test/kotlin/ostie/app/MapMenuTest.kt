package ostie.app

import android.view.KeyEvent
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** U1: the Maps screen's words and keys; its lines, headings and buttons are tested in the core (`MapChooserTest`). */
class MapMenuTest {
    @Test
    fun U1_theTitlesAreWrittenInBothLanguages() {
        for (dir in listOf("values", "values-fr")) {
            for (id in listOf(
                R.string.choose_map_title,
                R.string.download,
                R.string.maps_official,
                R.string.maps_own,
                R.string.maps_sources,
            )) {
                assertNotNull(textOf(id, dir), dir)
            }
        }
    }

    @Test
    fun U1_backLeavesTheAddSourceScreen_theOtherKeysBelongToTheText() {
        assertFalse(belongsToText(KeyEvent.KEYCODE_BACK))
        assertFalse(belongsToText(KeyEvent.KEYCODE_BUTTON_B))
        assertFalse(belongsToText(KeyEvent.KEYCODE_BUTTON_A))
        assertTrue(belongsToText(KeyEvent.KEYCODE_DPAD_LEFT))
    }
}
