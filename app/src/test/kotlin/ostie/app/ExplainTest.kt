package ostie.app

import ostie.core.app.Explain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The screen that explains the app (D-114) covers what the app really has: its wheel, menus and settings. */
class ExplainTest {
    private val covered = Explain.covered

    @Test
    fun everyActionOfTheWheelHasItsSection() {
        val missing = WheelAction.entries.filter { "wheel.${it.name}" !in covered }
        assertTrue(missing.isEmpty(), "No section explains: $missing")
        assertEquals(WheelAction.entries.size, covered.count { it.startsWith("wheel.") })
    }

    @Test
    fun everyLineOfTheShortMenuHasItsSection() {
        val missing = ShortMenuLine.entries.filter { "menu.${it.name}" !in covered }
        assertTrue(missing.isEmpty(), "No section explains: $missing")
    }

    @Test
    fun everyLineOfAllActionsHasItsSection() {
        val missing = menuActions().filter { it !in covered }
        assertTrue(missing.isEmpty(), "No section explains: $missing")
    }

    @Test
    fun everyLineOfSettingsHasItsSection() {
        val missing = settingLines().filter { "settings.${it::class.simpleName}" !in covered }
        assertTrue(missing.isEmpty(), "No section explains: $missing")
    }

    @Test
    fun theScreenIsAlsoALineOfSettings() {
        assertTrue(SettingLine.Explain in settingLines())
    }
}
