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

    var body: some View {
        let theme = Maps.theme
        let palette = Palette.of(theme)
        ZStack {
            MapView(here: here).ignoresSafeArea()
            Crosshair(theme: theme).frame(maxWidth: .infinity, maxHeight: .infinity).ignoresSafeArea() // on the map's centre
            VStack(alignment: .leading, spacing: 6) {
                if let place = here.place,
                   let readout = Readout.companion.at(here: place, seen: here.seen, format: ReadoutPanel.format(format)) {
                    ReadoutPanel(readout: readout, place: place, theme: theme)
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
            Button { here.recenter() } label: {
                Image(systemName: "location.fill").font(.system(size: 22)).foregroundStyle(palette.ink)
                    .frame(width: 56, height: 56) // 56 or more, for gloves (D-64)
                    .background(palette.panel, in: Circle())
            }
            .accessibilityLabel("My position")
            .padding(8)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
            Button { showMaps = true } label: {
                Image(systemName: "map").font(.system(size: 22)).foregroundStyle(palette.ink)
                    .frame(width: 56, height: 56)
                    .background(palette.panel, in: Circle())
            }
            .accessibilityLabel("Maps")
            .padding(8)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
            Button { openSearch() } label: {
                Image(systemName: "magnifyingglass").font(.system(size: 22)).foregroundStyle(palette.ink)
                    .frame(width: 56, height: 56)
                    .background(palette.panel, in: Circle())
            }
            .accessibilityLabel("Search")
            .padding(EdgeInsets(top: 8, leading: 8, bottom: 8, trailing: 8 + 56 + 8))
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
            if searching {
                SearchPanel(finder: finder, near: here.place, theme: theme, onGo: go) { closeSearch() }
                    .frame(maxWidth: 640)
                    .padding(8)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            }
        }
        .sheet(isPresented: $showMaps) { MapsSheet() }
        // A file opened with OSTIE (Files, AirDrop): installed, and the maps screen says how it went.
        .onOpenURL { url in
            Import.open(url)
            showMaps = true
        }
        .onAppear {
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
            // The launch argument `-locate YES` presses *My position* once the map is up (screenshots on the simulator).
            guard UserDefaults.standard.bool(forKey: "locate") else { return }
            DispatchQueue.main.asyncAfter(deadline: .now() + 3) { here.recenter() }
        }
    }
}

extension MapScreen {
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
        guard let map = here.map else { return }
        let at = CLLocationCoordinate2D(latitude: hit.position.lat, longitude: hit.position.lon)
        map.setCenter(at, zoomLevel: max(map.zoomLevel, Finder.goToMinZoom), animated: true)
    }
}

/// The maps of the maps folder, stacked, in the theme chosen in the Settings app, with the MGRS grid
/// and my position with the way the phone points.
struct MapView: UIViewRepresentable {
    let here: Here

    func makeCoordinator() -> Grid { Grid(here: here) }

    func makeUIView(context: Context) -> MLNMapView {
        let grid = context.coordinator
        // Given at once: without it MapLibre would start on its demo style, from the network.
        let view = MLNMapView(frame: .zero, styleURL: grid.changedStyle())
        // As on Android: the credit button (the map's licences) just right of MapLibre's logo, at the bottom left,
        // clear of the home indicator in the middle; MapLibre keeps both inside the safe area.
        view.attributionButtonPosition = .bottomLeft
        view.attributionButtonMargins = CGPoint(x: 8 + (view.logoView.image?.size.width ?? 85) + 4, y: 8)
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
        // Back from the Settings app (theme) or the Files app (maps): drawn again if anything changed.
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
    /// The theme chosen in the Settings app, OSTIE → Theme (`Settings.bundle`); day until changed.
    // shortcut: the Settings app stands in for the menu line of Android until the menu comes (iP6).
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
