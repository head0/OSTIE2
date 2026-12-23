package ostie.app

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ostie.core.Kinds
import ostie.core.PointSymbols
import ostie.core.app.Credit
import ostie.core.app.Credits
import ostie.core.app.Explain
import ostie.core.app.LibraryTab
import ostie.core.app.PathRelief
import ostie.core.app.ReadoutItem
import ostie.core.app.SkyPill
import ostie.core.app.Walking
import ostie.core.app.colourHex
import ostie.core.app.formatSurface
import ostie.core.app.length
import ostie.core.app.placesOf
import ostie.core.design.Design
import ostie.core.grid.CoordinateFormat
import ostie.core.grid.LatLon
import ostie.core.map.LayerList
import ostie.core.map.MapLayer
import ostie.core.map.MapNight
import ostie.core.map.MapPanelLine
import ostie.core.map.mapPanelLines
import ostie.core.paste.PasteResult
import ostie.core.sky.offsetText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import ostie.core.design.Size as Dimension

/** A line of the mock-up: 54 dp, for gloves (D-64, point 9). The eye button beside a line is 60 dp wide. */
private val ROW = Dimension.LINE.dp
private val EYE = Dimension.EYE_WIDTH.dp

/**
 * The short menu, the lists of my points and tracks and the sheet of each (block I2), drawn after the
 * mock-up. `position` writes a place in the format the app shows; `fromMe` gives the distance and
 * magnetic bearing from my position to a place, `null` without a fix.
 */
