package ostie.app

import android.net.Uri
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ostie.core.grid.LatLon
import ostie.core.map.CatalogueEntry
import ostie.core.map.InstalledMap
import ostie.core.map.MbTiles
import ostie.core.map.SeeThrough
import ostie.core.map.TileArea
import ostie.core.map.TileSource

/** What the map shows now: the corners of the view and its zoom. */
class SeenArea(
    val southWest: LatLon,
    val northEast: LatLon,
    val zoom: Double,
)

/**
 * The Maps screen (D-29): what it shows and what its buttons do. Every way to get a map ends in
 * a file in the maps folder; `onInstalled` then shows it. Works with buttons only (F-05), except
 * typing the name and address of a source.
 */
class MapsController(
    private val activity: ComponentActivity,
    private val maps: MapFiles,
    /** One setting for the whole app: the drawing reads the value this screen changes. */
    private val own: SeeThroughOwnSetting,
    private val view: () -> SeenArea?,
    private val pickFile: () -> Unit,
    private val onInstalled: suspend (notice: String?) -> Unit,
    /** The order of the maps changed or one was deleted: draw again, without moving the view. */
    private val onChanged: suspend () -> Unit,
    /** A download that ends while OSTIE is stopped is shown when it comes back (audit, finding 4). */
    private val onScreen: OnScreen,
) {
    var state by mutableStateOf<ChooserState?>(null)
        private set

    private val downloader = MapDownloader(activity, maps, onScreen)
    private val cutter = AreaCutter(activity, maps)
    private val mbtiles = MbTilesImport(activity, maps)
    private val sources = SourceStore(activity)
    private var job: Job? = null

    private fun text(
        id: Int,
        vararg values: Any,
    ) = activity.getString(id, *values)

    /**
     * Opens on the list; the ready-made regions join it when the catalogue has answered (that is
     * also when updates are found: nothing is downloaded without a press of a button, D-53).
     */
    fun open(
        notice: String? = null,
        /** *Keep the map* on the wheel: the selection starts on the sources. */
        showSources: Boolean = false,
    ) {
        job?.cancel()
        state =
            ChooserState.Browsing(
                regions = null,
                // Filled in below, off the main thread (audit, finding 9).
                installed = emptyList(),
                sources = sources.all(),
                selected = 0,
                message = notice,
                freeBytes = maps.freeBytes(),
                own = own.percent,
            )
        job =
            activity.lifecycleScope.launch {
                val installed = installedMaps()
                (state as? ChooserState.Browsing)?.let { state = it.copy(installed = installed) }
                val regions = downloader.catalogue()?.regions
                val browsing = state as? ChooserState.Browsing ?: return@launch
                // No region is suggested (D-82): the selection stays where it is.
                val loaded = browsing.copy(regions = regions.orEmpty(), offline = regions == null)
                // From *Keep the map*: the selection starts on the first source, past the regions.
                val firstSource = loaded.rows.indexOfFirst { it is MapRow.Source || it is MapRow.AddSource }
                state = if (showSources && firstSource >= 0) loaded.copy(selected = firstSource) else loaded
            }
    }

    /**
     * *Keep this area offline* (block I3): with one source, straight to how much the area on screen is,
     * its frame drawn on the map; otherwise the list, on its sources.
     */
    fun keepArea(notice: String) {
        open(notice, showSources = true)
        val browsing = state as? ChooserState.Browsing ?: return
        browsing.sources.singleOrNull()?.let { startCut(browsing, it) }
    }

    /** B, or the close button. Closing during a download cancels it. */
    fun close() {
        job?.cancel()
        job = null
        state = null
    }

    /** Reads the index, each map's header and each file's size: off the main thread (audit, finding 9). */
    private suspend fun installedMaps() =
        withContext(Dispatchers.IO) {
            maps.installed().map {
                OnPhone(
                    if (it.map.leftOut) it.map.copy(name = text(R.string.map_left_out_mark, it.map.name)) else it.map,
                    it.present,
                    it.bytes,
                    maps.info(it.file)?.vector ?: true,
                )
            }
        }

    fun select(index: Int) {
        val browsing = state as? ChooserState.Browsing ?: return
        state = browsing.copy(selected = index.coerceIn(0, maxOf(0, browsing.rows.lastIndex)), message = null)
    }

    /** A, or the main button: what it does depends on the line selected, or on the step. */
    fun confirm() {
        when (val now = state) {
            is ChooserState.Browsing -> {
                when (val row = now.current) {
                    null -> Unit
                    is MapRow.Installed -> putOnTop(now, row.map)
                    is MapRow.Group -> state = now.copy(path = now.path + row.id, selected = 0, message = null)
                    is MapRow.Region -> download(now, row.entry)
                    is MapRow.Source -> startCut(now, row.source)
                    MapRow.Import -> {
                        close()
                        pickFile()
                    }
                    MapRow.AddSource -> state = ChooserState.AddingSource()
                }
            }

            is ChooserState.ConfirmDelete -> {
                delete(now)
            }

            is ChooserState.AddingSource -> {
                addSource(now)
            }

            is ChooserState.Cutting -> {
                if (now.tiles <= MAX_TILES) cut(now)
            }

            else -> {
                Unit
            }
        }
    }

    /** B inside a step goes back to the list; inside a group, up one level, on the group left; on the list it closes. */
    fun back() {
        val now = state
        if (now is ChooserState.Browsing && now.path.isNotEmpty()) {
            val up = now.copy(path = now.path.dropLast(1), message = null)
            state = up.copy(selected = up.rows.indexOf(MapRow.Group(now.path.last())).coerceAtLeast(0))
            return
        }
        when (now) {
            is ChooserState.ConfirmDelete -> state = now.browsing
            is ChooserState.AddingSource, is ChooserState.Cutting -> open()
            else -> close()
        }
    }

    fun edit(
        name: String,
        address: String,
    ) {
        val adding = state as? ChooserState.AddingSource ?: return
        state = adding.copy(name = name, address = address, message = null)
    }

    /** The map goes on top, and the list follows it. */
    private fun putOnTop(
        browsing: ChooserState.Browsing,
        map: InstalledMap,
    ) {
        job =
            activity.lifecycleScope.launch {
                withContext(Dispatchers.IO) { maps.putOnTop(map.stem) }
                onChanged()
                state =
                    browsing.copy(
                        installed = installedMaps(),
                        selected = 0,
                        message = null,
                        freeBytes = maps.freeBytes(),
                    )
            }
    }

    /** SELECT, or the button: the selected map goes to the next step of its look (D-55, expert mode only). */
    fun cycleLook() {
        val browsing = state as? ChooserState.Browsing ?: return
        val row = browsing.current as? MapRow.Installed ?: return
        if (row.look == null) return
        job =
            activity.lifecycleScope.launch {
                withContext(Dispatchers.IO) { maps.cycleLook(row.map.stem, row.look.vector) }
                onChanged()
                state = browsing.copy(installed = installedMaps(), message = null)
            }
    }

    /** Left or right (`direction` -1 or +1) while the map is on its own see-through step: the value moves by 10 %. */
    private fun adjustOwn(direction: Int) {
        val browsing = state as? ChooserState.Browsing ?: return
        val row = browsing.current as? MapRow.Installed ?: return
        if (row.look?.adjustable != true) return
        val next = SeeThrough.ownAfter(own.percent, direction)
        if (next == own.percent) return
        own.percent = next
        job =
            activity.lifecycleScope.launch {
                onChanged()
                state = browsing.copy(own = next, message = null)
            }
    }

    /** Takes the map out, after the confirmation; the style stops reading its files before they go. */
    private fun delete(asking: ChooserState.ConfirmDelete) {
        job =
            activity.lifecycleScope.launch {
                withContext(Dispatchers.IO) { maps.delete(asking.map.stem) }
                onChanged()
                val browsing = asking.browsing
                val installed = installedMaps()
                state =
                    browsing.copy(
                        installed = installed,
                        selected = browsing.selected.coerceAtMost(installed.size),
                        message = null,
                        freeBytes = maps.freeBytes(),
                    )
            }
    }

    /** X: on a source of the list, forget it (maps already cut from it stay); on a map, ask to delete it. */
    fun removeSelected() {
        val browsing = state as? ChooserState.Browsing ?: return
        val row = browsing.current
        if (row is MapRow.Installed) {
            state = ChooserState.ConfirmDelete(row.map, browsing)
            return
        }
        if (row !is MapRow.Source) return
        sources.remove(row.source)
        state =
            browsing.copy(
                sources = sources.all(),
                selected = browsing.selected.coerceAtMost(browsing.rows.lastIndex - 1),
            )
    }

    /** More or less detail in the area to cut: up and down. */
    fun detail(by: Int) {
        val cutting = state as? ChooserState.Cutting ?: return
        val max = (cutting.area.maxZoom + by).coerceIn(cutting.area.minZoom, finest(cutting.source))
        state = cutting.copy(area = cutting.area.copy(maxZoom = max))
    }

    /**
     * An MBTiles file opened with OSTIE (C7b): converted into one more map on top, with its
     * progress on screen. Closing the screen cancels it and leaves nothing behind.
     */
    fun importMbtiles(uri: Uri) {
        job?.cancel()
        state = ChooserState.Downloading("", 0f, converting = true)
        job =
            activity.lifecycleScope.launch {
                val name = withContext(Dispatchers.IO) { mbtiles.displayName(uri) }.orEmpty()
                state = ChooserState.Downloading(name, 0f, converting = true)
                val problem = mbtiles.import(uri) { state = ChooserState.Downloading(name, it, converting = true) }
                onScreen.await("Map import $name")
                if (problem == null) installed() else open(text(mbtilesProblem(problem)))
            }
    }

    private fun mbtilesProblem(problem: MbTiles.Problem) =
        when (problem) {
            MbTiles.Problem.NOT_MBTILES -> R.string.mbtiles_not_mbtiles
            MbTiles.Problem.NO_TILES -> R.string.mbtiles_no_tiles
            MbTiles.Problem.VECTOR -> R.string.mbtiles_vector
            MbTiles.Problem.UNKNOWN_TYPE -> R.string.mbtiles_unknown_type
            MbTiles.Problem.MIXED_TYPES -> R.string.mbtiles_mixed_types
            MbTiles.Problem.BAD_ZOOMS -> R.string.mbtiles_bad_zooms
            MbTiles.Problem.BAD_BOUNDS -> R.string.mbtiles_bad_bounds
            MbTiles.Problem.TOO_MANY -> R.string.mbtiles_too_many
            MbTiles.Problem.DAMAGED -> R.string.mbtiles_damaged
            MbTiles.Problem.NO_SPACE -> R.string.mbtiles_no_space
        }

    private fun finest(source: TileSource) = source.maxZoom.coerceAtMost(FINEST_ZOOM)

    /** A source file opened with OSTIE (C7a): its line joins the list, which opens to show it. */
    fun addFromFile(source: TileSource) {
        val replaced = sources.all().any { it.name == source.name }
        sources.add(source)
        val said = if (replaced) R.string.source_file_replaced else R.string.source_file_added
        open(text(said, source.name, source.minZoom, source.maxZoom))
    }

    private fun addSource(adding: ChooserState.AddingSource) {
        val source = TileSource(adding.name.trim(), adding.address.trim())
        if (!source.isValid) {
            state = adding.copy(message = text(R.string.source_invalid))
            return
        }
        sources.add(source)
        open()
    }

    private fun download(
        browsing: ChooserState.Browsing,
        entry: CatalogueEntry,
    ) {
        state = ChooserState.Downloading(entry.name, 0f)
        job =
            activity.lifecycleScope.launch {
                val outcome = downloader.download(entry) { state = ChooserState.Downloading(entry.name, it) }
                onScreen.await("Map ${entry.name}")
                when (outcome.result) {
                    MapDownloader.Result.INSTALLED -> {
                        if (outcome.missing.isEmpty()) {
                            installed()
                        } else {
                            // The map is there; the list says what did not arrive and one line fetches it.
                            state = null
                            onInstalled(null)
                            open(text(R.string.map_partial, partNames(outcome.missing)))
                        }
                    }

                    MapDownloader.Result.CHECKSUM_MISMATCH -> {
                        state = browsing.copy(message = text(R.string.map_checksum_failed))
                    }

                    MapDownloader.Result.FAILED, MapDownloader.Result.CANCELLED -> {
                        state = browsing.copy(message = text(R.string.map_download_failed))
                    }
                }
            }
    }

    /** Y: on a map with a newer version, download the region again; on one with files missing, fetch only those. */
    fun fixSelected() {
        val browsing = state as? ChooserState.Browsing ?: return
        val row = browsing.current as? MapRow.Installed ?: return
        val entry = row.entry ?: return
        if (row.update) {
            download(browsing, entry)
        } else if (row.fetch.isNotEmpty()) {
            state = ChooserState.Downloading(entry.name, 0f)
            job =
                activity.lifecycleScope.launch {
                    val still =
                        downloader.fetchParts(entry.name, row.map.stem, row.fetch) {
                            state = ChooserState.Downloading(entry.name, it)
                        }
                    onScreen.await("Map ${entry.name}")
                    // The style reads the files that came: draw again, without moving the view.
                    onChanged()
                    open(if (still.isEmpty()) null else text(R.string.map_partial, partNames(still)))
                }
        }
    }

    private fun partNames(parts: List<String>) = parts.joinToString(", ") { text(partLabel(it)) }

    /** The area to cut is what the map shows now, from this zoom to a few levels closer. */
    private fun startCut(
        browsing: ChooserState.Browsing,
        source: TileSource,
    ) {
        val seen = view()
        if (seen == null) {
            state = browsing.copy(message = text(R.string.map_download_failed))
            return
        }
        // Inside the zooms the source serves (C7a).
        val finest = finest(source)
        val from = seen.zoom.toInt().coerceIn(source.minZoom.coerceAtMost(finest), finest)
        val area = TileArea(seen.southWest, seen.northEast, from, (from + DEFAULT_LEVELS).coerceAtMost(finest))
        state = ChooserState.Cutting(source, area)
        job =
            activity.lifecycleScope.launch {
                val bytes = cutter.tileBytes(source, area)
                val cutting = state as? ChooserState.Cutting ?: return@launch
                state =
                    if (bytes ==
                        null
                    ) {
                        browsing.copy(message = text(R.string.source_no_answer))
                    } else {
                        cutting.copy(tileBytes = bytes)
                    }
            }
    }

    private fun cut(cutting: ChooserState.Cutting) {
        val name = cutting.source.name
        state = ChooserState.Downloading(name, 0f)
        job =
            activity.lifecycleScope.launch {
                val result =
                    cutter.cut(cutting.source, cutting.area) {
                        state =
                            ChooserState.Downloading(name, it.coerceAtMost(1f))
                    }
                onScreen.await("Map $name")
                when (result.result) {
                    AreaCutter.Result.INSTALLED ->
                        installed(
                            if (result.missing >
                                0
                            ) {
                                text(R.string.map_cut_missing, result.missing, result.total)
                            } else {
                                null
                            },
                        )
                    AreaCutter.Result.NOTHING -> state = cutting.copy(message = text(R.string.source_no_answer))
                    AreaCutter.Result.FAILED -> state = cutting.copy(message = text(R.string.map_download_failed))
                }
            }
    }

    private suspend fun installed(notice: String? = null) {
        state = null
        onInstalled(notice)
    }

    /** While the screen is open, buttons drive it. `false` for a key it has no use for. */
    fun handleKey(keyCode: Int): Boolean {
        val now = state ?: return false
        // Typing a source: every key but A and B belongs to the text.
        if (now is ChooserState.AddingSource &&
            keyCode !in setOf(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B)
        ) {
            return false
        }
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_VOLUME_UP -> move(now, -1)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN -> move(now, 1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> confirm()
            KeyEvent.KEYCODE_BUTTON_X -> removeSelected()
            KeyEvent.KEYCODE_BUTTON_Y -> fixSelected()
            KeyEvent.KEYCODE_BUTTON_SELECT -> cycleLook()
            KeyEvent.KEYCODE_DPAD_LEFT -> adjustOwn(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> adjustOwn(1)
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> back()
            else -> return false
        }
        return true
    }

    private fun move(
        now: ChooserState,
        by: Int,
    ) {
        when (now) {
            is ChooserState.Browsing -> select(now.selected + by)
            // Up is more detail.
            is ChooserState.Cutting -> detail(-by)
            else -> Unit
        }
    }

    companion object {
        /** Above this, an area is refused: hours of download, and no provider likes it. */
        const val MAX_TILES = 20_000L
        private const val FINEST_ZOOM = 19
        private const val DEFAULT_LEVELS = 3
    }
}
