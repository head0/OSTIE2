package ostie.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ostie.core.ObjectId
import ostie.core.PointSymbols
import ostie.core.SymbolGroup
import ostie.core.design.Size as Dimension

/** What the symbol panel offers, in order (the core's). */
val SYMBOL_CHOICES: List<String> = PointSymbols.choices

/**
 * Symbols per line for a screen [widthDp] wide: 6 in portrait, up to 9 in landscape so that the panel scrolls less
 * (U5). Each group starts its own line (`PointSymbols.move`).
 */
fun symbolColumns(widthDp: Int): Int = ((widthDp - 72) / (Dimension.BUTTON + 4)).coerceIn(6, 9)

/**
 * The symbol panel (F-03): the symbol selected, the text of a custom symbol, and the point under
 * the crosshair when there is one (the panel then changes or deletes it instead of dropping a new one).
 */
data class SymbolsState(
    val selected: Int = 0,
    val glyph: String = "",
    val target: ObjectId? = null,
    val targetName: String? = null,
)

/**
 * Choose the symbol of a point. Works by touch and, through MainActivity, with buttons only
 * (F-05): arrows to select, A to drop or change, X to delete, B to close. Typing a custom symbol
 * needs the on-screen keyboard (D-27).
 */
@Composable
fun SymbolPanel(
    state: SymbolsState,
    onSelect: (Int) -> Unit,
    onGlyph: (String) -> Unit,
    onChoose: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = TextStyle(color = Look.TEXT, fontSize = Look.LINE)
    val density = LocalDensity.current.density
    val custom = SYMBOL_CHOICES[state.selected] == PointSymbols.CUSTOM
    // The title and the buttons stay in sight; only the symbols scroll (U5: in landscape the buttons were cut off).
    Column(
        modifier
            .fillMaxWidth()
            .background(Look.SHEET, Look.CORNERS)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val title = state.targetName ?: stringResource(R.string.new_point)
        BasicText(
            title + " · " + symbolLabel(SYMBOL_CHOICES[state.selected]),
            style = text.copy(fontSize = Look.TITLE, fontWeight = FontWeight.Bold),
            maxLines = 2,
        )
        val columns = symbolColumns(LocalConfiguration.current.screenWidthDp)
        Column(
            Modifier.weight(1f, fill = false).panelScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            var first = 0
            for (group in PointSymbols.groups) {
                Section(stringResource(groupName(group.name)), first = first == 0)
                val start = first
                group.ids.withIndex().chunked(columns).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for ((n, symbol) in line) {
                            val i = start + n
                            // Letters until the user types their own: an emoji is never part of the interface (Never 12).
                            val glyph = if (symbol == PointSymbols.CUSTOM) state.glyph.ifBlank { "Aa" } else null
                            val image =
                                remember(symbol, glyph) { SymbolIcons.bitmap(symbol, glyph, density).asImageBitmap() }
                            Box(
                                Modifier
                                    .size(Dimension.BUTTON.dp)
                                    .background(if (i == state.selected) Look.TEXT else Color.Transparent, Look.CORNERS)
                                    .clickable { onSelect(i) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    image,
                                    contentDescription = symbolLabel(symbol),
                                    // Drawn in the theme's colours, as on the map (U5): no veil on top.
                                    modifier = Modifier.size(Dimension.SYMBOL.dp),
                                )
                            }
                        }
                    }
                }
                first += group.ids.size
            }
        }
        if (custom) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Look.RAISED, Look.CORNERS)
                    .padding(10.dp),
            ) {
                if (state.glyph.isEmpty()) {
                    BasicText(stringResource(R.string.custom_hint), style = text.copy(color = Look.MUTED))
                }
                BasicTextField(
                    state.glyph,
                    onGlyph,
                    Modifier.fillMaxWidth(),
                    textStyle = text,
                    cursorBrush = SolidColor(Look.TEXT),
                    singleLine = true,
                )
            }
        }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val act = if (state.target == null) R.string.drop else R.string.change
            PanelButton(keyLabel("A", stringResource(act)), primary = true, onChoose)
            if (state.target !=
                null
            ) {
                PanelButton(keyLabel("X", stringResource(R.string.delete)), primary = false, onDelete)
            }
            PanelButton(keyLabel("B", stringResource(R.string.close)), primary = false, onClose)
        }
    }
}

/** "Danger", "Friend · Infantry", "Custom symbol". */
@Composable
private fun symbolLabel(symbol: String): String {
    val parts = symbol.split('.')
    if (parts.size == 3) {
        return stringResource(affiliationName(parts[1])) + " · " + stringResource(functionName(parts[2]))
    }
    return stringResource(
        when (symbol) {
            "danger" -> R.string.sym_danger
            "rally" -> R.string.sym_rally
            "resource" -> R.string.sym_resource
            "vehicle" -> R.string.sym_vehicle
            "person" -> R.string.sym_person
            "water" -> R.string.sym_water
            "medical" -> R.string.sym_medical
            "observation" -> R.string.sym_observation
            "high-seat" -> R.string.sym_high_seat
            "hide" -> R.string.sym_hide
            "game-seen" -> R.string.sym_game_seen
            "shot" -> R.string.sym_shot
            "blood" -> R.string.sym_blood
            "found" -> R.string.sym_found
            "base" -> R.string.sym_base
            "camp" -> R.string.sym_camp
            PointSymbols.CUSTOM -> R.string.sym_custom
            else -> R.string.sym_point
        },
    )
}

/** The words of a group of the panel, in sentence case. */
private fun groupName(group: String): Int =
    when (group) {
        SymbolGroup.EVERYDAY -> R.string.group_everyday
        SymbolGroup.HUNT -> R.string.group_hunt
        SymbolGroup.NATO -> R.string.group_nato
        else -> R.string.group_own
    }

private fun affiliationName(affiliation: String): Int =
    when (affiliation) {
        "friend" -> R.string.aff_friend
        "hostile" -> R.string.aff_hostile
        "neutral" -> R.string.aff_neutral
        else -> R.string.aff_unknown
    }

private fun functionName(function: String): Int =
    when (function) {
        "infantry" -> R.string.fun_infantry
        "armour" -> R.string.fun_armour
        "medical" -> R.string.fun_medical
        else -> R.string.fun_unit
    }
