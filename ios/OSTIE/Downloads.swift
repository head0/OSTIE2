import CryptoKit
import Foundation
import OstieCore

/// Gets region maps from the catalogue (D-23), as Android's `MapDownloader`: the catalogue, then each region's map,
/// names, relief and contours from the addresses the catalogue gives, each checked against its checksum. The only
/// network of the app: these sessions are not under `NoNetwork`, and they open nothing but those addresses.
///
/// The files come through iOS's background downloads: they go on with the phone locked or OSTIE in the background,
/// and after OSTIE was swiped away they resume where they stopped when it opens again. What a region still waits
/// for is kept in `Application Support/downloads/` (`<id>.json`, the catalogue it came from; `<id>.<part>`, each
/// file arrived), so that a download outlives the app. All on the main thread.
final class Downloads: NSObject, ObservableObject, URLSessionDownloadDelegate {
    static let shared = Downloads()

    /// The catalogue's regions, `nil` until it has answered.
    @Published var catalogue: Catalogue?
    @Published var offline = false
    /// Each region downloading, by id: 0 to 1, or `nil` while its size is unknown or its files are checked.
    @Published var progress: [String: Double?] = [:]
    /// What the last download came to, for the maps screen.
    @Published var message: String?

    /// Given by iOS when it woke OSTIE for finished downloads: called once they are put away.
    var backgroundDone: (() -> Void)?

    private var catalogueText: String?
    private var written: [Int: (region: String, bytes: Int64)] = [:]
    private var installing = Set<String>()

    private lazy var session: URLSession = {
        let configuration = URLSessionConfiguration.background(withIdentifier: "org.ostie.app.maps")
        configuration.sessionSendsLaunchEvents = true
        return URLSession(configuration: configuration, delegate: self, delegateQueue: .main)
    }()

