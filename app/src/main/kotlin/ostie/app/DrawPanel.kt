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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ostie.core.app.colourHex
import ostie.core.app.formatSurface
import ostie.core.grid.AngleUnit
import ostie.core.map.MapNight
import ostie.core.design.Size as Dimension

/**
 * The drawing panel (block L1): short, so that in portrait the crosshair stays in sight above it. One
 * large *Add a point here*, then Undo, Colour and Done; what is drawn so far is measured on its top line.
 */
@Composable
fun DrawPanel(
    draw: DrawController,
    angles: AngleUnit,
    modifier: Modifier = Modifier,
) {
    val d = draw.state ?: return
    val text = TextStyle(color = Look.TEXT, fontSize = Look.LINE, fontFeatureSettings = Look.DIGITS)
    val muted = text.copy(color = Look.MUTED, fontSize = Look.SMALL)
    Column(modifier.background(Look.SHEET, Look.CORNERS)) {
        Header(
            stringResource(
                when {
                    d.title != null -> d.title
                    d.moveOf != null -> R.string.move_point
                    d.edit != null -> R.string.edit_points
                    d.sector -> R.string.sector
                    d.area -> R.string.wheel_area
                    else -> R.string.wheel_line
                },
            ),
            back = null,
            onClose = draw::finish,
        )
        if (d.moveOf != null) return@Column MoveSteps(d, draw, text)
        if (d.sector) return@Column SectorSteps(d, draw, angles, text)
        // How many points, then what it measures with each value named (audit 7).
        val measured =
            listOfNotNull(
                pluralStringResource(R.plurals.n_points, d.points.size, d.points.size),
                measures(
                    d.surface.takeIf { d.area && it > 0 }?.let(::formatSurface),
                    d.length.takeIf { it > 0 }?.let(::formatDistance),
                ),
            ).joinToString("\n")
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
                // F9: the colour stays as it is; the point chosen can be deleted instead.
                if (d.edit != null) DrawKey(DrawButton.DELETE, d, draw)
                DrawKey(DrawButton.UNDO, d, draw)
                if (d.edit == null) DrawKey(DrawButton.COLOUR, d, draw)
                DrawKey(DrawButton.DONE, d, draw)
            }
        }
    }
}

/** F9: what the main key does at the crosshair now. */
@androidx.annotation.StringRes
private fun editMain(d: Drawing): Int {
    val e = d.edit ?: return R.string.draw_add
    return when {
        e.held != null -> R.string.move_point_here
        d.chosen != null -> R.string.edit_take
        d.side != null -> R.string.draw_add
        e.canAppend -> R.string.edit_go_on
        else -> R.string.edit_aim
    }
}

/**
 * F4 (D-98): which edge comes next, where the crosshair is from the point, and, said plainly where the sector is set,
 * that it is a drawing and nothing more (ADR 0009, section 3).
 */
@Composable
private fun SectorSteps(
    d: Drawing,
    draw: DrawController,
    angles: AngleUnit,
    text: TextStyle,
) {
    val lines =
        listOfNotNull(
            stringResource(if (d.points.isEmpty()) R.string.sector_first_edge else R.string.sector_second_edge),
            // On the stand itself a bearing means nothing.
            d.aim?.takeIf { it.first >= 1 }?.let { (meters, bearing) ->
                stringResource(R.string.sector_aim, formatDistance(meters), angles.format(bearing))
            },
        )
    BasicText(
        lines.joinToString("\n"),
        style = text,
        modifier = Modifier.padding(start = Dimension.PANEL_PADDING.dp, end = Dimension.PANEL_PADDING.dp, top = 8.dp),
    )
    BasicText(
        stringResource(R.string.sector_not_safety),
        style = text.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.padding(start = Dimension.PANEL_PADDING.dp, end = Dimension.PANEL_PADDING.dp, top = 6.dp),
    )
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DrawKey(DrawButton.ADD, d, draw, Modifier.height(Dimension.DRAW_MAIN_KEY.dp))
            DrawKey(DrawButton.FLIP, d, draw, Modifier.height(Dimension.DRAW_MAIN_KEY.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DrawKey(DrawButton.UNDO, d, draw)
            DrawKey(DrawButton.COLOUR, d, draw)
            DrawKey(DrawButton.DONE, d, draw)
        }
    }
}

/** Where the point goes: one main key to put it at the crosshair, and Cancel. */
@Composable
private fun MoveSteps(
    d: Drawing,
    draw: DrawController,
    text: TextStyle,
) {
    BasicText(
        stringResource(R.string.move_point_step),
        style = text,
        modifier = Modifier.padding(start = Dimension.PANEL_PADDING.dp, end = Dimension.PANEL_PADDING.dp, top = 8.dp),
    )
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row { DrawKey(DrawButton.ADD, d, draw, Modifier.height(Dimension.DRAW_MAIN_KEY.dp)) }
        Row { DrawKey(DrawButton.DONE, d, draw) }
    }
}

@Composable
private fun RowScope.DrawKey(
    button: DrawButton,
    d: Drawing,
    draw: DrawController,
    modifier: Modifier = Modifier.height(Dimension.DRAW_KEY.dp),
) {
    val e = d.edit
    val dim =
        if (e != null) {
            button == DrawButton.UNDO &&
                !e.canUndo ||
                button == DrawButton.DELETE &&
                (d.chosen == null || e.held != null) ||
                button == DrawButton.ADD &&
                editMain(d) == R.string.edit_aim
        } else {
            button == DrawButton.DONE &&
                !d.enough &&
                !d.sector &&
                d.moveOf == null ||
                button == DrawButton.UNDO &&
                d.points.isEmpty()
        }
    // The key the keys are on is inverted; else *Add a point here* is the main key, on the accent.
    val onKeys = button == d.selected
    val main = button == DrawButton.ADD && !onKeys
    val ink =
        when {
            onKeys -> Look.INVERTED
            main -> Look.ACCENT_INK
            else -> Look.TEXT
        }
    Box(
        modifier
            .weight(1f)
            .canAct(!dim)
            .background(
                when {
                    onKeys -> Look.TEXT
                    main -> Look.ACCENT
                    else -> Look.RAISED
                },
                Look.CORNERS,
            ).clickable { draw.press(button) },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (button == DrawButton.COLOUR && !d.sector) {
                // The colour itself, in the night colours of the map, as the line will be drawn on it.
                val drawn = MapNight.overlay(colourHex(d.colour), Look.theme.map)
                Box(Modifier.size(20.dp).background(Color(android.graphics.Color.parseColor(drawn)), CircleShape))
            }
            BasicText(
                when {
                    d.moveOf != null && button == DrawButton.ADD -> stringResource(R.string.move_point_here)
                    d.edit != null && button == DrawButton.ADD -> stringResource(editMain(d))
                    d.moveOf != null && button == DrawButton.DONE -> stringResource(R.string.sector_cancel)
                    // F4: the same four keys set a sector, with their own words.
                    d.sector && button == DrawButton.ADD -> stringResource(R.string.sector_set_edge)
                    d.sector && button == DrawButton.COLOUR -> stringResource(R.string.sector_none)
                    d.sector && button == DrawButton.DONE -> stringResource(R.string.sector_cancel)
                    button == DrawButton.COLOUR -> stringResource(colourLabel(d.colour))
                    else -> stringResource(button.label)
                },
                style =
                    TextStyle(
                        color = ink,
                        fontSize = Look.LINE,
                        fontWeight = FontWeight.Bold,
                    ),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}
