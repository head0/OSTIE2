import OstieCore
import SQLite3
import SwiftUI

/// The names file of a map (F-21): places, streets and house numbers, searched offline. The SQL and how a row
/// becomes a result are the core's (`Names`), as on Android (`NamesIndex.kt`). Format: `docs/formats/names-file.md`.
final class NamesFile {
    private let db: OpaquePointer

    /// `nil` if the file is not a version 1 names file.
    init?(_ url: URL) {
        var db: OpaquePointer?
        guard sqlite3_open_v2(url.path, &db, SQLITE_OPEN_READONLY, nil) == SQLITE_OK, let db else { sqlite3_close(db); return nil }
        self.db = db
        var meta: [String: String] = [:]
        rows(Names.shared.META_SQL, []) { meta[Self.text($0, 0) ?? ""] = Self.text($0, 1) ?? "" }
        guard Names.shared.readable(meta: meta) else { sqlite3_close(db); return nil }
    }

    deinit { sqlite3_close(db) }

    /// Places first (cities, towns, villages…), then streets; nearest first within each kind.
    func find(_ text: String, near: LatLon, limit: Int32) -> [Hit] {
        guard let query = Names.shared.query(text: text) else { return [] }
        var hits: [Hit] = []
        // A damaged file finds nothing (`rows` stops); coordinates still work.
        rows(Names.shared.findSql(near: near, limit: limit), [query.match]) { s in
            hits.append(Names.shared.hit(
                query: query, id: sqlite3_column_int64(s, 0), kind: sqlite3_column_int(s, 1),
                name: Self.text(s, 2) ?? "", town: Self.text(s, 3),
                latMicro: sqlite3_column_int64(s, 4), lonMicro: sqlite3_column_int64(s, 5), near: near
            ) { street, number in self.house(street.int64Value, number) })
        }
        return hits
    }

    private func house(_ street: Int64, _ number: String) -> LatLon? {
        var at: LatLon?
        rows(Names.shared.houseSql(street: street), [number]) { s in
            at = LatLon(lat: Double(sqlite3_column_int64(s, 0)) / 1e6, lon: Double(sqlite3_column_int64(s, 1)) / 1e6)
        }
        return at
    }

    private func rows(_ sql: String, _ texts: [String], _ row: (OpaquePointer) -> Void) {
        var statement: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &statement, nil) == SQLITE_OK, let s = statement else {
            NSLog("OSTIE names file: %@", String(cString: sqlite3_errmsg(db)))
            return
        }
        defer { sqlite3_finalize(s) }
        let transient = unsafeBitCast(-1, to: sqlite3_destructor_type.self) // SQLite copies the text
        for (i, t) in texts.enumerated() { sqlite3_bind_text(s, Int32(i + 1), t, -1, transient) }
        while sqlite3_step(s) == SQLITE_ROW { row(s) }
    }

    private static func text(_ s: OpaquePointer, _ column: Int32) -> String? {
        sqlite3_column_text(s, column).map { String(cString: $0) }
    }
}

/// "Search and go to" (F-21): what is typed, what it found, and how to go there. As on Android (`MainActivity`).
final class Finder: ObservableObject {
    static let maxHits: Int32 = 20
    static let goToMinZoom = 13.0

    @Published var query = ""
    @Published var hits: [Hit] = []
    private var names: [NamesFile] = []

    /// Opened again each time: the maps, and their names, may have changed since. The upper map first.
    func open(near: LatLon?) {
        names = MapFolder.index().maps.filter { !$0.leftOut }.compactMap { NamesFile(MapFolder.file($0.stem, .names)) }
        type(query, near: near)
    }

    func close() { names = [] }

    /// Coordinates read from `text`, then the places, streets and addresses of every map, a place in two maps once.
    // shortcut: the names files are read on the main thread, as on Android, a few milliseconds per key typed;
    // move it off if typing ever stutters.
    func type(_ text: String, near: LatLon?) {
        query = text
        guard let near else { hits = []; return }
        let named = Search.shared.merge(perMap: names.map { $0.find(text, near: near, limit: Self.maxHits) }, limit: Self.maxHits)
        hits = Array((Search.shared.find(query: text, near: near, places: []) + named).prefix(Int(Self.maxHits)))
    }
}

