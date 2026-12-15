package ostie.core.map

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ostie.core.grid.LatLon
import kotlin.math.pow

/**
 * One installed map as the style draws it (D-53): `file`, `relief` and `contours` are absolute paths. The
 * rectangle and `minZoom` come from the map's header ([MapFile.info]).
 */
class StyleMap(
    val file: String,
    val vector: Boolean = true,
    val relief: String? = null,
    val contours: String? = null,
    val southWest: LatLon? = null,
    val northEast: LatLon? = null,
    val minZoom: Int = 0,
    /** How it is drawn over the map below (D-55): the see-through of an image map, lines only for a drawn one. */
    val look: MapLook = MapLook(),
)

/**
 * Builds the map style from the template (`app/src/main/assets/map/style.json`), for both apps.
 *
 * The template describes one map source, `base`. Each map on the phone gets its own copy of
 * those layers: the world map first, then the installed maps from the lowest to the upper one (D-23,
 * D-53). The first installed map hides the coarse world wherever it has data, as its earth layer is
 * opaque. Every map above it first gets a rectangle of the ground colour over its whole area, so
 * that nothing of the maps below shows through it, empty corners included. The relief file of a
 * map, when there is one, shades the ground under the water, the roads and the names (D-19); its
 * contours go with it (D-31).
 *
 * D-55: an image map can be see-through (`look.opacity`), and then has no ground rectangle under
 * it; a drawn map can be lines only (`look.linesOnly`): no ground colours, no hillshade and no
 * rectangle, so the map below shows through between its lines.
 *
 * D-104: a drawn map can be see-through as well (`look.opacity`), each of its layers on its own; lines only then
 * draws the buildings as their outline.
 */
