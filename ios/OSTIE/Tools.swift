import MapLibre
import OstieCore
import SwiftUI

/// *Go there*, *Measure*, *Line* and *Area* of the wheel (F-04, F-19, F-20), as Android's `MainActivity`
/// (`toggleNavigation`, `toggleMeasure`, `keepMeasureAsLine`) and `Drawing.kt`. Each acts at the crosshair.
final class Tools: ObservableObject {
    static let shared = Tools()

    /// Where *Go there* leads; `nil` when not guiding.
    @Published var target: LatLon?
    /// Where the measure started; it runs to the crosshair. On the screen only, as on Android.
    @Published var measureFrom: LatLon?
    /// The line or area being drawn: nothing is stored before *Done*.
    @Published var draft: Draft?
    /// The frame of the area about to be cut out of a source, while the cut screen shows how much it is (F-25).
    @Published var keepFrame: TileArea?

    struct Draft {
        let kind: String
        var points: [LatLon] = []
        var colour = Colours.shared.DEFAULT
        var area: Bool { kind == Kinds.shared.AREA }
        var enough: Bool { points.count >= Int(Shapes.shared.minPoints(kind: kind)) }
        var length: Double { Shapes.shared.length(points: points, closed: area) }
        var surface: Double { Shapes.shared.surface(points: points) }
    }

    /// The next of the format's colours, as Android's *Colour*.
    static func next(_ colour: String) -> String {
        let all = Colours.shared.all
        return all[((all.firstIndex(of: colour) ?? 0) + 1) % all.count]
    }

    /// "Line 3", "Area 2": one more than the shapes of that kind in the session (Android's `shapeName`).
    static func newName(_ kind: String) -> String {
        let count = Notebook.shared.session.state().objects.values.filter { $0.kind == kind }.count + 1
        return "\(kind == Kinds.shared.AREA ? "Area" : "Line") \(count)"
    }

    /// Guides to `place`, or stops with `nil`; my position is turned on, asked the first time (Android's `navigateTo`).
    func guide(_ place: LatLon?, _ here: Here) {
        target = place
        guard place != nil, let map = here.map else { return }
        if [.denied, .restricted].contains(CLLocationManager().authorizationStatus) {
            here.show("Location is off for OSTIE: iPhone Settings → OSTIE → Location")
        } else {
            Here.show(map) // MapLibre asks the first time, with the sentence of the Info.plist
        }
    }

    /// *Done*, or ✕: kept if it has enough points, otherwise there is nothing to keep.
    func finish() {
        guard let d = draft else { return }
        draft = nil
        if d.enough { save(d.kind, d.colour, d.points) }
    }

    /// *Keep as a line*: the measure, from its start to the crosshair, becomes a line; the measure ends.
    func keepMeasure(to place: LatLon) -> String {
        guard let from = measureFrom else { return "" }
        guard UtmProjection.shared.distanceMeters(a: from, b: place) >= 1 else { return "A line needs 2 points" }
        let name = save(Kinds.shared.LINE, Colours.shared.DEFAULT, [from, place])
        measureFrom = nil
        return "Kept: \(name), in My points and tracks, tab Lines"
    }

    @discardableResult private func save(_ kind: String, _ colour: String, _ points: [LatLon]) -> String {
        let notebook = Notebook.shared
        let name = Self.newName(kind)
        _ = Shapes.shared.save(session: notebook.session, kind: kind, name: name, colour: colour, points: points)
        notebook.save()
        return name
    }
}

// MARK: - On the map

/// What the tools draw over the map, as Android's `MapLayers.kt`: the lines and areas, the drawing, the measure
/// and the target. Colours go through the theme (`MapNight.overlay`): red night stays red (D-74).
final class ToolLayers {
    private var sources: [String: MLNShapeSource] = [:]
    private var theme = MapTheme.day

    static let rings = 4

