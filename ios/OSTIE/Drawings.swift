import OstieCore
import UIKit

/// The drawings of `drawings/` (U5), the files Android builds its icons from, read from the app's bundle and drawn here:
/// no copy to drift. The core reads the SVG (`Drawing.parse`).
enum Drawings {
    private static var read: [String: [DrawingPath]] = [:]

    /// `ic_menu`, `sym_water`: nil when there is no drawing of that name. All on the main thread.
    static func paths(_ name: String) -> [DrawingPath]? {
        if let known = read[name] { return known }
        let folder = name.hasPrefix("sym_") ? "drawings/symbols" : "drawings/icons"
        guard let url = Bundle.main.url(forResource: name, withExtension: "svg", subdirectory: folder),
              let svg = try? String(contentsOf: url, encoding: .utf8) else { return nil }
        read[name] = Drawing.shared.parse(svg: svg)
        return read[name]
    }

    /// The drawing in one colour, filling `box`.
    static func draw(_ paths: [DrawingPath], in box: CGRect, _ c: CGContext, _ colour: UIColor) {
        c.saveGState()
        c.translateBy(x: box.minX, y: box.minY)
        c.scaleBy(x: box.width / Drawing.shared.GRID, y: box.height / Drawing.shared.GRID)
        c.setFillColor(colour.cgColor)
        c.setStrokeColor(colour.cgColor)
        c.setLineCap(.round)
        c.setLineJoin(.round)
        for path in paths {
            let shape = CGMutablePath()
            for s in path.steps {
                let end = CGPoint(x: s.x, y: s.y)
                switch s.verb {
                case "M": shape.move(to: end)
                case "L": shape.addLine(to: end)
                case "C": shape.addCurve(to: end, control1: CGPoint(x: s.x1, y: s.y1), control2: CGPoint(x: s.x2, y: s.y2))
                default: shape.closeSubpath()
                }
            }
            if path.fill {
                c.addPath(shape)
                c.fillPath()
            }
            if path.stroke {
                c.setLineWidth(path.width)
                c.addPath(shape)
                c.strokePath()
            }
        }
        c.restoreGState()
    }

    /// An icon of the interface, tinted by the view that shows it; or in a `colour` of its own (a line's, in a list).
    static func icon(_ name: String, box: CGFloat, colour: UIColor? = nil) -> UIImage {
        let size = CGSize(width: box, height: box)
        return UIGraphicsImageRenderer(size: size).image { c in
            draw(paths(name) ?? [], in: CGRect(origin: .zero, size: size), c.cgContext, colour ?? .label)
        }
        .withRenderingMode(colour == nil ? .alwaysTemplate : .alwaysOriginal)
    }
}
