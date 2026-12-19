package ostie.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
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
import ostie.core.ItineraryKind
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.MapObject
import ostie.core.ObjectId
import ostie.core.PlacedMeasures
import ostie.core.PointRings
import ostie.core.PointSector
import ostie.core.PointSymbols
import ostie.core.Sector
import ostie.core.app.colourHex
import ostie.core.design.MapColours
import ostie.core.grid.LatLon
import ostie.core.grid.RangeRings
import ostie.core.grid.UtmProjection
import ostie.core.map.MapNight
import ostie.core.search.Search
import android.graphics.Color as AndroidColor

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

/** A set of lines of one colour, dashed when `dash` is given (on, off, in line widths): the frame of *Keep the map*. */
fun Style.addLine(
    id: String,
    color: String,
    width: Float,
    lines: FeatureCollection = lineFeatures(emptyList()),
    dash: Array<Float>? = null,
) {
    addSource(GeoJsonSource(id, lines))
    addLayer(
        LineLayer("$id-layer", id).withProperties(
            PropertyFactory.lineColor(ink(color)),
            PropertyFactory.lineWidth(width),
            *listOfNotNull(dash?.let(PropertyFactory::lineDasharray)).toTypedArray(),
        ),
    )
}

private const val SAVED = "saved"
private const val RING = "ring"
private const val HEADING = "heading"
private const val HEADING_IMAGE = "ostie-heading"

private fun lineFeature(
    line: List<LatLon>,
    flag: String,
    on: Boolean,
) = Feature.fromGeometry(LineString.fromLngLats(line.map { Point.fromLngLat(it.lon, it.lat) })).apply {
    addBooleanProperty(flag, on)
}

private fun flagged(flag: String) = Expression.eq(Expression.get(flag), Expression.literal(true))

private fun notFlagged(flag: String) = Expression.not(flagged(flag))

/** The saved tracks, dotted, and the one being recorded, solid (U4). */
fun trackFeatures(
    saved: List<List<LatLon>>,
    recording: List<LatLon>?,
): FeatureCollection =
    FeatureCollection.fromFeatures(
        saved.map { lineFeature(it, SAVED, true) } + listOfNotNull(recording?.let { lineFeature(it, SAVED, false) }),
    )

/** Tracks on a white casing (U4, as the mock-up). */
fun Style.addTracks(
    id: String,
    tracks: FeatureCollection,
) {
    addSource(GeoJsonSource(id, tracks))
    addLayer(
        LineLayer("$id-casing", id).withProperties(
            PropertyFactory.lineColor(ink(MapColours.WHITE)),
            PropertyFactory.lineWidth(MapColours.TRACK_CASING_WIDTH),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    addLayer(
        LineLayer("$id-layer", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.TRACK)),
                PropertyFactory.lineWidth(MapColours.TRACK_WIDTH),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ).withFilter(notFlagged(SAVED)),
    )
    addLayer(
        LineLayer("$id-saved", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.TRACK)),
                PropertyFactory.lineWidth(MapColours.TRACK_WIDTH),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineDasharray(arrayOf(MapColours.TRACK_DOT, MapColours.TRACK_DOT_GAP)),
            ).withFilter(flagged(SAVED)),
    )
}

/** The measure's line and its rings (U4). */
fun measureFeatures(
    line: List<LatLon>?,
    rings: List<List<LatLon>>,
): FeatureCollection =
    FeatureCollection.fromFeatures(
        rings.map { lineFeature(it, RING, true) } + listOfNotNull(line?.let { lineFeature(it, RING, false) }),
    )

