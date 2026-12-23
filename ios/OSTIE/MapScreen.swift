import MapLibre
import OstieCore
import SwiftUI

/// The map, and over it the crosshair, the position under it, and the *My position* button (F-03, F-15, F-23).
struct MapScreen: View {
    @StateObject private var here = Here()
    @AppStorage("theme") private var themeName = "DAY" // read by `Maps.theme`; here to draw again when it changes
    @AppStorage("coordinate-format") private var format = "MGRS"
    @AppStorage("angles") private var anglesName = "DEGREES"
    private let shown = ShownChoice()
    private let sky = SkyChoice()
    // The launch argument `-sky YES` opens the sheet of the pills (screenshots on the simulator).
    @State private var skyOpen = UserDefaults.standard.bool(forKey: "sky")
    @StateObject private var finder = Finder()
    @State private var searching = false
    // The launch argument `-panel settings` (or `shown`, `menu`, `about`, `formats`, `things`, `lines`, `tracks`, `measures`, `actions`, `layers`) opens that panel, `-sheet <object id>` the sheet of an object; `-maps YES`
    // opens the maps screen, `-maps download` on *Download* (screenshots on the simulator).
    @State private var panel: Panel? = ["menu": .menu, "settings": .settings, "shown": .shown, "about": .about, "actions": .actions, "layers": .layers, "things": .things(.points), "exchange": .exchange,
                                                    "lines": .things(.shapes), "missions": .missions, "tracks": .things(.tracks), "measures": .things(.measures)][
        UserDefaults.standard.string(forKey: "panel") ?? ""] ?? UserDefaults.standard.string(forKey: "sheet").map { .sheet($0) } ?? UserDefaults.standard.string(forKey: "maps").map { $0 == "download" ? .maps(MapTab.download, []) : .maps(nil, []) }
    @AppStorage("grid") private var grid = true
    @AppStorage(NorthLock.key) private var northLock = false
    @State private var wheel = false
    @State private var wheelState = WheelState()
    @ObservedObject private var tools = Tools.shared
    @ObservedObject private var follower = Follower.shared
    @State private var mapsNotice: String?
    @State private var zoomAim: (to: Double, at: Date)?
    @State private var safe = EdgeInsets()
    /// The screen's height without the safe areas, for the share of it a panel may take in portrait.
    @State private var height0: CGFloat = 0
    @State private var drawHeight: CGFloat = 0
    @Environment(\.verticalSizeClass) private var height

