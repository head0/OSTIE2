package ostie.core.map

import org.json.JSONObject
import ostie.core.grid.LatLon
import ostie.core.map.legacy.LegacyMapStyle
import ostie.core.map.legacy.LegacyStyleMap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Block iP2: the style the core builds is the one the Android app built before (a frozen copy of its code in
 * `legacy/`), on the app's real style files, for every theme and for every kind of map stack the app draws.
 */
class MapStyleSameAsAndroidTest {
    private val assets = File("../app/src/main/assets/map")
    private val template = File(assets, "style.json").readText()
    private val contoursLayers = File(assets, "contours-layers.json").readText()
    private val night = File(assets, "night.json").readText()

    /** One map of a stack, given once and built for both codes. */
    private class Map(
        val file: String,
        val vector: Boolean = true,
        val relief: String? = null,
        val contours: String? = null,
        val southWest: LatLon? = null,
        val northEast: LatLon? = null,
        val minZoom: Int = 0,
        val look: MapLook = MapLook(),
    ) {
        val old get() =
            LegacyStyleMap(
                File(file),
                vector,
                relief?.let(::File),
                contours?.let(::File),
                southWest,
                northEast,
                minZoom,
                look,
            )
        val new get() = StyleMap(file, vector, relief, contours, southWest, northEast, minZoom, look)
    }

    private val lower = Map("/m/a.pmtiles", relief = "/m/a.relief.pmtiles", contours = "/m/a.contours.pmtiles")
    private val upper =
        Map(
            "/m/b.pmtiles",
            contours = "/m/b.contours.pmtiles",
            southWest = LatLon(49.0, 5.5),
            northEast = LatLon(50.0, 6.5),
            minZoom = 4,
        )
    private val photo =
        Map("/m/p.pmtiles", vector = false, southWest = LatLon(49.5, 6.0), northEast = LatLon(49.7, 6.2), minZoom = 12)
    private val stacks =
        listOf(
            emptyList(),
            listOf(lower),
            listOf(lower, upper),
            listOf(
                upper,
                lower,
                Map(
                    "/m/c.pmtiles",
                    relief = "/m/c.relief.pmtiles",
                    southWest = LatLon(-1.0, -1.0),
                    northEast = LatLon(1.0, 1.0),
                ),
            ),
            listOf(lower, photo),
            listOf(photo, lower),
            listOf(Map("/m/p.pmtiles", vector = false), lower),
            listOf(
                lower,
                Map(
                    photo.file,
                    vector = false,
                    southWest = photo.southWest,
                    northEast = photo.northEast,
                    look = MapLook(opacity = 0.6),
                ),
            ),
            listOf(
                photo,
                Map(lower.file, relief = lower.relief, contours = lower.contours, look = MapLook(linesOnly = true)),
            ),
        )

    @Test
    fun iP2_theCoreBuildsTheStyleTheAndroidAppBuilt() {
        var compared = 0
        for (theme in MapTheme.entries) {
            for (world in listOf(null, "/m/world.pmtiles")) {
                for (stack in stacks) {
                    for ((relief, contours) in listOf(true to true, false to true, true to false)) {
                        for (nightTable in listOf(night, null)) {
                            val old =
                                LegacyMapStyle.compose(
                                    template,
                                    world?.let(::File),
                                    stack.map { it.old },
                                    contoursLayers,
                                    relief,
                                    contours,
                                    theme,
                                    nightTable,
                                )
                            val new =
                                MapStyle.compose(
                                    template,
                                    world,
                                    stack.map { it.new },
                                    contoursLayers,
                                    relief,
                                    contours,
                                    theme,
                                    nightTable,
                                )
                            // D-104 changed one thing on purpose: lines only draws the buildings as their outline.
                            val linesOnly = stack.any { it.look.linesOnly }
                            assertTrue(
                                withoutBuildings(
                                    JSONObject(old),
                                    linesOnly,
                                ).similar(withoutBuildings(JSONObject(new), linesOnly)),
                                "$theme $world ${stack.map { it.file }} $relief $contours",
                            )
                            compared++
                        }
                    }
                }
            }
        }
        // Three themes, two worlds, nine stacks, three relief/contours choices, with and without the night table.
        assertTrue(compared == 3 * 2 * 9 * 3 * 2)
    }

    private fun withoutBuildings(
        style: JSONObject,
        linesOnly: Boolean,
    ): JSONObject {
        if (!linesOnly) return style
        val layers = style.getJSONArray("layers")
        for (i in layers.length() - 1 downTo 0) {
            if (layers.getJSONObject(i).getString("id").let {
                    it.endsWith("-buildings") ||
                        it.endsWith("-buildings-halo")
                }
            ) {
                layers.remove(i)
            }
        }
        return style
    }

    @Test
    fun iP2_withoutContoursLayersToo() {
        val old = LegacyMapStyle.compose(template, null, listOf(lower.old), null, theme = MapTheme.NIGHT, night = night)
        val new = MapStyle.compose(template, null, listOf(lower.new), null, theme = MapTheme.NIGHT, night = night)
        assertTrue(JSONObject(old).similar(JSONObject(new)))
    }

    @Test
    fun iP2_overlayColoursAreTheSame() {
        for (theme in MapTheme.entries) {
            for (hex in listOf("#1E6FD9", "#FFFFFF", "#000000", "#C2006B", "#F5A623", "#A3154F", "red", "#FFF")) {
                assertTrue(
                    ostie.core.map.legacy.LegacyMapNight
                        .overlay(hex, theme) == MapNight.overlay(hex, theme),
                    "$theme $hex",
                )
            }
        }
    }
}
