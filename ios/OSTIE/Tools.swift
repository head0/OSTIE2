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
    /// The point under the crosshair when the measure started: offered, never taken, as a tie (D-111).
    @Published var measureTie: MapObject?
    /// The line or area being drawn: nothing is stored before *Done*.
    @Published var draft: Draft?
    /// The frame of the area about to be cut out of a source, while the cut screen shows how much it is (F-25).
    @Published var keepFrame: TileArea?

    /// F9: the point chosen near the crosshair and, if none, the side. Apart from `draft`: it changes as the map moves, and
    /// a change of `draft` draws every layer again.
    struct EditAim: Equatable {
        var chosen: Int?
        var side: Int?
    }

    @Published var aim = EditAim()
    private weak var editHere: Here?
    private var figures: (edit: LineEdit, points: [LatLon], length: Double, surface: Double)?

    /// What the panel and the map need of an edit, worked out once per change of it, not at each move of the map: a long line
    /// would otherwise be sent across to the core and back at every frame.
    func figures(_ e: LineEdit) -> (points: [LatLon], length: Double, surface: Double) {
        if let f = figures, f.edit === e { return (f.points, f.length, f.surface) }
        let points = e.points
        let f = (edit: e, points: points, length: Shapes.shared.length(points: points, closed: e.area), surface: Shapes.shared.surface(points: points))
        figures = f
        return (f.points, f.length, f.surface)
    }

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
        /// F9: the line or area whose points are edited, and the edit so far (`LineEdit`); nothing is written before *Done*.
        var edit: LineEdit?
        var editObject: MapObject?
        /// F5: a mission's itinerary is drawn or edited: the panel's title and the new line's name, then what follows with the
        /// id of the line (`nil`: nothing was kept).
        var title: String?
        var name: String?
        var then: ((String?) -> Void)?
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

    /// *Done*, or ✕: kept if it has enough points, otherwise there is nothing to keep. Leaving an edit keeps the shape as it was.
    func finish() {
        guard let d = draft else { return }
        if d.edit != nil { return leaveEdit() }
        draft = nil
        guard d.moveOf == nil, d.enough else { // a sector half set is dropped
            d.then?(nil)
            return
        }
        if let id = d.sectorOf, let stand = d.stand {
            if let sector = PointSector.shared.of(stand: stand, first: d.points[0], second: d.points[1], wide: d.wide) { Self.keep(sector, on: id) }
        } else {
            let saved = save(d.kind, d.colour, d.points, name: d.name)
            d.then?("\(saved.id)")
        }
    }

    // MARK: editing the points of a line or an area (F9, D-109), the logic is the core's `LineEdit`

    /// The map goes to the shape; its points are then changed at the crosshair. A recorded track is not offered.
    func startEdit(_ o: MapObject, _ here: Here, then: ((String?) -> Void)? = nil) {
        guard let e = LineEdit.companion.of(o: o) else { return }
        draft = Draft(kind: o.kind, colour: Colours.shared.from(code: o.fields[Fields.shared.COLOUR]), edit: e, editObject: o, then: then)
        aim = EditAim()
        editHere = here
        frame(figures(e).points, here)
        // The panel narrows the map once it is drawn: frame the shape again in what is left of it.
        let id = "\(o.id)"
        for delay in [0.4, 1.0] {
            DispatchQueue.main.asyncAfter(deadline: .now() + delay) { [weak self] in
                if let d = self?.draft, d.edit != nil, d.editObject.map({ "\($0.id)" }) == id { self?.frame(self?.figures(d.edit ?? e).points ?? [], here, aimAfter: false) }
            }
        }
    }

    private func frame(_ points: [LatLon], _ here: Here, aimAfter: Bool = true) {
        guard let map = here.map, let first = points.first else { return }
        if points.count > 1 {
            var c = points.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
            map.setVisibleCoordinates(&c, count: UInt(c.count), edgePadding: UIEdgeInsets(top: 48, left: 48, bottom: 48, right: 48), animated: false)
        } else {
            map.setCenter(CLLocationCoordinate2D(latitude: first.lat, longitude: first.lon), animated: false)
        }
        here.update(map)
        _ = aimEdit(map)
    }

    /// The point near the crosshair, else the side, within 24 points of it on the screen (half a finger) turned into metres.
    /// Called as the map moves: no write, no relief, and `aim` is set only when it changes. True if it did.
    private var lastScan = 0.0
    private var pendingAim: DispatchWorkItem?
    @discardableResult func aimEdit(_ view: MLNMapView) -> Bool {
        guard let e = draft?.edit else { return false }
        // The map's callbacks come many times a frame: look at most every 50 ms, and once more when it has settled.
        let now = CACurrentMediaTime()
        if now - lastScan < 0.05 {
            pendingAim?.cancel()
            let work = DispatchWorkItem { [weak self, weak view] in if let view { self?.lastScan = 0; self?.aimEdit(view) } }
            pendingAim = work
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.06, execute: work)
            return false
        }
        lastScan = now
        let centre = view.convert(view.centerCoordinate, toPointTo: view)
        let beside = view.convert(CGPoint(x: centre.x + 24, y: centre.y), toCoordinateFrom: view)
        let at = Here.latLon(view.centerCoordinate)
        let reach = UtmProjection.shared.distanceMeters(a: at, b: Here.latLon(beside))
        let chosen = e.held.map { Int(truncating: $0) } ?? e.pointNear(at: at, reach: reach).map { Int(truncating: $0) }
        let side = chosen == nil ? e.sideNear(at: at, reach: reach).map { Int(truncating: $0) } : nil
        let next = EditAim(chosen: chosen, side: side)
        guard next != aim else { return false }
        aim = next
        return true
    }

    private func set(_ e: LineEdit, _ here: Here) {
        draft?.edit = e
        if let map = here.map { aimEdit(map) }
    }

    /// The big key: puts the point held; else takes the point chosen; else adds one on the side under the crosshair; else a
    /// line goes on from its end.
    func editMain(_ here: Here) {
        guard let e = draft?.edit, let at = here.place else { return }
        if e.held != nil {
            set(e.put(at: at), here)
        } else if let i = aim.chosen {
            set(e.take(i: Int32(i), at: at), here)
        } else if let side = aim.side {
            set(e.insert(side: Int32(side), at: at), here)
        } else if e.canAppend {
            set(e.append(at: at), here)
        } else {
            here.show(tr("edit_aim"))
        }
    }

    func editDelete(_ here: Here) {
        guard let e = draft?.edit else { return }
        guard let i = aim.chosen, e.held == nil else { return here.show(tr("edit_aim_point")) }
        if let next = e.delete(i: Int32(i)) { set(next, here) } else { here.show(tr(e.area ? "edit_area_keeps" : "edit_line_keeps")) }
    }

    func editUndo(_ here: Here) {
        if let e = draft?.edit { set(e.undo(), here) }
    }

    /// *Done*: what the screen shows is kept, a point still held at the crosshair; nothing is written if nothing changed.
    func editDone(_ here: Here) {
        guard let d = draft, let e = d.edit, let o = d.editObject else { return }
        draft = nil
        aim = EditAim()
        let kept = e.kept(crosshair: here.place)
        if kept.changed {
            kept.save(session: Notebook.shared.session, id: o.id)
            Notebook.shared.save()
        }
        d.then?("\(o.id)")
    }

    /// The cross: the shape stays as it was, and says so when something was changed.
    private func leaveEdit() {
        guard let d = draft, let e = d.edit else { return }
        draft = nil
        aim = EditAim()
        if e.kept(crosshair: editHere?.place).changed { editHere?.show(tr("edit_not_kept")) }
        d.then?(d.editObject.map { "\($0.id)" })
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
        let name = save(Kinds.shared.LINE, Colours.shared.DEFAULT, [from, place]).name
        measureFrom = nil
        measureTie = nil
        return tr("kept_as_line", name)
    }

    /// Starts measuring from the crosshair, or ends the measure without keeping it (Android's `toggleMeasure`).
    func toggleMeasure(_ here: Here) {
        guard measureFrom == nil else {
            measureFrom = nil
            measureTie = nil
            return
        }
        guard let place = here.place else { return }
        measureFrom = place
        measureTie = here.map.flatMap(Notebook.shared.pointUnder)
    }

    /// *Place the measure* (F8): it stays on the map with its circles and the running one ends, so that a new one can start
    /// at once. From the start to the crosshair, or circles only round the start when they are the same place. With `tie`,
    /// its start is the point it started on. The logic is the core's `PlacedMeasures`.
    func placeMeasure(_ here: Here, tie: Bool = false) {
        guard let from = measureFrom else { return here.show(tr("measure_first")) }
        guard let map = here.map else { return }
        let notebook = Notebook.shared
        let to = here.place
        let long = to.map { UtmProjection.shared.distanceMeters(a: from, b: $0) >= 1 } ?? false
        let name = tr("placed_measure_name", PlacedMeasures.shared.nextNumber(objects: Array(notebook.session.state().objects.values)))
        let id = PlacedMeasures.shared.place(session: notebook.session, from: from, to: long ? to : nil,
                                             rings: PlacedMeasures.shared.autoCircles(step: ToolLayers.ringStep(map)), name: name)
        if tie, let point = measureTie { PlacedMeasures.shared.tie(session: notebook.session, id: id, point: point.id) }
        notebook.save()
        toggleMeasure(here)
        here.show(tr("measure_placed", name))
    }

    @discardableResult private func save(_ kind: String, _ colour: String, _ points: [LatLon], name: String? = nil) -> (name: String, id: Any) {
        let notebook = Notebook.shared
        let name = name ?? Self.newName(kind)
        let id = Shapes.shared.save(session: notebook.session, kind: kind, name: name, colour: colour, points: points)
        notebook.save()
        return (name, id)
    }

    /// F5: a line drawn at the crosshair for a mission; the panel says what it draws, the line is named after the mission.
    func startDraw(kind: String, title: String, name: String, _ then: @escaping (String?) -> Void) {
        draft = Draft(kind: kind, title: title, name: name, then: then)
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
        for id in ["ostie-shapes", "ostie-drawing", "ostie-edit-live"] {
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
            // F6: the itinerary being followed is drawn thicker.
            func width(_ followed: Float, _ plain: Float) -> NSExpression {
                NSExpression(forConditional: NSPredicate(format: "followed == YES"), trueExpression: NSExpression(forConstantValue: followed),
                             falseExpression: NSExpression(forConstantValue: plain))
            }
            let thick = MapColours.shared.FOLLOWED_WIDTH - MapColours.shared.SHAPE_WIDTH
            halo.lineWidth = width(MapColours.shared.CASING_WIDTH + thick, MapColours.shared.CASING_WIDTH)
            halo.lineOpacity = NSExpression(forConstantValue: MapColours.shared.CASING_OPACITY)
            style.addLayer(halo)
            let line = MLNLineStyleLayer(identifier: "\(id)-layer", source: source)
            line.lineColor = NSExpression(forKeyPath: "colour")
            line.lineWidth = width(MapColours.shared.FOLLOWED_WIDTH, MapColours.shared.SHAPE_WIDTH)
            // F5: a line that is an itinerary is drawn after its kind: the main solid, an alternative in dashes, a return in dash
            // and dot (one layer per kind: the dashes of a layer cannot change from one feature to the next).
            if id == "ostie-shapes" { line.predicate = NSPredicate(format: "way != 'alt' AND way != 'return'") }
            style.addLayer(line)
            if id == "ostie-shapes" {
                let core = MapColours.shared
                for (kind, dashes) in [("alt", [core.WAY_DASH, core.WAY_GAP]), ("return", [core.WAY_DASH, core.WAY_GAP, core.WAY_DOT, core.WAY_GAP])] {
                    let way = MLNLineStyleLayer(identifier: "\(id)-\(kind)", source: source)
                    way.lineColor = NSExpression(forKeyPath: "colour")
                    way.lineWidth = width(core.FOLLOWED_WIDTH, core.SHAPE_WIDTH)
                    way.lineDashPattern = NSExpression(forConstantValue: dashes)
                    way.predicate = NSPredicate(format: "way == %@", kind)
                    style.addLayer(way)
                }
            }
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
            // F9: the point chosen when editing, a wide ring round its dot in the shape's colour over a white casing; told by its shape.
            for (ring, colour, width) in [("\(id)-chosen-casing", "halo", MapColours.shared.EDIT_CHOSEN_RING + 2 * MapColours.shared.DOT_RING),
                                          ("\(id)-chosen", "colour", MapColours.shared.EDIT_CHOSEN_RING)] where id == "ostie-edit-live" {
                let chosen = MLNCircleStyleLayer(identifier: ring, source: source)
                chosen.circleRadius = NSExpression(forConstantValue: MapColours.shared.EDIT_CHOSEN_RADIUS)
                chosen.circleOpacity = NSExpression(forConstantValue: 0)
                chosen.circleStrokeWidth = NSExpression(forConstantValue: width)
                chosen.circleStrokeColor = NSExpression(forKeyPath: colour)
                chosen.predicate = NSPredicate(format: "chosen == YES")
                style.addLayer(chosen)
            }
        }
        addSectors(style)
        addPointRings(style)
        // F6: the dashed red line from me to the way when off it.
        let guide = add(style, "ostie-follow")
        style.addLayer(line("ostie-follow-layer", guide, MapColours.shared.FOLLOW_GUIDE, MapColours.shared.FOLLOW_GUIDE_WIDTH,
                            dashes: [MapColours.shared.WAY_DASH, MapColours.shared.WAY_GAP]))
        addPlaced(style)
    }

    /// The measures placed on the map (F8), as Android's `addPlacedMeasures`: under the points, over the rings. Dark teal on a
    /// white casing; the line solid with a dot at its start, the circles dashed at a medium length, each distance written at
    /// the top of its circle and the length of the line at its middle, so that red night tells it by shape and numbers.
    private func addPlaced(_ style: MLNStyle) {
        let core = MapColours.shared
        let source = add(style, "ostie-placed")
        func only(_ layer: MLNLineStyleLayer, _ part: String) { layer.predicate = NSPredicate(format: "part == %@", part) }
        let ringCasing = line("ostie-placed-ring-casing", source, core.WHITE, core.PLACED_RING_CASING)
        only(ringCasing, "ring")
        style.addLayer(ringCasing)
        let ring = line("ostie-placed-ring", source, core.PLACED, core.PLACED_RING_WIDTH, dashes: [core.PLACED_RING_DASH, core.PLACED_RING_GAP])
        only(ring, "ring")
        style.addLayer(ring)
        let lineCasing = line("ostie-placed-line-casing", source, core.WHITE, core.PLACED_CASING_WIDTH)
        only(lineCasing, "line")
        style.addLayer(lineCasing)
        let solid = line("ostie-placed-line", source, core.PLACED, core.PLACED_WIDTH)
        only(solid, "line")
        style.addLayer(solid)
        for (id, colour, width) in [("ostie-placed-dot-casing", core.WHITE, core.PLACED_DOT_RADIUS + core.PLACED_DOT_RING),
                                    ("ostie-placed-dot", core.PLACED, core.PLACED_DOT_RADIUS)] {
            let dot = MLNCircleStyleLayer(identifier: id, source: source)
            dot.circleRadius = NSExpression(forConstantValue: width)
            dot.circleColor = NSExpression(forConstantValue: Grid.colour(colour, theme))
            dot.predicate = NSPredicate(format: "part == %@", "dot")
            style.addLayer(dot)
        }
        let labels = MLNSymbolStyleLayer(identifier: "ostie-placed-labels", source: source)
        labels.text = NSExpression(forKeyPath: "label")
        labels.textFontNames = NSExpression(forConstantValue: ["NotoSans-Regular"])
        labels.textFontSize = NSExpression(forConstantValue: core.POINT_RING_TEXT_SIZE)
        labels.textColor = NSExpression(forConstantValue: Grid.colour(core.PLACED, theme))
        labels.textHaloColor = NSExpression(forConstantValue: Grid.colour(core.WHITE, theme))
        labels.textHaloWidth = NSExpression(forConstantValue: core.GRID_NUMBER_HALO)
        labels.textAnchor = NSExpression(forConstantValue: "bottom")
        labels.textAllowsOverlap = NSExpression(forConstantValue: true)
        labels.predicate = NSPredicate(format: "part == %@", "label")
        style.addLayer(labels)
    }

    /// Every placed measure whose eye is open: its dot, its line, its circles, their distances. A tied one starts where its
    /// point is now (`places` follows the tie), so this is drawn again at each change of the session.
    private func drawPlaced() {
        let notebook = Notebook.shared
        var shapes: [MLNShape & MLNFeature] = []
        func feature(_ shape: MLNShape & MLNFeature, _ part: String, _ label: String? = nil) {
            shape.attributes = ["part": part]
            if let label { shape.attributes["label"] = label }
            shapes.append(shape)
        }
        func point(_ at: LatLon) -> MLNPointFeature {
            let p = MLNPointFeature()
            p.coordinate = CLLocationCoordinate2D(latitude: at.lat, longitude: at.lon)
            return p
        }
        func polyline(_ line: [LatLon]) -> MLNPolylineFeature {
            var c = line.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
            return MLNPolylineFeature(coordinates: &c, count: UInt(c.count))
        }
        for o in notebook.session.state().objects.values where o.kind == Kinds.shared.MEASURE && !notebook.hidden.contains(o.id as! AnyHashable) {
            let places = notebook.places(o)
            guard let from = places.first else { continue }
            feature(point(from), "dot")
            if let to = PlacedMeasures.shared.end(o: o) {
                feature(polyline([from, to]), "line")
                feature(point(LatLon(lat: (from.lat + to.lat) / 2, lon: (from.lon + to.lon) / 2)), "label",
                        Search.shared.distanceText(meters: UtmProjection.shared.distanceMeters(a: from, b: to)))
            }
            for r in PlacedMeasures.shared.rings(o: o) {
                feature(polyline(RangeRings.shared.ring(center: from, meters: r.doubleValue, points: 72)), "ring")
                let top = UtmProjection.shared.destination(from: from, degrees: 0, meters: r.doubleValue)
                feature(point(top), "label", PointRings.shared.text(rings: [r]))
            }
        }
        sources["ostie-placed"]?.shape = MLNShapeCollectionFeature(shapes: shapes)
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
                  let at = Notebook.shared.places(o).first,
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
            guard let centre = Notebook.shared.places(o).first else { continue }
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

    /// The kind each line has in the missions (`main`, `alt`, `return`); a line that is a main somewhere is drawn as a main.
    private static func ways() -> [String: String] {
        let kinds = Missions.shared.all(objects: Notebook.shared.session.state().objects)
            .flatMap { m in m.itineraries.map { ("\($0.line)", $0.kind) } }
            .sorted { $0.1.ordinal > $1.1.ordinal }
        return Dictionary(kinds.map { ($0.0, $0.1.field) }, uniquingKeysWith: { _, last in last })
    }

    /// The saved shapes, the drawing and the target: at each change of the session, an eye or a tool.
    func drawShapes() {
        let notebook = Notebook.shared
        let tools = Tools.shared
        let shapes = notebook.session.state().objects.values.filter {
            // The shape being edited is drawn as the draft.
            ($0.kind == Kinds.shared.LINE || $0.kind == Kinds.shared.AREA) && !notebook.hidden.contains($0.id as! AnyHashable)
                && "\($0.id)" != tools.draft?.editObject.map({ "\($0.id)" })
        }
        let ways = Self.ways()
        sources["ostie-shapes"]?.shape = MLNShapeCollectionFeature(shapes: shapes.compactMap { o in
            let feature = shape(Notebook.shared.places(o), area: o.kind == Kinds.shared.AREA, colour: Colours.shared.from(code: o.fields[Fields.shared.COLOUR]),
                                name: o.name)
            if let way = ways["\(o.id)"] { feature?.attributes["way"] = way }
            if "\(o.id)" == Follower.shared.info?.line { feature?.attributes["followed"] = true }
            return feature
        })
        drawDraft()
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
        drawPlaced()
        sources["ostie-follow"]?.shape = Follower.shared.info?.guide.count == 2 ? polylines([Follower.shared.info!.guide]) : nil
    }

    /// The line or area being drawn or edited, a dot on each point. Edited (F9), two sources so that a long shape costs nothing
    /// as the map moves: `ostie-drawing` is the shape, drawn again only when the edit changes, without the point held and its
    /// two sides; `ostie-edit-live` is what moves with the crosshair, the point held with its two sides, and the ring of the
    /// point chosen. An area has no fill while a point is held.
    func drawDraft() {
        let tools = Tools.shared
        var draft: [MLNShape & MLNFeature] = []
        if let d = tools.draft {
            func dot(_ p: LatLon) -> MLNPointFeature {
                let dot = MLNPointFeature()
                dot.coordinate = CLLocationCoordinate2D(latitude: p.lat, longitude: p.lon)
                dot.attributes = ["colour": ink(DrawnKt.colourHex(colour: d.colour)), "halo": ink(MapColours.shared.WHITE)]
                return dot
            }
            if let e = d.edit {
                let points = tools.figures(e).points
                if let h = e.held.map({ Int(truncating: $0) }), points.indices.contains(h) {
                    // The rest of the shape, an open chain from the point after the one held round to the one before it.
                    if e.area {
                        if let s = shape(Array(points[(h + 1)...] + points[..<h]), area: false, colour: d.colour) { draft.append(s) }
                    } else {
                        for part in [Array(points[..<h]), Array(points[(h + 1)...])] { if let s = shape(part, area: false, colour: d.colour) { draft.append(s) } }
                    }
                    for (i, p) in points.enumerated() where i != h { draft.append(dot(p)) }
                } else {
                    if let s = shape(points, area: d.area, colour: d.colour) { draft.append(s) }
                    for p in points { draft.append(dot(p)) }
                }
            } else {
                // A sector's edges are dots only; the sector itself is drawn by `drawSectors`.
                if !d.sector, let s = shape(d.points, area: d.area, colour: d.colour) { draft.append(s) }
                // A dot on each point, so that the first one shows too.
                for p in d.points { draft.append(dot(p)) }
            }
        }
        sources["ostie-drawing"]?.shape = MLNShapeCollectionFeature(shapes: draft)
        drawLive()
    }

    /// F9: the point held at the crosshair with the two sides on it, and the ring of the point chosen. Small, drawn at each move.
    func drawLive() {
        let tools = Tools.shared
        var live: [MLNShape & MLNFeature] = []
        if let d = tools.draft, let e = d.edit {
            let points = tools.figures(e).points
            var ring: LatLon?
            if let h = e.held.map({ Int(truncating: $0) }), points.indices.contains(h), let at = crosshair {
                let n = points.count
                let before = h > 0 ? points[h - 1] : (e.area ? points[n - 1] : nil)
                let after = h < n - 1 ? points[h + 1] : (e.area ? points[0] : nil)
                for (a, b) in [(before, at), (at, after)] { if let a, let b, let s = shape([a, b], area: false, colour: d.colour) { live.append(s) } }
                ring = at
            } else if let i = tools.aim.chosen, points.indices.contains(i) {
                ring = points[i]
            }
            if let ring {
                let dot = MLNPointFeature()
                dot.coordinate = CLLocationCoordinate2D(latitude: ring.lat, longitude: ring.lon)
                dot.attributes = ["colour": ink(DrawnKt.colourHex(colour: d.colour)), "halo": ink(MapColours.shared.WHITE), "chosen": true]
                live.append(dot)
            }
        }
        sources["ostie-edit-live"]?.shape = MLNShapeCollectionFeature(shapes: live)
    }

    /// The line from the measure's start to the crosshair, and range rings around the start: as the map moves.
    func drawMeasure(_ view: MLNMapView) {
        crosshair = Here.latLon(view.centerCoordinate)
        if Tools.shared.draft?.sector == true { drawSectors() }
        // F9: the choice is looked for as the map moves (the `aim` it sets draws the ring); a point held follows the crosshair.
        if Tools.shared.draft?.edit != nil {
            Tools.shared.aimEdit(view)
            if Tools.shared.draft?.edit?.held != nil { drawLive() }
        }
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
        .frame(width: Self.width - 20, alignment: .leading) // the panel's own padding makes up the rest
        .toolPanel(Palette.of(theme))
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("measure-panel") // for the frame test of `tools/ios-tap-probe`
    }

    /// Wide enough for the longest line in French, narrow enough to share a portrait line with the navigation panel. No
    /// button here: in portrait it stays above the crosshair's clear square, in landscape it stands at the right of it (F8).
    static let width: CGFloat = 150
}