    /// Under my points: the lines and areas, then the drawing.
    func addShapes(_ style: MLNStyle, _ theme: MapTheme) {
        self.theme = theme
        // My tracks, in Android's blue (`TRACKS_SOURCE`).
        let tracks = MLNLineStyleLayer(identifier: "ostie-tracks-layer", source: add(style, "ostie-tracks"))
        tracks.lineColor = NSExpression(forConstantValue: Grid.colour("#1E6FD9", theme))
        tracks.lineWidth = NSExpression(forConstantValue: 3)
        style.addLayer(tracks)
        for id in ["ostie-shapes", "ostie-drawing"] {
            let source = add(style, id)
            let polygon = NSPredicate(format: "$geometryType == %@", "Polygon")
            let fill = MLNFillStyleLayer(identifier: "\(id)-fill", source: source)
            fill.fillColor = NSExpression(forKeyPath: "colour")
            fill.fillOpacity = NSExpression(forConstantValue: 0.18)
            fill.predicate = polygon
            style.addLayer(fill)
            // A pale edge under a dark line, a dark one under a pale line: readable over the map.
            let halo = MLNLineStyleLayer(identifier: "\(id)-halo", source: source)
            halo.lineColor = NSExpression(forKeyPath: "halo")
            halo.lineWidth = NSExpression(forConstantValue: 6)
            halo.lineOpacity = NSExpression(forConstantValue: 0.5)
            style.addLayer(halo)
            let line = MLNLineStyleLayer(identifier: "\(id)-layer", source: source)
            line.lineColor = NSExpression(forKeyPath: "colour")
            line.lineWidth = NSExpression(forConstantValue: 3)
            style.addLayer(line)
            let dots = MLNCircleStyleLayer(identifier: "\(id)-dots", source: source)
            dots.circleRadius = NSExpression(forConstantValue: 5)
            dots.circleColor = NSExpression(forKeyPath: "colour")
            dots.circleStrokeWidth = NSExpression(forConstantValue: 2)
            dots.circleStrokeColor = NSExpression(forKeyPath: "halo")
            dots.predicate = NSPredicate(format: "$geometryType == %@", "Point")
            style.addLayer(dots)
        }
    }

    /// Over my points: the measure, then the target of *Go there*.
    func addMarks(_ style: MLNStyle) {
        let measure = MLNLineStyleLayer(identifier: "ostie-measure-layer", source: add(style, "ostie-measure"))
        measure.lineColor = NSExpression(forConstantValue: Grid.colour("#A3154F", theme))
        measure.lineWidth = NSExpression(forConstantValue: 2.5)
        style.addLayer(measure)
        let keep = MLNLineStyleLayer(identifier: "ostie-keep-layer", source: add(style, "ostie-keep"))
        keep.lineColor = NSExpression(forConstantValue: Grid.colour("#FF7A1A", theme))
        keep.lineWidth = NSExpression(forConstantValue: 3)
        style.addLayer(keep)
        let target = MLNCircleStyleLayer(identifier: "ostie-target-layer", source: add(style, "ostie-target"))
        target.circleRadius = NSExpression(forConstantValue: 7)
        target.circleColor = NSExpression(forConstantValue: Grid.colour("#F5A623", theme))
        target.circleStrokeWidth = NSExpression(forConstantValue: 2)
        target.circleStrokeColor = NSExpression(forConstantValue: Grid.colour("#FFFFFF", theme))
        style.addLayer(target)
    }

    private func add(_ style: MLNStyle, _ id: String) -> MLNShapeSource {
        let source = MLNShapeSource(identifier: id, shape: nil)
        style.addSource(source)
        sources[id] = source
        return source
    }

    /// The saved shapes, the drawing and the target: at each change of the session, an eye or a tool.
    func drawShapes() {
        let notebook = Notebook.shared
        let tools = Tools.shared
        let shapes = notebook.session.state().objects.values.filter {
            ($0.kind == Kinds.shared.LINE || $0.kind == Kinds.shared.AREA) && !notebook.hidden.contains($0.id as! AnyHashable)
        }
        sources["ostie-shapes"]?.shape = MLNShapeCollectionFeature(shapes: shapes.compactMap {
            shape(LibraryKt.placesOf(o: $0), area: $0.kind == Kinds.shared.AREA, colour: Colours.shared.from(code: $0.fields[Fields.shared.COLOUR]))
        })
        var draft: [MLNShape & MLNFeature] = []
        if let d = tools.draft {
            if let s = shape(d.points, area: d.area, colour: d.colour) { draft.append(s) }
            // A dot on each point, so that the first one shows too.
            for p in d.points {
                let dot = MLNPointFeature()
                dot.coordinate = CLLocationCoordinate2D(latitude: p.lat, longitude: p.lon)
                dot.attributes = ["colour": ink(DrawnKt.colourHex(colour: d.colour)), "halo": ink("#FFFFFF")]
                draft.append(dot)
            }
        }
        sources["ostie-drawing"]?.shape = MLNShapeCollectionFeature(shapes: draft)
        sources["ostie-tracks"]?.shape = MLNShapeCollectionFeature(shapes: Track.shared.lines(hidden: notebook.hidden).map { line in
            var c = line.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
            return MLNPolylineFeature(coordinates: &c, count: UInt(c.count))
        })
        let target = tools.target.map { t -> MLNPointFeature in
            let dot = MLNPointFeature()
            dot.coordinate = CLLocationCoordinate2D(latitude: t.lat, longitude: t.lon)
            return dot
        }
        sources["ostie-target"]?.shape = MLNShapeCollectionFeature(shapes: target.map { [$0] } ?? [])
    }

