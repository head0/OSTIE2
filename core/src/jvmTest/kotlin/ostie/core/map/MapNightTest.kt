package ostie.core.map

import org.json.JSONArray
import org.json.JSONObject
import ostie.core.grid.LatLon
import java.io.File
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** D-77: the map has night colours of its own, red night is drawn from them. */
class MapNightTest {
    private val template = File("../app/src/main/assets/map/style.json").readText()
    private val contoursLayers = File("../app/src/main/assets/map/contours-layers.json").readText()
    private val night = File("../app/src/main/assets/map/night.json").readText()
    private val maps =
        listOf(StyleMap("/m/a.pmtiles", relief = "/m/a.relief", contours = "/m/a.contours"))

    private fun compose(
        theme: MapTheme,
        list: List<StyleMap> = maps,
    ) = MapStyle.compose(template, "/m/world.pmtiles", list, contoursLayers, theme = theme, night = night)

    private fun layers(style: String): List<JSONObject> =
        JSONObject(style).getJSONArray("layers").let { l -> (0 until l.length()).map(l::getJSONObject) }

    private val hex = Regex("#[0-9A-Fa-f]{6}")

    private fun paintColours(layer: JSONObject): List<String> =
        hex
            .findAll(
                layer.optJSONObject("paint")?.toString() ?: "",
            ).map { it.value }
            .toList()

    private fun rgb(c: String) =
        Triple(c.substring(1, 3).toInt(16), c.substring(3, 5).toInt(16), c.substring(5, 7).toInt(16))

