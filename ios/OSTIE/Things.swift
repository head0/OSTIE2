import OstieCore
import SwiftUI

/// *My points and tracks* in the panel, as Android's `LibraryPanel.kt`: three tabs, the nearest to the crosshair
/// first, an eye on each line; then an object's sheet. The lists come from the core (`libraryItems`).
extension PanelView {
    @ViewBuilder func things(_ tab: LibraryTab, _ p: Palette) -> some View {
        let from = place ?? LatLon(lat: 0, lon: 0)
        let all = Array(notebook.session.state().objects.values)
        let lists = [LibraryTab.points, .tracks, .shapes, .measures].map { t in
            LibraryKt.libraryItems(
                objects: all, tab: t, from: from,
                bearing: { a, b in KotlinDouble(value: here.magnetic(a, b) ?? 0) },
                hidden: notebook.hidden
            )
        }
        let items = lists[Int(tab.ordinal)]
        HStack(spacing: 6) {
            ForEach(Array(zip(["tab_points", "tab_tracks", "tab_shapes", "tab_measures"], [LibraryTab.points, .tracks, .shapes, .measures])), id: \.0) { key, t in
                setTab(tr(key, lists[Int(t.ordinal)].count), chosen: t == tab, small: true, p) { panel = .things(t) }
            }
        }
        .padding(EdgeInsets(top: 6, leading: 10, bottom: 6, trailing: 10))
        if items.isEmpty {
            Text(tr("nothing_yet")).font(.system(size: Look.small)).foregroundStyle(p.muted).padding(Look.padding)
            sendOrPaste(tab)
        } else {
            ForEach(items, id: \.self) { item in
                HStack(spacing: 0) {
                    line(item.name, sub: measured(item, tab), value: whereIs(item), icon: mark(item, tab)) { panel = .sheet("\(item.id)") }
                    Button { notebook.eye(item.id) } label: {
                        Icon(name: "ic_eye")
                            .opacity(item.shown ? 1 : Double(Design.shared.HIDDEN_ALPHA))
                            .frame(width: Look.eyeWidth, height: Look.line).contentShape(Rectangle())
                    }
                    .accessibilityLabel(tr("on_the_map"))
                }
            }
            line(items.contains { $0.shown } ? tr("hide_all") : tr("show_all"), icon: Image(uiImage: Drawings.icon("ic_eye", box: Look.icon))) {
                let ids = items.map { $0.id as! AnyHashable }
                if items.contains(where: \.shown) { notebook.hidden.formUnion(ids) } else { notebook.hidden.subtract(ids) }
            }
            sendOrPaste(tab)
        }
    }

    /// The last line of a list, as on Android.
    private func sendOrPaste(_ tab: LibraryTab) -> some View {
        line(tr("send_paste"), value: "›", icon: Image(uiImage: Drawings.icon("ic_share", box: Look.icon))) {
            exchangeFrom = tab
            panel = .exchange
        }
    }

    /// What a line of a list starts with: a point's symbol; a line's or an area's shape in its colour; a track.
    private func mark(_ item: OstieCore.LibraryItem, _ tab: LibraryTab) -> Image {
        if tab == .measures { return Image(uiImage: Drawings.icon("ic_ruler", box: Look.icon)) }
        if tab == .points {
            let symbol = item.symbol.flatMap { $0.isEmpty ? nil : $0 } ?? PointSymbols.shared.POINT
            return Image(uiImage: SymbolIcons.image(symbol, glyph: symbol == PointSymbols.shared.CUSTOM ? item.glyph : nil, theme: theme))
        }
        guard let colour = item.colour else { return Image(uiImage: Drawings.icon("ic_track", box: Look.icon)) }
        let ink = Grid.screenColour(DrawnKt.colourHex(colour: colour), theme)
        return Image(uiImage: Drawings.icon(item.surface != nil ? "ic_area" : "ic_line", box: Look.icon, colour: ink)).renderingMode(.original)
    }

    /// What the thing measures, under its name: one value fits beside the distance, an area's surface or a line's
    /// length (the sheet gives both). Nothing for a point.
    private func measured(_ item: OstieCore.LibraryItem, _ tab: LibraryTab) -> String? {
        // A placed measure: the length of its line, or its circles when it has none.
        if tab == .measures {
            if let l = item.length?.doubleValue, l >= 1 { return measures(nil, Search.shared.distanceText(meters: l)) }
            return PointRings.shared.text(rings: item.rings.map { $0 })
        }
        if let s = item.surface { return measures(DrawnKt.formatSurface(squareMeters: s.doubleValue), nil) }
        return measures(nil, item.length.map { Search.shared.distanceText(meters: $0.doubleValue) })
    }

