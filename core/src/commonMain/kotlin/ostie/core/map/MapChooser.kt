package ostie.core.map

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

    /** One of the open sources OSTIE offers (D-103): cut the area on screen out of it, as out of one's own. */
    data class Open(
        val open: OpenSource,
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
                    // The open sources by country (D-103), then one's own, for everyone since D-72.
                    else -> level + OpenSources.all.map(MapRow::Open) + sources.map(MapRow::Source) + MapRow.AddSource
                }

        /** The official maps first, then one's own; each family in the order it is drawn in. */
        private val mine: List<MapRow.Installed>
            get() =
                installed
                    .mapIndexed { i, p ->
                        val entry = regions?.firstOrNull { it.id == p.map.regionId }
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
        /** A saved source being renamed (D-101): only its name is typed. */
        val renaming: TileSource? = null,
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

/** The heading above the first line of a family on the Maps screen. */
enum class MapHeading { OFFICIAL, OWN, AVAILABLE, OPEN, SOURCES }

/** The heading above `row`, whose line above is `before`; `null` inside a family. */
fun headingAbove(
    row: MapRow,
    before: MapRow?,
): MapHeading? {
    val familyBefore = (before as? MapRow.Installed)?.map?.family
    return when (row) {
        is MapRow.Installed ->
            when {
                row.map.family == familyBefore -> null
                row.map.family == MapFamily.OFFICIAL -> MapHeading.OFFICIAL
                else -> MapHeading.OWN
            }
        // With none of one's own yet, the line that opens a file still has its heading.
        MapRow.Import -> MapHeading.OWN.takeIf { familyBefore != MapFamily.OWN }
        is MapRow.Region, is MapRow.Group -> MapHeading.AVAILABLE.takeIf { before == null }
        // One heading per country: the line says which.
        is MapRow.Open -> MapHeading.OPEN.takeIf { (before as? MapRow.Open)?.open?.country != row.open.country }
        is MapRow.Source, MapRow.AddSource -> MapHeading.SOURCES.takeIf { before !is MapRow.Source }
    }
}

/** The main button (A) of the Maps screen for the selected line. */
enum class MapAction { PUT_ON_TOP, OPEN_GROUP, DOWNLOAD, CUT, CHOOSE }

/** What A does on the selected line; `null` on the map already on top, or with no line. */
val ChooserState.Browsing.action: MapAction?
    get() =
        when (val row = current) {
            is MapRow.Installed -> if (row.top) null else MapAction.PUT_ON_TOP
            is MapRow.Group -> MapAction.OPEN_GROUP
            is MapRow.Region -> MapAction.DOWNLOAD
            is MapRow.Source, is MapRow.Open -> MapAction.CUT
            MapRow.Import, MapRow.AddSource -> MapAction.CHOOSE
            null -> null
        }

/** What Y does on a map: the region again if the catalogue has a newer one, else only the files it lacks. */
enum class MapFix { UPDATE, FETCH }

val MapRow.Installed.fix: MapFix?
    get() =
        when {
            update -> MapFix.UPDATE
            fetch.isNotEmpty() -> MapFix.FETCH
            else -> null
        }
