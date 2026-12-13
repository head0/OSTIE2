package ostie.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ostie.core.app.colourHex
import ostie.core.app.formatSurface
import ostie.core.design.Size as Dimension

/**
 * The drawing panel (block L1): short, so that in portrait the crosshair stays in sight above it. One
 * large *Add a point here*, then Undo, Colour and Done; what is drawn so far is measured on its top line.
 */
@Composable
fun DrawPanel(
    draw: DrawController,
    modifier: Modifier = Modifier,
) {
    val d = draw.state ?: return
    val text = TextStyle(color = Look.TEXT, fontSize = Look.LINE, fontFeatureSettings = Look.DIGITS)
    val muted = text.copy(color = Look.MUTED, fontSize = Look.SMALL)
    Column(modifier.background(Look.SHEET, Look.CORNERS)) {
        Header(
            stringResource(if (d.area) R.string.wheel_area else R.string.wheel_line),
            back = null,
            onClose = draw::finish,
        )
        val measured =
            listOfNotNull(
                stringResource(R.string.draw_points, d.points.size),
                d.surface.takeIf { d.area && it > 0 }?.let(::formatSurface),
                d.length.takeIf { it > 0 }?.let(::formatLength),
            ).joinToString(" · ")
        BasicText(
            measured,
            style = text,
            modifier =
                Modifier.padding(
                    start = Dimension.PANEL_PADDING.dp,
                    end = Dimension.PANEL_PADDING.dp,
                    top = 8.dp,
                ),
        )
        if (!d.enough) {
            BasicText(
                stringResource(if (d.area) R.string.draw_area_needs else R.string.draw_line_needs),
                style = muted,
                modifier = Modifier.padding(horizontal = Dimension.PANEL_PADDING.dp),
            )
        }
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row { DrawKey(DrawButton.ADD, d, draw, Modifier.height(Dimension.DRAW_MAIN_KEY.dp)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DrawKey(DrawButton.UNDO, d, draw)
                DrawKey(DrawButton.COLOUR, d, draw)
                DrawKey(DrawButton.DONE, d, draw)
            }
        }
    }
}

@Composable
private fun RowScope.DrawKey(
    button: DrawButton,
    d: Drawing,
    draw: DrawController,
    modifier: Modifier = Modifier.height(Dimension.DRAW_KEY.dp),
) {
    val dim = button == DrawButton.DONE && !d.enough || button == DrawButton.UNDO && d.points.isEmpty()
    Box(
        modifier
            .weight(1f)
            .background(if (button == d.selected) Look.SELECTED else Look.RAISED, Look.CORNERS)
            .clickable { draw.press(button) },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (button == DrawButton.COLOUR) {
                // The colour itself, filtered like the map at night so that red night stays red.
                Box(
                    Modifier
                        .size(20.dp)
                        .likeTheMap()
                        .background(Color(android.graphics.Color.parseColor(colourHex(d.colour))), CircleShape),
                )
            }
            BasicText(
                if (button ==
                    DrawButton.COLOUR
                ) {
                    stringResource(colourLabel(d.colour))
                } else {
                    stringResource(button.label)
                },
                style =
                    TextStyle(
                        color = if (dim) Look.MUTED else Look.TEXT,
                        fontSize = Look.LINE,
                        fontWeight = FontWeight.Bold,
                    ),
                maxLines = 1,
            )
        }
    }
}