    /// Where it is from the crosshair, distance over bearing, at the right of the line, as in the search; the bearing
    /// only once the compass gave the declination.
    private func whereIs(_ item: OstieCore.LibraryItem) -> String? {
        guard let d = item.distance.map({ Search.shared.distanceText(meters: $0.doubleValue) }) else { return nil }
        guard here.declination != nil, let b = item.bearingDegrees?.doubleValue else { return d }
        return tr("distance_over_bearing", d, angles.format(degrees: b))
    }

    /// An object's sheet: where it is in large, then the lines of Android's mock-up the iPhone has so far.
    @ViewBuilder func sheet(_ id: String, _ p: Palette) -> some View {
        if let o = notebook.object(id) {
            let places = notebook.places(o)
            let point = o.kind == Kinds.shared.POI
            if o.kind == Kinds.shared.MEASURE {
                placedSheet(o, id, places, p)
            } else {
            let area = o.kind == Kinds.shared.AREA
            let big = point ? places.first.map { ReadoutPanel.format(format).format(p: $0) }
                : measures(area ? DrawnKt.formatSurface(squareMeters: Shapes.shared.surface(points: places)) : nil,
                           Search.shared.distanceText(meters: Shapes.shared.length(points: places, closed: area)))
            if let big { Text(big).font(.system(size: Look.text, weight: .bold)).padding(.horizontal, Look.padding) }
            if point, let at = places.first, let me = here.map?.userLocation?.location, me.horizontalAccuracy >= 0 {
                let mine = LatLon(lat: me.coordinate.latitude, lon: me.coordinate.longitude)
                let d = Search.shared.distanceText(meters: UtmProjection.shared.distanceMeters(a: mine, b: at))
                Text(here.magnetic(mine, at).map { tr("from_me", d, angles.format(degrees: $0)) } ?? tr("ios_from_me_no_bearing", d))
                    .font(.system(size: Look.small)).foregroundStyle(p.muted)
                    .padding(EdgeInsets(top: 2, leading: Look.padding, bottom: 2, trailing: Look.padding))
            }
            // Climb, walking time and profile (F7) along a line or a track; the walking time (F3) from me to a point, or
            // around an area. None outside the relief.
            if o.kind == Kinds.shared.TRACK || o.kind == Kinds.shared.LINE {
                PathSheet(places: places, theme: theme, p: p)
            } else if let walk = walk(places, point: point, area: area) {
                Text(tr("walk", walk)).font(.system(size: Look.small)).foregroundStyle(p.muted)
                    .padding(EdgeInsets(top: 2, leading: Look.padding, bottom: 2, trailing: Look.padding))
            }
            let track = o.kind == Kinds.shared.TRACK
            if point, let at = places.first {
                line(tr("go_there")) {
                    panel = nil
                    Tools.shared.guide(at, here)
                }
            }
            if track { line(tr("on_the_map"), value: shown(o) ? tr("state_yes") : tr("state_no")) { notebook.eye(o.id) } }
            if !places.isEmpty {
                line(tr("see_on_map")) {
                    panel = nil
                    see(places)
                }
            }
            if point { line(tr("change_symbol"), value: "›") { panel = .symbols(id) } }
            if point { huntingTools(o, id, places) }
            line(tr("rename"), value: "›") {
                name = o.name ?? ""
                panel = .rename(id)
            }
            if point, let at = places.first {
                line(tr("move_point")) {
                    panel = nil
                    Tools.shared.startMove(id, at, here)
                }
            }
            // A line or an area: each touch, the next of the format's colours (Android's `SheetAction.COLOUR`).
            if o.kind == Kinds.shared.LINE || area {
                let colour = Colours.shared.from(code: o.fields[Fields.shared.COLOUR])
                line(tr("draw_colour"), value: tr("colour_\(colour)")) { notebook.points.update(id: o.id, fields: [Fields.shared.COLOUR: Tools.next(colour)]) }
                // F9: its points, changed at the crosshair; a recorded track is not offered.
                line(tr("edit_points")) {
                    panel = nil
                    Tools.shared.startEdit(o, here)
                }
            }
            if point, let at = places.first {
                line(tr("copy_the_position")) {
                    let text = ReadoutPanel.format(format).format(p: at)
                    UIPasteboard.general.string = text
                    notebook.say(tr("position_copied", text))
                }
            }
            if !track { line(tr("on_the_map"), value: shown(o) ? tr("state_yes") : tr("state_no")) { notebook.eye(o.id) } }
            deleteLine(o, id, p)
            }
        }
    }

