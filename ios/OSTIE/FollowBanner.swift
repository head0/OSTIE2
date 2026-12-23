import OstieCore
import SwiftUI

/// The banner of a mission being followed (F6b, D-113, `docs/DESIGN-missions.md` 6 and 7), as Android's `FollowBanner`: the *Go there*
/// banner with the kind of the way, the next point, what is left, the time back and the latest time to turn back. Its small arrow on
/// the side tucks it to the edge of the screen and brings it back; touching the banner opens the mission. The arrow turns with the way
/// 100 m ahead (`heading`: where the phone points, `nil` without the compass).
struct FollowBanner: View {
    let info: FollowInfo
    let heading: Double?
    let theme: MapTheme
    let angles: AngleUnit
    let tucked: Bool
    let tuck: () -> Void
    let open: () -> Void

    var body: some View {
        let p = Palette.of(theme)
        // Looked at again every half minute: the red of a time that has passed comes without a fix.
        TimelineView(.periodic(from: .now, by: 30)) { context in
            let now = Self.millis(context.date)
            // The one alarm of the block must show even tucked: the tab turns red while off the way or past the time limit.
            let alarm = info.off || (info.turnBackAt.map { now > $0 } ?? false)
            HStack(alignment: .top, spacing: 2) {
                if !tucked {
                    Button(action: open) {
                        HStack(spacing: 10) {
                            if info.fix, let heading, let bearing = info.trueBearing {
                                Arrow().fill(info.off ? p.error : p.ink).frame(width: 40, height: 40)
                                    .rotationEffect(.degrees(bearing - heading))
                            }
                            VStack(alignment: .leading, spacing: 0) { lines(p, now) }
                            Spacer(minLength: 0)
                        }
                        .padding(EdgeInsets(top: 6, leading: 10, bottom: 6, trailing: 10))
                        .frame(width: 290, alignment: .leading)
                        .background(p.panel, in: RoundedRectangle(cornerRadius: Look.corner))
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
                // The small arrow on its side: tucked, it is all that is left, at the edge.
                Button(action: tuck) {
                    Triangle(pointsLeft: !tucked).fill(alarm ? p.error : p.ink).frame(width: 12, height: 12)
                        .frame(width: 28, height: 48)
                        .background(p.panel, in: RoundedRectangle(cornerRadius: Look.corner))
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(tr(tucked ? "follow_untuck" : "follow_tuck"))
            }
            .monospacedDigit()
            .foregroundStyle(p.ink)
        }
    }

    @ViewBuilder private func lines(_ p: Palette, _ now: Int64) -> some View {
        let small = Font.system(size: Look.readout)
        if !info.fix {
            Text(tr("waiting_gps")).font(small)
        } else if info.off {
            Text(tr("follow_off", Search.shared.distanceText(meters: info.offMetres))).font(.system(size: Look.readout, weight: .bold))
                .foregroundStyle(p.error)
        } else if info.arrived {
            Text(tr("follow_arrived")).font(small)
        } else {
            let kind = tr(info.kind == .main ? "kind_main" : info.kind == .alt ? "kind_alt" : "kind_return")
            Text("\(kind) · \(info.magnetic.map { angles.format(degrees: ($0 + 360).truncatingRemainder(dividingBy: 360)) } ?? "")")
                .font(.system(size: Look.figure, weight: .bold))
            if info.reversed { Text(tr("follow_reversed")).font(small) }
            details(p, now)
        }
    }

    @ViewBuilder private func details(_ p: Palette, _ now: Int64) -> some View {
        let small = Font.system(size: Look.readout)
        if let metres = info.nextMetres {
            let name = info.nextName.flatMap { $0.isEmpty ? nil : $0 } ?? tr("follow_next_point")
            Text(tr("follow_next", name, Search.shared.distanceText(meters: metres))).font(small)
        }
        let left = Search.shared.distanceText(meters: info.leftMetres)
        Text(info.leftMinutes.map { tr("follow_left", left, Walking.shared.text(minutes: Int32($0))) } ?? tr("follow_left_no_time", left)).font(small)
        if let back = info.backAt, let dark = info.darkAt {
            Text(tr("follow_back", Self.clock(back), Self.clock(dark))).font(small)
        }
        if let at = info.turnBackAt {
            let late = now > at
            let key = info.turnBackAtEnd ? (late ? "follow_leave_end_late" : "follow_leave_end_by") : (late ? "follow_turn_back_late" : "follow_turn_back_by")
            Text(tr(key, Self.clock(at))).font(small).foregroundStyle(late ? p.error : p.ink)
        }
    }

    static func millis(_ d: Date) -> Int64 { Int64(d.timeIntervalSince1970 * 1000) }

    /// The time of day on the phone's clock, *15:58*.
    static func clock(_ at: Int64) -> String {
        let f = DateFormatter()
        f.dateFormat = "HH:mm"
        return f.string(from: Date(timeIntervalSince1970: Double(at) / 1000))
    }
}

/// Points left to tuck the banner away, right to bring it back.
struct Triangle: Shape {
    let pointsLeft: Bool

    func path(in r: CGRect) -> Path {
        var path = Path()
        if pointsLeft {
            path.move(to: CGPoint(x: r.maxX, y: r.minY))
            path.addLine(to: CGPoint(x: r.minX, y: r.midY))
            path.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        } else {
            path.move(to: CGPoint(x: r.minX, y: r.minY))
            path.addLine(to: CGPoint(x: r.maxX, y: r.midY))
            path.addLine(to: CGPoint(x: r.minX, y: r.maxY))
        }
        path.closeSubpath()
        return path
    }
}
