import Foundation
import OstieCore
import SQLite3

/// A file opened with OSTIE, from the Files app, AirDrop or *Open a file* in the maps screen, as on Android: a PMTiles
/// map is installed on top, an MBTiles file converted to one (C7b), a map source file added to the sources (C7a).
enum Import {
    static func open(_ url: URL) {
        Downloads.shared.message = "Opening \(url.lastPathComponent)…"
        DispatchQueue.global(qos: .userInitiated).async {
            let scoped = url.startAccessingSecurityScopedResource()
            let said = read(url)
            if scoped { url.stopAccessingSecurityScopedResource() }
            // AirDrop and *Open in* leave a copy in Documents/Inbox: it is not kept twice.
            if url.deletingLastPathComponent().lastPathComponent == "Inbox" { try? FileManager.default.removeItem(at: url) }
            DispatchQueue.main.async { Downloads.shared.message = said() }
        }
    }

    /// Does the work off the main thread; what it gives back runs on the main thread and says what happened.
    private static func read(_ url: URL) -> () -> String {
        let base = url.deletingPathExtension().lastPathComponent
        guard let start = MapFolder.start(url, Int(SourceFile.shared.MAX_BYTES) + 1) else { return { "The map could not be copied." } }
        switch MapFile.shared.opened(start: start.kotlin) {
        case .source:
            let read = SourceFile.shared.read(bytes: start.kotlin)
            guard let good = read as? SourceFileResultGood else {
                return { sourceProblem((read as? SourceFileResultBad)?.problem) }
            }
            return { Sources.add(good.source) }
        case .mbtiles:
            let target = MapFolder.folder.appendingPathComponent("incoming.part")
            defer { try? FileManager.default.removeItem(at: target) }
            switch mbtiles(url, target) {
            case let .failure(problem): return { mbtilesProblem(problem) }
            case let .success(name):
                guard MapFolder.fault(target) == nil else { return { mbtilesProblem(.damaged) } }
                let kept = MapFolder.folder.appendingPathComponent("incoming.map")
                MapFolder.move(target, to: kept)
                return { MapFolder.add(kept, name: name ?? base) ? "Map installed." : "The map could not be copied." }
            }
        default:
            let part = MapFolder.folder.appendingPathComponent("incoming.part")
            try? FileManager.default.removeItem(at: part)
            guard (try? FileManager.default.copyItem(at: url, to: part)) != nil else { return { "The map could not be copied." } }
            switch MapFolder.fault(part) {
            case nil: return { MapFolder.add(part, name: base) ? "Map installed." : "The map could not be copied." }
            case .notPmtiles:
                try? FileManager.default.removeItem(at: part)
                return { "This file is not a map, a map source or an MBTiles file." }
            default:
                try? FileManager.default.removeItem(at: part)
                return { "This map file is damaged or incomplete: it was not installed." }
            }
        }
    }

    enum Outcome { case success(String?), failure(MbTiles.Problem) }

    private struct Stop: Error { let problem: MbTiles.Problem }

