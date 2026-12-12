package ostie.app

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import ostie.core.map.MapTheme
import java.io.File

/** The three themes of the *Instrument* look (D-73, D-74), in the order the menu line goes through them. */
enum class Theme(
    @StringRes val label: Int,
) {
    DAY(R.string.theme_day),
    NIGHT(R.string.theme_night),
    RED_NIGHT(R.string.theme_red_night),
    ;

    fun next(): Theme = entries[(ordinal + 1) % entries.size]

    /** The same theme for the map style built by the core. */
    val map: MapTheme get() = MapTheme.valueOf(name)
}

/** The colours of one theme, from the mock-up (`docs/mockup/index.html`, *Instrument* style). */
data class Palette(
    val panel: Color,
    /** Raised parts of a panel: other buttons, fields, the groups of the menu. */
    val raised: Color,
    val button: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    /** The Actions button, the chosen action of the wheel, the edge of the readouts. */
    val accent: Color,
    val accentInk: Color,
    val selected: Color,
    val error: Color,
    /** Laid over the whole map: nothing by day, darker at night, red in red night. */
    val mapFilter: Color,
)

fun palette(theme: Theme): Palette =
    when (theme) {
        Theme.DAY ->
            Palette(
                panel = Color(0xFF14181B),
                raised = Color(0xFF232A2F),
                button = Color(0xFF14181B),
                ink = Color(0xFFF4F1E8),
                muted = Color(0xFFDAD6CC),
                line = Color(0xFF374047),
                accent = Color(0xFFFF7A1A),
                accentInk = Color(0xFF14181B),
                // A grey: no colour of the map can be taken for it (D-59).
                selected = Color(0x40FFFFFF),
                error = Color(0xFFFFB4AB),
                mapFilter = Color.Transparent,
            )
        Theme.NIGHT ->
            Palette(
                panel = Color(0xFF0A0C0D),
                raised = Color(0xFF15191C),
                button = Color(0xFF0A0C0D),
                ink = Color(0xFFC9C4B6),
                muted = Color(0xFF959184),
                line = Color(0xFF272D32),
                accent = Color(0xFFB9590C),
                accentInk = Color(0xFF0A0C0D),
                selected = Color(0x33C9C4B6),
                error = Color(0xFFD9958D),
                // shortcut: the map is only darkened; a true night map (inverted, as in the mock-up) needs
                // night colours in the map style or a colour filter on the map view, to measure on the S7.
                mapFilter = Color(0x8C000000),
            )
        Theme.RED_NIGHT ->
            Palette(
                panel = Color(0xFF000000),
                raised = Color(0xFF1C0403),
                button = Color(0xFF000000),
                ink = Color(0xFFE3251B),
                muted = Color(0xFFA11C14),
                line = Color(0xFF4D0D09),
                accent = Color(0xFFE3251B),
                accentInk = Color(0xFF000000),
                selected = Color(0xFF4D0D09),
                error = Color(0xFFE3251B),
                // shortcut: a dark red veil, not a red filter: the map keeps a little of its own colours under it.
                mapFilter = Color(0xC4500000),
            )
    }

/** The theme chosen, day until changed, kept after a restart like the other settings. */
class ThemeSetting(
    dir: File,
) {
    private val file = File(dir, "theme")

    var theme: Theme =
        file
            .takeIf { it.exists() }
            ?.readText()
            ?.trim()
            ?.let { name -> Theme.entries.firstOrNull { it.name == name } } ?: Theme.DAY
        set(value) {
            file.writeText(value.name)
            field = value
        }
}
