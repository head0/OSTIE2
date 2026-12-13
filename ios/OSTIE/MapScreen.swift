import MapLibre
import OstieCore
import SwiftUI

/// The map, and over it the crosshair, the position under it, and the *My position* button (F-03, F-15, F-23).
struct MapScreen: View {
    @StateObject private var here = Here()
    @AppStorage("theme") private var themeName = "DAY" // read by `Maps.theme`; here to draw again when it changes
    @AppStorage("coordinate-format") private var format = "MGRS"
    // The launch argument `-maps YES` opens the maps screen, `-maps download` on *Download* (screenshots on the simulator).
    @State private var showMaps = UserDefaults.standard.string(forKey: "maps") != nil
    @StateObject private var finder = Finder()
    @State private var searching = false
    // The launch argument `-panel settings` (or `menu`, `about`, `formats`) opens that panel (screenshots on the simulator).
    @State private var panel: Panel? = ["menu": .menu, "settings": .settings, "about": .about, "things": .things(.points)][
        UserDefaults.standard.string(forKey: "panel") ?? ""] ?? nil
    @AppStorage("grid") private var grid = true
    @State private var wheel = false
    @State private var onPoint = false
    @Environment(\.verticalSizeClass) private var height

    var body: some View {
        let theme = Maps.theme
        let palette = Palette.of(theme)
        ZStack {
            MapView(here: here).ignoresSafeArea()
            Crosshair(theme: theme).frame(maxWidth: .infinity, maxHeight: .infinity).ignoresSafeArea() // on the map's centre
            VStack(alignment: .leading, spacing: 6) {
                if let place = here.place,
                   let readout = Readout.companion.at(here: place, seen: here.seen, format: ReadoutPanel.format(format)) {
                    ReadoutPanel(readout: readout, place: place, theme: theme) { panel = .formats(place) }
                        .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { here.panel = $0 }
                }
                if let note = here.note {
                    Text(note).font(.system(size: 15)).foregroundStyle(palette.ink)
                        .padding(EdgeInsets(top: 8, leading: 12, bottom: 8, trailing: 12))
                        .background(palette.panel, in: RoundedRectangle(cornerRadius: 12))
                }
            }
            .padding(8)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            // My position at the bottom left, the larger Actions button at the bottom right, as on Android (D-71).
            round("location.fill", "My position", palette) { here.recenter() }
                .padding(8)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
            ActionsButton(theme: theme) { openWheel() }
                .padding(8)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
            // At the top right, as on Android: Menu, Search, Maps; a row in landscape, a column in portrait (I1).
            (height == .compact ? AnyLayout(HStackLayout(spacing: 8)) : AnyLayout(VStackLayout(spacing: 8))) {
                round("line.3.horizontal", "Menu", palette) { panel = .menu }
                round("magnifyingglass", "Search", palette) { openSearch() }
                round("map", "Maps", palette) { showMaps = true }
            }
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { here.buttons = $0 }
            .padding(8)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
            if searching {
                SearchPanel(finder: finder, near: here.place, theme: theme, onGo: go) { closeSearch() }
                    .frame(maxWidth: 640)
                    .padding(8)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            }
            if panel != nil {
                // Beside the map in landscape, from the bottom in portrait, as on Android (I2).
                let landscape = height == .compact
                PanelView(panel: $panel, place: here.place, theme: theme, here: here,
                          openMaps: { showMaps = true }, see: { go($0) })
                    .frame(maxWidth: landscape ? 400 : .infinity, maxHeight: landscape ? .infinity : 460)
                    .padding(8)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: landscape ? .trailing : .bottom)
            }
            if wheel {
                ActionWheel(theme: theme, onPoint: onPoint, onChoose: choose) { wheel = false }
            }
        }
        .onChange(of: grid) { here.redraw?() }
        .sheet(isPresented: $showMaps) { MapsSheet().redNight(theme) }
        // A file opened with OSTIE (Files, AirDrop): installed, and the maps screen says how it went.
        .onOpenURL { url in
            Import.open(url)
            showMaps = true
        }
        .onAppear {
            Notebook.shared.say = { here.show($0) }
            if Notebook.shared.unreadable > 0 {
                here.show("The last saved session could not be read. It stays on the phone; the newest readable one was opened, if any.")
            }
            // Once the map is up, the launch argument `-wheel YES` opens the action wheel, `-point YES` chooses its
            // *Point*: a new point, or the sheet of the point under the crosshair (screenshots on the simulator).
            DispatchQueue.main.asyncAfter(deadline: .now() + 3) {
                if UserDefaults.standard.bool(forKey: "wheel") { openWheel() }
                if UserDefaults.standard.bool(forKey: "point") { choose(.point) }
            }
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
    private func round(_ symbol: String, _ label: String, _ p: Palette, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: symbol).font(.system(size: 22)).foregroundStyle(p.ink)
                .frame(width: 56, height: 56) // 56 or more, for gloves (D-64)
                .background(p.panel, in: Circle())
        }
        .accessibilityLabel(label)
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
        onPoint = here.map.flatMap(Notebook.shared.pointUnder) != nil
        wheel = true
    }

    /// What each action of the wheel does, as Android's `chooseWheel`.
    private func choose(_ action: WheelAction) {
        wheel = false
        guard let place = here.place else { return }
        let readout = Readout.companion.at(here: place, seen: here.seen, format: ReadoutPanel.format(format))
        switch action {
        // On a point, its sheet (D-64, point 8); elsewhere, a new point.
        case .point:
            if let point = here.map.flatMap(Notebook.shared.pointUnder) {
                panel = .sheet("\(point.id)")
            } else {
                Notebook.shared.drop(at: place, readout: readout)
            }
        case .copyPosition:
            let text = ReadoutPanel.format(format).format(p: place)
            UIPasteboard.general.string = text
            here.show("Position copied · \(text)")
        default:
            here.show(action == .track ? "Tracks come with a next version on iPhone" : "Comes with a next version on iPhone")
        }
    }
}