object MapStyle {
    fun compose(
        template: String,
        world: String?,
        maps: List<StyleMap>,
        contoursLayers: String? = null,
        /** The Map panel's *Relief* and *Contour lines* (block I3). */
        relief: Boolean = true,
        contours: Boolean = true,
        /** D-77: the night colours (`assets/map/night.json`) put over the day ones for the night themes. */
        theme: MapTheme = MapTheme.DAY,
        night: String? = null,
    ): String {
        val style = Json.parseToJsonElement(template).jsonObject
        val table = if (theme == MapTheme.DAY || night == null) null else Json.parseToJsonElement(night).jsonObject
        var templateLayers = style.getValue("layers").jsonArray
        var contourLines =
            contoursLayers?.let {
                Json
                    .parseToJsonElement(it)
                    .jsonObject
                    .getValue("layers")
                    .jsonArray
            }
        if (table != null) {
            templateLayers = MapNight.apply(templateLayers, table, theme)
            contourLines = contourLines?.let { MapNight.apply(it, table, theme) }
        }
        val ink =
            Ink(
                halo = MapNight.colour(table, "_softHalo", "#FFFFFF", theme),
                edge = MapNight.colour(table, "_waterEdge", WATER_EDGE, theme),
                building = MapNight.colour(table, "_buildingEdge", BUILDING_EDGE, theme),
            )
        val templateSource =
            style
                .getValue("sources")
                .jsonObject
                .getValue("base")
                .jsonObject

        val sources = LinkedHashMap<String, JsonElement>()
        val layers = mutableListOf<JsonElement>()
        var ground = "#FBFAF6"
        // Layers without a source (the background) are drawn once, below everything.
        for (layer in templateLayers.map { it.jsonObject }) {
            if ("source" in layer) continue
            layers += layer
            val colour = (layer["paint"] as? JsonObject)?.get("background-color")
            colour?.let { if (it is JsonPrimitive) it.content else it.toString() }?.takeIf { it.isNotEmpty() }?.let {
                ground =
                    it
            }
        }

        fun addLayers(
            name: String,
            file: String,
            linesOnly: Boolean = false,
            opacity: Double = 1.0,
            before: (JsonObject) -> Unit = {},
        ) {
            sources[name] = JsonObject(templateSource + ("url" to JsonPrimitive(url(file))))
            for (layer in templateLayers.map { it.jsonObject }) {
                if ("source" !in layer) continue
                before(layer)
                val id = layer.getValue("id").jsonPrimitive.content
                if (linesOnly && id in GROUND_LAYERS) continue
                var copy = layer + ("id" to JsonPrimitive("$name-$id")) + ("source" to JsonPrimitive(name))
                // A lake keeps its edge, as a line, when its colour is gone.
                if (linesOnly && id == WATER_AREA) {
                    copy = copy + ("type" to JsonPrimitive("line")) +
                        ("paint" to obj("line-color" to ink.edge, "line-width" to 1.2))
                }
                if (linesOnly && id == PATHS_HALO) copy = copy + ("paint" to softHalo(ink))
                // D-104: *Map lines* draws the buildings as their outline, on a pale edge so that it reads over a photo.
                if (linesOnly && id == BUILDINGS) {
                    val line = copy + ("type" to JsonPrimitive("line"))
                    layers +=
                        seen(
                            JsonObject(line + ("id" to JsonPrimitive("$name-$id-halo")) + ("paint" to softHalo(ink))),
                            opacity,
                        )
                    copy = line + ("paint" to obj("line-color" to ink.building, "line-width" to 1.3))
                }
                layers += seen(JsonObject(copy), opacity)
            }
        }

        world?.let { addLayers("world", it) }
        for ((index, map) in maps.withIndex()) {
            // The first map keeps the names of the single-map style; the others get a number.
            val suffix = if (index == 0) "" else "${index + 1}"
            val name = "region$suffix"
            val sw = map.southWest
            val ne = map.northEast
            val seeThrough = !map.vector && map.look.opacity < 1.0
            val linesOnly = map.vector && map.look.linesOnly
            // D-104: a drawn map can be see-through too; then, as lines only, nothing hides the maps below it.
            val drawnOpacity = if (map.vector) map.look.opacity else 1.0
            if (index > 0 && sw != null && ne != null && !seeThrough && !linesOnly && drawnOpacity >= 1.0) {
                sources["$name-area"] = cover(sw, ne)
                layers +=
                    obj(
                        "id" to "$name-cover",
                        "type" to "fill",
                        "source" to "$name-area",
                        "minzoom" to map.minZoom,
                        "paint" to obj("fill-color" to ground, "fill-antialias" to false),
                    )
            }
            // A map made of images (an area cut out of a source, F-25) is drawn as it is: one layer.
            if (!map.vector) {
                sources[name] = obj("type" to "raster", "url" to url(map.file), "tileSize" to 256)
                var images: Map<String, JsonElement> = obj("id" to "$name-images", "type" to "raster", "source" to name)
                if (seeThrough) images = images + ("paint" to obj("raster-opacity" to map.look.opacity))
                layers += JsonObject(images)
                // A photo cannot be recoloured: it keeps a veil, under the lines of the maps above it (D-77).
                if (table != null) {
                    val (colour, opacity) = MapNight.veil(table, theme)
                    // The photo's tiles reach past its rectangle by up to one tile of its first zoom.
                    val pad = 360.0 / 2.0.pow(map.minZoom)
                    sources["$name-veil-area"] =
                        if (sw == null || ne == null) {
                            cover(LatLon(-85.0, -180.0), LatLon(85.0, 180.0))
                        } else {
                            cover(
                                LatLon((sw.lat - pad).coerceAtLeast(-85.0), (sw.lon - pad).coerceAtLeast(-180.0)),
                                LatLon((ne.lat + pad).coerceAtMost(85.0), (ne.lon + pad).coerceAtMost(180.0)),
                            )
                        }
                    layers +=
                        obj(
                            "id" to "$name-veil",
                            "type" to "fill",
                            "source" to "$name-veil-area",
                            "paint" to obj("fill-color" to colour, "fill-opacity" to opacity),
                        )
                }
                continue
            }
            addLayers(name, map.file, linesOnly, drawnOpacity) { layer ->
                if (layer.getValue("id").jsonPrimitive.content != SHADE_BELOW) return@addLayers
                // A photo has its own shadows: lines only drops the hillshade too.
                if (relief && map.relief != null && !linesOnly) {
                    sources["relief$suffix"] =
                        obj(
                            "type" to "raster-dem",
                            "url" to url(map.relief),
                            "encoding" to "terrarium",
                            "tileSize" to 256,
                            "attribution" to "Terrain Tiles: SRTM, EU-DEM",
                        )
                    val shade = table?.getValue("_hillshade")?.jsonObject
                    layers +=
                        seen(
                            obj(
                                "id" to "relief-hillshade$suffix",
                                "type" to "hillshade",
                                "source" to "relief$suffix",
                                "paint" to
                                    obj(
                                        "hillshade-exaggeration" to
                                            (shade?.getValue("exaggeration")?.jsonPrimitive?.double ?: 0.75),
                                        "hillshade-shadow-color" to MapNight.colour(shade, "shadow", "#473B24", theme),
                                        "hillshade-highlight-color" to
                                            MapNight.colour(
                                                shade,
                                                "highlight",
                                                "#FFFFFF",
                                                theme,
                                            ),
                                    ),
                            ),
                            drawnOpacity,
                        )
                }
                if (contours && map.contours != null && contourLines != null) {
                    sources["contours$suffix"] = obj("type" to "vector", "url" to url(map.contours))
                    for (line in contourLines.map { it.jsonObject }) {
                        val id = line.getValue("id").jsonPrimitive.content
                        if (linesOnly && line.getValue("type").jsonPrimitive.content == "line") {
                            // A pale line under a contour, so that it reads over a dark forest as well as over bare ground (D-55).
                            layers +=
                                seen(
                                    JsonObject(
                                        line + ("id" to JsonPrimitive("$id-halo$suffix")) +
                                            ("source" to JsonPrimitive("contours$suffix")) + ("paint" to softHalo(ink)),
                                    ),
                                    drawnOpacity,
                                )
                        }
                        layers +=
                            seen(
                                JsonObject(
                                    line + ("id" to JsonPrimitive(id + suffix)) +
                                        ("source" to JsonPrimitive("contours$suffix")),
                                ),
                                drawnOpacity,
                            )
                    }
                }
            }
        }
        return JsonObject(style + ("sources" to JsonObject(sources)) + ("layers" to JsonArray(layers))).toString()
    }

