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
        /// F4: the point whose sector is set, and where it stands; `points` are then the edges set so far.
        var sectorOf: String?
        var stand: LatLon?
        var sector: Bool { sectorOf != nil }
        /// *Other side*: the sector is the side wider than a half turn (the core's `shortWay`).
        var wide = false
        /// The point being moved: it takes the place under the crosshair.
        var moveOf: String?
        var area: Bool { kind == Kinds.shared.AREA }
        var enough: Bool { points.count >= (sector ? 2 : Int(Shapes.shared.minPoints(kind: kind))) }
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
        return tr(kind == Kinds.shared.AREA ? "new_area_name" : "new_line_name", count)
    }

    /// Guides to `place`, or stops with `nil`; my position is turned on, asked the first time (Android's `navigateTo`).
    func guide(_ place: LatLon?, _ here: Here) {
        target = place
        guard place != nil, let map = here.map else { return }
        if [.denied, .restricted].contains(CLLocationManager().authorizationStatus) {
            here.show(tr("ios_location_off"))
        } else {
            Here.show(map) // MapLibre asks the first time, with the sentence of the Info.plist
        }
    }

    /// *Done*, or ✕: kept if it has enough points, otherwise there is nothing to keep.
    func finish() {
        guard let d = draft else { return }
        draft = nil
        guard d.moveOf == nil, d.enough else { return } // a sector half set is dropped, the point keeps the one it had
        if let id = d.sectorOf, let stand = d.stand {
            if let sector = PointSector.shared.of(stand: stand, first: d.points[0], second: d.points[1], wide: d.wide) { Self.keep(sector, on: id) }
        } else {
            save(d.kind, d.colour, d.points)
        }
    }

    // MARK: moving a point

    /// The map goes to the point; it then takes the place set under the crosshair.
    func startMove(_ id: String, _ from: LatLon, _ here: Here) {
        draft = Draft(kind: Kinds.shared.POI, moveOf: id)
        guard let map = here.map else { return }
        map.setCenter(CLLocationCoordinate2D(latitude: from.lat, longitude: from.lon), animated: false)
        here.update(map)
    }

    func move(to place: LatLon) {
        guard let id = draft?.moveOf, let o = Notebook.shared.object(id) else { return }
        draft = nil
        Notebook.shared.points.update(id: o.id, fields: [Fields.shared.LAT: "\(place.lat)", Fields.shared.LON: "\(place.lon)"])
    }

    // MARK: a sector from a point (F4, D-98), as Android's `DrawController`

    /// The map goes to the point; then its first edge is set at the crosshair, and its second at the range.
    func startSector(_ id: String, _ stand: LatLon, _ here: Here) {
        draft = Draft(kind: Kinds.shared.POI, sectorOf: id, stand: stand)
        guard let map = here.map else { return }
        map.setCenter(CLLocationCoordinate2D(latitude: stand.lat, longitude: stand.lon), animated: false)
        here.update(map)
    }

    /// *Set this edge*: a second edge that gives no sector (on the point, or on the first edge's bearing) is not taken.
    func setEdge(_ place: LatLon) {
        guard let d = draft, let stand = d.stand else { return }
        if d.points.count == 1, PointSector.shared.of(stand: stand, first: d.points[0], second: place) == nil { return }
        draft?.points.append(place)
        if draft?.enough == true { finish() }
    }

    /// *No sector*: the point's sector is removed.
    func removeSector() {
        guard let id = draft?.sectorOf else { return }
        draft = nil
        Self.keep(nil, on: id)
    }

    private static func keep(_ sector: Sector?, on id: String) {
        let notebook = Notebook.shared
        guard let o = notebook.object(id) else { return }
        notebook.points.update(id: o.id, fields: [Fields.shared.SECTOR: PointSector.shared.write(sector: sector)])
    }

    /// *Keep as a line*: the measure, from its start to the crosshair, becomes a line; the measure ends.
    func keepMeasure(to place: LatLon) -> String {
        guard let from = measureFrom else { return "" }
        guard UtmProjection.shared.distanceMeters(a: from, b: place) >= 1 else { return tr("draw_line_needs") }
        let name = save(Kinds.shared.LINE, Colours.shared.DEFAULT, [from, place])
        measureFrom = nil
        return tr("kept_as_line", name)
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
    /// Where the crosshair is, as the map last moved.
    private var crosshair: LatLon?

    static let rings = 4

    /// Under my points: the lines and areas, then the drawing.
    func addShapes(_ style: MLNStyle, _ theme: MapTheme) {
        self.theme = theme
        // My tracks (U4): on a white casing, the one being recorded solid, a saved one dotted, as Android's `addTracks`.
        let core = MapColours.shared
        let tracks = add(style, "ostie-tracks")
        style.addLayer(line("ostie-tracks-casing", tracks, core.WHITE, core.TRACK_CASING_WIDTH))
        let recording = line("ostie-tracks-layer", tracks, core.TRACK, core.TRACK_WIDTH)
        recording.predicate = NSPredicate(format: "recording == YES")
        style.addLayer(recording)
        let saved = line("ostie-tracks-saved", tracks, core.TRACK, core.TRACK_WIDTH, dashes: [core.TRACK_DOT, core.TRACK_DOT_GAP])
        saved.predicate = NSPredicate(format: "recording == NO")
        style.addLayer(saved)
        for id in ["ostie-shapes", "ostie-drawing"] {
            let source = add(style, id)
            let polygon = NSPredicate(format: "$geometryType == %@", "Polygon")
            let fill = MLNFillStyleLayer(identifier: "\(id)-fill", source: source)
            fill.fillColor = NSExpression(forKeyPath: "colour")
            fill.fillOpacity = NSExpression(forConstantValue: MapColours.shared.AREA_FILL)
            fill.predicate = polygon
            style.addLayer(fill)
            // A pale edge under a dark line, a dark one under a pale line: readable over the map.
            let halo = MLNLineStyleLayer(identifier: "\(id)-halo", source: source)
            halo.lineColor = NSExpression(forKeyPath: "halo")
            halo.lineWidth = NSExpression(forConstantValue: MapColours.shared.CASING_WIDTH)
            halo.lineOpacity = NSExpression(forConstantValue: MapColours.shared.CASING_OPACITY)
            style.addLayer(halo)
            let line = MLNLineStyleLayer(identifier: "\(id)-layer", source: source)
            line.lineColor = NSExpression(forKeyPath: "colour")
            line.lineWidth = NSExpression(forConstantValue: MapColours.shared.SHAPE_WIDTH)
            style.addLayer(line)
            // An area's name, inside it, in its colour.
            let names = MLNSymbolStyleLayer(identifier: "\(id)-names", source: source)
            names.text = NSExpression(forKeyPath: "name")
            names.textFontNames = NSExpression(forConstantValue: ["NotoSans-Regular"])
            names.textFontSize = NSExpression(forConstantValue: MapColours.shared.POINT_RING_TEXT_SIZE)
            names.textColor = NSExpression(forKeyPath: "colour")
            names.textHaloColor = NSExpression(forKeyPath: "halo")
            names.textHaloWidth = NSExpression(forConstantValue: MapColours.shared.GRID_NUMBER_HALO)
            names.predicate = polygon
            style.addLayer(names)
            let dots = MLNCircleStyleLayer(identifier: "\(id)-dots", source: source)
            dots.circleRadius = NSExpression(forConstantValue: MapColours.shared.DRAFT_DOT_RADIUS)
            dots.circleColor = NSExpression(forKeyPath: "colour")
            dots.circleStrokeWidth = NSExpression(forConstantValue: MapColours.shared.DOT_RING)
            dots.circleStrokeColor = NSExpression(forKeyPath: "halo")
            dots.predicate = NSPredicate(format: "$geometryType == %@", "Point")
            style.addLayer(dots)
        }
        addSectors(style)
        addPointRings(style)
    }

    /// The sectors kept on points and the one being set (F4), as Android's `addSectors`: a closed wedge, hatched inside,
    /// each hatch line and the outline on a white casing, so that red night keeps them.
    private func addSectors(_ style: MLNStyle) {
        let core = MapColours.shared
        let sectors = add(style, "ostie-sectors")
        style.setImage(Self.hatch(Grid.colour(core.SECTOR, theme), casing: Grid.colour(core.WHITE, theme)), forName: "ostie-hatch")
        let fill = MLNFillStyleLayer(identifier: "ostie-sectors-fill", source: sectors)
        fill.fillPattern = NSExpression(forConstantValue: "ostie-hatch")
        fill.predicate = NSPredicate(format: "$geometryType == %@", "Polygon")
        style.addLayer(fill)
        style.addLayer(line("ostie-sectors-casing", sectors, core.WHITE, core.SECTOR_CASING))
        style.addLayer(line("ostie-sectors-layer", sectors, core.SECTOR, core.SECTOR_WIDTH))
    }

    /// One tile of the hatching: a diagonal line that meets the next tile's, so that the lines run on unbroken.
    private static func hatch(_ colour: UIColor, casing: UIColor) -> UIImage {
        let s = CGFloat(MapColours.shared.SECTOR_HATCH)
        return UIGraphicsImageRenderer(size: CGSize(width: s, height: s)).image { c in
            for (ink, width) in [(casing, MapColours.shared.SECTOR_HATCH_CASING), (colour, MapColours.shared.SECTOR_HATCH_WIDTH)] {
                c.cgContext.setStrokeColor(ink.cgColor)
                c.cgContext.setLineWidth(CGFloat(width))
                // The corners too, so that the lines join across tiles.
                for (x0, y0, x1, y1) in [(0, s, s, 0), (-s / 2, s / 2, s / 2, -s / 2), (s / 2, s * 1.5, s * 1.5, s / 2)] {
                    c.cgContext.strokeLineSegments(between: [CGPoint(x: x0, y: y0), CGPoint(x: x1, y: y1)])
                }
            }
        }
    }

    private func drawSectors() {
        let notebook = Notebook.shared
        let draft = Tools.shared.draft
        func wedge(_ stand: LatLon, _ sector: Sector) -> MLNShape & MLNFeature {
            var c = PointSector.shared.outline(stand: stand, sector: sector, step: 2)
                .map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
            return MLNPolygonFeature(coordinates: &c, count: UInt(c.count))
        }
        var shapes: [MLNShape & MLNFeature] = notebook.session.state().objects.values.compactMap { o in
            // The point's own sector gives way to the one being set.
            guard o.kind == Kinds.shared.POI, !notebook.hidden.contains(o.id as! AnyHashable), "\(o.id)" != draft?.sectorOf,
                  let at = LibraryKt.placesOf(o: o).first,
                  let sector = PointSector.shared.read(value: o.fields[Fields.shared.SECTOR]) else { return nil }
            return wedge(at, sector)
        }
        // Being set: a line to the crosshair until the first edge, then the sector from that edge to the crosshair.
        if let draft, let stand = draft.stand, let aim = draft.points.count > 1 ? draft.points[1] : crosshair {
            if let first = draft.points.first {
                if let sector = PointSector.shared.of(stand: stand, first: first, second: aim, wide: draft.wide) { shapes.append(wedge(stand, sector)) }
            } else {
                var c = [stand, aim].map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
                shapes.append(MLNPolylineFeature(coordinates: &c, count: 2))
            }
        }
        sources["ostie-sectors"]?.shape = MLNShapeCollectionFeature(shapes: shapes)
    }

    /// The rings kept on points (F3), as Android's `addPointRings`: a white casing, the short-dashed ring, its distance
    /// written at its top. The short dashes and the figures tell it from the measure's long-dashed rings.
    private func addPointRings(_ style: MLNStyle) {
        let core = MapColours.shared
        let rings = add(style, "ostie-point-rings")
        style.addLayer(line("ostie-point-rings-casing", rings, core.WHITE, core.POINT_RING_CASING))
        style.addLayer(line("ostie-point-rings-layer", rings, core.POINT_RING, core.POINT_RING_WIDTH,
                            dashes: [core.POINT_RING_DASH, core.POINT_RING_GAP]))
        let labels = MLNSymbolStyleLayer(identifier: "ostie-point-rings-labels", source: add(style, "ostie-point-ring-labels"))
        labels.text = NSExpression(forKeyPath: "label")
        labels.textFontNames = NSExpression(forConstantValue: ["NotoSans-Regular"]) // the only font shipped
        labels.textFontSize = NSExpression(forConstantValue: core.POINT_RING_TEXT_SIZE)
        labels.textColor = NSExpression(forConstantValue: Grid.colour(core.POINT_RING, theme))
        labels.textHaloColor = NSExpression(forConstantValue: Grid.colour(core.WHITE, theme))
        labels.textHaloWidth = NSExpression(forConstantValue: core.GRID_NUMBER_HALO)
        labels.textAnchor = NSExpression(forConstantValue: "bottom")
        labels.textAllowsOverlap = NSExpression(forConstantValue: true)
        style.addLayer(labels)
    }

    private func drawPointRings() {
        var lines: [[LatLon]] = []
        var labels: [MLNPointFeature] = []
        let notebook = Notebook.shared
        for o in notebook.session.state().objects.values where o.kind == Kinds.shared.POI && !notebook.hidden.contains(o.id as! AnyHashable) {
            guard let centre = LibraryKt.placesOf(o: o).first else { continue }
            for r in PointRings.shared.read(value: o.fields[Fields.shared.RINGS]) {
                lines.append(RangeRings.shared.ring(center: centre, meters: r.doubleValue, points: 72))
                let top = UtmProjection.shared.destination(from: centre, degrees: 0, meters: r.doubleValue)
                let label = MLNPointFeature()
                label.coordinate = CLLocationCoordinate2D(latitude: top.lat, longitude: top.lon)
                label.attributes = ["label": PointRings.shared.text(rings: [r])]
                labels.append(label)
            }
        }
        sources["ostie-point-rings"]?.shape = polylines(lines)
        sources["ostie-point-ring-labels"]?.shape = MLNShapeCollectionFeature(shapes: labels)
    }

    /// Over my points: the measure, the frame of *Keep the map*, then the target of *Go there* (U4, as Android's
    /// `addMeasure` and `addTarget`).
    func addMarks(_ style: MLNStyle) {
        let core = MapColours.shared
        // The measure in black on a white casing, which leaves magenta to the grid; its rings long-dashed, no numbers.
        let rings = add(style, "ostie-rings")
        style.addLayer(line("ostie-rings-casing", rings, core.WHITE, core.MEASURE_RING_CASING))
        style.addLayer(line("ostie-rings-layer", rings, core.MEASURE, core.MEASURE_RING_WIDTH,
                            dashes: [core.MEASURE_RING_DASH, core.MEASURE_RING_GAP]))
        let measure = add(style, "ostie-measure")
        style.addLayer(line("ostie-measure-casing", measure, core.WHITE, core.MEASURE_CASING_WIDTH))
        style.addLayer(line("ostie-measure-layer", measure, core.MEASURE, core.MEASURE_WIDTH))
        style.addLayer(line("ostie-keep-layer", add(style, "ostie-keep"), core.FRAME, core.FRAME_WIDTH,
                            dashes: [core.FRAME_DASH, core.FRAME_GAP]))
        // A ring, not a disc: told by its shape from a point and from my position.
        let target = add(style, "ostie-target")
        for (id, colour, width) in [("ostie-target-casing", core.WHITE, core.TARGET_CASING),
                                    ("ostie-target-layer", core.TARGET, core.TARGET_RING)] {
            let ring = MLNCircleStyleLayer(identifier: id, source: target)
            ring.circleRadius = NSExpression(forConstantValue: core.TARGET_RADIUS)
            ring.circleOpacity = NSExpression(forConstantValue: 0)
            ring.circleStrokeWidth = NSExpression(forConstantValue: width)
            ring.circleStrokeColor = NSExpression(forConstantValue: Grid.colour(colour, theme))
            style.addLayer(ring)
        }
    }

    /// A line of one colour, round at its ends and its joins; `dashes` in widths of the line.
    private func line(_ id: String, _ source: MLNShapeSource, _ colour: String, _ width: Float, dashes: [Float]? = nil) -> MLNLineStyleLayer {
        let layer = MLNLineStyleLayer(identifier: id, source: source)
        layer.lineColor = NSExpression(forConstantValue: Grid.colour(colour, theme))
        layer.lineWidth = NSExpression(forConstantValue: width)
        layer.lineJoin = NSExpression(forConstantValue: "round")
        if let dashes { layer.lineDashPattern = NSExpression(forConstantValue: dashes) }
        // Round caps would close the gaps of long dashes; the dots of a saved track are made of them.
        if dashes == nil || dashes?.first ?? 1 < 1 { layer.lineCap = NSExpression(forConstantValue: "round") }
        return layer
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
            shape(LibraryKt.placesOf(o: $0), area: $0.kind == Kinds.shared.AREA, colour: Colours.shared.from(code: $0.fields[Fields.shared.COLOUR]),
                  name: $0.name)
        })
        var draft: [MLNShape & MLNFeature] = []
        if let d = tools.draft {
            // A sector's edges are dots only; the sector itself is drawn by `drawSectors`.
            if !d.sector, let s = shape(d.points, area: d.area, colour: d.colour) { draft.append(s) }
            // A dot on each point, so that the first one shows too.
            for p in d.points {
                let dot = MLNPointFeature()
                dot.coordinate = CLLocationCoordinate2D(latitude: p.lat, longitude: p.lon)
                dot.attributes = ["colour": ink(DrawnKt.colourHex(colour: d.colour)), "halo": ink(MapColours.shared.WHITE)]
                draft.append(dot)
            }
        }
        sources["ostie-drawing"]?.shape = MLNShapeCollectionFeature(shapes: draft)
        sources["ostie-tracks"]?.shape = MLNShapeCollectionFeature(shapes: Track.shared.lines(hidden: notebook.hidden).map { track in
            var c = track.line.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
            let feature = MLNPolylineFeature(coordinates: &c, count: UInt(c.count))
            feature.attributes = ["recording": track.recording]
            return feature
        })
        let target = tools.target.map { t -> MLNPointFeature in
            let dot = MLNPointFeature()
            dot.coordinate = CLLocationCoordinate2D(latitude: t.lat, longitude: t.lon)
            return dot
        }
        sources["ostie-target"]?.shape = MLNShapeCollectionFeature(shapes: target.map { [$0] } ?? [])
        drawSectors()
        drawPointRings()
    }

    /// The line from the measure's start to the crosshair, and range rings around the start: as the map moves.
    func drawMeasure(_ view: MLNMapView) {
        crosshair = Here.latLon(view.centerCoordinate)
        if Tools.shared.draft?.sector == true { drawSectors() }
        sources["ostie-keep"]?.shape = Tools.shared.keepFrame.map { a in
            let sw = a.southWest, ne = a.northEast
            var c = [sw, LatLon(lat: sw.lat, lon: ne.lon), ne, LatLon(lat: ne.lat, lon: sw.lon), sw]
                .map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
            return MLNPolylineFeature(coordinates: &c, count: UInt(c.count))
        }
        guard let from = Tools.shared.measureFrom else {
            sources["ostie-measure"]?.shape = nil
            sources["ostie-rings"]?.shape = nil
            return
        }
        let to = Here.latLon(view.centerCoordinate)
        let step = Self.ringStep(view)
        sources["ostie-rings"]?.shape = polylines((1 ... Self.rings).map { RangeRings.shared.ring(center: from, meters: Double($0) * step, points: 72) })
        sources["ostie-measure"]?.shape = polylines([[from, to]])
    }

    private func polylines(_ lines: [[LatLon]]) -> MLNShapeCollectionFeature {
        MLNShapeCollectionFeature(shapes: lines.map { line in
            var c = line.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
            return MLNPolylineFeature(coordinates: &c, count: UInt(c.count))
        })
    }

    /// Round distances, close enough that two rings at least fit on the screen (Android's `updateMeasure`).
    static func ringStep(_ view: MLNMapView) -> Double {
        let seen = view.visibleCoordinateBounds
        return RangeRings.shared.step(meters: (seen.ne.latitude - seen.sw.latitude) * 111_320 / 4)
    }

    private func shape(_ points: [LatLon], area: Bool, colour: String, name: String? = nil) -> (MLNShape & MLNFeature)? {
        var c = points.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
        let feature: MLNShape & MLNFeature
        if area, c.count >= 3 {
            feature = MLNPolygonFeature(coordinates: &c, count: UInt(c.count))
        } else if c.count >= 2 {
            feature = MLNPolylineFeature(coordinates: &c, count: UInt(c.count))
        } else {
            return nil
        }
        let dark = MapColours.shared.WHITE_CASING.contains(colour)
        feature.attributes = ["colour": ink(DrawnKt.colourHex(colour: colour)), "halo": ink(dark ? MapColours.shared.WHITE : MapColours.shared.BLACK)]
        if area, let name { feature.attributes["name"] = name }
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
                        Text(tr("magnetic_bearing", angles.format(degrees: bearing))).font(.system(size: Look.figure, weight: .bold))
                    }
                    Text(Search.shared.distanceText(meters: UtmProjection.shared.distanceMeters(a: me, b: target)))
                        .font(.system(size: Look.readout))
                    if let walk = ReliefFiles.walk([me, target]) { Text(tr("walk", walk)).font(.system(size: Look.readout)) }
                }
            } else {
                Text(tr("waiting_gps")).font(.system(size: Look.readout))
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
                .font(.system(size: Look.figure, weight: .bold))
            if let bearing = here.magnetic(from, to) { Text(tr("magnetic_bearing", angles.format(degrees: bearing))).font(.system(size: Look.readout)) }
            Text(tr("rings_every", Search.shared.distanceText(meters: ringStep))).font(.system(size: Look.readout))
            // Read when the map stops moving, as on Android: the crosshair's place changes only then.
            if let ground = ReliefFiles.ground(from, to) {
                GroundProfile(ground: ground, theme: theme)
                Text(tr("climb", Int(ground.climb.up.rounded()), Int(ground.climb.down.rounded()))).font(.system(size: Look.readout))
                if let walk = ReliefFiles.walk([from, to]) { Text(tr("walk", walk)).font(.system(size: Look.readout)) }
                Text(ground.sight.blockedAtMeters.map { tr("sight_blocked", Search.shared.distanceText(meters: $0.doubleValue)) } ?? tr("sight_clear"))
                    .font(.system(size: Look.readout, weight: .bold))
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
    let here: Here
    let angles: AngleUnit

    var body: some View {
        let p = Palette.of(theme)
        if let d = tools.draft {
            VStack(alignment: .leading, spacing: 0) {
                HStack {
                    panelTitle(d.moveOf != nil ? tr("move_point") : d.sector ? tr("sector") : d.area ? tr("wheel_area") : tr("wheel_line"))
                    Spacer()
                    Button { tools.finish() } label: {
                        Text("✕").font(.system(size: Look.text, weight: .bold)).frame(width: Look.header, height: Look.header).contentShape(Rectangle())
                    }
                    .accessibilityLabel(tr("close"))
                }
                .padding(EdgeInsets(top: 6, leading: 14, bottom: 0, trailing: 8))
                if d.moveOf != nil {
                    moveSteps(p)
                } else if d.sector {
                    sectorSteps(d, p)
                } else {
                    // How many points, then what it measures with each value named (audit 7).
                    Text([trN("n_points", d.points.count),
                          measures(d.area && d.surface > 0 ? DrawnKt.formatSurface(squareMeters: d.surface) : nil,
                                   d.length > 0 ? Search.shared.distanceText(meters: d.length) : nil)]
                        .compactMap { $0 }.joined(separator: "\n"))
                        .font(.system(size: Look.text)).padding(.horizontal, Look.padding)
                    if !d.enough {
                        Text(d.area ? tr("draw_area_needs") : tr("draw_line_needs")).font(.system(size: Look.small)).foregroundStyle(p.muted)
                            .padding(.horizontal, Look.padding)
                    }
                    VStack(spacing: 8) {
                        key(tr("draw_add"), p, height: Look.drawMainKey, main: true) {
                            if let place { tools.draft?.points.append(place) }
                        }
                        HStack(spacing: 8) {
                            key(tr("draw_undo"), p, dim: d.points.isEmpty) { if !d.points.isEmpty { tools.draft?.points.removeLast() } }
                            key(tr("colour_\(d.colour)"), p, swatch: d.colour) { tools.draft?.colour = Tools.next(d.colour) }
                            key(tr("draw_done"), p, dim: !d.enough) { if d.enough { tools.finish() } }
                        }
                    }
                    .padding(10)
                }
            }
            .foregroundStyle(p.ink)
            .monospacedDigit()
            .background(p.panel, in: RoundedRectangle(cornerRadius: Look.corner))
        }
    }

    @ViewBuilder private func moveSteps(_ p: Palette) -> some View {
        Text(tr("move_point_step")).font(.system(size: Look.text)).fixedSize(horizontal: false, vertical: true)
            .padding(EdgeInsets(top: 6, leading: Look.padding, bottom: 0, trailing: Look.padding))
        VStack(spacing: 8) {
            key(tr("move_point_here"), p, height: Look.drawMainKey, main: true) { if let place { tools.move(to: place) } }
            cancel(p)
        }
        .padding(10)
    }

    /// F4: which edge comes next, where the crosshair is from the point, and, said plainly where the sector is set, that
    /// it is a drawing and nothing more (ADR 0009, section 3), as Android's `SectorSteps`.
    @ViewBuilder private func sectorSteps(_ d: Tools.Draft, _ p: Palette) -> some View {
        Group {
            Text(d.points.isEmpty ? tr("sector_first_edge") : tr("sector_second_edge"))
            // On the point itself a bearing means nothing; without the compass there is no magnetic one.
            if let stand = d.stand, let place, case let meters = UtmProjection.shared.distanceMeters(a: stand, b: place), meters >= 1 {
                let far = Search.shared.distanceText(meters: meters)
                Text(here.magnetic(stand, place).map { tr("sector_aim", far, angles.format(degrees: ($0 + 360).truncatingRemainder(dividingBy: 360))) }
                    ?? tr("ios_sector_aim_no_bearing", far))
            }
            Text(tr("sector_not_safety")).bold()
        }
        .font(.system(size: Look.text)).fixedSize(horizontal: false, vertical: true)
        .padding(EdgeInsets(top: 6, leading: Look.padding, bottom: 0, trailing: Look.padding))
        VStack(spacing: 8) {
            HStack(spacing: 8) {
                key(tr("sector_set_edge"), p, height: Look.drawMainKey, main: true) { if let place { tools.setEdge(place) } }
                // Before the second edge only: setting it keeps the side shown and closes the panel.
                key(tr("sector_flip"), p, height: Look.drawMainKey) { tools.draft?.wide.toggle() }
            }
            // Three to a line where the words fit; else the last alone, rather than shrunk or cut.
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 8) { undo(d, p); noSector(p); cancel(p) }
                VStack(spacing: 8) {
                    HStack(spacing: 8) { undo(d, p); noSector(p) }
                    cancel(p)
                }
            }
        }
        .padding(10)
    }

    private func undo(_ d: Tools.Draft, _ p: Palette) -> some View {
        key(tr("draw_undo"), p, dim: d.points.isEmpty) { if !d.points.isEmpty { tools.draft?.points.removeLast() } }
    }

    private func noSector(_ p: Palette) -> some View { key(tr("sector_none"), p) { tools.removeSector() } }

    private func cancel(_ p: Palette) -> some View { key(tr("sector_cancel"), p) { tools.finish() } }

    private func key(_ label: String, _ p: Palette, height: CGFloat = Look.drawKey, dim: Bool = false, swatch: String? = nil, main: Bool = false,
                     _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 8) {
                // The colour itself, through the map's night colours, so that red night stays red.
                if let swatch { Circle().fill(Color(Grid.screenColour(DrawnKt.colourHex(colour: swatch), theme))).frame(width: 20, height: 20) }
                Text(label).font(.system(size: Look.text, weight: .bold)).lineLimit(1).fixedSize().padding(.horizontal, 6).foregroundStyle(main ? p.accentInk : p.ink)
            }
            .frame(maxWidth: .infinity, minHeight: height)
            .background(main ? p.accent : p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
            .contentShape(Rectangle())
            // What cannot act now is drawn whole at 35 % (audit 2).
            .opacity(dim ? Double(Design.shared.DISABLED_ALPHA) : 1)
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
            .background(p.panel, in: RoundedRectangle(cornerRadius: Look.corner))
    }
}
