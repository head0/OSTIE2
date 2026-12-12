package ostie.core.map.legacy

import org.json.JSONArray
import org.json.JSONObject
import ostie.core.map.MapTheme
import kotlin.math.pow

// Frozen copy of the Android code before block iP2 (app/src/main/kotlin/ostie/app/), kept only to prove the
// core gives the same style. Not to be edited.

/**
 * The night colours of the map (D-77): the day style stays the one source of layers, their order, filters and
 * widths; `assets/map/night.json` only says which colour each layer has at night. Red night is computed from those
 * colours ([red]), so it is never a second table to keep in step.
 */
object LegacyMapNight {
    /** Puts the night colour of each layer of `layers` (a template's) over its day colour. In place. */
    fun apply(
        layers: JSONArray,
        table: JSONObject,
        theme: MapTheme,
    ) {
        for (i in 0 until layers.length()) {
            val paint = layers.getJSONObject(i).optJSONObject("paint") ?: continue
            val night = table.optJSONObject(layers.getJSONObject(i).getString("id"))
            night?.keys()?.forEach { paint.put(it, night.get(it)) }
            if (theme == MapTheme.RED_NIGHT) {
                paint
                    .keys()
                    .asSequence()
                    .toList()
                    .filter {
                        it.endsWith(
                            "-color",
                        )
                    }.forEach { paint.put(it, red(paint.get(it))) }
            }
        }
    }

    /** A colour of the night style, or in red night the red it becomes. */
    fun colour(
        table: JSONObject?,
        key: String,
        day: String,
        theme: MapTheme,
    ): String = if (theme == MapTheme.DAY || table == null) day else red(table.getString(key)) as String

    /** The dark layer put over a photo, which cannot be recoloured: its colour and opacity (D-77). */
    fun veil(
        table: JSONObject,
        theme: MapTheme,
    ): Pair<String, Double> =
        table.getJSONObject("_veil").getJSONArray(if (theme == MapTheme.RED_NIGHT) "red" else "night").let {
            it.getString(0) to it.getDouble(1)
        }

    /** Every colour of a paint value (a string, or an expression holding strings) turned red, in one hue. */
    private fun red(value: Any): Any =
        when (value) {
            is String -> if (value.length == 7 && value[0] == '#') red(value) else value
            is JSONArray -> JSONArray().also { out -> for (i in 0 until value.length()) out.put(red(value.get(i))) }
            else -> value
        }

    /** The red of the same lightness: no green and no blue, so that no other hue is left in the dark. */
    fun red(hex: String): String = "#%02X0000".format(lightness(hex).coerceAtMost(255))

    private fun lightness(hex: String): Int {
        val v = hex.substring(1).toInt(16)
        val l = 0.3 * (v shr 16 and 255) + 0.59 * (v shr 8 and 255) + 0.11 * (v and 255)
        return (255 * (l / 255).pow(0.75)).toInt()
    }

    /**
     * A colour drawn on top of the map (a track, a point, the grid), for the theme: no light brighter than a light grey at night, one red
     * of its own lightness in red night, never fully dark so that a black edge still shows.
     */
    fun overlay(
        hex: String,
        theme: MapTheme,
    ): String {
        if (theme == MapTheme.DAY || hex.length != 7 || hex[0] != '#') return hex
        val v = hex.substring(1).toInt(16)
        if (theme == MapTheme.RED_NIGHT) return "#%02X0000".format((40 + lightness(hex) * 0.82).toInt())

        fun dim(shift: Int) = minOf(v shr shift and 255, 0xD8)
        return "#%02X%02X%02X".format(dim(16), dim(8), dim(0))
    }
}
