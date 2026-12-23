import OstieCore
import SwiftUI

/// The screen that explains the app (G1, D-114): the core's sections in order, each a bold title and its lines.
extension PanelView {
    @ViewBuilder func explain(_ p: Palette) -> some View {
        ForEach(Explain.shared.sections, id: \.key) { section in
            Text(Self.explainWords(section.titleKey)).font(.system(size: Look.text, weight: .bold))
                .padding(EdgeInsets(top: 10, leading: Look.padding, bottom: 2, trailing: Look.padding))
            Text(Self.explainWords(section.bodyKey)).font(.system(size: Look.text))
                .padding(.horizontal, Look.padding)
                .id(section.key == Explain.shared.sections.last?.key ? "explain-end" : section.key)
        }
    }

    /// Android's words under Android's key, unless the iPhone has its own true sentence under `ios_` + the key.
    static func explainWords(_ key: String) -> String {
        let none = "\u{1}" // `value: ""` would give the key back
        let own = NSLocalizedString("ios_" + key, value: none, comment: "")
        return own == none ? tr(key) : own
    }

    /// Shown once, the first time OSTIE starts (a phone that updates sees it once too): the flag is set when it is shown.
    static func explainFirstStart() -> Bool {
        // A simulator run that opens a screen by itself (a launch argument) is not interrupted, nor does it use the flag up.
        let scripted = ["panel", "tool", "exchange", "maps", "sheet", "wheel", "search", "open"].contains { Launch.string($0) != nil }
        let seen = UserDefaults.standard.bool(forKey: Explain.shared.SEEN_KEY)
        if scripted || (seen && !Launch.bool("explain")) { return false }
        UserDefaults.standard.set(true, forKey: Explain.shared.SEEN_KEY)
        return true
    }
}
