package ostie.app

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.maps.MapView
import ostie.core.app.PathRelief
import ostie.core.app.ReadoutItem
import ostie.core.design.MapColours
import ostie.core.grid.AngleUnit
import ostie.core.grid.LatLon
import ostie.core.map.Slope
import ostie.core.design.Size as Dimension

// The space left between the panels and the grid numbers that start after them (D-58).
private val PANELS_GAP = 6.dp

/** Position under the crosshair: full MGRS, and the short reference when it is unambiguous (F-15). */
data class MapPosition(
    val full: String,
    val short: String?,
    /** Altitude of the ground there, in metres, when the region has a relief file (D-19). */
    val altitude: Int? = null,
    /** The slope under the crosshair, only read when it is shown; `null` also where there is no relief. */
    val slope: Slope? = null,
)

/** What the readout shows under the position, and how angles are written (D-76, D-91). */
data class ReadoutChoice(
    val angles: AngleUnit,
    val items: Set<ReadoutItem>,
)

/**
 * The map screen. MapLibre only exists as an Android view, so Compose hosts it as is:
 * no wrapper library to maintain (D-12, D-13). On top: the crosshair that marks where a point
 * will be dropped (F-03) and the position under it.
 */
@Composable
fun MapScreen(
    mapView: MapView,
    position: MapPosition?,
    maps: MapsController,
    search: SearchState?,
    onOpenSearch: () -> Unit,
    onQuery: (String) -> Unit,
    onSelectHit: (Int) -> Unit,
    onGoToHit: (Int) -> Unit,
    onCloseSearch: () -> Unit,
    nav: NavInfo?,
    follow: FollowInfo?,
    followArrow: Float?,
    followTucked: Boolean,
    onTuckFollow: () -> Unit,
    onOpenFollow: () -> Unit,
    onRecenter: () -> Unit,
    onOpenFormats: () -> Unit,
    measure: MeasureInfo?,
    terrain: TerrainInfo?,
    onPlaceMeasure: (tie: Boolean) -> Unit,
    onStopMeasure: () -> Unit,
    menuGroups: List<MenuGroup>,
    menuLines: List<MenuLine>?,
    menuSelected: Int,
    onOpenMenu: () -> Unit,
    onChooseMenu: (Int) -> Unit,
    onCloseMenu: () -> Unit,
    symbols: SymbolsState?,
    onSelectSymbol: (Int) -> Unit,
    onGlyph: (String) -> Unit,
    onChooseSymbol: () -> Unit,
    onDeletePoint: () -> Unit,
    onCloseSymbols: () -> Unit,
    /** Distance in metres and magnetic bearing from my position to the crosshair; `null` without a fix. */
    fromMe: Pair<Double, Double>?,
    readout: ReadoutChoice,
    sky: SkyChoice,
    skyPlace: SkyPlace?,
    wheel: WheelState?,
    onOpenWheel: () -> Unit,
    onChooseWheel: (WheelAction) -> Unit,
    onCloseWheel: () -> Unit,
    onZoom: (Double) -> Unit,
    onOpenMaps: () -> Unit,
    /** Right and bottom edge of the panels at the top left, in pixels from the screen's corner (D-58). */
    onPanelsMeasured: (right: Int, bottom: Int) -> Unit,
    library: LibraryController,
    draw: DrawController,
    formatPlace: (LatLon) -> String,
    fromMeTo: (LatLon) -> Pair<Double, Double>?,
    /** Minutes to walk along places, one place being the way from me (F3); `null` when not known. */
    walk: (List<LatLon>) -> Int?,
    /** Climb, descent and profile along a path, leg by leg, `null` where the relief does not cover it (F7); slow, call it off the main thread. */
    along: (List<LatLon>) -> PathRelief.Along?,
) {
    val chooser = maps.state
    val gap = with(LocalDensity.current) { PANELS_GAP.toPx() }
    // In landscape a side panel takes the right of the screen and the map narrows beside it, so that the
    // crosshair stays in the middle of what is seen, on the same place (mock-up, block I3).
    val side =
        (library.screen != null || draw.state != null) &&
            LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // The drawing panel's height in portrait, measured: the map ends right above it.
    var drawHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize().background(Look.SHEET)) {
        Box(
            if (side) {
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.End),
                    ).padding(end = LIBRARY_WIDTH)
            } else if (draw.state != null) {
                // In portrait the drawing panel takes the bottom: the map ends above it, crosshair in sight.
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(bottom = drawHeight)
            } else {
                Modifier.fillMaxSize()
            },
        ) {
            AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
            Crosshair(Modifier.align(Alignment.Center))
        }
        // Everything on top of the map keeps clear of the system bars and the camera cut-out, in
        // any orientation. Layout: position then navigation top-left, MapLibre's compass top-right,
        // buttons bottom-right; no MapLibre logo nor credit on the map (D-90).
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            // The activity lines and the pills are out of the way while a panel is open (D-76).
            val panelOpen =
                search != null ||
                    symbols != null ||
                    menuLines != null ||
                    chooser != null ||
                    library.screen != null ||
                    draw.state != null
            // Top right, left of MapLibre's compass, and no wider than what the readout leaves.
            if (!panelOpen && landscape) {
                SkyPills(
                    sky,
                    skyPlace,
                    Alignment.End,
                    Modifier.align(Alignment.TopEnd).padding(top = Dimension.GAP.dp, end = Dimension.MAP_BUTTON.dp),
                )
            }
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(Dimension.GAP.dp)
                    // Beside a side panel the readout keeps to the map that is left: its long line wraps.
                    .padding(end = if (side) LIBRARY_WIDTH - Dimension.GAP.dp else 0.dp)
                    .onGloballyPositioned {
                        // The grid numbers keep clear of this stack; nothing shown means nothing to keep clear of.
                        val b = it.boundsInRoot()
                        if (it.size.width ==
                            0
                        ) {
                            onPanelsMeasured(0, 0)
                        } else {
                            onPanelsMeasured((b.right + gap).toInt(), (b.bottom + gap).toInt())
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Touching the position opens its formats (F-23). The search and the wheel would cover part of it:
                // it is taken away while they are open, never left half hidden (audit 5).
                if (position != null && search == null && wheel == null) {
                    PositionReadout(position, fromMe, readout, Modifier.clickable(onClick = onOpenFormats))
                }
                // In portrait the readout takes the width of the top: the pills go under it.
                if (!panelOpen && !landscape) SkyPills(sky, skyPlace, Alignment.Start)
                // The activity lines side by side.
                if (!panelOpen && (nav != null || follow != null || measure != null)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (nav != null) NavPanel(nav, readout.angles)
                        // Go there pauses the mission's guiding: one banner at a time (design, pick 10).
                        if (nav == null && follow != null) {
                            FollowBanner(follow, followArrow, readout.angles, followTucked, onTuckFollow, onOpenFollow)
                        }
                        // In landscape the measure panel stands at the right of the crosshair, below.
                        if (measure != null && !landscape) MeasurePanel(measure, terrain, readout.angles)
                    }
                }
            }
            // Between the crosshair's clear square and the round buttons; the crosshair itself is never covered (F8).
            if (!panelOpen && landscape && measure != null) {
                MeasurePanel(
                    measure,
                    terrain,
                    readout.angles,
                    Modifier.align(Alignment.CenterEnd).padding(end = Dimension.MAP_BUTTON.dp + Dimension.GAP.dp * 2),
                )
            }
            if (search != null) {
                SearchPanel(
                    search,
                    onQuery,
                    onSelectHit,
                    onGoToHit,
                    onCloseSearch,
                    Modifier.align(Alignment.TopCenter).widthIn(max = CHOOSER_MAX_WIDTH).padding(Dimension.GAP.dp),
                )
            } else if (symbols != null) {
                SymbolPanel(
                    symbols,
                    onSelectSymbol,
                    onGlyph,
                    onChooseSymbol,
                    onDeletePoint,
                    onCloseSymbols,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = CHOOSER_MAX_WIDTH)
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = ABOVE_CREDIT),
                )
            } else if (draw.state != null) {
                // Beside the map in landscape; low in portrait, under the crosshair.
                val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                DrawPanel(
                    draw,
                    readout.angles,
                    if (landscape) {
                        Modifier.align(Alignment.CenterEnd).width(LIBRARY_WIDTH).padding(Dimension.GAP.dp)
                    } else {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { drawHeight = with(density) { it.height.toDp() } }
                            .padding(Dimension.GAP.dp)
                    },
                )
            } else if (library.screen != null) {
                // A side panel in landscape, a sheet from the bottom in portrait (mock-up, D-73).
                val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                val tall = (LocalConfiguration.current.screenHeightDp * 0.72f).dp
                LibraryPanel(
                    library,
                    formatPlace,
                    fromMeTo,
                    walk,
                    along,
                    if (landscape) {
                        // The short menu takes the whole height, so that its six lines fit (docs/DESIGN.md).
                        val gap = if (library.screen == LibraryScreen.Menu) Dimension.SHORT_MENU_GAP else Dimension.GAP
                        Modifier
                            .align(Alignment.CenterEnd)
                            .width(LIBRARY_WIDTH)
                            .padding(horizontal = Dimension.GAP.dp, vertical = gap.dp)
                    } else {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .heightIn(max = tall)
                            .padding(start = Dimension.GAP.dp, end = Dimension.GAP.dp, bottom = ABOVE_CREDIT)
                    },
                )
            } else if (menuLines != null) {
                MenuPanel(
                    menuGroups,
                    menuLines,
                    menuSelected,
                    onChooseMenu,
                    onCloseMenu,
                    Modifier
                        .align(Alignment.BottomCenter)
                        // The menu takes the width its lines need (D-59): no maximum here.
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = ABOVE_CREDIT),
                )
            } else if (chooser == null && wheel == null) {
                MapButtons(onZoom, onRecenter, onOpenMenu, onOpenSearch, onOpenMaps, onOpenWheel)
                measure?.let { MeasureBar(it, onPlaceMeasure, onStopMeasure) }
            } else if (chooser != null) {
                MapChooser(
                    maps,
                    chooser,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = CHOOSER_MAX_WIDTH)
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = ABOVE_CREDIT),
                )
            }
        }
        // Over everything, centred on the crosshair like the whole map (D-71).
        if (wheel != null) ActionWheel(wheel, onChooseWheel, onCloseWheel)
    }
}

