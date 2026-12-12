package ostie.app

import android.view.KeyEvent
import ostie.core.module.BuiltinModules
import ostie.core.module.Button
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The app works fully on a phone with no volume keys: nothing is done with a volume key only. */
class VolumeKeysTest {
    private val volume = listOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN)

    @Test
    fun onTheMapEveryVolumeActionHasALineInTheMenu() {
        val bound = BuiltinModules.registry().bindings(isGroup = false)
        val short = listOf(Button.VOLUME_UP, Button.VOLUME_DOWN).map { bound.getValue(it).id }
        // Held: Volume + opens the wheel (the Actions button), Volume − the Map panel (MainActivity.onKeyLongPress).
        for (action in short + BuiltinModules.MAP_PANEL) assertTrue(action in menuActions(), action)
    }

    @Test
    fun inTheWheelAndTheListsAVolumeKeyOnlyDoesWhatAnArrowDoes() {
        val arrows =
            listOf(
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT,
            )
        for (key in volume) {
            assertTrue(listKey(key) in arrows.map(::listKey), "list $key")
            // In the wheel the volume keys go round, one action at a time: any of them is one touch away.
            for (from in WheelAction.entries.indices) assertTrue(wheelKey(key, from) is WheelKey.Select, "wheel $key")
        }
    }

    @Test
    fun whileDrawingEveryButtonTheVolumeKeysWalkIsOnScreen() {
        // The arrows move the map there, so the volume keys walk the buttons: each one is also a touch button.
        val panel = File("src/main/kotlin/ostie/app/DrawPanel.kt").readText()
        for (button in DrawButton.entries) assertTrue("DrawKey(DrawButton.${button.name}," in panel, button.name)
    }

    @Test
    fun everyOtherScreenHandlesAVolumeKeyBesideAnArrow() {
        // A `when` branch with a volume key and no arrow is an action that a phone without the keys may lose.
        // The branches listed here are the ones the tests above cover.
        val alone =
            File("src/main/kotlin/ostie/app")
                .listFiles { f -> f.extension == "kt" && f.name != "KeyMapping.kt" }
                .orEmpty()
                .flatMap { file ->
                    file
                        .readLines()
                        .filter { "KEYCODE_VOLUME_" in it && "->" in it && "KEYCODE_DPAD_" !in it }
                        .map { "${file.name}: ${it.trim()}" }
                }
        assertEquals(
            listOf(
                "Drawing.kt: KeyEvent.KEYCODE_VOLUME_UP -> select(d, -1)",
                "Drawing.kt: KeyEvent.KEYCODE_VOLUME_DOWN -> select(d, 1)",
                "MainActivity.kt: KeyEvent.KEYCODE_VOLUME_UP -> {",
                "MainActivity.kt: KeyEvent.KEYCODE_VOLUME_DOWN -> {",
                "MainActivity.kt: KeyEvent.KEYCODE_VOLUME_UP -> if (volumeUp(longPress = true) == VolumeUp.OPEN_WHEEL) openWheel(keys = true)",
                "MainActivity.kt: KeyEvent.KEYCODE_VOLUME_DOWN -> openLayers()",
                "Wheel.kt: KeyEvent.KEYCODE_VOLUME_UP -> WheelKey.Select((selected + count - 1) % count)",
                "Wheel.kt: KeyEvent.KEYCODE_VOLUME_DOWN -> WheelKey.Select((selected + 1) % count)",
            ),
            alone.sortedBy { it.substringBefore(':') },
        )
    }
}
