package ostie.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** A button of the older panels (search, maps, symbols). The position formats moved to the short menu's panel in block I4. */
@Composable
internal fun PanelButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The main button of a panel: `accent` ground, `accentInk` text (`docs/DESIGN.md`, *States*).
    Box(
        modifier
            .touchable()
            .background(if (primary) Look.ACCENT else Look.RAISED, Look.CORNERS)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style =
                TextStyle(
                    color = if (primary) Look.ACCENT_INK else Look.TEXT,
                    fontSize = Look.LINE,
                    fontWeight = FontWeight.Bold,
                ),
        )
    }
}