/** The measure in black on a white casing; its rings dashed, on a casing too, without numbers (U4, as the mock-up). */
fun Style.addMeasure(id: String) {
    addSource(GeoJsonSource(id, measureFeatures(null, emptyList())))
    addLayer(
        LineLayer("$id-rings-casing", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.WHITE)),
                PropertyFactory.lineWidth(MapColours.MEASURE_RING_CASING),
            ).withFilter(flagged(RING)),
    )
    addLayer(
        LineLayer("$id-rings", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.MEASURE)),
                PropertyFactory.lineWidth(MapColours.MEASURE_RING_WIDTH),
                PropertyFactory.lineDasharray(arrayOf(MapColours.MEASURE_RING_DASH, MapColours.MEASURE_RING_GAP)),
            ).withFilter(flagged(RING)),
    )
    addLayer(
        LineLayer("$id-casing", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.WHITE)),
                PropertyFactory.lineWidth(MapColours.MEASURE_CASING_WIDTH),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            ).withFilter(notFlagged(RING)),
    )
    addLayer(
        LineLayer("$id-layer", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.MEASURE)),
                PropertyFactory.lineWidth(MapColours.MEASURE_WIDTH),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            ).withFilter(notFlagged(RING)),
    )
}

/** The target of *Go there*: a ring in the accent on a white casing (U4). Hidden while `at` is `null`. */
fun Style.addTarget(
    id: String,
    at: LatLon?,
) {
    addSource(GeoJsonSource(id, dotFeature(at)))
    for ((layer, colour, width) in listOf(
        Triple("$id-casing", MapColours.WHITE, MapColours.TARGET_CASING),
        Triple("$id-layer", MapColours.TARGET, MapColours.TARGET_RING),
    )) {
        addLayer(
            CircleLayer(layer, id).withProperties(
                PropertyFactory.circleRadius(MapColours.TARGET_RADIUS),
                PropertyFactory.circleOpacity(0f),
                PropertyFactory.circleStrokeWidth(width),
                PropertyFactory.circleStrokeColor(ink(colour)),
            ),
        )
    }
}

/** My position, with `heading` (degrees from true north) while the compass runs. */
fun meFeature(
    at: LatLon?,
    heading: Double?,
): FeatureCollection =
    FeatureCollection.fromFeatures(
        listOfNotNull(
            at?.let {
                Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)).apply {
                    heading?.let { h -> addNumberProperty(HEADING, h) }
                }
            },
        ),
    )

/**
 * My position (U4): a pale halo, the disc with its white ring, and the wedge where the phone points, turned with the
 * map. `density` is the screen's, for a sharp wedge.
 */
fun Style.addMe(
    id: String,
    density: Float,
) {
    addSource(GeoJsonSource(id, meFeature(null, null)))
    addImage(HEADING_IMAGE, headingWedge(MapNight.overlay(MapColours.POSITION, Look.theme.map), density))
    addLayer(
        SymbolLayer("$id-heading", id)
            .withProperties(
                PropertyFactory.iconImage(HEADING_IMAGE),
                PropertyFactory.iconRotate(Expression.get(HEADING)),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ).withFilter(Expression.has(HEADING)),
    )
    addLayer(
        CircleLayer("$id-halo", id).withProperties(
            PropertyFactory.circleRadius(MapColours.POSITION_HALO_RADIUS),
            PropertyFactory.circleColor(ink(MapColours.POSITION)),
            PropertyFactory.circleOpacity(MapColours.POSITION_HALO_OPACITY),
        ),
    )
    addLayer(
        CircleLayer("$id-layer", id).withProperties(
            PropertyFactory.circleRadius(MapColours.DOT_RADIUS),
            PropertyFactory.circleColor(ink(MapColours.POSITION)),
            PropertyFactory.circleStrokeWidth(MapColours.DOT_RING),
            PropertyFactory.circleStrokeColor(ink(MapColours.WHITE)),
        ),
    )
}

/** The wedge of my position, pointing up, its centre on my position's (the iPhone's `Me` draws the same). */
private fun headingWedge(
    colour: String,
    density: Float,
): Bitmap {
    val half = (MapColours.HEADING_TIP * density).toInt()
    val bitmap = Bitmap.createBitmap(2 * half, 2 * half, Bitmap.Config.ARGB_8888)
    val path =
        Path().apply {
            moveTo(half.toFloat(), 0f)
            lineTo(half + MapColours.HEADING_HALF_WIDTH * density, half - MapColours.HEADING_BASE * density)
            lineTo(half - MapColours.HEADING_HALF_WIDTH * density, half - MapColours.HEADING_BASE * density)
            close()
        }
    Canvas(bitmap).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor(colour) })
    return bitmap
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
private const val CHOSEN = "chosen"
private const val RING_LABEL = "label"
private const val SHAPE_NAME = "name"
private const val WAY = "way"
private const val FOLLOWED = "followed"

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