private val CHOOSER_MAX_WIDTH = 520.dp

// Wide enough for a name, its distance and bearing, and the eye; the map keeps the rest.
private val LIBRARY_WIDTH = Dimension.SIDE_PANEL.dp

// The chooser's space at the bottom, where MapLibre's logo and credit were until D-90.
private val ABOVE_CREDIT = 40.dp

/**
 * The buttons of the mock-up (D-71): zoom in, zoom out and My position on the left; Map, Menu, Search
 * (D-112) and the larger Actions button on the right. Each is 56 dp or more, for gloves (D-64, point 9); with a
 * gamepad, the letter of its button is written on it (F-05).
 */
@Composable
private fun BoxScope.MapButtons(
    onZoom: (Double) -> Unit,
    onRecenter: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMaps: () -> Unit,
    onOpenWheel: () -> Unit,
) {
    val left: @Composable () -> Unit = {
        MapButton(R.drawable.ic_plus, R.string.zoom_in, null) { onZoom(1.0) }
        MapButton(R.drawable.ic_minus, R.string.zoom_out, null) { onZoom(-1.0) }
        MapButton(R.drawable.ic_locate, R.string.my_position, "A", onClick = onRecenter)
    }
    // In landscape a row along the bottom: a column would meet the measure panel under the readout
    // (the mock-up puts the measure in a side panel, which comes with its own block).
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        Row(
            Modifier.align(Alignment.BottomStart).padding(Dimension.GAP.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimension.GAP.dp),
        ) { left() }
    } else {
        Column(
            Modifier.align(Alignment.BottomStart).padding(Dimension.GAP.dp),
            verticalArrangement = Arrangement.spacedBy(Dimension.GAP.dp),
        ) { left() }
    }
    Column(
        Modifier.align(Alignment.BottomEnd).padding(Dimension.GAP.dp),
        verticalArrangement = Arrangement.spacedBy(Dimension.GAP.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // D-112: Map on top, then Menu and Search; Actions stays at the bottom.
        MapButton(R.drawable.ic_layers, R.string.map_panel_button, "Y", onClick = onOpenMaps)
        MapButton(R.drawable.ic_menu, R.string.menu_button, "START", onClick = onOpenMenu)
        MapButton(R.drawable.ic_search, R.string.search_button, "X", onClick = onOpenSearch)
        MapButton(R.drawable.ic_actions, R.string.actions_button, null, actions = true, onClick = onOpenWheel)
    }
}

