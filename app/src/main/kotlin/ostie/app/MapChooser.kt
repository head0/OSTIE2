package ostie.app

import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ostie.core.map.ChooserState
import ostie.core.map.CutDetail
import ostie.core.map.CutPlan
import ostie.core.map.MapAction
import ostie.core.map.MapFix
import ostie.core.map.MapHeading
import ostie.core.map.MapPart
import ostie.core.map.MapRow
import ostie.core.map.MapTab
import ostie.core.map.OnPhone
import ostie.core.map.OpenSource
import ostie.core.map.OpenSources
import ostie.core.map.TileSource
import ostie.core.map.action
import ostie.core.map.fix
import ostie.core.map.headingAbove
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

/** The label of a part of a region ([MapPart]) in the message that says what is missing. */
fun partLabel(part: String) =
    when (part) {
        MapPart.NAMES -> R.string.part_names
        MapPart.RELIEF -> R.string.part_relief
        MapPart.CONTOURS -> R.string.part_contours
        else -> R.string.part_map
    }

private val TEXT = TextStyle(color = Look.TEXT, fontSize = Look.LINE)
private val MUTED = TEXT.copy(color = Look.MUTED, fontSize = Look.SMALL)
private val ERROR = TEXT.copy(color = Look.ERROR)

/**
 * The Maps screen (D-29): every way to get a map, in one list. Works by touch and, through
 * [MapsController], with buttons only (F-05): up/down to select, A to confirm, X to forget a
 * source, B to go back or close.
 */
@Composable
fun MapChooser(
    maps: MapsController,
    state: ChooserState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Look.SHEET, Look.CORNERS)
            .padding(16.dp)
            // The list scrolls inside, so that its buttons stay in view in landscape; the other steps are short.
            .then(if (state is ChooserState.Browsing) Modifier else Modifier.panelScroll(rememberScrollState())),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state is ChooserState.Browsing) Where(maps, state)
        when (state) {
            is ChooserState.Browsing -> Browsing(maps, state)
            is ChooserState.ConfirmDelete -> ConfirmDelete(maps, state)
            is ChooserState.AddingSource -> AddingSource(maps, state)
            is ChooserState.Cutting -> Cutting(maps, state)
            is ChooserState.Downloading -> Downloading(maps, state)
        }
    }
}

/** Where one is: the two parts of the screen, or inside a group the way down to it. */
@Composable
private fun Where(
    maps: MapsController,
    state: ChooserState.Browsing,
) {
    if (state.path.isNotEmpty()) {
        val path = listOf(stringResource(R.string.download)) + state.path.map { groupName(it) }
        BasicText(path.joinToString(" › "), style = TEXT.copy(fontWeight = FontWeight.Bold))
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((tab, title) in listOf(MapTab.MINE to R.string.choose_map_title, MapTab.DOWNLOAD to R.string.download)) {
            Tab(stringResource(title), state.shown == tab) { maps.show(tab) }
        }
    }
}

/** The words of a heading of the Maps screen; above the open sources, with the country of [row] (D-103). */
@Composable
private fun headingText(
    heading: MapHeading,
    row: MapRow,
) = when (heading) {
    MapHeading.OFFICIAL -> stringResource(R.string.maps_official)
    MapHeading.OWN -> stringResource(R.string.maps_own)
    MapHeading.AVAILABLE -> stringResource(R.string.maps_available)
    MapHeading.OPEN -> stringResource(R.string.maps_open, groupName((row as? MapRow.Open)?.open?.country.orEmpty()))
    MapHeading.SOURCES -> stringResource(R.string.maps_sources)
}

/** The plain name of an open source, in the phone's words; the provider's own name if the key is unknown. */
@Composable
private fun openName(open: OpenSource) = open.nameRes?.let { stringResource(it) } ?: open.source.name

/** The phone's words for an open source's plain name, or `null` for a key this version does not know. */
@get:StringRes
val OpenSource.nameRes: Int?
    get() =
        when (nameKey) {
            "open_photos_france" -> R.string.open_photos_france
            "open_map_france" -> R.string.open_map_france
            "open_photos_luxembourg" -> R.string.open_photos_luxembourg
            else -> null
        }