private const val PLACED_PART = "part"
private const val PLACED_LINE = "line"
private const val PLACED_RING = "ring"
private const val PLACED_DOT = "dot"
private const val PLACED_LABEL = "label"

/**
 * The measures placed on the map (F8): for each, its line from the start to the other end, a dot at the start, its
 * circles with their distance at the top, the length of the line at its middle. [objects] tell where a tied one starts.
 */
fun placedFeatures(
    measures: List<MapObject>,
    objects: Map<ObjectId, MapObject>,
): FeatureCollection =
    FeatureCollection.fromFeatures(
        measures.flatMap { o ->
            val from = PlacedMeasures.start(o, objects) ?: return@flatMap emptyList()
            val to = PlacedMeasures.end(o)

            fun part(
                geometry: org.maplibre.geojson.Geometry,
                part: String,
                label: String? = null,
            ) = Feature.fromGeometry(geometry).apply {
                addStringProperty(PLACED_PART, part)
                label?.let { addStringProperty(RING_LABEL, it) }
            }

            fun at(p: LatLon) = Point.fromLngLat(p.lon, p.lat)
            listOfNotNull(
                part(at(from), PLACED_DOT),
                to?.let { part(LineString.fromLngLats(listOf(at(from), at(it))), PLACED_LINE) },
                to?.let {
                    val middle = LatLon((from.lat + it.lat) / 2, (from.lon + it.lon) / 2)
                    part(at(middle), PLACED_LABEL, Search.distanceText(UtmProjection.distanceMeters(from, it)))
                },
            ) +
                PlacedMeasures.rings(o).flatMap { r ->
                    val top = UtmProjection.destination(from, 0.0, r.toDouble())
                    listOf(
                        part(
                            LineString.fromLngLats(RangeRings.ring(from, r.toDouble()).map(::at)),
                            PLACED_RING,
                        ),
                        part(at(top), PLACED_LABEL, PointRings.text(listOf(r))),
                    )
                }
        },
    )

private fun partIs(part: String) = Expression.eq(Expression.get(PLACED_PART), Expression.literal(part))

/** Under the points, over the lines and rings: teal on a white casing, see `MapColours.PLACED`; through `ink`. */
fun Style.addPlacedMeasures(
    id: String,
    features: FeatureCollection,
) {
    addSource(GeoJsonSource(id, features))
    addLayer(
        LineLayer("$id-rings-casing", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.WHITE)),
                PropertyFactory.lineWidth(MapColours.PLACED_RING_CASING),
            ).withFilter(partIs(PLACED_RING)),
    )
    addLayer(
        LineLayer("$id-rings", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.PLACED)),
                PropertyFactory.lineWidth(MapColours.PLACED_RING_WIDTH),
                PropertyFactory.lineDasharray(arrayOf(MapColours.PLACED_RING_DASH, MapColours.PLACED_RING_GAP)),
            ).withFilter(partIs(PLACED_RING)),
    )
    addLayer(
        LineLayer("$id-casing", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.WHITE)),
                PropertyFactory.lineWidth(MapColours.PLACED_CASING_WIDTH),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            ).withFilter(partIs(PLACED_LINE)),
    )
    addLayer(
        LineLayer("$id-layer", id)
            .withProperties(
                PropertyFactory.lineColor(ink(MapColours.PLACED)),
                PropertyFactory.lineWidth(MapColours.PLACED_WIDTH),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            ).withFilter(partIs(PLACED_LINE)),
    )
    addLayer(
        CircleLayer("$id-dot", id)
            .withProperties(
                PropertyFactory.circleRadius(MapColours.PLACED_DOT_RADIUS),
                PropertyFactory.circleColor(ink(MapColours.PLACED)),
                PropertyFactory.circleStrokeColor(ink(MapColours.WHITE)),
                PropertyFactory.circleStrokeWidth(MapColours.PLACED_DOT_RING),
            ).withFilter(partIs(PLACED_DOT)),
    )
    addLayer(
        SymbolLayer("$id-labels", id)
            .withProperties(
                PropertyFactory.textField(Expression.get(RING_LABEL)),
                PropertyFactory.textFont(arrayOf("NotoSans-Regular")),
                PropertyFactory.textSize(MapColours.POINT_RING_TEXT_SIZE),
                PropertyFactory.textColor(ink(MapColours.PLACED)),
                PropertyFactory.textHaloColor(ink(MapColours.WHITE)),
                PropertyFactory.textHaloWidth(MapColours.GRID_NUMBER_HALO),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_BOTTOM),
                PropertyFactory.textAllowOverlap(true),
            ).withFilter(partIs(PLACED_LABEL)),
    )
}

