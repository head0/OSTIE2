package ostie.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ostie.core.Itinerary
import ostie.core.ItineraryKind
import ostie.core.Mission
import ostie.core.Missions
import ostie.core.OnTheWay
import ostie.core.Pace
import ostie.core.Plan
import ostie.core.Shapes
import ostie.core.Stretch
import ostie.core.app.PathRelief
import ostie.core.app.Walking
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import ostie.core.design.Size as Dimension

/** The title of a screen of Menu › Missions. */
@Composable
internal fun missionTitle(
    lib: LibraryController,
    s: MissionScreen,
): String =
    when (s) {
        MissionScreen.All -> stringResource(R.string.missions)
        is MissionScreen.Open ->
            lib.missions
                .mission(s.id)
                ?.name
                .orEmpty()
        is MissionScreen.Add -> stringResource(R.string.add_itinerary)
        is MissionScreen.Pick -> stringResource(R.string.take_my_line)
        is MissionScreen.Sheet ->
            lib.missions
                .mission(s.mission)
                ?.itineraries
                ?.firstOrNull { it.line == s.line }
                ?.let { stringResource(titleOf(it.kind)) }
                .orEmpty()
        is MissionScreen.BeforeYouGo -> stringResource(R.string.before_you_go)
        is MissionScreen.Rename -> stringResource(R.string.rename)
        is MissionScreen.Delete -> stringResource(R.string.delete)
        MissionScreen.Following ->
            lib.missions.follower
                ?.way()
                ?.first
                ?.name
                .orEmpty()
        is MissionScreen.Done -> stringResource(R.string.follow_ended)
    }

/** Menu › Missions (F5a, `docs/DESIGN-missions.md`, pictures 2 to 15), inside the short menu's panel. */
@Composable
internal fun ColumnScope.MissionContent(
    lib: LibraryController,
    s: MissionScreen,
    along: (List<ostie.core.grid.LatLon>) -> PathRelief.Along?,
) {
    val missions = lib.missions
    when (s) {
        MissionScreen.All -> {
            val all = missions.all()
            Lines(lib.selected) {
                all.forEachIndexed { i, m ->
                    item { Line(i == lib.selected, { lib.choose(i) }, m.name, sub = listSub(m), value = "›") }
                }
                item {
                    Line(
                        all.size == lib.selected,
                        { lib.choose(all.size) },
                        stringResource(R.string.new_mission),
                        value = "›",
                    )
                }
            }
        }
        is MissionScreen.Open -> missions.mission(s.id)?.let { OpenScreen(lib, s, it, along) }
        is MissionScreen.Add -> AddScreen(lib, s)
        is MissionScreen.Pick -> {
            val choices = missions.lineChoices(s.add.mission)
            if (choices.isEmpty()) Note(stringResource(R.string.no_line_to_take))
            Lines(lib.selected) {
                choices.forEachIndexed { i, it ->
                    item {
                        Line(
                            i == lib.selected,
                            { lib.choose(i) },
                            it.name,
                            sub = measures(null, it.length?.let(::formatDistance)),
                        )
                    }
                }
            }
        }
        is MissionScreen.Sheet -> missions.mission(s.mission)?.let { SheetScreen(lib, s, it, along) }
        is MissionScreen.BeforeYouGo -> missions.mission(s.mission)?.let { BeforeYouGoScreen(lib, it, along) }
        is MissionScreen.Rename -> RenameScreen(lib, s.text)
        MissionScreen.Following -> FollowingScreen(lib)
        is MissionScreen.Done -> DoneScreen(s)
        is MissionScreen.Delete -> {
            Column(Modifier.padding(Dimension.PANEL_PADDING.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicText(
                    missions.mission(s.mission)?.name.orEmpty(),
                    style = lineStyle().copy(fontWeight = FontWeight.Bold),
                )
                BasicText(stringResource(R.string.delete_for_good), style = lineStyle())
                BasicText(stringResource(R.string.mission_lines_stay), style = smallStyle())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetButton(keyLabel("B", stringResource(R.string.cancel)), lib.selected == 0) { lib.choose(0) }
                    SheetButton(stringResource(R.string.delete), lib.selected == 1, Look.ERROR) { lib.choose(1) }
                }
            }
        }
    }
}

