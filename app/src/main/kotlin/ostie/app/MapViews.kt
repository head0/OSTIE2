package ostie.app

import androidx.annotation.StringRes
import ostie.core.map.MapViewMode
import java.io.File

/** The name of a view on Android; the views themselves are the core's (`ostie.core.map.MapViews`). */
@get:StringRes
val MapViewMode.label: Int
    get() =
        when (this) {
            MapViewMode.MAP -> R.string.view_map
            MapViewMode.PHOTO -> R.string.view_photo
            MapViewMode.LINES_OVER_PHOTO -> R.string.view_lines_over_photo
            MapViewMode.SEE_THROUGH -> R.string.view_see_through
        }

/** The view, the relief and the contours, kept after a restart. The see-through percent is [SeeThroughOwnSetting]. */
class MapViewSetting(
    dir: File,
) {
    private val file = File(dir, "map-view")
    private val noRelief = File(dir, "no-relief")
    private val noContours = File(dir, "no-contours")

    var mode: MapViewMode = MapViewMode.stored(file.takeIf { it.exists() }?.readText())
        set(value) {
            file.writeText(value.name)
            field = value
        }

    var relief: Boolean = !noRelief.exists()
        set(value) {
            if (value) noRelief.delete() else noRelief.createNewFile()
            field = value
        }

    var contours: Boolean = !noContours.exists()
        set(value) {
            if (value) noContours.delete() else noContours.createNewFile()
            field = value
        }
}
