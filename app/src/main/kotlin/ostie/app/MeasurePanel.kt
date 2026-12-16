package ostie.app

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ostie.core.app.Walking
import ostie.core.design.Size
import ostie.core.grid.AngleUnit
import ostie.core.map.Terrain
import kotlin.math.roundToInt

/** A measure in progress (F-19): from the point where it started to the crosshair. */
data class MeasureInfo(
    val distanceMeters: Double,
    /** The figure a hand compass shows, in degrees, like the navigation (F-04). */
    val magneticBearing: Double,
    /** Distance between two range rings around the starting point. */
    val ringStepMeters: Double,
    /** The point the measure started on, to offer *Place, tied to it* (F8, D-111); `null` when it started on none. */
    val tieName: String? = null,
)

/** The ground along the measure (D-19): altitudes at regular steps, climb and line of sight. */
data class TerrainInfo(
    val elevations: List<Double>,
    val climb: Terrain.Climb,
    val sight: Terrain.Sight,
)

/**
 * Distance and magnetic bearing of the measure, how far apart the range rings are and, when the
 * region has relief, the ground along the line: profile, height gain and loss, line of sight.
 */
@Composable
fun MeasurePanel(
    measure: MeasureInfo,
    terrain: TerrainInfo?,
    angles: AngleUnit,
    onPlace: (tie: Boolean) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = TextStyle(color = Look.TEXT, fontSize = Look.READOUT, fontFeatureSettings = Look.DIGITS)
    Column(
        modifier
            // The dark grey of the position panel (D-58); the line and rings on the map keep their red.
            .background(Look.PANEL, Look.CORNERS)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        val figures: @Composable () -> Unit = {
            BasicText(
                formatDistance(measure.distanceMeters),
                style = style.copy(fontSize = Look.FIGURE, fontWeight = FontWeight.Bold),
            )
            BasicText(
                stringResource(R.string.magnetic_bearing, angles.format(measure.magneticBearing)),
                style = style,
            )
            BasicText(stringResource(R.string.rings_every, formatDistance(measure.ringStepMeters)), style = style)
        }
        val ground: @Composable () -> Unit = { if (terrain != null) Ground(terrain, measure.distanceMeters, style) }
        // The one clear action (F8): the measure stays on the map as it is, and a new one can start; or it ends.
        // Keys reach both through the actions MEASURE_PLACE and MEASURE (a gamepad button, the menu) (D-44).
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val buttons: @Composable () -> Unit = {
            val place = stringResource(R.string.place_measure)
            val stop = stringResource(R.string.stop_measure)
            val tie = measure.tieName?.let { stringResource(R.string.place_tied, it) }
            if (landscape) {
                Column(Modifier.widthIn(max = BUTTONS_WIDTH)) {
                    PlaceButton(place, Modifier) { onPlace(false) }
                    tie?.let { PlaceButton(it, Modifier) { onPlace(true) } }
                    PlaceButton(stop, Modifier, onStop)
                }
            } else {
                // Portrait: the two plain buttons share a line, as wide as the profile, to keep the panel short.
                Column(Modifier.width(GROUND_WIDTH)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlaceButton(place, Modifier.weight(1f)) { onPlace(false) }
                        PlaceButton(stop, Modifier.weight(1f), onStop)
                    }
                    tie?.let { PlaceButton(it, Modifier) { onPlace(true) } }
                }
            }
        }
        if (landscape) {
            // Landscape is short: the buttons stand beside the figures so the panel stays above the zoom buttons.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    figures()
                    ground()
                }
                buttons()
            }
        } else {
            figures()
            buttons()
            ground()
        }
    }
}

@Composable
private fun Ground(
    terrain: TerrainInfo,
    distanceMeters: Double,
    style: TextStyle,
) {
    Profile(
        terrain.elevations,
        null,
        terrain.sight,
        Modifier.padding(vertical = 4.dp).size(width = GROUND_WIDTH, height = 54.dp),
    )
    BasicText(
        stringResource(R.string.climb, terrain.climb.up.roundToInt(), terrain.climb.down.roundToInt()),
        style = style,
    )
    Walking.minutes(distanceMeters, terrain.climb)?.let {
        BasicText(stringResource(R.string.walk, Walking.text(it)), style = style)
    }
    val blockedAt = terrain.sight.blockedAtMeters
    BasicText(
        if (blockedAt == null) {
            stringResource(R.string.sight_clear)
        } else {
            stringResource(R.string.sight_blocked, formatDistance(blockedAt))
        },
        style = style.copy(fontWeight = FontWeight.Bold),
    )
}

private val BUTTONS_WIDTH = 170.dp
private val GROUND_WIDTH = 190.dp

@Composable
private fun PlaceButton(
    text: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    BasicText(
        text,
        style = TextStyle(color = Look.TEXT, fontSize = Look.READOUT, fontWeight = FontWeight.Bold),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier =
            modifier
                .padding(bottom = 4.dp)
                .fillMaxWidth()
                .heightIn(min = Size.BUTTON.dp)
                .border(1.dp, Look.TEXT, Look.CORNERS)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .wrapContentHeight(Alignment.CenterVertically),
    )
}

/**
 * The ground in profile, start on the left. With a [sight], the straight line between the two pairs of eyes:
 * green when one end sees the other, red when the ground is in the way; none along a bent line (F7).
 * [distances], metres from the start for each altitude, spaces a bent path's samples; without, they are even.
 */
@Composable
fun Profile(
    elevations: List<Double>,
    distances: List<Double>?,
    sight: Terrain.Sight?,
    modifier: Modifier,
) {
    Canvas(modifier) {
        val from = elevations.first() + Terrain.EYE_METERS
        val to = elevations.last() + Terrain.EYE_METERS
        val low = elevations.min()
        // A flat line would otherwise fill the whole height with a few metres of bumps.
        val span = (maxOf(elevations.max(), from, to) - low).coerceAtLeast(MIN_PROFILE_SPAN_M)

        fun x(i: Int) =
            if (distances ==
                null
            ) {
                size.width * i / elevations.lastIndex
            } else {
                (size.width * distances[i] / distances.last()).toFloat()
            }

        fun y(meters: Double) = (size.height * (1 - (meters - low) / span)).toFloat()
        val ground = Path()
        ground.moveTo(0f, size.height)
        elevations.forEachIndexed { i, e -> ground.lineTo(x(i), y(e)) }
        ground.lineTo(size.width, size.height)
        ground.close()
        drawPath(ground, Look.GROUND)
        if (sight != null) {
            drawLine(
                if (sight.visible) Look.SIGHT_CLEAR else Look.SIGHT_BLOCKED,
                Offset(0f, y(from)),
                Offset(size.width, y(to)),
                strokeWidth = 2.dp.toPx(),
            )
        }
    }
}

private const val MIN_PROFILE_SPAN_M = 20.0
