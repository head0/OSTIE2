import MapLibre
import OstieCore
import SwiftUI

/// The maps of the app's Documents folder, stacked, in the theme chosen in the Settings app, with the MGRS grid.
struct MapScreen: UIViewRepresentable {
    func makeCoordinator() -> Grid { Grid() }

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
        // shortcut: north stays up, as the grid's numbers are placed in a north-up box; turning comes with the compass (iP3).
        view.allowsRotating = false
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
            if let style = grid.changedStyle() { view.styleURL = style }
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

    /// Each `<name>.pmtiles` of Documents with `<name>.relief.pmtiles` and `<name>.contours.pmtiles` if there.
    // shortcut: stacked by name, the last name on top, until the maps list with its own order comes (iP4).
    static func installed() -> [StyleMap] {
        let documents = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        let names = (try? FileManager.default.contentsOfDirectory(atPath: documents.path)) ?? []
        let stems = names.filter { $0.hasSuffix(".pmtiles") && $0.split(separator: ".").count == 2 }
            .map { String($0.dropLast(".pmtiles".count)) }
        return stems.sorted().map { stem in
            let map = "\(stem).pmtiles"
            func path(_ name: String) -> String? { names.contains(name) ? documents.appendingPathComponent(name).path : nil }
            let file = documents.appendingPathComponent(map).path
            let info = header(file).flatMap { MapFile.shared.info(header: $0) }
            return StyleMap(
                file: file,
                vector: info?.vector ?? true,
                relief: path("\(stem).relief.pmtiles"),
                contours: path("\(stem).contours.pmtiles"),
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

    /// The first 127 bytes of a map file, its PMTiles header.
    private static func header(_ path: String) -> KotlinByteArray? {
        guard let file = FileHandle(forReadingAtPath: path), let data = try? file.read(upToCount: 127) else { return nil }
        try? file.close()
        let bytes = KotlinByteArray(size: Int32(data.count))
        for (i, byte) in data.enumerated() { bytes.set(index: Int32(i), value: Int8(bitPattern: byte)) }
        return bytes
    }
}
