package ostie.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ostie.core.app.Walking
import ostie.core.grid.AngleUnit

/**
 * The banner of a mission being followed (F6a, D-113, `docs/DESIGN-missions.md` 6 and 7): the *Go there* banner with
 * the kind of the way, the next point, what is left, the time back and the latest time to turn back. Its small arrow
 * on the side tucks it to the edge of the screen and brings it back. Touching the banner opens the mission.
 * [arrowDegrees] is where the way goes, clockwise from the top of the screen; `null` without a compass.
 */
@Composable
fun FollowBanner(
    info: FollowInfo,
    arrowDegrees: Float?,
    angles: AngleUnit,
    tucked: Boolean,
    onTuck: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = TextStyle(color = Look.TEXT, fontSize = Look.READOUT, fontFeatureSettings = Look.DIGITS)
    val tab = stringResource(if (tucked) R.string.follow_untuck else R.string.follow_tuck)
    // The one alarm of the block must show even tucked: the tab turns red while off the way or past the time limit.
    val alarm = info.off || (info.turnBackAt?.let { System.currentTimeMillis() > it } == true)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (!tucked) {
            Row(
                Modifier
                    .background(Look.PANEL, Look.CORNERS)
                    .clickable(onClick = onOpen)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .width(BANNER_WIDTH),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (info.fix && arrowDegrees != null) FollowArrow(arrowDegrees, info.off)
                Column {
                    val title = stringResource(kindOf(info.kind))
                    when {
                        !info.fix -> BasicText(stringResource(R.string.waiting_gps), style = style)
                        info.off ->
                            BasicText(
                                stringResource(R.string.follow_off, formatDistance(info.offMetres)),
                                style = style.copy(color = Look.ERROR, fontWeight = FontWeight.Bold),
                            )
                        info.arrived -> BasicText(stringResource(R.string.follow_arrived), style = style)
                        else ->
                            BasicText(
                                "$title · ${info.bearing?.let { angles.format(it) }.orEmpty()}",
                                style = style.copy(fontSize = Look.FIGURE, fontWeight = FontWeight.Bold),
                            )
                    }
                    if (info.fix && !info.off && !info.arrived) {
                        if (info.reversed) BasicText(stringResource(R.string.follow_reversed), style = style)
                        Details(info, style)
                    }
                }
            }
        }
        // The small arrow on its side: tucked, it is all that is left, at the edge.
        Box(
            Modifier
                .size(width = 28.dp, height = 48.dp)
                .background(Look.PANEL, Look.CORNERS)
                .clickable(onClick = onTuck)
                .semantics { contentDescription = tab },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(12.dp)) {
                val w = size.width
                val h = size.height
                // Points left to tuck the banner away, right to bring it back.
                val path =
                    Path().apply {
                        if (tucked) {
                            moveTo(0f, 0f)
                            lineTo(w, h / 2)
                            lineTo(0f, h)
                        } else {
                            moveTo(w, 0f)
                            lineTo(0f, h / 2)
                            lineTo(w, h)
                        }
                        close()
                    }
                drawPath(path, if (alarm) Look.ERROR else Look.TEXT)
            }
        }
    }
}

@Composable
private fun Details(
    info: FollowInfo,
    style: TextStyle,
) {
    if (info.nextMetres != null) {
        val name = info.nextName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.follow_next_point)
        BasicText(stringResource(R.string.follow_next, name, formatDistance(info.nextMetres)), style = style)
    }
    val left = formatDistance(info.leftMetres)
    BasicText(
        info.leftMinutes?.let { stringResource(R.string.follow_left, left, Walking.text(it)) }
            ?: stringResource(R.string.follow_left_no_time, left),
        style = style,
    )
    if (info.backAt != null && info.darkAt != null) {
        BasicText(stringResource(R.string.follow_back, clockOf(info.backAt), clockOf(info.darkAt)), style = style)
    }
    info.turnBackAt?.let {
        val late = System.currentTimeMillis() > it
        val words =
            when {
                info.turnBackAtEnd && late -> R.string.follow_leave_end_late
                info.turnBackAtEnd -> R.string.follow_leave_end_by
                late -> R.string.follow_turn_back_late
                else -> R.string.follow_turn_back_by
            }
        BasicText(
            stringResource(words, clockOf(it)),
            style = if (late) style.copy(color = Look.ERROR) else style,
        )
    }
}

@Composable
private fun FollowArrow(
    degrees: Float,
    off: Boolean,
) {
    Canvas(Modifier.size(40.dp)) {
        val w = size.width
        val h = size.height
        val arrow =
            Path().apply {
                moveTo(w / 2, 0f)
                lineTo(w * 0.85f, h)
                lineTo(w / 2, h * 0.75f)
                lineTo(w * 0.15f, h)
                close()
            }
        rotate(degrees) { drawPath(arrow, if (off) Look.ERROR else Look.TEXT) }
    }
}

private val BANNER_WIDTH = 230.dp

/** The time of day on the phone's clock, *15:58*. */
internal fun clockOf(at: Long) =
    ostie.core.sky.clockText(
        at,
        java.util.TimeZone
            .getDefault()
            .getOffset(at) / 1000,
    )
