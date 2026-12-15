import Foundation
import OstieCore
import zlib

/// Where the maps live on the iPhone: `Documents/maps/`, seen in the Files app under *On My iPhone → OSTIE → maps*,
/// laid out as on Android (D-53, `docs/formats/maps-index.md`): `<stem>.pmtiles` and its `.names`, `.relief`,
/// `.contours`, with `index.json` for their names and order. All calls on the main thread.
enum MapFolder {
    static let documents = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
    static let folder = documents.appendingPathComponent("maps")
    private static var indexFile: URL { folder.appendingPathComponent("index.json") }

    enum Ending: String, CaseIterable { case pmtiles, names, relief, contours }

    static func ending(_ part: String) -> Ending {
        switch part {
        case MapPart.shared.NAMES: .names
        case MapPart.shared.RELIEF: .relief
        case MapPart.shared.CONTOURS: .contours
        default: .pmtiles
        }
    }

    static func file(_ stem: String, _ ending: Ending) -> URL { folder.appendingPathComponent("\(stem).\(ending.rawValue)") }

    static func exists(_ url: URL) -> Bool { FileManager.default.fileExists(atPath: url.path) }

    /// The index as the folder says it is, written back if the folder changed it (a map found, a file gone).
    static func index() -> MapIndex {
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let read = (try? String(contentsOf: indexFile, encoding: .utf8)).map { MapIndex.companion.decode(text: $0) } ?? MapIndex(maps: [], retired: [], version: MapIndex.companion.VERSION)
        var onDisk: [String: KotlinLong] = [:]
        for name in (try? FileManager.default.contentsOfDirectory(atPath: folder.path)) ?? [] where name.hasSuffix(".pmtiles") {
            let url = folder.appendingPathComponent(name)
            let date = (try? url.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate) ?? Date()
            onDisk[String(name.dropLast(".pmtiles".count))] = KotlinLong(value: Int64(date.timeIntervalSince1970 * 1000))
        }
        let settled = read.settle(onDisk: onDisk) { dateName(Date(timeIntervalSince1970: Double($0.int64Value) / 1000)) }
        if settled != read || !exists(indexFile) { write(settled) }
        return settled
    }

    static func write(_ index: MapIndex) {
        do {
            try index.encode().write(to: indexFile, atomically: true, encoding: .utf8)
        } catch {
            // The previous index stays whole; a map file it misses is found again by `index()`.
            NSLog("OSTIE could not write the maps index: %@", "\(error)")
        }
        NotificationCenter.default.post(name: .mapsChanged, object: nil)
    }

    static func dateName(_ date: Date) -> String { DateFormatter.localizedString(from: date, dateStyle: .medium, timeStyle: .short) }

    /// Installs a checked map file on top under a new stem (MapLibre crashes if a file it draws changes under the same
    /// name), with the files that go `beside` it; a region replaces its earlier copy. Returns `false` if the map could
    /// not be moved.
    @discardableResult
    static func add(_ file: URL, name: String, entry: CatalogueEntry? = nil, beside: [Ending: URL] = [:], attribution: String? = nil,
                     source: String? = nil) -> Bool {
        let index = index()
        let stem = "\(MapIndex.companion.STEM_PREFIX)\(Int64(Date().timeIntervalSince1970 * 1000))"
        guard move(file, to: self.file(stem, .pmtiles)) else { return false }
        for (ending, url) in beside { move(url, to: self.file(stem, ending)) }
        let map = InstalledMap(
            stem: stem, name: entry?.name ?? name, regionId: entry?.id, catalogued: entry?.shas(),
            seeThrough: .opaque, linesOnly: false, leftOut: false, attribution: attribution, source: source
        )
        write(index.install(map: map))
        NotificationCenter.default.post(name: .showMap, object: stem)
        return true
    }

    @discardableResult
    static func move(_ from: URL, to: URL) -> Bool {
        try? FileManager.default.removeItem(at: to)
        do {
            try FileManager.default.moveItem(at: from, to: to)
            return true
        } catch {
            NSLog("OSTIE could not move %@: %@", from.lastPathComponent, "\(error)")
            return false
        }
    }

    static func putOnTop(_ stem: String) { write(index().putOnTop(stem: stem)) }

    /// Out of the list; its files go at the next launch, as the style on screen may still read them.
    static func delete(_ stem: String) { write(index().delete(stem: stem)) }

    /// Deletes the files of replaced and deleted maps. Called at launch only, before any style reads them.
    // shortcut: Android deletes them as soon as the new style is up; here they wait for the next launch.
    static func removeRetired() {
        let index = index()
        for stem in index.retired { for ending in Ending.allCases { try? FileManager.default.removeItem(at: file(stem, ending)) } }
        if !index.retired.isEmpty { write(index.deleted()) }
    }

    /// What a map file's parts weigh on the phone, and which parts are there.
    static func parts(_ stem: String) -> (present: Set<String>, bytes: Int64) {
        var present = Set<String>()
        var bytes: Int64 = 0
        for part in MapPart.shared.ALL {
            let url = file(stem, ending(part))
            if let size = try? url.resourceValues(forKeys: [.fileSizeKey]).fileSize {
                present.insert(part)
                bytes += Int64(size)
            }
        }
        return (present, bytes)
    }