/** The name of a line in front, its details smaller and paler under it. */
@Composable
private fun rowText(
    row: MapRow,
    installed: List<OnPhone>,
): Pair<String, List<String>> =
    when (row) {
        is MapRow.Installed ->
            row.map.name to
                listOfNotNull(
                    stringResource(R.string.map_on_top).takeIf { row.top },
                    stringResource(
                        R.string.map_missing,
                        row.missing.map { stringResource(partLabel(it)) }.joinToString(", "),
                    ).takeIf { row.missing.isNotEmpty() },
                    stringResource(R.string.map_update_available).takeIf { row.update },
                    stringResource(R.string.map_photo_mark).takeIf { row.photo },
                    row.map.attribution,
                    sizeText(row.bytes),
                    row.map.addedAt?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) },
                )
        is MapRow.Group -> "${groupName(row.id)}  ›" to emptyList()
        is MapRow.Region ->
            row.entry.name to
                listOfNotNull(
                    stringResource(
                        R.string.map_installed_mark,
                    ).takeIf { installed.any { it.map.regionId == row.entry.id } },
                    stringResource(R.string.size_mb, row.entry.downloadBytes / 1_000_000),
                )
        is MapRow.Source ->
            row.source.name to
                listOfNotNull(
                    stringResource(R.string.source_cut_here),
                    // The zooms a source file gave (C7a); a typed source serves them all.
                    if (row.source.minZoom > 0 || row.source.maxZoom < TileSource.MAX_ZOOM) {
                        stringResource(R.string.source_zooms, row.source.minZoom, row.source.maxZoom)
                    } else {
                        null
                    },
                )
        // D-103: who provides it, and the licence with the advice to read the terms.
        is MapRow.Open ->
            openName(row.open) to
                listOf(
                    "${row.open.source.name} · ${row.open.attribution}",
                    stringResource(R.string.source_open_terms, row.open.licence),
                )
        MapRow.Import -> stringResource(R.string.import_file) to emptyList()
        MapRow.AddSource -> stringResource(R.string.source_add) to emptyList()
    }

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.Browsing(
    maps: MapsController,
    state: ChooserState.Browsing,
) {
    // Each part keeps its own scroll: a new list starts at its top.
    val scroll = remember(state.shown, state.path) { ScrollState(0) }
    Column(
        Modifier.weight(1f, fill = false).panelScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Why the list of regions is not there is read first; the advice can wait for the end.
        val missing =
            when {
                state.regions == null -> R.string.choose_map_loading
                state.offline -> R.string.no_connection
                else -> null
            }
        if (state.shown == MapTab.DOWNLOAD && missing != null) BasicText(stringResource(missing), style = MUTED)
        val rows = state.rows
        rows.forEachIndexed { i, row ->
            val selected = i == state.selected
            val inView = remember { BringIntoViewRequester() }
            LaunchedEffect(selected) { if (selected) inView.bringIntoView() }
            val heading = headingAbove(row, rows.getOrNull(i - 1))
            heading?.let { Section(headingText(it, row), first = i == 0) }
            val (name, details) = rowText(row, state.installed)
            Column(
                Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(inView)
                    .touchable()
                    .background(if (selected) Look.TEXT else Color.Transparent, Look.CORNERS)
                    .clickable { maps.select(i) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                // The line the keys are on is inverted (`docs/DESIGN.md`, *States*).
                val ink = if (selected) Look.INVERTED else null
                BasicText(name, style = TEXT.copy(color = ink ?: Look.TEXT, fontWeight = FontWeight.Bold))
                if (details.isNotEmpty()) {
                    BasicText(
                        // An open source's terms go on a line of their own.
                        details.joinToString(if (row is MapRow.Open) "\n" else " · "),
                        style =
                            MUTED.copy(
                                color =
                                    ink ?: Look.MUTED,
                            ),
                    )
                }
            }
        }
        // Under the list: in landscape every line above it costs a map.
        if (state.shown == MapTab.DOWNLOAD && missing == null) {
            BasicText(stringResource(R.string.choose_map_wifi), style = MUTED)
        }
        BasicText(stringResource(R.string.free_space, sizeText(state.freeBytes)), style = MUTED)
    }
    // Out of the scrolled list, so that it is seen however long the list is (C7a).
    state.message?.let { BasicText(it, style = ERROR) }
    val current = state.current
    val action =
        when (state.action) {
            // D-104: the Map panel gives the order; *Show first* stays only to try again a map the safe start left out (D-63).
            MapAction.PUT_ON_TOP -> R.string.put_on_top.takeIf { (current as? MapRow.Installed)?.map?.leftOut == true }
            MapAction.OPEN_GROUP -> R.string.open_group
            MapAction.DOWNLOAD -> R.string.download
            MapAction.CUT -> R.string.source_cut
            MapAction.CHOOSE -> R.string.choose
            null -> null
        }
    // Up to four buttons: they go on a second line rather than squeeze the last one.
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (action != null) PanelButton(keyLabel("A", stringResource(action)), primary = true, maps::confirm)
        when (current) {
            is MapRow.Source -> {
                PanelButton(keyLabel("Y", stringResource(R.string.rename)), primary = false, maps::renameSelected)
                PanelButton(
                    keyLabel("X", stringResource(R.string.source_forget)),
                    primary = false,
                    maps::removeSelected,
                )
            }
            is MapRow.Installed -> {
                val row = current
                // Y: the region again if the catalogue has a newer one, else only the files it lacks; the weight comes first.
                val fix =
                    when (row.fix) {
                        MapFix.UPDATE -> R.string.map_update_action
                        MapFix.FETCH -> R.string.map_fetch_action
                        null -> null
                    }
                if (fix != null) {
                    PanelButton(
                        keyLabel("Y", stringResource(fix, (row.fixBytes + 999_999) / 1_000_000)),
                        primary = false,
                        maps::fixSelected,
                    )
                }
                PanelButton(keyLabel("X", stringResource(R.string.delete)), primary = false, maps::removeSelected)
            }
            else -> Unit
        }
        // Inside a group B goes up one level; on the first level it closes.
        if (state.path.isEmpty()) {
            PanelButton(keyLabel("B", stringResource(R.string.close)), primary = false, maps::close)
        } else {
            PanelButton(keyLabel("B", stringResource(R.string.back)), primary = false, maps::back)
        }
    }
}