    /// The line from the measure's start to the crosshair, and range rings around the start: as the map moves.
    func drawMeasure(_ view: MLNMapView) {
        sources["ostie-keep"]?.shape = Tools.shared.keepFrame.map { a in
            let sw = a.southWest, ne = a.northEast
            var c = [sw, LatLon(lat: sw.lat, lon: ne.lon), ne, LatLon(lat: ne.lat, lon: sw.lon), sw]
                .map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
            return MLNPolylineFeature(coordinates: &c, count: UInt(c.count))
        }
        guard let from = Tools.shared.measureFrom else {
            sources["ostie-measure"]?.shape = nil
            return
        }
        let to = Here.latLon(view.centerCoordinate)
        let step = Self.ringStep(view)
        let lines = (1 ... Self.rings).map { RangeRings.shared.ring(center: from, meters: Double($0) * step, points: 72) } + [[from, to]]
        sources["ostie-measure"]?.shape = MLNShapeCollectionFeature(shapes: lines.map { line in
            var c = line.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
            return MLNPolylineFeature(coordinates: &c, count: UInt(c.count))
        })
    }

    /// Round distances, close enough that two rings at least fit on the screen (Android's `updateMeasure`).
    static func ringStep(_ view: MLNMapView) -> Double {
        let seen = view.visibleCoordinateBounds
        return RangeRings.shared.step(meters: (seen.ne.latitude - seen.sw.latitude) * 111_320 / 4)
    }

    private func shape(_ points: [LatLon], area: Bool, colour: String) -> (MLNShape & MLNFeature)? {
        var c = points.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
        let feature: MLNShape & MLNFeature
        if area, c.count >= 3 {
            feature = MLNPolygonFeature(coordinates: &c, count: UInt(c.count))
        } else if c.count >= 2 {
            feature = MLNPolylineFeature(coordinates: &c, count: UInt(c.count))
        } else {
            return nil
        }
        let dark = [Colours.shared.BLACK, Colours.shared.BLUE, Colours.shared.PURPLE].contains(colour)
        feature.attributes = ["colour": ink(DrawnKt.colourHex(colour: colour)), "halo": ink(dark ? "#FFFFFF" : "#000000")]
        return feature
    }

    private func ink(_ hex: String) -> String { MapNight.shared.overlay(hex: hex, theme: theme) }
}

// MARK: - Panels

/// *Go there* (F-04): an arrow that turns with the phone, the magnetic bearing and the straight-line distance, as
/// Android's `NavPanel`. The bearing waits for the compass (no offline model of the Earth's field on iOS).
struct NavPanel: View {
    let target: LatLon
    @ObservedObject var here: Here
    let theme: MapTheme
    let angles: AngleUnit

    var body: some View {
        let p = Palette.of(theme)
        HStack(spacing: 10) {
            if let me = here.me {
                if let heading = here.heading {
                    Arrow().fill(p.ink).frame(width: 40, height: 40)
                        .rotationEffect(.degrees(UtmProjection.shared.bearingDegrees(a: me, b: target) - heading))
                }
                VStack(alignment: .leading, spacing: 0) {
                    if let bearing = here.magnetic(me, target) {
                        Text("\(angles.format(degrees: bearing)) mag").font(.system(size: 22, weight: .bold))
                    }
                    Text(Search.shared.distanceText(meters: UtmProjection.shared.distanceMeters(a: me, b: target)))
                        .font(.system(size: 17))
                }
            } else {
                Text("Waiting for GPS…").font(.system(size: 17))
            }
        }
        .toolPanel(p)
    }
}

