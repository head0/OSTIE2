import OstieCore
import SwiftUI

/// *Send or paste* (F-30, block X1, ADR 0006), as Android's `LibraryPanel.kt`: my points, lines, areas and tracks as a
/// text to paste in any message, cut in pieces for a radio; and a pasted text read back into new objects. The text
/// is the core's (`PasteFormat`, `PasteReader`, `PasteObjects`): both phones read each other's.
extension PanelView {
    @ViewBuilder func exchange(_ p: Palette) -> some View {
        let count = sendable.count
        line("Send everything", sub: Self.counted(count, "element"), value: "›") { send(sendable) }
        line("Choose what to send", value: "›") { panel = .choose([]) }
        line("Paste a text", sub: "A message copied", value: "›") { paste() }
            .onAppear {
                // The launch argument `-exchange send` (or `paste`, with `-pasteText <text>` put on the clipboard first)
                // touches that line once (screenshots on the simulator, which this session cannot touch).
                guard !Self.demoDone, let demo = UserDefaults.standard.string(forKey: "exchange") else { return }
                Self.demoDone = true
                if let text = UserDefaults.standard.string(forKey: "pasteText") { UIPasteboard.general.string = text }
                if demo == "send" { send(sendable) } else { paste() }
            }
    }

    private static var demoDone = false

    @ViewBuilder func choose(_ ticked: Set<String>, _ p: Palette) -> some View {
        let all = sendable
        ForEach(all, id: \.self) { o in
            let id = "\(o.id)"
            line(o.name ?? "", sub: Self.kindName(o.kind), value: ticked.contains(id) ? "✓" : "○") {
                panel = .choose(ticked.symmetricDifference([id]))
            }
        }
        line("Send the \(ticked.count) ticked", value: "›") { send(all.filter { ticked.contains("\($0.id)") }) }
    }

    @ViewBuilder func sent(_ pieces: [String], _ p: Palette) -> some View {
        if pieces.isEmpty {
            note("Too long for 99 messages: choose fewer elements")
        } else {
            let all = pieces.joined(separator: "\n")
            note("Copied · \(Self.counted(pieces.count, "message"))", bold: true)
            ShareLink(item: all) { label("Share in a message", "square.and.arrow.up") }
            line("Copy again") { UIPasteboard.general.string = all }
            if pieces.count > 1 {
                section("One by one, for a radio")
                ForEach(pieces.indices, id: \.self) { k in
                    HStack(spacing: 0) {
                        line("Message \(k + 1) of \(pieces.count)", sub: pieces[k]) { UIPasteboard.general.string = pieces[k] }
                        ShareLink(item: pieces[k]) {
                            Image(systemName: "square.and.arrow.up").font(.system(size: Look.big)).frame(width: Look.eyeWidth, height: Look.line)
                        }
                        .accessibilityLabel("Share in a message")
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
                    note("Nothing new: everything is already on the phone.", bold: true)
                } else {
                    let counts = [Kinds.shared.POI, Kinds.shared.LINE, Kinds.shared.AREA, Kinds.shared.TRACK].compactMap { kind in
                        let n = preview.toAdd.filter { $0.kind == kind }.count
                        return n == 0 ? nil : Self.counted(n, Self.kindName(kind))
                    }
                    note("To add: \(counts.joined(separator: ", "))", bold: true)
                }
                if !preview.already.isEmpty { note("Already on the phone, skipped: \(preview.already.count)") }
                if unreadable > 0 { note("Cannot be drawn, skipped: \(unreadable)") }
                if preview.toAdd.isEmpty {
                    line("Close") { panel = nil }
                } else {
                    line("Add", value: "\(preview.toAdd.count)") {
                        let ids = PasteObjects.shared.add(session: notebook.session, elements: preview.toAdd)
                        notebook.save()
                        notebook.pasted = nil
                        panel = .added(ids.map { "\($0)" })
                    }
                    line("See them on the map") { see(preview.toAdd.flatMap(\.points)) }
                    line("Cancel") { panel = .exchange }
                }
            } else {
                switch result {
                case let r as PasteResultWaiting:
                    note("\(Int(r.pieces) - r.missing.count - r.damaged.count) of \(r.pieces) messages here", bold: true)
                    if !r.missing.isEmpty { note("Missing: message \(r.missing.map { "\($0)" }.joined(separator: ", "))") }
                    if !r.damaged.isEmpty {
                        note("Damaged, ask for it again: message \(r.damaged.map { "\($0)" }.joined(separator: ", "))",
                             colour: Palette.of(theme).error)
                    }
                case is PasteResultNewerVersion: note("Made by a newer OSTIE: update the app.")
                case is PasteResultDamaged: note("The text is damaged: ask for it again.", colour: Palette.of(theme).error)
                default: note("No OSTIE text in what was pasted. Copy the message, then Paste again.")
                }
                line("Paste again") { paste() }
                line("Cancel") { panel = .exchange }
            }
        }
    }

    @ViewBuilder func added(_ ids: [String], _ p: Palette) -> some View {
        note("Added: \(ids.count)", bold: true)
        line("Undo") {
            for id in ids { if let o = notebook.object(id) { notebook.session.delete(id: o.id) } }
            notebook.save()
            panel = nil
        }
        line("Close") { panel = nil }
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
    }

    private func note(_ text: String, colour: Color? = nil, bold: Bool = false) -> some View {
        Text(text).font(.system(size: Look.text, weight: bold ? .bold : .regular)).foregroundStyle(colour ?? Palette.of(theme).ink)
            .padding(EdgeInsets(top: 6, leading: 14, bottom: 6, trailing: 14))
    }

    private func label(_ text: String, _ symbol: String) -> some View {
        HStack {
            Text(text).font(.system(size: Look.text))
            Spacer()
            Image(systemName: symbol).font(.system(size: Look.big))
        }
        .padding(.horizontal, Look.padding).frame(minHeight: Look.line).contentShape(Rectangle())
    }

    static func kindName(_ kind: String) -> String {
        switch kind {
        case Kinds.shared.LINE: "line"
        case Kinds.shared.AREA: "area"
        case Kinds.shared.TRACK: "track"
        default: "point"
        }
    }

    /// "1 message", "3 messages".
    static func counted(_ n: Int, _ word: String) -> String { "\(n) \(word)\(n == 1 ? "" : "s")" }
}