@Composable
fun LibraryPanel(
    lib: LibraryController,
    position: (LatLon) -> String,
    fromMe: (LatLon) -> Pair<Double, Double>?,
    walk: (List<LatLon>) -> Int?,
    along: (List<LatLon>) -> PathRelief.Along?,
    modifier: Modifier = Modifier,
) {
    val s = lib.screen ?: return
    val o = (s as? LibraryScreen.Sheet)?.let { lib.objectOf(it.id) }
    val title =
        when (s) {
            LibraryScreen.Menu -> stringResource(R.string.app_name)
            is LibraryScreen.Lists -> stringResource(R.string.my_things)
            is LibraryScreen.Sheet -> o?.name.orEmpty()
            is LibraryScreen.Rename -> stringResource(R.string.rename)
            is LibraryScreen.Confirm -> stringResource(R.string.delete)
            LibraryScreen.Layers -> stringResource(R.string.map_panel_title)
            LibraryScreen.Settings -> stringResource(R.string.settings)
            LibraryScreen.Shown -> stringResource(R.string.shown_on_map)
            is LibraryScreen.Note -> stringResource(settingLabel(s.line))
            is LibraryScreen.Explain -> stringResource(R.string.how_ostie_works)
            is LibraryScreen.Formats -> stringResource(R.string.position_formats)
            is LibraryScreen.Exchange, is LibraryScreen.Sent -> stringResource(R.string.send_paste)
            is LibraryScreen.Choose -> stringResource(R.string.choose_what_to_send)
            is LibraryScreen.Paste, is LibraryScreen.Added -> stringResource(R.string.paste_a_text)
            is MissionScreen -> missionTitle(lib, s)
        }
    // The short menu in landscape: six lines without scrolling (docs/DESIGN.md, *Short menu*).
    val tight = s == LibraryScreen.Menu && landscape()
    Column(modifier.background(Look.SHEET, Look.CORNERS)) {
        Header(
            title,
            back =
                if (s == LibraryScreen.Menu ||
                    s == LibraryScreen.Layers ||
                    s is LibraryScreen.Formats ||
                    // At first start there is nothing to go back to: the button and the cross close it.
                    (s is LibraryScreen.Explain && !s.fromSettings)
                ) {
                    null
                } else {
                    lib::back
                },
            onClose = lib::close,
            height = if (tight) Dimension.SHORT_MENU_HEADER.dp else Dimension.HEADER.dp,
        )
        when (s) {
            LibraryScreen.Menu ->
                Lines(lib.selected) {
                    ShortMenuLine.entries.forEachIndexed { i, line ->
                        item {
                            Line(
                                i == lib.selected,
                                { lib.choose(i) },
                                stringResource(line.label),
                                value = "›",
                                height = if (tight) Dimension.SHORT_MENU_LINE.dp else ROW,
                            )
                        }
                    }
                }
            is LibraryScreen.Lists -> ListScreen(lib, s.tab)
            is LibraryScreen.Sheet -> if (o != null) SheetScreen(lib, o, position, fromMe, walk, along)
            is LibraryScreen.Rename -> RenameScreen(lib, s.text)
            LibraryScreen.Layers -> LayersScreen(lib)
            LibraryScreen.Settings -> SettingsScreen(lib, position)
            LibraryScreen.Shown -> ShownScreen(lib)
            is LibraryScreen.Note ->
                BasicText(
                    if (s.line == SettingLine.About) {
                        aboutText(lib.version())
                    } else {
                        stringResource(R.string.volume_keys_text)
                    },
                    style = lineStyle(),
                    // The credits are longer than a landscape panel.
                    modifier = Modifier.panelScroll(keyScroll(lib)).padding(Dimension.PANEL_PADDING.dp),
                )
            is LibraryScreen.Explain -> ExplainScreen(lib)
            is LibraryScreen.Formats -> FormatsScreen(lib, s.place)
            is MissionScreen -> MissionContent(lib, s, along)
            is LibraryScreen.Exchange -> ExchangeScreen(lib)
            is LibraryScreen.Choose -> ChooseScreen(lib, s)
            is LibraryScreen.Sent -> SentScreen(lib, s)
            is LibraryScreen.Paste -> PasteScreen(lib, s)
            is LibraryScreen.Added -> {
                Note(stringResource(R.string.added_n, s.ids.size), bold = true)
                Lines(lib.selected) {
                    item { Line(lib.selected == 0, { lib.choose(0) }, stringResource(R.string.draw_undo)) }
                    item { Line(lib.selected == 1, { lib.choose(1) }, stringResource(R.string.close)) }
                }
            }
            is LibraryScreen.Confirm -> {
                val name = lib.objectOf(s.sheet.id)?.name.orEmpty()
                Column(
                    Modifier.padding(Dimension.PANEL_PADDING.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BasicText(name, style = lineStyle().copy(fontWeight = FontWeight.Bold))
                    BasicText(stringResource(R.string.delete_for_good), style = lineStyle())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SheetButton(keyLabel("B", stringResource(R.string.cancel)), lib.selected == 0) { lib.choose(0) }
                        SheetButton(stringResource(R.string.delete), lib.selected == 1, Look.ERROR) { lib.choose(1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.ListScreen(
    lib: LibraryController,
    tab: LibraryTab,
) {
    val points = lib.items(LibraryTab.POINTS)
    val tracks = lib.items(LibraryTab.TRACKS)
    val shapes = lib.items(LibraryTab.SHAPES)
    val placed = lib.items(LibraryTab.MEASURES)
    val items =
        when (tab) {
            LibraryTab.POINTS -> points
            LibraryTab.TRACKS -> tracks
            LibraryTab.SHAPES -> shapes
            LibraryTab.MEASURES -> placed
        }
    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Tab(
            stringResource(R.string.tab_points, points.size),
            tab == LibraryTab.POINTS,
            small = true,
        ) { lib.setTab(LibraryTab.POINTS) }
        Tab(
            stringResource(R.string.tab_tracks, tracks.size),
            tab == LibraryTab.TRACKS,
            small = true,
        ) { lib.setTab(LibraryTab.TRACKS) }
        Tab(
            stringResource(R.string.tab_shapes, shapes.size),
            tab == LibraryTab.SHAPES,
            small = true,
        ) { lib.setTab(LibraryTab.SHAPES) }
        Tab(
            stringResource(R.string.tab_measures, placed.size),
            tab == LibraryTab.MEASURES,
            small = true,
        ) { lib.setTab(LibraryTab.MEASURES) }
    }
    if (items.isEmpty()) {
        BasicText(
            stringResource(R.string.nothing_yet),
            style = smallStyle(),
            modifier = Modifier.padding(Dimension.PANEL_PADDING.dp),
        )
        Lines(lib.selected) {
            item { Line(lib.selected == 0, { lib.choose(0) }, stringResource(R.string.send_paste), value = "›") }
        }
        return
    }
    val density = LocalDensity.current.density
    // Distance over bearing at the right of a line: narrow, so that the measure under the name has room.
    val far = stringResource(R.string.distance_over_bearing)
    val angles = lib.settings().angles
    Lines(lib.selected) {
        items.forEachIndexed { i, it ->
            item {
                val on = i == lib.selected
                // Inverted over its whole width, the eye included.
                Row(Modifier.fillMaxWidth().background(if (on) Look.TEXT else Color.Transparent)) {
                    // Read once: the item comes from the core, another module, so no smart cast.
                    val distance = it.distance
                    val bearing = it.bearingDegrees
                    val colour = it.colour
                    val where =
                        if (distance == null || bearing == null) {
                            null
                        } else {
                            String.format(far, formatDistance(distance), angles.format(bearing))
                        }
                    Line(
                        on,
                        { lib.choose(i) },
                        it.name,
                        // What it measures under its name, where it is at its right, as in the search (audit 7). One
                        // value fits beside the distance: an area's surface, a line's length; the sheet gives both, the
                        // perimeter too (F3: tried here, it was cut on a 1440 px wide screen in English).
                        sub =
                            if (tab == LibraryTab.MEASURES) {
                                // A line's length, or the circles of one that has none.
                                it.length?.takeIf { l -> l >= 1 }?.let { l -> measures(null, formatDistance(l)) }
                                    ?: ostie.core.PointRings.text(it.rings)
                            } else {
                                it.surface?.let { s -> measures(formatSurface(s), null) }
                                    ?: measures(null, it.length?.let(::formatDistance))
                            },
                        value = where,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (tab == LibraryTab.POINTS) {
                            val symbol = it.symbol?.ifBlank { null } ?: PointSymbols.POINT
                            val glyph = if (symbol == PointSymbols.CUSTOM) it.glyph else null
                            val image =
                                remember(symbol, glyph) { SymbolIcons.bitmap(symbol, glyph, density).asImageBitmap() }
                            Image(image, contentDescription = null, modifier = Modifier.size(30.dp))
                        } else if (colour != null) {
                            ShapeIcon(it.surface != null, colour)
                        } else if (tab == LibraryTab.MEASURES) {
                            Icon(R.drawable.ic_ruler)
                        } else {
                            Icon(R.drawable.ic_track)
                        }
                    }
                    Box(
                        Modifier
                            .width(EYE)
                            .heightIn(min = ROW)
                            .clickable { lib.eye(i) },
                        contentAlignment = Alignment.Center,
                    ) {
                        CompositionLocalProvider(LocalInk provides if (on) Look.INVERTED else null) {
                            Icon(
                                R.drawable.ic_eye,
                                Modifier.alpha(if (it.shown) 1f else Design.HIDDEN_ALPHA),
                                stringResource(R.string.on_the_map),
                            )
                        }
                    }
                }
            }
        }
        item {
            val label = if (items.any { it.shown }) R.string.hide_all else R.string.show_all
            Line(items.size == lib.selected, { lib.choose(items.size) }, keyLabel("X", stringResource(label))) {
                Icon(R.drawable.ic_eye)
            }
        }
        item {
            val i = items.size + 1
            Line(i == lib.selected, { lib.choose(i) }, stringResource(R.string.send_paste), value = "›") {
                Icon(R.drawable.ic_share)
            }
        }
    }
}

/**
 * Climb, descent, walking time and profile along a line or a recorded track (F7, D-108), read leg by leg off the
 * main thread: a track has thousands of points. Where the relief does not cover the whole way, no figure.
 */
@Composable
private fun PathSheet(
    places: List<LatLon>,
    along: (List<LatLon>) -> PathRelief.Along?,
) {
    val read by produceState<Pair<PathRelief.Along?, Boolean>>(null to false, places) {
        value = withContext(Dispatchers.Default) { along(places) } to true
    }
    val (relief, done) = read
    val pad = Modifier.padding(horizontal = Dimension.PANEL_PADDING.dp, vertical = 2.dp)
    if (relief == null) {
        if (done &&
            places.size > 1
        ) {
            BasicText(stringResource(R.string.climb_unknown), style = smallStyle(), modifier = pad)
        }
        return
    }
    BasicText(
        stringResource(R.string.climb, relief.climb.up.roundToInt(), relief.climb.down.roundToInt()),
        style = smallStyle(),
        modifier = pad,
    )
    Walking.minutes(relief.lengthMeters, relief.climb)?.let {
        BasicText(stringResource(R.string.walk, Walking.text(it)), style = smallStyle(), modifier = pad)
    }
    Profile(relief.elevations, relief.distances, null, pad.height(54.dp).fillMaxWidth())
}

@Composable
private fun ColumnScope.SheetScreen(
    lib: LibraryController,
    o: ostie.core.MapObject,
    position: (LatLon) -> String,
    fromMe: (LatLon) -> Pair<Double, Double>?,
    walk: (List<LatLon>) -> Int?,
    along: (List<LatLon>) -> PathRelief.Along?,
) {
    val objects = lib.objects()
    val places = placesOf(o, objects)
    val area = o.kind == ostie.core.Kinds.AREA
    val big =
        when (LibraryTab.of(o.kind)) {
            LibraryTab.MEASURES ->
                ostie.core.PlacedMeasures
                    .length(o, objects)
                    .takeIf { it >= 1 }
                    ?.let { measures(null, formatDistance(it)) }
                    ?: stringResource(R.string.circles_only)
            LibraryTab.POINTS -> places.firstOrNull()?.let(position)
            LibraryTab.TRACKS -> measures(null, formatDistance(length(places)))
            LibraryTab.SHAPES ->
                measures(
                    ostie.core.Shapes
                        .surface(places)
                        .takeIf { area }
                        ?.let(::formatSurface),
                    formatDistance(ostie.core.Shapes.length(places, closed = area)),
                )
        }
    big?.let {
        BasicText(
            it,
            style = lineStyle().copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = Dimension.PANEL_PADDING.dp),
        )
    }
    if (o.kind == ostie.core.Kinds.MEASURE) {
        ostie.core.PlacedMeasures
            .tiedTo(o, objects)
            ?.let {
                BasicText(
                    stringResource(R.string.tied_to, it.name.orEmpty()),
                    style = smallStyle(),
                    modifier = Modifier.padding(horizontal = Dimension.PANEL_PADDING.dp, vertical = 2.dp),
                )
            }
    }
    if (LibraryTab.of(o.kind) == LibraryTab.POINTS) {
        places.firstOrNull()?.let(fromMe)?.let { (d, b) ->
            BasicText(
                stringResource(R.string.from_me, formatDistance(d), lib.settings().angles.format(b)),
                style = smallStyle(),
                modifier = Modifier.padding(horizontal = Dimension.PANEL_PADDING.dp, vertical = 2.dp),
            )
        }
    }
    // The walking time (F3): from me to a point; along a line; around an area. None outside the relief.
    if (o.kind == ostie.core.Kinds.TRACK || o.kind == ostie.core.Kinds.LINE) {
        PathSheet(places, along)
    } else if (places.isNotEmpty() && o.kind != ostie.core.Kinds.MEASURE) {
        val path = if (area) places + places.first() else places
        walk(path)?.let {
            BasicText(
                stringResource(
                    R.string.walk,
                    ostie.core.app.Walking
                        .text(it),
                ),
                style = smallStyle(),
                modifier = Modifier.padding(horizontal = Dimension.PANEL_PADDING.dp, vertical = 2.dp),
            )
        }
    }
    val yes = stringResource(R.string.state_yes)
    val no = stringResource(R.string.state_no)
    Lines(lib.selected) {
        lib.actions(o).forEachIndexed { i, action ->
            item {
                Line(
                    i == lib.selected,
                    { lib.choose(i) },
                    stringResource(action.label),
                    value =
                        when (action) {
                            SheetAction.ON_MAP -> if (o.id in lib.hidden) no else yes
                            SheetAction.SYMBOL, SheetAction.RENAME -> "›"
                            SheetAction.CIRCLES -> ostie.core.PointRings.text(ostie.core.PlacedMeasures.rings(o))
                            SheetAction.COLOUR -> stringResource(colourLabel(o.colour))
                            SheetAction.RINGS ->
                                ostie.core.PointRings
                                    .read(o.fields[ostie.core.Fields.RINGS])
                                    .takeIf { it.isNotEmpty() }
                                    ?.let(ostie.core.PointRings::text)
                                    ?: no
                            SheetAction.SECTOR ->
                                lib.sectorEdges(o)?.let { (a, b, range) ->
                                    val angles = lib.settings().angles
                                    stringResource(
                                        R.string.sector_value,
                                        angles.format(a),
                                        angles.format(b),
                                        formatDistance(range.toDouble()),
                                    )
                                } ?: no
                            else -> null
                        },
                    colour = if (action == SheetAction.DELETE) Look.ERROR else Look.TEXT,
                )
            }
        }
    }
}

/**
 * The Map panel (D-104): the layers, top first, each with its handle (drag it up or down for the order), its name
 * and how much of it is seen, its box (shown or not), − and +; then what is drawn over every map, then the ways to
 * more maps.
 */
@Composable
private fun ColumnScope.LayersScreen(lib: LibraryController) {
    val l = lib.layers()
    val yes = stringResource(R.string.state_yes)
    val no = stringResource(R.string.state_no)
    val listed = lib.listedLayers()
    Section(stringResource(R.string.what_i_see), first = true)
    Lines(lib.selected) {
        mapPanelLines(listed).forEachIndexed { i, line ->
            item(key = (line as? MapPanelLine.Layer)?.key ?: line.toString()) {
                val on = i == lib.selected
                val choose = { lib.choose(i) }
                when (line) {
                    is MapPanelLine.Layer -> LayerRow(lib, listed, i, on)
                    MapPanelLine.Grid ->
                        Line(
                            on,
                            choose,
                            stringResource(R.string.menu_grid),
                            value = if (l.grid) yes else no,
                        )
                    MapPanelLine.Relief ->
                        Line(
                            on,
                            choose,
                            stringResource(R.string.layer_relief),
                            value = if (l.relief) yes else no,
                        )
                    MapPanelLine.Contours ->
                        Line(on, choose, stringResource(R.string.layer_contours), value = if (l.contours) yes else no)
                    MapPanelLine.KeepArea -> Line(on, choose, stringResource(R.string.keep_this_area), value = "›")
                    MapPanelLine.AllMyMaps -> Line(on, choose, stringResource(R.string.all_my_maps), value = "›")
                }
            }
        }
    }
}

/** One layer: the handle, its name and percent, its box, − and +. Every target is a full line high, for gloves. */
@Composable
private fun LayerRow(
    lib: LibraryController,
    listed: List<MapLayer>,
    index: Int,
    on: Boolean,
) {
    val layer = listed[index]
    val name =
        when (layer.key) {
            LayerList.MAP -> stringResource(R.string.layer_map)
            LayerList.LINES -> stringResource(R.string.layer_map_lines)
            else -> lib.layerName(layer.key)
        }
    val ink = if (on) Look.INVERTED else Look.TEXT
    // The drag follows the layer, not the place it started from: its line moves under the finger.
    val now by rememberUpdatedState(index)
    val count by rememberUpdatedState(listed.size)
    val step = with(LocalDensity.current) { ROW.toPx() }
    val drag = stringResource(R.string.layer_drag)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ROW)
            .background(if (on) Look.TEXT else Color.Transparent)
            .clickable { lib.choose(index) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalInk provides if (on) Look.INVERTED else null) {
            Box(
                Modifier
                    .size(ROW)
                    .semantics { contentDescription = "$drag: $name" }
                    .pointerInput(layer.key) {
                        var moved = 0f
                        detectVerticalDragGestures(onDragStart = { moved = 0f }) { change, dy ->
                            change.consume()
                            moved += dy
                            if (moved > step / 2 && now < count - 1) {
                                lib.moveLayer(now, now + 1)
                                moved -= step
                            } else if (moved < -step / 2 && now > 0) {
                                lib.moveLayer(now, now - 1)
                                moved += step
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                BasicText("≡", style = lineStyle().copy(color = ink, fontSize = lineStyle().fontSize * 1.6f))
            }
            Column(Modifier.weight(1f)) {
                // A long source name takes two lines rather than be cut.
                BasicText(name, style = lineStyle().copy(color = ink), maxLines = 2, overflow = TextOverflow.Ellipsis)
                BasicText("${layer.percent} %", style = smallStyle().copy(color = if (on) ink else Look.MUTED))
            }
            Box(
                Modifier.size(ROW).clickable { lib.toggleLayer(index) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(28.dp).border(2.dp, ink, Look.CORNERS),
                    contentAlignment = Alignment.Center,
                ) {
                    if (layer.shown) BasicText("✓", style = lineStyle().copy(color = ink, fontWeight = FontWeight.Bold))
                }
            }
            Square("−", ROW, ink) { lib.percent(-1, index) }
            Square("+", ROW, ink) { lib.percent(1, index) }
        }
    }
}

@Composable
private fun ColumnScope.SettingsScreen(
    lib: LibraryController,
    position: (LatLon) -> String,
) {
    val a = lib.settings()
    val yes = stringResource(R.string.state_yes)
    val no = stringResource(R.string.state_no)
    val lines = settingLines()
    Lines(lib.selected) {
        lines.forEachIndexed { i, line ->
            item {
                // A small title above the first line of each part.
                when {
                    i == 0 -> Section(R.string.menu_theme, first = true)
                    line is SettingLine.Format && lines[i - 1] !is SettingLine.Format ->
                        Section(
                            R.string.position_format,
                        )
                    line is SettingLine.Angles && lines[i - 1] !is SettingLine.Angles -> Section(R.string.angles)
                    line == SettingLine.Grid -> Section(R.string.on_the_map)
                    line == SettingLine.OverLock -> Section(R.string.this_phone)
                }
                // The theme names are written for *Theme: day*; on a line of their own they take a capital.
                val label = stringResource(settingLabel(line)).replaceFirstChar { it.uppercase() }
                val on = i == lib.selected
                val choose = { lib.choose(i) }
                when (line) {
                    is SettingLine.ThemeLine ->
                        Line(
                            on,
                            choose,
                            label,
                            value =
                                if (line.theme ==
                                    a.theme
                                ) {
                                    "✓"
                                } else {
                                    null
                                },
                        )
                    is SettingLine.Format ->
                        Line(
                            on,
                            choose,
                            label,
                            sub = lib.crosshair()?.let { line.format.format(it) },
                            value = if (line.format == a.format) "✓" else null,
                        )
                    is SettingLine.Angles ->
                        Line(on, choose, label, value = if (line.unit == a.angles) "✓" else null)
                    SettingLine.Grid -> Line(on, choose, label, value = if (a.grid) yes else no)
                    // What it gives away stays written right under it.
                    SettingLine.OverLock ->
                        Line(
                            on,
                            choose,
                            label,
                            sub = stringResource(R.string.lock_screen_warning),
                            value = if (a.overLock) yes else no,
                            subLines = 3,
                        )
                    SettingLine.Shown, SettingLine.VolumeKeys, SettingLine.Explain, SettingLine.About ->
                        Line(on, choose, label, value = "›")
                }
            }
        }
    }
}

/** *What is shown on the map* (D-76): the readout under the position, then the pills of the sun and moon. */
@Composable
private fun ColumnScope.ShownScreen(lib: LibraryController) {
    val settings = lib.settings()
    val shown = settings.readout
    val yes = stringResource(R.string.state_yes)
    val no = stringResource(R.string.state_no)
    Lines(lib.selected) {
        ReadoutItem.entries.forEachIndexed { i, readout ->
            item {
                if (i == 0) Section(R.string.under_the_position, first = true)
                Line(
                    i == lib.selected,
                    { lib.choose(i) },
                    stringResource(readoutLabel(readout)),
                    value = if (readout in shown) yes else no,
                )
            }
        }
        val pills = ReadoutItem.entries.size
        SkyPill.entries.forEachIndexed { i, pill ->
            item {
                if (i == 0) Section(R.string.status_pills)
                Line(
                    pills + i == lib.selected,
                    { lib.choose(pills + i) },
                    stringResource(pillLabel(pill)),
                    value = if (pill in settings.pills) yes else no,
                )
            }
        }
        val offset = pills + SkyPill.entries.size
        item {
            Line(
                offset == lib.selected,
                { lib.choose(offset) },
                stringResource(R.string.sky_hunting_offset),
                value = offsetText(settings.huntingOffset),
            )
        }
    }
}

@Composable
private fun ColumnScope.FormatsScreen(
    lib: LibraryController,
    place: LatLon,
) {
    val shown = lib.settings().format
    Lines(lib.selected) {
        CoordinateFormat.entries.forEachIndexed { i, f ->
            item {
                Line(
                    i == lib.selected,
                    { lib.select(i) },
                    f.format(place),
                    sub = stringResource(formatLabel(f)),
                    value = if (f == shown) "✓" else null,
                )
            }
        }
    }
    Row(Modifier.padding(Dimension.PANEL_PADDING.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SheetButton(keyLabel("A", stringResource(R.string.copy)), true) { lib.copyFormat() }
        SheetButton(keyLabel("X", stringResource(R.string.show)), false) { lib.showFormat() }
    }
}

@Composable
private fun ColumnScope.ExchangeScreen(lib: LibraryController) {
    val count = lib.sendable().size
    Lines(lib.selected) {
        ExchangeLine.entries.forEachIndexed { i, line ->
            item {
                Line(
                    i == lib.selected,
                    { lib.choose(i) },
                    stringResource(line.label),
                    sub =
                        when (line) {
                            ExchangeLine.SEND_EVERYTHING -> pluralStringResource(R.plurals.n_elements, count, count)
                            ExchangeLine.PASTE -> stringResource(R.string.paste_a_text_sub)
                            ExchangeLine.CHOOSE -> null
                        },
                    value = "›",
                ) { Icon(if (line == ExchangeLine.PASTE) R.drawable.ic_copy else R.drawable.ic_share) }
            }
        }
    }
    // A text has no place for circles or a tie (ADR 0006): say so rather than leave them out in silence.
    if (lib.hasPlacedMeasures()) Note(stringResource(R.string.measures_not_sent))
}

@Composable
private fun ColumnScope.ChooseScreen(
    lib: LibraryController,
    s: LibraryScreen.Choose,
) {
    val all = lib.sendable()
    Lines(lib.selected) {
        all.forEachIndexed { i, o ->
            item {
                Line(
                    i == lib.selected,
                    { lib.choose(i) },
                    o.name.orEmpty(),
                    sub = pluralStringResource(kindLabel(o.kind), 1, 1).substringAfter(' '),
                    value = if (o.id in s.ticked) "✓" else "○",
                )
            }
        }
        item {
            Line(
                all.size == lib.selected,
                { lib.choose(all.size) },
                stringResource(R.string.send_ticked, s.ticked.size),
                value = "›",
            ) { Icon(R.drawable.ic_share) }
        }
    }
}

@Composable
private fun ColumnScope.SentScreen(
    lib: LibraryController,
    s: LibraryScreen.Sent,
) {
    if (s.pieces.isEmpty()) {
        Note(stringResource(if (s.mission != null) R.string.too_long_mission else R.string.too_long))
        return
    }
    val n = s.pieces.size
    Note(stringResource(R.string.copied_messages, pluralStringResource(R.plurals.messages, n, n)), bold = true)
    Lines(lib.selected) {
        item {
            Line(lib.selected == 0, { lib.choose(0) }, keyLabel("A", stringResource(R.string.share_in_a_message))) {
                Icon(R.drawable.ic_share)
            }
        }
        item {
            Line(
                lib.selected == 1,
                { lib.choose(1) },
                stringResource(R.string.copy_again),
            ) { Icon(R.drawable.ic_copy) }
        }
        if (n > 1) {
            s.pieces.forEachIndexed { k, piece ->
                item {
                    val i = k + 2
                    // Inside the first message's item, so that item numbers stay those of the lines.
                    if (k == 0) Section(R.string.one_by_one)
                    val on = i == lib.selected
                    Row(Modifier.fillMaxWidth().background(if (on) Look.TEXT else Color.Transparent)) {
                        Line(
                            on,
                            { lib.choose(i) },
                            stringResource(R.string.message_k_of_n, k + 1, n),
                            sub = piece,
                            subLines = 2,
                            modifier = Modifier.weight(1f),
                        ) { Icon(R.drawable.ic_copy) }
                        // A shares this message alone; the line itself copies it.
                        Box(
                            Modifier.width(EYE).heightIn(min = ROW).clickable {
                                lib.select(i)
                                lib.shareSelected()
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            CompositionLocalProvider(LocalInk provides if (on) Look.INVERTED else null) {
                                Icon(R.drawable.ic_share, description = stringResource(R.string.share_in_a_message))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PasteScreen(
    lib: LibraryController,
    s: LibraryScreen.Paste,
) {
    val preview = s.preview
    if (preview == null) {
        when (val r = s.result) {
            is PasteResult.Waiting -> {
                Note(
                    stringResource(R.string.messages_here, r.pieces - r.missing.size - r.damaged.size, r.pieces),
                    bold = true,
                )
                if (r.missing.isNotEmpty()) {
                    Note(
                        stringResource(R.string.messages_missing, r.missing.joinToString(", ")),
                    )
                }
                if (r.damaged.isNotEmpty()) {
                    Note(
                        stringResource(R.string.messages_damaged, r.damaged.joinToString(", ")),
                        Look.ERROR,
                    )
                }
            }
            PasteResult.NewerVersion -> Note(stringResource(R.string.newer_version))
            PasteResult.Damaged -> Note(stringResource(R.string.text_damaged), Look.ERROR)
            else -> Note(stringResource(R.string.nothing_found))
        }
        Lines(lib.selected) {
            item {
                Line(lib.selected == 0, {
                    lib.choose(0)
                }, keyLabel("A", stringResource(R.string.paste_again))) { Icon(R.drawable.ic_copy) }
            }
            item { Line(lib.selected == 1, { lib.choose(1) }, keyLabel("B", stringResource(R.string.cancel))) }
        }
        return
    }
    val unreadable = (s.result as? PasteResult.Complete)?.unreadable ?: 0
    if (preview.toAdd.isEmpty()) {
        Note(stringResource(R.string.nothing_new), bold = true)
    } else {
        val counts =
            listOf(Kinds.POI, Kinds.LINE, Kinds.AREA, Kinds.TRACK, Kinds.MISSION).mapNotNull { kind ->
                val n = preview.toAdd.count { it.kind == kind }
                if (n == 0) null else pluralStringResource(kindLabel(kind), n, n)
            }
        Note(stringResource(R.string.to_add, counts.joinToString(", ")), bold = true)
    }
    if (preview.already.isNotEmpty()) Note(stringResource(R.string.already_here, preview.already.size))
    if (unreadable > 0) Note(stringResource(R.string.cannot_draw, unreadable))
    Lines(lib.selected) {
        if (preview.toAdd.isEmpty()) {
            item { Line(true, { lib.choose(0) }, stringResource(R.string.close)) }
        } else {
            item {
                Line(lib.selected == 0, {
                    lib.choose(0)
                }, keyLabel("A", stringResource(R.string.add)), value = "${preview.toAdd.size}")
            }
            item { Line(lib.selected == 1, { lib.choose(1) }, stringResource(R.string.see_them_on_map)) }
            item { Line(lib.selected == 2, { lib.choose(2) }, keyLabel("B", stringResource(R.string.cancel))) }
        }
    }
}

private fun kindLabel(kind: String): Int =
    when (kind) {
        Kinds.LINE -> R.plurals.n_lines
        Kinds.AREA -> R.plurals.n_areas
        Kinds.TRACK -> R.plurals.n_tracks
        Kinds.MISSION -> R.plurals.n_missions
        else -> R.plurals.n_points
    }

/** A short text above the lines of a screen. */
@Composable
internal fun Note(
    text: String,
    colour: Color = Look.TEXT,
    bold: Boolean = false,
) = BasicText(
    text,
    style = lineStyle().copy(color = colour, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
    modifier = Modifier.padding(horizontal = Dimension.PANEL_PADDING.dp, vertical = 6.dp),
)

@Composable
private fun Section(
    @StringRes title: Int,
    first: Boolean = false,
) = Section(stringResource(title), first)

/**
 * The one kind of heading inside a panel (DESIGN.md, *Panel* → *Section header*): small, bold, `muted`, in sentence
 * case, set in from the lines' words, under a rule that the first header of a panel goes without. It is not a line:
 * never selected, does nothing.
 */
@Composable
internal fun Section(
    title: String,
    first: Boolean = false,
    modifier: Modifier = Modifier,
) = Column(modifier.fillMaxWidth()) {
    if (!first) {
        Spacer(Modifier.height(Dimension.SECTION_ABOVE.dp))
        Box(Modifier.fillMaxWidth().height(Dimension.RULE.dp).background(Look.palette.line))
    }
    BasicText(
        title,
        style = smallStyle().copy(fontWeight = FontWeight.Bold),
        maxLines = 1,
        modifier =
            Modifier.padding(
                start = Dimension.SECTION_INSET.dp,
                top = Dimension.SECTION_UNDER_RULE.dp,
                bottom = Dimension.SECTION_BELOW.dp,
            ),
    )
}

/**
 * The scroll hint of every panel (DESIGN.md, *Panel*): a bar at the right edge for as long as there is more than
 * is seen, its length the share that is seen. Comes before [verticalScroll], so that it is drawn over what is seen.
 */
internal fun Modifier.panelScroll(state: ScrollState) =
    drawWithContent {
        drawContent()
        if (state.maxValue in 1 until Int.MAX_VALUE) {
            scrollBar(size.height + state.maxValue, state.value / state.maxValue.toFloat())
        }
    }.verticalScroll(state)

/** The scroll hint of a lazy list, its length from the lines' average height (they are nearly all one height). */
internal fun Modifier.scrollHint(state: LazyListState) =
    drawWithContent {
        drawContent()
        val info = state.layoutInfo
        val shown = info.visibleItemsInfo
        if (shown.isEmpty() || !(state.canScrollForward || state.canScrollBackward)) return@drawWithContent
        val average = shown.sumOf { it.size } / shown.size.toFloat()
        val all = maxOf(average * info.totalItemsCount, size.height + 1f)
        val top = state.firstVisibleItemIndex * average + state.firstVisibleItemScrollOffset
        scrollBar(all, if (state.canScrollForward) top / (all - size.height) else 1f)
    }

private fun DrawScope.scrollBar(
    all: Float,
    at: Float,
) {
    val seen = size.height
    val width = Dimension.SCROLL_BAR.dp.toPx()
    val length = maxOf(Dimension.SCROLL_BAR_MIN.dp.toPx(), seen * seen / all).coerceAtMost(seen)
    drawRoundRect(
        Look.MUTED,
        Offset(size.width - width - 3.dp.toPx(), at.coerceIn(0f, 1f) * (seen - length)),
        androidx.compose.ui.geometry
            .Size(width, length),
        CornerRadius(width / 2),
    )
}

/** What a line, a track or an area measures, each value with its name: never two bare numbers side by side. */
@Composable
internal fun measures(
    surface: String?,
    length: String?,
): String? =
    when {
        surface != null && length != null -> stringResource(R.string.measure_area, surface, length)
        length != null -> stringResource(R.string.measure_length, length)
        surface != null -> stringResource(R.string.measure_surface, surface)
        else -> null
    }

@Composable
internal fun RenameScreen(
    lib: LibraryController,
    text: String,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val done = {
        keyboard?.hide()
        lib.confirm()
    }
    Column(Modifier.padding(Dimension.PANEL_PADDING.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicTextField(
            text,
            lib::setName,
            Modifier
                .fillMaxWidth()
                .background(Look.RAISED, Look.CORNERS)
                .padding(12.dp)
                .focusRequester(focus),
            textStyle = lineStyle(),
            cursorBrush = SolidColor(Look.TEXT),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { done() }),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetButton(keyLabel("A", stringResource(R.string.ok)), true, onClick = done)
            SheetButton(keyLabel("B", stringResource(R.string.cancel)), false) {
                keyboard?.hide()
                lib.back()
            }
        }
    }
    // The keyboard comes up at once: typing a name needs it (D-27).
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
internal fun Header(
    title: String,
    back: (() -> Unit)?,
    onClose: () -> Unit,
    height: Dp = Dimension.HEADER.dp,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = height).lineBelow(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) Square("‹", height, onClick = back) else Box(Modifier.width(Dimension.PANEL_PADDING.dp))
        BasicText(
            title,
            style = lineStyle().copy(fontSize = Look.TITLE, fontWeight = FontWeight.Bold),
            // A long title takes two lines rather than shrink or be cut.
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Square("✕", height, onClick = onClose)
    }
}

/** A 52 dp touch target with one sign in it: back and close of the header. */
@Composable
internal fun Square(
    sign: String,
    size: Dp = Dimension.HEADER.dp,
    colour: Color = Look.TEXT,
    onClick: () -> Unit,
) {
    Box(Modifier.size(size).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        BasicText(sign, style = lineStyle().copy(color = colour, fontWeight = FontWeight.Bold))
    }
}

/** The lines of a screen, scrolled so that the one selected by the keys is always in sight. */
@Composable
internal fun ColumnScope.Lines(
    selected: Int,
    content: LazyListScope.() -> Unit,
) {
    val list = rememberLazyListState()
    LaunchedEffect(selected) {
        val info = list.layoutInfo
        val seen = info.visibleItemsInfo.firstOrNull { it.index == selected }
        if (seen == null || seen.offset < 0 || seen.offset + seen.size > info.viewportEndOffset) {
            list.animateScrollToItem((selected - 1).coerceAtLeast(0))
        }
    }
    LazyColumn(Modifier.weight(1f, fill = false).scrollHint(list), state = list, content = content)
}

@Composable
internal fun Line(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    sub: String? = null,
    value: String? = null,
    colour: Color = Look.TEXT,
    modifier: Modifier = Modifier.fillMaxWidth(),
    subLines: Int = 1,
    height: Dp = ROW,
    icon: (@Composable () -> Unit)? = null,
) {
    // The line the keys are on is inverted over its whole width; *Delete* keeps its red as the ground.
    val ink = if (selected) Look.INVERTED else null
    Row(
        modifier
            .heightIn(min = height)
            .background(if (selected) colour else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = Dimension.PANEL_PADDING.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalInk provides ink) {
            icon?.invoke()
            Column(Modifier.weight(1f)) {
                BasicText(label, style = lineStyle().copy(color = ink ?: colour), maxLines = 1)
                if (!sub.isNullOrEmpty()) {
                    BasicText(sub, style = smallStyle().copy(color = ink ?: Look.MUTED), maxLines = subLines)
                }
            }
            value?.let {
                BasicText(
                    it,
                    style =
                        lineStyle().copy(
                            color = ink ?: Look.TEXT,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                        ),
                )
            }
        }
    }
}

@Composable
internal fun RowScope.Tab(
    label: String,
    on: Boolean,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .weight(1f)
            .touchable()
            .background(Look.RAISED, Look.CORNERS)
            .chosen(on)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            // Four tabs share the width of a 360 dp phone: the small size keeps "Measures 2" on one line.
            style =
                lineStyle().copy(
                    fontSize = if (small) Look.SMALL else Look.LINE,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                ),
        )
    }
}

@Composable
internal fun SheetButton(
    label: String,
    selected: Boolean,
    colour: Color = Look.TEXT,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .touchable()
            .background(if (selected) colour else Look.RAISED, Look.CORNERS)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style = lineStyle().copy(color = if (selected) Look.INVERTED else colour, fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
private fun Icon(
    @DrawableRes id: Int,
    modifier: Modifier = Modifier,
    description: String? = null,
) = Image(
    painterResource(id),
    description,
    modifier.size(26.dp),
    colorFilter =
        ColorFilter.tint(
            LocalInk.current ?: Look.TEXT,
        ),
)

/** The rule under a panel's header: the lines have none (DESIGN.md, *Line*). */
private fun Modifier.lineBelow() =
    drawBehind {
        drawLine(Look.palette.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    }

@Composable
private fun landscape() = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

internal fun lineStyle() = TextStyle(color = Look.TEXT, fontSize = Look.LINE, fontFeatureSettings = Look.DIGITS)

internal fun smallStyle() = TextStyle(color = Look.MUTED, fontSize = Look.SMALL, fontFeatureSettings = Look.DIGITS)

/** A line or an area in its own colour, in the night colours of the map (`MapNight.overlay`), as drawn on it. */
@Composable
private fun ShapeIcon(
    area: Boolean,
    colour: String,
) = Image(
    painterResource(if (area) R.drawable.ic_area else R.drawable.ic_line),
    null,
    Modifier.size(26.dp),
    colorFilter =
        ColorFilter.tint(
            Color(android.graphics.Color.parseColor(MapNight.overlay(colourHex(colour), Look.theme.map))),
        ),
)

/**
 * Which build this is, as the iPhone says it: *Build f0c88e5 · 13 Dec 2026*, and *with local changes* when tracked
 * files differed from the commit. Hugo could not tell builds apart: every one was 0.1.0-dev.
 */
@Composable
private fun buildText(): String {
    val day =
        runCatching {
            LocalDate.parse(BuildConfig.BUILD_DAY).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        }.getOrDefault(BuildConfig.BUILD_DAY)
    val text = stringResource(R.string.build, BuildConfig.COMMIT, day)
    return if (BuildConfig.CHANGED) "$text (${stringResource(R.string.build_changed)})" else text
}

/** The scroll of a page of text, moved by up and down too: each step of `lib.textScroll` is a third of the panel's height. */
@Composable
private fun keyScroll(lib: LibraryController): ScrollState {
    val state = rememberScrollState()
    val step = with(LocalDensity.current) { 120.dp.toPx() }
    var seen by remember { mutableStateOf(lib.textScroll) }
    LaunchedEffect(lib.textScroll) {
        val by = lib.textScroll - seen
        seen = lib.textScroll
        state.animateScrollBy(by * step)
    }
    return state
}

/**
 * The screen that explains the app (D-114): the sections of the core, each a bold title and its lines, in a scroll,
 * and one button under it that closes it. The button is always in sight; the header's cross closes everything.
 */
@Composable
private fun ExplainScreen(lib: LibraryController) {
    val resources = LocalContext.current.resources
    val pkg = LocalContext.current.packageName

    @Composable
    fun words(key: String) = stringResource(resources.getIdentifier(key, "string", pkg))
    Column {
        Column(
            Modifier
                .weight(1f, fill = false)
                .panelScroll(keyScroll(lib))
                .padding(Dimension.PANEL_PADDING.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (section in Explain.sections) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(words(section.titleKey), style = lineStyle().copy(fontWeight = FontWeight.Bold))
                    BasicText(words(section.bodyKey), style = lineStyle())
                }
            }
        }
        Row(Modifier.padding(Dimension.PANEL_PADDING.dp)) {
            SheetButton(keyLabel("A", stringResource(R.string.explain_close)), lib.selected == 0) { lib.confirm() }
        }
    }
}

/** *About, licences*: the version, the licence, and everyone credited, from the core as on iPhone (D-90). */
@Composable
private fun aboutText(version: String): String =
    listOf(
        stringResource(R.string.about_text, version) + "\n" + buildText(),
        stringResource(R.string.about_map_data),
        Credits.mapData.joinToString("\n") { it.text },
        stringResource(R.string.about_software),
        (Credits.software + Credit("Jetpack Compose and AndroidX", "Apache 2.0")).joinToString("\n") { it.text },
    ).joinToString("\n\n")
