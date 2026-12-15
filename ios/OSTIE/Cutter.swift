import Foundation
import OstieCore
import UIKit

/// Cuts an area out of a map source (F-25), as Android's `AreaCutter`: downloads its tiles and packs them into one
/// PMTiles file, the same kind of file as any other map. The source sees which tiles are asked for, nothing else;
/// whether they may be kept is between the user and the provider (D-29). The area, the tiles weighed and the limit
/// come from the core (`CutPlan`).
///
/// The only connections it opens are to the address of a source the user brought (a file or typed in), and only
/// after a touch on *Cut this view* (to weigh a few tiles) and *Download* (the cut). Its session is not under
/// `NoNetwork`, as `Downloads`' are not. All on the main thread, the work itself in a task.
@MainActor
final class Cutter: ObservableObject {
    static let shared = Cutter()

    /// The cut under way: the source's name and 0 to 1; `nil` when none.
    @Published var running: (name: String, progress: Double)?

    enum Result { case installed(missing: Int, total: Int), nothing, failed }

    private var task: Task<Void, Never>?
    private let session: URLSession = {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.timeoutIntervalForRequest = 15
        configuration.httpMaximumConnectionsPerHost = parallel
        // Servers refuse clients that do not say what they are.
        configuration.httpAdditionalHeaders = ["User-Agent": "OSTIE (offline map app)"]
        return URLSession(configuration: configuration)
    }()

    // A few at a time: fast enough, and gentle on the server.
    private static let parallel = 6

    private struct Lost: Error {}

    /// Weight of one tile, from a few taken across the area at its most detailed zoom; `nil` if none came.
    func tileBytes(_ source: TileSource, _ area: TileArea) async -> Int64? {
        var sizes: [KotlinInt] = []
        for tile in CutPlan.shared.samples(area: area) {
            if let image = try? await fetch(source, tile) { sizes.append(KotlinInt(value: Int32(image.count))) }
        }
        return CutPlan.shared.tileBytes(sizes: sizes)?.int64Value
    }

    /// Downloads the area and installs it on top; `done` says how it ended.
    func cut(_ source: TileSource, _ area: TileArea, done: @escaping (Result) -> Void) {
        cancel()
        running = (source.plainName, 0)
        // Unlike Android, iOS stops an app soon after it leaves the screen: OSTIE asks for the short grace iOS gives,
        // then the cut waits and goes on when OSTIE comes back, the tiles cut off meanwhile tried again at the end.
        grace = UIApplication.shared.beginBackgroundTask(withName: "Cut") { [weak self] in self?.endGrace() }
        task = Task {
            let result = await work(source, area)
            running = nil
            endGrace()
            if !Task.isCancelled { done(result) }
        }
    }

    /// Closing the screen during a cut cancels it and leaves nothing behind, as on Android.
    func cancel() {
        task?.cancel()
        task = nil
        running = nil
        endGrace()
    }

    private var grace = UIBackgroundTaskIdentifier.invalid

    private func endGrace() {
        guard grace != .invalid else { return }
        UIApplication.shared.endBackgroundTask(grace)
        grace = .invalid
    }

    private func work(_ source: TileSource, _ area: TileArea) async -> Result {
        let data = MapFolder.folder.appendingPathComponent("area.tiles")
        let target = MapFolder.folder.appendingPathComponent("area.part")
        defer {
            try? FileManager.default.removeItem(at: data)
            try? FileManager.default.removeItem(at: target)
        }
        FileManager.default.createFile(atPath: data.path, contents: nil)
        guard let out = try? FileHandle(forWritingTo: data) else { return .failed }
        let tiles = area.tiles()
        var entries: [Relief.Entry] = []
        var type: KotlinInt?
        var offset: Int64 = 0
        var left = tiles
        // The tiles that did not arrive are tried once more at the end (D-63), as on Android.
        for pass in 0 ..< 2 {
            var lost: [Tile] = []
            var done = 0
            for start in stride(from: 0, to: left.count, by: Self.parallel) {
                if Task.isCancelled { try? out.close(); return .failed }
                let batch = Array(left[start ..< min(start + Self.parallel, left.count)])
                let images = await withTaskGroup(of: (Int, Data??).self) { group in
                    for (i, tile) in batch.enumerated() {
                        group.addTask { (i, try? await self.fetch(source, tile)) }
                    }
                    var got = [Data??](repeating: nil, count: batch.count)
                    for await (i, image) in group { got[i] = image }
                    return got
                }
                for (tile, image) in zip(batch, images) {
                    switch image {
                    case .none: lost.append(tile) // did not arrive
                    case .some(.none): break // the source has none there
                    case let .some(.some(image)):
                        if type == nil { type = PmtilesWriter.shared.imageType(tile: image.prefix(16).kotlin) }
                        guard (try? out.write(contentsOf: image)) != nil else { try? out.close(); return .failed }
                        entries.append(Relief.Entry(tileId: tile.id, offset: offset, length: Int32(image.count), runLength: 1))
                        offset += Int64(image.count)
                    }
                }
                done += batch.count
                if pass == 0 { running = (source.plainName, min(1, Double(done) / Double(tiles.count))) }
            }
            left = lost
        }
        try? out.close()
        // No tile at all: the source has none here, or the network was gone from the start.
        guard let type else { return left.isEmpty ? .nothing : .failed }
        // Tiles tried again come last: the directory lists them in order.
        entries.sort { $0.tileId < $1.tileId }
        let head = PmtilesWriter.shared.head(
            entries: entries, tileType: type.int32Value, minZoom: area.minZoom, maxZoom: area.maxZoom,
            southWest: area.southWest, northEast: area.northEast, tilesLength: offset,
            gzip: { Zip.gzip($0.data).kotlin }
        )
        FileManager.default.createFile(atPath: target.path, contents: head.data)
        guard let file = try? FileHandle(forWritingTo: target), let tilesIn = try? FileHandle(forReadingFrom: data) else { return .failed }
        do {
            try file.seekToEnd()
            while let chunk = try tilesIn.read(upToCount: 1 << 20), !chunk.isEmpty { try file.write(contentsOf: chunk) }
            try file.close()
            try tilesIn.close()
        } catch {
            return .failed
        }
        guard MapFolder.fault(target) == nil else { return .failed }
        let kept = MapFolder.folder.appendingPathComponent("area.map")
        MapFolder.move(target, to: kept)
        return MapFolder.add(kept, name: source.plainName, attribution: source.attribution, source: source.name) ? .installed(missing: left.count, total: tiles.count) : .failed
    }

    /// One tile image, or `nil` when the server says it has none there (404, 204: the sea, outside its coverage).
    /// Throws when the tile did not arrive: no network, a server error, or a page that is not an image.
    private nonisolated func fetch(_ source: TileSource, _ tile: Tile) async throws -> Data? {
        guard let url = URL(string: source.url(z: tile.z, x: tile.x, y: tile.y)) else { throw Lost() }
        let (data, response) = try await session.data(from: url)
        switch (response as? HTTPURLResponse)?.statusCode {
        case 200:
            guard PmtilesWriter.shared.imageType(tile: data.prefix(16).kotlin) != nil else { throw Lost() }
            return data
        case 404, 204: return nil
        default: throw Lost()
        }
    }
}

extension TileSource {
    /// An open source's plain name (D-103); one of my own keeps the name I gave it.
    var plainName: String { OpenSources.shared.all.first { $0.source == self }.map { tr($0.nameKey) } ?? name }
}