    /// Only its creator deletes an object (D-42): for the others there is no Delete line.
    @ViewBuilder private func deleteLine(_ o: MapObject, _ id: String, _ p: Palette) -> some View {
        if notebook.session.mayDecide(id: o.id) {
            Button { panel = .delete(id) } label: {
                Text(tr("delete")).font(.system(size: Look.text)).foregroundStyle(p.error)
                    .padding(.horizontal, Look.padding).frame(maxWidth: .infinity, minHeight: Look.line, alignment: .leading)
                    .contentShape(Rectangle())
            }
        }
    }

    /// The sheet of a placed measure (F8, Android's `SheetAction` list for `MEASURES`): where it goes, then see it on the map,
    /// its circles (each touch, the next set), tie it to the point at the crosshair or let it go, rename, the eye, delete.
    @ViewBuilder private func placedSheet(_ o: MapObject, _ id: String, _ places: [LatLon], _ p: Palette) -> some View {
        let length = PlacedMeasures.shared.length(o: o, objects: notebook.session.state().objects)
        Text(length >= 1 ? (measures(nil, Search.shared.distanceText(meters: length)) ?? "") : tr("circles_only"))
            .font(.system(size: Look.text, weight: .bold)).padding(.horizontal, Look.padding)
        let tied = PlacedMeasures.shared.tiedTo(o: o, objects: notebook.session.state().objects)
        if let tied {
            Text(tr("tied_to", tied.name ?? "")).font(.system(size: Look.small)).foregroundStyle(p.muted)
                .padding(EdgeInsets(top: 2, leading: Look.padding, bottom: 2, trailing: Look.padding))
        }
        line(tr("see_on_map")) {
            panel = nil
            see(places)
        }
        line(tr("circles"), value: PointRings.shared.text(rings: PlacedMeasures.shared.rings(o: o))) {
            let step = here.map.map(ToolLayers.ringStep) ?? 100
            let next = PlacedMeasures.shared.nextCircles(now: PlacedMeasures.shared.rings(o: o), autoStep: step)
            notebook.points.update(id: o.id, fields: [Fields.shared.RINGS: PointRings.shared.write(rings: next)])
        }
        if tied != nil {
            line(tr("untie")) {
                PlacedMeasures.shared.untie(session: notebook.session, id: o.id)
                notebook.save()
            }
        } else {
            line(tr("tie_to_point")) {
                guard let point = here.map.flatMap(notebook.pointUnder) else { return notebook.say(tr("measure_no_point")) }
                PlacedMeasures.shared.tie(session: notebook.session, id: o.id, point: point.id)
                notebook.save()
                panel = nil
                notebook.say(tr("measure_tied", point.name ?? ""))
            }
        }
        line(tr("rename"), value: "›") {
            name = o.name ?? ""
            panel = .rename(id)
        }
        line(tr("on_the_map"), value: shown(o) ? tr("state_yes") : tr("state_no")) { notebook.eye(o.id) }
        deleteLine(o, id, p)
    }

    /// A point's *Rings* and *Sector* lines.
    @ViewBuilder private func huntingTools(_ o: MapObject, _ id: String, _ places: [LatLon]) -> some View {
        // Each touch, the next rings of the core's list, none after the last (F3).
        let rings = PointRings.shared.read(value: o.fields[Fields.shared.RINGS])
        line(tr("rings"), value: rings.isEmpty ? tr("state_no") : PointRings.shared.text(rings: rings)) {
            let choices = PointRings.shared.choices
            let next = choices[((choices.firstIndex(of: rings) ?? -1) + 1) % choices.count]
            notebook.points.update(id: o.id, fields: [Fields.shared.RINGS: PointRings.shared.write(rings: next)])
        }
        // F4: the sector is set on the map, as a line is drawn (D-98).
        if let at = places.first {
            line(tr("sector"), value: sectorText(o)) {
                panel = nil
                Tools.shared.startSector(id, at, here)
            }
        }
    }

    private func walk(_ places: [LatLon], point: Bool, area: Bool) -> String? {
        if point {
            guard let to = places.first, let me = here.me else { return nil }
            return ReliefFiles.walk([me, to])
        }
        return ReliefFiles.walk(area ? places + places.prefix(1) : places)
    }