    var body: some View {
        let theme = Maps.theme
        let palette = Palette.of(theme)
        let angles = AngleUnit.companion.read(saved: anglesName)
        let landscape = height == .compact
        // In landscape a side panel takes the right of the screen and the map narrows beside it; in portrait the
        // drawing panel takes the bottom and the map ends above it: the crosshair stays in sight (Android, block I3).
        let side = landscape && (panel != nil || tools.draft != nil)
        // The pills, like the activity lines, are out of the way while a panel is open (D-76).
        // Nothing half hidden (audit 5): what the search or the wheel would cover is taken away while it is open.
        let covered = searching || wheel
        let quiet = panel == nil && !covered && tools.draft == nil
        // In landscape the sheet of the pills takes the place of the buttons at the right: a screen that low has
        // no height for both.
        let sheet = landscape && quiet && skyOpen && !sky.none
        ZStack {
            ZStack {
                MapView(here: here, northLock: northLock)
                Crosshair(theme: theme).frame(maxWidth: .infinity, maxHeight: .infinity) // on the map's centre
            }
            .padding(.trailing, side ? Look.sidePanel + 2 * Look.gap + safe.trailing : 0)
            .padding(.bottom, !landscape && tools.draft != nil ? drawHeight + safe.bottom : 0)
            .background(palette.panel)
            .ignoresSafeArea()
            VStack(alignment: .leading, spacing: 6) {
                // The grid numbers keep clear of this stack (D-58).
                VStack(alignment: .leading, spacing: 6) {
                    if !covered, let place = here.place,
                       let readout = Readout.companion.at(here: place, seen: here.seen, format: ReadoutPanel.format(format)) {
                        ReadoutPanel(readout: readout, place: place, theme: theme, altitude: ReliefFiles.elevation(place),
                                     me: here.me, bearing: here.me.flatMap { here.magnetic($0, place) },
                                     slope: shown.on(.slope) ? slope(place) : nil, angles: angles, shown: shown) { panel = .formats(place) }
                    }
                    // In portrait the readout takes the width of the top: the pills go under it.
                    if !landscape && quiet { pills(theme, .leading) }
                }
                .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { here.panel = $0 }
                // Guiding and measuring side by side, out of the way while a panel is open (D-76).
                if panel == nil, tools.draft == nil, !covered, let place = here.place {
                    HStack(alignment: .top, spacing: 6) {
                        if let target = tools.target { NavPanel(target: target, here: here, theme: theme, angles: angles) }
                        // The mission being followed (F6); *Go there* hides it while it runs.
                        if tools.target == nil, let info = follower.info {
                            FollowBanner(info: info, heading: here.heading, theme: theme, angles: angles, tucked: follower.tucked,
                                         tuck: { follower.tucked.toggle() }, open: { panel = .following })
                        }
                        // In portrait beside the navigation, above the crosshair's clear square; in landscape at the right of the
                        // crosshair (below), never over it (F8).
                        if !landscape, let from = tools.measureFrom, let map = here.map {
                            MeasurePanel(from: from, to: place, ringStep: ToolLayers.ringStep(map), here: here, theme: theme,
                                         angles: angles)
                        }
                    }
                }
                if !covered, let note = here.note {
                    Text(note).font(.system(size: Look.readout)).foregroundStyle(palette.ink)
                        .padding(EdgeInsets(top: 8, leading: 12, bottom: 8, trailing: 12))
                        .background(palette.panel, in: RoundedRectangle(cornerRadius: Look.corner))
                }
            }
            .padding(Look.gap)
            // Beside a side panel the readout keeps to the map that is left: its long line wraps.
            .padding(.trailing, side ? Look.sidePanel + 2 * Look.gap : 0)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            // In landscape the pills of the sun and moon are at the top right, and their sheet in their place.
            VStack(alignment: .trailing) {
                if landscape && quiet { pills(theme, .trailing) }
            }
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { here.buttons = $0 }
            .padding(Look.gap)
            // Left of the column of buttons, which comes up under them.
            .padding(.trailing, sheet ? 0 : Look.actionsButton + Look.gap)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
            // The map buttons at Android's places (D-71), away while a panel, the search or the wheel is open:
            // zoom and My position bottom left, a row in landscape and a column in portrait; Map, Menu, Search and
            // the larger Actions button in a column bottom right.
            if panel == nil && !covered && tools.draft == nil {
                // Their own view, which does not look at `Here`: the map's own noise (a glide, the compass) draws the
                // screen again, and the buttons stay as they are (`==` below).
                MapButtons(theme: theme, landscape: landscape, sheet: sheet,
                           zoomIn: { zoom(1) }, zoomOut: { zoom(-1) }, locate: { here.recenter() },
                           menu: { panel = .menu }, search: openSearch, layers: openLayers, actions: openWheel)
                    .equatable()
            }
            // The measure's panel in landscape: between the crosshair's clear square and the round buttons at the right.
            if landscape, panel == nil, tools.draft == nil, !covered, let place = here.place, let from = tools.measureFrom, let map = here.map {
                MeasurePanel(from: from, to: place, ringStep: ToolLayers.ringStep(map), here: here, theme: theme, angles: angles)
                    .padding(.trailing, Look.actionsButton + Look.gap * 2)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .trailing)
            }
            // The measure's buttons, in a bar of their own at the bottom: the crosshair stays clear.
            if panel == nil && !covered && tools.draft == nil && tools.measureFrom != nil {
                MeasureBar(tieName: tools.measureTie.map { ($0.name ?? "").isEmpty ? "·" : $0.name! },
                           theme: theme, landscape: landscape, place: { tools.placeMeasure(here, tie: $0) }, stop: { tools.toggleMeasure(here) })
            }
            // The compass, always there: a touch brings north back up, a long one locks the map with north up (F7).
            if !covered, !sheet {
                CompassButton(direction: here.direction, palette: palette, locked: northLock,
                              north: { here.map?.setDirection(0, animated: true) }, toggle: { NorthLock.toggle(here) })
                    .padding(Look.gap)
                    .padding(.trailing, side ? Look.sidePanel + 2 * Look.gap : 0)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
            }
            if searching {
                SearchPanel(finder: finder, near: here.place, theme: theme, onGo: go) { closeSearch() }
                    .frame(maxWidth: 640)
                    .padding(Look.gap)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            }
            if panel != nil {
                // Beside the map in landscape, from the bottom in portrait, as on Android (I2).
                PanelView(panel: $panel, place: here.place, theme: theme, landscape: landscape, here: here,
                          notice: mapsNotice, see: see, choose: choose, search: openSearch)
                    .frame(maxWidth: landscape ? Look.sidePanel : .infinity, maxHeight: landscape ? .infinity : height0 * Look.portraitPanelMax)
                    .padding(.horizontal, Look.gap)
                    .padding(.vertical, landscape && panel == .menu ? Look.shortMenuGap : Look.gap)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: landscape ? .trailing : .bottom)
            }
            if tools.draft != nil {
                // Beside the map in landscape; low in portrait, under the crosshair, as on Android.
                DrawPanel(place: here.place, theme: theme, here: here, angles: angles)
                    .frame(maxWidth: landscape ? Look.sidePanel : .infinity)
                    .padding(Look.gap)
                    .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { drawHeight = $0 }
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: landscape ? .trailing : .bottom)
            }
            if wheel {
                ActionWheel(theme: theme, state: wheelState, onChoose: choose) { wheel = false }
            }
        }
        .onGeometryChange(for: EdgeInsets.self) { $0.safeAreaInsets } action: { safe = $0 }
        .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { height0 = $0 }
        .onChange(of: grid) { here.redraw?() }
        // F6: the banner is worked out again at each fix, and when the session changes (a mission or an itinerary deleted).
        .onChange(of: here.me) { follower.update(here.me, now: Date()) }
        .onReceive(Notebook.shared.$changes) { _ in follower.update(here.me, now: Date()) }
        .onChange(of: panel) {
            if panel != nil { skyOpen = false }
            if case .maps = panel {} else { mapsNotice = nil }
        }
        // A file opened with OSTIE (Files, AirDrop): installed, and the maps screen says how it went.
        .onOpenURL { url in
            Import.open(url)
            openMaps()
        }
        .onAppear {
            here.longPress = { at in
                guard panel == nil, !searching, tools.draft == nil, !wheel, let map = here.map else { return }
                map.setCenter(at, animated: false) // the wheel acts at the crosshair (D-71)
                here.update(map)
                openWheel()
            }
            Notebook.shared.say = { here.show($0) }
            // F6: a mission followed comes back after the app was killed; the banner waits for the first fix.
            follower.magnetic = { here.magnetic($0, $1) }
            follower.onGone = { here.show(tr("follow_gone")) }
            follower.restore()
            // The app was killed while a mission was followed: the recording went with it (a track is not kept across a kill, unlike
            // Android's), so it starts again, under the same name, when the position is already allowed: a second track, not a new question.
            if let s = follower.state, !Track.shared.recording, let m = follower.way()?.mission,
               [.authorizedWhenInUse, .authorizedAlways].contains(CLLocationManager().authorizationStatus) {
                let date = DateFormatter()
                date.dateStyle = .medium
                Track.shared.nextName = tr("follow_track_name", m.name, date.string(from: Date(timeIntervalSince1970: Double(s.startedAt) / 1000)))
                Track.shared.toggle(here.me)
            }
            follower.update(here.me, now: Date())
            Track.shared.say = { here.show($0) }
            if Notebook.shared.unreadable > 0 {
                here.show(tr("session_unreadable"))
            }
            // Once the map is up, the launch argument `-wheel YES` opens the action wheel, `-point YES` chooses its
            // *Point*: a new point, or the sheet of the point under the crosshair (screenshots on the simulator).
            // On a busy Mac the map may not be up after 3 s: wait for it, up to 30 s, rather than do nothing.
            func launchTools(_ waited: Int) {
                if here.map == nil, waited < 30 { return DispatchQueue.main.asyncAfter(deadline: .now() + 1) { launchTools(waited + 1) } }
                demo(UserDefaults.standard.string(forKey: "tool"))
                if UserDefaults.standard.bool(forKey: "wheel") { openWheel() }
                if UserDefaults.standard.bool(forKey: "point") { choose(.point) }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 3) { launchTools(0) }
            // The launch argument `-open <path>` opens that file as if sent to OSTIE (screenshots on the simulator).
            if let path = UserDefaults.standard.string(forKey: "open") { Import.open(URL(fileURLWithPath: path)) }
            // The launch argument `-search <text>` opens the search with that text typed (screenshots on the simulator),
            // `-searchGo YES` then goes to its first result.
            if let text = UserDefaults.standard.string(forKey: "search") {
                DispatchQueue.main.asyncAfter(deadline: .now() + 2) {
                    openSearch()
                    finder.type(text, near: here.place)
                    if UserDefaults.standard.bool(forKey: "searchGo"), let first = finder.hits.first {
                        DispatchQueue.main.asyncAfter(deadline: .now() + 2) { go(first) }
                    }
                }
            }
            if UserDefaults.standard.string(forKey: "panel") == "formats" {
                DispatchQueue.main.asyncAfter(deadline: .now() + 2) { if let place = here.place { panel = .formats(place) } }
            }
            // The launch argument `-locate YES` presses *My position* once the map is up (screenshots on the simulator).
            guard UserDefaults.standard.bool(forKey: "locate") else { return }
            DispatchQueue.main.asyncAfter(deadline: .now() + 3) { here.recenter() }
        }
    }
}

extension MapScreen {
    /// The pills of the sun and moon (F2), for the phone's position, or the crosshair before it is known (ADR 0009),
    /// to about a kilometre so as not to compute at every movement.
    @ViewBuilder private func pills(_ theme: MapTheme, _ side: HorizontalAlignment) -> some View {
        if !sky.none, let at = here.me ?? here.place {
            let place = LatLon(lat: (at.lat * 100).rounded() / 100, lon: (at.lon * 100).rounded() / 100)
            SkyPills(place: place, atMe: here.me != nil, theme: theme, choice: sky, side: side, open: $skyOpen)
        }
    }