@Composable
private fun listSub(m: Mission): String {
    val count = pluralStringResource(R.plurals.n_itineraries, m.itineraries.size, m.itineraries.size)
    val main = m.main ?: return stringResource(R.string.mission_sub_no_main, count)
    return stringResource(R.string.mission_sub, formatDistance(Shapes.length(main.path, closed = false)), count)
}

/** The relief along every itinerary that is still a line, read off the main thread; `null` until read. */
@Composable
private fun readWays(
    m: Mission,
    along: (List<ostie.core.grid.LatLon>) -> PathRelief.Along?,
): Map<Itinerary, PathRelief.Along?>? {
    val ways = m.itineraries.filter { !it.missing }
    val read by produceState<Map<Itinerary, PathRelief.Along?>?>(null, ways.map { it.path }) {
        value = withContext(Dispatchers.Default) { ways.associateWith { along(it.path) } }
    }
    return read?.takeIf { it.keys == ways.toSet() }
}

@Composable
private fun ColumnScope.OpenScreen(
    lib: LibraryController,
    s: MissionScreen.Open,
    m: Mission,
    along: (List<ostie.core.grid.LatLon>) -> PathRelief.Along?,
) {
    val missions = lib.missions
    val lines = missions.lines(m)
    val ways = readWays(m, along)
    val yes = stringResource(R.string.state_yes)
    val no = stringResource(R.string.state_no)
    val leave = missions.leave(m)
    Lines(lib.selected) {
        lines.forEachIndexed { i, line ->
            val on = i == lib.selected
            val choose = { lib.choose(i) }
            item {
                when (line) {
                    is MissionLine.Way -> {
                        if (line.index == 0) Section(stringResource(R.string.itineraries), first = true)
                        val way = m.itineraries[line.index]
                        Line(on, choose, stringResource(kindOf(way.kind)), sub = waySub(way, ways, m.pace), value = "›")
                    }
                    MissionLine.AddWay -> {
                        if (m.itineraries.isEmpty()) Section(stringResource(R.string.itineraries), first = true)
                        Line(on, choose, stringResource(R.string.add_itinerary), value = "›")
                    }
                    MissionLine.Day -> {
                        Section(stringResource(R.string.leaving))
                        Stepped(
                            on,
                            choose,
                            stringResource(R.string.leave_day),
                            dayText(leave),
                        ) { missions.step(s, it, i) }
                    }
                    MissionLine.Time ->
                        Stepped(
                            on,
                            choose,
                            stringResource(R.string.leave_time),
                            clock(leave),
                        ) { missions.step(s, it, i) }
                    MissionLine.Pace ->
                        Line(
                            on,
                            choose,
                            stringResource(R.string.pace),
                            value = stringResource(paceOf(m.pace)),
                        )
                    MissionLine.Maps -> {
                        Section(stringResource(R.string.on_the_phone))
                        val cover = missions.mapsCover(m)
                        Line(
                            on,
                            choose,
                            stringResource(R.string.cover_maps),
                            value =
                                cover?.let { if (it) yes else no } ?: "–",
                        )
                    }
                    MissionLine.Relief -> {
                        val cover = ways?.takeIf { it.isNotEmpty() }?.values?.all { it != null }
                        Line(
                            on,
                            choose,
                            stringResource(R.string.cover_relief),
                            value =
                                cover?.let { if (it) yes else no } ?: "–",
                        )
                    }
                    MissionLine.Send -> {
                        Section(stringResource(R.string.mission))
                        Line(on, choose, stringResource(R.string.send_the_mission), value = "›")
                    }
                    MissionLine.Rename -> Line(on, choose, stringResource(R.string.rename), value = "›")
                    MissionLine.Delete -> Line(on, choose, stringResource(R.string.delete), colour = Look.ERROR)
                    // The button under the list.
                    MissionLine.BeforeYouGo -> Unit
                }
            }
        }
    }
    Buttons(lib, m, lib.selected == lines.lastIndex) { lib.choose(lines.lastIndex) }
}

