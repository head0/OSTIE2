import OstieCore
import SwiftUI

/// *Send or paste* (F-30, block X1, ADR 0006), as Android's `LibraryPanel.kt`: my points, lines, areas and tracks as a
/// text to paste in any message, cut in pieces for a radio; and a pasted text read back into new objects. The text
/// is the core's (`PasteFormat`, `PasteReader`, `PasteObjects`): both phones read each other's.
extension PanelView {
    @ViewBuilder func exchange(_ p: Palette) -> some View {
        let count = sendable.count
        line(tr("send_everything"), sub: trN("n_elements", count), value: "›") { send(sendable) }
        line(tr("choose_what_to_send"), value: "›") { panel = .choose([]) }
        line(tr("paste_a_text"), sub: tr("ios_paste_sub"), value: "›") { paste() }
            .onAppear {
                // The launch argument `-exchange send` (or `paste`, with `-pasteText <text>` put on the clipboard first)
                // touches that line once (screenshots on the simulator, which this session cannot touch).
                guard !Self.demoDone, let demo = UserDefaults.standard.string(forKey: "exchange") else { return }
                Self.demoDone = true
                if let text = UserDefaults.standard.string(forKey: "pasteText") { UIPasteboard.general.string = text }
                if demo == "send" { send(sendable) } else { paste() }
            }
        // A text has no place for a placed measure's circles or its tie (ADR 0006): say so rather than leave it out in silence.
        if notebook.session.state().objects.values.contains(where: { $0.kind == Kinds.shared.MEASURE }) { note(tr("measures_not_sent")) }
    }

    private static var demoDone = false

    @ViewBuilder func choose(_ ticked: Set<String>, _ p: Palette) -> some View {
        let all = sendable
        ForEach(all, id: \.self) { o in
            let id = "\(o.id)"
            line(o.name ?? "", sub: tr("ios_kind_\(Self.kindKey(o.kind))"), value: ticked.contains(id) ? "✓" : "○") {
                panel = .choose(ticked.symmetricDifference([id]))
            }
        }
        line(tr("send_ticked", ticked.count), value: "›") { send(all.filter { ticked.contains("\($0.id)") }) }
    }

    @ViewBuilder func sent(_ pieces: [String], _ p: Palette, mission: Bool = false) -> some View {
        if pieces.isEmpty {
            note(tr(mission ? "too_long_mission" : "too_long"))
        } else {
            let all = pieces.joined(separator: "\n")
            note(tr("copied_messages", trN("messages", pieces.count)), bold: true)
            ShareLink(item: all) { label(tr("share_in_a_message"), "ic_share") }
            line(tr("copy_again")) { UIPasteboard.general.string = all }
            if pieces.count > 1 {
                section(tr("one_by_one"))
                ForEach(pieces.indices, id: \.self) { k in
                    HStack(spacing: 0) {
                        line(tr("message_k_of_n", k + 1, pieces.count), sub: pieces[k]) { UIPasteboard.general.string = pieces[k] }
                        ShareLink(item: pieces[k]) {
                            Icon(name: "ic_share").frame(width: Look.eyeWidth, height: Look.line)
                        }
                        .accessibilityLabel(tr("share_in_a_message"))
                    }
                }
            }
        }
    }

    @ViewBuilder func pasted(_ p: Palette) -> some View {
        if let (result, preview) = notebook.pasted {
            if let preview {
                let unreadable = (result as? PasteResultComplete)?.unreadable ?? 0
                if preview.toAdd.isEmpty {
                    note(tr("nothing_new"), bold: true)
                } else {
                    let counts = [Kinds.shared.POI, Kinds.shared.LINE, Kinds.shared.AREA, Kinds.shared.TRACK, Kinds.shared.MISSION].compactMap { kind in
                        let n = preview.toAdd.filter { $0.kind == kind }.count
                        return n == 0 ? nil : trN("n_\(Self.kindKey(kind))s", n)
                    }
                    note(tr("to_add", counts.joined(separator: ", ")), bold: true)
                }
                if !preview.already.isEmpty { note(tr("already_here", preview.already.count)) }
                if unreadable > 0 { note(tr("cannot_draw", Int(unreadable))) }
                if preview.toAdd.isEmpty {
                    line(tr("close")) { panel = nil }
                } else {
                    line(tr("add"), value: "\(preview.toAdd.count)") {
                        let ids = PasteObjects.shared.add(session: notebook.session, elements: preview.toAdd)
                        notebook.save()
                        notebook.pasted = nil
                        panel = .added(ids.map { "\($0)" })
                    }
                    // A mission has no point of its own: its itineraries' are what there is to see (F6c).
                    line(tr("see_them_on_map")) { see(preview.toAdd.flatMap { $0.points + ($0.mission?.itineraries ?? []).flatMap { $0.second?.points ?? [] } }) }
                    line(tr("cancel")) { panel = .exchange }
                }
            } else {
                switch result {
                case let r as PasteResultWaiting:
                    note(tr("messages_here", Int(r.pieces) - r.missing.count - r.damaged.count, Int(r.pieces)), bold: true)
                    if !r.missing.isEmpty { note(tr("messages_missing", r.missing.map { "\($0)" }.joined(separator: ", "))) }
                    if !r.damaged.isEmpty {
                        note(tr("messages_damaged", r.damaged.map { "\($0)" }.joined(separator: ", ")),
                             colour: Palette.of(theme).error)
                    }
                case is PasteResultNewerVersion: note(tr("newer_version"))
                case is PasteResultDamaged: note(tr("text_damaged"), colour: Palette.of(theme).error)
                default: note(tr("nothing_found"))
                }
                line(tr("paste_again")) { paste() }
                line(tr("cancel")) { panel = .exchange }
            }
        }
    }

