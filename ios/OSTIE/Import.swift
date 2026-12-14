import Foundation
import OstieCore
import SQLite3

/// A file opened with OSTIE, from the Files app, AirDrop or *Open a file* in the maps screen, as on Android: a PMTiles
/// map is installed on top, an MBTiles file converted to one (C7b), a map source file added to the sources (C7a).
enum Import {
    static func open(_ url: URL) {
        Downloads.shared.message = tr("ios_opening", url.lastPathComponent)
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
        guard let start = MapFolder.start(url, Int(SourceFile.shared.MAX_BYTES) + 1) else { return { tr("map_copy_failed") } }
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
                return { MapFolder.add(kept, name: name ?? base) ? tr("map_installed") : tr("map_copy_failed") }
            }
        default:
            let part = MapFolder.folder.appendingPathComponent("incoming.part")
            try? FileManager.default.removeItem(at: part)
            guard (try? FileManager.default.copyItem(at: url, to: part)) != nil else { return { tr("map_copy_failed") } }
            switch MapFolder.fault(part) {
            case nil: return { MapFolder.add(part, name: base) ? tr("map_installed") : tr("map_copy_failed") }
            case .notPmtiles:
                try? FileManager.default.removeItem(at: part)
                return { tr("not_a_map") }
            default:
                try? FileManager.default.removeItem(at: part)
                return { tr("map_damaged") }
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
        case .notMbtiles: tr("mbtiles_not_mbtiles")
        case .noTiles: tr("mbtiles_no_tiles")
        case .vector: tr("mbtiles_vector")
        case .unknownType: tr("mbtiles_unknown_type")
        case .mixedTypes: tr("mbtiles_mixed_types")
        case .badZooms: tr("mbtiles_bad_zooms")
        case .badBounds: tr("mbtiles_bad_bounds")
        case .tooMany: tr("mbtiles_too_many")
        case .noSpace: tr("mbtiles_no_space")
        default: tr("mbtiles_damaged")
        }
    }

    private static func sourceProblem(_ problem: SourceFile.Problem?) -> String {
        switch problem {
        case .tooLarge: tr("source_file_too_large")
        case .forbidden: tr("source_file_forbidden")
        case .noName: tr("source_file_no_name")
        case .noAddress: tr("source_file_no_address")
        case .badAddress: tr("source_file_bad_address")
        case .badZooms: tr("source_file_bad_zooms")
        default: tr("source_file_not_a_source")
        }
    }
}

/// The map sources added from a file (C7a), kept with the app's settings in Android's form (`map-sources`).
/// The cut screen (`Cutter`) fetches tiles from one, only after the user's touch.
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
                          maxZoom: Int32(kept["maxZoom"] as? Int ?? Int(TileSource.companion.MAX_ZOOM)), attribution: nil)
    }

    /// *Forget* on the maps screen, as on Android.
    static func forget(_ name: String) {
        save(all().filter { $0["name"] as? String != name })
    }

    /// `false`, and nothing changed, when the name is blank or another source has it: the core's rule (D-101).
    static func rename(_ source: TileSource, to name: String) -> Bool {
        let sources = all().compactMap(Sources.source)
        guard let renamed = TileSourceKt.renamed(sources, source: source, name: name),
              let at = sources.firstIndex(of: source) else { return false }
        save(all().map { kept in
            guard kept["name"] as? String == source.name else { return kept }
            return kept.merging(["name": renamed[at].name]) { $1 }
        })
        return true
    }

    private static func save(_ list: [[String: Any]]) {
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
            ? tr("source_file_replaced", source.name, Int(source.minZoom), Int(source.maxZoom))
            : tr("source_file_added", source.name, Int(source.minZoom), Int(source.maxZoom))
    }
}
