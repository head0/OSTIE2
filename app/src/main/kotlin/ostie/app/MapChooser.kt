package ostie.app

import androidx.compose.foundation.ExperimentalFoundationApi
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
import ostie.core.map.MapPart
import ostie.core.map.RegionNode
import ostie.core.map.SeeThrough
import ostie.core.map.TileArea
import ostie.core.map.TileSource
import ostie.core.map.missing
import ostie.core.map.regionsUnder
import ostie.core.map.toFetch
import ostie.core.map.updateAvailable
import java.text.NumberFormat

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
        /**
         * The look setting of the map (D-55). Always `null` since block I3: one view for all the maps, chosen
         * in the Map panel, replaces it (D-64 point 6); the saved looks stay in the index, unread.
         */
        val look: LookSetting? = null,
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

/**
 * The look of one map as the Maps screen shows it (D-55): see-through steps for a map of images, lines
 * only for a drawn one. `own` is the user's own value for the fourth step.
 */
data class LookSetting(
    val vector: Boolean,
    val seeThrough: SeeThrough,
    val linesOnly: Boolean,
    val own: Int,
) {
    /** Different from the plain look: worth a mention under the map's name. */
    val changed: Boolean get() = if (vector) linesOnly else seeThrough != SeeThrough.OPAQUE

    /** The fourth step is on: left and right set its value. */
    val adjustable: Boolean get() = !vector && seeThrough == SeeThrough.OWN
}