    private func slope(_ place: LatLon) -> Slope? {
        Slope.companion.at(place: place) { ReliefFiles.elevation($0).map { KotlinDouble(value: $0) } }
    }

    /// One step per touch, even in a quick row of them: while the last step still glides, the next one adds to its
    /// aim instead of to the level halfway there, which made a second touch look lost.
    private func zoom(_ by: Double) {
        guard let map = here.map else { return }
        let from = zoomAim.flatMap { Date().timeIntervalSince($0.at) < 0.6 ? $0.to : nil } ?? map.zoomLevel
        let to = min(max(from + by, map.minimumZoomLevel), map.maximumZoomLevel)
        zoomAim = (to, Date())
        map.setZoomLevel(to, animated: true)
    }

    private func openSearch() {
        finder.open(near: here.place)
        searching = true
    }

    private func closeSearch() {
        searching = false
        finder.close()
    }

    /// Centres the map on the result, under the crosshair, and closes the search.
    private func go(_ hit: Hit) {
        closeSearch()
        go(hit.position)
    }

    /// Centres the map on a place, closer if far out, as Android's `goTo`.
    private func go(_ place: LatLon) {
        guard let map = here.map else { return }
        let at = CLLocationCoordinate2D(latitude: place.lat, longitude: place.lon)
        map.setCenter(at, zoomLevel: max(map.zoomLevel, Finder.goToMinZoom), animated: true)
    }

    private func openWheel() {
        panel = nil
        closeSearch()
        wheelState = WheelState(onPoint: here.map.flatMap(Notebook.shared.pointUnder) != nil,
                                navigating: tools.target != nil, measuring: tools.measureFrom != nil,
                                tracking: Track.shared.recording)
        wheel = true
    }

    /// What each action of the wheel does, as Android's `chooseWheel`.
    private func choose(_ action: WheelAction) {
        wheel = false
        guard let place = here.place else { return }
        switch action {
        // On a point, its sheet (D-64, point 8); elsewhere, the symbols for a new point, plain first (D-71).
        case .point:
            if let point = here.map.flatMap(Notebook.shared.pointUnder) {
                panel = .sheet("\(point.id)")
            } else {
                panel = .symbols(nil)
            }
        case .copyPosition:
            let text = ReadoutPanel.format(format).format(p: place)
            UIPasteboard.general.string = text
            here.show(tr("position_copied", text))
        case .goThere: tools.guide(tools.target == nil ? place : nil, here)
        // A measure running: the ruler places it (F8); ending it without is a line of *All actions*, and the bar's.
        case .measure: if tools.measureFrom == nil { tools.toggleMeasure(here) } else { tools.placeMeasure(here) }
        case .line:
            if tools.measureFrom != nil { here.show(tools.keepMeasure(to: place)) } else { draw(Kinds.shared.LINE) }
        case .area: draw(Kinds.shared.AREA)
        // As Android's `keepArea`: the list on its sources, with a short question; the open sources are always there, so
        // there is always a choice (D-103).
        case .keepMap:
            mapsNotice = tr("keep_map_which")
            panel = .maps(MapTab.download, [])
        case .track: Track.shared.toggle(here.me)
        }
    }

    private func openMaps() {
        searching = false
        panel = .maps(nil, [])
    }

    private func openLayers() {
        searching = false
        panel = .layers
    }

    private func draw(_ kind: String) {
        panel = nil
        closeSearch()
        tools.draft = Tools.Draft(kind: kind)
    }

