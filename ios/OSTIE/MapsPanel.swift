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
                        Text(t == .mine ? "My maps" : "Download").font(.system(size: Look.text, weight: .bold))
                            .foregroundStyle(t == state.shown ? p.accentInk : p.ink)
                            .frame(maxWidth: .infinity, minHeight: Look.button)
                            .background(t == state.shown ? p.accent : p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
                    }
                }
            }
            .padding(EdgeInsets(top: 6, leading: 10, bottom: 6, trailing: 10))
        }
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
                    Text(Self.headingText(heading).uppercased()).font(.system(size: Look.small, weight: .bold))
                }
                .fixedSize(horizontal: false, vertical: true)
                .padding(EdgeInsets(top: 12, leading: 14, bottom: 4, trailing: 14))
            }
            let (name, details) = rowText(r)
            line(name, sub: details.isEmpty ? nil : details.joined(separator: " · "), picked: i == row) {
                row = i
                mapsMessage = nil
            }
            .id(i)
            if let entry = entryOf(r), let progress = downloads.progress[entry.id] {
                bar(progress ?? 0, p)
            }
        }
        if state.shown == .download, downloads.catalogue != nil {
            note("Downloaded once, then it works offline. Wi-Fi recommended.", p)
        }
        note("Free space on the phone: \(Self.size(state.freeBytes))", p)
    }

    /// Opened by *Keep the map*: on the first source, past the regions, as Android's `open`.
    func selectFirstSource() {
        guard notice != nil, case let .maps(tab, path) = panel else { return }
        row = browsing(tab, path).rows.firstIndex { $0 is MapRowSource || $0 is MapRowAddSource } ?? 0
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
        return VStack(alignment: .leading, spacing: 8) {
            // Out of the scrolled list, so that they are seen however long the list is, as on Android (C7a).
            ForEach([notice, downloads.message, mapsMessage].compactMap { $0 }, id: \.self) {
                Text($0).font(.system(size: Look.small)).foregroundStyle(p.muted).fixedSize(horizontal: false, vertical: true)
            }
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
        case let source as MapRowSource:
            if let area = Self.view(source.source, here) {
                panel = .cut(source.source, area)
            } else {
                mapsMessage = "The download did not work. Try again."
            }
        default:
            sourceName = ""
            sourceAddress = ""
            panel = .addSource
        }
    }

    /// The area to cut: what the map shows now, from its zoom to a few levels closer (`CutPlan`), as on Android.
    static func view(_ source: TileSource, _ here: Here) -> TileArea? {
        guard let map = here.map else { return nil }
        let seen = map.visibleCoordinateBounds
        return CutPlan.shared.area(source: source, southWest: Here.latLon(seen.sw), northEast: Here.latLon(seen.ne),
                                   zoom: map.zoomLevel)
    }

    /// How much the area is before anything is downloaded (F-25), then the cut and its progress, as Android's cut screen.
    func cut(_ source: TileSource, _ area: TileArea, _ p: Palette) -> some View {
        VStack(alignment: .leading, spacing: 0) { cutContent(source, area, p) }
        // A few tiles weighed once, when the screen opens on this view, as on Android.
        .task(id: "\(source.name) \(area.southWest) \(area.northEast) \(area.minZoom)") {
            tileBytes = nil
            let bytes = await cutter.tileBytes(source, area)
            guard case .cut = panel else { return }
            if let bytes {
                tileBytes = bytes
                // The launch argument `-cutGo YES` then touches *Download* (the cut tested on the simulator).
                if UserDefaults.standard.bool(forKey: "cutGo"), !CutPlan.shared.tooMany(area: area) { startCut(source, area) }
            } else {
                panel = .maps(MapTab.download, [])
                // After the panel's change, which clears the last message.
                DispatchQueue.main.async { mapsMessage = "This source gave no map image for this area. Check its address." }
            }
        }
    }

    private func startCut(_ source: TileSource, _ area: TileArea) {
        mapsMessage = nil
        cutter.cut(source, area) { result in
            switch result {
            case let .installed(missing, total):
                panel = nil
                // A cut with holes says so (D-63, audit finding 6).
                here.show(missing > 0 ? "Map installed with holes: \(missing) of its \(total) tiles are missing." : "Map installed")
            case .nothing: mapsMessage = "This source gave no map image for this area. Check its address."
            case .failed: mapsMessage = "The download did not work. Try again."
            }
        }
    }

    @ViewBuilder private func cutContent(_ source: TileSource, _ area: TileArea, _ p: Palette) -> some View {
        if let running = cutter.running {
            Text("Downloading \(running.name)… \(Int(running.progress * 100)) %").font(.system(size: Look.text))
                .padding(EdgeInsets(top: 8, leading: 14, bottom: 4, trailing: 14))
            bar(running.progress, p)
            note("Keep OSTIE on the screen: the cut waits while OSTIE is away, and goes on when you come back.", p)
            wide("Cancel", p, filled: false) { cutter.cancel() }.padding(14)
        } else {
            let tiles = area.count()
            let tooMany = CutPlan.shared.tooMany(area: area)
            let latitude = (area.southWest.lat + area.northEast.lat) / 2
            note("The area is what the map shows now.", p)
            HStack(spacing: 8) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("From: \(Self.detail(area.minZoom, latitude))")
                    Text("To: \(Self.detail(area.maxZoom, latitude))")
                }
                .font(.system(size: Look.text)).frame(maxWidth: .infinity, alignment: .leading)
                wide("▲", p, filled: false) { panel = .cut(source, CutPlan.shared.detail(area: area, source: source, by: 1)) }.frame(width: 64)
                wide("▼", p, filled: false) { panel = .cut(source, CutPlan.shared.detail(area: area, source: source, by: -1)) }.frame(width: 64)
            }
            .padding(EdgeInsets(top: 6, leading: 14, bottom: 6, trailing: 14))
            Text(tileBytes.map { "\(tiles) tiles, about \(max(1, $0 * tiles / 1_000_000)) MB" } ?? "\(tiles) tiles, measuring…")
                .font(.system(size: Look.text)).padding(.horizontal, 14)
            if tooMany { note("Too much: ask for less detail, or zoom the map in first.", p) }
            note("Check the provider's terms of use.", p)
            if let mapsMessage { note(mapsMessage, p) }
            HStack(spacing: 8) {
                if !tooMany {
                    wide("Download", p, filled: true) { startCut(source, area) }
                }
                wide("Back", p, filled: false) { panel = .maps(MapTab.download, []) }
            }
            .padding(14)
        }
    }

    /// One end of a cut's detail, in words and in ground metres per point (D-62), as on Android.
    static func detail(_ zoom: Int32, _ latitude: Double) -> String {
        let words = switch CutDetail.companion.of(zoom: zoom) {
        case .wide: "wide view, towns and main roads"
        case .area: "area, villages and roads"
        case .ground: "terrain, tracks and buildings"
        case .fine: "fine, houses and footpaths"
        default: "very fine, single trees and cars"
        }
        let metres = CutDetail.companion.metresPerPoint(zoom: zoom, latitude: latitude)
        return "\(words) (\(NumberFormatter.localizedString(from: NSNumber(value: metres), number: .decimal)) m per point)"
    }

    /// Typing a source in (F-24), as Android's form: a name and an https address with {z}, {x} and {y}.
    @ViewBuilder func addSource(_ p: Palette) -> some View {
        note("A map server, by its address, with {z}, {x} and {y} where the numbers of a tile go.", p)
        VStack(spacing: 10) {
            TextField("", text: $sourceName, prompt: Text("Name").foregroundStyle(p.muted))
            TextField("", text: $sourceAddress, prompt: Text("https://…/{z}/{x}/{y}.png").foregroundStyle(p.muted))
                .keyboardType(.URL).textInputAutocapitalization(.never).autocorrectionDisabled()
        }
        .font(.system(size: Look.text)).textFieldStyle(.plain)
        .padding(EdgeInsets(top: 6, leading: 14, bottom: 0, trailing: 14))
        .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner)).padding(.horizontal, 10)
        note("Check the provider's terms of use.", p)
        if let mapsMessage { note(mapsMessage, p) }
        HStack(spacing: 8) {
            wide("Add", p, filled: true) {
                let source = TileSource(name: sourceName.trimmingCharacters(in: .whitespaces),
                                        template: sourceAddress.trimmingCharacters(in: .whitespaces),
                                        minZoom: 0, maxZoom: TileSource.companion.MAX_ZOOM)
                guard source.isValid else {
                    mapsMessage = "It takes a name, and an address that starts with https:// and contains {z}, {x} and {y}."
                    return
                }
                _ = Sources.add(source)
                panel = .maps(MapTab.download, [])
            }
            wide("Back", p, filled: false) { panel = .maps(MapTab.download, []) }
        }
        .padding(14)
    }

    /// Asked before a map is deleted, as on Android.
    @ViewBuilder func deleteMap(_ stem: String, _ p: Palette) -> some View {
        let name = mapIndex.maps.first { $0.stem == stem }?.name ?? ""
        Text("Delete the map \(name)?").font(.system(size: Look.text)).padding(EdgeInsets(top: 8, leading: 14, bottom: 4, trailing: 14))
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
        Text(text).font(.system(size: Look.small)).foregroundStyle(p.muted).fixedSize(horizontal: false, vertical: true)
            .padding(EdgeInsets(top: 6, leading: 14, bottom: 2, trailing: 14))
    }

    /// Drawn in the panel's colours, so that red night stays red (D-74).
    private func bar(_ progress: Double, _ p: Palette) -> some View {
        GeometryReader { g in
            ZStack(alignment: .leading) {
                Capsule().fill(p.raised)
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
         "germany": "Germany", "switzerland": "Switzerland", "italy": "Italy", "spain": "Spain", "test": "Test maps"][id] ?? id
    }
}
