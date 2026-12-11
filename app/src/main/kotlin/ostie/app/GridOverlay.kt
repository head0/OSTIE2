package ostie.app

import android.graphics.PointF
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import ostie.core.grid.GridDisplay
import ostie.core.grid.GridLine
import ostie.core.grid.GridLines
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.grid.ZoneJunction
import java.io.File

// The MGRS grid on the map (F-15). The core computes the lines; here they are chosen and drawn.

/** Whether the grid is shown: yes by default, and the choice survives a restart (D-48). */
class GridSetting(
    dir: File,
) {
    private val hidden = File(dir, "grid-hidden")

    var shown: Boolean
        get() = !hidden.exists()
        set(value) {
            if (value) hidden.delete() else hidden.createNewFile()
        }
}

/** The lines of a view, and the thinner ones that cut its 1 km squares in nine. */
data class Grid(
    val lines: List<GridLine> = emptyList(),
    val subLines: List<GridLine> = emptyList(),
    /** The limits between UTM zones, where the numbers start again. */
    val junctions: List<ZoneJunction> = emptyList(),
)

// Wider than this, 10 km lines would be a mesh, then 100 km lines too.
private const val WIDEST_10_KM = 250_000.0
private const val WIDEST_100_KM = 1_500_000.0

/** The grid of the box, for a screen that shows `widthMeters` from its left edge to its right one. */
fun gridFor(
    southWest: LatLon,
    northEast: LatLon,
    widthMeters: Double,
): Grid {
    if (widthMeters > WIDEST_100_KM) return Grid()
    return try {
        val junctions = GridLines.zoneJunctions(southWest, northEast)
        when (GridDisplay.levelFor(widthMeters)) {
            GridDisplay.Level.FULL_MGRS -> {
                val step = if (widthMeters > WIDEST_10_KM) 100_000 else 10_000
                Grid(GridLines.lines(southWest, northEast, step), junctions = junctions)
            }
            GridDisplay.Level.KM_SQUARES -> Grid(GridLines.lines(southWest, northEast, 1_000), junctions = junctions)
            GridDisplay.Level.KEYPAD ->
                Grid(
                    GridLines.lines(southWest, northEast, 1_000),
                    GridLines.keypadLines(southWest, northEast),
                    junctions,
                )
        }
    } catch (e: IllegalArgumentException) {
        // A view tilted to the horizon, or across the antimeridian: too much to draw, or no box.
        Grid()
    }
}

/** A number written on the map: at the end of its line that is nearest to the top or left edge. */
data class GridLabel(
    val text: String,
    val at: LatLon,
    val kind: GridLine.Kind,
    val zone: Int,
    /** A short stretch of the line, from [at] inward: the number is written along it. */
    val path: List<LatLon> = listOf(at),
)

// A number of a horizontal line is not written this close to the top, where the vertical ones are.
internal const val CORNER = 0.15

// The stretch a number is written along, as a share of the view's height (vertical lines) or width.
private const val STRETCH_VERTICAL = 0.07
private const val STRETCH_HORIZONTAL = 0.1

/**
 * One number per line, on the part of it that is inside the view (`southWest`, `northEast`): vertical
 * lines at the top of the screen, horizontal lines at its left edge. A piece that stops at a zone
 * junction before the left edge is numbered at that end. The numbers in the corner are left out,
 * so that none of one direction lands in the row of the other.
 *
 * `occupied` is the north-west corner of the view hidden by the panels (D-58), given by its south-east
 * corner: the latitude of its bottom edge and the longitude of its right edge. A number that would
 * fall inside starts where its line comes out of it: to the right of the panels for a horizontal
 * line, below them for a vertical one.
 */
