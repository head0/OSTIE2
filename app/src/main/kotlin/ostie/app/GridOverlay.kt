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
import ostie.core.design.MapColours
import ostie.core.grid.Grid
import ostie.core.grid.GridLabel
import ostie.core.grid.GridLine
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.grid.gridFor
import ostie.core.grid.labelsFor
import ostie.core.grid.padded
import ostie.core.map.MapNight
import java.io.File

// The MGRS grid on the map (F-15). The core computes and chooses the lines (GridView.kt); here they are drawn.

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

private const val GRID_SOURCE = "ostie-grid"
private const val JUNCTION_SOURCE = "ostie-junction"
private const val LABEL_SOURCE = "ostie-grid-labels"
private const val SUB_GRID_SOURCE = "ostie-subgrid"
private const val LABEL = "label"

private const val EDGE_INSET = 0.03
private const val TOP_INSET = 0.08

/** The empty grid layers: added before the points, so it is drawn under them. */
fun Style.addGrid() {
    for ((id, width, opacity) in listOf(
        Triple(SUB_GRID_SOURCE, MapColours.SUB_GRID_WIDTH, MapColours.SUB_GRID_OPACITY),
        Triple(JUNCTION_SOURCE, MapColours.GRID_JUNCTION_WIDTH, MapColours.GRID_JUNCTION_OPACITY),
        Triple(GRID_SOURCE, MapColours.GRID_WIDTH, MapColours.GRID_OPACITY),
    )) {
        addSource(GeoJsonSource(id))
        addLayer(
            LineLayer("$id-layer", id).withProperties(
                PropertyFactory.lineColor(MapNight.overlay(MapColours.GRID, Look.theme.map)),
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
            PropertyFactory.textSize(MapColours.GRID_NUMBER_SIZE),
            PropertyFactory.textColor(MapNight.overlay(MapColours.GRID, Look.theme.map)),
            PropertyFactory.textHaloColor(MapNight.overlay(MapColours.WHITE, Look.theme.map)),
            PropertyFactory.textHaloWidth(MapColours.GRID_NUMBER_HALO),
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