private fun shapeFeature(
    points: List<LatLon>,
    area: Boolean,
    colour: String,
    name: String? = null,
    way: ItineraryKind? = null,
    followed: Boolean = false,
): Feature? {
    val lngLats = points.map { Point.fromLngLat(it.lon, it.lat) }
    val geometry =
        when {
            area && points.size >= 3 -> Polygon.fromLngLats(listOf(lngLats + lngLats.first()))
            points.size >= 2 -> LineString.fromLngLats(lngLats)
            else -> return null
        }
    return Feature.fromGeometry(geometry).apply {
        if (area && name != null) addStringProperty(SHAPE_NAME, name)
        if (way != null && way != ItineraryKind.MAIN) addStringProperty(WAY, way.field)
        if (followed) addBooleanProperty(FOLLOWED, true)
        addStringProperty(COLOUR, ink(colourHex(colour)))
        // A pale edge under a dark line, a dark one under a pale line: readable over the map and over a photo.
        addStringProperty(
            HALO,
            ink(if (colour in MapColours.WHITE_CASING) MapColours.WHITE else MapColours.BLACK),
        )
    }
}

/** The lines and areas drawn by hand (F-20); a line that is an itinerary of a mission drawn after its kind ([ways]). */
fun shapeFeatures(
    shapes: List<MapObject>,
    ways: Map<ObjectId, ItineraryKind>,
    followed: ObjectId? = null,
): FeatureCollection =
    FeatureCollection.fromFeatures(
        shapes.mapNotNull {
            shapeFeature(
                LinePath.decode(it.fields),
                it.kind == Kinds.AREA,
                it.colour,
                it.fields[Fields.NAME],
                ways[it.id],
                it.id == followed,
            )
        },
    )

private fun draftDot(
    p: LatLon,
    colour: String,
    chosen: Boolean = false,
) = Feature.fromGeometry(Point.fromLngLat(p.lon, p.lat)).apply {
    addStringProperty(COLOUR, ink(colourHex(colour)))
    addStringProperty(HALO, ink(MapColours.WHITE))
    if (chosen) addBooleanProperty(CHOSEN, true)
}

/**
 * The shape being drawn, with a dot on each of its points so that the first one shows too. F9, edited: drawn
 * again only when the edit changes, so that a long shape costs nothing as the map moves; without the point held
 * and its two sides, which [editLiveFeatures] draws with the crosshair. An area has no fill while a point is held.
 */
fun draftFeatures(d: Drawing?): FeatureCollection {
    if (d == null) return FeatureCollection.fromFeatures(emptyList())
    val points = d.edit?.points ?: d.points
    val held = d.edit?.held?.takeIf { it in points.indices }
    // F4: the edges set so far are dots; the sector itself is drawn by [sectorFeatures].
    val lines =
        when {
            d.sector -> emptyList()
            held == null -> listOf(shapeFeature(points, d.area, d.colour))
            // The rest of an area, an open chain from the point after the one held round to the one before it.
            d.area -> listOf(shapeFeature(points.drop(held + 1) + points.take(held), false, d.colour))
            else -> listOf(points.take(held), points.drop(held + 1)).map { shapeFeature(it, false, d.colour) }
        }
    val dots = points.filterIndexed { i, _ -> i != held }.map { draftDot(it, d.colour) }
    return FeatureCollection.fromFeatures(lines.filterNotNull() + dots)
}