@Composable
private fun MapButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    key: String?,
    actions: Boolean = false,
    onClick: () -> Unit,
) {
    val p = Look.palette
    val size = if (actions) Dimension.ACTIONS_BUTTON.dp else Dimension.MAP_BUTTON.dp
    val text = stringResource(label)
    Box {
        Box(
            Modifier
                .size(size)
                .shadow(4.dp, CircleShape)
                .background(if (actions) p.accent else p.button, CircleShape)
                .then(if (actions) Modifier.border(Dimension.ACTIONS_RIM.dp, p.button, CircleShape) else Modifier)
                .clickable(onClick = onClick)
                .semantics { contentDescription = text },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(if (actions) Dimension.ACTIONS_ICON.dp else Dimension.ICON.dp),
                colorFilter = ColorFilter.tint(if (actions) p.accentInk else p.ink),
            )
        }
        if (key != null && LocalGamepad.current) {
            BasicText(
                key,
                style = TextStyle(color = p.panel, fontSize = Look.SMALL, fontWeight = FontWeight.Bold),
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .background(p.ink, Look.CORNERS)
                        .padding(horizontal = 4.dp),
            )
        }
    }
}

/** Four short arms around an empty centre, dark with a light outline: visible on any map colour. */
@Composable
private fun Crosshair(modifier: Modifier) {
    val night = Look.palette.mapFilter.alpha > 0f
    val ink = Look.palette.ink
    Canvas(modifier.size(Dimension.CROSSHAIR.dp)) {
        val gap = 5.dp.toPx()
        val arm = size.minDimension / 2
        val arms =
            listOf(
                Offset(0f, -1f),
                Offset(0f, 1f),
                Offset(-1f, 0f),
                Offset(1f, 0f),
            )
        // At night the light outline takes the theme's ink: no white light in red night.
        val light = if (night) ink else Color(MapColours.CROSSHAIR_LIGHT)
        val dark = Color(MapColours.CROSSHAIR_DARK)
        for ((color, width) in listOf(
            light to Dimension.CROSSHAIR_LIGHT_WIDTH.dp.toPx(),
            dark to Dimension.CROSSHAIR_DARK_WIDTH.dp.toPx(),
        )) {
            for (d in arms) {
                drawLine(color, center + d * gap, center + d * arm, width, StrokeCap.Round)
            }
        }
    }
}

