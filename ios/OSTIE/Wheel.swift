import OstieCore
import SwiftUI

/// The eight actions of the wheel (D-71, D-74), clockwise from the top, as Android's `Wheel.kt`. Every one acts
/// at the crosshair.
enum WheelAction: CaseIterable {
    case point, goThere, measure, line, keepMap, area, track, copyPosition

    /// Not on the iPhone yet: shown dimmed, it says so when touched. Nothing left since the track (iP7).
    var coming: Bool { false }

    /// The label, as Android's `wheelLabel`: on a point, *Point* opens it; a running tool is stopped by its action;
    /// while measuring, *Line* keeps the measure as a line (block L1).
    func label(_ s: WheelState) -> String {
        switch self {
        case .point: s.onPoint ? "Open the point" : "Point"
        case .goThere: s.navigating ? "Stop guiding" : "Go there"
        case .measure: s.measuring ? "End measure" : "Measure"
        case .line: s.measuring ? "Keep as a line" : "Line"
        case .keepMap: "Keep the map"
        case .area: "Area"
        case .track: s.tracking ? "Stop track" : "Track"
        case .copyPosition: "Copy position"
        }
    }

    var symbol: String {
        switch self {
        case .point: "mappin"
        case .goThere: "arrow.up.forward"
        case .measure: "ruler"
        case .line: "line.diagonal"
        case .keepMap: "square.and.arrow.down"
        case .area: "square.dashed"
        case .track: "point.bottomleft.forward.to.point.topright.scurvepath"
        case .copyPosition: "doc.on.doc"
        }
    }
}

/// What changes the wheel's labels, as Android's `WheelState`.
struct WheelState {
    var onPoint = false, navigating = false, measuring = false, tracking = false
}

/// The wheel around the crosshair, over a dark veil; touching the veil closes it (Android's `ActionWheel`).
struct ActionWheel: View {
    let theme: MapTheme
    let state: WheelState
    let onChoose: (WheelAction) -> Void
    let onClose: () -> Void

    var body: some View {
        let p = Palette.of(theme)
        GeometryReader { box in
            // Spread wider than high (landscape first), and never past the edge of a narrow screen (portrait).
            let radius = min(122, (box.size.width - 80) / (2 * 1.12) - 6, (box.size.height - 64) / 2)
            ZStack {
                Color.black.opacity(0.73).onTapGesture(perform: onClose)
                ForEach(Array(WheelAction.allCases.enumerated()), id: \.offset) { i, action in
                    let angle = Double(i * 45 - 90) * .pi / 180
                    Button { onChoose(action) } label: {
                        VStack(spacing: 1) {
                            Image(systemName: action.symbol).font(.system(size: 19)).frame(height: 22) // two lines of label still fit
                            Text(action.label(state)).font(.system(size: 13, weight: .bold))
                                .multilineTextAlignment(.center).lineLimit(2)
                        }
                        .foregroundStyle(p.ink)
                        .padding(3)
                        .frame(width: 80, height: 64)
                        .background(p.panel)
                        .overlay(alignment: .bottom) { p.accent.frame(height: 3) } // the *Instrument* edge (D-76)
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                        // A light ring sets each action off the darkened map (D-76).
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(p.ink.opacity(0.33), lineWidth: 2))
                        .opacity(action.coming ? 0.45 : 1)
                    }
                    .accessibilityLabel(action.label(state))
                    .offset(x: radius * cos(angle) * 1.12, y: radius * sin(angle))
                }
            }
            .frame(width: box.size.width, height: box.size.height)
        }
        .ignoresSafeArea() // centred on the crosshair, like the whole map (D-71)
    }
}

/// The orange *Actions* button that opens the wheel: larger than the others (D-71), 68 points.
struct ActionsButton: View {
    let theme: MapTheme
    let action: () -> Void

    var body: some View {
        let p = Palette.of(theme)
        Button(action: action) {
            WheelIcon().fill(p.panel).frame(width: 34, height: 34)
                .frame(width: 68, height: 68)
                .background(p.accent, in: Circle())
        }
        .accessibilityLabel("Actions")
    }
}

/// Android's `ic_actions`: a dot ringed by eight smaller ones, the wheel it opens.
struct WheelIcon: Shape {
    func path(in r: CGRect) -> Path {
        let s = r.width / 24
        var path = Path()
        func dot(_ x: Double, _ y: Double, _ radius: Double) {
            path.addEllipse(in: CGRect(x: (x - radius) * s, y: (y - radius) * s, width: 2 * radius * s, height: 2 * radius * s))
        }
        dot(12, 12, 3)
        for i in 0 ..< 8 {
            let a = Double(i) * .pi / 4
            dot(12 + 8.5 * cos(a), 12 + 8.5 * sin(a), 1.3)
        }
        return path
    }
}