    static func freeBytes() -> Int64 {
        (try? documents.resourceValues(forKeys: [.volumeAvailableCapacityForImportantUsageKey]).volumeAvailableCapacityForImportantUsage) ?? 0
    }

    /// Maps put straight into OSTIE's folder with Finder or the Files app (and those of iP1 to iP3, read from there):
    /// each `<name>.pmtiles` of Documents goes into the maps with its `<name>.relief.pmtiles` and
    /// `<name>.contours.pmtiles`. A file that is not a sound map stays where it is.
    static func takeLooseMaps() {
        let names = (try? FileManager.default.contentsOfDirectory(atPath: documents.path)) ?? []
        for name in names.sorted() where name.hasSuffix(".pmtiles") && name.split(separator: ".").count == 2 {
            let base = String(name.dropLast(".pmtiles".count))
            let url = documents.appendingPathComponent(name)
            var beside: [Ending: URL] = [:]
            for ending in [Ending.relief, .contours] {
                let url = documents.appendingPathComponent("\(base).\(ending.rawValue).pmtiles")
                if exists(url) { beside[ending] = url }
            }
            guard fault(url) == nil, add(url, name: base, beside: beside) else {
                NSLog("OSTIE left %@ where it is: not a sound map", name)
                continue
            }
        }
    }

    /// What is wrong with a map file, or `nil` when it holds together (D-63): the core's check, as on Android.
    static func fault(_ url: URL) -> MapFault? {
        guard let handle = try? FileHandle(forReadingFrom: url),
              let size = try? handle.seekToEnd() else { return MapFault.notPmtiles }
        defer { try? handle.close() }
        return MapFile.shared.check(
            size: Int64(size),
            read: { offset, length in
                try? handle.seek(toOffset: UInt64(offset.int64Value))
                return (try? handle.read(upToCount: Int(length.int32Value)) ?? Data())?.kotlin ?? KotlinByteArray(size: 0)
            },
            gunzip: { Zip.gunzip($0.data)?.kotlin ?? KotlinByteArray(size: 0) }
        )
    }

    /// The first bytes of a file, fewer if it is shorter.
    static func start(_ url: URL, _ count: Int) -> Data? {
        guard let handle = try? FileHandle(forReadingFrom: url) else { return nil }
        defer { try? handle.close() }
        return try? handle.read(upToCount: count)
    }
}

extension Notification.Name {
    /// The list of maps changed: the map screen draws again.
    static let mapsChanged = Notification.Name("ostie.mapsChanged")
    /// A map was just installed: the map screen shows it (its stem is the object).
    static let showMap = Notification.Name("ostie.showMap")
}

extension Data {
    var kotlin: KotlinByteArray {
        let bytes = KotlinByteArray(size: Int32(count))
        for (i, byte) in enumerated() { bytes.set(index: Int32(i), value: Int8(bitPattern: byte)) }
        return bytes
    }
}

extension KotlinByteArray {
    var data: Data { Data((0 ..< size).map { UInt8(bitPattern: get(index: $0)) }) }
}

/// gzip, for the directories of a PMTiles file (zlib, which iOS has).
enum Zip {
    static func gzip(_ data: Data) -> Data { run(data, deflating: true) ?? Data() }
    static func gunzip(_ data: Data) -> Data? { run(data, deflating: false) }

    private static func run(_ input: Data, deflating: Bool) -> Data? {
        var stream = z_stream()
        let size = Int32(MemoryLayout<z_stream>.size)
        // 15 + 16: a gzip wrapper rather than zlib's own.
        let started = deflating
            ? deflateInit2_(&stream, Z_DEFAULT_COMPRESSION, Z_DEFLATED, 15 + 16, 8, Z_DEFAULT_STRATEGY, ZLIB_VERSION, size)
            : inflateInit2_(&stream, 15 + 16, ZLIB_VERSION, size)
        guard started == Z_OK else { return nil }
        defer { _ = deflating ? deflateEnd(&stream) : inflateEnd(&stream) }
        var input = input
        var output = Data()
        var buffer = [UInt8](repeating: 0, count: 1 << 16)
        let status: Int32 = input.withUnsafeMutableBytes { (inBytes: UnsafeMutableRawBufferPointer) -> Int32 in
            stream.next_in = inBytes.bindMemory(to: Bytef.self).baseAddress
            stream.avail_in = uInt(inBytes.count)
            var status: Int32 = Z_OK
            repeat {
                status = buffer.withUnsafeMutableBytes { out -> Int32 in
                    stream.next_out = out.bindMemory(to: Bytef.self).baseAddress
                    stream.avail_out = uInt(out.count)
                    return deflating ? deflate(&stream, Z_FINISH) : inflate(&stream, Z_NO_FLUSH)
                }
                output.append(buffer, count: buffer.count - Int(stream.avail_out))
            } while status == Z_OK
            return status
        }
        return status == Z_STREAM_END ? output : nil
    }
}