    /// *297° – 019° mag · 262 m*: the edges as magnetic bearings in the user's unit, the range; the range alone until the
    /// compass gave the declination; *no* without a sector.
    private func sectorText(_ o: MapObject) -> String {
        guard let s = PointSector.shared.read(value: o.fields[Fields.shared.SECTOR]) else { return tr("state_no") }
        let range = Search.shared.distanceText(meters: Double(s.range))
        guard let declination = here.declination else { return range }
        func magnetic(_ degrees: Double) -> String { angles.format(degrees: (degrees - declination + 360).truncatingRemainder(dividingBy: 360)) }
        return tr("sector_value", magnetic(s.from), magnetic(s.to), range)
    }

    private func shown(_ o: MapObject) -> Bool { !notebook.hidden.contains(o.id as! AnyHashable) }

    func rename(_ id: String, _ p: Palette) -> some View {
        VStack(spacing: 10) {
            TextField("", text: $name).font(.system(size: Look.text)).padding(12).frame(minHeight: Look.button)
                .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
                .submitLabel(.done).onSubmit { renamed(id) }
                .focused($typing).onAppear { typing = true } // the keyboard comes up at once, as on Android (D-27)
            HStack(spacing: 8) {
                wide(tr("ok"), p, filled: true) { renamed(id) }
                wide(tr("cancel"), p, filled: false) { panel = .sheet(id) }
            }
        }
        .padding(14)
    }

    private func renamed(_ id: String) {
        let text = name.trimmingCharacters(in: .whitespaces)
        if let o = notebook.object(id), !text.isEmpty { notebook.points.update(id: o.id, fields: [Fields.shared.NAME: text]) }
        panel = .sheet(id)
    }

    func delete(_ id: String, _ p: Palette) -> some View {
        let o = notebook.object(id)
        return VStack(alignment: .leading, spacing: 10) {
            Text(o?.name ?? "").font(.system(size: Look.text))
            HStack(spacing: 8) {
                wide(tr("delete"), p, filled: false, destroys: true) {
                    // A track deleted while it records stops first, as on Android.
                    if let o, Track.shared.isRecording(o.id) { Track.shared.stop(saying: false) }
                    if let o { notebook.points.delete(id: o.id) }
                    if let o, o.kind == Kinds.shared.MEASURE { notebook.say(tr("measure_deleted", o.name ?? "")) }
                    panel = .things(o.map { LibraryTab.companion.of(kind: $0.kind) } ?? .points)
                }
                wide(tr("cancel"), p, filled: false) { panel = .sheet(id) }
            }
        }
        .padding(14)
    }
}

/// The measures of a line or an area, each named, as Android's `measures`: two numbers side by side say what they are.
func measures(_ surface: String?, _ length: String?) -> String? {
    switch (surface, length) {
    case let (s?, l?): tr("measure_area", s, l)
    case let (nil, l?): tr("measure_length", l)
    case let (s?, nil): tr("measure_surface", s)
    default: nil
    }
}

/// What the relief says along a line or a track (F7, D-108), read off the main thread and kept by path: *Up 120 m · down
/// 80 m*, the walking time, the profile; or *The relief does not cover the whole way* and no figure.
struct PathSheet: View {
    let places: [LatLon]
    let theme: MapTheme
    let p: Palette
    @State private var read: (along: PathRelief.Along?, done: Bool) = (nil, false)

    var body: some View {
        let pad = EdgeInsets(top: 2, leading: Look.padding, bottom: 2, trailing: Look.padding)
        // A stack, not a `Group`: the task needs a view of its own to hang on while nothing is shown yet.
        VStack(alignment: .leading, spacing: 0) {
            if let along = read.along {
                Text(tr("climb", Int(along.climb.up.rounded()), Int(along.climb.down.rounded())))
                    .font(.system(size: Look.small)).foregroundStyle(p.muted).padding(pad)
                if let minutes = Walking.shared.minutes(lengthMeters: along.lengthMeters, climb: along.climb) {
                    Text(tr("walk", Walking.shared.text(minutes: minutes.int32Value)))
                        .font(.system(size: Look.small)).foregroundStyle(p.muted).padding(pad)
                }
                PathProfile(along: along, theme: theme).padding(pad)
            } else if read.done, places.count > 1 {
                Text(tr("climb_unknown")).font(.system(size: Look.small)).foregroundStyle(p.muted).padding(pad)
            }
        }
        .task(id: "\(places.count) \(places.first?.lat ?? 0) \(places.first?.lon ?? 0) \(places.last?.lat ?? 0) \(places.last?.lon ?? 0)") {
            read = (nil, false)
            let along = await ReliefFiles.alongOffMain(places)
            if !Task.isCancelled { read = (along, true) }
        }
    }
}
