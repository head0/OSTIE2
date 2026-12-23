import Combine
import MapLibre
import OstieCore

/// The MGRS grid over the map (F-15): the core chooses the lines and places their numbers (`GridView.kt`), this
/// draws them as the Android app does (`GridOverlay.kt`), and builds the map's style again when it changes.
final class Grid: NSObject, MLNMapViewDelegate {
    private static let colour = MapColours.shared.GRID
    private var sources: [String: MLNShapeSource] = [:]
    private var theme = MapTheme.day
    private var drawn: String?
    private let here: Here
    private var points: MLNShapeSource?
    private var watch: AnyCancellable?
    private var toolsWatch: AnyCancellable?
    private var aimWatch: AnyCancellable?
    private var followWatch: AnyCancellable?
    private let tools = ToolLayers()
    private weak var view: MLNMapView?

    init(here: Here) {
        self.here = here
        super.init()
        // My points are drawn again at each change, and when an eye opens or closes.
        let notebook = Notebook.shared
        watch = notebook.$changes.combineLatest(notebook.$hidden).receive(on: DispatchQueue.main).sink { [weak self] _ in
            guard let self else { return }
            points?.shape = notebook.features(view?.style, theme)
            tools.drawShapes()
        }
        // F9: the point or side chosen at the crosshair changes as the map moves: only its ring is drawn again.
        aimWatch = Tools.shared.$aim.dropFirst().removeDuplicates().receive(on: DispatchQueue.main).sink { [weak self] _ in self?.tools.drawLive() }
        // F6: the line followed and the dashed line to the way, when they change.
        followWatch = Follower.shared.$mapChanged.dropFirst().receive(on: DispatchQueue.main).sink { [weak self] _ in self?.tools.drawShapes() }
        // The drawing, the measure and the target, at each change of a tool (after it, hence `DispatchQueue.main`).
        let t = Tools.shared
        toolsWatch = t.$draft.map { _ in () }.merge(with: t.$target.map { _ in () }, t.$measureFrom.map { _ in () }, t.$keepFrame.map { _ in () },
                                                                             Track.shared.$changes.map { _ in () })
            .receive(on: DispatchQueue.main).sink { [weak self] in
                guard let self else { return }
                tools.drawShapes()
                if let view { tools.drawMeasure(view) }
            }
    }

    /// The style to draw, or `nil` if the theme and the maps are the same as the last time.
    func changedStyle() -> URL? {
        let maps = Maps.drawn()
        let theme = Maps.theme
        let key = "\(theme) \(Maps.shows("relief")) \(Maps.shows("contours")) \(maps.map { [$0.file, $0.relief ?? "", $0.contours ?? "", "\($0.look)"] })"
        guard key != drawn else { return nil }
        drawn = key
        self.theme = theme
        return Maps.style(maps, theme)
    }