/// The buttons of a measure in progress (F8): *Place the measure*, *Place, tied to…* when it started on a point, *End
/// measure*. One bar at the bottom of the map, between the zoom buttons and the Actions button, so that it never reaches the
/// crosshair, which is in the middle. Each at least `Look.button` high, a long name cut with an ellipsis. Landscape: one row;
/// portrait: one column between the two columns of round buttons. As Android's `MeasureBar`.
struct MeasureBar: View {
    let tieName: String?
    let theme: MapTheme
    let landscape: Bool
    let place: (Bool) -> Void
    let stop: () -> Void

    var body: some View {
        let buttons = [(tr("place_measure"), { place(false) }),
                       tieName.map { (tr("place_tied", $0), { place(true) }) },
                       (tr("stop_measure"), stop)].compactMap { $0 }
        // Between the left buttons (the zoom row of three in landscape, one column in portrait) and the right column.
        let start = Look.gap * 2 + Look.mapButton * (landscape ? 3 : 1) + (landscape ? Look.gap * 2 : 0)
        let end = Look.gap * 2 + Look.actionsButton
        let layout = landscape ? AnyLayout(HStackLayout(spacing: 6)) : AnyLayout(VStackLayout(spacing: 6))
        layout {
            ForEach(Array(buttons.enumerated()), id: \.offset) { _, b in
                Button(action: b.1) {
                    Text(b.0).font(.system(size: Look.readout, weight: .bold)).foregroundStyle(Palette.of(theme).ink)
                        .lineLimit(2).truncationMode(.tail)
                        .multilineTextAlignment(.leading)
                        .padding(.horizontal, 8).padding(.vertical, 4)
                        .frame(maxWidth: .infinity, minHeight: Look.button, maxHeight: landscape ? .infinity : nil, alignment: .leading)
                        .background(Palette.of(theme).panel, in: RoundedRectangle(cornerRadius: Look.corner))
                        .overlay(RoundedRectangle(cornerRadius: Look.corner).stroke(Palette.of(theme).ink, lineWidth: 1))
                        .contentShape(RoundedRectangle(cornerRadius: Look.corner))
                }
                .accessibilityLabel(b.0)
            }
        }
        .fixedSize(horizontal: false, vertical: true)
        .padding(.leading, start).padding(.trailing, end).padding(.bottom, Look.gap)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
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
                    panelTitle(d.title ?? (d.edit != nil ? tr("edit_points") : d.moveOf != nil ? tr("move_point") : d.sector ? tr("sector") : d.area ? tr("wheel_area") : tr("wheel_line")))
                    Spacer()
                    Button { tools.finish() } label: {
                        Text("✕").font(.system(size: Look.text, weight: .bold)).frame(width: Look.header, height: Look.header).contentShape(Rectangle())
                    }
                    .accessibilityLabel(tr("close"))
                }
                .padding(EdgeInsets(top: 6, leading: 14, bottom: 0, trailing: 8))
                if let e = d.edit {
                    editSteps(e, p)
                } else if d.moveOf != nil {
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

    /// F9, as Android's `DrawPanel` for an edit: how many points and what they measure, the big key for what the crosshair is on,
    /// then *Delete*, *Undo*, *Done*. No colour: it stays as it is.
    @ViewBuilder private func editSteps(_ e: LineEdit, _ p: Palette) -> some View {
        let f = tools.figures(e)
        let points = f.points, length = f.length, surface = f.surface
        Text([trN("n_points", points.count),
              measures(e.area && surface > 0 ? DrawnKt.formatSurface(squareMeters: surface) : nil,
                       length > 0 ? Search.shared.distanceText(meters: length) : nil)]
            .compactMap { $0 }.joined(separator: "\n"))
            .font(.system(size: Look.text)).padding(.horizontal, Look.padding)
        let aim = tools.aim
        let main = e.held != nil ? "move_point_here" : aim.chosen != nil ? "edit_take" : aim.side != nil ? "draw_add" : e.canAppend ? "edit_go_on" : "edit_aim"
        VStack(spacing: 8) {
            key(tr(main), p, height: Look.drawMainKey, dim: main == "edit_aim", main: true) { tools.editMain(here) }
            HStack(spacing: 8) {
                key(tr("delete"), p, dim: aim.chosen == nil || e.held != nil) { tools.editDelete(here) }
                key(tr("draw_undo"), p, dim: !e.canUndo) { tools.editUndo(here) }
                key(tr("draw_done"), p) { tools.editDone(here) }
            }
        }
        .padding(10)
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
