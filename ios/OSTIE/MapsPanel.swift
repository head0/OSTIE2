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
                    setTab(t == .mine ? tr("my_maps") : tr("download"), chosen: t == state.shown, p) { panel = .maps(t, []) }
                }
            }
            .padding(EdgeInsets(top: 6, leading: 10, bottom: 6, trailing: 10))
        }
        // Why the list of regions is not there is read first, as on Android.
        if state.shown == .download {
            if downloads.catalogue == nil, downloads.offline {
                note(tr("no_connection"), p)
                line(tr("retry")) { downloads.readCatalogue() }
            } else if downloads.catalogue == nil {
                note(tr("choose_map_loading"), p)
            }
        }
        ForEach(Array(rows.enumerated()), id: \.offset) { i, r in
            if let heading = MapChooserKt.headingAbove(row: r, before: i > 0 ? rows[i - 1] : nil) {
                section(Self.headingText(heading, r), first: i == 0)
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
            note(tr("choose_map_wifi"), p)
        }
        note(tr("free_space", Self.size(state.freeBytes)), p)
    }

    /// Opened by *Keep the map*: on the first source, past the regions, as Android's `open`.
    func selectFirstSource() {
        guard notice != nil, case let .maps(tab, path) = panel else { return }
        row = browsing(tab, path).rows.firstIndex { $0 is MapRowOpen || $0 is MapRowSource || $0 is MapRowAddSource } ?? 0
    }

    /// The buttons of the selected line, as Android's A, Y, X and B, three to a line: in landscape every line costs a map.
    func mapButtons(_ state: ChooserStateBrowsing, _ p: Palette) -> some View {
        var list: [(String, Bool, () -> Void)] = []
        let current = state.current
        if let entry = entryOf(current), downloads.progress[entry.id] != nil {
            // While its region comes, the line's button stops it.
            list.append((tr("cancel"), true, { downloads.cancel(entry.id) }))
        } else if let action = state.action, action != .putOnTop || (current as? MapRowInstalled)?.map.leftOut == true {
            // D-104: the order is the Map panel's; *Show first* stays to try again a map the safe start left out (D-63).
            list.append((Self.actionText(action), true, { act(action, current, state) }))
        }
        if let source = current as? MapRowSource {
            list.append((tr("rename"), false, { panel = .renameSource(source.source) }))
            list.append((tr("source_forget"), false, { Sources.forget(source.source.name) }))
        }
        if let map = current as? MapRowInstalled {
            if let fix = map.fix, let entry = map.entry, downloads.progress[entry.id] == nil {
                // shortcut: the iPhone downloads the whole region again where Android fetches only the missing files;
                // fetch the parts alone when Downloads learns to add files to an installed map.
                let key = fix == .update ? "map_update_action" : "map_fetch_action"
                list.append((tr(key, Int(entry.downloadBytes / 1_000_000)), false, { downloads.start(entry) }))
            }
            list.append((tr("delete"), false, { panel = .deleteMap(map.map.stem) }))
        }
        if state.path.isEmpty {
            list.append((tr("close"), false, { panel = nil }))
        } else {
            list.append((tr("back"), false, { panel = .maps(MapTab.download, Array(state.path.dropLast())) }))
        }
        return VStack(alignment: .leading, spacing: 8) {
            // Out of the scrolled list, so that they are seen however long the list is, as on Android (C7a).
            ForEach([notice, downloads.message, mapsMessage].compactMap { $0 }, id: \.self) {
                Text($0).font(.system(size: Look.small)).foregroundStyle(p.muted).fixedSize(horizontal: false, vertical: true)
            }
            ForEach(Array(stride(from: 0, to: list.count, by: 3)), id: \.self) { i in
                // Three to a line where the words fit (they do in English); else the first alone, or each alone.
                let row = Array(list[i ..< min(i + 3, list.count)])
                ViewThatFits(in: .horizontal) {
                    buttonRow(row, p)
                    VStack(spacing: 8) {
                        buttonRow(Array(row.prefix(1)), p)
                        buttonRow(Array(row.dropFirst()), p)
                    }
                    VStack(spacing: 8) { ForEach(row.indices, id: \.self) { buttonRow([row[$0]], p) } }
                }
            }
        }
        .padding(EdgeInsets(top: 8, leading: 14, bottom: 14, trailing: 14))
    }

    private func buttonRow(_ row: [(String, Bool, () -> Void)], _ p: Palette) -> some View {
        HStack(spacing: 8) {
            ForEach(row.indices, id: \.self) { j in
                wide(row[j].0, p, filled: row[j].1, destroys: row[j].0 == tr("delete"), row[j].2)
            }
        }
    }

    private func act(_ action: MapAction, _ current: MapRow?, _ state: ChooserStateBrowsing) {
        mapsMessage = nil
        switch current {
        case let map as MapRowInstalled: MapFolder.putOnTop(map.map.stem)
        case let group as MapRowGroup: panel = .maps(MapTab.download, state.path + [group.id])
        case let region as MapRowRegion: downloads.start(region.entry)
        case is MapRowImport: picking = true
        case let open as MapRowOpen: startCutScreen(open.open.source)
        case let source as MapRowSource: startCutScreen(source.source)
        default:
            sourceName = ""
            sourceAddress = ""
            panel = .addSource
        }
    }

    /// *Cut this view*, from an open source or one of my own: the screen that says how much it is.
    private func startCutScreen(_ source: TileSource) {
        if let area = Self.view(source, here) {
            panel = .cut(source, area)
        } else {
            mapsMessage = tr("map_download_failed")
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
                DispatchQueue.main.async { mapsMessage = tr("source_no_answer") }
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
                here.show(missing > 0 ? tr("map_cut_missing", Int(missing), Int(total)) : tr("map_installed"))
            case .nothing: mapsMessage = tr("source_no_answer")
            case .failed: mapsMessage = tr("map_download_failed")
            }
        }
    }

    @ViewBuilder private func cutContent(_ source: TileSource, _ area: TileArea, _ p: Palette) -> some View {
        if let running = cutter.running {
            Text(tr("map_downloading", running.name, Int(running.progress * 100))).font(.system(size: Look.text))
                .padding(EdgeInsets(top: 8, leading: 14, bottom: 4, trailing: 14))
            bar(running.progress, p)
            note(tr("ios_cut_keep_open"), p)
            wide(tr("cancel"), p, filled: false) { cutter.cancel() }.padding(14)
        } else {
            let tiles = area.count()
            let tooMany = CutPlan.shared.tooMany(area: area)
            let latitude = (area.southWest.lat + area.northEast.lat) / 2
            note(tr("cut_area"), p)
            HStack(spacing: 8) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(Self.detail("cut_detail_from", area.minZoom, latitude))
                    Text(Self.detail("cut_detail_to", area.maxZoom, latitude))
                }
                .font(.system(size: Look.text)).frame(maxWidth: .infinity, alignment: .leading)
                wide("▲", p, filled: false) { panel = .cut(source, CutPlan.shared.detail(area: area, source: source, by: 1)) }.frame(width: 64)
                wide("▼", p, filled: false) { panel = .cut(source, CutPlan.shared.detail(area: area, source: source, by: -1)) }.frame(width: 64)
            }
            .padding(EdgeInsets(top: 6, leading: 14, bottom: 6, trailing: 14))
            Text(tileBytes.map { tr("cut_size", Int(tiles), Int(max(1, $0 * tiles / 1_000_000))) } ?? tr("cut_measuring", Int(tiles)))
                .font(.system(size: Look.text)).padding(.horizontal, 14)
            if tooMany { note(tr("cut_too_many"), p) }
            // What the provider asks to be shown with its images (D-103).
            if let attribution = source.attribution { note(attribution, p) }
            note(tr("source_terms"), p)
            if let mapsMessage { note(mapsMessage, p) }
            HStack(spacing: 8) {
                if !tooMany {
                    wide(tr("download"), p, filled: true) { startCut(source, area) }
                }
                wide(tr("back"), p, filled: false) { panel = .maps(MapTab.download, []) }
            }
            .padding(14)
        }
    }

    /// One end of a cut's detail, in words and in ground metres per point (D-62), as on Android.
    static func detail(_ key: String, _ zoom: Int32, _ latitude: Double) -> String {
        let words = switch CutDetail.companion.of(zoom: zoom) {
        case .wide: tr("cut_level_wide")
        case .area: tr("cut_level_area")
        case .ground: tr("cut_level_ground")
        case .fine: tr("cut_level_fine")
        default: tr("cut_level_very_fine")
        }
        let metres = CutDetail.companion.metresPerPoint(zoom: zoom, latitude: latitude)
        return tr(key, words, NumberFormatter.localizedString(from: NSNumber(value: metres), number: .decimal))
    }

    /// Typing a source in (F-24), as Android's form: a name and an https address with {z}, {x} and {y}.
    @ViewBuilder func addSource(_ p: Palette) -> some View {
        note(tr("source_explain"), p)
        VStack(spacing: 10) {
            TextField("", text: $sourceName, prompt: Text(tr("source_name")).foregroundStyle(p.muted)).frame(minHeight: Look.button)
            TextField("", text: $sourceAddress, prompt: Text("https://…/{z}/{x}/{y}.png").foregroundStyle(p.muted))
                .keyboardType(.URL).textInputAutocapitalization(.never).autocorrectionDisabled()
                .frame(minHeight: Look.button)
        }
        .font(.system(size: Look.text)).textFieldStyle(.plain)
        .padding(EdgeInsets(top: 6, leading: 14, bottom: 0, trailing: 14))
        .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner)).padding(.horizontal, 10)
        note(tr("source_terms"), p)
        if let mapsMessage { note(mapsMessage, p) }
        HStack(spacing: 8) {
            wide(tr("source_add_confirm"), p, filled: true) {
                let source = TileSource(name: sourceName.trimmingCharacters(in: .whitespaces),
                                        template: sourceAddress.trimmingCharacters(in: .whitespaces),
                                        minZoom: 0, maxZoom: TileSource.companion.MAX_ZOOM, attribution: nil)
                guard source.isValid else {
                    mapsMessage = tr("source_invalid")
                    return
                }
                _ = Sources.add(source)
                panel = .maps(MapTab.download, [])
            }
            wide(tr("back"), p, filled: false) { panel = .maps(MapTab.download, []) }
        }
        .padding(14)
    }

    /// A saved source's new name (D-101): the name alone is typed, its address and zooms stay, as on Android.
    @ViewBuilder func renameSource(_ source: TileSource, _ p: Palette) -> some View {
        TextField("", text: $sourceName, prompt: Text(tr("source_name")).foregroundStyle(p.muted))
            .font(.system(size: Look.text)).padding(12).frame(minHeight: Look.button)
            .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
            .padding(EdgeInsets(top: 6, leading: 14, bottom: 0, trailing: 14))
            .submitLabel(.done).onSubmit { rename(source) }
            .focused($typing)
            .onAppear {
                sourceName = source.name
                // The launch argument `-renameTo <name>` then touches *Rename* (screenshots on the simulator).
                if let new = UserDefaults.standard.string(forKey: "renameTo") {
                    sourceName = new
                    DispatchQueue.main.async { rename(source) }
                } else {
                    typing = true
                }
            }
        if let mapsMessage { note(mapsMessage, p) }
        HStack(spacing: 8) {
            wide(tr("rename"), p, filled: true) { rename(source) }
            wide(tr("back"), p, filled: false) { panel = .maps(MapTab.download, []) }
        }
        .padding(14)
    }

    private func rename(_ source: TileSource) {
        guard Sources.rename(source, to: sourceName) else {
            mapsMessage = tr("source_rename_invalid")
            return
        }
        panel = .maps(MapTab.download, [])
    }

    /// Asked before a map is deleted, as on Android.
    @ViewBuilder func deleteMap(_ stem: String, _ p: Palette) -> some View {
        let name = mapIndex.maps.first { $0.stem == stem }?.name ?? ""
        Text(tr("map_delete_ask", name)).font(.system(size: Look.text)).padding(EdgeInsets(top: 8, leading: 14, bottom: 4, trailing: 14))
        note(tr("map_delete_note"), p)
        HStack(spacing: 8) {
            wide(tr("delete"), p, filled: false, destroys: true) {
                MapFolder.delete(stem)
                panel = .maps(MapTab.mine, [])
            }
            wide(tr("cancel"), p, filled: false) { panel = .maps(MapTab.mine, []) }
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
            let downloading = map.entry.flatMap { downloads.progress[$0.id] }.map { tr("ios_downloading_percent", Int(($0 ?? 0) * 100)) }
            return (map.map.name, [
                map.top ? tr("map_on_top") : nil,
                map.missing.isEmpty ? nil : tr("map_missing", map.missing.map(Self.partText).joined(separator: ", ")),
                map.update ? tr("map_update_available") : nil,
                map.photo ? tr("map_photo_mark") : nil,
                map.map.attribution,
                downloading,
                Self.size(map.bytes),
                map.map.addedAt.map { DateFormatter.localizedString(from: Date(timeIntervalSince1970: Double($0.int64Value) / 1000), dateStyle: .medium, timeStyle: .none) },
            ].compactMap { $0 })
        case let group as MapRowGroup:
            return ("\(Self.groupName(group.id))  ›", [])
        case let region as MapRowRegion:
            let entry = region.entry
            let downloading = downloads.progress[entry.id].map { tr("ios_downloading_percent", Int(($0 ?? 0) * 100)) }
            return (entry.name, [
                mapIndex.maps.contains { $0.regionId == entry.id } ? tr("map_installed_mark") : nil,
                downloading ?? tr("size_mb", Int(entry.downloadBytes / 1_000_000)),
            ].compactMap { $0 })
        case let source as MapRowSource:
            let s = source.source
            // The zooms a source file gave (C7a); a typed source serves them all.
            let zooms = s.minZoom > 0 || s.maxZoom < TileSource.companion.MAX_ZOOM ? tr("source_zooms", Int(s.minZoom), Int(s.maxZoom)) : nil
            return (s.name, [tr("source_cut_here"), zooms].compactMap { $0 })
        // D-103: who provides it, and the licence with the advice to read the terms.
        case let open as MapRowOpen:
            return (tr(open.open.nameKey), ["\(open.open.source.name) · \(open.open.attribution)", tr("source_open_terms", open.open.licence)])
        case is MapRowImport: return (tr("import_file"), [])
        default: return (tr("source_add"), [])
        }
    }

    /// Above the open sources, the country of `row` (D-103).
    static func headingText(_ heading: MapHeading, _ row: MapRow) -> String {
        switch heading {
        case .official: tr("maps_official")
        case .own: tr("maps_own")
        case .available: tr("maps_available")
        case .open: tr("maps_open", groupName((row as? MapRowOpen)?.open.country ?? ""))
        default: tr("maps_sources")
        }
    }

    static func actionText(_ action: MapAction) -> String {
        switch action {
        case .putOnTop: tr("put_on_top")
        case .openGroup: tr("open_group")
        case .download: tr("download")
        case .cut: tr("source_cut")
        default: tr("choose")
        }
    }

    static func partText(_ part: String) -> String {
        switch part {
        case MapPart.shared.NAMES: tr("part_names")
        case MapPart.shared.RELIEF: tr("part_relief")
        case MapPart.shared.CONTOURS: tr("part_contours")
        default: tr("part_map")
        }
    }

    /// A weight in megabytes, or in gigabytes from 1 GB, as on Android.
    static func size(_ bytes: Int64) -> String {
        bytes >= 1_000_000_000 ? tr("size_gb", Int(bytes / 1_000_000_000)) : tr("size_mb", Int((bytes + 999_999) / 1_000_000))
    }

    /// The name of a group of the list of regions (D-82), as on Android; an id the app does not know, as written.
    static func groupName(_ id: String) -> String {
        let words = tr("group_\(id)")
        return words == "group_\(id)" ? id : words
    }
}
