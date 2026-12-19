package ostie.app

import ostie.core.grid.LatLon
import ostie.core.map.InstalledMap
import ostie.core.map.MapCoverage
import ostie.core.map.MapInfo
import ostie.core.map.SourcedMap
import ostie.core.map.StyleMap
import ostie.core.map.firstAnswer
import ostie.core.search.Hit
import ostie.core.search.Search
import java.io.Closeable

/**
 * The maps installed on the phone as the screen uses them (D-53): drawn together, searched together,
 * read together for altitudes. Upper map first. [load] opens what each map's files hold; [close]
 * lets go of them before the next [load].
 */
class MapStack(
    private val maps: MapFiles,
) : Closeable {
    private class Loaded(
        val installed: MapFiles.Installed,
        val info: MapInfo?,
        val relief: ReliefFile?,
    ) {
        val coverage get() = info?.let { MapCoverage(installed.map.stem, it.southWest, it.northEast) }
    }

    @Volatile
    private var loaded = emptyList<Loaded>()

    private var names = emptyList<NamesIndex>()

    /** What the Maps screen lists. */
    val installed get() = loaded.map { it.installed }

    /** Area and zooms of the upper map, to frame the view on it; `null` with no map. */
    val topInfo get() = loaded.firstOrNull()?.info

    /** Reads the folder again. Slow: not on the main thread. */
    fun load() {
        // Swapped before the old files are closed: the main thread reads altitudes meanwhile.
        val old = loaded
        // A map the safe start left out (D-63) is neither drawn, searched nor read for altitudes.
        loaded =
            maps.installed().filter { !it.map.leftOut }.map {
                Loaded(
                    it,
                    maps.info(it.file),
                    it.relief?.let(ReliefFile::open),
                )
            }
        old.forEach { it.relief?.close() }
    }

    /** Every map, top first, with the line of the Map panel an image map is on (D-104). */
    val sourced: List<SourcedMap>
        get() =
            loaded.map {
                SourcedMap(
                    StyleMap(
                        file = it.installed.file.absolutePath,
                        vector = it.info?.vector ?: true,
                        relief = it.installed.relief?.absolutePath,
                        contours = it.installed.contours?.absolutePath,
                        southWest = it.info?.southWest,
                        northEast = it.info?.northEast,
                        minZoom = it.info?.minZoom ?: 0,
                    ),
                    it.installed.map.imagesKey(it.info?.jpeg ?: false),
                )
            }

    /** The upper map of images on the line [key]: what names the line. */
    fun imagesOf(key: String): InstalledMap? =
        loaded
            .firstOrNull {
                it.info?.vector == false &&
                    it.installed.map.imagesKey(
                        it.info.jpeg,
                    ) == key
            }?.installed
            ?.map

    /** Whether an installed map covers [place] (F5: the maps of a mission). */
    fun covers(place: LatLon): Boolean = loaded.any { it.coverage?.covers(place) == true }

    /** Altitude from the uppermost map that covers `place` and has relief, or `null`. */
    @Synchronized
    fun elevation(place: LatLon): Double? {
        // Read once: load() may swap the list in between (audit, finding 8).
        val now = loaded
        return now.mapNotNull { it.coverage }.firstAnswer(place) { c ->
            now.first { it.installed.map.stem == c.stem }.relief?.elevation(place)
        }
    }

    /** Altitudes along a line, from the uppermost map that has relief under the whole line. */
    @Synchronized
    fun profile(
        from: LatLon,
        to: LatLon,
        samples: Int,
    ): List<Double>? = loaded.firstNotNullOfOrNull { it.relief?.profile(from, to, samples) }

    /** Opens the names file of every map; the search then reads them. */
    fun openNames() {
        names.forEach { it.close() }
        names = loaded.mapNotNull { l -> l.installed.names?.let { NamesIndex.open(it) } }
    }

    /** The places, streets and addresses of every map, a place found in two maps once. */
    fun findNames(
        query: String,
        near: LatLon,
        limit: Int,
    ): List<Hit> = Search.merge(names.map { it.find(query, near, limit) }, limit)

    override fun close() {
        loaded.forEach { it.relief?.close() }
        names.forEach { it.close() }
        loaded = emptyList()
        names = emptyList()
    }
}
