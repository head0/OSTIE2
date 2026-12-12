import MapLibre
import SwiftUI

/// The map of the first `.pmtiles` in the app's Documents folder, with its relief and contours, and the MGRS grid.
struct MapScreen: UIViewRepresentable {
    func makeCoordinator() -> Grid { Grid() }

    func makeUIView(context: Context) -> MLNMapView {
        let view = MLNMapView(frame: .zero, styleURL: styleURL())
        view.delegate = context.coordinator
        view.allowsTilting = false // a tilted view reaches the horizon, where the grid has no box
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
        return view
    }

    func updateUIView(_ view: MLNMapView, context: Context) {}

    /// The day style over the map found in Documents, or a plain background when there is none.
    private func styleURL() -> URL {
        let documents = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        let files = (try? FileManager.default.contentsOfDirectory(at: documents, includingPropertiesForKeys: nil)) ?? []
        func named(_ name: String) -> URL? { files.first { $0.lastPathComponent == name } }
        // A map is `<name>.pmtiles`; `<name>.relief.pmtiles` and `<name>.contours.pmtiles` go with it.
        let maps = files.map(\.lastPathComponent).filter { $0.hasSuffix(".pmtiles") && $0.split(separator: ".").count == 2 }
        do {
            if let map = maps.sorted().first {
                let name = String(map.dropLast(".pmtiles".count))
                return try DayStyle.write(
                    map: named(map)!,
                    relief: named("\(name).relief.pmtiles"),
                    contours: named("\(name).contours.pmtiles")
                )
            }
            NSLog("OSTIE found no map in %@", documents.path)
        } catch {
            NSLog("OSTIE could not write the style: %@", "\(error)")
        }
        // Without this, MapLibre would open its demo style from the network.
        return Bundle.main.url(forResource: "empty", withExtension: "json")!
    }
}