    @ViewBuilder func added(_ ids: [String], _ p: Palette) -> some View {
        note(tr("added_n", ids.count), bold: true)
        line(tr("draw_undo")) {
            for id in ids { if let o = notebook.object(id) { notebook.session.delete(id: o.id) } }
            notebook.save()
            panel = nil
        }
        line(tr("close")) { panel = nil }
    }

    /// What can be sent, in the order of the lists (points, lines and areas, tracks), as Android's `sendable`.
    private var sendable: [MapObject] {
        let all = Array(notebook.session.state().objects.values)
        let from = place ?? LatLon(lat: 0, lon: 0)
        let listed = [LibraryTab.points, .shapes, .tracks].flatMap { tab in
            LibraryKt.libraryItems(objects: all, tab: tab, from: from, bearing: { _, _ in KotlinDouble(value: 0) },
                                   hidden: notebook.hidden)
        }
        .compactMap { item in all.first { $0.id as! AnyHashable == item.id as! AnyHashable } }
        return (listed.isEmpty ? all : listed).filter { PasteObjects.shared.element(o: $0, lightenTracks: true) != nil }
    }

    /// Makes the text and copies it at once, as on Android.
    private func send(_ objects: [MapObject]) {
        guard !objects.isEmpty else { return }
        let pieces = PasteObjects.shared.text(objects: objects)
        if !pieces.isEmpty { UIPasteboard.general.string = pieces.joined(separator: "\n") }
        panel = .sent(pieces)
    }

    /// Reads the clipboard; the pieces found are kept until the text is whole, so they can come one message at a time.
    private func paste() {
        let result = notebook.reader.paste(text: UIPasteboard.general.string ?? "")
        let preview = (result as? PasteResultComplete).map {
            PasteObjects.shared.preview(pasted: $0.elements, existing: Array(notebook.session.state().objects.values))
        }
        notebook.pasted = (result, preview)
        panel = .pasted
        // The launch argument `-pasteDo add` (or `undo`) then touches *Add* (and *Undo*) a moment later (screenshots on the simulator).
        if let todo = UserDefaults.standard.string(forKey: "pasteDo"), let preview, !preview.toAdd.isEmpty, !Self.didPasteDo {
            Self.didPasteDo = true
            DispatchQueue.main.asyncAfter(deadline: .now() + 3) {
                let ids = PasteObjects.shared.add(session: notebook.session, elements: preview.toAdd)
                notebook.save()
                notebook.pasted = nil
                panel = .added(ids.map { "\($0)" })
                if todo == "mission", let m = ids.compactMap({ notebook.object("\($0)") }).first(where: { $0.kind == Kinds.shared.MISSION }) {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 3) { panel = .mission("\(m.id)") }
                }
                guard todo == "undo" else { return }
                DispatchQueue.main.asyncAfter(deadline: .now() + 3) {
                    for id in ids.map({ "\($0)" }) { if let o = notebook.object(id) { notebook.session.delete(id: o.id) } }
                    notebook.save()
                    panel = nil
                }
            }
        }
    }

    private static var didPasteDo = false

    private func note(_ text: String, colour: Color? = nil, bold: Bool = false) -> some View {
        Text(text).font(.system(size: Look.text, weight: bold ? .bold : .regular)).foregroundStyle(colour ?? Palette.of(theme).ink)
            .padding(EdgeInsets(top: 6, leading: 14, bottom: 6, trailing: 14))
    }

    private func label(_ text: String, _ icon: String) -> some View {
        HStack {
            Text(text).font(.system(size: Look.text))
            Spacer()
            Icon(name: icon)
        }
        .padding(.horizontal, Look.padding).frame(minHeight: Look.line).contentShape(Rectangle())
    }

    static func kindKey(_ kind: String) -> String {
        switch kind {
        case Kinds.shared.LINE: "line"
        case Kinds.shared.AREA: "area"
        case Kinds.shared.TRACK: "track"
        case Kinds.shared.MISSION: "mission"
        default: "point"
        }
    }
}