    /// *See on the map*: the whole of a track, line or area on the screen, or a point under the crosshair (Android's
    /// `showOnMap`).
    private func see(_ places: [LatLon]) {
        guard let first = places.first, let map = here.map else { return }
        if places.count == 1 || LibraryKt.length(line: places) < 30 { return go(first) }
        var c = places.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lon) }
        map.setVisibleCoordinates(&c, count: UInt(c.count), edgePadding: UIEdgeInsets(top: 48, left: 48, bottom: 48, right: 48), animated: true)
    }

    /// The launch argument `-tool measure` (or `goThere`, `line`, `area`, `keep`, `symbols`) uses that action of the wheel; the map
    /// moves a little between steps, so that a measure or a drawing shows (screenshots on the simulator, which this
    /// session cannot touch). `-toolDone YES` then finishes the drawing.
    private func demo(_ tool: String?) {
        guard let tool, let map = here.map else { return }
        func move(_ dx: CGFloat, _ dy: CGFloat) {
            map.setCenter(map.convert(CGPoint(x: map.bounds.midX + dx, y: map.bounds.midY + dy), toCoordinateFrom: map), animated: false)
            here.update(map)
        }
        switch tool {
        case "measure", "goThere":
            choose(tool == "measure" ? .measure : .goThere)
            move(-220, 90)
        // `lineEmpty`: the drawing panel before any point, its *Undo* and *Done* unable to act.
        case "lineEmpty": choose(.line)
        case "line", "area":
            choose(tool == "line" ? .line : .area)
            for (dx, dy) in [(0, 0), (160, -40), (60, 120), (-120, 60)] as [(CGFloat, CGFloat)] {
                move(dx, dy)
                if let place = here.place { tools.draft?.points.append(place) }
            }
            move(-60, -80)
            guard UserDefaults.standard.bool(forKey: "toolDone"), let kind = tools.draft?.kind else { break }
            let name = Tools.newName(kind)
            tools.finish()
            // `-toolSheet YES` then opens its sheet.
            if UserDefaults.standard.bool(forKey: "toolSheet"),
               let o = Notebook.shared.session.state().objects.values.first(where: { $0.name == name }) {
                panel = .sheet("\(o.id)")
            }
        // `placed`: two measures placed and one running; `placedTied`: a measure tied to a point with a long name (`-tool placedTiedMoved`:
        // the point then moved, `placedTiedDeleted`: then deleted, `tieRunning`: the measure started on it; `-toolSheet YES` opens the measure's sheet); `circles`: one of
        // no length (F8, screenshots on the simulator).
        case "placed", "circles":
            let k: CGFloat = map.bounds.width < map.bounds.height ? 0.45 : 1 // a portrait screen is narrower
            func shift(_ dx: CGFloat, _ dy: CGFloat) { move(dx * k, dy * k) }
            choose(.measure)
            if tool == "placed" { shift(-200, 90) }
            choose(.measure)
            guard tool == "placed" else { break }
            // The circles of a placed measure fill the screen when it is placed; seen from higher up they are smaller.
            shift(330, -150)
            choose(.measure)
            shift(-60, 170)
            choose(.measure)
            map.setZoomLevel(map.zoomLevel - 1.3, animated: false)
            here.update(map)
            shift(-60, -20)
            choose(.measure)
            shift(120, 90)
        case "placedTied", "placedTiedMoved", "placedTiedDeleted", "tieRunning":
            let notebook = Notebook.shared
            let k: CGFloat = map.bounds.width < map.bounds.height ? 0.45 : 1
            guard let centre = here.place else { break }
            notebook.drop(at: centre, fields: [Fields.shared.NAME: ["observation", "post", "at", "the", "old", "stone", "bridge", "north", "of", "the", "village"].joined(separator: " ").capitalized], readout: nil)
            guard let point = notebook.pointUnder(map) else { break }
            choose(.measure)
            move(-190 * k, 100 * k)
            // `tieRunning`: the measure is still running, on its point, with *Place, tied to…* in the bar.
            if tool == "tieRunning" { break }
            tools.placeMeasure(here, tie: true)
            if tool != "placedTied" {
                let moved = map.convert(CGPoint(x: map.bounds.midX + 120 * k, y: map.bounds.midY - 20 * k), toCoordinateFrom: map)
                move(0, 0)
                if tool == "placedTiedMoved" {
                    notebook.points.update(id: point.id, fields: [Fields.shared.LAT: "\(moved.latitude)", Fields.shared.LON: "\(moved.longitude)"])
                } else {
                    notebook.points.delete(id: point.id)
                }
            }
            if UserDefaults.standard.bool(forKey: "toolSheet"),
               let o = notebook.session.state().objects.values.first(where: { $0.kind == Kinds.shared.MEASURE }) { panel = .sheet("\(o.id)") }
        // F9, screenshots on the simulator: `editLine` (five points) or `editArea` (four) is drawn and its points edited; `-editOps` is
        // what is then done, one step every 0.7 s, through the same functions as the panel's keys: `at:i` (the crosshair on point i),
        // `mid:i` (on the middle of side i), `to:dx,dy` (the map moved by that much on the screen), `main`, `del`, `undo`, `done`,
        // `leave` (the cross). `sheet` (opens the shape's sheet). `-editStart NO` draws the shape only, `-editStart SHEET` draws it and opens its sheet.
        case "editLine", "editArea":
            let k: CGFloat = map.bounds.width < map.bounds.height ? 0.45 : 1
            let offsets: [(CGFloat, CGFloat)] = tool == "editLine" ? [(-200, 90), (-100, -80), (20, 60), (120, -70), (220, 80)]
                : [(-120, 70), (-100, -90), (110, -80), (130, 80)]
            let points = offsets.map { o -> LatLon in
                let c = map.convert(CGPoint(x: map.bounds.midX + o.0 * k, y: map.bounds.midY + o.1 * k), toCoordinateFrom: map)
                return LatLon(lat: c.latitude, lon: c.longitude)
            }
            let kind = tool == "editLine" ? Kinds.shared.LINE : Kinds.shared.AREA
            let name = Tools.newName(kind)
            _ = Shapes.shared.save(session: Notebook.shared.session, kind: kind, name: name, colour: Colours.shared.DEFAULT, points: points)
            Notebook.shared.save()
            guard let o = Notebook.shared.session.state().objects.values.first(where: { $0.name == name }) else { break }
            let start = UserDefaults.standard.string(forKey: "editStart")
            if start == "SHEET" { panel = .sheet("\(o.id)") }
            guard start == nil else { break }
            tools.startEdit(o, here)
            let ops = (UserDefaults.standard.string(forKey: "editOps") ?? "").split(separator: ";").map(String.init)
            func centre(_ at: LatLon) {
                map.setCenter(CLLocationCoordinate2D(latitude: at.lat, longitude: at.lon), animated: false)
                here.update(map)
                tools.aimEdit(map)
            }
            func run(_ i: Int) {
                guard i < ops.count else { return }
                let op = ops[i], arg = op.split(separator: ":").dropFirst().first.map(String.init) ?? ""
                let shown = tools.draft?.edit?.points ?? points
                switch op.split(separator: ":").first.map(String.init) ?? "" {
                case "at": if let n = Int(arg), n < shown.count { centre(shown[n]) }
                case "mid":
                    if let n = Int(arg) {
                        let a = shown[n], b = shown[(n + 1) % shown.count]
                        centre(LatLon(lat: (a.lat + b.lat) / 2, lon: (a.lon + b.lon) / 2))
                    }
                case "to":
                    let d = arg.split(separator: ",").compactMap { Double($0) }
                    if d.count == 2 {
                        let c = map.convert(CGPoint(x: map.bounds.midX + d[0] * k, y: map.bounds.midY + d[1] * k), toCoordinateFrom: map)
                        centre(LatLon(lat: c.latitude, lon: c.longitude))
                    }
                case "main": tools.editMain(here)
                case "del": tools.editDelete(here)
                case "undo": tools.editUndo(here)
                case "done": tools.editDone(here)
                case "leave": tools.finish()
                case "sheet": panel = .sheet("\(o.id)")
                default: break
                }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) { run(i + 1) }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { run(0) }
        // F9, timing on the simulator: a line of 1,000 points; the map glides 600 m while the frames are timed (no edit, an edit,
        // a point held), then `aimEdit` alone is timed over 500 calls. Printed as `EDITPROBE` lines (`simctl launch --console`).
        case "editLong":
            let c0 = map.centerCoordinate
            let pts = (0 ..< 1000).map { i in LatLon(lat: c0.latitude + 0.0004 * sin(Double(i) / 25), lon: c0.longitude - 0.02 + Double(i) * 0.00004) }
            let name = Tools.newName(Kinds.shared.LINE)
            _ = Shapes.shared.save(session: Notebook.shared.session, kind: Kinds.shared.LINE, name: name, colour: Colours.shared.DEFAULT, points: pts)
            guard let o = Notebook.shared.session.state().objects.values.first(where: { $0.name == name }) else { break }
            final class Frames: NSObject {
                var last = 0.0, times: [Double] = []
                @objc func tick(_ l: CADisplayLink) {
                    if last > 0 { times.append((l.timestamp - last) * 1000) }
                    last = l.timestamp
                }
            }
            func glide(_ label: String, _ then: @escaping () -> Void) {
                let f = Frames(), link = CADisplayLink(target: f, selector: #selector(Frames.tick(_:)))
                link.add(to: .main, forMode: .common)
                let to = CLLocationCoordinate2D(latitude: map.centerCoordinate.latitude, longitude: map.centerCoordinate.longitude + 0.012)
                let camera = map.camera
                camera.centerCoordinate = to
                map.setCamera(camera, withDuration: 3, animationTimingFunction: CAMediaTimingFunction(name: .linear)) {
                    link.invalidate()
                    let t = f.times.sorted()
                    let mean = t.reduce(0, +) / Double(max(t.count, 1))
                    NSLog("%@", String(format: "EDITPROBE %@ frames=%d mean=%.1fms p95=%.1fms max=%.1fms over25ms=%d", label, t.count, mean,
                                 t.isEmpty ? 0 : t[Int(Double(t.count) * 0.95)], t.last ?? 0, t.filter { $0 > 25 }.count))
                    then()
                }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 2) {
                map.setCenter(CLLocationCoordinate2D(latitude: c0.latitude, longitude: c0.longitude - 0.006), animated: false)
                glide("no-edit") {
                    tools.startEdit(o, here)
                    DispatchQueue.main.asyncAfter(deadline: .now() + 2) {
                        // The view framed on the whole line: back to the glide's zoom and the start of the line.
                        map.setCenter(CLLocationCoordinate2D(latitude: c0.latitude, longitude: c0.longitude - 0.006), zoomLevel: 15, animated: false)
                        here.update(map)
                        glide("along") {
                          map.setCenter(CLLocationCoordinate2D(latitude: c0.latitude + 0.003, longitude: c0.longitude - 0.006), zoomLevel: 15, animated: false)
                          glide("off") {
                            // On the 300th point of the line: it is chosen, then taken, and the glide goes on from there.
                            let on = pts[300]
                            map.setCenter(CLLocationCoordinate2D(latitude: on.lat, longitude: on.lon), zoomLevel: 15, animated: false)
                            DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) {
                            tools.aimEdit(map)
                            tools.editMain(here)
                            NSLog("%@", "EDITPROBE held=\(tools.draft?.edit?.held != nil) chosen=\(String(describing: tools.aim.chosen))")
                            glide("edit-held") {
                                let start = CACurrentMediaTime()
                                for i in 0 ..< 500 {
                                    map.setCenter(CLLocationCoordinate2D(latitude: c0.latitude + 0.00001 * Double(i % 7), longitude: c0.longitude - 0.01 + 0.00002 * Double(i)), animated: false)
                                    tools.aimEdit(map)
                                }
                                NSLog("%@", String(format: "EDITPROBE setCenter+aimEdit x500: %.2f ms each", (CACurrentMediaTime() - start) * 2))
                                if let e = tools.draft?.edit {
                                    let at = Here.latLon(map.centerCoordinate)
                                    let t0 = CACurrentMediaTime()
                                    for _ in 0 ..< 20 { _ = e.pointNear(at: at, reach: 20) }
                                    let t2 = CACurrentMediaTime()
                                    for _ in 0 ..< 20 { _ = e.sideNear(at: at, reach: 20) }
                                    let t3 = CACurrentMediaTime()
                                    for _ in 0 ..< 20 { _ = e.shown(crosshair: at) }
                                    NSLog("%@", String(format: "EDITPROBE core pointNear %.2f ms, sideNear %.2f ms, shown %.2f ms (1000 points)", (t2 - t0) * 50, (t3 - t2) * 50, (CACurrentMediaTime() - t3) * 50))
                                }
                                let t1 = CACurrentMediaTime()
                                for _ in 0 ..< 500 { _ = tools.aimEdit(map) }
                                NSLog("%@", String(format: "EDITPROBE aimEdit alone x500: %.3f ms each", (CACurrentMediaTime() - t1) * 2))
                            }
                            }
                          }
                        }
                    }
                }
            }
        // F5b, screenshots and tests on the simulator: `mission` makes a mission (once: a restart finds it again) with a main of six
        // points, a return of three and an alternative, three points on the way, leaving tomorrow at 08:00; `-missionPanel` then opens
        // `list`, `open`, `way` (the main's sheet), `before`, `add`, `delete`. `-missionNoReturn YES` leaves the return out.
        // `missionsEmpty` (tests): the session is emptied, `-panel missions` then opens the list.
        // Both ways of emptying the session exist on the simulator only: a launch argument left in a scheme must never wipe a real notebook.
        case "missionsEmpty":
            #if targetEnvironment(simulator)
            for o in Array(Notebook.shared.session.state().objects.values) { Notebook.shared.session.delete(id: o.id) }
            Notebook.shared.save()
            #endif
        case "mission":
            let notebook = Notebook.shared
            // `-reset YES` (tests): the session's objects are emptied first.
            #if targetEnvironment(simulator)
            if UserDefaults.standard.bool(forKey: "reset") {
                for o in Array(notebook.session.state().objects.values) { notebook.session.delete(id: o.id) }
            }
            #endif
            if Missions.shared.all(objects: notebook.session.state().objects).isEmpty {
                let k: CGFloat = map.bounds.width < map.bounds.height ? 0.5 : 1
                func at(_ x: CGFloat, _ y: CGFloat) -> LatLon {
                    let c = map.convert(CGPoint(x: map.bounds.midX + x * k, y: map.bounds.midY + y * k), toCoordinateFrom: map)
                    return LatLon(lat: c.latitude, lon: c.longitude)
                }
                func line(_ name: String, _ points: [LatLon]) -> Any {
                    let id = Shapes.shared.save(session: notebook.session, kind: Kinds.shared.LINE, name: name, colour: Colours.shared.DEFAULT, points: points)
                    return id
                }
                let main = line("mission 1 – main".capitalized, [at(-260, 120), at(-150, 20), at(-60, 70), at(40, -40), at(150, -90), at(250, -20)])
                let back = line("mission 1 – return".capitalized, [at(250, -20), at(180, 90), at(60, 130)])
                let other = line("mission 1 – alternative".capitalized, [at(-260, 120), at(-120, 140), at(0, 100), at(250, -20)])
                for (name, place) in [("spring".capitalized, at(-150, 25)), ("pass".capitalized, at(40, -35)), ("cabin".capitalized, at(150, -85))] {
                    notebook.drop(at: place, fields: [Fields.shared.NAME: name, Fields.shared.SYMBOL: "water"], readout: nil)
                }
                let id = Missions.shared.create(session: notebook.session, name: "mission 1".capitalized)
                Missions.shared.add(session: notebook.session, mission: id, kind: .main, line: main)
                if !UserDefaults.standard.bool(forKey: "missionNoReturn") {
                    Missions.shared.add(session: notebook.session, mission: id, kind: .return_, line: back)
                }
                Missions.shared.add(session: notebook.session, mission: id, kind: .alt, line: other)
                let tomorrow = Calendar.current.date(bySettingHour: 8, minute: 0, second: 0, of: Calendar.current.date(byAdding: .day, value: 1, to: Date())!)!
                Missions.shared.setLeave(session: notebook.session, mission: id, at: Int64(tomorrow.timeIntervalSince1970 * 1000))
                notebook.save()
            }
            let all = Missions.shared.all(objects: notebook.session.state().objects)
            if let m = all.first {
                let id = "\(m.id)"
                switch UserDefaults.standard.string(forKey: "missionPanel") {
                case "list": panel = .missions
                case "open": panel = .mission(id)
                case "way": panel = m.main.map { .way(id, "\($0.line)") }
                case "before": panel = .beforeYouGo(id)
                case "add": panel = .addWay(id, "alt")
                case "delete": panel = .deleteMission(id)
                // *Send the mission* (F6c): the text is made and copied, the message screen shown.
                case "send":
                    let pieces = PasteObjects.shared.text(objects: PasteObjects.shared.forMission(mission: m, objects: Array(Notebook.shared.session.state().objects.values)))
                    UIPasteboard.general.string = pieces.joined(separator: "\n")
                    panel = .sentMission(id, pieces)
                // The drawing panel of a return, two points taken.
                case "draw":
                    tools.startDraw(kind: Kinds.shared.LINE, title: tr("draw_return"), name: "mission 1 – return".capitalized) { _ in }
                    move(-60, 40)
                    if let place = here.place { tools.draft?.points.append(place) }
                    move(90, -30)
                    if let place = here.place { tools.draft?.points.append(place) }
                    move(40, 60)
                case "none": break
                default: break
                }
            }
        // F6b (screenshots and tests on the simulator): `follow` makes the mission of `mission` (once), starts it, and `-followOps` then moves "me"
        // one step every 0.7 s along the itinerary followed: `at:0.3` (that share of its length), `off:150` (150 m north of the last place),
        // `none` (no fix), `tuck`, `turn`, `heading:20` (where the phone points), `panel` (the mission panel), `end` (End the mission, the summary), `delline` (the line followed is deleted). `-followDays 1` starts it that many days ago (its latest time to turn back is then past).
        // A restart finds the state kept by the app: nothing is started again.
        case "follow":
            demo("mission")
            let follower = Follower.shared
            if follower.state == nil, UserDefaults.standard.string(forKey: Follower.key) == nil,
               let m = Missions.shared.all(objects: Notebook.shared.session.state().objects).first {
                let days = UserDefaults.standard.integer(forKey: "followDays")
                _ = follower.start(m.id, now: Date().addingTimeInterval(-Double(days) * 86_400))
                let date = DateFormatter()
                date.dateStyle = .medium
                Track.shared.nextName = tr("follow_track_name", m.name, date.string(from: Date()))
                Track.shared.toggle(nil)
            }
            let ops = (UserDefaults.standard.string(forKey: "followOps") ?? "").split(separator: ";").map(String.init)
            func place(_ f: Double) -> LatLon? {
                guard let path = follower.way()?.path, path.count > 1 else { return nil }
                let total = Following.shared.length(path: path)
                var left = f * total
                for (a, b) in zip(path, path.dropFirst()) {
                    let d = UtmProjection.shared.distanceMeters(a: a, b: b)
                    if left <= d || b.lat == path.last!.lat && b.lon == path.last!.lon {
                        let t = d == 0 ? 0 : min(left / d, 1)
                        return LatLon(lat: a.lat + (b.lat - a.lat) * t, lon: a.lon + (b.lon - a.lon) * t)
                    }
                    left -= d
                }
                return path.last
            }
            func run(_ i: Int) {
                guard i < ops.count else { return }
                let op = ops[i], arg = op.split(separator: ":").dropFirst().first.map(String.init) ?? ""
                switch op.split(separator: ":").first.map(String.init) ?? "" {
                case "at":
                    if let f = Double(arg), let p = place(f) {
                        here.setMe(p)
                        map.setCenter(CLLocationCoordinate2D(latitude: p.lat, longitude: p.lon), animated: false)
                        here.update(map)
                    }
                case "off":
                    if let me = here.me, let metres = Double(arg) {
                        let p = UtmProjection.shared.destination(from: me, degrees: 0, meters: metres)
                        here.setMe(p)
                        map.setCenter(CLLocationCoordinate2D(latitude: p.lat, longitude: p.lon), animated: false)
                        here.update(map)
                    }
                case "heading": here.heading = Double(arg) // the compass the simulator has not
                case "none": follower.update(nil, now: Date())
                case "tuck": follower.tucked.toggle()
                case "turn": follower.turnBack()
                case "panel": panel = .following
                case "end": panel = follower.endMission()
                // The line followed is deleted (simulator only: it is how the "no longer there" message is seen).
                case "delline":
                    #if targetEnvironment(simulator)
                    if let line = follower.state?.line, let o = Notebook.shared.object("\(line)") {
                        Notebook.shared.session.delete(id: o.id)
                        Notebook.shared.save()
                    }
                    #endif
                default: break
                }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) { run(i + 1) }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) { run(0) }
        case "keep": choose(.keepMap)
        case "renameSource":
            if let source = Sources.all().compactMap(Sources.source).first { panel = .renameSource(source) }
        case "track": choose(.track)
        // `symbols`: a point of each symbol of the app, two units, a plain one and one's own letters, under the crosshair.
        case "symbols":
            let ids = (PointSymbols.shared.simple + PointSymbols.shared.hunt + PointSymbols.shared.home).map(\.id).filter { $0 != PointSymbols.shared.POINT }
                + ["nato.friend.infantry", "nato.hostile.armour", PointSymbols.shared.POINT, PointSymbols.shared.CUSTOM]
            for (i, symbol) in ids.enumerated() {
                let at = map.convert(CGPoint(x: map.bounds.midX + CGFloat(i % 6 - 3) * 56 + 28,
                                             y: map.bounds.midY + CGFloat(i / 6 - 1) * 56), toCoordinateFrom: map)
                Notebook.shared.drop(at: LatLon(lat: at.latitude, lon: at.longitude),
                                     fields: PointSymbols.shared.fields(symbol: symbol, glyph: "CP", change: false), readout: nil)
            }
        // `move`: a point being moved, the map already away from it.
        case "move":
            if let place = here.place {
                Notebook.shared.drop(at: place, fields: [Fields.shared.SYMBOL: "hide"], readout: nil)
                if let o = Notebook.shared.session.state().objects.values.first(where: { Notebook.shared.places($0).first == place }) {
                    tools.startMove("\(o.id)", place, here)
                    move(120, -60)
                }
            }
        // `sector`: a point with a sector under the crosshair (`-toolSheet YES` opens its sheet). `sectorAim`: its sector
        // being set, the first edge taken. `sectorBeside`: a sector beside a point's rings and a measure (F4).
        case "sector", "sectorAim", "sectorBeside":
            if let place = here.place {
                Notebook.shared.drop(at: place, fields: [Fields.shared.SYMBOL: "high-seat"], readout: nil)
                guard let id = Notebook.shared.session.state().objects.values
                    .first(where: { Notebook.shared.places($0).first == place && $0.fields[Fields.shared.SECTOR] == nil }) else { break }
                if tool == "sectorAim" {
                    tools.startSector("\(id.id)", place, here)
                    move(-80, -100)
                    if let at = here.place { tools.setEdge(at) }
                    move(160, 0)
                } else {
                    Notebook.shared.points.update(id: id.id, fields: [Fields.shared.SECTOR: PointSector.shared.write(sector: Sector(from: 300, to: 40, range: 250))])
                    if UserDefaults.standard.bool(forKey: "toolSheet") { panel = .sheet("\(id.id)") }
                }
                if tool == "sectorBeside" {
                    move(170, 0)
                    if let east = here.place {
                        Notebook.shared.drop(at: east, fields: [Fields.shared.SYMBOL: "high-seat",
                                                                Fields.shared.RINGS: PointRings.shared.write(rings: [100])], readout: nil)
                    }
                    move(-60, -20)
                    choose(.measure)
                    move(-110, -40)
                }
            }
        // `rings`: a high seat with 100 and 200 m rings under the crosshair; `-toolSheet YES` opens its sheet (F3).
        case "rings":
            if let place = here.place {
                Notebook.shared.drop(at: place, fields: [Fields.shared.SYMBOL: "high-seat",
                                                         Fields.shared.RINGS: PointRings.shared.write(rings: [100, 200])], readout: nil)
                if UserDefaults.standard.bool(forKey: "toolSheet"),
                   let o = Notebook.shared.session.state().objects.values.first(where: { $0.fields[Fields.shared.RINGS] != nil }) {
                    panel = .sheet("\(o.id)")
                }
            }
        // `marks`: a target, a measure, a plain point and the frame of *Keep the map* together (U4).
        case "marks":
            choose(.goThere)
            move(-190, 220)
            choose(.measure)
            move(60, -120)
            let point = map.convert(CGPoint(x: map.bounds.midX + 60, y: map.bounds.midY + 110), toCoordinateFrom: map)
            Notebook.shared.drop(at: LatLon(lat: point.latitude, lon: point.longitude), fields: [:], readout: nil)
            let corner = { (x: CGFloat, y: CGFloat) in
                Here.latLon(map.convert(CGPoint(x: map.bounds.midX + x, y: map.bounds.midY + y), toCoordinateFrom: map))
            }
            let source = TileSource(name: "demo", template: "https://example.invalid/{z}/{x}/{y}.png", minZoom: 0, maxZoom: 18, attribution: nil)
            tools.keepFrame = CutPlan.shared.area(source: source, southWest: corner(-110, 140), northEast: corner(160, -130),
                                                  zoom: map.zoomLevel)
        default: break
        }
    }
}

