import OstieCore
import SwiftUI

/// The sizes of the interface as the core writes them for both phones (`Design.kt`, the tables of
/// `docs/DESIGN.md`), in points; the colours are `Palette` (panels) and `MapColours` (on the map).
enum Look {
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
    static let outline = CGFloat(Size.shared.OUTLINE)
    static let sidePanel = CGFloat(Size.shared.SIDE_PANEL)
    static let portraitPanelMax = CGFloat(Size.shared.PORTRAIT_PANEL_MAX)
}

/// A system symbol in the box of Android's icons, with the margin of 2 on 24 that their drawings keep.
struct Icon: View {
    let name: String
    var box = Look.icon

    var body: some View {
        Image(systemName: name).resizable().scaledToFit().padding(box / 12).frame(width: box, height: box)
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
