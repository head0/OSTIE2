package ostie.core.map

/**
 * D-104: the Map panel is a list of layers ([LayerList]); what stays here is the kept view, which gives the list its first
 * state ([LayerList.fromView]), and [arrange], the old stacking, which the tests keep as the reference for that.
 *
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

/** What the Map panel shows and changes (D-64 point 6). */
data class MapLayers(
    val view: MapViewMode,
    val alpha: Int,
    val grid: Boolean,
    val relief: Boolean,
    val contours: Boolean,
    val hasPhoto: Boolean,
)