/// One line to type or paste into, the results under it, at the top of the screen so the keyboard does not cover it.
/// **123** opens the search's own digit pad, keys big enough for gloves, in place of the phone's keyboard; **ABC**
/// brings the letters back. As Android's `SearchPanel.kt`.
struct SearchPanel: View {
    @ObservedObject var finder: Finder
    let near: LatLon?
    let theme: MapTheme
    let onGo: (Hit) -> Void
    let onClose: () -> Void
    // The launch argument `-pad YES` opens the search on its digit pad (screenshots on the simulator).
    @State private var digits = UserDefaults.standard.bool(forKey: "pad")
    @FocusState private var typing: Bool
    @Environment(\.verticalSizeClass) private var height

    var body: some View {
        let p = Palette.of(theme)
        let landscape = height == .compact
        let text = Binding(get: { finder.query }, set: { finder.type($0, near: near) })
        let field = HStack(spacing: 8) {
            TextField("", text: text, prompt: Text("MGRS, 47 12-7, lat lon, a place, an address").foregroundStyle(p.muted))
                .font(.system(size: Look.text)).monospacedDigit().foregroundStyle(p.ink).tint(p.ink)
                .autocorrectionDisabled().textInputAutocapitalization(.never).submitLabel(.search)
                .focused($typing)
                .onSubmit { if let first = finder.hits.first { onGo(first) } }
                .padding(.horizontal, 10).frame(height: Look.button)
                .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
            button(digits ? "ABC" : "123", p) { digits.toggle(); typing = !digits }
            // In landscape the phone's keyboard leaves little height: no header, the close is on this line.
            if landscape { button("✕", p, onClose) }
        }
        .padding(.horizontal, 10).padding(.vertical, 6)
        let results = VStack(alignment: .leading, spacing: 0) {
            if finder.hits.isEmpty && !finder.query.trimmingCharacters(in: .whitespaces).isEmpty {
                Text("Nothing found").font(.system(size: Look.small)).foregroundStyle(p.muted).padding(Look.padding)
            }
            ScrollView {
                LazyVStack(spacing: 0) {
                    ForEach(finder.hits.indices, id: \.self) { i in
                        let hit = finder.hits[i]
                        Button { onGo(hit) } label: {
                            HStack {
                                Text(hit.title).lineLimit(1)
                                Spacer()
                                Text(Search.shared.distanceText(meters: hit.distanceMeters)).foregroundStyle(p.muted)
                            }
                            .font(.system(size: Look.text)).monospacedDigit().foregroundStyle(p.ink)
                            .padding(.horizontal, Look.padding).frame(minHeight: Look.button).contentShape(Rectangle())
                        }
                    }
                }
            }
        }
        VStack(spacing: 0) {
            if !landscape {
                HStack {
                    Text("Search").font(.system(size: Look.text, weight: .bold)).foregroundStyle(p.ink)
                    Spacer()
                    button("✕", p, onClose)
                }
                .padding(EdgeInsets(top: 6, leading: 14, bottom: 0, trailing: 10))
            }
            if digits && landscape {
                // Side by side, so that the results keep the height of the screen.
                HStack(alignment: .top, spacing: 0) {
                    VStack(spacing: 0) { field; results }
                    pad(p).frame(width: 280)
                }
            } else {
                field
                if digits { pad(p) }
                results
            }
        }
        .background(p.panel, in: RoundedRectangle(cornerRadius: Look.corner))
        .onAppear { typing = !digits }
    }

    private func pad(_ p: Palette) -> some View {
        VStack(spacing: 6) {
            ForEach(SearchPad.shared.ROWS, id: \.self) { row in
                HStack(spacing: 6) {
                    ForEach(row, id: \.self) { key in
                        Button { finder.type(SearchPad.shared.typed(text: finder.query, key: key), near: near) } label: {
                            Text(key).font(.system(size: Look.big * 1.3, weight: .bold)).foregroundStyle(p.ink)
                                .frame(maxWidth: .infinity).frame(height: Look.digitKey) // for gloves (D-64)
                                .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
                        }
                    }
                }
            }
        }
        .padding(8)
    }

    private func button(_ label: String, _ p: Palette, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label).font(.system(size: Look.text, weight: .bold)).foregroundStyle(p.ink)
                .frame(minWidth: 56, minHeight: Look.button)
                .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
        }
    }
}