    private fun url(path: String) = "pmtiles://file://$path"

    /**
     * A layer of a drawn map seen at [opacity] (D-104): every opacity of its paint multiplied. Each layer is made
     * see-through on its own, so where two layers of the same map overlap (a road over a field) both show.
     */
    private fun seen(
        layer: JsonObject,
        opacity: Double,
    ): JsonObject {
        if (opacity >= 1.0) return layer
        val keys =
            when (layer["type"]?.jsonPrimitive?.content) {
                "fill" -> listOf("fill-opacity")
                "line" -> listOf("line-opacity")
                "symbol" -> listOf("text-opacity", "icon-opacity")
                "raster" -> listOf("raster-opacity")
                "hillshade" -> listOf("hillshade-exaggeration")
                else -> return layer
            }
        val paint = (layer["paint"] as? JsonObject) ?: JsonObject(emptyMap())
        val default = if (layer["type"]?.jsonPrimitive?.content == "hillshade") 0.5 else 1.0
        return JsonObject(
            layer +
                (
                    "paint" to
                        JsonObject(paint + keys.associateWith { times(paint[it] ?: JsonPrimitive(default), opacity) })
                ),
        )
    }

    /** A paint value times [k]: a number, the outputs of a zoom curve (which must stay outermost), or an expression. */
    private fun times(
        value: JsonElement,
        k: Double,
    ): JsonElement {
        if (value is JsonPrimitive) return JsonPrimitive(value.double * k)
        val a = value.jsonArray
        val op = (a.getOrNull(0) as? JsonPrimitive)?.content
        val zoom = { i: Int -> a.getOrNull(i)?.toString() == "[\"zoom\"]" }
        return when {
            // ["interpolate", how, ["zoom"], z1, v1, z2, v2…]: the values are at 4, 6, 8…
            op == "interpolate" && zoom(2) ->
                JsonArray(
                    a.mapIndexed { i, e ->
                        if (i >= 4 &&
                            i % 2 == 0
                        ) {
                            times(e, k)
                        } else {
                            e
                        }
                    },
                )
            // ["step", ["zoom"], v0, z1, v1…]: the values are at 2, 4, 6…
            op == "step" && zoom(1) -> JsonArray(a.mapIndexed { i, e -> if (i >= 2 && i % 2 == 0) times(e, k) else e })
            else -> JsonArray(listOf(JsonPrimitive("*"), value, JsonPrimitive(k)))
        }
    }

    /** The pale edge under a line in lines only: thin, faint and blurred, so a photo still shows around it (D-62). */
    private fun softHalo(ink: Ink) =
        obj(
            "line-color" to ink.halo,
            "line-opacity" to 0.4,
            "line-blur" to 1,
            "line-width" to Json.parseToJsonElement("[\"interpolate\",[\"linear\"],[\"zoom\"],10,1.4,13,2,16,3]"),
        )

    private fun cover(
        sw: LatLon,
        ne: LatLon,
    ): JsonObject {
        fun point(
            lon: Double,
            lat: Double,
        ) = JsonArray(listOf(JsonPrimitive(lon), JsonPrimitive(lat)))
        val ring =
            JsonArray(
                listOf(
                    point(sw.lon, sw.lat),
                    point(ne.lon, sw.lat),
                    point(ne.lon, ne.lat),
                    point(sw.lon, ne.lat),
                    point(sw.lon, sw.lat),
                ),
            )
        val polygon = obj("type" to "Polygon", "coordinates" to JsonArray(listOf(ring)))
        return obj(
            "type" to "geojson",
            "data" to obj("type" to "Feature", "properties" to obj(), "geometry" to polygon),
        )
    }

    /** A JSON object from Kotlin values: strings, numbers, booleans or JSON already built. */
    private fun obj(vararg entries: Pair<String, Any>): JsonObject =
        JsonObject(
            entries.associate { (key, value) ->
                key to
                    when (value) {
                        is JsonElement -> value
                        is String -> JsonPrimitive(value)
                        is Number -> JsonPrimitive(value)
                        is Boolean -> JsonPrimitive(value)
                        else -> error("Not a JSON value: $value")
                    }
            },
        )

    // The template layer the hillshade and the contours go under: ground colours below it, water and all lines above.
    private const val SHADE_BELOW = "water"

    // What lines only drops (D-55): the ground colours. Water keeps its edge; buildings, roads, paths and names stay.
    private val GROUND_LAYERS = setOf("earth", "forest", "landuse")
    private const val WATER_AREA = "water"
    private const val PATHS_HALO = "paths-halo"
    private const val BUILDINGS = "buildings"
    private const val WATER_EDGE = "#2F7FBF"
    private const val BUILDING_EDGE = "#3A3A3A"

    /** The two colours of lines only that are not in a layer of the template: the pale edge under a line, a lake's edge. */
    private class Ink(
        val halo: String,
        val edge: String,
        val building: String,
    )
}