/** *Before you go* and *Start*, under the list; Start follows the main itinerary and records the track (F6a). */
@Composable
private fun Buttons(
    lib: LibraryController,
    mission: Mission,
    beforeSelected: Boolean?,
    beforeYouGo: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(Dimension.PANEL_PADDING.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (beforeSelected != null) {
            SheetButton(
                stringResource(R.string.before_you_go),
                beforeSelected,
                modifier = Modifier.weight(1f),
                onClick = beforeYouGo,
            )
        }
        PanelButton(
            stringResource(R.string.start_mission),
            primary = true,
            { lib.missions.start(mission) },
            Modifier.weight(1f).canAct(mission.main != null),
        )
    }
}

@Composable
private fun ColumnScope.AddScreen(
    lib: LibraryController,
    s: MissionScreen.Add,
) {
    val m = lib.missions.mission(s.mission) ?: return
    val hasMain = m.itineraries.any { it.kind == ItineraryKind.MAIN }
    Lines(lib.selected) {
        ItineraryKind.entries.forEachIndexed { i, kind ->
            item {
                if (i == 0) Section(stringResource(R.string.itinerary_kind), first = true)
                val sub =
                    when (kind) {
                        ItineraryKind.MAIN -> if (hasMain) R.string.kind_main_replace else R.string.kind_main_sub
                        ItineraryKind.ALT -> R.string.kind_alt_sub
                        ItineraryKind.RETURN -> R.string.kind_return_sub
                    }
                Line(
                    i == lib.selected,
                    { lib.choose(i) },
                    stringResource(kindOf(kind)),
                    sub = stringResource(sub),
                    value = if (kind == s.kind) "✓" else null,
                )
            }
        }
        item {
            Section(stringResource(R.string.the_way))
            val i = MissionController.ADD_DRAW
            Line(i == lib.selected, { lib.choose(i) }, stringResource(R.string.draw_at_crosshair), value = "›")
        }
        item {
            val i = MissionController.ADD_TAKE
            Line(i == lib.selected, { lib.choose(i) }, stringResource(R.string.take_my_line), value = "›")
        }
    }
}

