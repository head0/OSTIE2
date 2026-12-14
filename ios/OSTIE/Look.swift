import OstieCore
import SwiftUI

/// The sizes of the interface as the core writes them for both phones (`Design.kt`, the tables of
/// `docs/DESIGN.md`), in points; the colours are `Palette` (panels) and `MapColours` (on the map).
enum Look {
    static let title = CGFloat(TextSize.shared.TITLE)
    static let big = CGFloat(TextSize.shared.BIG)
    static let figure = CGFloat(TextSize.shared.FIGURE)
    static let readout = CGFloat(TextSize.shared.READOUT)
    static let text = CGFloat(TextSize.shared.LINE)
    static let small = CGFloat(TextSize.shared.SMALL)

    static let corner = CGFloat(Size.shared.CORNER)
    static let wheelCorner = CGFloat(Size.shared.WHEEL_CORNER)
    static let readoutEdgeCorner = CGFloat(Size.shared.READOUT_EDGE_CORNER)
    static let readoutCorner = CGFloat(Size.shared.READOUT_CORNER)

    static let line = CGFloat(Size.shared.LINE)
    static let header = CGFloat(Size.shared.HEADER)
    /// The short menu in landscape, so that its six lines fit (`docs/DESIGN.md`, *Short menu*).
    static let shortMenuHeader = CGFloat(Size.shared.SHORT_MENU_HEADER)
    static let shortMenuLine = CGFloat(Size.shared.SHORT_MENU_LINE)
    static let shortMenuGap = CGFloat(Size.shared.SHORT_MENU_GAP)
    static let button = CGFloat(Size.shared.BUTTON)
    static let mapButton = CGFloat(Size.shared.MAP_BUTTON)
    static let actionsButton = CGFloat(Size.shared.ACTIONS_BUTTON)
    static let icon = CGFloat(Size.shared.ICON)
    static let actionsIcon = CGFloat(Size.shared.ACTIONS_ICON)
    static let actionsRim = CGFloat(Size.shared.ACTIONS_RIM)
    static let wheelItemWidth = CGFloat(Size.shared.WHEEL_ITEM_WIDTH)
    static let wheelItemHeight = CGFloat(Size.shared.WHEEL_ITEM_HEIGHT)
    static let drawKey = CGFloat(Size.shared.DRAW_KEY)
    static let drawMainKey = CGFloat(Size.shared.DRAW_MAIN_KEY)
    static let digitKey = CGFloat(Size.shared.DIGIT_KEY)
    static let eyeWidth = CGFloat(Size.shared.EYE_WIDTH)
    static let gap = CGFloat(Size.shared.GAP)
    static let padding = CGFloat(Size.shared.PANEL_PADDING)
    static let rule = CGFloat(Size.shared.RULE)
    static let sectionAbove = CGFloat(Size.shared.SECTION_ABOVE)
    static let sectionUnderRule = CGFloat(Size.shared.SECTION_UNDER_RULE)
    static let sectionInset = CGFloat(Size.shared.SECTION_INSET)
    static let sectionBelow = CGFloat(Size.shared.SECTION_BELOW)
    static let groupTitleAbove = CGFloat(Size.shared.GROUP_TITLE_ABOVE)
    static let groupTitleBelow = CGFloat(Size.shared.GROUP_TITLE_BELOW)
    static let groupRule = CGFloat(Size.shared.GROUP_RULE)
    static let scrollBar = CGFloat(Size.shared.SCROLL_BAR)
    static let scrollBarMin = CGFloat(Size.shared.SCROLL_BAR_MIN)
    static let outline = CGFloat(Size.shared.OUTLINE)
    static let sidePanel = CGFloat(Size.shared.SIDE_PANEL)
    static let portraitPanelMax = CGFloat(Size.shared.PORTRAIT_PANEL_MAX)
}

/// A system symbol in the box of Android's icons, with the margin of 2 on 24 that their drawings keep.
struct Icon: View {
    let name: String
    var box = Look.icon

    var body: some View {
        Image(uiImage: Drawings.icon(name, box: box))
    }
}

extension UIColor {
    /// A colour of the core, 0xAARRGGBB, drawn by OSTIE on the screen. A colour with no green and no blue is meant
    /// as red light alone (red night, audit 9): it is given in the screen's own space, Display P3. Written as sRGB,
    /// a P3 screen lights some green and blue to make the slightly less saturated sRGB red.
    convenience init(argb: Int64) {
        func part(_ shift: Int) -> CGFloat { CGFloat(argb >> shift & 255) / 255 }
        if part(8) == 0, part(0) == 0 {
            self.init(displayP3Red: part(16), green: 0, blue: 0, alpha: part(24))
        } else {
            self.init(red: part(16), green: part(8), blue: part(0), alpha: part(24))
        }
    }

    /// The same, as sRGB, for MapLibre, which draws in sRGB; in red night its layer is told to read it as the
    /// screen's own red (`Grid`).
    convenience init(map argb: Int64) {
        func part(_ shift: Int) -> CGFloat { CGFloat(argb >> shift & 255) / 255 }
        self.init(red: part(16), green: part(8), blue: part(0), alpha: part(24))
    }
}

extension Color {
    init(argb: Int64) { self.init(uiColor: UIColor(argb: argb)) }
}

/// The title of a panel, as prominent as the buttons beside it; a long one takes two lines rather than shrink.
func panelTitle(_ text: String) -> some View {
    // A long title (a source's plain name in French) is set smaller rather than cut off.
    Text(text).font(.system(size: Look.title, weight: .bold)).lineLimit(2).minimumScaleFactor(0.75)
}

extension View {
    /// The scroll hint of every panel: a bar at the right, there for as long as the content is longer than what is
    /// seen (iOS shows its own only while a finger moves).
    func scrollHint(_ colour: Color) -> some View { modifier(ScrollHint(colour: colour)) }
}

private struct ScrollHint: ViewModifier {
    let colour: Color
    /// Where the bar is and how long, from the top of what is seen; no height when everything is seen.
    @State private var bar = CGRect.zero

    func body(content: Content) -> some View {
        content
            .scrollIndicators(.hidden)
            .onScrollGeometryChange(for: CGRect.self) { g in
                let all = g.contentSize.height, seen = g.containerSize.height
                guard all > seen + 1 else { return .zero }
                let length = max(Look.scrollBarMin, seen * seen / all)
                let at = min(max((g.contentOffset.y + g.contentInsets.top) / (all - seen), 0), 1)
                return CGRect(x: 0, y: at * (seen - length), width: Look.scrollBar, height: length)
            } action: { _, new in bar = new }
            .overlay(alignment: .topTrailing) {
                Capsule().fill(colour).frame(width: bar.width, height: bar.height).offset(y: bar.minY)
                    .padding(.trailing, 3).allowsHitTesting(false)
            }
    }
}
