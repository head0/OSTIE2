import OstieCore
import SwiftUI

/// What the panel over the map shows, as Android's `LibraryScreen` (blocks I2, I4).
enum Panel: Equatable {
    case menu, settings, about
    /// *All actions* (D-59) and the Map panel behind the Map button (block I3).
    case actions, layers
    /// *What is shown on the map*, under Settings.
    case shown
    /// The position under the crosshair in every format, to copy one or show it in the readout (F-23).
    case formats(LatLon)
    /// *My points and tracks*, one tab; an object's sheet, its new name, the question before deleting it (block I2).
    case things(LibraryTab), sheet(String), rename(String), delete(String)
    /// The symbol panel: for a new point under the crosshair, or for this point (F-03).
    case symbols(String?)
    /// *Send or paste* (F-30): its three lines, the elements to tick, the text made, a paste read, what was added.
    case exchange, choose(Set<String>), sent([String]), pasted, added([String])
    /// The maps screen (U1): a tab (`nil`: the core chooses), the groups opened in *Download*; the question before deleting a map.
    case maps(MapTab?, [String]), deleteMap(String)
    /// Cutting the view out of a source (F-25), and typing a source in (F-24).
    case cut(TileSource, TileArea), addSource, renameSource(TileSource)
    /// Menu › Missions (F5, D-110): the list, a mission (its id), *Add an itinerary* (mission, kind), *Take one of my lines*
    /// (mission, kind), an itinerary's sheet (mission, line), *Before you go*, rename, the question before deleting.
    case missions, mission(String), addWay(String, String), takeLine(String, String), way(String, String)
    case beforeYouGo(String), renameMission(String), deleteMission(String)
    /// The mission being followed (F6b): which way, turn back, end it; the end: name, metres walked, minutes, when, the track kept.
    case following, followDone(String, Double?, Int, Int64, String?)
    /// *Send the mission* (F6c): the text made and copied, the message screen; back returns to the mission (its id).
    case sentMission(String, [String])
    /// The screen that explains the app (G1, D-114); `true`: opened from Settings, so back returns there.
    case explain(Bool)
}

/// The panel of the mock-up, as Android's `LibraryPanel.kt`: a side panel in landscape, from the bottom in portrait;
/// a title with ‹ and ✕, lines of 54 points for gloves (D-64). The short menu holds what the iPhone has so far.
struct PanelView: View {
    @Binding var panel: Panel?
    let place: LatLon?
    let theme: MapTheme
    let landscape: Bool
    let here: Here
    /// What opened the maps screen wants said on it (*Keep the map*).
    let notice: String?
    /// Frames an object's places on the map (*See on the map*).
    let see: ([LatLon]) -> Void
    /// The map screen's own actions: those of the wheel, and the search.
    let choose: (WheelAction) -> Void
    let search: () -> Void
    @ObservedObject var notebook = Notebook.shared
    @ObservedObject var follower = Follower.shared
    @ObservedObject var downloads = Downloads.shared
    @State var mapIndex = MapFolder.index()
    @State var row = 0
    @State var mapsMessage: String?
    @State var picking = false
    @ObservedObject var cutter = Cutter.shared
    /// The weight of one tile of the area to cut; `nil` while a few are weighed.
    @State var tileBytes: Int64?
    @State var sourceName = ""
    @State var sourceAddress = ""
    @AppStorage("theme") private var themeName = "DAY"
    @AppStorage("coordinate-format") var format = "MGRS"
    @AppStorage("grid") private var grid = true
    @AppStorage(NorthLock.key) private var northLock = false
    @AppStorage("relief") private var relief = true
    @AppStorage("contours") private var contours = true
    /// The list of layers (D-104) as text; written by `setLayers`, which also builds the style again.
    @AppStorage("map-layers") private var layersText = ""
    /// The layer being dragged by its handle, and how far its line is from its place.
    @State private var dragged: String?
    @State private var dragBase = 0
    @State private var dragOffset: CGFloat = 0
    /// The list *Send or paste* was opened from, to go back to it; `nil`: the short menu.
    @State var exchangeFrom: LibraryTab?
    @AppStorage("angles") var anglesName = "DEGREES"
    private let shown = ShownChoice()
    private let sky = SkyChoice()
    @AppStorage("screen") private var screen = ScreenMode.companion.DEFAULT.name
    @State private var picked = 0
    @State var name = ""
    @State var pick = 0
    /// F5: the relief along the itineraries of the mission on screen, by line and shape (`missionReads`).
    @State var reads: [String: PathRelief.Along?] = [:]
    @State var glyph = ""
    @FocusState var typing: Bool