@Composable
private fun ColumnScope.SheetScreen(
    lib: LibraryController,
    s: MissionScreen.Sheet,
    m: Mission,
    along: (List<ostie.core.grid.LatLon>) -> PathRelief.Along?,
) {
    val way = m.itineraries.firstOrNull { it.line == s.line } ?: return
    val lines = lib.missions.wayLines(m, s.line)
    val points = if (way.missing) emptyList() else lib.missions.pointsOnTheWay(way.path)
    val read by produceState<Pair<PathRelief.Along?, Boolean>>(null to false, way.path) {
        value = withContext(Dispatchers.Default) { along(way.path) } to true
    }
    val (relief, done) = read
    val pad = Modifier.padding(horizontal = Dimension.PANEL_PADDING.dp, vertical = 2.dp)
    Lines(lib.selected) {
        item {
            Column {
                if (way.missing) {
                    Note(stringResource(R.string.way_missing), bold = true)
                    return@Column
                }
                BasicText(
                    measures(null, formatDistance(Shapes.length(way.path, closed = false))).orEmpty(),
                    style = lineStyle().copy(fontWeight = FontWeight.Bold),
                    modifier = pad,
                )
                if (relief == null) {
                    if (done) BasicText(stringResource(R.string.climb_unknown), style = smallStyle(), modifier = pad)
                    return@Column
                }
                val f = Missions.figures(relief, m.pace)
                BasicText(
                    stringResource(R.string.climb, f.up.roundToInt(), f.down.roundToInt()),
                    style = smallStyle(),
                    modifier = pad,
                )
                BasicText(stringResource(R.string.walk, Walking.text(f.minutes)), style = smallStyle(), modifier = pad)
                WayProfile(relief, f.steep, points, pad.height(84.dp).fillMaxWidth())
                BasicText(
                    if (f.steep.isEmpty()) {
                        stringResource(R.string.steep_none)
                    } else {
                        pluralStringResource(R.plurals.steep_parts, f.steep.size, f.steep.size)
                    },
                    style = smallStyle(),
                    modifier = pad,
                )
            }
        }
        lines.forEachIndexed { i, line ->
            val on = i == lib.selected
            val choose = { lib.choose(i) }
            item {
                when (line) {
                    WayLine.SeeOnMap -> Line(on, choose, stringResource(R.string.see_on_map))
                    WayLine.EditPoints -> Line(on, choose, stringResource(R.string.edit_points), value = "›")
                    WayLine.Kind ->
                        Line(
                            on,
                            choose,
                            stringResource(R.string.itinerary_kind),
                            value = stringResource(kindOf(way.kind)),
                        )
                    WayLine.Reverse -> Line(on, choose, stringResource(R.string.reverse_it))
                    is WayLine.Point -> {
                        if (line.index == 0) Section(stringResource(R.string.points_on_the_way))
                        val p = points[line.index]
                        Line(
                            on,
                            choose,
                            p.point.name.orEmpty(),
                            sub = stringResource(R.string.at_along, formatDistance(p.along)),
                        )
                    }
                    WayLine.TakeOut -> Line(on, choose, stringResource(R.string.take_out))
                }
            }
        }
    }
}

/**
 * *Before you go* (pictures 12 to 15): the answer first, in words, with the latest time to turn back (D-113); then the
 * main itinerary, the return, the alternatives, the maps. The arrows walk the blocks.
 */
@Composable
private fun ColumnScope.BeforeYouGoScreen(
    lib: LibraryController,
    m: Mission,
    along: (List<ostie.core.grid.LatLon>) -> PathRelief.Along?,
) {
    val missions = lib.missions
    val ways = readWays(m, along)
    val leave = missions.leave(m)
    val main = m.main
    val mainAlong = main?.let { ways?.get(it) }
    val ret = m.firstReturn?.let { ways?.get(it) }
    val plan =
        mainAlong?.let {
            Plan.of(leave, it, ret, m.pace, main.path.firstOrNull()?.let { start -> missions.dark(start, leave) })
        }
    val pad = Modifier.padding(horizontal = Dimension.PANEL_PADDING.dp, vertical = 2.dp)
    val list = rememberLazyListState()
    LaunchedEffect(lib.selected) {
        list.animateScrollToItem(
            lib.selected.coerceAtMost(
                MissionController.BEFORE_YOU_GO_BLOCKS - 1,
            ),
        )
    }
    LazyColumn(Modifier.weight(1f, fill = false).scrollHint(list), state = list) {
        // 1. The answer.
        item {
            Column(Modifier.padding(vertical = 6.dp)) {
                when {
                    main == null -> Note(stringResource(R.string.no_main_yet), bold = true)
                    ways == null -> Unit
                    plan == null -> Note(stringResource(R.string.no_relief_main), bold = true)
                    else -> Answer(plan, pad)
                }
            }
        }
        // 2. The main itinerary.
        item {
            if (main != null && mainAlong != null && plan != null) {
                Section(stringResource(R.string.title_main))
                val f = Missions.figures(mainAlong, m.pace)
                BasicText(
                    "${formatDistance(f.length)} · ${Walking.text(f.minutes)}",
                    style = lineStyle().copy(fontSize = Look.TITLE, fontWeight = FontWeight.Bold),
                    modifier = pad,
                )
                BasicText(
                    stringResource(R.string.climb, f.up.roundToInt(), f.down.roundToInt()),
                    style = lineStyle(),
                    modifier = pad,
                )
                BasicText(
                    stringResource(R.string.leave_and_arrive, clock(plan.leave), clock(plan.arrive)),
                    style = lineStyle(),
                    modifier = pad,
                )
            }
        }
        // 3. The return.
        item {
            if (ret != null) {
                Section(stringResource(R.string.return_by))
                val f = Missions.figures(ret, m.pace)
                BasicText(
                    "${formatDistance(f.length)} · ${Walking.text(f.minutes)}",
                    style = lineStyle(),
                    modifier = pad,
                )
                BasicText(
                    stringResource(R.string.climb, f.up.roundToInt(), f.down.roundToInt()),
                    style = smallStyle(),
                    modifier = pad,
                )
            }
        }
        // 4. The alternatives.
        item {
            val alts = m.itineraries.filter { it.kind == ItineraryKind.ALT && !it.missing }
            if (alts.isNotEmpty()) {
                Section(stringResource(R.string.alternatives))
                alts.forEach { a ->
                    val f = ways?.get(a)?.let { Missions.figures(it, m.pace) }
                    BasicText(
                        "${a.shape?.name.orEmpty()}: " +
                            (
                                f?.let { "${formatDistance(it.length)} · ${Walking.text(it.minutes)}" }
                                    ?: formatDistance(Shapes.length(a.path, closed = false))
                            ),
                        style = lineStyle(),
                        modifier = pad,
                    )
                }
            }
        }
        // 5. The maps.
        item {
            val yes = stringResource(R.string.state_yes)
            val no = stringResource(R.string.state_no)
            val maps = missions.mapsCover(m)
            val relief = ways?.takeIf { it.isNotEmpty() }?.values?.all { it != null }
            if (maps != null) {
                Section(stringResource(R.string.on_the_phone))
                BasicText(
                    stringResource(R.string.maps_and_relief, if (maps) yes else no, if (relief == true) yes else no),
                    style = lineStyle(),
                    modifier = pad.padding(bottom = 6.dp),
                )
            }
        }
    }
    Buttons(lib, m, null) {}
}