    private static let pending: URL = {
        let url = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0].appendingPathComponent("downloads")
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        return url
    }()

    private static func file(_ region: String, _ part: String) -> URL { pending.appendingPathComponent("\(region).\(part)") }

    /// Reads the catalogue, at the address of the core's settings (D-24). Without a connection: `offline`.
    func readCatalogue() {
        let request = URLRequest(url: URL(string: MapSettings.shared.CATALOGUE_URL)!, timeoutInterval: 15)
        URLSession(configuration: .ephemeral).dataTask(with: request) { data, response, _ in
            let text = (response as? HTTPURLResponse)?.statusCode == 200 ? data.flatMap { String(data: $0, encoding: .utf8) } : nil
            let catalogue = text.flatMap { try? MapCatalogue.shared.parse(text: $0) }
            DispatchQueue.main.async {
                self.catalogueText = text
                self.catalogue = catalogue
                self.offline = catalogue == nil
                // The launch argument `-download <id>` starts that region once the catalogue is read (screenshots on the simulator).
                if let id = UserDefaults.standard.string(forKey: "download"), let entry = catalogue?.regions.first(where: { $0.id == id }) {
                    self.start(entry)
                }
            }
        }.resume()
    }

    /// Starts a region: its files all at once. Nothing is downloaded without a touch (D-23, D-53).
    func start(_ entry: CatalogueEntry) {
        guard let text = catalogueText, progress[entry.id] == nil else { return }
        try? text.write(to: Self.file(entry.id, "json"), atomically: true, encoding: .utf8)
        message = nil
        progress[entry.id] = 0
        for (part, file) in entry.parts() {
            try? FileManager.default.removeItem(at: Self.file(entry.id, part))
            guard let url = URL(string: file.url) else { continue }
            let task = session.downloadTask(with: url)
            task.taskDescription = "\(entry.id) \(part)"
            task.resume()
        }
    }

    func cancel(_ region: String) {
        session.getAllTasks { tasks in
            DispatchQueue.main.async {
                tasks.filter { $0.taskDescription?.hasPrefix("\(region) ") == true }.forEach { $0.cancel() }
                self.forget(region)
            }
        }
    }

    /// At launch and back in front: whatever iOS finished meanwhile is put away, and a region whose transfers were
    /// lost (OSTIE swiped away before iOS kept them) starts again.
    func settle() {
        _ = session // created now, so that iOS hands over what it did meanwhile
        session.getAllTasks { tasks in
            DispatchQueue.main.async {
                let running = Set(tasks.filter { $0.state != .completed }.compactMap { $0.taskDescription?.split(separator: " ").first.map(String.init) })
                for region in self.regions() where !running.contains(region) { self.finish(region, restartLost: true) }
            }
        }
    }

    private func regions() -> [String] {
        ((try? FileManager.default.contentsOfDirectory(atPath: Self.pending.path)) ?? [])
            .filter { $0.hasSuffix(".json") }.map { String($0.dropLast(".json".count)) }
    }

    private func entry(_ region: String) -> CatalogueEntry? {
        guard let text = try? String(contentsOf: Self.file(region, "json"), encoding: .utf8),
              let catalogue = try? MapCatalogue.shared.parse(text: text) else { return nil }
        return catalogue.regions.first { $0.id == region }
    }

    /// Once no file of the region is on its way: the map checked and installed with the files that arrived right.
    private func finish(_ region: String, restartLost: Bool = false) {
        guard !installing.contains(region) else { return }
        guard let entry = entry(region) else { return forget(region) }
        let parts = entry.parts()
        let arrived = parts.keys.filter { FileManager.default.fileExists(atPath: Self.file(region, $0).path) }
        let failed = parts.keys.filter { FileManager.default.fileExists(atPath: Self.file(region, "\($0).failed").path) }
        let lost = parts.filter { !arrived.contains($0.key) && !failed.contains($0.key) }
        if restartLost, !lost.isEmpty {
            progress[region] = progress[region] ?? 0
            for (part, file) in lost {
                guard let url = URL(string: file.url) else { continue }
                let task = session.downloadTask(with: url)
                task.taskDescription = "\(region) \(part)"
                task.resume()
            }
            return
        }
        installing.insert(region)
        progress[region] = .some(nil)
        DispatchQueue.global(qos: .userInitiated).async {
            // Checked off the main thread: a region's files can weigh a gigabyte.
            let right = Set(arrived.filter { Self.sha256(Self.file(region, $0)) == parts[$0]?.sha256.lowercased() })
            let map = Self.file(region, MapPart.shared.MAP)
            let sound = right.contains(MapPart.shared.MAP) && MapFolder.fault(map) == nil
            NSLog("OSTIE region %@: arrived %@, right %@, failed %@", region, arrived.sorted(), right.sorted(), failed.sorted())
            DispatchQueue.main.async {
                self.installing.remove(region)
                if sound {
                    var beside: [MapFolder.Ending: URL] = [:]
                    for part in right where part != MapPart.shared.MAP { beside[MapFolder.ending(part)] = Self.file(region, part) }
                    MapFolder.add(map, name: entry.name, entry: entry, beside: beside)
                    let missing = Set(parts.keys).subtracting(right)
                    self.message = missing.isEmpty ? "\(entry.name) is on the phone."
                        : "\(entry.name) is on the phone, without its \(missing.sorted().joined(separator: ", "))."
                } else {
                    self.message = arrived.contains(MapPart.shared.MAP)
                        ? "\(entry.name): the map arrived damaged. Try again."
                        : "\(entry.name) could not be downloaded. Try again."
                }
                self.forget(region)
            }
        }
    }

    private func forget(_ region: String) {
        progress[region] = nil
        for name in (try? FileManager.default.contentsOfDirectory(atPath: Self.pending.path)) ?? [] where name.hasPrefix("\(region).") {
            try? FileManager.default.removeItem(at: Self.pending.appendingPathComponent(name))
        }
    }

    private static func sha256(_ url: URL) -> String? {
        guard let handle = try? FileHandle(forReadingFrom: url) else { return nil }
        defer { try? handle.close() }
        var hash = SHA256()
        while let chunk = try? handle.read(upToCount: 1 << 20), !chunk.isEmpty { hash.update(data: chunk) }
        return hash.finalize().map { String(format: "%02x", $0) }.joined()
    }

    private func described(_ task: URLSessionTask) -> (region: String, part: String)? {
        guard let words = task.taskDescription?.split(separator: " "), words.count == 2 else { return nil }
        return (String(words[0]), String(words[1]))
    }

    // MARK: URLSessionDownloadDelegate

    func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didFinishDownloadingTo location: URL) {
        guard let (region, part) = described(downloadTask) else { return }
        // The file must be moved before this returns: iOS deletes it right after.
        if let status = (downloadTask.response as? HTTPURLResponse)?.statusCode, status == 200 {
            MapFolder.move(location, to: Self.file(region, part))
        } else {
            NSLog("OSTIE download of %@ answered %d", downloadTask.taskDescription ?? "?", (downloadTask.response as? HTTPURLResponse)?.statusCode ?? -1)
            FileManager.default.createFile(atPath: Self.file(region, "\(part).failed").path, contents: nil)
        }
    }

    func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didWriteData _: Int64, totalBytesWritten: Int64, totalBytesExpectedToWrite _: Int64) {
        guard let (region, _) = described(downloadTask), let entry = entry(region) else { return }
        written[downloadTask.taskIdentifier] = (region, totalBytesWritten)
        let done = written.values.filter { $0.region == region }.reduce(0) { $0 + $1.bytes }
        progress[region] = min(1, Double(done) / Double(max(1, entry.downloadBytes)))
    }

    func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        written[task.taskIdentifier] = nil
        guard let (region, part) = described(task) else { return }
        if let error = error as NSError? {
            NSLog("OSTIE download of %@ stopped: %@", task.taskDescription ?? "?", "\(error)")
            let info = error.userInfo
            if let data = info[NSURLSessionDownloadTaskResumeData] as? Data, info[NSURLErrorBackgroundTaskCancelledReasonKey] != nil {
                // Stopped by iOS (OSTIE swiped away): goes on from where it was.
                let again = session.downloadTask(withResumeData: data)
                again.taskDescription = task.taskDescription
                again.resume()
                progress[region] = progress[region] ?? 0
                return
            }
            if error.code == NSURLErrorCancelled, progress[region] == nil { return } // cancelled from the maps screen
            if info[NSURLErrorBackgroundTaskCancelledReasonKey] == nil {
                FileManager.default.createFile(atPath: Self.file(region, "\(part).failed").path, contents: nil)
            }
        }
        session.getAllTasks { tasks in
            DispatchQueue.main.async {
                if !tasks.contains(where: { $0.state != .completed && $0.taskDescription?.hasPrefix("\(region) ") == true }) {
                    self.finish(region, restartLost: true)
                }
            }
        }
    }

    func urlSessionDidFinishEvents(forBackgroundURLSession session: URLSession) {
        backgroundDone?()
        backgroundDone = nil
    }
}