/// The measure (F-19): distance and magnetic bearing from its start to the crosshair, and how far apart the
/// rings are, and where the map has relief the ground along the line (D-19): profile, climb and line of sight,
/// as Android's `MeasurePanel`.
struct MeasurePanel: View {
    let from: LatLon
    let to: LatLon
    let ringStep: Double
    let here: Here
    let theme: MapTheme
    let angles: AngleUnit

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(Search.shared.distanceText(meters: UtmProjection.shared.distanceMeters(a: from, b: to)))
                .font(.system(size: 22, weight: .bold))
            if let bearing = here.magnetic(from, to) { Text("\(angles.format(degrees: bearing)) mag").font(.system(size: 17)) }
            Text("Rings every \(Search.shared.distanceText(meters: ringStep))").font(.system(size: 17))
            // Read when the map stops moving, as on Android: the crosshair's place changes only then.
            if let ground = ReliefFiles.ground(from, to) {
                GroundProfile(ground: ground, theme: theme)
                Text("Up \(Int(ground.climb.up.rounded())) m · down \(Int(ground.climb.down.rounded())) m").font(.system(size: 17))
                Text(ground.sight.blockedAtMeters.map { "Hidden at \(Search.shared.distanceText(meters: $0.doubleValue))" } ?? "In sight")
                    .font(.system(size: 17, weight: .bold))
            }
        }
        .toolPanel(Palette.of(theme))
    }
}

/// The drawing panel (block L1), as Android's `DrawPanel`: short, so that in portrait the crosshair stays in sight
/// above it. One large *Add a point here*, then Undo, Colour and Done; what is drawn so far is measured on top.
struct DrawPanel: View {
    @ObservedObject var tools = Tools.shared
    let place: LatLon?
    let theme: MapTheme

    var body: some View {
        let p = Palette.of(theme)
        if let d = tools.draft {
            VStack(alignment: .leading, spacing: 0) {
                HStack {
                    Text(d.area ? "Area" : "Line").font(.system(size: 20, weight: .bold))
                    Spacer()
                    Button { tools.finish() } label: {
                        Text("✕").font(.system(size: 22)).frame(width: 54, height: 44).contentShape(Rectangle())
                    }
                    .accessibilityLabel("Close")
                }
                .padding(EdgeInsets(top: 6, leading: 14, bottom: 0, trailing: 8))
                Text(([String("\(d.points.count) points")]
                        + [d.area && d.surface > 0 ? DrawnKt.formatSurface(squareMeters: d.surface) : nil,
                           d.length > 0 ? Search.shared.distanceText(meters: d.length) : nil].compactMap { $0 })
                        .joined(separator: " · "))
                    .font(.system(size: 18)).padding(.horizontal, 14)
                if !d.enough {
                    Text(d.area ? "An area needs 3 points" : "A line needs 2 points").font(.system(size: 14)).opacity(0.7)
                        .padding(.horizontal, 14)
                }
                VStack(spacing: 8) {
                    key("Add a point here", p, height: 64) {
                        if let place { tools.draft?.points.append(place) }
                    }
                    HStack(spacing: 8) {
                        key("Undo", p, dim: d.points.isEmpty) { if !d.points.isEmpty { tools.draft?.points.removeLast() } }
                        key(d.colour, p, swatch: d.colour) { tools.draft?.colour = Tools.next(d.colour) }
                        key("Done", p, dim: !d.enough) { if d.enough { tools.finish() } }
                    }
                }
                .padding(10)
            }
            .foregroundStyle(p.ink)
            .monospacedDigit()
            .background(p.panel, in: RoundedRectangle(cornerRadius: 12))
        }
    }

    private func key(_ label: String, _ p: Palette, height: CGFloat = 54, dim: Bool = false, swatch: String? = nil,
                     _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 8) {
                // The colour itself, through the map's night colours, so that red night stays red.
                if let swatch { Circle().fill(Color(Grid.colour(DrawnKt.colourHex(colour: swatch), theme))).frame(width: 20, height: 20) }
                Text(label).font(.system(size: 18, weight: .bold)).lineLimit(1).opacity(dim ? 0.45 : 1)
            }
            .frame(maxWidth: .infinity, minHeight: height)
            .background(p.ink.opacity(0.12), in: RoundedRectangle(cornerRadius: 12))
            .contentShape(Rectangle())
        }
    }
}

/// Android's arrow: points up at 0°, turned clockwise.
struct Arrow: Shape {
    func path(in r: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: r.midX, y: r.minY))
        path.addLine(to: CGPoint(x: r.minX + r.width * 0.85, y: r.maxY))
        path.addLine(to: CGPoint(x: r.midX, y: r.minY + r.height * 0.75))
        path.addLine(to: CGPoint(x: r.minX + r.width * 0.15, y: r.maxY))
        path.closeSubpath()
        return path
    }
}

extension View {
    /// The dark panel of the readout, for the activity lines under it (D-76).
    func toolPanel(_ p: Palette) -> some View {
        monospacedDigit()
            .foregroundStyle(p.ink)
            .padding(EdgeInsets(top: 6, leading: 10, bottom: 6, trailing: 10))
            .background(p.panel, in: RoundedRectangle(cornerRadius: 12))
    }
}
