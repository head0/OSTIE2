package ostie.app

import android.view.InputDevice
import ostie.core.module.BuiltinModules
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MenuTest {
    private fun titles() = menuGroups().map { it.actions }

    @Test
    fun D59_theMenuHasThreeGroupsInOrderWithTheLinesOfD59() {
        val expected =
            listOf(
                listOf(
                    BuiltinModules.RECENTER,
                    BuiltinModules.SEARCH,
                    BuiltinModules.MAP_PANEL,
                    BuiltinModules.NEXT_VIEW,
                    BuiltinModules.CHOOSE_MAP,
                    BuiltinModules.NEXT_MAP,
                ),
                listOf(
                    BuiltinModules.DROP_POINT,
                    BuiltinModules.POINT_SYMBOL,
                    BuiltinModules.NAVIGATE,
                    BuiltinModules.MEASURE,
                    BuiltinModules.MEASURE_PLACE,
                    BuiltinModules.TRACK,
                ),
                listOf(
                    BuiltinModules.GRID,
                    BuiltinModules.NORTH_LOCK,
                    BuiltinModules.POSITION_FORMATS,
                    BuiltinModules.SETTINGS,
                    BuiltinModules.LOCK_SCREEN,
                ),
            )
        assertEquals(expected, titles())
        assertEquals(listOf("Map", "Points and measures", "Settings"), menuGroups().map { english(it.title) })
    }

    @Test
    fun D72_noExpertLineAndTheLockScreenLineForEveryone() {
        assertTrue(BuiltinModules.LOCK_SCREEN in menuActions())
        assertFalse(menuActions().any { it.contains("expert") })
    }

    @Test
    fun I4_theThemeLineLeavesTheMenuForSettings() {
        assertFalse(menuActions().any { it.contains("theme") })
        assertEquals("Settings", english(menuLine(BuiltinModules.SETTINGS, MenuState()).label))
    }

    @Test
    fun D44_everyActionOnAButtonHasItsMenuLine() {
        val onButtons =
            BuiltinModules
                .registry()
                .bindings(isGroup = false)
                .values
                .map { it.id }
        // Only the menu itself has no line of its own.
        assertEquals(emptyList(), onButtons - menuActions().toSet() - BuiltinModules.MENU)
        // Volume − has its line, and says nothing of "coming" any more.
        assertTrue(BuiltinModules.NEXT_VIEW in onButtons)
        assertNull(string("values", "coming_display_modes"))
        assertNull(string("values-fr", "coming_display_modes"))
    }

    @Test
    fun D59_everyLabelFitsOnOneLineInBothLanguagesAndBothStates() {
        for (dir in listOf("values", "values-fr")) {
            for (action in menuActions()) {
                for (state in states()) {
                    val line = menuLine(action, state)
                    val text = string(dir, name(line.label))
                    assertNotNull(text, "$dir $action")
                    val shown = text + (line.state?.let { " " + string(dir, name(it)) } ?: "")
                    assertTrue(
                        shown.length <= MENU_LINE_MAX,
                        "$dir: \"$shown\" is ${shown.length} characters, the line holds $MENU_LINE_MAX",
                    )
                }
            }
            for (group in menuGroups()) {
                val title = string(dir, name(group.title))
                assertNotNull(title, dir)
                assertTrue(title.length <= MENU_LINE_MAX, "$dir: \"$title\"")
            }
        }
    }

    @Test
    fun D59_aSettingShowsItsStateAndKeepsItsLabel() {
        for (action in listOf(BuiltinModules.GRID, BuiltinModules.LOCK_SCREEN, BuiltinModules.NORTH_LOCK)) {
            val on = menuLine(action, MenuState(grid = true, lockScreen = true, northLock = true))
            val off = menuLine(action, MenuState(grid = false, lockScreen = false, northLock = false))
            assertEquals(on.label, off.label, action)
            assertNotNull(on.state, action)
            assertNotNull(off.state, action)
            assertNotEquals(on.state, off.state, action)
            for ((dir, yes, no) in listOf(Triple("values", "on", "off"), Triple("values-fr", "oui", "non"))) {
                assertEquals(yes, string(dir, name(on.state!!)), "$dir $action")
                assertEquals(no, string(dir, name(off.state!!)), "$dir $action")
            }
        }
        // An action that is not a setting has no state.
        assertNull(menuLine(BuiltinModules.SEARCH, MenuState()).state)
    }

    @Test
    fun D59_leftAndRightMoveToTheNeighbouringGroupOnTheSameRow() {
        val groups = menuGroups() // 6, 6, 5 lines: flat indexes 0..5, 6..11, 12..16
        assertEquals(7, menuAcross(groups, 1, +1))
        assertEquals(1, menuAcross(groups, 7, -1))
        assertEquals(11, menuAcross(groups, 5, +1))
        assertEquals(16, menuAcross(groups, 11, +1), "the last row of a shorter group")
        assertEquals(0, menuAcross(groups, 0, -1), "nothing left of the first group")
        assertEquals(15, menuAcross(groups, 15, +1), "nothing right of the last group")
    }

    // --- Gamepad letters (D-59) ---

    @Test
    fun D59_withoutAGamepadNoButtonTextCarriesALetter() {
        assertEquals("My position", withKey("A", "My position", gamepad = false))
        assertEquals("Menu", withKey("START", "Menu", gamepad = false))
        assertEquals("A · My position", withKey("A", "My position", gamepad = true))
    }

    @Test
    fun D59_noScreenWritesALetterByItself() {
        // Every button text goes through keyLabel: a letter written in front of a text by hand would show without a gamepad.
        val letter = Regex(""""(A|B|X|Y|START|SELECT) · """)
        for (file in File("src/main/kotlin/ostie/app").listFiles { f -> f.extension == "kt" }.orEmpty()) {
            assertEquals(null, letter.find(file.readText())?.value, file.name)
        }
    }

    @Test
    fun D59_onlyAGamepadOrAJoystickCountsAsAGamepad() {
        // The phone's own volume keys come from a keyboard-like device: not a gamepad.
        assertFalse(hasGamepad(listOf(InputDevice.SOURCE_KEYBOARD, InputDevice.SOURCE_TOUCHSCREEN)))
        assertFalse(hasGamepad(emptyList()))
        assertTrue(hasGamepad(listOf(InputDevice.SOURCE_KEYBOARD, InputDevice.SOURCE_GAMEPAD)))
        assertTrue(hasGamepad(listOf(InputDevice.SOURCE_KEYBOARD or InputDevice.SOURCE_GAMEPAD)))
        assertTrue(hasGamepad(listOf(InputDevice.SOURCE_JOYSTICK)))
    }

    // --- helpers: the strings are read from the resource files, as the other tests do ---

    private fun states() =
        listOf(
            MenuState(),
            MenuState(
                navigating = true,
                measuring = true,
                tracking = true,
                grid = false,
                lockScreen = true,
            ),
        )

    private fun name(id: Int): String =
        R.string::class.java.fields
            .first { it.getInt(null) == id }
            .name

    private fun english(id: Int) = string("values", name(id))

    private fun string(
        dir: String,
        name: String,
    ): String? {
        val xml = File("src/main/res/$dir/strings.xml").readText()
        return Regex("""<string name="$name">([^<]*)""")
            .find(xml)
            ?.groupValues
            ?.get(1)
            ?.replace("\\'", "'")
            ?.replace("\\\"", "\"")
    }
}
