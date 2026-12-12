package ostie.core.map

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.pow

/** The three themes of the map (D-73, D-74, D-77), in the order the menu goes through them. */
enum class MapTheme { DAY, NIGHT, RED_NIGHT }

/**
 * The night colours of the map (D-77): the day style stays the one source of layers, their order, filters and
 * widths; `assets/map/night.json` only says which colour each layer has at night. Red night is computed from those
 * colours ([red]), so it is never a second table to keep in step.
 */
object MapNight {
    /** The layers of a template with the night colour of each layer put over its day colour. */
    fun apply(
        layers: JsonArray,
        table: JsonObject,
        theme: MapTheme,
    ): JsonArray =
        JsonArray(
            layers.map { element ->
                val layer = element.jsonObject
                val paint = layer["paint"] as? JsonObject ?: return@map layer
                val night = table[layer.getValue("id").jsonPrimitive.content] as? JsonObject
                var colours: Map<String, JsonElement> = paint + (night ?: emptyMap())
                if (theme == MapTheme.RED_NIGHT) {
                    colours = colours.mapValues { (key, value) -> if (key.endsWith("-color")) red(value) else value }
                }
                JsonObject(layer + ("paint" to JsonObject(colours)))
            },
        )

    // shortcut: in the night theme too this gives the red of the colour, as the Android code did before iP2
    // (the hillshade and the pale edges of lines only); kept so that both apps draw the same, to look at with Hugo.

    /** A colour of the night style, or in red night the red it becomes. */
    fun colour(
        table: JsonObject?,
        key: String,
        day: String,
        theme: MapTheme,
    ): String =
        if (theme == MapTheme.DAY || table == null) {
            day
        } else {
            red(table.getValue(key)).jsonPrimitive.content
        }

    /** The dark layer put over a photo, which cannot be recoloured: its colour and opacity (D-77). */
    fun veil(
        table: JsonObject,
        theme: MapTheme,
    ): Pair<String, Double> =
        table.getValue("_veil").jsonObject.getValue(if (theme == MapTheme.RED_NIGHT) "red" else "night").jsonArray.let {
            it[0].jsonPrimitive.content to it[1].jsonPrimitive.double
        }

    /** Every colour of a paint value (a string, or an expression holding strings) turned red, in one hue. */
    private fun red(value: JsonElement): JsonElement =
        when {
            value is JsonPrimitive && value.isString ->
                if (value.content.length == 7 && value.content[0] == '#') JsonPrimitive(red(value.content)) else value
            value is JsonArray -> JsonArray(value.map(::red))
            else -> value
        }

    /** The red of the same lightness: no green and no blue, so that no other hue is left in the dark. */
    fun red(hex: String): String = "#${byte(lightness(hex).coerceAtMost(255))}0000"

    private fun lightness(hex: String): Int {
        val v = hex.substring(1).toInt(16)
        val l = 0.3 * (v shr 16 and 255) + 0.59 * (v shr 8 and 255) + 0.11 * (v and 255)
        return (255 * (l / 255).pow(0.75)).toInt()
    }

    /** Two upper-case hexadecimal digits, as `%02X`. */
    private fun byte(v: Int) = v.toString(16).uppercase().padStart(2, '0')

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
        if (theme == MapTheme.RED_NIGHT) return "#${byte((40 + lightness(hex) * 0.82).toInt())}0000"

        fun dim(shift: Int) = byte(minOf(v shr shift and 255, 0xD8))
        return "#${dim(16)}${dim(8)}${dim(0)}"
    }
}
