package ostie.app

import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import ostie.core.Fields
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.MapObject
import ostie.core.PointRings
import ostie.core.PointSymbols
import ostie.core.app.colourHex
import ostie.core.design.MapColours
import ostie.core.grid.LatLon
import ostie.core.grid.RangeRings
import ostie.core.grid.UtmProjection
import ostie.core.map.MapNight

// What OSTIE draws on top of the map: each thing is a source named `id` and a layer `id-layer`.

/** Lines as MapLibre wants them. */
fun lineFeatures(lines: List<List<LatLon>>): FeatureCollection =
    FeatureCollection.fromFeatures(
        lines.map { line ->
            Feature.fromGeometry(LineString.fromLngLats(line.map { Point.fromLngLat(it.lon, it.lat) }))
        },
    )

/** One place, or nothing while `at` is `null`. */
fun dotFeature(at: LatLon?): FeatureCollection =
    FeatureCollection.fromFeatures(
        listOfNotNull(at?.let { Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)) }),
    )

/** A set of lines of one colour: the tracks, the measure. */
fun Style.addLine(
    id: String,
    color: String,
    width: Float,
    lines: FeatureCollection = lineFeatures(emptyList()),
) {
    addSource(GeoJsonSource(id, lines))
    addLayer(
        LineLayer("$id-layer", id).withProperties(
            PropertyFactory.lineColor(ink(color)),
            PropertyFactory.lineWidth(width),
        ),
    )
}

/** A round mark: my position, the navigation target. Hidden while `at` is `null`. */
fun Style.addDot(
    id: String,
    color: String,
    at: LatLon?,
) {
    addSource(GeoJsonSource(id, dotFeature(at)))
    addLayer(
        CircleLayer("$id-layer", id).withProperties(
            PropertyFactory.circleRadius(MapColours.DOT_RADIUS),
            PropertyFactory.circleColor(ink(color)),
            PropertyFactory.circleStrokeWidth(MapColours.DOT_RING),
            PropertyFactory.circleStrokeColor(ink(MapColours.WHITE)),
        ),
    )
}

private const val ICON = "icon"

/** A colour drawn on the map, in the colours of the theme (D-77): the veil of old is gone, the map has night colours. */
private fun ink(hex: String) = MapNight.overlay(hex, Look.theme.map)

/** The user's points, each drawn with its symbol (F-03). `density` is the screen's, for sharp images. */
fun Style.addPoints(
    id: String,
    points: List<MapObject>,
    density: Float,
) {
    for (symbol in PointSymbols.all) addImage(symbol.id, SymbolIcons.bitmap(symbol.id, null, density))
    addSource(GeoJsonSource(id, pointFeatures(points, density)))
    addLayer(
        SymbolLayer("$id-layer", id).withProperties(
            PropertyFactory.iconImage(Expression.get(ICON)),
            // Points are the user's own marks: never hidden to make room for another.
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ),
    )
}

/** The points with the name of their image; the image of a custom symbol is drawn when first met. */
fun Style.pointFeatures(
    points: List<MapObject>,
    density: Float,
): FeatureCollection =
    FeatureCollection.fromFeatures(
        points.mapNotNull { o ->
            val lat = o.lat ?: return@mapNotNull null
            val lon = o.lon ?: return@mapNotNull null
            val glyph = o.fields[Fields.GLYPH]
            val icon = PointSymbols.imageName(o.fields[Fields.SYMBOL], glyph)
            if (getImage(icon) == null) addImage(icon, SymbolIcons.bitmap(PointSymbols.CUSTOM, glyph, density))
            Feature.fromGeometry(Point.fromLngLat(lon, lat)).also { it.addStringProperty(ICON, icon) }
        },
    )

private const val COLOUR = "colour"
private const val HALO = "halo"
private const val RING_LABEL = "label"

/** The rings kept on the points (F3, D-91 point 6): each circle, and its distance at its top. */
fun ringFeatures(points: List<MapObject>): FeatureCollection =
    FeatureCollection.fromFeatures(
        points.flatMap { o ->
            val lat = o.lat ?: return@flatMap emptyList()
            val lon = o.lon ?: return@flatMap emptyList()
            val centre = runCatching { LatLon(lat, lon) }.getOrNull() ?: return@flatMap emptyList()
            PointRings.read(o.fields[Fields.RINGS]).flatMap { r ->
                val top = UtmProjection.destination(centre, 0.0, r.toDouble())
                listOf(
                    Feature.fromGeometry(
                        LineString.fromLngLats(
                            RangeRings.ring(centre, r.toDouble()).map { Point.fromLngLat(it.lon, it.lat) },
                        ),
                    ),
                    Feature.fromGeometry(Point.fromLngLat(top.lon, top.lat)).apply {
                        addStringProperty(RING_LABEL, PointRings.text(listOf(r)))
                    },
                )
            }
        },
    )