@Composable
private fun Answer(
    plan: Plan,
    pad: Modifier,
) {
    val margin = plan.marginMinutes
    val before = plan.beforeDark
    val title =
        when {
            before == null -> if (plan.hasReturn) stringResource(R.string.back_at, clock(plan.back)) else null
            plan.hasReturn -> stringResource(if (before) R.string.back_before_dark else R.string.back_after_dark)
            else -> stringResource(if (before) R.string.arrive_before_dark else R.string.arrive_after_dark)
        }
    title?.let {
        BasicText(it, style = lineStyle().copy(fontSize = Look.TITLE, fontWeight = FontWeight.Bold), modifier = pad)
    }
    if (margin != null) {
        BasicText(
            if (margin >=
                0
            ) {
                stringResource(R.string.to_spare, span(margin))
            } else {
                stringResource(R.string.too_late, span(-margin))
            },
            style = lineStyle(),
            modifier = pad,
        )
    }
    val dark = plan.dark
    BasicText(
        when {
            dark == null -> stringResource(R.string.no_dark)
            plan.hasReturn -> stringResource(R.string.back_and_dark, clock(plan.back), clock(dark))
            else -> stringResource(R.string.arrive_and_dark, clock(plan.back), clock(dark))
        },
        style = lineStyle(),
        modifier = pad,
    )
    // The latest time to turn back (D-113), in bold, then where: two short lines rather than one that wraps. When the
    // whole main fits, the latest time to leave its end, by the way the plan goes back.
    plan.turnBack?.let { t ->
        val at = t.at
        BasicText(
            when {
                at == null -> stringResource(R.string.turn_back_too_late)
                t.atTheEnd -> stringResource(R.string.leave_end_by, clock(at))
                else -> stringResource(R.string.turn_back_by, clock(at))
            },
            style = lineStyle().copy(fontWeight = FontWeight.Bold),
            modifier = pad,
        )
        if (at != null) {
            BasicText(
                when {
                    !t.atTheEnd -> stringResource(R.string.turn_back_out, formatDistance(t.metres))
                    t.byReturn -> stringResource(R.string.leave_end_return)
                    else -> stringResource(R.string.leave_end_same)
                },
                style = lineStyle(),
                modifier = pad,
            )
        }
    }
}

