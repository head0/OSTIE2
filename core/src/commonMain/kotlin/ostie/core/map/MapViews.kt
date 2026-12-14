package ostie.core.map

/**
 * One chosen view for all the maps (D-64 points 5 and 6, D-72): it replaces the look of each map
 * (D-55), whose saved values are left in the maps' index, unread. Pure code, read by both phones; each phone
 * names the views in its own words and keeps the chosen one, by [name], after a restart.
 */
enum class MapViewMode {
    MAP,
    PHOTO,
    LINES_OVER_PHOTO,
    SEE_THROUGH,
    ;

    companion object {
        /** The view kept by its [name]; the map for nothing kept or a name this version does not know. */
        fun stored(name: String?): MapViewMode = entries.firstOrNull { it.name == name?.trim() } ?: MAP
    }
}

/**
 * The order and look of the maps in `mode`. `vectors` says, top map first, which maps are drawn
 * (the others are photos, cut out of a source). Returns the indexes into `vectors`, lowest first, as
 * the style draws them; inside each kind the maps keep their order (*Show first*). `alpha` is how much
 * of the photo is seen in the see-through view, in percent.
 */
fun arrange(
    vectors: List<Boolean>,
    mode: MapViewMode,
    alpha: Int,
): List<Pair<Int, MapLook>> {
    val drawn = vectors.indices.filter { vectors[it] }
    val photos = vectors.indices.filter { !vectors[it] }
    val (top, bottom, look) =
        when (if (photos.isEmpty()) MapViewMode.MAP else mode) {
            MapViewMode.MAP -> Triple(drawn, photos, MapLook())
            MapViewMode.PHOTO -> Triple(photos, drawn, MapLook())
            MapViewMode.LINES_OVER_PHOTO -> Triple(drawn, photos, MapLook(linesOnly = true))
            MapViewMode.SEE_THROUGH -> Triple(photos, drawn, MapLook(opacity = alpha / 100.0))
        }
    return bottom.reversed().map { it to MapLook() } + top.reversed().map { it to look }
}

/** [maps], top first as the maps are listed: the same maps lowest first, as the style draws them, in [mode]. */
fun arranged(
    maps: List<StyleMap>,
    mode: MapViewMode,
    alpha: Int,
): List<StyleMap> =
    arrange(maps.map { it.vector }, mode, alpha).map { (i, look) ->
        maps[i].let {
            StyleMap(
                it.file,
                it.vector,
                it.relief,
                it.contours,
                it.southWest,
                it.northEast,
                it.minZoom,
                look,
            )
        }
    }

/** The next view, for Volume − short; `null` without a photo, where the map is the only view. */
fun nextView(
    mode: MapViewMode,
    hasPhoto: Boolean,
): MapViewMode? = if (hasPhoto) MapViewMode.entries[(mode.ordinal + 1) % MapViewMode.entries.size] else null

/** How much of the photo is seen in the see-through view (*Photo visible at*): by 10 %, from 10 % to 90 %. */
object PhotoPercent {
    const val STEP = 10
    const val MAX = 90

    /** A press on its line: up by 10 %, and from the top back to the bottom. */
    fun pressed(alpha: Int): Int = if (alpha >= MAX) STEP else alpha + STEP

    /** Left (`-1`) or right (`+1`), or its − and + buttons. */
    fun by(
        alpha: Int,
        by: Int,
    ): Int = (alpha + by * STEP).coerceIn(STEP, MAX)
}

/** What the Map panel shows and changes (D-64 point 6). */
data class MapLayers(
    val view: MapViewMode,
    val alpha: Int,
    val grid: Boolean,
    val relief: Boolean,
    val contours: Boolean,
    val hasPhoto: Boolean,
)

/** The lines of the Map panel, top to bottom. */
sealed interface LayerLine {
    data class View(
        val mode: MapViewMode,
    ) : LayerLine

    /** How much of the photo is seen: left and right by 10 % ([PhotoPercent]). */
    data object Alpha : LayerLine

    data object Grid : LayerLine

    data object Relief : LayerLine

    data object Contours : LayerLine

    data object KeepArea : LayerLine

    data object AllMyMaps : LayerLine
}

fun layerLines(l: MapLayers): List<LayerLine> =
    (if (l.hasPhoto) MapViewMode.entries else listOf(MapViewMode.MAP)).map { LayerLine.View(it) } +
        listOfNotNull(LayerLine.Alpha.takeIf { l.view == MapViewMode.SEE_THROUGH && l.hasPhoto }) +
        listOf(LayerLine.Grid, LayerLine.Relief, LayerLine.Contours, LayerLine.KeepArea, LayerLine.AllMyMaps)