fun labelsFor(
    lines: List<GridLine>,
    southWest: LatLon,
    northEast: LatLon,
    occupied: LatLon? = null,
): List<GridLabel> {
    val topBand = northEast.lat - CORNER * (northEast.lat - southWest.lat)
    val leftBand = southWest.lon + CORNER * (northEast.lon - southWest.lon)
    val vStretch = STRETCH_VERTICAL * (northEast.lat - southWest.lat)
    val hStretch = STRETCH_HORIZONTAL * (northEast.lon - southWest.lon)
    return lines.mapNotNull { line ->
        val vertical = line.kind == GridLine.Kind.EASTING

        // The line cut to the box, from south to north (or west to east), then turned to start at its
        // northern end (vertical lines are numbered there) or its western end (horizontal ones).
        fun inside(
            sw: LatLon,
            ne: LatLon,
        ): List<LatLon> {
            if (sw.lat >= ne.lat || sw.lon >= ne.lon) return emptyList()
            val cut =
                line.points
                    .zipWithNext()
                    .mapNotNull { (a, b) -> clip(a, b, sw, ne) }
                    .flatten()
            return if (vertical) cut.reversed() else cut
        }
        var ordered = inside(southWest, northEast)
        if (ordered.size < 2) return@mapNotNull null
        val start = ordered.first()
        if (occupied != null && start.lat > occupied.lat && start.lon < occupied.lon) {
            ordered =
                if (vertical) {
                    inside(southWest, LatLon(occupied.lat, northEast.lon))
                } else {
                    inside(LatLon(southWest.lat, occupied.lon), northEast)
                }
            if (ordered.size < 2) return@mapNotNull null
        }
        val at = ordered.first()
        val crowded = if (vertical) at.lon < leftBand else at.lat > topBand
        if (crowded) return@mapNotNull null
        val far = ordered.last()
        val t =
            if (vertical) {
                (vStretch / (at.lat - far.lat).coerceAtLeast(1e-12)).coerceAtMost(1.0)
            } else {
                (hStretch / (far.lon - at.lon).coerceAtLeast(1e-12)).coerceAtMost(1.0)
            }
        // shortcut: the stretch is straight from the end of the line to its far end, which is close
        // enough at screen scale (a line bends by about a metre in 2 km); redo it per segment if not.
        val end = LatLon(at.lat + (far.lat - at.lat) * t, at.lon + (far.lon - at.lon) * t)
        GridLabel(line.label, at, line.kind, line.zone, listOf(at, end))
    }
}

/** The part of the segment inside the box (Liang-Barsky), as its two ends, or `null` if none is. */
private fun clip(
    a: LatLon,
    b: LatLon,
    southWest: LatLon,
    northEast: LatLon,
): List<LatLon>? {
    var from = 0.0
    var to = 1.0
    val dLon = b.lon - a.lon
    val dLat = b.lat - a.lat
    for ((p, q) in listOf(
        -dLon to a.lon - southWest.lon,
        dLon to northEast.lon - a.lon,
        -dLat to a.lat - southWest.lat,
        dLat to northEast.lat - a.lat,
    )) {
        if (p == 0.0) {
            if (q < 0) return null
        } else {
            val t = q / p
            if (p < 0) from = maxOf(from, t) else to = minOf(to, t)
        }
    }
    if (from > to) return null

    fun at(t: Double) =
        LatLon(
            (a.lat + t * dLat).coerceIn(southWest.lat, northEast.lat),
            (a.lon + t * dLon).coerceIn(southWest.lon, northEast.lon),
        )
    return listOf(at(from), at(to))
}

// Lines go this far beyond the screen, so that a drag does not show a map without grid.
private const val MARGIN = 0.25

/** The box of the lines to compute for a view: the view and a margin all around. */
fun padded(
    southWest: LatLon,
    northEast: LatLon,
): Pair<LatLon, LatLon> {
    val lat = (northEast.lat - southWest.lat) * MARGIN
    val lon = (northEast.lon - southWest.lon) * MARGIN
    return LatLon((southWest.lat - lat).coerceAtLeast(-90.0), (southWest.lon - lon).coerceAtLeast(-180.0)) to
        LatLon((northEast.lat + lat).coerceAtMost(90.0), (northEast.lon + lon).coerceAtMost(180.0))
}

private const val GRID_SOURCE = "ostie-grid"
private const val JUNCTION_SOURCE = "ostie-junction"
private const val LABEL_SOURCE = "ostie-grid-labels"
private const val SUB_GRID_SOURCE = "ostie-subgrid"
private const val LABEL = "label"
private const val COLOR = "#C2006B"

private const val EDGE_INSET = 0.03
private const val TOP_INSET = 0.08

