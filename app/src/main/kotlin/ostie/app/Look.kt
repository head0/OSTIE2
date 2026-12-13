package ostie.app

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ostie.core.design.Design
import ostie.core.design.Size
import ostie.core.design.TextSize

/**
 * The one look of the app's panels (D-59, point 5): dark grey, white text, the same corners. The panels on
 * the map are the reference (D-58); the menu and the panels that open over the map take the same black,
 * opaque, so that a page of text stays readable over a photo in the sun. `OneLookTest` checks it.
 * Since block I1 the colours are those of the theme chosen (D-73, D-74): changing [palette] redraws
 * every panel in the new theme, the ones not yet redrawn in the *Instrument* look included.
 */
internal object Look {
    var palette by mutableStateOf(palette(Theme.DAY))

    /** The theme of [palette]: what the drawings on the map take their colours from (D-77). */
    val theme get() = Theme.entries.first { palette(it) == palette }

    /** The panels and buttons on the map: position, navigation, measure. */
    val PANEL get() = palette.panel

    /** The menu and the search, position formats, symbols and maps panels. */
    val SHEET get() = palette.panel

    val TEXT get() = palette.ink

    /** Secondary text, and the titles of the panels. */
    val MUTED get() = palette.muted

    /**
     * Text and icons on the line, key or button the keys are on, which is inverted over its whole width: its ground is
     * `ink` (the red of *Delete* for what destroys), its text the panel's colour (`docs/DESIGN.md`, *States*, D-93).
     */
    val INVERTED get() = palette.panel

    /** The main button of a panel: `accent` ground, `accentInk` text. */
    val ACCENT_INK get() = palette.accentInk

    /** The other buttons, the fields to type in, and the groups of the menu. */
    val RAISED get() = palette.raised

    val ERROR get() = palette.error

    /** The edge of the readouts and of the headings of the Maps screen. */
    val ACCENT get() = palette.accent

    val CORNERS = RoundedCornerShape(Size.CORNER.dp)

    /** The readout panel of the map: square on the side of its accent edge. */
    val READOUT_SHAPE =
        RoundedCornerShape(
            topStart = Size.READOUT_EDGE_CORNER.dp,
            bottomStart = Size.READOUT_EDGE_CORNER.dp,
            topEnd = Size.READOUT_CORNER.dp,
            bottomEnd = Size.READOUT_CORNER.dp,
        )

    /** Over the map while the wheel is open, dark enough for the wheel to stand out (D-76); touching it closes the wheel. */
    val VEIL = Color(Design.VEIL)

    /** The big line of the readout panel: the position (block I1). */
    val BIG = TextSize.BIG.sp

    /** The digits of every panel keep one width, so that a changing figure does not shift (D-76). */
    const val DIGITS = "tnum"

    /** The two sizes of the menu and the panels: lines, buttons and fields; titles and secondary text. */
    val LINE = TextSize.LINE.sp
    val SMALL = TextSize.SMALL.sp

    /** The panels on the map keep their sizes (D-58): their text, their big figures, the map buttons. */
    val READOUT = TextSize.READOUT.sp
    val FIGURE = TextSize.FIGURE.sp

    /** The terrain profile of the measure panel: the ground, the line of sight clear or blocked. */
    val GROUND get() = palette.ink.copy(alpha = Design.GROUND_ALPHA)

    // In red night every light is red (D-74): the profile's two colours become the theme's two reds.
    private val red get() = palette == palette(Theme.RED_NIGHT)
    val SIGHT_CLEAR get() = if (red) palette.ink else Color(Design.SIGHT_CLEAR)
    val SIGHT_BLOCKED get() = if (red) palette.muted else Color(Design.SIGHT_BLOCKED)
}

/**
 * A point symbol in a panel gets the map's night filter, on its own pixels only: in red night a white disc or a
 * blue drop would be the one light that is not red (D-74).
 */
internal fun Modifier.likeTheMap() =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        drawRect(Look.palette.mapFilter, blendMode = BlendMode.SrcAtop)
    }

/** The colour of the icons inside a line: the panel's colour while the line is inverted, `Look.TEXT` otherwise. */
internal val LocalInk = staticCompositionLocalOf<Color?> { null }

/** Whatever is touched is at least 48 wide and high, in one place (rule 4, audit 6). */
internal fun Modifier.touchable() = sizeIn(minWidth = Size.BUTTON.dp, minHeight = Size.BUTTON.dp)

/** The value chosen in a set (a tab, a view, a theme): an accent outline; its label stays bold. */
internal fun Modifier.chosen(on: Boolean) = if (on) border(Size.OUTLINE.dp, Look.ACCENT, Look.CORNERS) else this

/** A button that cannot act now: the whole button at 35 %, not a fainter label. */
internal fun Modifier.canAct(can: Boolean) = if (can) this else alpha(Design.DISABLED_ALPHA)