/** A line with − and + at its right: the day or the time of leaving. Every target a full line high, for gloves. */
@Composable
private fun Stepped(
    on: Boolean,
    choose: () -> Unit,
    label: String,
    value: String,
    step: (Int) -> Unit,
) {
    val ink = if (on) Look.INVERTED else Look.TEXT
    Row(Modifier.fillMaxWidth().background(if (on) Look.TEXT else Color.Transparent)) {
        Line(on, choose, label, value = value, modifier = Modifier.weight(1f))
        Square("−", Dimension.LINE.dp, ink) { step(-1) }
        Square("+", Dimension.LINE.dp, ink) { step(1) }
    }
}

/**
 * The ground along an itinerary (F7's profile), its steep parts hatched with a bar under each (told by their shape, also
 * in red night), and the points on the way marked by a dotted line and their name under it.
 */
@Composable
private fun WayProfile(
    relief: PathRelief.Along,
    steep: List<Stretch>,
    points: List<OnTheWay>,
    modifier: Modifier,
) {
    val measurer = rememberTextMeasurer()
    val label = smallStyle()
    val ink = Look.TEXT
    val ground = Look.GROUND
    Canvas(modifier) {
        val e = relief.elevations
        val d = relief.distances
        val total = d.last().coerceAtLeast(1.0)
        val labels = 16.dp.toPx()
        val bar = 3.dp.toPx()
        val h = size.height - labels - bar * 2
        val low = e.min()
        val span = (e.max() - low).coerceAtLeast(20.0)

        fun x(metres: Double) = (size.width * metres / total).toFloat()

        fun y(metres: Double) = (h * (1 - (metres - low) / span)).toFloat()
        val path = Path()
        path.moveTo(0f, h)
        e.forEachIndexed { i, v -> path.lineTo(x(d[i]), y(v)) }
        path.lineTo(size.width, h)
        path.close()
        drawPath(path, ground)
        val gap = 7.dp.toPx()
        clipPath(path) {
            for (part in steep) {
                clipRect(left = x(part.from), right = x(part.to)) {
                    var at = x(part.from) - h
                    while (at < x(part.to)) {
                        drawLine(ink, Offset(at, h), Offset(at + h, 0f), 1.5.dp.toPx())
                        at += gap
                    }
                }
            }
        }
        for (part in steep) {
            drawRect(
                ink,
                Offset(x(part.from), h + bar / 2),
                androidx.compose.ui.geometry.Size(
                    x(part.to) - x(part.from),
                    bar,
                ),
            )
        }
        var free = 0f
        for (p in points) {
            val px = x(p.along)
            drawLine(
                ink,
                Offset(px, 0f),
                Offset(px, h),
                1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
            )
            val text = measurer.measure(p.point.name.orEmpty(), label, maxLines = 1)
            val left = (px - text.size.width / 2).coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f))
            // A name that would sit on the one before is left out: the list under the profile has them all.
            if (left < free) continue
            drawText(text, topLeft = Offset(left, h + bar * 2))
            free = left + text.size.width + 4.dp.toPx()
        }
    }
}

private fun waySubOf(
    length: String,
    minutes: Int?,
) = if (minutes == null) length else "$length · ${Walking.text(minutes)}"

@Composable
private fun waySub(
    way: Itinerary,
    ways: Map<Itinerary, PathRelief.Along?>?,
    pace: Pace,
): String {
    if (way.missing) return stringResource(R.string.way_missing)
    val length = formatDistance(Shapes.length(way.path, closed = false))
    return waySubOf(length, ways?.get(way)?.let { Missions.minutes(it, pace) })
}

