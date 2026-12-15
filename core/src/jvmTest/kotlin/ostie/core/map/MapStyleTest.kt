package ostie.core.map

import org.json.JSONObject
import ostie.core.grid.LatLon
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MapStyleTest {
    private val template = File("../app/src/main/assets/map/style.json").readText()
    private val contoursLayers = File("../app/src/main/assets/map/contours-layers.json").readText()
    private val region = "/maps/region-1.pmtiles"

    private fun layerIds(style: String): List<String> {
        val layers = JSONObject(style).getJSONArray("layers")
        return (0 until layers.length()).map { layers.getJSONObject(it).getString("id") }
    }

    @Test
    fun D31_contoursGoAboveTheHillshadeAndUnderTheWater() {
        val style =
            MapStyle.compose(
                template,
                world = null,
                maps =
                    listOf(
                        StyleMap(
                            region,
                            relief = "/maps/region-1.relief",
                            contours = "/maps/region-1.contours",
                        ),
                    ),
                contoursLayers = contoursLayers,
            )
        val ids = layerIds(style)
        val water = ids.indexOf("region-water")
        assertEquals(
            listOf("relief-hillshade", "contours", "contours-index", "contours-labels", "region-water"),
            ids.subList(water - 4, water + 1),
        )
        val source = JSONObject(style).getJSONObject("sources").getJSONObject("contours")
        assertEquals("vector", source.getString("type"))
        assertEquals("pmtiles://file:///maps/region-1.contours", source.getString("url"))
    }

    @Test
    fun D31_contoursWithoutRelief() {
        val ids =
            layerIds(MapStyle.compose(template, null, listOf(StyleMap(region, contours = "/c")), contoursLayers))
        assertEquals("contours-labels", ids[ids.indexOf("region-water") - 1])
        assertFalse("relief-hillshade" in ids)
    }

    @Test
    fun D31_noContoursFileNoContours() {
        val style = MapStyle.compose(template, null, listOf(StyleMap(region, relief = "/r")), contoursLayers)
        assertFalse(layerIds(style).any { it.startsWith("contours") })
        assertFalse(JSONObject(style).getJSONObject("sources").has("contours"))
    }

    @Test
    fun I3_reliefAndContoursCanBeTurnedOffInTheMapPanel() {
        val both = StyleMap(region, relief = "/r", contours = "/c")
        val noRelief = layerIds(MapStyle.compose(template, null, listOf(both), contoursLayers, relief = false))
        assertFalse("relief-hillshade" in noRelief)
        assertTrue(noRelief.any { it.startsWith("contours") })
        val noContours = layerIds(MapStyle.compose(template, null, listOf(both), contoursLayers, contours = false))
        assertTrue("relief-hillshade" in noContours)
        assertFalse(noContours.any { it.startsWith("contours") })
    }

    private val lower =
        StyleMap("/maps/a.pmtiles", relief = "/maps/a.relief", contours = "/maps/a.contours")
    private val upper =
        StyleMap(
            "/maps/b.pmtiles",
            contours = "/maps/b.contours",
            southWest = LatLon(49.0, 5.5),
            northEast = LatLon(50.0, 6.5),
            minZoom = 4,
        )

    @Test
    fun D53_twoMaps_theUpperOnesGroundHidesTheLowerOneBetweenTheTwo() {
        val ids = layerIds(MapStyle.compose(template, "/world.pmtiles", listOf(lower, upper), contoursLayers))
        val firstOfUpper = ids.indexOf("region2-cover")
        // The lower map's layers (its last one is the place names), then the ground rectangle, then the upper map's.
        assertEquals("region-places-country", ids[firstOfUpper - 1])
        assertEquals("region2-earth", ids[firstOfUpper + 1])
        assertTrue(ids.indexOf("region-water") < firstOfUpper)
        assertTrue(ids.indexOf("region2-water") > firstOfUpper)
        // The world is under both, and the single background comes first.
        assertTrue(ids.indexOf("world-water") < ids.indexOf("region-earth"))
        assertEquals(1, ids.count { it == "background" })
    }

    @Test
    fun D53_theGroundRectangleIsTheMapsRectangleInTheStylesGroundColour() {
        val style = JSONObject(MapStyle.compose(template, null, listOf(lower, upper), contoursLayers))
        val ring =
            style
                .getJSONObject("sources")
                .getJSONObject("region2-area")
                .getJSONObject("data")
                .getJSONObject("geometry")
                .getJSONArray("coordinates")
                .getJSONArray(0)
        assertEquals("[5.5,49]", ring.getJSONArray(0).toString())
        assertEquals("[6.5,50]", ring.getJSONArray(2).toString())
        val layers = style.getJSONArray("layers")
        val cover = (0 until layers.length()).map(layers::getJSONObject).first { it.getString("id") == "region2-cover" }
        assertEquals("#FBFAF6", cover.getJSONObject("paint").getString("fill-color"))
        // Below its first zoom a map draws nothing, so it must not hide the world either.
        assertEquals(4, cover.getInt("minzoom"))
    }

    @Test
    fun D53_reliefAndContoursExistOnlyForAMapThatHasTheFile() {
        val style = JSONObject(MapStyle.compose(template, null, listOf(lower, upper), contoursLayers))
        val sources = style.getJSONObject("sources")
        assertTrue(sources.has("relief") && sources.has("contours") && sources.has("contours2"))
        assertFalse(sources.has("relief2"))
        val ids = layerIds(style.toString())
        assertTrue("relief-hillshade" in ids && "contours-index2" in ids)
        assertFalse("relief-hillshade2" in ids)
        assertEquals(
            "contours2",
            style.getJSONArray("layers").let { l ->
                (0 until l.length())
                    .map(
                        l::getJSONObject,
                    ).first { it.getString("id") == "contours-index2" }
                    .getString("source")
            },
        )
    }

    @Test
    fun D53_aSingleMapIsDrawnExactlyAsBefore() {
        val ids = layerIds(MapStyle.compose(template, "/w.pmtiles", listOf(StyleMap(region)), contoursLayers))
        assertFalse(ids.any { it.contains("cover") })
        assertTrue(ids.all { it == "background" || it.startsWith("world-") || it.startsWith("region-") })
    }

    @Test
    fun D53_aMapOfImagesAboveIsStillOneLayerAboveItsGround() {
        val images =
            StyleMap(
                "/maps/c.pmtiles",
                vector = false,
                southWest = LatLon(49.0, 5.5),
                northEast = LatLon(50.0, 6.5),
            )
        val ids = layerIds(MapStyle.compose(template, null, listOf(lower, images), contoursLayers))
        assertEquals(listOf("region2-cover", "region2-images"), ids.takeLast(2))
    }

    // --- D-55: an image map seen through, a drawn map as lines only ---

    private val corner = LatLon(49.0, 5.5) to LatLon(50.0, 6.5)

    private fun images(look: MapLook = MapLook()) =
        StyleMap(
            "/maps/c.pmtiles",
            vector = false,
            southWest = corner.first,
            northEast = corner.second,
            look = look,
        )

    private fun layers(style: String): Map<String, JSONObject> {
        val all = JSONObject(style).getJSONArray("layers")
        return (0 until all.length()).map(all::getJSONObject).associateBy { it.getString("id") }
    }

    @Test
    fun D55_aSeeThroughImageMapHasItsOpacityAndNoGroundRectangleUnderIt() {
        val style = MapStyle.compose(template, null, listOf(lower, images(MapLook(opacity = 0.6))), contoursLayers)
        val ids = layerIds(style)
        assertFalse("region2-cover" in ids)
        assertFalse(JSONObject(style).getJSONObject("sources").has("region2-area"))
        assertEquals(0.6, layers(style).getValue("region2-images").getJSONObject("paint").getDouble("raster-opacity"))
        assertEquals("region2-images", ids.last())
    }

    @Test
    fun D55_anOpaqueImageMapKeepsItsRectangleAndHasNoOpacityKey() {
        val style = MapStyle.compose(template, null, listOf(lower, images()), contoursLayers)
        assertEquals(listOf("region2-cover", "region2-images"), layerIds(style).takeLast(2))
        assertFalse(layers(style).getValue("region2-images").has("paint"))
    }

    private val reliefAndContours =
        StyleMap(
            "/maps/d.pmtiles",
            relief = "/maps/d.relief",
            contours = "/maps/d.contours",
            southWest = corner.first,
            northEast = corner.second,
            minZoom = 4,
            look = MapLook(linesOnly = true),
        )

    @Test
    fun D55_aDrawnMapAsLinesOnlyAboveAnImageMapHasNoGroundNoShadeAndNoRectangle() {
        val style = MapStyle.compose(template, null, listOf(images(), reliefAndContours), contoursLayers)
        val ids = layerIds(style)
        val sources = JSONObject(style).getJSONObject("sources")
        for (gone in listOf(
            "region2-cover",
            "region2-earth",
            "region2-forest",
            "region2-landuse",
            "relief-hillshade2",
        )) {
            assertFalse(gone in ids, gone)
        }
        assertFalse(sources.has("region2-area") || sources.has("relief2"))
        // The lines, the contours, the names and the buildings are there, above the photo.
        for (kept in listOf(
            "paths",
            "roads-minor",
            "buildings",
            "waterways",
            "water",
            "places-locality",
            "road-names",
        )) {
            assertTrue("region2-$kept" in ids, kept)
        }
        assertTrue("contours-index2" in ids && "contours-labels2" in ids)
        assertTrue(ids.indexOf("region2-paths") > ids.indexOf("region-images"))
        // A lake keeps its edge, as a line.
        assertEquals("line", layers(style).getValue("region2-water").getString("type"))
    }

    @Test
    fun D55_linesOnlyGivesTheContoursAPaleHaloSoTheyReadOverADarkForest() {
        val ids = layerIds(MapStyle.compose(template, null, listOf(images(), reliefAndContours), contoursLayers))
        assertTrue(ids.indexOf("contours-halo2") < ids.indexOf("contours2"))
        assertTrue(ids.indexOf("contours-index-halo2") < ids.indexOf("contours-index2"))
    }

    @Test
    fun D62_inLinesOnlyThePaleEdgeUnderContoursAndPathsIsThinFaintAndSoft() {
        val linesOnly = MapStyle.compose(template, null, listOf(images(), reliefAndContours), contoursLayers)
        for (id in listOf("contours-halo2", "contours-index-halo2", "region2-paths-halo")) {
            val paint = layers(linesOnly).getValue(id).getJSONObject("paint")
            assertTrue(paint.getDouble("line-opacity") <= 0.4, id)
            assertTrue(paint.getDouble("line-blur") >= 1, id)
            val width = paint.getJSONArray("line-width")
            assertTrue(width.getDouble(width.length() - 1) <= 3, id)
        }
        // A drawn map shown whole keeps its own edge under the paths.
        val whole = MapStyle.compose(template, null, listOf(lower, upper), contoursLayers)
        val pathsEdge = layers(whole).getValue("region2-paths-halo").getJSONObject("paint")
        assertEquals(0.75, pathsEdge.getJSONArray("line-opacity").getDouble(3))
    }

    @Test
    fun D104_aSeeThroughDrawnMapHasEveryLayerSeeThroughAndNoRectangle() {
        val style =
            layers(
                MapStyle.compose(
                    template,
                    null,
                    listOf(lower, upper.withLook(MapLook(opacity = 0.3))),
                    contoursLayers,
                ),
            )
        assertFalse("region2-cover" in style, "nothing hides the map below")
        val earth = style.getValue("region2-earth").getJSONObject("paint")
        assertEquals(0.3, earth.getDouble("fill-opacity"), 1e-9)
        assertEquals(
            0.3 * 0.55,
            style.getValue("region2-boundaries").getJSONObject("paint").getDouble("line-opacity"),
            1e-9,
        )
        assertEquals(
            0.3,
            style.getValue("region2-places-locality").getJSONObject("paint").getDouble("text-opacity"),
            1e-9,
        )
        assertEquals(0.3 * 0.8, style.getValue("contours2").getJSONObject("paint").getDouble("line-opacity"), 1e-9)
        // The map below is untouched.
        assertFalse(style.getValue("region-earth").getJSONObject("paint").has("fill-opacity"))
    }

    @Test
    fun D104_mapLinesKeepsTheTunnelsPalerAndDashedOnceEach() {
        val lines = StyleMap("/maps/d.pmtiles", look = MapLook(linesOnly = true))
        for (opacity in listOf(1.0, 0.5)) {
            val style = MapStyle.compose(template, null, listOf(images(), lines.looking(MapLook(opacity, true))))
            val ids = layerIds(style)
            for (road in listOf("roads-minor", "roads-yellow", "roads-orange", "highway-links", "highways")) {
                assertEquals(1, ids.count { it == "region2-$road-tunnel-casing" }, road)
                assertEquals(1, ids.count { it == "region2-$road-casing" }, road)
            }
            val paint = layers(style).getValue("region2-roads-minor").getJSONObject("paint")
            val tunnelCase = paint.getJSONArray("line-opacity")
            // At 50 % the paler tunnel rule stays inside, multiplied.
            val case = if (opacity < 1.0) tunnelCase.getJSONArray(1) else tunnelCase
            assertEquals("case", case.getString(0))
            assertTrue("is_tunnel" in case.toString())
            if (opacity < 1.0) assertEquals(0.5, tunnelCase.getDouble(2), 1e-9)
        }
    }

    @Test
    fun D104_mapLinesDrawsTheBuildingsAsTheirOutline() {
        val style = layers(MapStyle.compose(template, null, listOf(images(), reliefAndContours), contoursLayers))
        val buildings = style.getValue("region2-buildings")
        assertEquals("line", buildings.getString("type"))
        // On a pale edge, under it, so that it reads over a photo.
        val ids = layerIds(MapStyle.compose(template, null, listOf(images(), reliefAndContours), contoursLayers))
        assertEquals(ids.indexOf("region2-buildings") - 1, ids.indexOf("region2-buildings-halo"))
        assertTrue(buildings.getJSONObject("paint").has("line-color"))
        assertFalse(buildings.getJSONObject("paint").has("fill-color"))
    }

    @Test
    fun D55_anImageMapIgnoresLinesOnly() {
        val imageLines =
            MapStyle.compose(
                template,
                null,
                listOf(lower, images(MapLook(linesOnly = true))),
                contoursLayers,
            )
        assertEquals(MapStyle.compose(template, null, listOf(lower, images()), contoursLayers), imageLines)
    }

    private fun StyleMap.withLook(look: MapLook) =
        StyleMap(file, vector, relief, contours, southWest, northEast, minZoom, look)

    @Test
    fun D55_expertModeOffDrawsEveryMapAsBeforeWhateverIsSaved() {
        val savedDrawn = InstalledMap("b", "B", linesOnly = true)
        val savedImage = InstalledMap("c", "C", seeThrough = SeeThrough.THIRTY)

        fun styled(expert: Boolean) =
            MapStyle.compose(
                template,
                null,
                listOf(
                    images(savedImage.look(expert, vector = false, own = 50)),
                    upper.withLook(savedDrawn.look(expert, vector = true, own = 50)),
                ),
                contoursLayers,
            )
        assertEquals(MapStyle.compose(template, null, listOf(images(), upper), contoursLayers), styled(expert = false))
        assertTrue("region2-earth" !in layerIds(styled(expert = true)), "back when expert mode is on again")
    }

    @Test
    fun D55_withNothingSavedTheStyleIsTheOneOfBefore() {
        val fresh = InstalledMap("a", "A")

        fun styled(look: MapLook) =
            MapStyle.compose(template, "/w.pmtiles", listOf(lower, upper.withLook(look)), contoursLayers)
        assertEquals(styled(MapLook()), styled(fresh.look(expert = true, vector = true, own = 50)))
        // The ground rectangle, the hillshade of the lower map and the order are what C2a had.
        val ids = layerIds(styled(MapLook()))
        assertEquals("region2-earth", ids[ids.indexOf("region2-cover") + 1])
        assertTrue("relief-hillshade" in ids)
    }
}
