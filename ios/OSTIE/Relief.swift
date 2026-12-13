import ImageIO
import OstieCore
import SwiftUI

/// The relief files of the maps (D-19), read for their altitudes by the core's `ReliefReader`, as Android's
/// `ReliefFile`: this gives it the file's bytes and decodes the PNG tiles. All calls on the main thread.
enum ReliefFiles {
    /// The ground along the measure: altitudes at regular steps, climb and line of sight, as Android's `TerrainInfo`.
    struct Ground {
        let elevations: [Double]
        let climb: Terrain.Climb
        let sight: Terrain.Sight
    }

    /// As Android's `PROFILE_SAMPLES`.
    static let samples: Int32 = 120

    // shortcut: a reader per relief file, kept until OSTIE quits; a few maps at most, a few tiles cached in each.
    private static var readers: [String: (FileHandle, ReliefReader?)] = [:]
    private static var last: (from: LatLon, to: LatLon, ground: Ground?)?

    /// The ground from `from` to `to`, from the uppermost map that has relief under the whole line; `nil` without.
    static func ground(_ from: LatLon, _ to: LatLon) -> Ground? {
        if let last, last.from == from, last.to == to { return last.ground }
        let elevations = profile(from, to, samples)
        let ground = elevations.map { e in
            Ground(elevations: e, climb: Terrain.shared.climb(elevations: e.map { KotlinDouble(value: $0) }, threshold: 5),
                   sight: Terrain.shared.lineOfSight(elevations: e.map { KotlinDouble(value: $0) },
                                                     lengthMeters: UtmProjection.shared.distanceMeters(a: from, b: to),
                                                     eyeMeters: Terrain.shared.EYE_METERS))
        }
        last = (from, to, ground)
        return ground
    }

    /// Altitudes at `samples` steps along a straight line, from the uppermost map that has relief under all of it.
    private static func profile(_ from: LatLon, _ to: LatLon, _ samples: Int32) -> [Double]? {
        MapFolder.index().maps.filter { !$0.leftOut }.lazy
            .compactMap { reader(MapFolder.file($0.stem, .relief))?.profile(from: from, to: to, samples: samples) }
            .first?.map(\.doubleValue)
    }

    /// The last walking times worked out, by their path to about 10 m: a path is read once, not each frame.
    private static var walks: [String: String?] = [:]

    /// *≈ 25 min*: the time to walk along `path` by the hiking clubs' rule (F3, the core's `Walking`), with the climb
    /// read from the relief every 25 m, as Android's `walkMinutes`. `nil` where the relief does not cover the whole
    /// way: no time rather than a wrong one.
    static func walk(_ path: [LatLon]) -> String? {
        _ = watching
        let key = path.map { "\(Int(($0.lat * 10_000).rounded())),\(Int(($0.lon * 10_000).rounded()))" }.joined(separator: " ")
        if let known = walks[key] { return known }
        var elevations: [KotlinDouble] = []
        var length = 0.0
        var whole = path.count > 1
        for (a, b) in zip(path, path.dropFirst()) {
            let meters = UtmProjection.shared.distanceMeters(a: a, b: b)
            length += meters
            if let part = profile(a, b, Int32(min(max(Int(meters / 25), 2), Int(samples)))) {
                elevations += part.map { KotlinDouble(value: $0) }
            } else {
                whole = false
            }
        }
        let text = whole ? Walking.shared.minutes(lengthMeters: length, climb: Terrain.shared.climb(elevations: elevations, threshold: 5))
            .map { Walking.shared.text(minutes: $0.int32Value) } : nil
        if walks.count >= 16 { walks = [:] }
        walks[key] = .some(text)
        return text
    }

    /// The altitude at `place`, from the uppermost map that covers it and has relief (D-53), as Android's readout.
    static func elevation(_ place: LatLon) -> Double? {
        coverage().firstNotNil { map, coverage in
            coverage.covers(p: place) ? reader(MapFolder.file(map, .relief))?.elevation(place: place)?.doubleValue : nil
        }
    }

    private static var covered: [(String, MapCoverage)]?
    private static let watching = NotificationCenter.default.addObserver(forName: .mapsChanged, object: nil, queue: .main) { _ in
        covered = nil
        walks = [:]
    }

    /// Each map's rectangle, top first, read again when the maps change: the readout asks at every frame of a move.
    private static func coverage() -> [(String, MapCoverage)] {
        _ = watching
        if let covered { return covered }
        let maps = MapFolder.index().maps.filter { !$0.leftOut }.compactMap { map -> (String, MapCoverage)? in
            guard let info = MapFolder.start(MapFolder.file(map.stem, .pmtiles), 127).flatMap({ MapFile.shared.info(header: $0.kotlin) }) else { return nil }
            return (map.stem, MapCoverage(stem: map.stem, southWest: info.southWest, northEast: info.northEast))
        }
        covered = maps
        return maps
    }

