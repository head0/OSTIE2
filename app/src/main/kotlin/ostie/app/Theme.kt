package ostie.app

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import ostie.core.design.Design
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

/** The colours of one theme, mapped to Compose from the core's roles (`Design.kt`, `docs/DESIGN.md`). */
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
    with(Design.panels(theme.map)) {
        Palette(
            panel = Color(panel),
            raised = Color(raised),
            button = Color(panel),
            ink = Color(ink),
            muted = Color(muted),
            line = Color(line),
            accent = Color(accent),
            accentInk = Color(accentInk),
            selected = Color(selected),
            error = Color(error),
            mapFilter = Color(mapFilter),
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