    func mapView(_ view: MLNMapView, didFinishLoading style: MLNStyle) {
        let ink = colour(Grid.colour)
        let core = MapColours.shared
        for (id, width, opacity) in [("ostie-subgrid", core.SUB_GRID_WIDTH, core.SUB_GRID_OPACITY),
                                     ("ostie-junction", core.GRID_JUNCTION_WIDTH, core.GRID_JUNCTION_OPACITY),
                                     ("ostie-grid", core.GRID_WIDTH, core.GRID_OPACITY)] {
            let source = MLNShapeSource(identifier: id, shape: nil)
            style.addSource(source)
            sources[id] = source
            let layer = MLNLineStyleLayer(identifier: "\(id)-layer", source: source)
            layer.lineColor = NSExpression(forConstantValue: ink)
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
        text.textFontSize = NSExpression(forConstantValue: core.GRID_NUMBER_SIZE)
        text.textColor = NSExpression(forConstantValue: ink)
        text.textHaloColor = NSExpression(forConstantValue: colour(core.WHITE))
        text.textHaloWidth = NSExpression(forConstantValue: core.GRID_NUMBER_HALO)
        // One number per stretch, in the middle of it, upright whatever the line's slope.
        text.symbolPlacement = NSExpression(forConstantValue: "line")
        text.symbolSpacing = NSExpression(forConstantValue: 1000)
        text.textRotationAlignment = NSExpression(forConstantValue: "viewport")
        text.textAllowsOverlap = NSExpression(forConstantValue: true)
        style.addLayer(text)
        tools.addShapes(style, theme) // the lines and areas under my points, as on Android
        points = Notebook.addLayer(style, theme) // over the grid
        points?.shape = Notebook.shared.features(style, theme)
        tools.addMarks(style)
        self.view = view
        Grid.redAlone(view, theme)
        tools.drawShapes()
        tools.drawMeasure(view)
        view.userLocation.flatMap { view.view(for: $0) as? Me }?.update() // my position takes the new theme
        draw(view)
    }

    func mapView(_ view: MLNMapView, viewFor annotation: MLNAnnotation) -> MLNAnnotationView? {
        annotation is MLNUserLocation ? Me(reuseIdentifier: "me") : nil
    }

    func mapView(_ view: MLNMapView, regionDidChangeAnimated animated: Bool) {
        // The next turn of the main queue: the first call comes while `makeUIView` sets the centre, and nothing may be
        // published during a view update.
        DispatchQueue.main.async { [here] in here.update(view) }
        // Where the map is left, for the next start: the core's `LastView`, as Android keeps it.
        let at = view.centerCoordinate
        UserDefaults.standard.set(LastView(lat: at.latitude, lon: at.longitude, zoom: view.zoomLevel, bearing: view.direction).write(),
                                  forKey: LastView.companion.KEY)
        turnMe(view)
        tools.drawMeasure(view)
        draw(view)
    }

    func mapView(_ view: MLNMapView, didUpdate userLocation: MLNUserLocation?) {
        located(userLocation?.location, heading: userLocation?.heading)
    }

    func located(_ location: CLLocation?, heading: CLHeading?) {
        if let h = heading, h.headingAccuracy >= 0, h.trueHeading >= 0 {
            here.declination = h.trueHeading - h.magneticHeading
        }
        if let at = location, at.horizontalAccuracy >= 0 { here.setMe(Here.latLon(at.coordinate)) }
        // `trueHeading` is negative until the phone knows true north: the magnetic one then, as `Me`. Only while
        // guiding, by 2° steps: each change draws the screen again.
        if Tools.shared.target != nil || Follower.shared.state != nil, let h = heading, h.headingAccuracy >= 0 {
            let degrees = h.trueHeading >= 0 ? h.trueHeading : h.magneticHeading
            if abs(degrees - (here.heading ?? -99)) >= 2 { here.heading = degrees }
        }
    }

    // The position under the crosshair follows the map while it moves.
    func mapViewRegionIsChanging(_ view: MLNMapView) {
        here.update(view)
        turnMe(view)
        tools.drawMeasure(view)
    }

    /// My position's wedge is drawn on the screen: it turns with the map.
    private func turnMe(_ view: MLNMapView) {
        view.userLocation.flatMap { view.view(for: $0) as? Me }?.update()
    }

    func draw(_ view: MLNMapView) {
        // *Grid* in Settings, on until changed.
        guard UserDefaults.standard.object(forKey: "grid") as? Bool ?? true else {
            for source in sources.values { source.shape = nil }
            return
        }
        let seen = view.visibleCoordinateBounds
        func at(_ x: CGFloat, _ y: CGFloat) -> LatLon {
            let c = view.convert(CGPoint(x: x, y: y), toCoordinateFrom: view)
            return LatLon(lat: c.latitude, lon: c.longitude)
        }
        let padded = GridViewKt.padded(
            southWest: LatLon(lat: seen.sw.latitude, lon: seen.sw.longitude),
            northEast: LatLon(lat: seen.ne.latitude, lon: seen.ne.longitude)
        )
        let width = UtmProjection.shared.distanceMeters(a: at(0, view.bounds.midY), b: at(view.bounds.maxX, view.bounds.midY))
        let grid = GridViewKt.gridFor(southWest: padded.first!, northEast: padded.second!, widthMeters: width)
        // Numbers stay inside the safe area (clock, notch, home indicator), a little off its edges, as on Android.
        let box = view.bounds.inset(by: view.safeAreaInsets)
        let inner = box.insetBy(dx: box.width * 0.03, dy: box.height * 0.03)
        // The readout's bottom right corner: numbers start right of it or below it (D-58).
        let panel = view.convert(here.panel, from: nil)
        let occupied = panel.isEmpty ? nil : at(panel.maxX + 6, panel.maxY + 6)
        // The buttons' bottom left corner: numbers under them start below them (D-58).
        let buttons = view.convert(here.buttons, from: nil)
        let clear = buttons.isEmpty ? nil : at(buttons.minX - 6, buttons.maxY + 6)
        // The core numbers the lines in a box with north up; a turned map is numbered on the screen instead.
        let numbered: [(String, [LatLon])] = view.direction == 0
            ? GridViewKt.labelsFor(lines: grid.lines, southWest: at(inner.minX, inner.maxY), northEast: at(inner.maxX, inner.minY),
                                   occupied: occupied, buttons: clear).map { ($0.text, $0.path) }
            : turnedLabels(grid.lines, view, frame: inner, hidden: [panel, buttons])
        sources["ostie-grid"]?.shape = shapes(grid.lines.map(\.points))
        sources["ostie-subgrid"]?.shape = shapes(grid.subLines.map(\.points))
        sources["ostie-junction"]?.shape = shapes(grid.junctions.map(\.points))
        sources["labels"]?.shape = MLNShapeCollectionFeature(shapes: numbered.map { text, path in
            let feature = line(path)
            feature.attributes = ["label": text]
            return feature
        })
    }

    /// One number per line, where it crosses the frame of the screen the numbers keep to: its topmost crossing, then
    /// the leftmost, outside what the readout and the pills cover.
    private func turnedLabels(_ lines: [GridLine], _ view: MLNMapView, frame: CGRect, hidden: [CGRect]) -> [(String, [LatLon])] {
        func place(_ p: CGPoint) -> LatLon {
            let c = view.convert(p, toCoordinateFrom: view)
            return LatLon(lat: c.latitude, lon: c.longitude)
        }
        var taken = hidden
        return lines.compactMap { line in
            let points = line.points.map { view.convert(CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon), toPointTo: view) }
            var best: (from: CGPoint, to: CGPoint)?
            for (a, b) in zip(points, points.dropFirst()) {
                guard let (p, q) = Grid.clip(a, b, frame) else { continue }
                // Looked at every 8 points, so that a line that enters under the readout is numbered where it comes out.
                let n = max(1, Int(hypot(q.x - p.x, q.y - p.y) / 8))
                for i in 0 ... n {
                    let from = CGPoint(x: p.x + (q.x - p.x) * CGFloat(i) / CGFloat(n), y: p.y + (q.y - p.y) * CGFloat(i) / CGFloat(n))
                    guard !taken.contains(where: { $0.contains(from) }) else { continue }
                    if best == nil || (from.y.rounded(), from.x) < (best!.from.y.rounded(), best!.from.x) { best = (from, i <= n / 2 ? q : p) }
                }
            }
            guard let best else { return nil }
            let length = hypot(best.to.x - best.from.x, best.to.y - best.from.y)
            guard length > 1 else { return nil }
            let t = min(1, 40 / length)
            let end = CGPoint(x: best.from.x + (best.to.x - best.from.x) * t, y: best.from.y + (best.to.y - best.from.y) * t)
            // Two lines that leave the screen together: the second number moves along its line.
            taken.append(CGRect(x: best.from.x - 24, y: best.from.y - 16, width: 48, height: 32))
            return (line.label, [place(best.from), place(end)])
        }
    }

