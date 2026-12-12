package ostie.app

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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import ostie.core.map.CatalogueEntry
import ostie.core.map.CatalogueFile
import ostie.core.map.CutDetail
import ostie.core.map.InstalledMap
import ostie.core.map.MapFamily
import ostie.core.map.MapPart
import ostie.core.map.RegionNode
import ostie.core.map.TileArea
import ostie.core.map.TileSource
import ostie.core.map.missing
import ostie.core.map.regionsUnder
import ostie.core.map.toFetch
import ostie.core.map.updateAvailable
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

/** One line of the Maps screen: a way to get a map (D-29). */
sealed interface MapRow {
    /**
     * A map on the phone (D-53), listed in the order it is drawn in; `top` is the upper one.
     * `missing` are its files that are not there, `update` says the catalogue has another version,
     * `fetch` is what a press of Y gets when files are missing, and `entry` the region in the
     * catalogue (`null` offline or for a map that is not a region).
     */
    data class Installed(
        val map: InstalledMap,
        val top: Boolean,
        val bytes: Long,
        val missing: List<String>,
        val entry: CatalogueEntry?,
        val update: Boolean,
        val fetch: Map<String, CatalogueFile>,
        /** A map of images: a photo, not a drawn map. */
        val photo: Boolean = false,
    ) : MapRow {
        /** What Y downloads, in bytes: the region again, or the missing files. */
        val fixBytes: Long get() = if (update) entry?.downloadBytes ?: 0L else fetch.values.sumOf { it.bytes }
    }

    /** A country or group of the list of regions (D-82): A opens what is under it. */
    data class Group(
        val id: String,
    ) : MapRow

    /** A ready-made region of the catalogue, to download. */
    data class Region(
        val entry: CatalogueEntry,
    ) : MapRow

    /** A source the user added by its address: cut the area on screen out of it. */
    data class Source(
        val source: TileSource,
    ) : MapRow

    /** A map file made elsewhere, picked on the phone. */
    data object Import : MapRow

    data object AddSource : MapRow
}

/** An installed map with what is on the phone for it: the parts present and their weight. `vector` is false for a map of images. */
data class OnPhone(
    val map: InstalledMap,
    val present: Set<String>,
    val bytes: Long,
    val vector: Boolean = true,
)

/** The label of a part of a region ([MapPart]) in the message that says what is missing. */
fun partLabel(part: String) =
    when (part) {
        MapPart.NAMES -> R.string.part_names
        MapPart.RELIEF -> R.string.part_relief
        MapPart.CONTOURS -> R.string.part_contours
        else -> R.string.part_map
    }

/** The two parts of the Maps screen: what is on the phone, and what can be got. */
enum class MapTab { MINE, DOWNLOAD }

/** What the Maps screen shows (D-23, D-29). */
sealed interface ChooserState {
    data class Browsing(
        /** `null` while the catalogue has not answered yet. */
        val regions: List<CatalogueEntry>?,
        /** The maps on the phone, the upper one first (D-53). */
        val installed: List<OnPhone>,
        val sources: List<TileSource>,
        val selected: Int,
        /** Room left on the phone, in bytes. */
        val freeBytes: Long = 0L,
        /** No answer from the catalogue: the other ways still work. */
        val offline: Boolean = false,
        /** Why the last try did not work, if it did not. */
        val message: String? = null,
        /** The groups opened in the list of regions (D-82), from the top; empty on the first level. */
        val path: List<String> = emptyList(),
        /** The part the user chose; `null` until then ([shown]). */
        val tab: MapTab? = null,
    ) : ChooserState {
        /** A phone with no map opens on what it can get, once the catalogue has answered. */
        val shown: MapTab
            get() = tab ?: if (installed.isEmpty() && regions != null) MapTab.DOWNLOAD else MapTab.MINE

        /** The selected line; `null` when the list is empty. */
        val current: MapRow? get() = rows.getOrNull(selected)

        /** The countries or groups and the regions of the level opened (D-82). */
        private val level: List<MapRow>
            get() =
                regionsUnder(regions.orEmpty(), path).map {
                    when (it) {
                        is RegionNode.Group -> MapRow.Group(it.id)
                        is RegionNode.Region -> MapRow.Region(it.entry)
                    }
                }

        val rows: List<MapRow>
            get() =
                when {
                    shown == MapTab.MINE -> mine + MapRow.Import
                    // Inside a group, only that level.
                    path.isNotEmpty() -> level
                    // One's own sources are for everyone since D-72: no expert mode.
                    else -> level + sources.map(MapRow::Source) + MapRow.AddSource
                }

        /** The official maps first, then one's own; each family in the order it is drawn in. */
        private val mine: List<MapRow.Installed>
            get() =
                installed
                    .mapIndexed { i, p ->
                        val entry = regions?.firstOrNull { it.id == p.map.regionId && p.map.regionId != null }
                        MapRow.Installed(
                            p.map,
                            // A map left out by the safe start (D-63) is not drawn: not "on top", and it can be put on top again.
                            top = i == 0 && !p.map.leftOut,
                            bytes = p.bytes,
                            missing = p.map.missing(p.present),
                            entry = entry,
                            update = p.map.updateAvailable(entry),
                            fetch = p.map.toFetch(p.present, entry),
                            photo = !p.vector,
                        )
                    }.sortedBy { it.map.family }
    }

