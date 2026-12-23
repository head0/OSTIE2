import CoreLocation
import OstieCore
import SwiftUI

/// Menu › Missions (F5b, D-110, D-113), as Android's `MissionController` and `MissionPanel`: the list, a mission, adding an
/// itinerary, an itinerary's sheet, *Before you go*. The logic is the core's (`Missions`, `Plan`); this is the screens. Every
/// change is written to the session and saved at once (`Notebook.save` moves `changes`, which draws the panel again).
extension PanelView {
    // MARK: reading

    private var objects: [AnyHashable: MapObject] { notebook.session.state().objects }

    func mission(_ id: String) -> Mission? {
        guard let o = notebook.object(id), o.kind == Kinds.shared.MISSION else { return nil }
        return Missions.shared.read(o: o, objects: objects)
    }

    private func kind(_ field: String) -> ItineraryKind { ItineraryKind.entries.first { $0.field == field } ?? .main }

    private func kindName(_ k: ItineraryKind) -> String {
        tr(k == .main ? "kind_main" : k == .alt ? "kind_alt" : "kind_return")
    }

    private func kindTitle(_ k: ItineraryKind) -> String {
        tr(k == .main ? "title_main" : k == .alt ? "title_alt" : "title_return")
    }

    private func paceName(_ p: Pace) -> String { tr(p == .slow ? "pace_slow" : p == .fast ? "pace_fast" : "pace_normal") }

    var missionTitle: String {
        switch panel {
        case .missions: return tr("missions")
        case let .mission(id): return mission(id)?.name ?? ""
        case .addWay: return tr("add_itinerary")
        case .takeLine: return tr("take_my_line")
        case let .way(id, line): return mission(id)?.itineraries.first { "\($0.line)" == line }.map { kindTitle($0.kind) } ?? ""
        case .beforeYouGo: return tr("before_you_go")
        case .renameMission: return tr("rename")
        case .deleteMission: return tr("delete")
        case .following: return follower.way()?.mission.name ?? ""
        case .followDone: return tr("follow_ended")
        default: return ""
        }
    }

    /// The relief along a way, read off the main thread and kept by line and shape, so that an edit reads it again.
    private func readKey(_ w: Itinerary) -> String {
        let path = w.path
        return "\(w.line)|\(path.count)|\(path.reduce(0.0) { $0 + $1.lat * 7 + $1.lon })"
    }

    /// `nil`: not read yet; `.some(nil)`: read, and the relief does not cover the way.
    private func along(_ w: Itinerary) -> PathRelief.Along?? {
        let key = readKey(w)
        return reads.keys.contains(key) ? .some(reads[key] ?? nil) : nil
    }

    private func loadReads(_ ways: [Itinerary]) async {
        for w in ways where !w.missing && !reads.keys.contains(readKey(w)) {
            let a = await ReliefFiles.alongOffMain(w.path)
            if !Task.isCancelled { reads[readKey(w)] = .some(a) }
        }
    }

    // MARK: time

    private func clock(_ at: Int64) -> String {
        let f = DateFormatter()
        f.dateFormat = "HH:mm"
        return f.string(from: Date(timeIntervalSince1970: Double(at) / 1000))
    }

    private func dayText(_ at: Int64) -> String {
        let f = DateFormatter()
        f.setLocalizedDateFormatFromTemplate("EEE d MMM")
        return f.string(from: Date(timeIntervalSince1970: Double(at) / 1000))
    }

    /// *4 h 15*, *45 min*.
    private func span(_ minutes: Int) -> String {
        let m = abs(minutes)
        return m < 60 ? "\(m) min" : m % 60 == 0 ? "\(m / 60) h" : "\(m / 60) h \(String(format: "%02d", m % 60))"
    }

    private var quarter: Int64 { 15 * 60_000 }

    /// When the mission leaves: its own time, or the next quarter of an hour.
    private func leave(_ m: Mission) -> Int64 {
        m.leave?.int64Value ?? (Int64(Date().timeIntervalSince1970 * 1000) / quarter + 1) * quarter
    }