    /// The part of the segment inside the rectangle (Liang-Barsky), as its two ends.
    private static func clip(_ a: CGPoint, _ b: CGPoint, _ r: CGRect) -> (CGPoint, CGPoint)? {
        var from: CGFloat = 0, to: CGFloat = 1
        let dx = b.x - a.x, dy = b.y - a.y
        for (p, q) in [(-dx, a.x - r.minX), (dx, r.maxX - a.x), (-dy, a.y - r.minY), (dy, r.maxY - a.y)] {
            if p == 0 {
                if q < 0 { return nil }
            } else if p < 0 {
                from = max(from, q / p)
            } else {
                to = min(to, q / p)
            }
        }
        guard from <= to else { return nil }
        return (CGPoint(x: a.x + from * dx, y: a.y + from * dy), CGPoint(x: a.x + to * dx, y: a.y + to * dy))
    }

    private func shapes(_ lines: [[LatLon]]) -> MLNShapeCollectionFeature {
        MLNShapeCollectionFeature(shapes: lines.map(line))
    }

    private func line(_ points: [LatLon]) -> MLNPolylineFeature {
        var coordinates = points.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
        return MLNPolylineFeature(coordinates: &coordinates, count: UInt(coordinates.count))
    }

    /// A colour drawn over the map, for the theme (the core's `MapNight.overlay`).
    private func colour(_ hex: String) -> UIColor { Grid.colour(hex, theme) }

    static func colour(_ hex: String, _ theme: MapTheme) -> UIColor { UIColor(map: argb(hex, theme)) }

    /// The same colour for what OSTIE draws on the screen itself, not through MapLibre (`UIColor(argb:)`).
    static func screenColour(_ hex: String, _ theme: MapTheme) -> UIColor { UIColor(argb: argb(hex, theme)) }

    private static func argb(_ hex: String, _ theme: MapTheme) -> Int64 {
        0xFF00_0000 | (Int64(MapNight.shared.overlay(hex: hex, theme: theme).dropFirst(), radix: 16) ?? 0)
    }

    /// In red night the map's reds, without green or blue, are taken by the screen as its own red (audit 9).
    private static func redAlone(_ view: UIView, _ theme: MapTheme) {
        (view.layer as? CAMetalLayer)?.colorspace = theme == .redNight ? CGColorSpace(name: CGColorSpace.displayP3) : nil
        for child in view.subviews { redAlone(child, theme) }
    }

    /// A long press on the map, as on Android: the wheel opens at that place.
    @objc func longPressed(_ press: UILongPressGestureRecognizer) {
        guard press.state == .began, let view = press.view as? MLNMapView else { return }
        here.longPress?(view.convert(press.location(in: view), toCoordinateFrom: view))
    }
}
