package ostie.app

import ostie.core.map.LayerList
import ostie.core.map.MapViewMode
import java.io.File

/**
 * The relief and the contours, kept after a restart, and the view chosen before D-104, which is only read once:
 * to give the first list of layers ([MapLayersSetting]).
 */
class MapViewSetting(
    dir: File,
) {
    private val file = File(dir, "map-view")
    private val noRelief = File(dir, "no-relief")
    private val noContours = File(dir, "no-contours")

    val mode: MapViewMode get() = MapViewMode.stored(file.takeIf { it.exists() }?.readText())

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

/**
 * The Map panel's list of layers (D-104), kept after a restart in `map-layers`. Without it, the list is made from
 * the view and the see-through percent kept before ([MapViewSetting], [SeeThroughOwnSetting]), whose files stay.
 */
class MapLayersSetting(
    dir: File,
    oldView: () -> MapViewMode,
    oldPercent: () -> Int,
) {
    private val file = File(dir, "map-layers")

    var list: LayerList =
        LayerList.decode(file.takeIf { it.exists() }?.readText()) ?: LayerList.fromView(oldView(), oldPercent())
        set(value) {
            if (value != field) file.writeText(value.encode())
            field = value
        }
}