/** The name of a group of the list of regions (D-82) in the app's language; an id the app does not know, as written. */
@Composable
private fun groupName(id: String): String =
    when (id) {
        "france" -> R.string.group_france
        "benelux" -> R.string.group_benelux
        "belgium" -> R.string.group_belgium
        "netherlands" -> R.string.group_netherlands
        "luxembourg" -> R.string.group_luxembourg
        "germany" -> R.string.group_germany
        "switzerland" -> R.string.group_switzerland
        "italy" -> R.string.group_italy
        "spain" -> R.string.group_spain
        "test" -> R.string.group_test
        else -> null
    }?.let { stringResource(it) } ?: id

@Composable
private fun ConfirmDelete(
    maps: MapsController,
    state: ChooserState.ConfirmDelete,
) {
    BasicText(stringResource(R.string.map_delete_ask, state.map.name), style = TEXT)
    BasicText(stringResource(R.string.map_delete_note), style = MUTED)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelButton(keyLabel("A", stringResource(R.string.delete)), primary = true, maps::confirm)
        PanelButton(keyLabel("B", stringResource(R.string.cancel)), primary = false, maps::back)
    }
}

@Composable
private fun AddingSource(
    maps: MapsController,
    state: ChooserState.AddingSource,
) {
    // Renaming (D-101): the name alone; the address stays as it was.
    val renaming = state.renaming
    if (renaming == null) {
        BasicText(stringResource(R.string.source_explain), style = MUTED)
    } else {
        BasicText(
            stringResource(R.string.source_rename_title, renaming.name),
            style = TEXT.copy(fontWeight = FontWeight.Bold),
        )
    }
    Field(state.name, stringResource(R.string.source_name)) { maps.edit(it, state.address) }
    if (renaming == null) {
        Field(state.address, "https://…/{z}/{x}/{y}.png") { maps.edit(state.name, it) }
        BasicText(stringResource(R.string.source_terms), style = MUTED)
    }
    state.message?.let { BasicText(it, style = ERROR) }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val confirm = if (renaming == null) R.string.source_add_confirm else R.string.rename
        PanelButton(keyLabel("A", stringResource(confirm)), primary = true, maps::confirm)
        PanelButton(keyLabel("B", stringResource(R.string.back)), primary = false, maps::back)
    }
}

