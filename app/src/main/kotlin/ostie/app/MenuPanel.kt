package ostie.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ostie.core.design.Size

/** Wide enough for the three groups side by side: a phone held in landscape. */
private val SIDE_BY_SIDE = 480.dp

/**
 * Every action of the app (D-44) in titled groups (D-59), one line each. Works by touch and, through
 * MainActivity, with buttons only (F-05): arrows to select, confirm to do it, close or menu to close.
 * Side by side when the screen is wide, one under the other when it is not; a line never wraps.
 * `lines` is flat, in the order of the groups' actions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MenuPanel(
    groups: List<MenuGroup>,
    lines: List<MenuLine>,
    selected: Int,
    onChoose: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = TextStyle(color = Look.TEXT, fontSize = Look.LINE)

    @Composable
    fun Group(
        group: MenuGroup,
        first: Int,
        stacked: Boolean = false,
    ) {
        // Each group is a block of its own, a little lighter than the menu (D-59).
        Column(
            Modifier
                .then(if (stacked) Modifier.fillMaxWidth() else Modifier.width(IntrinsicSize.Max))
                .background(Look.RAISED, Look.CORNERS)
                .padding(vertical = 2.dp),
        ) {
            GroupTitle(stringResource(group.title))
            for (i in first until first + group.actions.size) {
                val line = lines[i]
                val on = i == selected
                val ink = if (on) text.copy(color = Look.INVERTED) else text
                // Every line is 48 high (audit 6), so the menu may scroll: the line the keys are on stays in sight.
                val inView = remember { BringIntoViewRequester() }
                LaunchedEffect(on) { if (on) inView.bringIntoView() }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(inView)
                        .touchable()
                        .background(if (on) Look.TEXT else Color.Transparent, Look.CORNERS)
                        .clickable { onChoose(i) }
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        stringResource(line.label),
                        style = ink,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f),
                    )
                    // A setting that is on is in bold.
                    line.state?.let {
                        BasicText(
                            stringResource(it),
                            style = if (it == R.string.state_on) ink.copy(fontWeight = FontWeight.Bold) else ink,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier) {
        val wide = maxWidth >= SIDE_BY_SIDE
        Column(
            Modifier
                .background(Look.SHEET, Look.CORNERS)
                .panelScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val starts = groups.runningFold(0) { at, g -> at + g.actions.size }
            val close = @Composable {
                PanelButton(
                    keyLabel("B", stringResource(R.string.close)),
                    primary = false,
                    onClose,
                )
            }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    groups.forEachIndexed { g, group ->
                        // Close sits under the shortest group, the last one.
                        if (g < groups.lastIndex) {
                            Group(group, starts[g])
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Group(group, starts[g])
                                close()
                            }
                        }
                    }
                }
            } else {
                // One width for the three groups, so they line up.
                Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    groups.forEachIndexed { g, group -> Group(group, starts[g], stacked = true) }
                }
                close()
            }
        }
    }
}

/**
 * A group title of *All actions* (DESIGN.md, *Parts* → *Group title*, D-101): larger and bolder than the lines, in full
 * ink, over a thick rule across its block. It is not a line: never selected, does nothing when touched.
 */
@Composable
private fun GroupTitle(title: String) =
    Column(Modifier.fillMaxWidth()) {
        BasicText(
            title,
            style = TextStyle(color = Look.TEXT, fontSize = Look.TITLE, fontWeight = FontWeight.Bold),
            // The lines set the block's width, not the title: a long title takes two lines rather than squeeze the
            // last block (fillMaxWidth then IntrinsicSize.Min: its width counts only its longest word).
            modifier =
                Modifier.fillMaxWidth().width(IntrinsicSize.Min).padding(
                    start = Size.SECTION_INSET.dp,
                    end = Size.SECTION_INSET.dp,
                    top = Size.GROUP_TITLE_ABOVE.dp,
                    bottom = Size.GROUP_TITLE_BELOW.dp,
                ),
        )
        Box(Modifier.fillMaxWidth().height(Size.GROUP_RULE.dp).background(Look.MUTED))
    }
