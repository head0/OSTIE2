import OstieCore
import SwiftUI

/// The eight actions of the wheel (D-71, D-74), clockwise from the top, as Android's `Wheel.kt`. Every one acts
/// at the crosshair.
enum WheelAction: CaseIterable {
    case point, goThere, measure, line, keepMap, area, track, copyPosition

    /// The label, as Android's `wheelLabel`: on a point, *Point* opens it; a running tool is stopped by its action;
    /// while measuring, *Line* keeps the measure as a line (block L1).
    func label(_ s: WheelState) -> String {
        switch self {
        case .point: s.onPoint ? tr("wheel_open") : tr("wheel_point")
        case .goThere: s.navigating ? tr("wheel_stop_guiding") : tr("wheel_go_there")
        case .measure: s.measuring ? tr("wheel_end_measure") : tr("wheel_measure")
        case .line: s.measuring ? tr("wheel_keep_as_line") : tr("wheel_line")
        case .keepMap: tr("wheel_keep")
        case .area: tr("wheel_area")
        case .track: s.tracking ? tr("wheel_stop_track") : tr("wheel_track")
        case .copyPosition: tr("wheel_copy")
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
                Color(argb: Design.shared.VEIL).onTapGesture(perform: onClose)
                ForEach(Array(WheelAction.allCases.enumerated()), id: \.offset) { i, action in
                    let angle = Double(i * 45 - 90) * .pi / 180
                    Button { onChoose(action) } label: {
                        VStack(spacing: 0) {
                            Icon(name: action.symbol)
                            Text(action.label(state)).font(.system(size: Look.small, weight: .bold))
                                .multilineTextAlignment(.center).lineLimit(2)
                        }
                        .foregroundStyle(p.ink)
                        .padding(.horizontal, 3) // no more: icon and two lines of label fill the height
                        .frame(width: Look.wheelItemWidth, height: Look.wheelItemHeight)
                        .background(p.panel)
                        .clipShape(RoundedRectangle(cornerRadius: Look.wheelCorner))
                        // A light ring sets each action off the darkened map (D-76).
                        .overlay(RoundedRectangle(cornerRadius: Look.wheelCorner)
                            .stroke(p.ink.opacity(Double(Design.shared.WHEEL_RING_ALPHA)), lineWidth: 2))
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

/// The orange *Actions* button that opens the wheel: larger than the others (D-71).
struct ActionsButton: View {
    let theme: MapTheme
    let action: () -> Void

    var body: some View {
        let p = Palette.of(theme)
        Button(action: action) {
            WheelIcon().fill(p.accentInk).frame(width: Look.actionsIcon, height: Look.actionsIcon)
                .frame(width: Look.actionsButton, height: Look.actionsButton)
                .background(p.accent, in: Circle())
                // A rim in the panel's colour: orange alone fades into an orange road (audit 3).
                .overlay(Circle().strokeBorder(p.panel, lineWidth: Look.actionsRim))
        }
        .accessibilityLabel(tr("actions_button"))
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
