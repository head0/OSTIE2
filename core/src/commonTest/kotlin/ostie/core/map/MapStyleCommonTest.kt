package ostie.core.map

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The map style on every platform, iPhone included (block iP2), with a small template; the real one is in jvmTest. */
class MapStyleCommonTest {
    private val template =
        """
        {"version": 8, "glyphs": "asset://fonts/{fontstack}/{range}.pbf",
         "sources": {"base": {"type": "vector", "url": "{MAP}"}},
         "layers": [
          {"id": "background", "type": "background", "paint": {"background-color": "#FBFAF6"}},
          {"id": "earth", "type": "fill", "source": "base", "source-layer": "earth", "paint": {"fill-color": "#F0EEE6"}},
          {"id": "water", "type": "fill", "source": "base", "source-layer": "water", "paint": {"fill-color": "#BFE0F4"}}]}
        """
    private val night =
        """
        {"background": {"background-color": "#101418"}, "earth": {"fill-color": "#202020"}, "water": {"fill-color": "#1A3A5A"},
         "_softHalo": "#000000", "_waterEdge": "#3366AA", "_buildingEdge": "#AAAAAA",
         "_hillshade": {"exaggeration": 0.3, "shadow": "#000000", "highlight": "#444444"},
         "_veil": {"night": ["#000000", 0.5], "red": ["#200000", 0.6]}}
        """
    private val maps =
        listOf(
            StyleMap("/d/a.pmtiles", relief = "/d/a.relief.pmtiles"),
            StyleMap("/d/b.pmtiles", southWest = LatLon(49.5, 6.0), northEast = LatLon(49.7, 6.2), minZoom = 3),
        )

    private fun style(theme: MapTheme) =
        Json.parseToJsonElement(MapStyle.compose(template, null, maps, null, true, true, theme, night)).jsonObject

    private fun layers(theme: MapTheme) = style(theme).getValue("layers").jsonArray.map { it.jsonObject }

    @Test
    fun iP2_twoMapsStackedTheUpperOneOverItsGround() {
        assertEquals(
            listOf(
                "background",
                "region-earth",
                "relief-hillshade",
                "region-water",
                "region2-cover",
                "region2-earth",
                "region2-water",
            ),
            layers(MapTheme.DAY).map { it.getValue("id").jsonPrimitive.content },
        )
        val sources = style(MapTheme.DAY).getValue("sources").jsonObject
        assertEquals(
            "pmtiles://file:///d/b.pmtiles",
            sources
                .getValue("region2")
                .jsonObject
                .getValue("url")
                .jsonPrimitive.content,
        )
        assertEquals(
            "pmtiles://file:///d/a.relief.pmtiles",
            sources
                .getValue("relief")
                .jsonObject
                .getValue("url")
                .jsonPrimitive.content,
        )
        val cover = layers(MapTheme.DAY).first { it.getValue("id").jsonPrimitive.content == "region2-cover" }
        assertEquals("3", cover.getValue("minzoom").jsonPrimitive.content)
        assertEquals("#FBFAF6", (cover.getValue("paint") as JsonObject).getValue("fill-color").jsonPrimitive.content)
    }

    @Test
    fun iP2_nightAndRedNightColours() {
        fun colour(
            theme: MapTheme,
            id: String,
            key: String,
        ) = layers(theme)
            .first {
                it.getValue("id").jsonPrimitive.content == id
            }.getValue("paint")
            .jsonObject
            .getValue(key)
            .jsonPrimitive.content
        assertEquals("#F0EEE6", colour(MapTheme.DAY, "region-earth", "fill-color"))
        assertEquals("#202020", colour(MapTheme.NIGHT, "region-earth", "fill-color"))
        // The ground under the upper map follows the theme.
        assertEquals("#101418", colour(MapTheme.NIGHT, "region2-cover", "fill-color"))
        for (id in listOf("background", "region-earth", "region-water", "region2-cover")) {
            val red = colour(MapTheme.RED_NIGHT, id, if (id == "background") "background-color" else "fill-color")
            assertTrue(red.length == 7 && red.endsWith("0000"), "$id $red")
        }
        assertEquals(MapNight.red("#202020"), colour(MapTheme.RED_NIGHT, "region-earth", "fill-color"))
        assertEquals("#D8D8D8", MapNight.overlay("#FFFFFF", MapTheme.NIGHT))
    }
}