/** The label of a part of a region ([MapPart]) in the message that says what is missing. */
fun partLabel(part: String) =
    when (part) {
        MapPart.NAMES -> R.string.part_names
        MapPart.RELIEF -> R.string.part_relief
        MapPart.CONTOURS -> R.string.part_contours
        else -> R.string.part_map
    }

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
        /** The user's own see-through value, in percent (D-55). */
        val own: Int = SeeThrough.OWN_DEFAULT,
        /** The groups opened in the list of regions (D-82), from the top; empty on the first level. */
        val path: List<String> = emptyList(),
    ) : ChooserState {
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

        // Inside a group, only that level; the maps on the phone and one's own maps are on the first.
        val rows: List<MapRow>
            get() = if (path.isNotEmpty()) level else firstLevel

        private val firstLevel: List<MapRow>
            get() =
                installed.mapIndexed { i, p ->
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
                    )
                } +
                    level +
                    // One's own maps are for everyone since D-72: no expert mode.
                    sources.map(MapRow::Source) + MapRow.Import + MapRow.AddSource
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
        BasicText(
            stringResource(R.string.choose_map_title).uppercase(),
            style = MUTED.copy(fontWeight = FontWeight.Bold),
        )
        when (state) {
            is ChooserState.Browsing -> Browsing(maps, state)
            is ChooserState.ConfirmDelete -> ConfirmDelete(maps, state)
            is ChooserState.AddingSource -> AddingSource(maps, state)
            is ChooserState.Cutting -> Cutting(maps, state)
            is ChooserState.Downloading -> Downloading(maps, state)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.Browsing(
    maps: MapsController,
    state: ChooserState.Browsing,
) {
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val note =
            when {
                state.regions == null -> R.string.choose_map_loading
                state.offline -> R.string.no_connection
                else -> R.string.choose_map_wifi
            }
        BasicText(stringResource(note), style = MUTED)
        BasicText(stringResource(R.string.free_space, sizeText(state.freeBytes)), style = MUTED)
        state.rows.forEachIndexed { i, row ->
            val selected = i == state.selected
            val inView = remember { BringIntoViewRequester() }
            LaunchedEffect(selected) { if (selected) inView.bringIntoView() }
            // A small heading above the first line of each kind.
            val heading =
                when {
                    row is MapRow.Installed && i == 0 -> R.string.maps_installed
                    (row is MapRow.Region || row is MapRow.Group) &&
                        state.rows.getOrNull(i - 1).let {
                            it !is MapRow.Region && it !is MapRow.Group
                        } -> R.string.maps_available
                    else -> null
                }
            // Inside a group, the heading says where: "Ready-made regions · Benelux › Belgium".
            heading?.let { id ->
                val where = state.path.map { groupName(it) }.joinToString(" › ")
                BasicText(
                    stringResource(id) + if (where.isEmpty() || i > 0) "" else " · $where",
                    style = MUTED.copy(fontWeight = FontWeight.Bold),
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(inView)
                    .background(if (selected) Look.SELECTED else Color.Transparent, Look.CORNERS)
                    .clickable { maps.select(i) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // `notes` go under the name, in small type: where the map stands (D-53).
                var notes = ""
                val (label, detail) =
                    when (row) {
                        is MapRow.Installed -> {
                            notes =
                                listOfNotNull(
                                    stringResource(R.string.map_on_top).takeIf { row.top },
                                    stringResource(
                                        R.string.map_missing,
                                        row.missing.map { stringResource(partLabel(it)) }.joinToString(", "),
                                    ).takeIf { row.missing.isNotEmpty() },
                                    stringResource(R.string.map_update_available).takeIf { row.update },
                                    row.look?.takeIf { it.changed }?.let { lookText(it) },
                                ).joinToString(" · ")
                            row.map.name to sizeText(row.bytes)
                        }
                        is MapRow.Group -> groupName(row.id) to "›"
                        is MapRow.Region ->
                            row.entry.name to
                                (
                                    (
                                        if (state.installed.any { it.map.regionId == row.entry.id }) {
                                            stringResource(R.string.map_installed_mark) + " · "
                                        } else {
                                            ""
                                        }
                                    ) + stringResource(R.string.size_mb, row.entry.downloadBytes / 1_000_000)
                                )
                        is MapRow.Source ->
                            row.source.name to
                                stringResource(R.string.source_cut_here) +
                                // The zooms a source file gave (C7a); a typed source serves them all.
                                if (row.source.minZoom > 0 || row.source.maxZoom < TileSource.MAX_ZOOM) {
                                    " · " +
                                        stringResource(R.string.source_zooms, row.source.minZoom, row.source.maxZoom)
                                } else {
                                    ""
                                }
                        MapRow.Import -> stringResource(R.string.import_file) to ""
                        MapRow.AddSource -> stringResource(R.string.source_add) to ""
                    }
                // The name wraps if it must; what is on the right always stays on one line.
                Column(Modifier.weight(1f)) {
                    BasicText(label, style = if (selected) TEXT.copy(fontWeight = FontWeight.Bold) else TEXT)
                    if (notes.isNotEmpty()) BasicText(notes, style = MUTED)
                }
                BasicText(detail, style = MUTED, softWrap = false)
            }
        }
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
                // D-55, expert mode only: SELECT (or a touch) goes to the next look; left and right set the own value.
                row.look?.let { PanelButton(keyLabel("SELECT", lookText(it)), primary = false, maps::cycleLook) }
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

/** The look of a map in words: "Look: 60 %" for an image map, "Look: lines only" for a drawn one. */
@Composable
private fun lookText(look: LookSetting): String {
    val what =
        when {
            look.vector -> stringResource(if (look.linesOnly) R.string.look_lines_only else R.string.look_complete)
            look.seeThrough == SeeThrough.OPAQUE -> stringResource(R.string.look_opaque)
            else ->
                stringResource(R.string.look_percent, (look.seeThrough.opacity(look.own) * 100).toInt()) +
                    if (look.adjustable) " ◀▶" else ""
        }
    return stringResource(R.string.look, what)
}

/** A weight in megabytes, or in gigabytes from 1 GB: the free space is large, a map is not. */
@Composable
private fun sizeText(bytes: Long) =
    if (bytes >= 1_000_000_000) {
        stringResource(R.string.size_gb, bytes / 1_000_000_000)
    } else {
        stringResource(R.string.size_mb, (bytes + 999_999) / 1_000_000)
    }