    /// Converts an MBTiles file into a PMTiles file at `target`, as Android's `MbTilesImport`: the tiles read one at a time
    /// and written straight to disk, the core checking each. Gives the name the file gives itself, if any.
    private static func mbtiles(_ url: URL, _ target: URL) -> Outcome {
        let folder = FileManager.default.temporaryDirectory
        let copy = folder.appendingPathComponent("incoming.mbtiles")
        let data = folder.appendingPathComponent("incoming.tiles")
        defer { for file in [copy, data] { try? FileManager.default.removeItem(at: file) } }
        try? FileManager.default.removeItem(at: copy)
        let size = (try? url.resourceValues(forKeys: [.fileSizeKey]).fileSize).map(Int64.init) ?? 0
        // The copy, then the map, about as big: room for both, and some to spare.
        if MapFolder.freeBytes() < 2 * size + 50_000_000 { return .failure(.noSpace) }
        // SQLite reads a file of its own: a copy, as on Android.
        guard (try? FileManager.default.copyItem(at: url, to: copy)) != nil else { return .failure(.damaged) }
        var db: OpaquePointer?
        guard sqlite3_open_v2(copy.path, &db, SQLITE_OPEN_READONLY, nil) == SQLITE_OK else { sqlite3_close(db); return .failure(.damaged) }
        defer { sqlite3_close(db) }

        func rows(_ sql: String, _ each: (OpaquePointer) throws -> Void) throws {
            var statement: OpaquePointer?
            guard sqlite3_prepare_v2(db, sql, -1, &statement, nil) == SQLITE_OK else { throw Stop(problem: .damaged) }
            defer { sqlite3_finalize(statement) }
            while true {
                let step = sqlite3_step(statement)
                if step == SQLITE_DONE { return }
                guard step == SQLITE_ROW, let statement else { throw Stop(problem: .damaged) }
                try each(statement)
            }
        }
        func text(_ s: OpaquePointer, _ column: Int32) -> String? { sqlite3_column_text(s, column).map { String(cString: $0) } }

        do {
            var tables = Set<String>()
            try rows("SELECT name FROM sqlite_master WHERE name IN ('tiles', 'metadata')") { if let t = text($0, 0) { tables.insert(t) } }
            guard tables == ["tiles", "metadata"] else { return .failure(.notMbtiles) }
            var metadata: [String: String] = [:]
            try rows("SELECT name, value FROM metadata") { if let k = text($0, 0), let v = text($0, 1) { metadata[k] = v } }
            var count: Int64 = 0
            try rows("SELECT COUNT(*) FROM tiles") { count = sqlite3_column_int64($0, 0) }
            try MbTiles.shared.checkCount(count: count)
            let converter = try MbTiles.shared.converter(format: metadata["format"])
            FileManager.default.createFile(atPath: data.path, contents: nil)
            guard let out = try? FileHandle(forWritingTo: data) else { return .failure(.damaged) }
            defer { try? out.close() }
            try rows("SELECT zoom_level, tile_column, tile_row, tile_data FROM tiles") { s in
                let length = Int(sqlite3_column_bytes(s, 3))
                guard length > 0, let blob = sqlite3_column_blob(s, 3) else { throw Stop(problem: .damaged) }
                let image = Data(bytes: blob, count: length)
                // The core needs the first bytes to know the kind of image; the rest goes straight to disk.
                try converter.type(image: image.prefix(16).kotlin)
                _ = try converter.add(z: sqlite3_column_int(s, 0), column: sqlite3_column_int(s, 1), row: sqlite3_column_int(s, 2), length: Int32(length))
                try out.write(contentsOf: image)
            }
            let map = try converter.finish(bounds: metadata["bounds"])
            let head = PmtilesWriter.shared.head(
                entries: map.entries, tileType: map.tileType, minZoom: map.minZoom, maxZoom: map.maxZoom,
                southWest: map.southWest, northEast: map.northEast, tilesLength: map.tilesLength,
                gzip: { Zip.gzip($0.data).kotlin }
            )
            try? FileManager.default.removeItem(at: target)
            FileManager.default.createFile(atPath: target.path, contents: head.data)
            let file = try FileHandle(forWritingTo: target)
            defer { try? file.close() }
            try file.seekToEnd()
            let tiles = try FileHandle(forReadingFrom: data)
            defer { try? tiles.close() }
            while let chunk = try tiles.read(upToCount: 1 << 20), !chunk.isEmpty { try file.write(contentsOf: chunk) }
            return .success(MbTiles.shared.name(raw: metadata["name"]))
        } catch let stop as Stop {
            return .failure(stop.problem)
        } catch {
            // The core's refusals come as NSError with the Kotlin exception inside.
            if let refused = (error as NSError).userInfo["KotlinException"] as? MbTiles.Refused { return .failure(refused.problem) }
            return .failure(MapFolder.freeBytes() < 50_000_000 ? .noSpace : .damaged)
        }
    }

