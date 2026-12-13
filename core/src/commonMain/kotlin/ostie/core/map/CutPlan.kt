package ostie.core.map

import ostie.core.grid.LatLon

/**
 * What a cut out of a map source takes (F-25), the same on both phones: the area, its zooms, the
 * tiles weighed before anything is downloaded, and the limit. Downloading the tiles is the phone's job.
 */
object CutPlan {
    /** Above this, an area is refused: hours of download, and no provider likes it. */
    const val MAX_TILES = 20_000L

    /** Tiles weighed to tell the size of a cut before it starts. */
    const val SAMPLES = 5

    private const val FINEST_ZOOM = 19
    private const val DEFAULT_LEVELS = 3

    /** The most detailed zoom a cut from `source` may reach. */
    fun finest(source: TileSource) = source.maxZoom.coerceAtMost(FINEST_ZOOM)

    /** The area to cut is what the map shows now, from its zoom to a few levels closer, inside the source's zooms (C7a). */
    fun area(
        source: TileSource,
        southWest: LatLon,
        northEast: LatLon,
        zoom: Double,
    ): TileArea {
        val finest = finest(source)
        val from = zoom.toInt().coerceIn(source.minZoom.coerceAtMost(finest), finest)
        return TileArea(southWest, northEast, from, (from + DEFAULT_LEVELS).coerceAtMost(finest))
    }

    /** More or less detail: the closest zoom moves by `by`, between the first zoom and the finest. */
    fun detail(
        area: TileArea,
        source: TileSource,
        by: Int,
    ): TileArea = area.copy(maxZoom = (area.maxZoom + by).coerceIn(area.minZoom, finest(source)))

    /** A few tiles taken across the area at its most detailed zoom, to weigh. */
    fun samples(area: TileArea): List<Tile> {
        val finest = area.copy(minZoom = area.maxZoom).tiles()
        val step = (finest.size / SAMPLES).coerceAtLeast(1)
        return finest.filterIndexed { i, _ -> i % step == 0 }.take(SAMPLES)
    }

    /** The weight of one tile from the sizes of those that came; `null` if none came. */
    fun tileBytes(sizes: List<Int>): Long? = if (sizes.isEmpty()) null else sizes.sum().toLong() / sizes.size

    fun tooMany(area: TileArea) = area.count() > MAX_TILES
}