/** Under the points: a white casing, the dashed ring, its distance with a white halo; through `MapNight.overlay`. */
fun Style.addPointRings(
    id: String,
    rings: FeatureCollection,
) {
    addSource(GeoJsonSource(id, rings))
    val line = Expression.eq(Expression.geometryType(), Expression.literal("LineString"))
    addLayer(
        LineLayer("$id-casing", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.WHITE)),
                PropertyFactory.lineWidth(MapColours.POINT_RING_CASING),
            ).withFilter(line),
    )
    addLayer(
        LineLayer("$id-layer", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.POINT_RING)),
                PropertyFactory.lineWidth(MapColours.POINT_RING_WIDTH),
                PropertyFactory.lineDasharray(arrayOf(MapColours.POINT_RING_DASH, MapColours.POINT_RING_GAP)),
            ).withFilter(line),
    )
    addLayer(
        SymbolLayer("$id-labels", id)
            .withProperties(
                PropertyFactory.textField(Expression.get(RING_LABEL)),
                // The only fonts shipped with the app.
                PropertyFactory.textFont(arrayOf("NotoSans-Regular")),
                PropertyFactory.textSize(MapColours.POINT_RING_TEXT_SIZE),
                PropertyFactory.textColor(ink(MapColours.POINT_RING)),
                PropertyFactory.textHaloColor(ink(MapColours.WHITE)),
                PropertyFactory.textHaloWidth(MapColours.GRID_NUMBER_HALO),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_BOTTOM),
                PropertyFactory.textAllowOverlap(true),
            ).withFilter(Expression.eq(Expression.geometryType(), Expression.literal("Point"))),
    )
}

private fun shapeFeature(
    points: List<LatLon>,
    area: Boolean,
    colour: String,
): Feature? {
    val lngLats = points.map { Point.fromLngLat(it.lon, it.lat) }
    val geometry =
        when {
            area && points.size >= 3 -> Polygon.fromLngLats(listOf(lngLats + lngLats.first()))
            points.size >= 2 -> LineString.fromLngLats(lngLats)
            else -> return null
        }
    return Feature.fromGeometry(geometry).apply {
        addStringProperty(COLOUR, ink(colourHex(colour)))
        // A pale edge under a dark line, a dark one under a pale line: readable over the map and over a photo.
        addStringProperty(
            HALO,
            ink(if (colour in MapColours.WHITE_CASING) MapColours.WHITE else MapColours.BLACK),
        )
    }
}

/** The lines and areas drawn by hand (F-20). */
fun shapeFeatures(shapes: List<MapObject>): FeatureCollection =
    FeatureCollection.fromFeatures(
        shapes.mapNotNull {
            shapeFeature(LinePath.decode(it.fields), it.kind == Kinds.AREA, it.colour)
        },
    )

/** The shape being drawn, with a dot on each of its points so that the first one shows too. */
fun draftFeatures(d: Drawing?): FeatureCollection {
    if (d == null) return FeatureCollection.fromFeatures(emptyList())
    val dots =
        d.points.map { p ->
            Feature.fromGeometry(Point.fromLngLat(p.lon, p.lat)).apply {
                addStringProperty(COLOUR, ink(colourHex(d.colour)))
                addStringProperty(HALO, ink(MapColours.WHITE))
            }
        }
    return FeatureCollection.fromFeatures(listOfNotNull(shapeFeature(d.points, d.area, d.colour)) + dots)
}

/** A see-through fill for the areas, then a halo and the line itself, then the dots of a drawing. */
fun Style.addShapes(
    id: String,
    shapes: FeatureCollection,
) {
    addSource(GeoJsonSource(id, shapes))
    val polygon = Expression.eq(Expression.geometryType(), Expression.literal("Polygon"))
    addLayer(
        FillLayer("$id-fill", id)
            .withProperties(
                PropertyFactory.fillColor(Expression.get(COLOUR)),
                PropertyFactory.fillOpacity(MapColours.AREA_FILL),
            ).withFilter(polygon),
    )
    addLayer(
        LineLayer("$id-halo", id).withProperties(
            PropertyFactory.lineColor(Expression.get(HALO)),
            PropertyFactory.lineWidth(MapColours.CASING_WIDTH),
            PropertyFactory.lineOpacity(MapColours.CASING_OPACITY),
        ),
    )
    addLayer(
        LineLayer("$id-layer", id).withProperties(
            PropertyFactory.lineColor(Expression.get(COLOUR)),
            PropertyFactory.lineWidth(MapColours.SHAPE_WIDTH),
        ),
    )
    addLayer(
        CircleLayer("$id-dots", id)
            .withProperties(
                PropertyFactory.circleRadius(MapColours.DRAFT_DOT_RADIUS),
                PropertyFactory.circleColor(Expression.get(COLOUR)),
                PropertyFactory.circleStrokeWidth(MapColours.DOT_RING),
                PropertyFactory.circleStrokeColor(Expression.get(HALO)),
            ).withFilter(Expression.eq(Expression.geometryType(), Expression.literal("Point"))),
    )
}