    /// The short menu in landscape is tighter than the other screens of the panel.
    private var short: Bool { landscape && panel == .menu }

    var body: some View {
        let p = Palette.of(theme)
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 4) {
                if back != nil { button("‹", p) { panel = back } }
                panelTitle(title)
                Spacer()
                button("✕", p) { panel = nil }
            }
            .padding(EdgeInsets(top: short ? 0 : 6, leading: 14, bottom: short ? 0 : 4, trailing: 8))
            ScrollViewReader { list in
                ScrollView { VStack(alignment: .leading, spacing: 0) { content(p) } }
                    // The selected line of the maps screen stays in sight, as on Android.
                    .onChange(of: row) { list.scrollTo(row, anchor: .center) }
                    // The point's own symbol, when it is further down.
                    .onChange(of: pick) { list.scrollTo("symbol-\(pick)") }
                    // Simulator pictures: `-explainEnd YES` shows the screen that explains the app scrolled to its end.
                    .onAppear {
                        if case .explain = panel, Launch.bool("explainEnd") {
                            DispatchQueue.main.asyncAfter(deadline: .now() + 1) { list.scrollTo("explain-end", anchor: .bottom) }
                        }
                    }
                    .scrollHint(p.muted)
            }
            // Out of the scrolled list, so that they are seen however long the list is, as on Android.
            if case let .maps(tab, path) = panel { mapButtons(browsing(tab, path), p) }
            if case let .symbols(id) = panel { symbolButtons(id, p) }
            // *Got it*: under the scroll, so it is in sight however long the screen is.
            if case .explain = panel { wide(tr("explain_close"), p, filled: true) { panel = nil }.padding(Look.padding) }
        }
        .foregroundStyle(p.ink)
        .monospacedDigit() // a changing figure does not shift (D-76)
        .background(p.panel, in: RoundedRectangle(cornerRadius: Look.corner))
        .onChange(of: panel) {
            if case .maps = panel { row = 0 }
            selectFirstSource()
            mapsMessage = nil
            if case let .cut(_, area) = panel {
                Tools.shared.keepFrame = area
            } else {
                // Leaving the cut screen cancels a cut under way, as Back and Close do on Android.
                Tools.shared.keepFrame = nil
                cutter.cancel()
            }
        }
        // The regions arrive before the sources in the list: the selection moves past them, as on Android.
        .onChange(of: downloads.catalogue == nil) { selectFirstSource() }
        .onReceive(NotificationCenter.default.publisher(for: .mapsChanged)) { _ in mapIndex = MapFolder.index() }
        .onAppear { if downloads.catalogue == nil { downloads.readCatalogue() } }
        .fileImporter(isPresented: $picking, allowedContentTypes: [.item]) { result in
            if case let .success(url) = result { Import.open(url) }
        }
    }

    private var title: String {
        switch panel {
        case .settings: tr("settings")
        case .actions: tr("all_actions")
        case .layers: tr("map_panel_title")
        case .about: tr("about")
        case .explain: tr("how_ostie_works")
        case .shown: tr("shown_on_map")
        case .formats: tr("position_formats")
        case .things: tr("my_things")
        case let .sheet(id): notebook.object(id)?.name ?? ""
        case .rename: tr("rename")
        case .delete: tr("delete_for_good")
        case let .symbols(id): id.flatMap { notebook.object($0)?.name } ?? tr("new_point")
        case .exchange, .choose, .sent, .sentMission: tr("send_paste")
        case .pasted, .added: tr("paste_a_text")
        case let .maps(_, path) where !path.isEmpty: ([tr("download")] + path.map(Self.groupName)).joined(separator: " › ")
        case .maps: tr("maps_button")
        case .deleteMap: tr("ios_delete_map_title")
        case let .cut(source, _): tr("cut_title", source.plainName)
        case .addSource: tr("ios_add_source_title")
        case .missions, .mission, .addWay, .takeLine, .way, .beforeYouGo, .renameMission, .deleteMission, .following, .followDone: missionTitle
        case let .renameSource(source): tr("source_rename_title", source.name)
        default: "OSTIE"
        }
    }

    private var back: Panel? {
        switch panel {
        case .settings, .actions, .things: .menu
        case .about, .shown, .explain(true): .settings
        case .exchange: exchangeFrom.map { .things($0) } ?? .menu
        case .choose, .sent, .pasted: .exchange
        case let .sentMission(id, _): .mission(id)
        case let .sheet(id): .things(notebook.object(id).map { LibraryTab.companion.of(kind: $0.kind) } ?? .points)
        case let .rename(id), let .delete(id), let .symbols(id?): .sheet(id)
        case let .maps(_, path) where !path.isEmpty: .maps(MapTab.download, Array(path.dropLast()))
        case .deleteMap: .maps(MapTab.mine, [])
        case .cut, .addSource, .renameSource: .maps(MapTab.download, [])
        case .missions: .menu
        case .mission: .missions
        case let .addWay(m, _), let .way(m, _), let .beforeYouGo(m), let .renameMission(m), let .deleteMission(m): .mission(m)
        case let .takeLine(m, kind): .addWay(m, kind)
        default: nil
        }
    }

    @ViewBuilder private func content(_ p: Palette) -> some View {
        switch panel {
        case .settings: settings(p)
        case .actions: allActions(p)
        case .layers: layers(p)
        case .about: about
        case .explain: explain(p)
        case .shown:
            section(tr("under_the_position"), first: true)
            ForEach(ReadoutItem.entries, id: \.name) { item in
                line(Self.shownLabel(item), value: shown.on(item) ? tr("state_yes") : tr("state_no")) { shown.toggle(item) }
            }
            section(tr("status_pills"))
            ForEach(SkyPill.entries, id: \.name) { pill in
                line(SkyPills.label(pill), value: sky.on(pill) ? tr("state_yes") : tr("state_no")) { sky.toggle(pill) }
            }
            line(tr("sky_hunting_offset"), value: SkyKt.offsetText(minutes: Int32(sky.offset))) { sky.nextOffset() }
        case let .formats(at): formats(at, p)
        case let .things(tab): things(tab, p)
        case let .sheet(id): sheet(id, p)
        case let .rename(id): rename(id, p)
        case let .delete(id): delete(id, p)
        case let .symbols(id): symbols(id, p)
        case .exchange: exchange(p)
        case let .choose(ticked): choose(ticked, p)
        case let .sent(pieces): sent(pieces, p)
        case let .sentMission(_, pieces): sent(pieces, p, mission: true)
        case .pasted: pasted(p)
        case let .added(ids): added(ids, p)
        case let .maps(tab, path): maps(tab, path, p)
        case let .deleteMap(stem): deleteMap(stem, p)
        case let .cut(source, area): cut(source, area, p)
        case .addSource: addSource(p)
        case .missions, .mission, .addWay, .takeLine, .way, .beforeYouGo, .renameMission, .deleteMission, .following, .followDone: missionContent(p)
        case let .renameSource(source): renameSource(source, p)
        default:
            // While a mission is followed, Menu › Missions is that mission's panel (F6b).
            line(tr("missions"), value: "›") { panel = follower.state != nil ? .following : .missions }
            line(tr("my_things"), value: "›") { panel = .things(.points) }
            line(tr("send_paste"), value: "›") {
                exchangeFrom = nil
                panel = .exchange
            }
            line(tr("my_maps"), value: "›") { panel = .maps(MapTab.mine, []) }
            line(tr("settings"), value: "›") { panel = .settings }
            line(tr("all_actions"), value: "›") { panel = .actions }
        }
    }

    /// Android's *All actions* (D-59): its three groups and words, less *Over lock screen* (Android only).
    @ViewBuilder private func allActions(_ p: Palette) -> some View {
        groupTitle(tr("menu_group_map"))
        line(tr("my_position")) {
            panel = nil
            here.recenter()
        }
        line(tr("search_button")) {
            panel = nil
            search()
        }
        line(tr("menu_map_panel")) { panel = .layers }
        line(tr("menu_next_view")) {
            panel = nil
            showNextView()
        }
        line(tr("my_maps")) { panel = .maps(MapTab.mine, []) }
        line(tr("menu_next_map")) {
            panel = nil
            nextMapOnTop()
        }
        groupTitle(tr("menu_group_points"))
        line(tr("drop_point")) {
            panel = nil
            if let place {
                notebook.drop(at: place, readout: Readout.companion.at(here: place, seen: here.seen, format: ReadoutPanel.format(format)))
            }
        }
        line(tr("point_symbol")) { panel = .symbols(here.map.flatMap(notebook.pointUnder).map { "\($0.id)" }) }
        action(Tools.shared.target == nil ? tr("go_there") : tr("stop_navigation"), .goThere)
        // The measure starts or ends here; the wheel's ruler places it (F8), and so does the next line.
        line(Tools.shared.measureFrom == nil ? tr("measure") : tr("stop_measure")) {
            panel = nil
            Tools.shared.toggleMeasure(here)
        }
        line(tr("place_measure")) {
            panel = nil
            Tools.shared.placeMeasure(here)
        }
        action(Track.shared.recording ? tr("stop_track") : tr("record_track"), .track)
        groupTitle(tr("menu_group_settings"))
        line(tr("menu_grid"), value: grid ? tr("state_on") : tr("state_off")) {
            panel = nil
            grid.toggle()
        }
        line(tr("menu_north_lock"), value: northLock ? tr("state_on") : tr("state_off")) {
            panel = nil
            NorthLock.toggle(here)
        }
        line(tr("position_formats")) { if let place { panel = .formats(place) } }
        line(tr("settings")) { panel = .settings }
    }

    /// *Group title* of `docs/DESIGN.md` (D-101), for *All actions* alone: as large as a panel's title, over a rule
    /// right above its first line.
    private func groupTitle(_ text: String) -> some View {
        let p = Palette.of(theme)
        return VStack(alignment: .leading, spacing: Look.groupTitleBelow) {
            Text(text).font(.system(size: Look.title, weight: .bold)).foregroundStyle(p.ink)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, Look.sectionInset)
                .accessibilityAddTraits(.isHeader)
            Rectangle().fill(p.muted).frame(height: Look.groupRule)
        }
        .padding(.top, Look.groupTitleAbove)
    }

    private func action(_ label: String, _ action: WheelAction) -> some View {
        line(label) {
            panel = nil
            choose(action)
        }
    }

    private func nextMapOnTop() {
        let index = MapFolder.index()
        let next = index.nextOnTop()
        guard next != index, let top = next.maps.first else { return here.show(tr("map_only_one")) }
        MapFolder.write(next)
        here.show(tr("map_next_on_top", top.name))
    }

    /// Android's *Next view* (its Volume −): map on top, photos on top, map lines on top.
    private func showNextView() {
        let on = Maps.onScreen(here.map)
        guard let next = Maps.list.next(onScreen: on) else { return here.show(tr("no_photo")) }
        setLayers(next)
        here.show(tr("on_top_now", Maps.layerName(next.listed(onScreen: on).first { $0.shown }?.key ?? "")))
    }

    private func setLayers(_ list: LayerList) {
        guard list != Maps.list else { return }
        layersText = list.encode()
        NotificationCenter.default.post(name: .mapsChanged, object: nil) // the style is built again
    }

    /// The Map panel as Android's (D-104): the layers listed now, then grid, relief, contour lines and the ways to more maps.
    @ViewBuilder private func layers(_ p: Palette) -> some View {
        // Read here, so that this view depends on it: the list itself is read from the settings (`Maps.list`), and a value that
        // is only written does not draw the screen again (the boxes and percents then looked pressed and did nothing).
        let _ = layersText
        let on = Maps.onScreen(here.map)
        let list = Maps.list.withSources(sources: Maps.sourced().filter { !$0.map.vector }.map(\.source))
        let listed = list.listed(onScreen: on)
        section(tr("what_i_see"), first: true)
        ForEach(Array(MapLayerListKt.mapPanelLines(listed: listed).enumerated()), id: \.offset) { _, item in
            switch item {
            case let layer as MapPanelLineLayer:
                if let at = listed.firstIndex(where: { $0.key == layer.key }) { layerRow(listed[at], at, list, on, p) }
            case is MapPanelLineGrid:
                line(tr("menu_grid"), value: grid ? tr("state_yes") : tr("state_no")) { grid.toggle() }
            case is MapPanelLineRelief:
                line(tr("layer_relief"), value: relief ? tr("state_yes") : tr("state_no")) {
                    relief.toggle()
                    NotificationCenter.default.post(name: .mapsChanged, object: nil)
                }
            case is MapPanelLineContours:
                line(tr("layer_contours"), value: contours ? tr("state_yes") : tr("state_no")) {
                    contours.toggle()
                    NotificationCenter.default.post(name: .mapsChanged, object: nil)
                }
            case is MapPanelLineKeepArea: line(tr("keep_this_area"), value: "›") { choose(.keepMap) }
            default: line(tr("all_my_maps"), value: "›") { panel = .maps(nil, []) }
            }
        }
    }

    /// One layer: the handle, its name over its percent, its box, − and +. Every target is a line high (54), for gloves.
    private func layerRow(_ layer: MapLayer, _ at: Int, _ list: LayerList, _ on: Set<String>, _ p: Palette) -> some View {
        let name = Maps.layerName(layer.key)
        let key = layer.key
        let step = Look.line
        let moving = dragged == key
        func move(_ to: Int) {
            let now = Maps.list.withSources(sources: Maps.sourced().filter { !$0.map.vector }.map(\.source))
            let keys = now.listed(onScreen: on).map(\.key)
            guard let from = keys.firstIndex(of: key), to >= 0, to < keys.count, to != from else { return }
            setLayers(now.moved(onScreen: on, from: Int32(from), to: Int32(to)))
        }
        return HStack(spacing: 0) {
            // A drag moves the line under the finger, one place at each line height; VoiceOver has two actions instead.
            Text("≡").font(.system(size: Look.text * 1.6)).frame(width: step, height: step).contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0, coordinateSpace: .global)
                        .onChanged { v in
                            if dragged != key {
                                dragged = key
                                dragBase = Maps.list.listed(onScreen: on).firstIndex { $0.key == key } ?? at
                            }
                            let count = Maps.list.listed(onScreen: on).count
                            let to = min(max(dragBase + Int((v.translation.height / step).rounded()), 0), count - 1)
                            move(to)
                            dragOffset = v.translation.height - CGFloat(to - dragBase) * step
                        }
                        .onEnded { _ in
                            dragged = nil
                            dragOffset = 0
                        }
                )
                .accessibilityElement()
                .accessibilityLabel(tr("layer_drag") + ": " + name)
                .accessibilityAddTraits(.isButton)
                .accessibilityAction(named: tr("ios_layer_move_up")) { move(at - 1) }
                .accessibilityAction(named: tr("ios_layer_move_down")) { move(at + 1) }
            VStack(alignment: .leading, spacing: 1) {
                Text(name).font(.system(size: Look.text)).lineLimit(2)
                Text("\(layer.percent) %").font(.system(size: Look.small)).foregroundStyle(p.muted)
            }
            Spacer(minLength: 4)
            Button { setLayers(list.shown(key: key, shown: !layer.shown)) } label: {
                RoundedRectangle(cornerRadius: Look.corner / 2).strokeBorder(p.ink, lineWidth: 2).frame(width: 28, height: 28)
                    .overlay { if layer.shown { Text("✓").font(.system(size: Look.text, weight: .bold)) } }
                    .frame(width: step, height: step).contentShape(Rectangle())
            }
            .accessibilityLabel(name)
            .accessibilityValue(layer.shown ? tr("state_yes") : tr("state_no"))
            button("−", p) { setLayers(list.percent(key: key, by: -1)) }
            button("+", p) { setLayers(list.percent(key: key, by: 1)) }
        }
        .foregroundStyle(p.ink)
        .padding(.leading, Look.padding / 2).padding(.trailing, Look.gap)
        .frame(minHeight: step)
        .background(moving ? p.raised : .clear)
        .offset(y: moving ? dragOffset : 0)
        .zIndex(moving ? 1 : 0)
    }

    /// Android's Settings (block I4), less what the iPhone has not: the volume keys, the lock screen (D-89).
    @ViewBuilder private func settings(_ p: Palette) -> some View {
        section(tr("menu_theme"), first: true)
        ForEach(Self.themes, id: \.1) { label, value in
            line(label, value: themeName == value ? "✓" : nil) {
                themeName = value
                NotificationCenter.default.post(name: .mapsChanged, object: nil) // the style is built again in it
            }
        }
        section(tr("position_format"))
        ForEach(ReadoutPanel.formats, id: \.1) { f, label in
            line(label, sub: place.map { f.format(p: $0) }, value: format == f.name ? "✓" : nil) { format = f.name }
        }
        section(tr("angles"))
        ForEach([(AngleUnit.degrees, tr("angles_degrees")), (.mils, tr("angles_mils"))], id: \.1) { unit, label in
            line(label, value: angles == unit ? "✓" : nil) { anglesName = unit.name }
        }
        section(tr("on_the_map"))
        line(tr("menu_grid"), value: grid ? tr("state_yes") : tr("state_no")) { grid.toggle() }
        line(tr("shown_on_map"), value: "›") { panel = .shown }
        section(tr("ios_screen"))
        ForEach(ScreenMode.companion.choices(overLockScreen: false), id: \.name) { mode in
            line(Self.screenLabel(mode), value: screen == mode.name ? "✓" : nil) {
                screen = mode.name
                Self.applyScreen()
            }
        }
        section("")
        line(tr("about"), value: "›") { panel = .about }
        line(tr("how_ostie_works"), value: "›") { panel = .explain(true) }
    }

    /// "Build f0c88e5 · 13 Dec 2026", from `build.txt`, written into the app by the build (its script phase).
    private static var build: String {
        guard let url = Bundle.main.url(forResource: "build", withExtension: "txt"),
              let lines = try? String(contentsOf: url, encoding: .utf8).components(separatedBy: "\n"), lines.count >= 3 else { return "" }
        let day = DateFormatter()
        day.locale = Locale(identifier: "en_US_POSIX")
        day.dateFormat = "yyyy-MM-dd"
        let date = day.date(from: lines[1]).map { DateFormatter.localizedString(from: $0, dateStyle: .medium, timeStyle: .none) }
        let text = tr("build", lines[0], date ?? lines[1])
        return lines[2].isEmpty ? text : "\(text) (\(tr("build_changed")))"
    }

    private var about: some View {
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
        return Text([
            tr("about_text", version) + "\n" + Self.build,
            tr("about_map_data"), Credits.shared.mapData.map(\.text).joined(separator: "\n"),
            tr("about_software"), Credits.shared.software.map(\.text).joined(separator: "\n"),
        ].joined(separator: "\n\n"))
        .font(.system(size: Look.text)).padding(Look.padding).frame(maxWidth: .infinity, alignment: .leading)
    }

    /// As Android's: choose a line, then *Copy* or *Show*.
    @ViewBuilder private func formats(_ at: LatLon, _ p: Palette) -> some View {
        ForEach(ReadoutPanel.formats.indices, id: \.self) { i in
            let (f, label) = ReadoutPanel.formats[i]
            line(f.format(p: at), sub: label, value: format == f.name ? "✓" : nil, picked: i == picked) { picked = i }
        }
        HStack(spacing: 8) {
            wide(tr("copy"), p, filled: true) { UIPasteboard.general.string = ReadoutPanel.formats[picked].0.format(p: at) }
            wide(tr("show"), p, filled: false) { format = ReadoutPanel.formats[picked].0.name }
        }
        .padding(14)
        .onAppear { picked = ReadoutPanel.formats.firstIndex { $0.0.name == format } ?? 0 }
    }

    var angles: AngleUnit { AngleUnit.companion.read(saved: anglesName) }

    static func shownLabel(_ item: ReadoutItem) -> String {
        switch item {
        case .altitude: tr("shown_altitude")
        case .fromMe: tr("shown_from_me")
        case .backBearing: tr("shown_back_bearing")
        default: tr("shown_slope")
        }
    }

    /// The theme names are written for *Theme: day*; on a line of their own they take a capital, as on Android.
    static let themes = [("theme_day", "DAY"), ("theme_night", "NIGHT"), ("theme_red_night", "RED_NIGHT")]
        .map { (tr($0.0).prefix(1).uppercased() + tr($0.0).dropFirst(), $0.1) }

    static func screenLabel(_ mode: ScreenMode) -> String {
        mode == .staysOn ? tr("ios_screen_stays_on") : tr("ios_screen_off")
    }

    /// The *Screen* setting (D-89), applied at launch and when it changes.
    static func applyScreen() {
        let saved = UserDefaults.standard.string(forKey: "screen")
        UIApplication.shared.isIdleTimerDisabled = ScreenMode.companion.read(saved: saved) == .staysOn
    }

    /// A section header (`docs/DESIGN.md`, *Panels*): a label that cannot be touched, small and muted, set out from the
    /// rows, under a thin rule that the `first` of a panel does without. Empty, it is the rule alone.
    @ViewBuilder func section(_ text: String, first: Bool = false) -> some View {
        let p = Palette.of(theme)
        if !first {
            Rectangle().fill(p.line).frame(height: Look.rule).padding(.top, Look.sectionAbove)
        }
        if !text.isEmpty {
            Text(text).font(.system(size: Look.small, weight: .bold)).foregroundStyle(p.muted)
                .padding(EdgeInsets(top: Look.sectionUnderRule, leading: Look.sectionInset, bottom: Look.sectionBelow,
                                    trailing: Look.padding))
                .accessibilityAddTraits(.isHeader)
        }
    }

    func line(_ text: String, sub: String? = nil, value: String? = nil, picked: Bool = false, icon: Image? = nil,
                      _ action: @escaping () -> Void) -> some View {
        let p = Palette.of(theme)
        // The line last touched, in a list with buttons under it, is inverted over its whole width (audit 2).
        return Button(action: action) {
            HStack {
                if let icon { icon.padding(.trailing, 4) }
                VStack(alignment: .leading, spacing: 1) {
                    Text(text).font(.system(size: Look.text))
                    if let sub {
                        Text(sub).font(.system(size: Look.small)).foregroundStyle(picked ? p.panel : p.muted)
                            .multilineTextAlignment(.leading)
                    }
                }
                Spacer()
                if let value { Text(value).font(.system(size: Look.text, weight: .bold)).multilineTextAlignment(.trailing) }
            }
            // 6 above and under, as Android's `Line`: a line of three rows of words does not touch its neighbours.
            .padding(.horizontal, Look.padding).padding(.vertical, 6)
            .frame(minHeight: short ? Look.shortMenuLine : Look.line).contentShape(Rectangle())
            .foregroundStyle(picked ? p.panel : p.ink)
            .background(picked ? p.ink : .clear)
        }
    }

    func button(_ label: String, _ p: Palette, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label).font(.system(size: Look.text, weight: .bold)).frame(minWidth: Look.header, minHeight: short ? Look.shortMenuHeader : Look.header)
                .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
        }
    }

    /// One value of a set, as a tab: the chosen one has the accent outline and a bold label (audit 2).
    func setTab(_ label: String, chosen: Bool, small: Bool = false, _ p: Palette, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            // Four tabs share the width of a narrow phone: the small size keeps "Measures 2" on one line.
            Text(label).font(.system(size: small ? Look.small : Look.text, weight: chosen ? .bold : .regular)).foregroundStyle(p.ink)
                .lineLimit(1).minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity, minHeight: Look.button)
                .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
                .overlay(RoundedRectangle(cornerRadius: Look.corner)
                    .strokeBorder(chosen ? p.accent : .clear, lineWidth: Look.outline))
        }
    }

    /// A button of a panel; `filled` for its main one, on the accent; one that destroys has the red label instead.
    func wide(_ label: String, _ p: Palette, filled: Bool, destroys: Bool = false,
              _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            // Never shrunk nor cut: a row too narrow for its words is broken (`mapButtons`).
            Text(label).font(.system(size: Look.text, weight: .bold)).lineLimit(1).fixedSize()
                .foregroundStyle(destroys ? p.error : filled ? p.accentInk : p.ink)
                .padding(.horizontal, 6)
                .frame(maxWidth: .infinity, minHeight: Look.line)
                .background(filled && !destroys ? p.accent : p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
        }
    }
}
