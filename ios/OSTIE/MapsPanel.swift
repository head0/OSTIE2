import OstieCore
import SwiftUI

/// The maps screen in the panel, as Android's `MapChooser.kt` (U1, D-82): *My maps* and *Download*, a heading above
/// each family, a line per map, the buttons of the selected line under the list. The lines, headings and buttons
/// come from the core (`ChooserState.Browsing`), as on Android.
extension PanelView {
    /// What the core makes of the maps on the phone, the catalogue and the sources, for this tab and this place in the tree.
    func browsing(_ tab: MapTab?, _ path: [String]) -> ChooserStateBrowsing {
        ChooserStateBrowsing(
            regions: downloads.catalogue?.regions,
            installed: mapIndex.maps.map { map in
                let parts = MapFolder.parts(map.stem)
                let info = MapFolder.start(MapFolder.file(map.stem, .pmtiles), 127).flatMap { MapFile.shared.info(header: $0.kotlin) }
                return OnPhone(map: map, present: parts.present, bytes: parts.bytes, vector: info?.vector ?? true)
            },
            sources: Sources.all().compactMap(Sources.source),
            selected: Int32(row), freeBytes: MapFolder.freeBytes(), offline: downloads.offline,
            message: nil, path: path, tab: tab
        )
    }

    @ViewBuilder func maps(_ tab: MapTab?, _ path: [String], _ p: Palette) -> some View {
        let state = browsing(tab, path)
        let rows = state.rows
        if path.isEmpty {
            HStack(spacing: 6) {
                ForEach([MapTab.mine, .download], id: \.self) { t in
                    Button { panel = .maps(t, []) } label: {
                        Text(t == .mine ? "My maps" : "Download").font(.system(size: 16, weight: .bold))
                            .foregroundStyle(t == state.shown ? p.panel : p.ink)
                            .frame(maxWidth: .infinity, minHeight: 44)
                            .background(t == state.shown ? p.accent : p.ink.opacity(0.12), in: RoundedRectangle(cornerRadius: 8))
                    }
                }
            }
            .padding(EdgeInsets(top: 6, leading: 10, bottom: 6, trailing: 10))
        }
        ForEach([notice, downloads.message, mapsMessage].compactMap { $0 }, id: \.self) { note($0, p) }
        // Why the list of regions is not there is read first, as on Android.
        if state.shown == .download {
            if downloads.catalogue == nil, downloads.offline {
                note("No connection: the ready-made regions cannot be listed. A map file can still be imported.", p)
                line("Try again") { downloads.readCatalogue() }
            } else if downloads.catalogue == nil {
                note("Looking for the maps…", p)
            }
        }
        ForEach(Array(rows.enumerated()), id: \.offset) { i, r in
            if let heading = MapChooserKt.headingAbove(row: r, before: i > 0 ? rows[i - 1] : nil) {
                HStack(spacing: 8) {
                    Rectangle().fill(p.accent).frame(width: 4)
                    Text(Self.headingText(heading).uppercased()).font(.system(size: 15, weight: .bold))
                }
                .fixedSize(horizontal: false, vertical: true)
                .padding(EdgeInsets(top: 12, leading: 14, bottom: 4, trailing: 14))
            }
            let (name, details) = rowText(r)
            line(name, sub: details.isEmpty ? nil : details.joined(separator: " · "), picked: i == row) {
                row = i
                mapsMessage = nil
            }
            if let entry = entryOf(r), let progress = downloads.progress[entry.id] {
                bar(progress ?? 0, p)
            }
        }
        if state.shown == .download, downloads.catalogue != nil {
            note("Downloaded once, then it works offline. Wi-Fi recommended.", p)
        }
        note("Free space on the phone: \(Self.size(state.freeBytes))", p)
    }

    /// The buttons of the selected line, as Android's A, Y, X and B, three to a line: in landscape every line costs a map.
    func mapButtons(_ state: ChooserStateBrowsing, _ p: Palette) -> some View {
        var list: [(String, Bool, () -> Void)] = []
        let current = state.current
        if let entry = entryOf(current), downloads.progress[entry.id] != nil {
            // While its region comes, the line's button stops it.
            list.append(("Cancel", true, { downloads.cancel(entry.id) }))
        } else if let action = state.action {
            list.append((Self.actionText(action), true, { act(action, current, state) }))
        }
        if let source = current as? MapRowSource {
            list.append(("Forget", false, { Sources.forget(source.source.name) }))
        }
        if let map = current as? MapRowInstalled {
            if let fix = map.fix, let entry = map.entry, downloads.progress[entry.id] == nil {
                // shortcut: the iPhone downloads the whole region again where Android fetches only the missing files;
                // fetch the parts alone when Downloads learns to add files to an installed map.
                let label = fix == .update ? "Update" : "Get what is missing"
                list.append(("\(label) · \(Self.size(entry.downloadBytes))", false, { downloads.start(entry) }))
            }
            list.append(("Delete", false, { panel = .deleteMap(map.map.stem) }))
        }
        if state.path.isEmpty {
            list.append(("Close", false, { panel = nil }))
        } else {
            list.append(("Back", false, { panel = .maps(MapTab.download, Array(state.path.dropLast())) }))
        }
        return VStack(spacing: 8) {
            ForEach(Array(stride(from: 0, to: list.count, by: 3)), id: \.self) { i in
                HStack(spacing: 8) {
                    ForEach(i ..< min(i + 3, list.count), id: \.self) { j in wide(list[j].0, p, filled: list[j].1, list[j].2) }
                }
            }
        }
        .padding(EdgeInsets(top: 8, leading: 14, bottom: 14, trailing: 14))
    }

