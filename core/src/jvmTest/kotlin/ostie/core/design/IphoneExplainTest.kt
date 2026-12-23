package ostie.core.design

import ostie.core.app.Explain
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** The screen that explains the app (G1) cannot fall behind the iPhone: each line of its short menu and Settings is covered. */
class IphoneExplainTest {
    private val menu = File("../ios/OSTIE/Menu.swift").readText()

    // The iPhone's line (its words' key) and the id the core's sections cover it under.
    private val shortMenu =
        mapOf(
            "missions" to "menu.MISSIONS",
            "my_things" to "menu.MY_THINGS",
            "send_paste" to "menu.SEND_PASTE",
            "my_maps" to "menu.MY_MAPS",
            "settings" to "menu.SETTINGS",
            "all_actions" to "menu.ALL_ACTIONS",
        )
    private val settings =
        mapOf(
            "menu_theme" to "settings.ThemeLine",
            "position_format" to "settings.Format",
            "angles" to "settings.Angles",
            "menu_grid" to "settings.Grid",
            "shown_on_map" to "settings.Shown",
            "ios_screen" to "settings.OverLock", // its Screen line, as Android's Over lock screen
            "on_the_map" to "navigation.settings", // the heading over Grid and Position, sun and moon
            "about" to "settings.About",
            "how_ostie_works" to "settings.Explain",
        )

    private fun check(
        keys: Set<String>,
        known: Map<String, String>,
        what: String,
    ) {
        val unknown = keys.filter { it !in known }
        assertTrue(unknown.isEmpty(), "$what has lines this test does not know, add them with their id: $unknown")
        val missing = known.filterKeys { it in keys }.values.filter { it !in Explain.covered }
        assertTrue(missing.isEmpty(), "No section explains: $missing")
    }

    @Test
    fun everyLineOfTheShortMenuHasItsSection() {
        val block = menu.substringAfter("// While a mission is followed").substringBefore("/// Android's *All actions*")
        check(
            Regex("""line\(tr\("(\w+)"""").findAll(block).map { it.groupValues[1] }.toSet(),
            shortMenu,
            "the short menu",
        )
    }

    @Test
    fun everyLineOfSettingsHasItsSection() {
        val block = menu.substringAfter("private func settings(").substringBefore("/// \"Build")
        // `section(...)` titles and the lines of the choices (`ForEach`) are the groups of the lines below, not lines.
        val lines = Regex("""line\(tr\("(\w+)"""").findAll(block).map { it.groupValues[1] }.toSet()
        val groups = Regex("""section\(tr\("(\w+)"""").findAll(block).map { it.groupValues[1] }.toSet()
        check(lines + groups, settings, "Settings")
    }
}