/** F9: what moves with the crosshair, small: the point held there with its two sides, else the ring of the point chosen. */
fun editLiveFeatures(
    d: Drawing?,
    crosshair: LatLon?,
): FeatureCollection {
    val e = d?.edit ?: return FeatureCollection.fromFeatures(emptyList())
    val held = e.held?.takeIf { it in e.points.indices }
    val features =
        if (held != null && crosshair != null) {
            val before = e.points.getOrNull(held - 1) ?: e.points.last().takeIf { e.area }
            val after = e.points.getOrNull(held + 1) ?: e.points.first().takeIf { e.area }
            listOfNotNull(
                before?.let { shapeFeature(listOf(it, crosshair), false, d.colour) },
                after?.let { shapeFeature(listOf(crosshair, it), false, d.colour) },
                draftDot(crosshair, d.colour, chosen = true),
            )
        } else {
            listOfNotNull(d.chosen?.let { e.points.getOrNull(it) }?.let { draftDot(it, d.colour, chosen = true) })
        }
    return FeatureCollection.fromFeatures(features)
}

/**
 * The sectors kept on the points (F4, D-98), and the one being set: while its first edge is not set, the line from
 * the stand to the crosshair; then the sector from that edge to the crosshair.
 */
fun sectorFeatures(
    points: List<MapObject>,
    stand: LatLon? = null,
    draft: Sector? = null,
    aimAt: LatLon? = null,
): FeatureCollection {
    fun polygon(
        at: LatLon,
        s: Sector,
    ) = Feature.fromGeometry(
        Polygon.fromLngLats(listOf(PointSector.outline(at, s).map { Point.fromLngLat(it.lon, it.lat) })),
    )
    val kept =
        points.mapNotNull { o ->
            val at =
                runCatching {
                    LatLon(
                        o.lat ?: return@mapNotNull null,
                        o.lon ?: return@mapNotNull null,
                    )
                }.getOrNull()
            val s = PointSector.read(o.fields[Fields.SECTOR])
            if (at == null || s == null) null else polygon(at, s)
        }
    val setting =
        when {
            stand == null -> null
            draft != null -> polygon(stand, draft)
            aimAt != null ->
                Feature.fromGeometry(
                    LineString.fromLngLats(listOf(stand, aimAt).map { Point.fromLngLat(it.lon, it.lat) }),
                )
            else -> null
        }
    return FeatureCollection.fromFeatures(kept + listOfNotNull(setting))
}