    private func act(_ action: MapAction, _ current: MapRow?, _ state: ChooserStateBrowsing) {
        mapsMessage = nil
        switch current {
        case let map as MapRowInstalled: MapFolder.putOnTop(map.map.stem)
        case let group as MapRowGroup: panel = .maps(MapTab.download, state.path + [group.id])
        case let region as MapRowRegion: downloads.start(region.entry)
        case is MapRowImport: picking = true
        default:
            // A source and *Add a map source*: the next part of the iPhone app (iP6e, *Keep the map*).
            mapsMessage = "Cutting a view out of a map source, and adding a source by its address, come with a next version on iPhone. A map source file can be opened with Import a map file."
        }
    }

    /// Asked before a map is deleted, as on Android.
    @ViewBuilder func deleteMap(_ stem: String, _ p: Palette) -> some View {
        let name = mapIndex.maps.first { $0.stem == stem }?.name ?? ""
        Text("Delete the map \(name)?").font(.system(size: 18)).padding(EdgeInsets(top: 8, leading: 14, bottom: 4, trailing: 14))
        note("Its names, relief and contour lines go with it. A ready-made region can be downloaded again.", p)
        HStack(spacing: 8) {
            wide("Delete", p, filled: true) {
                MapFolder.delete(stem)
                panel = .maps(MapTab.mine, [])
            }
            wide("Cancel", p, filled: false) { panel = .maps(MapTab.mine, []) }
        }
        .padding(14)
    }

    private func note(_ text: String, _ p: Palette) -> some View {
        Text(text).font(.system(size: 14)).opacity(0.75).fixedSize(horizontal: false, vertical: true)
            .padding(EdgeInsets(top: 6, leading: 14, bottom: 2, trailing: 14))
    }

    /// Drawn in the panel's colours, so that red night stays red (D-74).
    private func bar(_ progress: Double, _ p: Palette) -> some View {
        GeometryReader { g in
            ZStack(alignment: .leading) {
                Capsule().fill(p.ink.opacity(0.2))
                Capsule().fill(p.accent).frame(width: g.size.width * min(max(progress, 0), 1))
            }
        }
        .frame(height: 6).padding(EdgeInsets(top: 0, leading: 14, bottom: 6, trailing: 14))
    }

    private func entryOf(_ row: MapRow?) -> CatalogueEntry? {
        (row as? MapRowRegion)?.entry ?? (row as? MapRowInstalled)?.entry
    }

    /// The name of a line in front, its details smaller under it, as Android's `rowText`.
    private func rowText(_ row: MapRow) -> (String, [String]) {
        switch row {
        case let map as MapRowInstalled:
            let downloading = map.entry.flatMap { downloads.progress[$0.id] }.map { "Downloading \(Int(($0 ?? 0) * 100)) %" }
            return (map.map.name, [
                map.top ? "Shown first" : nil,
                map.missing.isEmpty ? nil : "Missing: \(map.missing.map(Self.partText).joined(separator: ", "))",
                map.update ? "Update available" : nil,
                map.photo ? "Photo" : nil,
                downloading,
                Self.size(map.bytes),
                map.map.addedAt.map { DateFormatter.localizedString(from: Date(timeIntervalSince1970: Double($0.int64Value) / 1000), dateStyle: .medium, timeStyle: .none) },
            ].compactMap { $0 })
        case let group as MapRowGroup:
            return ("\(Self.groupName(group.id))  ›", [])
        case let region as MapRowRegion:
            let entry = region.entry
            let downloading = downloads.progress[entry.id].map { "Downloading \(Int(($0 ?? 0) * 100)) %" }
            return (entry.name, [
                mapIndex.maps.contains { $0.regionId == entry.id } ? "Installed" : nil,
                downloading ?? "\(entry.downloadBytes / 1_000_000) MB",
            ].compactMap { $0 })
        case let source as MapRowSource:
            let s = source.source
            // The zooms a source file gave (C7a); a typed source serves them all.
            let zooms = s.minZoom > 0 || s.maxZoom < TileSource.companion.MAX_ZOOM ? "zooms \(s.minZoom) to \(s.maxZoom)" : nil
            return (s.name, ["Cut this view", zooms].compactMap { $0 })
        case is MapRowImport: return ("Import a map file…", [])
        default: return ("Add a map source…", [])
        }
    }

    static func headingText(_ heading: MapHeading) -> String {
        switch heading {
        case .official: "Official maps"
        case .own: "My own maps"
        case .available: "Ready-made regions"
        default: "From a map source"
        }
    }

    static func actionText(_ action: MapAction) -> String {
        switch action {
        case .putOnTop: "Show first"
        case .openGroup: "Open"
        case .download: "Download"
        case .cut: "Cut"
        default: "Choose"
        }
    }

    static func partText(_ part: String) -> String {
        switch part {
        case MapPart.shared.NAMES: "names"
        case MapPart.shared.RELIEF: "relief"
        case MapPart.shared.CONTOURS: "contours"
        default: "map"
        }
    }

    /// A weight in megabytes, or in gigabytes from 1 GB, as on Android.
    static func size(_ bytes: Int64) -> String {
        bytes >= 1_000_000_000 ? "\(bytes / 1_000_000_000) GB" : "\((bytes + 999_999) / 1_000_000) MB"
    }

    /// The name of a group of the list of regions (D-82), as on Android; an id the app does not know, as written.
    // shortcut: English only, a copy of Android's names, until the iPhone app is translated.
    static func groupName(_ id: String) -> String {
        ["france": "France", "benelux": "Benelux", "belgium": "Belgium", "netherlands": "Netherlands", "luxembourg": "Luxembourg",
         "germany": "Germany", "switzerland": "Switzerland", "italy": "Italy", "spain": "Spain"][id] ?? id
    }
}
