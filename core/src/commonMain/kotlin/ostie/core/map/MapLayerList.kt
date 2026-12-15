package ostie.core.map

import ostie.core.grid.LatLon

/**
 * One line of the Map panel's list of layers (D-104): which maps it draws ([key]), whether it is shown, and how
 * much of it is seen, in percent ([LayerList.STEP] to 100).
 */
data class MapLayer(
    val key: String,
    val shown: Boolean = true,
    val percent: Int = 100,
)

/** A drawn map or a map of images as the list arranges it: [source] says which line an image map is on. */
class SourcedMap(
    val map: StyleMap,
    /** [LayerList.imagesKey] of the line of an image map; ignored for a drawn map. */
    val source: String,
)

/**
 * The layers of the Map panel, top first (D-104): *Map* (every drawn map), *Map lines* (the same maps as lines
 * only) and one line per source of images. The list keeps every source it has met, on the screen or not, so that
 * one coming back has its place and settings. A hidden mark, [ANCHOR], says where a new source goes and how much
 * of it is seen at first: it carries the view chosen before D-104 over to the list.
 */
data class LayerList(
    val layers: List<MapLayer>,
) {
    /** The lines listed now: *Map*, *Map lines* and the sources in [onScreen], in their order. */
    fun listed(onScreen: Set<String>): List<MapLayer> =
        layers.filter { it.key == MAP || it.key == LINES || it.key in onScreen }

    /** Every source in [sources] has a line; a new one goes just above the [ANCHOR], seen as much as the mark says. */
    fun withSources(sources: Collection<String>): LayerList {
        val known = layers.map { it.key }.toSet()
        val new = sources.distinct().filter { it !in known }
        if (new.isEmpty()) return this
        val at = layers.indexOfFirst { it.key == ANCHOR }
        val percent = layers[at].percent
        return LayerList(layers.take(at) + new.map { MapLayer(it, true, percent) } + layers.drop(at))
    }

    /**
     * The listed lines put in the order [listedOrder] (their keys, top first). The lines not listed keep their places
     * in between, so that a source that left the screen comes back where it was.
     */
    fun reordered(listedOrder: List<String>): LayerList {
        val slots = layers.indices.filter { layers[it].key in listedOrder }
        require(slots.size == listedOrder.size) { "Not the listed lines: $listedOrder" }
        val byKey = layers.associateBy { it.key }
        val out = layers.toMutableList()
        slots.zip(listedOrder).forEach { (slot, key) -> out[slot] = byKey.getValue(key) }
        return LayerList(out)
    }

    /** The listed line at [from] moved to [to] (indexes in [listed]). */
    fun moved(
        onScreen: Set<String>,
        from: Int,
        to: Int,
    ): LayerList {
        val keys = listed(onScreen).map { it.key }.toMutableList()
        if (from !in keys.indices || to !in keys.indices) return this
        keys.add(to, keys.removeAt(from))
        return reordered(keys)
    }

    fun shown(
        key: String,
        shown: Boolean,
    ) = change(key) { it.copy(shown = shown) }

    /** The line's percent one step up (`+1`) or down (`-1`), from [STEP] to 100. */
    fun percent(
        key: String,
        by: Int,
    ) = change(key) { it.copy(percent = (it.percent + by * STEP).coerceIn(STEP, 100)) }

    private fun change(
        key: String,
        f: (MapLayer) -> MapLayer,
    ) = LayerList(layers.map { if (it.key == key) f(it) else it })

    /**
     * The maps for the style, lowest first: each shown line draws its maps, in their order, with its percent; *Map
     * lines* draws the drawn maps again as lines only. [maps] are top first, as the phone lists them.
     */
    fun arranged(maps: List<SourcedMap>): List<StyleMap> {
        val list = withSources(maps.filter { !it.map.vector }.map { it.source })
        val drawn = maps.filter { it.map.vector }.map { it.map }
        return list.layers
            .filter { it.shown && it.key != ANCHOR }
            .flatMap { layer ->
                val look = MapLook(opacity = layer.percent / 100.0, linesOnly = layer.key == LINES)
                val of =
                    when (layer.key) {
                        MAP, LINES -> drawn
                        else -> maps.filter { !it.map.vector && it.source == layer.key }.map { it.map }
                    }
                of.map { it.looking(look) }
            }.reversed()
    }

    /** Kept as text, one line per layer: key, shown (`1` or `0`), percent. */
    fun encode(): String = layers.joinToString("\n") { "${it.key}\t${if (it.shown) 1 else 0}\t${it.percent}" }

    /** What Volume − short gives now (D-104): the next of map on top, photos on top, map lines on top. */
    fun next(onScreen: Set<String>): LayerList? {
        val photos = listed(onScreen).filter { it.key != MAP && it.key != LINES }
        if (photos.isEmpty()) return null
        val top = listed(onScreen).firstOrNull { it.shown }?.key
        return when (top) {
            MAP -> photosOnTop()
            LINES -> mapOnTop()
            else -> linesOnTop()
        }
    }

    private fun images() = layers.filter { it.key != MAP && it.key != LINES }

    private fun get(key: String) = layers.first { it.key == key }

    private fun mapOnTop() = LayerList(listOf(get(MAP).copy(shown = true), get(LINES).copy(shown = false)) + images())

    private fun photosOnTop() =
        LayerList(images().map { it.copy(shown = true) } + get(MAP).copy(shown = true) + get(LINES).copy(shown = false))

    private fun linesOnTop() =
        LayerList(
            listOf(get(LINES).copy(shown = true)) + images().map { it.copy(shown = true) } +
                get(MAP).copy(shown = false),
        )

    companion object {
        const val MAP = "map"
        const val LINES = "lines"
        const val ANCHOR = "new-photos"
        const val STEP = 10

        /** The key of the line of a source of images. */
        fun imagesKey(source: String) = "images:$source"

        /**
         * First start after D-104: the list that draws what the kept [view] drew. [alpha] is the photo's percent of the
         * see-through view.
         */
        fun fromView(
            view: MapViewMode,
            alpha: Int,
        ): LayerList {
            val map = MapLayer(MAP)
            val lines = MapLayer(LINES, shown = false)
            val photos = MapLayer(ANCHOR)
            return LayerList(
                when (view) {
                    MapViewMode.MAP -> listOf(map, lines, photos)
                    MapViewMode.PHOTO -> listOf(photos, map, lines)
                    MapViewMode.LINES_OVER_PHOTO -> listOf(lines.copy(shown = true), photos, map.copy(shown = false))
                    MapViewMode.SEE_THROUGH -> listOf(photos.copy(percent = alpha.coerceIn(STEP, 100)), map, lines)
                },
            )
        }

        /** The kept list; `null` when nothing is kept or it cannot be read, and then [fromView] gives it. */
        fun decode(text: String?): LayerList? {
            val layers =
                text?.lines()?.filter { it.isNotBlank() }?.map { line ->
                    val f = line.split('\t')
                    if (f.size != 3) return null
                    MapLayer(f[0], f[1] == "1", f[2].toIntOrNull()?.coerceIn(STEP, 100) ?: return null)
                } ?: return null
            if (layers.map { it.key }.toSet().size != layers.size) return null
            return if (listOf(MAP, LINES, ANCHOR).all { k -> layers.any { it.key == k } }) LayerList(layers) else null
        }

        /** The sources whose maps cross the screen, from `sw` to `ne`; a map without a rectangle is everywhere. */
        fun onScreen(
            maps: List<SourcedMap>,
            sw: LatLon,
            ne: LatLon,
        ): Set<String> =
            maps
                .filter { !it.map.vector }
                .filter {
                    val a = it.map.southWest
                    val b = it.map.northEast
                    a == null || b == null || (a.lat <= ne.lat && b.lat >= sw.lat && a.lon <= ne.lon && b.lon >= sw.lon)
                }.map { it.source }
                .toSet()
    }
}

/** The same map with another look. */
fun StyleMap.looking(look: MapLook) = StyleMap(file, vector, relief, contours, southWest, northEast, minZoom, look)

/** A line of the Map panel (D-104): the layers listed now, then what is drawn over every map, then the ways to more maps. */
sealed interface MapPanelLine {
    data class Layer(
        val key: String,
    ) : MapPanelLine

    data object Grid : MapPanelLine

    data object Relief : MapPanelLine

    data object Contours : MapPanelLine

    data object KeepArea : MapPanelLine

    data object AllMyMaps : MapPanelLine
}

fun mapPanelLines(listed: List<MapLayer>): List<MapPanelLine> =
    listed.map { MapPanelLine.Layer(it.key) } +
        listOf(
            MapPanelLine.Grid,
            MapPanelLine.Relief,
            MapPanelLine.Contours,
            MapPanelLine.KeepArea,
            MapPanelLine.AllMyMaps,
        )