    /** Asked before a map is deleted: it cannot be got back without downloading it again. */
    data class ConfirmDelete(
        val map: InstalledMap,
        val browsing: Browsing,
    ) : ChooserState

    data class AddingSource(
        val name: String = "",
        val address: String = "",
        val message: String? = null,
    ) : ChooserState

    /** About to cut `area` out of `source`: how much it is, before anything is downloaded (F-25). */
    data class Cutting(
        val source: TileSource,
        val area: TileArea,
        /** Weight of one tile, measured on a few; `null` while they are fetched. */
        val tileBytes: Long? = null,
        val message: String? = null,
    ) : ChooserState {
        val tiles: Long get() = area.count()
    }

    data class Downloading(
        val name: String,
        /** 0..1, or `null` while unknown or while the file is checked. */
        val progress: Float?,
        /** An MBTiles file turned into a map (C7b), not a download. */
        val converting: Boolean = false,
    ) : ChooserState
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
            .then(if (state is ChooserState.Browsing) Modifier else Modifier.verticalScroll(rememberScrollState())),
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
        BasicText(path.joinToString(" › ").uppercase(), style = TEXT.copy(fontWeight = FontWeight.Bold))
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((tab, title) in listOf(MapTab.MINE to R.string.choose_map_title, MapTab.DOWNLOAD to R.string.download)) {
            Tab(stringResource(title), state.shown == tab) { maps.show(tab) }
        }
    }
}

/** A heading that reads as one, not as a line of the list: capitals behind an accent edge, the one of the readouts. */
@Composable
private fun Heading(title: Int) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(Look.ACCENT))
        BasicText(stringResource(title).uppercase(), style = TEXT.copy(fontWeight = FontWeight.Bold))
    }
}

/** The heading above the first line of each family; `null` inside one. */
private fun headingAbove(
    row: MapRow,
    before: MapRow?,
): Int? {
    val familyBefore = (before as? MapRow.Installed)?.map?.family
    return when (row) {
        is MapRow.Installed ->
            when {
                row.map.family == familyBefore -> null
                row.map.family == MapFamily.OFFICIAL -> R.string.maps_official
                else -> R.string.maps_own
            }
        // With none of one's own yet, the line that opens a file still has its heading.
        MapRow.Import -> R.string.maps_own.takeIf { familyBefore != MapFamily.OWN }
        is MapRow.Region, is MapRow.Group -> R.string.maps_available.takeIf { before == null }
        is MapRow.Source, MapRow.AddSource -> R.string.maps_sources.takeIf { before !is MapRow.Source }
    }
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
        Modifier.weight(1f, fill = false).verticalScroll(scroll),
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
            heading?.let { Heading(it) }
            val (name, details) = rowText(row, state.installed)
            Column(
                Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(inView)
                    .background(if (selected) Look.SELECTED else Color.Transparent, Look.CORNERS)
                    .clickable { maps.select(i) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                BasicText(name, style = TEXT.copy(fontWeight = FontWeight.Bold))
                if (details.isNotEmpty()) BasicText(details.joinToString(" · "), style = MUTED)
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
        when (current) {
            is MapRow.Installed -> if (current.top) null else R.string.put_on_top
            is MapRow.Group -> R.string.open_group
            is MapRow.Region -> R.string.download
            is MapRow.Source -> R.string.source_cut
            MapRow.Import -> R.string.choose
            MapRow.AddSource -> R.string.choose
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
            is MapRow.Source ->
                PanelButton(
                    keyLabel("X", stringResource(R.string.source_forget)),
                    primary = false,
                    maps::removeSelected,
                )
            is MapRow.Installed -> {
                val row = current
                // Y: the region again if the catalogue has a newer one, else only the files it lacks; the weight comes first.
                val fix =
                    when {
                        row.update -> R.string.map_update_action
                        row.fetch.isNotEmpty() -> R.string.map_fetch_action
                        else -> null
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
    BasicText(stringResource(R.string.source_explain), style = MUTED)
    Field(state.name, stringResource(R.string.source_name)) { maps.edit(it, state.address) }
    Field(state.address, "https://…/{z}/{x}/{y}.png") { maps.edit(state.name, it) }
    BasicText(stringResource(R.string.source_terms), style = MUTED)
    state.message?.let { BasicText(it, style = ERROR) }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelButton(keyLabel("A", stringResource(R.string.source_add_confirm)), primary = true, maps::confirm)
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
    val tooMany = state.tiles > MapsController.MAX_TILES
    BasicText(stringResource(R.string.cut_title, state.source.name), style = TEXT.copy(fontWeight = FontWeight.Bold))
    BasicText(stringResource(R.string.cut_area), style = MUTED)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val latitude = (state.area.southWest.lat + state.area.northEast.lat) / 2
            BasicText(cutDetail(R.string.cut_detail_from, state.area.minZoom, latitude), style = TEXT)
            BasicText(cutDetail(R.string.cut_detail_to, state.area.maxZoom, latitude), style = TEXT)
        }
        PanelButton("▲", primary = false) { maps.detail(1) }
        PanelButton("▼", primary = false) { maps.detail(-1) }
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