/** One line to type in, with a hint while it is empty. */
@Composable
private fun Field(
    value: String,
    hint: String,
    onChange: (String) -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Look.RAISED, Look.CORNERS)
            .padding(10.dp),
    ) {
        if (value.isEmpty()) BasicText(hint, style = TEXT.copy(color = Look.MUTED))
        BasicTextField(
            value,
            onChange,
            Modifier.fillMaxWidth(),
            textStyle = TEXT,
            cursorBrush = SolidColor(Look.TEXT),
            singleLine = true,
        )
    }
}

/** One end of a cut's detail, in words and in ground metres per point (D-62). */
@Composable
private fun cutDetail(
    line: Int,
    zoom: Int,
    latitude: Double,
): String {
    val words =
        when (CutDetail.of(zoom)) {
            CutDetail.WIDE -> R.string.cut_level_wide
            CutDetail.AREA -> R.string.cut_level_area
            CutDetail.GROUND -> R.string.cut_level_ground
            CutDetail.FINE -> R.string.cut_level_fine
            CutDetail.VERY_FINE -> R.string.cut_level_very_fine
        }
    val metres = NumberFormat.getInstance().format(CutDetail.metresPerPoint(zoom, latitude))
    return stringResource(line, stringResource(words), metres)
}

@Composable
private fun Cutting(
    maps: MapsController,
    state: ChooserState.Cutting,
) {
    val tooMany = CutPlan.tooMany(state.area)
    val name = OpenSources.all.find { it.source == state.source }?.let { openName(it) } ?: state.source.name
    BasicText(stringResource(R.string.cut_title, name), style = TEXT.copy(fontWeight = FontWeight.Bold))
    BasicText(stringResource(R.string.cut_area), style = MUTED)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val latitude = (state.area.southWest.lat + state.area.northEast.lat) / 2
            BasicText(cutDetail(R.string.cut_detail_from, state.area.minZoom, latitude), style = TEXT)
            BasicText(cutDetail(R.string.cut_detail_to, state.area.maxZoom, latitude), style = TEXT)
        }
        PanelButton("▲", primary = false, { maps.detail(1) })
        PanelButton("▼", primary = false, { maps.detail(-1) })
    }
    val megabytes = state.tileBytes?.let { it * state.tiles / 1_000_000 }
    BasicText(
        if (megabytes == null) {
            stringResource(R.string.cut_measuring, state.tiles)
        } else {
            stringResource(R.string.cut_size, state.tiles, megabytes.coerceAtLeast(1))
        },
        style = TEXT,
    )
    if (tooMany) BasicText(stringResource(R.string.cut_too_many), style = ERROR)
    // An open source (D-103) says whose images these are; the cut keeps it.
    state.source.attribution?.let { BasicText(it, style = MUTED) }
    BasicText(stringResource(R.string.source_terms), style = MUTED)
    state.message?.let { BasicText(it, style = ERROR) }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!tooMany) PanelButton(keyLabel("A", stringResource(R.string.download)), primary = true, maps::confirm)
        PanelButton(keyLabel("B", stringResource(R.string.back)), primary = false, maps::back)
    }
}

@Composable
private fun Downloading(
    maps: MapsController,
    state: ChooserState.Downloading,
) {
    val progress = state.progress
    BasicText(
        if (progress == null) {
            stringResource(R.string.map_checking, state.name)
        } else if (state.converting) {
            stringResource(R.string.map_converting, state.name, (progress * 100).toInt())
        } else {
            stringResource(R.string.map_downloading, state.name, (progress * 100).toInt())
        },
        style = TEXT,
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        PanelButton(keyLabel("B", stringResource(R.string.cancel)), primary = false, maps::close)
    }
}

/** A weight in megabytes, or in gigabytes from 1 GB: the free space is large, a map is not. */
@Composable
private fun sizeText(bytes: Long) =
    if (bytes >= 1_000_000_000) {
        stringResource(R.string.size_gb, bytes / 1_000_000_000)
    } else {
        stringResource(R.string.size_mb, (bytes + 999_999) / 1_000_000)
    }
