import MapLibre
import OstieCore
import SwiftUI

/// Draws the symbol of a point (F-03, D-14), as Android's `SymbolIcons.kt`: a plain dot, an everyday symbol, a NATO
/// unit frame (APP-6 shapes and colours) or the user's own emoji or letters. Drawn by the app itself: no image file.
enum SymbolIcons {
    static let size = CGFloat(Size.shared.SYMBOL)

    private static let emoji = [
        "danger": "⚠️", "rally": "🚩", "resource": "📦", "vehicle": "🚗",
        "person": "🚶", "water": "💧", "medical": "🏥", "observation": "👁️",
    ]

    static func image(_ symbol: String, glyph: String?, theme: MapTheme) -> UIImage {
        let format = UIGraphicsImageRendererFormat()
        format.scale = UIScreen.main.scale
        let picture = UIGraphicsImageRenderer(size: CGSize(width: size, height: size), format: format).image { c in
            let parts = symbol.split(separator: ".").map(String.init)
            let text = symbol == PointSymbols.shared.CUSTOM ? glyph : emoji[symbol]
            if parts.count == 3, parts[0] == "nato" {
                unit(c.cgContext, parts[1], parts[2])
            } else if let text, !text.trimmingCharacters(in: .whitespaces).isEmpty {
                badge(c.cgContext, text)
            } else {
                dot(c.cgContext)
            }
        }
        return tinted(picture, theme)
    }

