package ostie.app

import android.view.KeyEvent
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import ostie.core.design.Design
import kotlin.math.cos
import kotlin.math.sin
import ostie.core.design.Size as Dimension

/**
 * The eight actions of the wheel (D-71, D-74), clockwise from the top. Every one acts at the crosshair.
 * `coming` marks an action shown before it is coded; since block L1 none is.
 */
enum class WheelAction(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    val coming: Boolean = false,
) {
    POINT(R.string.wheel_point, R.drawable.ic_pin),
    GO_THERE(R.string.wheel_go_there, R.drawable.ic_goto),
    MEASURE(R.string.wheel_measure, R.drawable.ic_ruler),
    LINE(R.string.wheel_line, R.drawable.ic_line),
    KEEP_MAP(R.string.wheel_keep, R.drawable.ic_keep),
    AREA(R.string.wheel_area, R.drawable.ic_area),
    TRACK(R.string.wheel_track, R.drawable.ic_track),
    COPY_POSITION(R.string.wheel_copy, R.drawable.ic_copy),
}

/** What the wheel needs to know of the app to word its actions: an action already running says how to stop it. */
data class WheelState(
    val selected: Int = 0,
    /** Opened or moved with keys: the selected action is shown. A finger needs no selection. */
    val keys: Boolean = false,
    val onPoint: Boolean = false,
    val navigating: Boolean = false,
    val measuring: Boolean = false,
    val tracking: Boolean = false,
)

@StringRes
fun wheelLabel(
    action: WheelAction,
    s: WheelState,
): Int =
    when {
        action == WheelAction.POINT && s.onPoint -> R.string.wheel_open
        action == WheelAction.GO_THERE && s.navigating -> R.string.wheel_stop_guiding
        action == WheelAction.MEASURE && s.measuring -> R.string.wheel_end_measure
        // A measure running: *Line* keeps it as a line (block L1).
        action == WheelAction.LINE && s.measuring -> R.string.wheel_keep_as_line
        action == WheelAction.TRACK && s.tracking -> R.string.wheel_stop_track
        else -> action.label
    }

enum class WheelDirection(
    val degrees: Int,
) {
    UP(0),
    RIGHT(90),
    DOWN(180),
    LEFT(270),
}

private const val STEP_DEGREES = 45

/**
 * An arrow selects the action on its side of the wheel: from the selected action, one step round
 * towards the arrow, and none once there. Straight across, one step clockwise.
 */
fun wheelStep(
    selected: Int,
    direction: WheelDirection,
): Int {
    val count = WheelAction.entries.size
    val diff = Math.floorMod(direction.degrees - selected * STEP_DEGREES + 179, 360) - 179
    return when {
        diff == 0 -> selected
        diff > 0 -> (selected + 1) % count
        else -> (selected + count - 1) % count
    }
}

sealed interface WheelKey {
    data class Select(
        val index: Int,
    ) : WheelKey

    data object Confirm : WheelKey

    data object Close : WheelKey
}

/** The keys while the wheel is open; `null` for a key it does not use. */
fun wheelKey(
    keyCode: Int,
    selected: Int,
): WheelKey? {
    val count = WheelAction.entries.size
    return when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> WheelKey.Select(wheelStep(selected, WheelDirection.UP))
        KeyEvent.KEYCODE_DPAD_RIGHT -> WheelKey.Select(wheelStep(selected, WheelDirection.RIGHT))
        KeyEvent.KEYCODE_DPAD_DOWN -> WheelKey.Select(wheelStep(selected, WheelDirection.DOWN))
        KeyEvent.KEYCODE_DPAD_LEFT -> WheelKey.Select(wheelStep(selected, WheelDirection.LEFT))
        KeyEvent.KEYCODE_VOLUME_UP -> WheelKey.Select((selected + count - 1) % count)
        KeyEvent.KEYCODE_VOLUME_DOWN -> WheelKey.Select((selected + 1) % count)
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> WheelKey.Confirm
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> WheelKey.Close
        else -> null
    }
}

enum class VolumeUp { DROP_POINT, OPEN_WHEEL }

/** D-64 point 7 and D-71: Volume + short drops a plain point, long opens the wheel. */
fun volumeUp(longPress: Boolean): VolumeUp = if (longPress) VolumeUp.OPEN_WHEEL else VolumeUp.DROP_POINT

private val ITEM_WIDTH = Dimension.WHEEL_ITEM_WIDTH.dp
private val ITEM_HEIGHT = Dimension.WHEEL_ITEM_HEIGHT.dp
private val MAX_RADIUS = 122.dp
private val EDGE = 6.dp

/** The wheel around the crosshair, over a dark veil; touching the veil closes it. */
@Composable
fun ActionWheel(
    state: WheelState,
    onChoose: (WheelAction) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = Look.palette
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Look.VEIL)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
    ) {
        // Spread wider than high, and never past the edge of a narrow screen (portrait).
        val radius: Dp =
            min(MAX_RADIUS, min((maxWidth - ITEM_WIDTH) / (2 * WIDER.toFloat()) - EDGE, (maxHeight - ITEM_HEIGHT) / 2))
        WheelAction.entries.forEachIndexed { i, action ->
            val angle = Math.toRadians((i * STEP_DEGREES - 90).toDouble())
            val chosen = state.keys && state.selected == i
            Column(
                Modifier
                    .align(Alignment.Center)
                    .offset(radius * (cos(angle) * WIDER).toFloat(), radius * sin(angle).toFloat())
                    .size(ITEM_WIDTH, ITEM_HEIGHT)
                    .shadow(6.dp, ITEM_SHAPE)
                    .clip(ITEM_SHAPE)
                    // A light ring sets each action off the darkened map (D-76).
                    .border(2.dp, p.ink.copy(alpha = Design.WHEEL_RING_ALPHA), ITEM_SHAPE)
                    .background(if (chosen) p.accent else p.button)
                    .drawBehind {
                        // The *Instrument* edge under each action.
                        val edge = 3.dp.toPx()
                        drawRect(p.accent, Offset(0f, size.height - edge), Size(size.width, edge))
                    }.clickable { onChoose(action) }
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val ink = if (chosen) p.accentInk else p.ink
                Image(
                    painterResource(action.icon),
                    contentDescription = null,
                    modifier = Modifier.size(Dimension.ICON.dp),
                    colorFilter = ColorFilter.tint(ink),
                )
                BasicText(
                    stringResource(wheelLabel(action, state)),
                    style =
                        TextStyle(
                            color = ink,
                            fontSize = Look.SMALL,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                    maxLines = 2,
                )
            }
        }
    }
}

// The mock-up spreads the wheel a little wider than high: landscape first.
private const val WIDER = 1.12
private val ITEM_SHAPE = RoundedCornerShape(Dimension.WHEEL_CORNER.dp)
