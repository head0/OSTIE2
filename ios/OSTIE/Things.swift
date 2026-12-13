import OstieCore
import SwiftUI

/// *My points and tracks* in the panel, as Android's `LibraryPanel.kt`: three tabs, the nearest to the crosshair
/// first, an eye on each line; then an object's sheet. The lists come from the core (`libraryItems`).
extension PanelView {
    @ViewBuilder func things(_ tab: LibraryTab, _ p: Palette) -> some View {
        let from = place ?? LatLon(lat: 0, lon: 0)
        let all = Array(notebook.session.state().objects.values)
        let lists = [LibraryTab.points, .tracks, .shapes].map { t in
            LibraryKt.libraryItems(
                objects: all, tab: t, from: from,
                bearing: { a, b in KotlinDouble(value: here.magnetic(a, b) ?? 0) },
                hidden: notebook.hidden
            )
        }
        let items = lists[Int(tab.ordinal)]
        HStack(spacing: 6) {
            ForEach(Array(zip(["Points", "Tracks", "Lines"], [LibraryTab.points, .tracks, .shapes])), id: \.0) { label, t in
                Button { panel = .things(t) } label: {
                    Text("\(label) \(lists[Int(t.ordinal)].count)").font(.system(size: Look.text, weight: .bold))
                        .foregroundStyle(t == tab ? p.accentInk : p.ink)
                        .frame(maxWidth: .infinity, minHeight: Look.button)
                        .background(t == tab ? p.accent : p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
                }
            }
        }
        .padding(EdgeInsets(top: 6, leading: 10, bottom: 6, trailing: 10))
        if items.isEmpty {
            Text("Nothing here yet").font(.system(size: Look.small)).foregroundStyle(p.muted).padding(Look.padding)
        } else {
            ForEach(items, id: \.self) { item in
                HStack(spacing: 0) {
                    line(item.name, sub: subLine(item)) { panel = .sheet("\(item.id)") }
                    Button { notebook.eye(item.id) } label: {
                        Image(systemName: "eye").font(.system(size: Look.big))
                            .opacity(item.shown ? 1 : Double(Design.shared.HIDDEN_ALPHA))
                            .frame(width: Look.eyeWidth, height: Look.line).contentShape(Rectangle())
                    }
                    .accessibilityLabel("On the map")
                }
            }
            line(items.contains { $0.shown } ? "Hide all" : "Show all") {
                let ids = items.map { $0.id as! AnyHashable }
                if items.contains(where: \.shown) { notebook.hidden.formUnion(ids) } else { notebook.hidden.subtract(ids) }
            }
        }
    }

    /// "350 m · 045° mag" (or in mils), the surface and the length first for a track, a line or an area; the bearing only once the
    /// compass gave the declination.
    private func subLine(_ item: OstieCore.LibraryItem) -> String {
        let bearing = here.declination == nil ? nil : item.bearingDegrees?.doubleValue
        let distance = item.distance.map { Search.shared.distanceText(meters: $0.doubleValue) }
        return [
            item.surface.map { DrawnKt.formatSurface(squareMeters: $0.doubleValue) },
            item.length.map { Search.shared.distanceText(meters: $0.doubleValue) },
            distance.map { d in bearing.map { "\(d) · \(angles.format(degrees: $0)) mag" } ?? d },
        ].compactMap { $0 }.joined(separator: " · ")
    }

    /// An object's sheet: where it is in large, then the lines of Android's mock-up the iPhone has so far.
    @ViewBuilder func sheet(_ id: String, _ p: Palette) -> some View {
        if let o = notebook.object(id) {
            let places = LibraryKt.placesOf(o: o)
            let point = o.kind == Kinds.shared.POI
            let area = o.kind == Kinds.shared.AREA
            let big = point ? places.first.map { ReadoutPanel.format(format).format(p: $0) }
                : ([area ? DrawnKt.formatSurface(squareMeters: Shapes.shared.surface(points: places)) : nil]
                    + [Search.shared.distanceText(meters: Shapes.shared.length(points: places, closed: area))]).compactMap { $0 }
                    .joined(separator: " · ")
            if let big { Text(big).font(.system(size: Look.text, weight: .bold)).padding(.horizontal, Look.padding) }
            if point, let at = places.first, let me = here.map?.userLocation?.location, me.horizontalAccuracy >= 0 {
                let mine = LatLon(lat: me.coordinate.latitude, lon: me.coordinate.longitude)
                let d = Search.shared.distanceText(meters: UtmProjection.shared.distanceMeters(a: mine, b: at))
                Text(here.magnetic(mine, at).map { "From me: \(d) · \(angles.format(degrees: $0)) mag" } ?? "From me: \(d)")
                    .font(.system(size: Look.small)).foregroundStyle(p.muted)
                    .padding(EdgeInsets(top: 2, leading: Look.padding, bottom: 2, trailing: Look.padding))
            }
            let track = o.kind == Kinds.shared.TRACK
            if point, let at = places.first {
                line("Go there") {
                    panel = nil
                    Tools.shared.guide(at, here)
                }
            }
            if track { line("On the map", value: shown(o) ? "yes" : "no") { notebook.eye(o.id) } }
            if !places.isEmpty {
                line("See on the map") {
                    panel = nil
                    see(places)
                }
            }
            if point { line("Change the symbol", value: "›") { panel = .symbols(id) } }
            line("Rename", value: "›") {
                name = o.name ?? ""
                panel = .rename(id)
            }
            // A line or an area: each touch, the next of the format's colours (Android's `SheetAction.COLOUR`).
            if o.kind == Kinds.shared.LINE || area {
                let colour = Colours.shared.from(code: o.fields[Fields.shared.COLOUR])
                line("Colour", value: colour) { notebook.points.update(id: o.id, fields: [Fields.shared.COLOUR: Tools.next(colour)]) }
            }
            if point, let at = places.first {
                line("Copy the position") {
                    let text = ReadoutPanel.format(format).format(p: at)
                    UIPasteboard.general.string = text
                    notebook.say("Position copied · \(text)")
                }
            }
            if !track { line("On the map", value: shown(o) ? "yes" : "no") { notebook.eye(o.id) } }
            // Only its creator deletes an object (D-42): for the others there is no Delete line.
            if notebook.session.mayDecide(id: o.id) {
                Button { panel = .delete(id) } label: {
                    Text("Delete").font(.system(size: Look.text)).foregroundStyle(p.error)
                        .padding(.horizontal, Look.padding).frame(maxWidth: .infinity, minHeight: Look.line, alignment: .leading)
                        .contentShape(Rectangle())
                }
            }
        }
    }

    private func shown(_ o: MapObject) -> Bool { !notebook.hidden.contains(o.id as! AnyHashable) }

    func rename(_ id: String, _ p: Palette) -> some View {
        VStack(spacing: 10) {
            TextField("", text: $name).font(.system(size: Look.text)).padding(12)
                .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
                .submitLabel(.done).onSubmit { renamed(id) }
                .focused($typing).onAppear { typing = true } // the keyboard comes up at once, as on Android (D-27)
            HStack(spacing: 8) {
                wide("OK", p, filled: true) { renamed(id) }
                wide("Cancel", p, filled: false) { panel = .sheet(id) }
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
                wide("Delete", p, filled: true) {
                    // A track deleted while it records stops first, as on Android.
                    if let o, Track.shared.isRecording(o.id) { Track.shared.stop(saying: false) }
                    if let o { notebook.points.delete(id: o.id) }
                    panel = .things(o.map { LibraryTab.companion.of(kind: $0.kind) } ?? .points)
                }
                wide("Cancel", p, filled: false) { panel = .sheet(id) }
            }
        }
        .padding(14)
    }
}