/// The maps of the maps folder, stacked, in the theme chosen in Settings, with the MGRS grid
/// and my position with the way the phone points.
struct MapView: UIViewRepresentable {
    let here: Here

    func makeCoordinator() -> Grid { Grid(here: here) }

    func makeUIView(context: Context) -> MLNMapView {
        let grid = context.coordinator
        // Given at once: without it MapLibre would start on its demo style, from the network.
        let view = MLNMapView(frame: .zero, styleURL: grid.changedStyle())
        // No MapLibre logo nor credit button on the map (D-90), as on Android: the credits are in the README.
        view.logoView.isHidden = true
        view.attributionButton.isHidden = true
        view.delegate = grid
        view.allowsTilting = false // a tilted view reaches the horizon, where the grid has no box
        // shortcut: north stays up, as the grid's numbers are placed in a north-up box; the heading is shown on my position instead.
        view.allowsRotating = false
        // My position and its heading cone; started at once only if allowed before, else by *My position*, as on Android.
        // (MapLibre's heading indicator turns location on by itself: set only when location may start.)
        if [.authorizedWhenInUse, .authorizedAlways].contains(CLLocationManager().authorizationStatus) { Here.show(view) }
        here.map = view
        here.redraw = { [weak view] in if let view { grid.draw(view) } }
        // Launch arguments `-lat 49.61 -lon 6.13 -zoom 15` open a place (screenshots); Luxembourg city otherwise.
        let settings = UserDefaults.standard
        func value(_ key: String, _ otherwise: Double) -> Double {
            settings.object(forKey: key) == nil ? otherwise : settings.double(forKey: key)
        }
        view.setCenter(
            CLLocationCoordinate2D(latitude: value("lat", 49.6116), longitude: value("lon", 6.1319)),
            zoomLevel: value("zoom", 13),
            animated: false
        )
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

    func updateUIView(_ view: MLNMapView, context: Context) {}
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

    /// The maps of the maps folder in the order of its index, the lowest first as the style wants them.
    static func installed() -> [StyleMap] {
        MapFolder.index().maps.reversed().filter { !$0.leftOut }.map { map in
            func path(_ ending: MapFolder.Ending) -> String? {
                let url = MapFolder.file(map.stem, ending)
                return MapFolder.exists(url) ? url.path : nil
            }
            let file = MapFolder.file(map.stem, .pmtiles).path
            let info = MapFolder.start(URL(fileURLWithPath: file), 127).flatMap { MapFile.shared.info(header: $0.kotlin) }
            return StyleMap(
                file: file,
                vector: info?.vector ?? true,
                relief: path(.relief),
                contours: path(.contours),
                southWest: info?.southWest,
                northEast: info?.northEast,
                minZoom: info?.minZoom ?? 0,
                look: MapLook(opacity: 1, linesOnly: false)
            )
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
            relief: true, contours: true, theme: theme, night: text("map/night.json")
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