    /// The symbol in the colours of the theme (D-77), as on Android: a little dimmer at night, in one red in red night
    /// (D-74: red is `0.3 r + 0.59 g + 0.11 b + 40`, green and blue none).
    private static func tinted(_ picture: UIImage, _ theme: MapTheme) -> UIImage {
        guard theme != .day, let cg = picture.cgImage else { return picture }
        let w = cg.width, h = cg.height
        guard let c = CGContext(data: nil, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4,
                                // In red night, drawn in the screen's own space, so that its red is red light alone (audit 9).
                                space: theme == .redNight ? CGColorSpace(name: CGColorSpace.displayP3)! : CGColorSpaceCreateDeviceRGB(),
                                bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { return picture }
        let all = CGRect(x: 0, y: 0, width: w, height: h)
        c.draw(cg, in: all)
        if theme == .night {
            c.setBlendMode(.sourceAtop)
            c.setFillColor(UIColor(argb: MapColours.shared.SYMBOL_NIGHT_SHADE).cgColor)
            c.fill(all)
        } else if let data = c.data {
            let px = data.bindMemory(to: UInt8.self, capacity: w * h * 4)
            for i in stride(from: 0, to: w * h * 4, by: 4) {
                let a = Double(px[i + 3])
                let red = 0.3 * Double(px[i]) + 0.59 * Double(px[i + 1]) + 0.11 * Double(px[i + 2]) + 40 * a / 255
                px[i] = UInt8(min(a, red)) // premultiplied: never past the alpha
                px[i + 1] = 0
                px[i + 2] = 0
            }
        }
        guard let out = c.makeImage() else { return picture }
        return UIImage(cgImage: out, scale: picture.scale, orientation: .up)
    }

    /// The red dot points have always had.
    private static func dot(_ c: CGContext) {
        let radius = CGFloat(MapColours.shared.DOT_RADIUS)
        let r = CGRect(x: size / 2 - radius, y: size / 2 - radius, width: 2 * radius, height: 2 * radius)
        c.setFillColor(UIColor(argb: MapColours.shared.PLAIN_POINT).cgColor)
        c.fillEllipse(in: r)
        c.setStrokeColor(UIColor(argb: MapColours.shared.SYMBOL_GROUND).cgColor)
        c.setLineWidth(CGFloat(MapColours.shared.DOT_RING))
        c.strokeEllipse(in: r)
    }

    /// An emoji or a few letters on a white disc.
    private static func badge(_ c: CGContext, _ text: String) {
        let radius = size / 2 - 2
        let disc = CGRect(x: 2, y: 2, width: 2 * radius, height: 2 * radius)
        c.setFillColor(UIColor(argb: MapColours.shared.SYMBOL_GROUND).cgColor)
        c.fillEllipse(in: disc)
        c.setStrokeColor(UIColor(argb: MapColours.shared.LETTERS).cgColor)
        c.setLineWidth(1.5)
        c.strokeEllipse(in: disc)
        var font = UIFont.boldSystemFont(ofSize: size * 0.55)
        var attributes: [NSAttributedString.Key: Any] = [.font: font, .foregroundColor: UIColor(argb: MapColours.shared.LETTERS)]
        // Several letters: shrink until they fit in the disc.
        let width = (text as NSString).size(withAttributes: attributes).width
        if width > radius * 1.6 {
            font = font.withSize(font.pointSize * radius * 1.6 / width)
            attributes[.font] = font
        }
        let box = (text as NSString).size(withAttributes: attributes)
        (text as NSString).draw(at: CGPoint(x: (size - box.width) / 2, y: (size - box.height) / 2), withAttributes: attributes)
    }

    /// A NATO ground unit: the frame says who (shape and colour), the drawing inside says what.
    private static func unit(_ c: CGContext, _ affiliation: String, _ function: String) {
        let edge: CGFloat = 2, centre = size / 2
        let frame: CGPath
        switch affiliation {
        case "friend":
            frame = CGPath(rect: CGRect(x: edge, y: size * 0.2, width: size - 2 * edge, height: size * 0.6), transform: nil)
        case "hostile":
            let p = CGMutablePath()
            p.addLines(between: [CGPoint(x: centre, y: edge), CGPoint(x: size - edge, y: centre),
                                 CGPoint(x: centre, y: size - edge), CGPoint(x: edge, y: centre)])
            p.closeSubpath()
            frame = p
        case "neutral":
            frame = CGPath(rect: CGRect(x: size * 0.14, y: size * 0.14, width: size * 0.72, height: size * 0.72), transform: nil)
        default:
            // The quatrefoil: four lobes around the centre.
            let reach = size * 0.21, r = size * 0.25
            frame = [(0, -1), (1, 0), (0, 1), (-1, 0)].map { (dx: CGFloat, dy: CGFloat) in
                CGPath(ellipseIn: CGRect(x: centre + dx * reach - r, y: centre + dy * reach - r, width: 2 * r, height: 2 * r),
                       transform: nil)
            }
            .reduce(CGMutablePath() as CGPath) { $0.union($1) }
        }
        let box = frame.boundingBoxOfPath
        c.setLineWidth(2)
        c.setStrokeColor(UIColor(argb: MapColours.shared.NATO_LINE).cgColor)
        let fill = MapColours.shared.NATO_FILLS[affiliation]?.int64Value ?? MapColours.shared.SYMBOL_GROUND
        c.setFillColor(UIColor(argb: fill).cgColor)
        c.addPath(frame)
        c.fillPath()
        c.saveGState()
        c.addPath(frame)
        c.clip()
        switch function {
        case "infantry":
            c.strokeLineSegments(between: [CGPoint(x: box.minX, y: box.minY), CGPoint(x: box.maxX, y: box.maxY),
                                           CGPoint(x: box.minX, y: box.maxY), CGPoint(x: box.maxX, y: box.minY)])
        case "armour":
            c.strokeEllipse(in: CGRect(x: centre - size * 0.2, y: centre - size * 0.1, width: size * 0.4, height: size * 0.2))
        case "medical":
            c.strokeLineSegments(between: [CGPoint(x: box.minX, y: centre), CGPoint(x: box.maxX, y: centre),
                                           CGPoint(x: centre, y: box.minY), CGPoint(x: centre, y: box.maxY)])
        default: break
        }
        c.restoreGState()
        c.addPath(frame)
        c.strokePath()
    }

    /// "Danger", "Friend · Infantry", "Custom symbol", as Android's `symbolLabel`.
    static func label(_ symbol: String) -> String {
        let parts = symbol.split(separator: ".").map(String.init)
        if parts.count == 3 {
            let who = tr(["friend", "hostile", "neutral"].contains(parts[1]) ? "aff_\(parts[1])" : "aff_unknown")
            let what = tr(["infantry", "armour", "medical"].contains(parts[2]) ? "fun_\(parts[2])" : "fun_unit")
            return "\(who) · \(what)"
        }
        if symbol == PointSymbols.shared.CUSTOM { return tr("sym_custom") }
        // Android's key for an id: `high-seat` is `sym_high_seat`.
        let known = PointSymbols.shared.find(id: symbol) != nil
        return tr(known ? "sym_\(symbol.replacingOccurrences(of: "-", with: "_"))" : "sym_point")
    }
}

/// The symbol panel (F-03), as Android's `SymbolPanel.kt`: the symbols six to a line, the text of a custom symbol,
/// then *Drop* a new point under the crosshair, or *Change* and *Delete* the point it was opened on.
extension PanelView {
    @ViewBuilder func symbols(_ target: String?, _ p: Palette) -> some View {
        let choices = PointSymbols.shared.choices
        let custom = choices[pick] == PointSymbols.shared.CUSTOM
        Text(SymbolIcons.label(choices[pick])).font(.system(size: Look.text, weight: .bold))
            .padding(EdgeInsets(top: 0, leading: 14, bottom: 6, trailing: 14))
        LazyVGrid(columns: Array(repeating: GridItem(.fixed(52), spacing: 4), count: 6), alignment: .leading, spacing: 4) {
            ForEach(choices.indices, id: \.self) { i in
                let symbol = choices[i]
                let glyph = symbol == PointSymbols.shared.CUSTOM ? (glyph.isEmpty ? "✎" : glyph) : nil
                Button { pick = i } label: {
                    Image(uiImage: SymbolIcons.image(symbol, glyph: glyph, theme: theme))
                        .frame(width: 52, height: 52)
                        .background(i == pick ? p.ink : .clear, in: RoundedRectangle(cornerRadius: Look.corner))
                }
                .accessibilityLabel(SymbolIcons.label(symbol))
            }
        }
        .padding(.horizontal, 10)
        if custom {
            TextField("", text: $glyph, prompt: Text(tr("custom_hint")).foregroundStyle(p.muted))
                .font(.system(size: Look.text)).padding(12).frame(minHeight: Look.button)
                .background(p.raised, in: RoundedRectangle(cornerRadius: Look.corner))
                .onChange(of: glyph) { if glyph.count > 8 { glyph = String(glyph.prefix(8)) } } // Android's MAX_GLYPH
                .padding(EdgeInsets(top: 8, leading: 14, bottom: 0, trailing: 14))
        }
        HStack(spacing: 8) {
            wide(target == nil ? tr("drop") : tr("change"), p, filled: true) { choose(target) }
            if let target, let o = notebook.object(target), notebook.session.mayDecide(id: o.id) {
                wide(tr("delete"), p, filled: false, destroys: true) {
                    notebook.points.delete(id: o.id)
                    notebook.say(tr("point_deleted"))
                    panel = nil
                }
            }
        }
        .padding(14)
        .onAppear {
            // On the point's own symbol; a new point starts plain (D-71: a symbol is always a conscious choice).
            let o = target.flatMap(notebook.object)
            pick = choices.firstIndex(of: o?.fields[Fields.shared.SYMBOL] ?? "") ?? 0
            glyph = o?.fields[Fields.shared.GLYPH] ?? ""
        }
    }

    /// Drops a point with the chosen symbol, or gives it to the point (Android's `chooseSymbol`).
    private func choose(_ target: String?) {
        let symbol = PointSymbols.shared.choices[pick]
        let text = symbol == PointSymbols.shared.CUSTOM ? glyph.trimmingCharacters(in: .whitespaces) : ""
        // A custom symbol with nothing typed yet: stay here.
        if symbol == PointSymbols.shared.CUSTOM, text.isEmpty { return }
        let fields = PointSymbols.shared.fields(symbol: symbol, glyph: text, change: target != nil)
        if let target, let o = notebook.object(target) {
            notebook.points.update(id: o.id, fields: fields)
            panel = nil
        } else {
            panel = nil
            if let place { notebook.drop(at: place, fields: fields,
                                        readout: Readout.companion.at(here: place, seen: here.seen, format: ReadoutPanel.format(format))) }
        }
    }
}