    private static func reader(_ url: URL) -> ReliefReader? {
        if let kept = readers[url.path] { return kept.1 }
        guard MapFolder.exists(url), let handle = try? FileHandle(forReadingFrom: url),
              let size = try? handle.seekToEnd() else { return nil }
        let reader = ReliefReader.companion.open(
            size: Int64(size),
            read: { offset, length in
                try? handle.seek(toOffset: UInt64(offset.int64Value))
                return (try? handle.read(upToCount: Int(length.int32Value)) ?? Data())?.kotlin ?? KotlinByteArray(size: 0)
            },
            gunzip: { Zip.gunzip($0.data)?.kotlin ?? KotlinByteArray(size: 0) },
            decode: { decode($0.data) }
        )
        readers[url.path] = (handle, reader)
        return reader
    }

    /// A tile's altitudes, row by row, from its PNG's red, green and blue (`Relief.meters`); `nil` if it is not a
    /// 256-pixel tile of 8-bit colours. The pixels are read as stored, with no colour management.
    private static func decode(_ png: Data) -> KotlinFloatArray? {
        let size = Int(Relief.shared.TILE_SIZE)
        guard let source = CGImageSourceCreateWithData(png as CFData, nil),
              let image = CGImageSourceCreateImageAtIndex(source, 0, [kCGImageSourceShouldCache: false] as CFDictionary),
              image.width == size, image.height == size, image.bitsPerComponent == 8,
              image.bitsPerPixel == 24 || image.bitsPerPixel == 32,
              let data = image.dataProvider?.data, let bytes = CFDataGetBytePtr(data) else { return nil }
        let step = image.bitsPerPixel / 8
        let alpha = image.alphaInfo
        let little = image.bitmapInfo.contains(.byteOrder32Little)
        // Where red, green and blue are in a pixel's bytes.
        var rgb = [alpha == .first || alpha == .premultipliedFirst || alpha == .noneSkipFirst ? 1 : 0]
        rgb += [rgb[0] + 1, rgb[0] + 2]
        if little, step == 4 { rgb = rgb.map { 3 - $0 } }
        let out = KotlinFloatArray(size: Int32(size * size))
        for y in 0 ..< size {
            let row = bytes + y * image.bytesPerRow
            for x in 0 ..< size {
                let p = row + x * step
                let whole = Int(p[rgb[0]]) * 256 + Int(p[rgb[1]]) - 32768
                let meters = Double(whole) + Double(p[rgb[2]]) / 256
                out.set(index: Int32(y * size + x), value: Float(meters))
            }
        }
        return out
    }
}

/// The ground in profile, start on the left, with the straight line between the two pairs of eyes: as Android's,
/// green when one end sees the other, yellow when the ground is in the way; in red night the theme's two reds (D-74).
struct GroundProfile: View {
    let ground: ReliefFiles.Ground
    let theme: MapTheme

    var body: some View {
        let p = Palette.of(theme)
        let red = theme == .redNight
        let clear = red ? p.ink : Color(argb: Design.shared.SIGHT_CLEAR)
        let blocked = red ? p.muted : Color(argb: Design.shared.SIGHT_BLOCKED)
        Canvas { c, size in
            let e = ground.elevations
            let from = e.first! + Terrain.shared.EYE_METERS
            let to = e.last! + Terrain.shared.EYE_METERS
            let low = e.min()!
            // A flat line would otherwise fill the whole height with a few metres of bumps.
            let span = max(max(e.max()!, from, to) - low, 20)
            func x(_ i: Int) -> CGFloat { size.width * CGFloat(i) / CGFloat(e.count - 1) }
            func y(_ m: Double) -> CGFloat { size.height * CGFloat(1 - (m - low) / span) }
            var path = Path()
            path.move(to: CGPoint(x: 0, y: size.height))
            for (i, m) in e.enumerated() { path.addLine(to: CGPoint(x: x(i), y: y(m))) }
            path.addLine(to: CGPoint(x: size.width, y: size.height))
            path.closeSubpath()
            c.fill(path, with: .color(p.ink.opacity(Double(Design.shared.GROUND_ALPHA))))
            var sight = Path()
            sight.move(to: CGPoint(x: 0, y: y(from)))
            sight.addLine(to: CGPoint(x: size.width, y: y(to)))
            c.stroke(sight, with: .color(ground.sight.visible ? clear : blocked), lineWidth: 2)
        }
        .frame(width: 190, height: 54)
        .padding(.vertical, 4)
    }
}

extension Sequence {
    func firstNotNil<T>(_ transform: (Element) -> T?) -> T? {
        for element in self { if let value = transform(element) { return value } }
        return nil
    }
}