/** The empty grid layers: added before the points, so it is drawn under them. */
fun Style.addGrid() {
    for ((id, width, opacity) in listOf(
        Triple(SUB_GRID_SOURCE, 0.8f, 0.5f),
        Triple(JUNCTION_SOURCE, 4f, 0.85f),
        Triple(GRID_SOURCE, 1.2f, 0.65f),
    )) {
        addSource(GeoJsonSource(id))
        addLayer(
            LineLayer("$id-layer", id).withProperties(
                PropertyFactory.lineColor(MapNight.overlay(COLOR, Look.theme)),
                PropertyFactory.lineWidth(width),
                PropertyFactory.lineOpacity(opacity),
            ),
        )
    }
    addSource(GeoJsonSource(LABEL_SOURCE))
    addLayer(
        SymbolLayer("$LABEL_SOURCE-layer", LABEL_SOURCE).withProperties(
            PropertyFactory.textField(Expression.get(LABEL)),
            // The only fonts shipped with the app.
            PropertyFactory.textFont(arrayOf("NotoSans-Regular")),
            PropertyFactory.textSize(14f),
            PropertyFactory.textColor(MapNight.overlay(COLOR, Look.theme)),
            PropertyFactory.textHaloColor(MapNight.overlay("#FFFFFF", Look.theme)),
            PropertyFactory.textHaloWidth(2f),
            PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
            // One number per stretch, in the middle of it, upright whatever the line's slope.
            PropertyFactory.symbolSpacing(1000f),
            PropertyFactory.textRotationAlignment(Property.TEXT_ROTATION_ALIGNMENT_VIEWPORT),
            PropertyFactory.textAllowOverlap(true),
        ),
    )
}

/** Draws the grid of what the map shows now, or clears it when it is hidden. */
fun MapLibreMap.drawGrid(
    widthPx: Int,
    heightPx: Int,
    shown: Boolean,
    panelsRightPx: Int,
    panelsBottomPx: Int,
) {
    val style = style ?: return
    var grid = Grid()
    var labels = emptyList<GridLabel>()
    if (shown) {
        val seen = projection.visibleRegion.latLngBounds
        // Beyond the poles or the antimeridian there is no LatLon: then there is no grid.
        runCatching {
            val sw = LatLon(seen.latitudeSouth, seen.longitudeWest)
            val ne = LatLon(seen.latitudeNorth, seen.longitudeEast)

            fun at(x: Float) =
                projection.fromScreenLocation(PointF(x, heightPx / 2f)).let { LatLon(it.latitude, it.longitude) }
            val (paddedSw, paddedNe) = padded(sw, ne)
            grid = gridFor(paddedSw, paddedNe, UtmProjection.distanceMeters(at(0f), at(widthPx.toFloat())))
            // Numbers keep off the screen edges, and off the status bar that covers the top of the map.
            val dLat = (ne.lat - sw.lat) * EDGE_INSET
            val dLon = (ne.lon - sw.lon) * EDGE_INSET
            // The panels at the top left: numbers that would fall under them start after them (D-58).
            val occupied =
                if (panelsRightPx > 0 && panelsBottomPx > 0) {
                    projection
                        .fromScreenLocation(PointF(panelsRightPx.toFloat(), panelsBottomPx.toFloat()))
                        .let { LatLon(it.latitude, it.longitude) }
                } else {
                    null
                }
            labels =
                labelsFor(
                    grid.lines,
                    LatLon(sw.lat + dLat, sw.lon + dLon),
                    LatLon(ne.lat - (ne.lat - sw.lat) * TOP_INSET, ne.lon - dLon),
                    occupied,
                )
        }
    }
    style.getSourceAs<GeoJsonSource>(GRID_SOURCE)?.setGeoJson(gridFeatures(grid.lines))
    style.getSourceAs<GeoJsonSource>(SUB_GRID_SOURCE)?.setGeoJson(gridFeatures(grid.subLines))
    style.getSourceAs<GeoJsonSource>(JUNCTION_SOURCE)?.setGeoJson(
        FeatureCollection.fromFeatures(
            grid.junctions.map { j ->
                Feature.fromGeometry(LineString.fromLngLats(j.points.map { Point.fromLngLat(it.lon, it.lat) }))
            },
        ),
    )
    style.getSourceAs<GeoJsonSource>(LABEL_SOURCE)?.setGeoJson(
        FeatureCollection.fromFeatures(
            labels.map { l ->
                Feature
                    .fromGeometry(LineString.fromLngLats(l.path.map { Point.fromLngLat(it.lon, it.lat) }))
                    .also { it.addStringProperty(LABEL, l.text) }
            },
        ),
    )
}

private fun gridFeatures(lines: List<GridLine>): FeatureCollection =
    FeatureCollection.fromFeatures(
        lines.map { line ->
            val geometry = LineString.fromLngLats(line.points.map { Point.fromLngLat(it.lon, it.lat) })
            Feature.fromGeometry(geometry)
        },
    )