    private static func mbtilesProblem(_ problem: MbTiles.Problem) -> String {
        switch problem {
        case .notMbtiles: "This database is not an MBTiles file: it lacks the tiles and metadata tables. Nothing was added."
        case .noTiles: "This MBTiles file holds no tiles. Nothing was added."
        case .vector: "This MBTiles file holds vector tiles, which OSTIE cannot draw with its style: make it with images (PNG, JPEG or WebP). Nothing was added."
        case .unknownType: "The tiles of this MBTiles file are not PNG, JPEG or WebP images. Nothing was added."
        case .mixedTypes: "This MBTiles file mixes kinds of images: OSTIE takes one kind per map. Nothing was added."
        case .badZooms: "This MBTiles file has a zoom outside 0 to 22. Nothing was added."
        case .badBounds: "This MBTiles file has a tile or an area outside the world. Nothing was added."
        case .tooMany: "This MBTiles file holds more than 500,000 tiles: make it smaller or with less detail. Nothing was added."
        case .noSpace: "Not enough free space: converting needs about twice the size of the file. Nothing was added."
        default: "This MBTiles file is damaged or cut short. Nothing was added."
        }
    }

    private static func sourceProblem(_ problem: SourceFile.Problem?) -> String {
        switch problem {
        case .tooLarge: "This file is too large to be a map source file. Nothing was added."
        case .forbidden: "This file declares a DOCTYPE or entities: OSTIE does not read it. Nothing was added."
        case .noName: "This source file has no name. Nothing was added."
        case .noAddress: "This source file has no tile address. Nothing was added."
        case .badAddress: "OSTIE cannot use the address of this source: it must start with http:// or https:// and number the tiles with {$z}, {$x} and {$y}. Nothing was added."
        case .badZooms: "The zooms of this source file are missing, reversed or outside 0 to 22. Nothing was added."
        default: "This file is not a map source of Mobile Atlas Creator or ATAK (customMapSource). Nothing was added."
        }
    }
}

/// The map sources added from a file (C7a), kept with the app's settings in Android's form (`map-sources`).
/// Cutting an area out of one comes with *Keep the map* (iP6e): on iPhone they are listed only, and nothing is fetched from them.
enum Sources {
    private static let key = "map-sources"

    static func all() -> [[String: Any]] {
        guard let text = UserDefaults.standard.string(forKey: key), let data = text.data(using: .utf8),
              let list = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else { return [] }
        return list
    }

    /// The source of a line of the maps screen; `nil` for one written wrong.
    static func source(_ kept: [String: Any]) -> TileSource? {
        guard let name = kept["name"] as? String, let url = kept["url"] as? String else { return nil }
        return TileSource(name: name, template: url, minZoom: Int32(kept["minZoom"] as? Int ?? 0),
                          maxZoom: Int32(kept["maxZoom"] as? Int ?? Int(TileSource.companion.MAX_ZOOM)))
    }

    /// *Forget* on the maps screen, as on Android.
    static func forget(_ name: String) {
        let list = all().filter { $0["name"] as? String != name }
        if let data = try? JSONSerialization.data(withJSONObject: list) {
            UserDefaults.standard.set(String(data: data, encoding: .utf8), forKey: key)
        }
        NotificationCenter.default.post(name: .mapsChanged, object: nil)
    }

    /// A source of the same name is replaced: sending a corrected file again is how a source is fixed (C7a).
    static func add(_ source: TileSource) -> String {
        let before = all()
        let replaced = before.contains { $0["name"] as? String == source.name }
        let list = before.filter { $0["name"] as? String != source.name }
            + [["name": source.name, "url": source.template_, "minZoom": source.minZoom, "maxZoom": source.maxZoom]]
        if let data = try? JSONSerialization.data(withJSONObject: list) {
            UserDefaults.standard.set(String(data: data, encoding: .utf8), forKey: key)
        }
        return replaced
            ? "Source \(source.name) replaced by the one in the file, zooms \(source.minZoom) to \(source.maxZoom)."
            : "Source \(source.name) added, zooms \(source.minZoom) to \(source.maxZoom). Check the provider's terms of use."
    }
}