/** Under the points: the hatching inside, a white casing, the solid outline; through `MapNight.overlay`. */
fun Style.addSectors(
    id: String,
    sectors: FeatureCollection,
    density: Float,
) {
    addSource(GeoJsonSource(id, sectors))
    addImage(
        "$id-hatch",
        hatch(AndroidColor.parseColor(ink(MapColours.SECTOR)), AndroidColor.parseColor(ink(MapColours.WHITE)), density),
    )
    addLayer(
        FillLayer("$id-fill", id)
            .withProperties(PropertyFactory.fillPattern("$id-hatch"))
            .withFilter(Expression.eq(Expression.geometryType(), Expression.literal("Polygon"))),
    )
    addLayer(
        LineLayer("$id-casing", id).withProperties(
            PropertyFactory.lineColor(ink(MapColours.WHITE)),
            PropertyFactory.lineWidth(MapColours.SECTOR_CASING),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    addLayer(
        LineLayer("$id-layer", id).withProperties(
            PropertyFactory.lineColor(ink(MapColours.SECTOR)),
            PropertyFactory.lineWidth(MapColours.SECTOR_WIDTH),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
}

/** One tile of the hatching: a diagonal line that meets the next tile's, so the lines run on unbroken. */
private fun hatch(
    colour: Int,
    casing: Int,
    density: Float,
): Bitmap {
    val size = (MapColours.SECTOR_HATCH * density).toInt().coerceAtLeast(4)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val s = size.toFloat()
    for ((ink, width) in listOf(casing to MapColours.SECTOR_HATCH_CASING, colour to MapColours.SECTOR_HATCH_WIDTH)) {
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = ink
                strokeWidth = width * density
            }
        // The corners too, so that the lines join across tiles.
        canvas.drawLine(0f, s, s, 0f, paint)
        canvas.drawLine(-s / 2, s / 2, s / 2, -s / 2, paint)
        canvas.drawLine(s / 2, s * 1.5f, s * 1.5f, s / 2, paint)
    }
    return bitmap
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
            PropertyFactory.lineWidth(
                Expression.switchCase(
                    Expression.has(FOLLOWED),
                    Expression.literal(MapColours.CASING_WIDTH + MapColours.FOLLOWED_WIDTH - MapColours.SHAPE_WIDTH),
                    Expression.literal(MapColours.CASING_WIDTH),
                ),
            ),
            PropertyFactory.lineOpacity(MapColours.CASING_OPACITY),
        ),
    )
    // The itinerary being followed is drawn thicker (F6a).
    val shapeWidth =
        Expression.switchCase(
            Expression.has(FOLLOWED),
            Expression.literal(MapColours.FOLLOWED_WIDTH),
            Expression.literal(MapColours.SHAPE_WIDTH),
        )
    // One layer per kind of itinerary: the dashes of a line cannot change from one feature to the next.
    val way = { kind: ItineraryKind -> Expression.eq(Expression.get(WAY), Expression.literal(kind.field)) }
    addLayer(
        LineLayer("$id-layer", id)
            .withProperties(
                PropertyFactory.lineColor(Expression.get(COLOUR)),
                PropertyFactory.lineWidth(shapeWidth),
            ).withFilter(Expression.not(Expression.has(WAY))),
    )
    for ((kind, dashes) in listOf(
        ItineraryKind.ALT to arrayOf(MapColours.WAY_DASH, MapColours.WAY_GAP),
        ItineraryKind.RETURN to
            arrayOf(
                MapColours.WAY_DASH,
                MapColours.WAY_GAP,
                MapColours.WAY_DOT,
                MapColours.WAY_GAP,
            ),
    )) {
        addLayer(
            LineLayer("$id-${kind.field}", id)
                .withProperties(
                    PropertyFactory.lineColor(Expression.get(COLOUR)),
                    PropertyFactory.lineWidth(shapeWidth),
                    PropertyFactory.lineDasharray(dashes),
                ).withFilter(way(kind)),
        )
    }
    // An area's name, inside it, in its colour (Hugo, 13/12/2026: "il faut pouvoir nommer les zones").
    addLayer(
        SymbolLayer("$id-names", id)
            .withProperties(
                PropertyFactory.textField(Expression.get(SHAPE_NAME)),
                PropertyFactory.textFont(arrayOf("NotoSans-Regular")),
                PropertyFactory.textSize(MapColours.POINT_RING_TEXT_SIZE),
                PropertyFactory.textColor(Expression.get(COLOUR)),
                PropertyFactory.textHaloColor(Expression.get(HALO)),
                PropertyFactory.textHaloWidth(MapColours.GRID_NUMBER_HALO),
            ).withFilter(polygon),
    )
    // F9: the point chosen, a wide ring round its dot in the shape's colour, over a white casing.
    for ((layer, width, colour) in listOf(
        Triple("$id-chosen-casing", MapColours.EDIT_CHOSEN_RING + 2 * MapColours.DOT_RING, HALO),
        Triple("$id-chosen", MapColours.EDIT_CHOSEN_RING, COLOUR),
    )) {
        addLayer(
            CircleLayer(layer, id)
                .withProperties(
                    PropertyFactory.circleRadius(MapColours.EDIT_CHOSEN_RADIUS),
                    PropertyFactory.circleOpacity(0f),
                    PropertyFactory.circleStrokeWidth(width),
                    PropertyFactory.circleStrokeColor(Expression.get(colour)),
                ).withFilter(Expression.has(CHOSEN)),
        )
    }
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