/**
 * The readout of the mock-up: the position in the chosen format in large, then the short reference
 * when it is unambiguous (F-15), then what Settings switched on: the altitude, the distance and bearing
 * from me, the back bearing, the slope.
 */
@Composable
private fun PositionReadout(
    position: MapPosition,
    fromMe: Pair<Double, Double>?,
    choice: ReadoutChoice,
    modifier: Modifier,
) {
    val p = Look.palette
    val style = TextStyle(color = p.ink, fontSize = Look.READOUT, fontFeatureSettings = Look.DIGITS)
    val shown = choice.items
    val altitude = position.altitude?.takeIf { ReadoutItem.ALTITUDE in shown }
    val here = listOfNotNull(position.short, altitude?.let { stringResource(R.string.altitude_short, it) })
    // Its own line: on the 360 dp of a phone in portrait the three parts above do not fit on one.
    val me =
        fromMe?.takeIf { ReadoutItem.FROM_ME in shown }?.let {
            stringResource(R.string.from_me, formatDistance(it.first), choice.angles.format(it.second))
        }
    val back =
        fromMe?.takeIf { ReadoutItem.BACK_BEARING in shown }?.let {
            stringResource(R.string.back_bearing, choice.angles.format(AngleUnit.back(it.second)))
        }
    // "—" where there is no relief (ADR 0009).
    val slope =
        if (ReadoutItem.SLOPE in shown) {
            val s = position.slope
            val facing = s?.facing?.let { stringArrayResource(R.array.facing)[it.ordinal] }
            // Unbroken, so that a narrow readout wraps before the slope, not inside it.
            stringResource(R.string.slope, listOfNotNull(s?.text() ?: "—", facing).joinToString(" "))
                .replace(' ', '\u00A0')
        } else {
            null
        }
    Column(
        modifier
            .heightIn(min = 48.dp)
            .clip(Look.READOUT_SHAPE)
            .background(p.panel)
            .drawBehind { drawRect(p.accent, size = Size(4.dp.toPx(), size.height)) }
            .padding(start = Dimension.PANEL_PADDING.dp, end = 12.dp, top = 5.dp, bottom = 6.dp),
    ) {
        BasicText(position.full, style = style.copy(fontSize = Look.BIG, fontWeight = FontWeight.Bold))
        if (here.isNotEmpty()) BasicText(here.joinToString(" · "), style = style.copy(fontSize = Look.SMALL))
        // Back bearing and slope share a line (the sketch of ADR 0009): the panels below keep their room.
        val field = listOfNotNull(back, slope).joinToString(" · ").ifEmpty { null }
        for (line in listOfNotNull(me, field)) BasicText(line, style = style.copy(fontSize = Look.SMALL))
    }
}