    private func dark(_ place: LatLon, _ at: Int64) -> Int64? { Follower.dark(place, at) }

    /// A day or a quarter of an hour on the phone's calendar, so that the clock time stays when the summer time changes.
    private func step(_ m: Mission, day: Bool, by: Int) {
        let at = Date(timeIntervalSince1970: Double(leave(m)) / 1000)
        let next = Calendar.current.date(byAdding: day ? .day : .minute, value: day ? by : by * 15, to: at)!
        Missions.shared.setLeave(session: notebook.session, mission: m.id, at: Int64(next.timeIntervalSince1970 * 1000))
        notebook.save()
    }

    /// Whether the maps on the phone cover every itinerary; `nil` for a mission with none.
    private func mapsCover(_ m: Mission) -> Bool? {
        let ways = m.itineraries.filter { !$0.missing }
        guard !ways.isEmpty else { return nil }
        return ways.allSatisfy { w in Missions.shared.covered(path: w.path) { KotlinBoolean(value: ReliefFiles.mapCovers($0)) } }
    }

    private func reliefCover(_ m: Mission) -> Bool? {
        let ways = m.itineraries.filter { !$0.missing }
        guard !ways.isEmpty else { return nil }
        let got = ways.map { along($0) }
        if got.contains(where: { $0 == nil }) { return nil }
        return got.allSatisfy { ($0 ?? nil) != nil }
    }

    // MARK: the screens

