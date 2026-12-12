import MapLibre
import OstieCore

/// The MGRS grid over the map (F-15): the core computes the lines and their numbers, this draws them.
// shortcut: the choice of lines and the place of the numbers repeat `gridFor` and `labelsFor` of the Android
// app in a simpler form (no panels to avoid, numbers at a fixed distance from the top and left edges);
// iP2 moves that choice into the core for both apps.
final class Grid: NSObject, MLNMapViewDelegate {
    private static let colour = UIColor(red: 0xC2 / 255, green: 0, blue: 0x6B / 255, alpha: 1)
    private var sources: [String: MLNShapeSource] = [:]

    func mapView(_ view: MLNMapView, didFinishLoading style: MLNStyle) {
        for (id, width, opacity) in [("ostie-subgrid", 0.8, 0.5), ("ostie-junction", 4, 0.85), ("ostie-grid", 1.2, 0.65)] {
            let source = MLNShapeSource(identifier: id, shape: nil)
            style.addSource(source)
            sources[id] = source
            let layer = MLNLineStyleLayer(identifier: "\(id)-layer", source: source)
            layer.lineColor = NSExpression(forConstantValue: Grid.colour)
            layer.lineWidth = NSExpression(forConstantValue: width)
            layer.lineOpacity = NSExpression(forConstantValue: opacity)
            style.addLayer(layer)
        }
        let labels = MLNShapeSource(identifier: "ostie-grid-labels", shape: nil)
        style.addSource(labels)
        sources["labels"] = labels
        let text = MLNSymbolStyleLayer(identifier: "ostie-grid-labels-layer", source: labels)
        text.text = NSExpression(forKeyPath: "label")
        text.textFontNames = NSExpression(forConstantValue: ["NotoSans-Regular"]) // the only font shipped
        text.textFontSize = NSExpression(forConstantValue: 14)
        text.textColor = NSExpression(forConstantValue: Grid.colour)
        text.textHaloColor = NSExpression(forConstantValue: UIColor.white)
        text.textHaloWidth = NSExpression(forConstantValue: 2)
        text.textAllowsOverlap = NSExpression(forConstantValue: true)
        style.addLayer(text)
        draw(view)
    }

    func mapView(_ view: MLNMapView, regionDidChangeAnimated animated: Bool) { draw(view) }

    private func draw(_ view: MLNMapView) {
        let seen = view.visibleCoordinateBounds
        let sw = seen.sw, ne = seen.ne
        let middle = view.bounds.midY
        let width = UtmProjection.shared.distanceMeters(
            a: latLon(view.convert(CGPoint(x: 0, y: middle), toCoordinateFrom: view)),
            b: latLon(view.convert(CGPoint(x: view.bounds.maxX, y: middle), toCoordinateFrom: view))
        )
        var lines: [GridLine] = [], subLines: [GridLine] = [], junctions: [ZoneJunction] = []
        // The core refuses a box across the antimeridian or past the poles: no grid there, and none wider than 1 500 km.
        if sw.longitude < ne.longitude, sw.latitude > -80, ne.latitude < 84, width <= 1_500_000 {
            // Lines reach a quarter of the view past each edge, so that a drag does not show the map without grid.
            let dLat = (ne.latitude - sw.latitude) / 4, dLon = (ne.longitude - sw.longitude) / 4
            let a = LatLon(lat: max(sw.latitude - dLat, -80), lon: max(sw.longitude - dLon, -180))
            let b = LatLon(lat: min(ne.latitude + dLat, 84), lon: min(ne.longitude + dLon, 180))
            let level = GridDisplay.shared.levelFor(visibleWidthMeters: width)
            let step: Int32 = level == .fullMgrs ? (width > 250_000 ? 100_000 : 10_000) : 1_000
            lines = GridLines.shared.lines(southWest: a, northEast: b, stepMeters: step)
            if level == .keypad { subLines = GridLines.shared.keypadLines(southWest: a, northEast: b) }
            junctions = GridLines.shared.zoneJunctions(southWest: a, northEast: b)
        }
        sources["ostie-grid"]?.shape = shapes(lines.map(\.points))
        sources["ostie-subgrid"]?.shape = shapes(subLines.map(\.points))
        sources["ostie-junction"]?.shape = shapes(junctions.map(\.points))
        sources["labels"]?.shape = MLNShapeCollectionFeature(shapes: lines.compactMap { label($0, sw: sw, ne: ne) })
    }

    /// A vertical line's number near the top of the screen, a horizontal one's near its left edge; none in the corner.
    private func label(_ line: GridLine, sw: CLLocationCoordinate2D, ne: CLLocationCoordinate2D) -> MLNPointFeature? {
        let vertical = line.kind == .easting
        let top = ne.latitude - 0.08 * (ne.latitude - sw.latitude)
        let left = sw.longitude + 0.03 * (ne.longitude - sw.longitude)
        for (p, q) in zip(line.points, line.points.dropFirst()) {
            let (from, to) = vertical ? (p.lat, q.lat) : (p.lon, q.lon)
            let at = vertical ? top : left
            guard from <= at, at <= to, from < to else { continue }
            let t = (at - from) / (to - from)
            let point = CLLocationCoordinate2D(latitude: p.lat + t * (q.lat - p.lat), longitude: p.lon + t * (q.lon - p.lon))
            let corner = vertical
                ? point.longitude < sw.longitude + 0.15 * (ne.longitude - sw.longitude)
                : point.latitude > ne.latitude - 0.15 * (ne.latitude - sw.latitude)
            let inside = point.latitude > sw.latitude && point.latitude < ne.latitude &&
                point.longitude > sw.longitude && point.longitude < ne.longitude
            guard inside, !corner else { return nil }
            let feature = MLNPointFeature()
            feature.coordinate = point
            feature.attributes = ["label": line.label]
            return feature
        }
        return nil
    }

    private func shapes(_ lines: [[LatLon]]) -> MLNShapeCollectionFeature {
        MLNShapeCollectionFeature(shapes: lines.map { points in
            var coordinates = points.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
            return MLNPolylineFeature(coordinates: &coordinates, count: UInt(coordinates.count))
        })
    }

    private func latLon(_ c: CLLocationCoordinate2D) -> LatLon { LatLon(lat: c.latitude, lon: c.longitude) }
}