/// The maps of the maps folder, stacked, in the theme chosen in Settings, with the MGRS grid
/// and my position with the way the phone points.
struct MapView: UIViewRepresentable {
    let here: Here
    let northLock: Bool

    func makeCoordinator() -> Grid { Grid(here: here) }

    func makeUIView(context: Context) -> MLNMapView {
        let grid = context.coordinator
        // Where the map was left (`Grid` writes the core's `LastView` at each move), read before the map's first moves write
        // over it; the launch arguments `-lat 49.61 -lon 6.13 -zoom 15 -direction 30` come first (screenshots).
        // Luxembourg city when nothing was saved.
        let settings = UserDefaults.standard
        func value(_ key: String, _ otherwise: Double) -> Double {
            settings.object(forKey: key) == nil ? otherwise : settings.double(forKey: key)
        }
        let saved = LastView.companion.read(saved: settings.string(forKey: LastView.companion.KEY))
        let left = (lat: value("lat", saved?.lat ?? 49.6116), lon: value("lon", saved?.lon ?? 6.1319),
                    zoom: value("zoom", saved?.zoom ?? 13),
                    direction: NorthLock.on ? 0 : value("direction", saved?.bearing ?? 0))
        // Given at once: without it MapLibre would start on its demo style, from the network.
        let view = MLNMapView(frame: .zero, styleURL: grid.changedStyle())
        // No MapLibre logo nor credit button on the map (D-90), as on Android: the credits are in the README.
        view.logoView.isHidden = true
        view.attributionButton.isHidden = true
        view.delegate = grid
        view.addGestureRecognizer(UILongPressGestureRecognizer(target: grid, action: #selector(Grid.longPressed(_:))))
        view.allowsTilting = false // a tilted view reaches the horizon, where the grid has no box
        // Two fingers turn the map; OSTIE's own compass button brings north back up, in the theme's colours (red night).
        view.allowsRotating = !NorthLock.on
        view.compassView.compassVisibility = .hidden
        // My position and its heading cone; started at once only if allowed before, else by *My position*, as on Android.
        // (MapLibre's heading indicator turns location on by itself: set only when location may start.)
        if [.authorizedWhenInUse, .authorizedAlways].contains(CLLocationManager().authorizationStatus) { Here.show(view) }
        here.map = view
        here.redraw = { [weak view] in if let view { grid.draw(view) } }
        view.setCenter(CLLocationCoordinate2D(latitude: left.lat, longitude: left.lon), zoomLevel: left.zoom,
                       direction: left.direction, animated: false)
        // Back from the Files app (maps): drawn again if anything changed.
        NotificationCenter.default.addObserver(forName: UIApplication.didBecomeActiveNotification, object: nil, queue: .main) { _ in
            MapFolder.takeLooseMaps()
            Downloads.shared.settle()
            if let style = grid.changedStyle() { view.styleURL = style }
        }
        NotificationCenter.default.addObserver(forName: .mapsChanged, object: nil, queue: .main) { _ in
            if let style = grid.changedStyle() { view.styleURL = style }
        }
        // A map just installed is shown, framed on its area, as on Android.
        NotificationCenter.default.addObserver(forName: .showMap, object: nil, queue: .main) { note in
            guard let stem = note.object as? String,
                  let start = MapFolder.start(MapFolder.file(stem, .pmtiles), 127),
                  let frame = MapFile.shared.info(header: start.kotlin)?.frame else { return }
            let bounds = MLNCoordinateBounds(
                sw: CLLocationCoordinate2D(latitude: frame.first!.lat, longitude: frame.first!.lon),
                ne: CLLocationCoordinate2D(latitude: frame.second!.lat, longitude: frame.second!.lon)
            )
            view.setVisibleCoordinateBounds(bounds, animated: false)
        }
        return view
    }

    func updateUIView(_ view: MLNMapView, context: Context) {
        // Locked: no two-finger turn, and the map back to north (F7).
        if view.allowsRotating == northLock { view.allowsRotating = !northLock }
        if northLock, view.direction != 0 { view.setDirection(0, animated: true) }
    }
}

/// The installed maps and the style the core builds over them.
enum Maps {
    /// The theme chosen in *Settings*; day until changed.
    static var theme: MapTheme {
        switch UserDefaults.standard.string(forKey: "theme") {
        case "NIGHT": .night
        case "RED_NIGHT": .redNight
        default: .day
        }
    }

    /// *Relief* or *Contour lines* of the Map panel: shown until turned off.
    static func shows(_ layer: String) -> Bool {
        UserDefaults.standard.object(forKey: layer) == nil || UserDefaults.standard.bool(forKey: layer)
    }

    /// The view and the percent kept before the list of layers (D-104): they give the list its first state.
    private static var keptView: MapViewMode { MapViewMode.companion.stored(name: UserDefaults.standard.string(forKey: "map-view")) }
    private static var keptAlpha: Int32 {
        Int32(UserDefaults.standard.object(forKey: "see-through") as? Int ?? Int(SeeThrough.companion.OWN_DEFAULT))
    }

    /// The layers of the Map panel, top first, kept as text (`map-layers`, Android's name); the first time, the list that
    /// draws what the kept view drew.
    static var list: LayerList {
        get {
            LayerList.companion.decode(text: UserDefaults.standard.string(forKey: "map-layers"))
                ?? LayerList.companion.fromView(view: keptView, alpha: keptAlpha)
        }
        set { UserDefaults.standard.set(newValue.encode(), forKey: "map-layers") }
    }

    /// The maps as the style draws them, the lowest first (the core's `arranged`); a new source of photos gets its line.
    static func drawn() -> [StyleMap] {
        let maps = sourced()
        let known = list
        let withSources = known.withSources(sources: maps.filter { !$0.map.vector }.map(\.source))
        if withSources != known { list = withSources }
        return withSources.arranged(maps: maps)
    }

    /// The maps top first, each with the line of its source.
    static func sourced() -> [SourcedMap] { entries().map { SourcedMap(map: $0.map, source: $0.key) } }

    /// The sources of photos on the screen now; all of them before the map is up.
    static func onScreen(_ view: MLNMapView?) -> Set<String> {
        let maps = sourced()
        guard let seen = view?.visibleCoordinateBounds else { return Set(maps.map(\.source)) }
        return LayerList.companion.onScreen(maps: maps, sw: LatLon(lat: seen.sw.latitude, lon: seen.sw.longitude),
                                            ne: LatLon(lat: seen.ne.latitude, lon: seen.ne.longitude))
    }

    /// The name of a line of the Map panel: *Map*, *Map lines*, an open source by its plain name, a source of one's own
    /// by its name, an imported file by its map's.
    static func layerName(_ key: String) -> String {
        switch key {
        case LayerList.companion.MAP: return tr("layer_map")
        case LayerList.companion.LINES: return tr("layer_map_lines")
        default:
            if let open = OpenSources.shared.all.first(where: { LayerList.companion.imagesKey(source: $0.source.name) == key }) {
                return tr(open.nameKey)
            }
            let of = entries().first { $0.key == key }?.installed
            return of?.source ?? of?.name ?? key
        }
    }

    /// The maps of the maps folder in the order of its index, the top one first.
    private static func entries() -> [(installed: InstalledMap, map: StyleMap, key: String)] {
        MapFolder.index().maps.filter { !$0.leftOut }.map { map in
            func path(_ ending: MapFolder.Ending) -> String? {
                let url = MapFolder.file(map.stem, ending)
                return MapFolder.exists(url) ? url.path : nil
            }
            let file = MapFolder.file(map.stem, .pmtiles).path
            let info = MapFolder.start(URL(fileURLWithPath: file), 127).flatMap { MapFile.shared.info(header: $0.kotlin) }
            let style = StyleMap(
                file: file,
                vector: info?.vector ?? true,
                relief: path(.relief),
                contours: path(.contours),
                southWest: info?.southWest,
                northEast: info?.northEast,
                minZoom: info?.minZoom ?? 0,
                look: MapLook(opacity: 1, linesOnly: false)
            )
            return (map, style, map.imagesKey(jpeg: info?.jpeg ?? false))
        }
    }

    /// The style of `maps` in `theme`, written to Caches for MapLibre; a plain background when there is no map.
    static func style(_ maps: [StyleMap], _ theme: MapTheme) -> URL {
        let assets = Bundle.main.resourceURL!.appendingPathComponent("assets")
        func text(_ name: String) -> String { (try? String(contentsOf: assets.appendingPathComponent(name), encoding: .utf8)) ?? "" }
        // Without a map, MapLibre would open its demo style from the network: an empty style instead.
        guard !maps.isEmpty else { return Bundle.main.url(forResource: "empty", withExtension: "json")! }
        let style = MapStyle.shared.compose(
            template: text("map/style.json"), world: nil, maps: maps, contoursLayers: text("map/contours-layers.json"),
            relief: shows("relief"), contours: shows("contours"), theme: theme, night: text("map/night.json")
        )
        // `asset://` is Android's: the same fonts are read from the app's bundle.
        .replacingOccurrences(of: "asset://fonts/", with: "file://\(assets.path)/fonts/")
        let out = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0].appendingPathComponent("style.json")
        do {
            try style.write(to: out, atomically: true, encoding: .utf8)
        } catch {
            NSLog("OSTIE could not write the style: %@", "\(error)")
        }
        return out
    }
}

/// F7: the map locked with north up the screen, kept after a restart. A long press on the compass button toggles it.
enum NorthLock {
    static let key = "north-lock"
    static var on: Bool { UserDefaults.standard.bool(forKey: key) }

