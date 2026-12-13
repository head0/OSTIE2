package ostie.app

import androidx.compose.ui.graphics.Color
import java.nio.file.Files
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** D-73, D-74: the *Instrument* look in three themes, chosen by the user and kept. */
class ThemeTest {
    @Test
    fun theThemeLineGoesDayNightRedNightAndBack() {
        assertEquals(Theme.NIGHT, Theme.DAY.next())
        assertEquals(Theme.RED_NIGHT, Theme.NIGHT.next())
        assertEquals(Theme.DAY, Theme.RED_NIGHT.next())
    }

    @Test
    fun theThemeIsDayAtFirstAndKeptAfterARestart() {
        val dir = Files.createTempDirectory("theme").toFile()
        assertEquals(Theme.DAY, ThemeSetting(dir).theme)
        ThemeSetting(dir).theme = Theme.RED_NIGHT
        assertEquals(Theme.RED_NIGHT, ThemeSetting(dir).theme)
        // A file this version cannot read gives the day theme, not a crash.
        dir.resolve("theme").writeText("SEPIA")
        assertEquals(Theme.DAY, ThemeSetting(dir).theme)
    }

    @Test
    fun textAndButtonsCanBeReadInEveryTheme() {
        for (theme in Theme.entries) {
            val p = palette(theme)
            assertTrue(contrast(p.ink, p.panel) >= 4.5, "$theme: text on a panel")
            assertTrue(contrast(p.ink, p.button) >= 4.5, "$theme: text on a button")
            // The accent fills the Actions button and the chosen action, whose icon and text are large.
            assertTrue(contrast(p.accentInk, p.accent) >= 3.0, "$theme: on the accent")
        }
    }

    @Test
    fun redNightGivesOffRedLightOnly() {
        val p = palette(Theme.RED_NIGHT)
        for (c in listOf(p.panel, p.button, p.ink, p.muted, p.accent, p.accentInk, p.line, p.error, p.mapFilter)) {
            assertTrue(c.green <= c.red / 4 && c.blue <= c.red / 4, "$c is not red")
        }
    }

    @Test
    fun theNightThemesDimTheMapAndTheDayOneLeavesIt() {
        assertEquals(0f, palette(Theme.DAY).mapFilter.alpha)
        assertTrue(palette(Theme.NIGHT).mapFilter.alpha > 0f)
        assertTrue(palette(Theme.RED_NIGHT).mapFilter.alpha > palette(Theme.NIGHT).mapFilter.alpha)
    }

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