    @ViewBuilder func missionContent(_ p: Palette) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            switch panel {
            case .missions: missionList(p)
            case let .mission(id): if let m = mission(id) { openMission(m, p) }
            case let .addWay(id, k): addWay(id, kind(k), p)
            case let .takeLine(id, k): takeLine(id, kind(k), p)
            case let .way(id, line): if let m = mission(id) { wayScreen(m, line, p) }
            case let .beforeYouGo(id): if let m = mission(id) { beforeYouGo(m, p) }
            case let .renameMission(id): renameMission(id, p)
            case let .deleteMission(id): deleteMission(id, p)
            case .following: followingScreen(p)
            case let .followDone(name, metres, minutes, at, track): followDone(name, metres, minutes, at, track, p)
            default: EmptyView()
            }
        }
        .task(id: readsTask) { await readsFor() }
    }

    /// What to read the relief for: the mission on screen.
    private var readsTask: String {
        switch panel {
        case let .mission(id), let .beforeYouGo(id), let .way(id, _):
            return mission(id).map { m in m.itineraries.map(readKey).joined(separator: ";") } ?? ""
        default: return ""
        }
    }

    private func readsFor() async {
        switch panel {
        case let .mission(id), let .beforeYouGo(id), let .way(id, _):
            if let m = mission(id) { await loadReads(m.itineraries) }
        default: break
        }
    }

    private func missionList(_ p: Palette) -> some View {
        let all = Missions.shared.all(objects: objects)
        return Group {
            ForEach(Array(all.enumerated()), id: \.offset) { _, m in
                line(m.name, sub: listSub(m), value: "›") { panel = .mission("\(m.id)") }
            }
            line(tr("new_mission"), value: "›") {
                let number = Missions.shared.nextNumber(objects: Array(objects.values))
                let id = Missions.shared.create(session: notebook.session, name: tr("new_mission_name", number))
                notebook.save()
                panel = .mission("\(id)")
            }
        }
    }

    private func listSub(_ m: Mission) -> String {
        let count = trN("n_itineraries", m.itineraries.count)
        guard let main = m.main else { return tr("mission_sub_no_main", count) }
        return tr("mission_sub", Search.shared.distanceText(meters: Shapes.shared.length(points: main.path, closed: false)), count)
    }

    private func waySub(_ w: Itinerary, _ m: Mission) -> String {
        if w.missing { return tr("way_missing") }
        let length = Search.shared.distanceText(meters: Shapes.shared.length(points: w.path, closed: false))
        if let read = along(w), let a = read { return "\(length) · \(Walking.shared.text(minutes: Int32(Missions.shared.minutes(along: a, pace: m.pace))))" }
        return length
    }

    private func openMission(_ m: Mission, _ p: Palette) -> some View {
        let at = leave(m)
        let id = "\(m.id)"
        return Group {
            section(tr("itineraries"), first: true)
            ForEach(Array(m.itineraries.enumerated()), id: \.offset) { _, w in
                line(kindName(w.kind), sub: waySub(w, m), value: "›") { panel = .way(id, "\(w.line)") }
            }
            line(tr("add_itinerary"), value: "›") { panel = .addWay(id, kindToAdd(m).field) }
            section(tr("leaving"))
            stepped(tr("leave_day"), dayText(at), p, minus: { step(m, day: true, by: -1) }, plus: { step(m, day: true, by: 1) })
            stepped(tr("leave_time"), clock(at), p, minus: { step(m, day: false, by: -1) }, plus: { step(m, day: false, by: 1) })
            line(tr("pace"), value: paceName(m.pace)) {
                Missions.shared.setPace(session: notebook.session, mission: m.id, pace: m.pace.next())
                notebook.save()
            }
            section(tr("on_the_phone"))
            let maps = mapsCover(m), relief = reliefCover(m)
            line(tr("cover_maps"), value: maps.map { $0 ? tr("state_yes") : tr("state_no") } ?? "–") {
                if maps == false { panel = .maps(nil, []) }
            }
            line(tr("cover_relief"), value: relief.map { $0 ? tr("state_yes") : tr("state_no") } ?? "–") {}
            section(tr("mission"))
            line(tr("send_the_mission"), value: "›") { sendMission(m) }
            line(tr("rename"), value: "›") {
                name = m.name
                panel = .renameMission(id)
            }
            if notebook.session.mayDecide(id: m.id) {
                Button { panel = .deleteMission(id) } label: {
                    Text(tr("delete")).font(.system(size: Look.text)).foregroundStyle(p.error)
                        .padding(.horizontal, Look.padding).frame(maxWidth: .infinity, minHeight: Look.line, alignment: .leading)
                        .contentShape(Rectangle())
                }
            }
            HStack(spacing: 8) {
                wide(tr("before_you_go"), p, filled: false) { panel = .beforeYouGo(id) }
                // Greyed without a main itinerary; touched, it says so.
                wide(tr("start_mission"), p, filled: true) { startMission(m) }
                    .opacity(m.main == nil ? Double(Design.shared.DISABLED_ALPHA) : 1)
            }
            .padding(Look.padding)
        }
    }

    /// The kind a new itinerary starts on: the main first, then a return, then an alternative.
    private func kindToAdd(_ m: Mission) -> ItineraryKind {
        if !m.itineraries.contains(where: { $0.kind == .main }) { return .main }
        if !m.itineraries.contains(where: { $0.kind == .return_ }) { return .return_ }
        return .alt
    }

    /// A line with − and + at its right: the day or the time of leaving; each a full line high, for gloves.
    private func stepped(_ label: String, _ value: String, _ p: Palette, minus: @escaping () -> Void, plus: @escaping () -> Void) -> some View {
        HStack(spacing: 0) {
            line(label, value: value) {}
            square("−", p, minus)
            square("+", p, plus)
        }
    }

    private func square(_ text: String, _ p: Palette, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(text).font(.system(size: Look.text * 1.4, weight: .bold)).foregroundStyle(p.ink)
                .frame(width: Look.line, height: Look.line).contentShape(Rectangle())
        }
        .accessibilityLabel(text)
    }

    private func addWay(_ id: String, _ chosen: ItineraryKind, _ p: Palette) -> some View {
        let m = mission(id)
        let hasMain = m?.itineraries.contains { $0.kind == .main } ?? false
        return Group {
            section(tr("itinerary_kind"), first: true)
            ForEach(ItineraryKind.entries, id: \.field) { k in
                let sub = k == .main ? tr(hasMain ? "kind_main_replace" : "kind_main_sub") : tr(k == .alt ? "kind_alt_sub" : "kind_return_sub")
                line(kindName(k), sub: sub, value: k == chosen ? "✓" : nil) { panel = .addWay(id, k.field) }
            }
            section(tr("the_way"))
            line(tr("draw_at_crosshair"), value: "›") { drawWay(id, chosen) }
            line(tr("take_my_line"), value: "›") { panel = .takeLine(id, chosen.field) }
        }
    }

    /// *Draw it at the crosshair*: the drawing panel with its own title; the line is named after the mission and its kind, becomes
    /// the itinerary when kept, and the mission opens again once it ends, unless another panel was opened meanwhile.
    private func drawWay(_ id: String, _ k: ItineraryKind) {
        let missionName = mission(id)?.name ?? ""
        let notebook = notebook
        let back = $panel
        panel = nil
        Tools.shared.startDraw(kind: Kinds.shared.LINE, title: tr(k == .main ? "draw_main" : k == .alt ? "draw_alt" : "draw_return"),
                               name: "\(missionName) – \(kindName(k))") { line in
            if let line, let o = notebook.object(line), let m = notebook.object(id) {
                Missions.shared.add(session: notebook.session, mission: m.id, kind: k, line: o.id)
                notebook.save()
            }
            if back.wrappedValue == nil { back.wrappedValue = .mission(id) }
        }
    }

    private func takeLine(_ id: String, _ k: ItineraryKind, _ p: Palette) -> some View {
        let inIt = Set((mission(id)?.itineraries ?? []).map { "\($0.line)" })
        let items = LibraryKt.libraryItems(objects: Array(objects.values), tab: .shapes, from: place ?? LatLon(lat: 0, lon: 0),
                                           bearing: { _, _ in KotlinDouble(value: 0) }, hidden: notebook.hidden)
            .filter { item in notebook.object("\(item.id)")?.kind == Kinds.shared.LINE && !inIt.contains("\(item.id)") }
        return Group {
            if items.isEmpty {
                Text(tr("no_line_to_take")).font(.system(size: Look.text)).padding(Look.padding)
            }
            ForEach(items, id: \.self) { item in
                line(item.name, sub: measures(nil, item.length.map { Search.shared.distanceText(meters: $0.doubleValue) })) {
                    if let o = notebook.object("\(item.id)"), let m = notebook.object(id) {
                        Missions.shared.add(session: notebook.session, mission: m.id, kind: k, line: o.id)
                        notebook.save()
                    }
                    panel = .mission(id)
                }
            }
        }
    }

    @ViewBuilder private func wayScreen(_ m: Mission, _ lineId: String, _ p: Palette) -> some View {
        let id = "\(m.id)"
        if let w = m.itineraries.first(where: { "\($0.line)" == lineId }) {
            let points = w.missing ? [] : Missions.shared.onTheWay(path: w.path, objects: Array(objects.values))
            let read = along(w)
            let pad = EdgeInsets(top: 2, leading: Look.padding, bottom: 2, trailing: Look.padding)
            if w.missing {
                Text(tr("way_missing")).font(.system(size: Look.text, weight: .bold)).padding(pad)
            } else {
                Text(measures(nil, Search.shared.distanceText(meters: Shapes.shared.length(points: w.path, closed: false))) ?? "")
                    .font(.system(size: Look.text, weight: .bold)).padding(pad)
                if let read, let a = read {
                    let f = Missions.shared.figures(along: a, pace: m.pace)
                    Text(tr("climb", Int(f.up.rounded()), Int(f.down.rounded()))).font(.system(size: Look.small)).foregroundStyle(p.muted).padding(pad)
                    Text(tr("walk", Walking.shared.text(minutes: f.minutes))).font(.system(size: Look.small)).foregroundStyle(p.muted).padding(pad)
                    WayProfile(along: a, steep: f.steep, points: points, theme: theme).padding(pad)
                    Text(f.steep.isEmpty ? tr("steep_none") : trN("steep_parts", f.steep.count))
                        .font(.system(size: Look.small)).foregroundStyle(p.muted).padding(pad)
                } else if read != nil {
                    Text(tr("climb_unknown")).font(.system(size: Look.small)).foregroundStyle(p.muted).padding(pad)
                }
                line(tr("see_on_map")) {
                    panel = nil
                    see(w.path)
                }
                line(tr("edit_points"), value: "›") { editWay(id, w) }
                line(tr("itinerary_kind"), value: kindName(w.kind)) {
                    let old = Missions.shared.setKind(session: notebook.session, mission: m.id, line: w.line, kind: w.kind.next())
                    notebook.save()
                    if let old {
                        let name = m.itineraries.first { "\($0.line)" == "\(old)" }?.shape?.name ?? ""
                        here.show(tr("main_swapped", name, kindName(w.kind)))
                    }
                }
                line(tr("reverse_it")) {
                    Missions.shared.reverse(session: notebook.session, line: w.line)
                    notebook.save()
                    here.show(tr("way_reversed"))
                }
                ForEach(Array(points.enumerated()), id: \.offset) { i, pt in
                    if i == 0 { section(tr("points_on_the_way")) }
                    line(pt.point.name ?? "", sub: tr("at_along", Search.shared.distanceText(meters: pt.along))) {
                        if let at = notebook.places(pt.point).first {
                            panel = nil
                            see([at])
                        }
                    }
                }
            }
            line(tr("take_out")) {
                Missions.shared.takeOut(session: notebook.session, mission: m.id, line: w.line)
                notebook.save()
                panel = .mission(id)
            }
        }
    }

    /// *Send the mission* (F6c): its text (the mission, its lines, the user's points within 50 m of them), copied as *Send or paste* does,
    /// then the same message screen; back returns to the mission.
    func sendMission(_ m: Mission) {
        let pieces = PasteObjects.shared.text(objects: PasteObjects.shared.forMission(mission: m, objects: Array(objects.values)))
        if !pieces.isEmpty { UIPasteboard.general.string = pieces.joined(separator: "\n") }
        panel = .sentMission("\(m.id)", pieces)
    }

    /// *Start*: follows the main itinerary and records the track under the mission's name and the date; a track already recording is
    /// renamed and goes on (F6b).
    func startMission(_ m: Mission) {
        guard m.main != nil else { return here.show(tr("no_main_yet")) }
        guard follower.start(m.id) else { return }
        let date = DateFormatter()
        date.dateStyle = .medium
        let named = tr("follow_track_name", m.name, date.string(from: Date()))
        if Track.shared.recording {
            Track.shared.rename(named)
        } else {
            Track.shared.nextName = named
            Track.shared.toggle(here.me)
        }
        if ![.denied, .restricted].contains(CLLocationManager().authorizationStatus), let map = here.map { Here.show(map) }
        panel = nil
        follower.tucked = false
        follower.update(here.me, now: Date())
        here.show(tr("follow_started", m.name))
    }

    /// Ends the mission: the track is kept, and the summary shown.
    func endMission() {
        if let summary = follower.endMission() { panel = summary }
    }

    /// The mission being followed (design 8): the itineraries as a choice, turn back, end it.
    private func followingScreen(_ p: Palette) -> some View {
        let state = follower.state
        let ways = follower.way()?.mission.itineraries.filter { !$0.missing } ?? []
        return Group {
            ForEach(Array(ways.enumerated()), id: \.offset) { i, way in
                if i == 0 { section(tr("follow_which_way"), first: true) }
                let here = "\(way.line)" == state.map { "\($0.line)" }
                let off = follower.distanceTo(way.line)
                let sub: String? = off == nil ? way.shape?.name : here ? tr("follow_here_on") : tr("follow_here", Search.shared.distanceText(meters: off!))
                line(kindName(way.kind), sub: sub, value: here ? "✓" : nil) { follower.switchTo(way.line) }
            }
            section(tr("mission"))
            line(tr(state?.reversed == true ? "follow_turn_again" : "follow_turn_back"), sub: tr("follow_turn_back_sub")) { follower.turnBack() }
            Button { endMission() } label: {
                VStack(alignment: .leading, spacing: 1) {
                    Text(tr("follow_end")).font(.system(size: Look.text)).foregroundStyle(p.error)
                    Text(tr("follow_end_sub")).font(.system(size: Look.small)).foregroundStyle(p.muted)
                }
                .padding(.horizontal, Look.padding).padding(.vertical, 6)
                .frame(maxWidth: .infinity, minHeight: Look.line, alignment: .leading).contentShape(Rectangle())
            }
        }
    }

    /// The end of a mission (design 9): what was walked, in how long, when, and the track kept.
    private func followDone(_ name: String, _ metres: Double?, _ minutes: Int, _ at: Int64, _ track: String?, _ p: Palette) -> some View {
        let texts = [name,
                     metres.map { tr("follow_walked", Search.shared.distanceText(meters: $0), span(minutes)) },
                     tr("follow_back_home", clock(at)),
                     track.map { tr("follow_saved", $0) } ?? tr("follow_no_track")].compactMap { $0 }
        return VStack(alignment: .leading, spacing: 8) {
            ForEach(Array(texts.enumerated()), id: \.offset) { i, t in
                Text(t).font(.system(size: Look.text, weight: i == 0 ? .bold : .regular))
            }
        }
        .padding(Look.padding)
    }

    /// *Edit the points* (F9) of an itinerary; its sheet opens again after.
    private func editWay(_ id: String, _ w: Itinerary) {
        guard let shape = w.shape else { return }
        let back = $panel
        let line = "\(w.line)"
        panel = nil
        Tools.shared.startEdit(shape, here) { _ in
            if back.wrappedValue == nil { back.wrappedValue = .way(id, line) }
        }
    }

    @ViewBuilder private func beforeYouGo(_ m: Mission, _ p: Palette) -> some View {
        let pad = EdgeInsets(top: 2, leading: Look.padding, bottom: 2, trailing: Look.padding)
        let main = m.main
        let mainRead = main.flatMap { along($0) }
        let mainAlong: PathRelief.Along? = mainRead.flatMap { $0 }
        let ret: PathRelief.Along? = m.firstReturn.flatMap { along($0) }.flatMap { $0 }
        let at = leave(m)
        let plan: Plan? = mainAlong.map { a in
            Plan.companion.of(leave: at, main: a, ret: ret, pace: m.pace,
                              dark: main?.path.first.flatMap { dark($0, at) }.map { KotlinLong(value: $0) })
        }
        if main == nil {
            Text(tr("no_main_yet")).font(.system(size: Look.text, weight: .bold)).padding(pad)
        } else if let plan {
            answer(plan, pad)
        } else if mainRead != nil {
            Text(tr("no_relief_main")).font(.system(size: Look.text, weight: .bold)).padding(pad)
        }
        if let a = mainAlong, let plan {
            section(tr("title_main"))
            let f = Missions.shared.figures(along: a, pace: m.pace)
            Text("\(Search.shared.distanceText(meters: f.length)) · \(Walking.shared.text(minutes: f.minutes))")
                .font(.system(size: Look.title, weight: .bold)).padding(pad)
            Text(tr("climb", Int(f.up.rounded()), Int(f.down.rounded()))).font(.system(size: Look.text)).padding(pad)
            Text(tr("leave_and_arrive", clock(plan.leave), clock(plan.arrive))).font(.system(size: Look.text)).padding(pad)
        }
        if let r = ret {
            section(tr("return_by"))
            let f = Missions.shared.figures(along: r, pace: m.pace)
            Text("\(Search.shared.distanceText(meters: f.length)) · \(Walking.shared.text(minutes: f.minutes))")
                .font(.system(size: Look.text)).padding(pad)
            Text(tr("climb", Int(f.up.rounded()), Int(f.down.rounded()))).font(.system(size: Look.small)).padding(pad)
        }
        let alts = m.itineraries.filter { $0.kind == .alt && !$0.missing }
        if !alts.isEmpty {
            section(tr("alternatives"))
            ForEach(Array(alts.enumerated()), id: \.offset) { _, a in
                let f: Figures? = along(a).flatMap { $0 }.map { Missions.shared.figures(along: $0, pace: m.pace) }
                let figures = f.map { "\(Search.shared.distanceText(meters: $0.length)) · \(Walking.shared.text(minutes: $0.minutes))" }
                    ?? Search.shared.distanceText(meters: Shapes.shared.length(points: a.path, closed: false))
                Text("\(a.shape?.name ?? ""): \(figures)").font(.system(size: Look.text)).padding(pad)
            }
        }
        if let maps = mapsCover(m) {
            section(tr("on_the_phone"))
            let relief = reliefCover(m) == true
            Text(tr("maps_and_relief", maps ? tr("state_yes") : tr("state_no"), relief ? tr("state_yes") : tr("state_no")))
                .font(.system(size: Look.text)).padding(pad)
        }
        wide(tr("start_mission"), p, filled: true) { startMission(m) }
            .opacity(m.main == nil ? Double(Design.shared.DISABLED_ALPHA) : 1)
            .padding(Look.padding)
    }

    /// The answer first, in words (D-110), then the latest time to turn back (D-113).
    @ViewBuilder private func answer(_ plan: Plan, _ pad: EdgeInsets) -> some View {
        let before = plan.beforeDark?.boolValue
        let title: String? = before == nil ? (plan.hasReturn ? tr("back_at", clock(plan.back)) : nil)
            : plan.hasReturn ? tr(before! ? "back_before_dark" : "back_after_dark") : tr(before! ? "arrive_before_dark" : "arrive_after_dark")
        if let title { Text(title).font(.system(size: Look.title, weight: .bold)).padding(pad) }
        if let margin = plan.marginMinutes?.intValue {
            Text(margin >= 0 ? tr("to_spare", span(margin)) : tr("too_late", span(-margin))).font(.system(size: Look.text)).padding(pad)
        }
        if let dark = plan.dark?.int64Value {
            Text(plan.hasReturn ? tr("back_and_dark", clock(plan.back), clock(dark)) : tr("arrive_and_dark", clock(plan.back), clock(dark)))
                .font(.system(size: Look.text)).padding(pad)
        } else {
            Text(tr("no_dark")).font(.system(size: Look.text)).padding(pad)
        }
        if let t = plan.turnBack {
            let at = t.at?.int64Value
            Text(at == nil ? tr("turn_back_too_late") : t.atTheEnd ? tr("leave_end_by", clock(at!)) : tr("turn_back_by", clock(at!)))
                .font(.system(size: Look.text, weight: .bold)).padding(pad)
            if at != nil {
                Text(!t.atTheEnd ? tr("turn_back_out", Search.shared.distanceText(meters: t.metres)) : tr(t.byReturn ? "leave_end_return" : "leave_end_same"))
                    .font(.system(size: Look.text)).padding(pad)
            }
        }
    }

    private func renameMission(_ id: String, _ p: Palette) -> some View {
        func done() {
            let text = name.trimmingCharacters(in: .whitespaces)
            if let m = notebook.object(id), !text.isEmpty {
                notebook.points.update(id: m.id, fields: [Fields.shared.NAME: text])
            }
            panel = .mission(id)
        }
        return VStack(spacing: 10) {
            TextField("", text: $name).font(.system(size: Look.text)).padding(12).frame(minHeight: Look.button)
                .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
                .submitLabel(.done).onSubmit(done)
                .focused($typing).onAppear { typing = true }
            HStack(spacing: 8) {
                wide(tr("ok"), p, filled: true, done)
                wide(tr("cancel"), p, filled: false) { panel = .mission(id) }
            }
        }
        .padding(14)
    }

    private func deleteMission(_ id: String, _ p: Palette) -> some View {
        let m = mission(id)
        return VStack(alignment: .leading, spacing: 10) {
            Text(m?.name ?? "").font(.system(size: Look.text, weight: .bold))
            Text(tr("delete_for_good")).font(.system(size: Look.text))
            Text(tr("mission_lines_stay")).font(.system(size: Look.small)).foregroundStyle(p.muted)
            HStack(spacing: 8) {
                wide(tr("cancel"), p, filled: false) { panel = .mission(id) }
                wide(tr("delete"), p, filled: false, destroys: true) {
                    if let o = notebook.object(id) {
                        notebook.session.delete(id: o.id)
                        notebook.save()
                        notebook.say(tr("mission_deleted", o.name ?? ""))
                    }
                    panel = .missions
                }
            }
        }
        .padding(14)
    }
}

