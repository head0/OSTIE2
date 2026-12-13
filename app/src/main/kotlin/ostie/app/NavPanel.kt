package ostie.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ostie.core.app.Walking
import ostie.core.grid.AngleUnit

/**
 * Navigation to a point (F-04), as shown. Everything is `null` until the first GPS fix;
 * `arrowDegrees` stays `null` on a device without a compass.
 */
data class NavInfo(
    val distanceMeters: Double? = null,
    /** The figure a hand compass shows, in degrees. */
    val magneticBearing: Double? = null,
    /** Where the point is, clockwise from the top of the screen. */
    val arrowDegrees: Float? = null,
    /** The walking time there (F3); `null` where the relief does not cover the way. */
    val walkMinutes: Int? = null,
)

/** The arrow that turns with the phone, the magnetic bearing and the straight-line distance. */
@Composable
fun NavPanel(
    nav: NavInfo,
    angles: AngleUnit,
    modifier: Modifier = Modifier,
) {
    val style = TextStyle(color = Look.TEXT, fontSize = Look.READOUT, fontFeatureSettings = Look.DIGITS)
    Row(
        modifier
            .background(Look.PANEL, Look.CORNERS)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (nav.distanceMeters == null || nav.magneticBearing == null) {
            BasicText(stringResource(R.string.waiting_gps), style = style)
        } else {
            if (nav.arrowDegrees != null) Arrow(nav.arrowDegrees)
            Column {
                BasicText(
                    stringResource(R.string.magnetic_bearing, angles.format(nav.magneticBearing)),
                    style = style.copy(fontSize = Look.FIGURE, fontWeight = FontWeight.Bold),
                )
                BasicText(formatDistance(nav.distanceMeters), style = style)
                nav.walkMinutes?.let { BasicText(stringResource(R.string.walk, Walking.text(it)), style = style) }
            }
        }
    }
}

/** Points up at 0°, turns clockwise. */
@Composable
private fun Arrow(degrees: Float) {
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
        rotate(degrees) { drawPath(arrow, Look.TEXT) }
    }
}