    /// Locks or unlocks, says so for a moment; locking turns the map to north (`MapView` does, as the setting changes).
    static func toggle(_ here: Here) {
        let now = !on
        UserDefaults.standard.set(now, forKey: key)
        if now { here.map?.setDirection(0, animated: true) }
        here.show(tr(now ? "north_locked" : "north_unlocked"))
    }
}

/// North's needle on a map button, turned with the map (Android's compass of the map library, here in the theme). A short
/// touch brings north up; a long one locks the map (F7), shown by a ring in the accent colour. Not a `Button`: a button
/// would act on the release of a long press too; here the long press takes the touch and the short one is not delayed.
struct CompassButton: View {
    let direction: Double
    let palette: Palette
    let locked: Bool
    let north: () -> Void
    let toggle: () -> Void
    @State private var pressed = false

    var body: some View {
        VStack(spacing: 0) {
            Arrow().fill(palette.ink).frame(width: 14, height: 18)
            Text("N").font(.system(size: Look.text, weight: .bold)).foregroundStyle(palette.ink)
        }
        .rotationEffect(.degrees(-direction))
        .frame(width: Look.mapButton, height: Look.mapButton)
        .background(palette.panel, in: Circle())
        .overlay(Circle().strokeBorder(palette.accent, lineWidth: locked ? Look.actionsRim : 0))
        .contentShape(Circle())
        .opacity(pressed ? 0.6 : 1)
        .onTapGesture(perform: north)
        .onLongPressGesture(minimumDuration: 0.5, maximumDistance: 60, perform: toggle) { pressed = $0 }
        .accessibilityElement()
        .accessibilityLabel(tr("ios_north"))
        .accessibilityValue(locked ? tr("menu_north_lock") : "")
        .accessibilityAddTraits(.isButton)
        .accessibilityAction(.default, north)
        .accessibilityAction(named: tr("menu_north_lock"), toggle)
    }
}

/// The style of the round map buttons: the whole circle answers a touch (the hit area is the drawn disc, not only
/// the icon's own pixels) and it dims while pressed, so a touch is seen to land.
struct RoundTap: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .contentShape(Circle())
            .opacity(configuration.isPressed ? 0.6 : 1)
    }
}