/// The ground along an itinerary (F7's profile), its steep parts hatched with a bar under each (told by their shape, also in red
/// night), and the points on the way marked by a dotted line and their name under it (Android's `WayProfile`).
struct WayProfile: View {
    let along: PathRelief.Along
    let steep: [Stretch]
    let points: [OnTheWay]
    let theme: MapTheme

    var body: some View {
        let p = Palette.of(theme)
        Canvas { c, size in
            let e = along.elevations.map(\.doubleValue), d = along.distances.map(\.doubleValue)
            guard e.count > 1, let low = e.min(), let high = e.max(), let end = d.last, end > 0 else { return }
            let labels: CGFloat = 16, bar: CGFloat = 3
            let h = size.height - labels - bar * 2
            let span = max(high - low, 20)
            func x(_ metres: Double) -> CGFloat { size.width * CGFloat(metres / end) }
            func y(_ m: Double) -> CGFloat { h * CGFloat(1 - (m - low) / span) }
            var ground = Path()
            ground.move(to: CGPoint(x: 0, y: h))
            for (m, at) in zip(e, d) { ground.addLine(to: CGPoint(x: x(at), y: y(m))) }
            ground.addLine(to: CGPoint(x: size.width, y: h))
            ground.closeSubpath()
            c.fill(ground, with: .color(p.ink.opacity(Double(Design.shared.GROUND_ALPHA))))
            for part in steep {
                c.drawLayer { layer in
                    layer.clip(to: ground)
                    layer.clip(to: Path(CGRect(x: x(part.from), y: 0, width: x(part.to) - x(part.from), height: h)))
                    var hatch = Path()
                    var at = x(part.from) - h
                    while at < x(part.to) {
                        hatch.move(to: CGPoint(x: at, y: h))
                        hatch.addLine(to: CGPoint(x: at + h, y: 0))
                        at += 7
                    }
                    layer.stroke(hatch, with: .color(p.ink), lineWidth: 1.5)
                }
                c.fill(Path(CGRect(x: x(part.from), y: h + bar / 2, width: x(part.to) - x(part.from), height: bar)), with: .color(p.ink))
            }
            var free: CGFloat = 0
            for pt in points {
                let px = x(pt.along)
                var line = Path()
                line.move(to: CGPoint(x: px, y: 0))
                line.addLine(to: CGPoint(x: px, y: h))
                c.stroke(line, with: .color(p.ink), style: StrokeStyle(lineWidth: 1, dash: [4, 4]))
                let text = c.resolve(Text(pt.point.name ?? "").font(.system(size: Look.small)).foregroundColor(p.ink))
                let width = text.measure(in: CGSize(width: size.width, height: labels)).width
                let left = min(max(px - width / 2, 0), max(size.width - width, 0))
                // A name that would sit on the one before is left out: the list under the profile has them all.
                if left < free { continue }
                c.draw(text, at: CGPoint(x: left, y: h + bar * 2), anchor: .topLeading)
                free = left + width + 4
            }
        }
        .frame(maxWidth: .infinity).frame(height: 84)
        .accessibilityHidden(true)
    }
}