internal fun kindOf(kind: ItineraryKind): Int =
    when (kind) {
        ItineraryKind.MAIN -> R.string.kind_main
        ItineraryKind.ALT -> R.string.kind_alt
        ItineraryKind.RETURN -> R.string.kind_return
    }

private fun titleOf(kind: ItineraryKind): Int =
    when (kind) {
        ItineraryKind.MAIN -> R.string.title_main
        ItineraryKind.ALT -> R.string.title_alt
        ItineraryKind.RETURN -> R.string.title_return
    }

internal fun drawTitleOf(kind: ItineraryKind): Int =
    when (kind) {
        ItineraryKind.MAIN -> R.string.draw_main
        ItineraryKind.ALT -> R.string.draw_alt
        ItineraryKind.RETURN -> R.string.draw_return
    }

private fun paceOf(pace: Pace): Int =
    when (pace) {
        Pace.SLOW -> R.string.pace_slow
        Pace.NORMAL -> R.string.pace_normal
        Pace.FAST -> R.string.pace_fast
    }

private fun clock(at: Long) = clockOf(at)

/** *Sat 20 Dec*, in the phone's language. */
private fun dayText(at: Long): String =
    DateTimeFormatter
        .ofPattern(
            "EEE d MMM",
            Locale.getDefault(),
        ).format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))

/** *4 h 15*, *45 min*. */
private fun span(minutes: Int): String {
    val m = abs(minutes)
    return when {
        m < 60 -> "$m min"
        m % 60 == 0 -> "${m / 60} h"
        else -> "${m / 60} h ${(m % 60).toString().padStart(2, '0')}"
    }
}

/** The mission being followed (F6a, design 8): the itineraries as a choice, turn back, end it. */
@Composable
private fun ColumnScope.FollowingScreen(lib: LibraryController) {
    val missions = lib.missions
    val f = missions.follower ?: return
    val state = f.state ?: return
    val ways = missions.followWays()
    Lines(lib.selected) {
        ways.forEachIndexed { i, way ->
            item {
                if (i == 0) Section(stringResource(R.string.follow_which_way), first = true)
                val here = way.line == state.line
                val off = f.distanceTo(way.line)
                val sub =
                    when {
                        off == null -> way.shape?.name
                        here -> stringResource(R.string.follow_here_on)
                        else -> stringResource(R.string.follow_here, formatDistance(off))
                    }
                Line(
                    i == lib.selected,
                    { lib.choose(i) },
                    stringResource(kindOf(way.kind)),
                    sub = sub,
                    value = if (here) "✓" else null,
                )
            }
        }
        item {
            Section(stringResource(R.string.mission))
            Line(
                ways.size == lib.selected,
                { lib.choose(ways.size) },
                stringResource(if (state.reversed) R.string.follow_turn_again else R.string.follow_turn_back),
                sub = stringResource(R.string.follow_turn_back_sub),
            )
        }
        item {
            Line(
                ways.size + 1 == lib.selected,
                { lib.choose(ways.size + 1) },
                stringResource(R.string.follow_end),
                sub = stringResource(R.string.follow_end_sub),
                colour = Look.ERROR,
            )
        }
    }
}

/** The end of a mission (design 9): what was walked, in how long, when, and the track kept. */
@Composable
private fun DoneScreen(s: MissionScreen.Done) {
    val lines =
        listOfNotNull(
            s.name,
            s.metres?.let { stringResource(R.string.follow_walked, formatDistance(it), span(s.minutes)) },
            stringResource(R.string.follow_back_home, clock(s.at)),
            s.track?.let { stringResource(R.string.follow_saved, it) } ?: stringResource(R.string.follow_no_track),
        )
    Column(Modifier.padding(Dimension.PANEL_PADDING.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lines.forEachIndexed { i, t ->
            BasicText(
                t,
                style =
                    lineStyle().copy(
                        fontWeight =
                            if (i ==
                                0
                            ) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Normal
                            },
                    ),
            )
        }
    }
}