/// The round map buttons at Android's places (D-71): zoom and My position bottom left, a row in landscape and a column in
/// portrait; Map, Menu, Search (D-112) and the larger Actions button in a column bottom right. Equal while the theme, the
/// turn of the phone and the sheet are, whatever the map does.
struct MapButtons: View, Equatable {
    let theme: MapTheme
    let landscape: Bool
    let sheet: Bool
    let zoomIn: () -> Void, zoomOut: () -> Void, locate: () -> Void
    let menu: () -> Void, search: () -> Void, layers: () -> Void, actions: () -> Void

    static func == (a: MapButtons, b: MapButtons) -> Bool {
        a.theme == b.theme && a.landscape == b.landscape && a.sheet == b.sheet
    }

    var body: some View {
        let palette = Palette.of(theme)
        ZStack {
            (landscape ? AnyLayout(HStackLayout(spacing: Look.gap)) : AnyLayout(VStackLayout(spacing: Look.gap))) {
                round("ic_plus", tr("zoom_in"), palette, zoomIn)
                round("ic_minus", tr("zoom_out"), palette, zoomOut)
                round("ic_locate", tr("my_position"), palette, locate)
            }
            .padding(Look.gap)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
            if !sheet {
                VStack(spacing: Look.gap) {
                    round("ic_layers", tr("map_panel_button"), palette, layers)
                    round("ic_menu", tr("menu_button"), palette, menu)
                    round("ic_search", tr("search_button"), palette, search)
                    ActionsButton(theme: theme, action: actions)
                }
                .padding(Look.gap)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
            }
        }
    }

    private func round(_ symbol: String, _ label: String, _ p: Palette, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Icon(name: symbol).foregroundStyle(p.ink)
                .frame(width: Look.mapButton, height: Look.mapButton) // 56 or more, for gloves (D-64)
                .background(p.panel, in: Circle())
        }
        .buttonStyle(RoundTap())
        .accessibilityLabel(label)
    }
}
