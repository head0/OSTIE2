package ostie.app

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ostie.core.search.Hit
import ostie.core.search.Search
import ostie.core.search.SearchPad
import ostie.core.design.Size as Dimension

/** What the search shows (F-21): the text typed so far, what it found, and the result selected. */
data class SearchState(
    val query: String = "",
    val hits: List<Hit> = emptyList(),
    val selected: Int = 0,
)

/**
 * "Search and go to" (F-21): one line to type or paste into, the results under it. Sits at the top
 * of the screen so the keyboard does not cover it, in landscape too. Works by touch (tap a result)
 * and with buttons only (F-05): up/down to select, A or Enter to go, B or Back to close.
 * Since block I4 it has the look of the short menu's panel, and **123** opens its own digit pad, whose keys
 * are big enough for gloves, in place of the phone's keyboard; **ABC** brings the letters back.
 */
@Composable
fun SearchPanel(
    state: SearchState,
    onQuery: (String) -> Unit,
    onSelect: (Int) -> Unit,
    onGo: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = TextStyle(color = Look.TEXT, fontSize = Look.LINE, fontFeatureSettings = Look.DIGITS)
    val muted = text.copy(color = Look.MUTED, fontSize = Look.SMALL)
    var digits by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val list = rememberLazyListState()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(digits) { if (digits) keyboard?.hide() else keyboard?.show() }
    LaunchedEffect(state.selected, state.hits) {
        if (state.hits.isNotEmpty()) list.animateScrollToItem(state.selected)
    }
    BackHandler(onBack = onClose)

    val field: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .background(Look.RAISED, Look.CORNERS)
                    .padding(horizontal = 10.dp, vertical = 12.dp),
            ) {
                if (state.query.isEmpty()) BasicText(stringResource(R.string.search_hint), style = muted, maxLines = 1)
                BasicTextField(
                    state.query,
                    onQuery,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    textStyle = text,
                    cursorBrush = SolidColor(Look.TEXT),
                    singleLine = true,
                    // The pad types for the gloves: the phone's keyboard stays away.
                    readOnly = digits,
                    keyboardOptions =
                        KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Search,
                        ),
                    keyboardActions = KeyboardActions(onSearch = { onGo(state.selected) }),
                )
            }
            PanelButton(if (digits) "ABC" else "123", primary = false, { digits = !digits })
            // In landscape the phone's keyboard leaves little height: no header, the close is on this line.
            if (landscape) PanelButton("✕", primary = false, onClose)
        }
    }
    val results: @Composable ColumnScope.() -> Unit = {
        if (state.hits.isEmpty() && state.query.isNotBlank()) {
            BasicText(
                stringResource(R.string.search_nothing),
                style = muted,
                modifier = Modifier.padding(Dimension.PANEL_PADDING.dp),
            )
        }
        LazyColumn(state = list, modifier = Modifier.weight(1f, fill = false).scrollHint(list)) {
            itemsIndexed(state.hits) { i, hit ->
                Line(i == state.selected, { onGo(i) }, hit.title, value = formatDistance(hit.distanceMeters))
            }
        }
    }
    val pad: @Composable (Modifier) -> Unit = { m -> DigitPad(m) { onQuery(SearchPad.typed(state.query, it)) } }

    Column(
        modifier
            .fillMaxWidth()
            .background(Look.SHEET, Look.CORNERS)
            .onPreviewKeyEvent { handleKey(it, state, onSelect, onGo, onClose) },
    ) {
        if (!landscape) Header(stringResource(R.string.search_title), back = null, onClose = onClose)
        if (digits && landscape) {
            // Side by side, so that the results keep the height of the screen.
            Row {
                Column(Modifier.weight(1f)) {
                    field()
                    results()
                }
                pad(Modifier.width(PAD_WIDTH))
            }
        } else {
            field()
            if (digits) pad(Modifier.fillMaxWidth())
            results()
        }
    }
}

private val PAD_KEY = Dimension.DIGIT_KEY.dp
private val PAD_WIDTH = 280.dp

@Composable
private fun DigitPad(
    modifier: Modifier,
    onKey: (String) -> Unit,
) {
    Column(modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SearchPad.ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (key in row) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(PAD_KEY)
                            .background(Look.RAISED, Look.CORNERS)
                            .clickable { onKey(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            key,
                            style =
                                TextStyle(
                                    color = Look.TEXT,
                                    fontSize = Look.BIG * 1.3f,
                                    fontWeight = FontWeight.Bold,
                                ),
                        )
                    }
                }
            }
        }
    }
}

/** Consumes the keys that drive the search; every other key goes to the text field. */
private fun handleKey(
    event: KeyEvent,
    state: SearchState,
    onSelect: (Int) -> Unit,
    onGo: (Int) -> Unit,
    onClose: () -> Unit,
): Boolean {
    val down = event.type == KeyEventType.KeyDown
    when (event.key) {
        Key.DirectionUp, Key.VolumeUp -> if (down) onSelect(state.selected - 1)
        Key.DirectionDown, Key.VolumeDown -> if (down) onSelect(state.selected + 1)
        Key.ButtonA, Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> if (down) onGo(state.selected)
        Key.ButtonB, Key.Escape -> if (down) onClose()
        else -> return false
    }
    return true
}

/** "350 m", "4.2 km", "128 km". */
internal fun formatDistance(meters: Double): String = Search.distanceText(meters)
