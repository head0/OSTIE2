import Foundation

/// The Android day style (`app/src/main/assets/map/`) with one installed map, its relief and its contours.
// shortcut: a few lines that copy what `MapStyle.compose` does on Android for one map in the day theme
// (no world map, no stacked maps, no night); iP2 moves the style logic into the core for both apps.
enum DayStyle {
    /// The style as a file in Caches, for MapLibre to open.
    static func write(map: URL, relief: URL?, contours: URL?) throws -> URL {
        let assets = Bundle.main.resourceURL!.appendingPathComponent("assets")
        var style = try json(assets.appendingPathComponent("map/style.json"))
        // MapLibre iOS has no `asset://`: the fonts are read from the app's bundle.
        style["glyphs"] = "file://\(assets.path)/fonts/{fontstack}/{range}.pbf"
        var sources = style["sources"] as! [String: Any]
        var base = sources["base"] as! [String: Any]
        base["url"] = "pmtiles://\(map.absoluteString)"
        sources["base"] = base

        var under: [[String: Any]] = [] // the hillshade and the contours, under the water and every line
        if let relief {
            sources["relief"] = [
                "type": "raster-dem", "url": "pmtiles://\(relief.absoluteString)", "encoding": "terrarium",
                "tileSize": 256, "attribution": "Terrain Tiles: SRTM, EU-DEM",
            ]
            under.append([
                "id": "relief-hillshade", "type": "hillshade", "source": "relief",
                "paint": [
                    "hillshade-exaggeration": 0.6, "hillshade-shadow-color": "#473B24",
                    "hillshade-highlight-color": "#FFFFFF",
                ],
            ])
        }
        if let contours {
            sources["contours"] = ["type": "vector", "url": "pmtiles://\(contours.absoluteString)"]
            under += try json(assets.appendingPathComponent("map/contours-layers.json"))["layers"] as! [[String: Any]]
        }
        style["sources"] = sources
        var layers = style["layers"] as! [[String: Any]]
        let water = layers.firstIndex { $0["id"] as? String == "water" } ?? layers.count
        layers.insert(contentsOf: under, at: water)
        style["layers"] = layers

        let out = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("style.json")
        try JSONSerialization.data(withJSONObject: style).write(to: out)
        return out
    }

    private static func json(_ url: URL) throws -> [String: Any] {
        try JSONSerialization.jsonObject(with: Data(contentsOf: url)) as! [String: Any]
    }
}