    private fun luminance(c: String): Double {
        val (r, g, b) = rgb(c)

        fun lin(v: Int) = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    private fun contrast(
        a: String,
        b: String,
    ) = luminance(a).coerceAtLeast(luminance(b)).let { hi ->
        (hi + 0.05) / (luminance(a).coerceAtMost(luminance(b)) + 0.05)
    }

    private fun paint(
        style: String,
        id: String,
        key: String,
    ) = layers(style).first { it.getString("id") == id }.getJSONObject("paint").getString(key)

    @Test
    fun N1_theDayStyleIsUnchanged() {
        val day = MapStyle.compose(template, "/m/world.pmtiles", maps, contoursLayers)
        assertEquals(day, compose(MapTheme.DAY))
    }

    @Test
    fun N1_everyColourOfTheStyleHasANightColour() {
        val table = JSONObject(night)
        val all = JSONObject(template).getJSONArray("layers") + JSONObject(contoursLayers).getJSONArray("layers")
        for (layer in all) {
            val paint = layer.optJSONObject("paint") ?: continue
            for (key in paint.keys().asSequence().filter { it.endsWith("-color") }) {
                assertTrue(
                    table.optJSONObject(layer.getString("id"))?.has(key) == true,
                    "${layer.getString("id")} $key",
                )
            }
        }
    }

    @Test
    fun N1_theOrderOfTheLayersIsTheSameInEveryTheme() {
        val ids = MapTheme.entries.map { t -> layers(compose(t)).map { it.getString("id") } }
        assertEquals(ids[0], ids[1])
        assertEquals(ids[0], ids[2])
        assertTrue("contours-index" in ids[0])
    }

    @Test
    fun N1_nightHasNoDayColourLeft() {
        val day = layers(compose(MapTheme.DAY)).flatMap(::paintColours).toSet()
        val dark = layers(compose(MapTheme.NIGHT)).flatMap(::paintColours).toSet()
        // The ground and the water were pale by day; nothing of the day's light ground stays at night.
        assertFalse("#FBFAF6" in dark || "#BFE0F4" in dark || "#C6EEA6" in dark)
        assertNotEquals(day, dark)
    }

    @Test
    fun N1_redNightHasOnlyReds() {
        for (layer in layers(compose(MapTheme.RED_NIGHT))) {
            for (c in paintColours(layer)) {
                val (_, g, b) = rgb(c)
                assertTrue(g <= 16 && b <= 16, "${layer.getString("id")} $c")
            }
        }
        // The ground of an upper map too, and the hillshade.
        val two = maps + StyleMap("/m/b.pmtiles", southWest = LatLon(1.0, 1.0), northEast = LatLon(2.0, 2.0))
        assertTrue(
            layers(compose(MapTheme.RED_NIGHT, two)).flatMap(::paintColours).all {
                rgb(it).let { (_, g, b) ->
                    g <=
                        16 &&
                        b <= 16
                }
            },
        )
    }

    @Test
    fun N1_namesReadAgainstTheGround() {
        // 7:1 at night, 3:1 in red night where only one hue is left (and the eye is dark-adapted).
        for ((theme, least) in listOf(MapTheme.NIGHT to 7.0, MapTheme.RED_NIGHT to 3.0)) {
            val style = compose(theme)
            val ground = paint(style, "background", "background-color")
            for (id in listOf(
                "world-water-names",
                "world-road-names",
                "world-places-locality",
                "world-places-region",
                "world-places-country",
                "contours-labels",
            )) {
                val c = contrast(paint(style, id, "text-color"), ground)
                assertTrue(c >= least, "$theme $id $c")
            }
        }
    }

    @Test
    fun N1_theHierarchyOfTheDayMapIsKept() {
        for (theme in listOf(MapTheme.NIGHT, MapTheme.RED_NIGHT)) {
            val s = compose(theme)

            fun lum(
                id: String,
                key: String = "line-color",
            ) = luminance(paint(s, id, key))
            assertTrue(lum("contours-index") > lum("contours"), "$theme index contours")
            assertTrue(lum("region-highways") > lum("region-roads-minor"), "$theme main road")
            assertTrue(lum("region-paths") > lum("region-earth", "fill-color"), "$theme path")
            // A path is drawn dashed, as by day, and widths are those of the one style.
            val l = layers(s).first { it.getString("id") == "region-paths" }
            assertTrue(l.getJSONObject("paint").has("line-dasharray"))
        }
    }

    @Test
    fun N1_aPhotoKeepsAVeilOfItsOwnAboveItAndUnderTheLines() {
        val photo = StyleMap("/m/p.pmtiles", vector = false)
        val day = layers(compose(MapTheme.DAY, maps + photo)).map { it.getString("id") }
        assertEquals("region2-images", day.last())
        for (theme in listOf(MapTheme.NIGHT, MapTheme.RED_NIGHT)) {
            val ids = layers(compose(theme, maps + photo)).map { it.getString("id") }
            assertEquals(listOf("region2-images", "region2-veil"), ids.takeLast(2))
        }
        // A drawn map has no veil: it has night colours.
        assertFalse(layers(compose(MapTheme.NIGHT)).any { it.getString("id").endsWith("veil") })
        val red = layers(compose(MapTheme.RED_NIGHT, maps + photo)).last().getJSONObject("paint")
        assertEquals("#4A0000", red.getString("fill-color"))
    }

    @Test
    fun N1_overlaysOnTheMapKeepTheirColoursApart() {
        assertEquals("#1E6FD9", MapNight.overlay("#1E6FD9", MapTheme.DAY))
        val dim = MapNight.overlay("#FFFFFF", MapTheme.NIGHT)
        assertTrue(luminance(dim) < luminance("#FFFFFF") && luminance(dim) > 0.3)
        val reds = listOf("#1E6FD9", "#FFFFFF", "#000000", "#C2006B").map { MapNight.overlay(it, MapTheme.RED_NIGHT) }
        assertTrue(reds.all { rgb(it).let { (_, g, b) -> g == 0 && b == 0 } })
        // Light stays lighter than dark, black halo stays dark.
        assertTrue(rgb(reds[1]).first > rgb(reds[0]).first && rgb(reds[0]).first > rgb(reds[2]).first)
    }

    private operator fun JSONArray.plus(o: JSONArray): List<JSONObject> =
        (0 until length()).map(::getJSONObject) + (0 until o.length()).map(o::getJSONObject)
}
