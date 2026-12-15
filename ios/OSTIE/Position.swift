import MapLibre
import OstieCore
import SwiftUI

/// What the map tells the screen over it: the place under the crosshair, the corners seen, my position.
final class Here: ObservableObject {
    /// The centre of the map, under the crosshair; `nil` before the map is drawn.
    @Published var place: LatLon?
    /// The four corners of the screen, to know whether the short reference is ambiguous (F-15).
    @Published var seen: [LatLon] = []
    /// A short line shown a moment over the map (*Waiting for GPS…*).
    @Published var note: String?
    /// The readout's frame on the screen, for the grid's numbers to keep clear of it (D-58).
    var panel: CGRect = .zero { didSet { if panel != oldValue { redraw?() } } }
    /// The buttons' frame at the top right, likewise.
    var buttons: CGRect = .zero { didSet { if buttons != oldValue { redraw?() } } }
    var redraw: (() -> Void)?
    /// True north minus magnetic north here, from the compass; `nil` until it knows (iOS has no offline model of the
    /// Earth's field as Android's `GeomagneticField`, so the bearings wait for the compass).
    /// The launch argument `-declination <degrees>` stands in for the compass the simulator has not (screenshots).
    var declination = UserDefaults.standard.string(forKey: "declination").flatMap(Double.init)
    /// My position and where the top of the phone points (true north), for *Go there*; `nil` until known.
    @Published var me: LatLon?
    @Published var heading: Double?
    /// How far the map is turned: the bearing of the top of the screen, 0 for north up.
    @Published var direction = 0.0
    weak var map: MLNMapView?
    /// A long press on the map, at that place.
    var longPress: ((CLLocationCoordinate2D) -> Void)?

    /// A `LatLon` the core accepts: MapLibre may give a longitude past ±180 when zoomed out.
    static func latLon(_ c: CLLocationCoordinate2D) -> LatLon {
        LatLon(lat: min(max(c.latitude, -90), 90), lon: min(max(c.longitude, -180), 180))
    }

    /// The magnetic bearing from `a` to `b` in degrees, for `AngleUnit` to write; `nil` without the compass.
    func magnetic(_ a: LatLon, _ b: LatLon) -> Double? {
        declination.map { UtmProjection.shared.bearingDegrees(a: a, b: b) - $0 }
    }

    func update(_ view: MLNMapView) {
        // Each assignment to a `@Published` tells the whole screen to be drawn again, equal value or not: only a change
        // is published (a glide calls this at every frame, and the same corners are no news).
        let b = view.visibleCoordinateBounds
        let corners = [b.ne, b.sw, CLLocationCoordinate2D(latitude: b.ne.latitude, longitude: b.sw.longitude),
                       CLLocationCoordinate2D(latitude: b.sw.latitude, longitude: b.ne.longitude)].map(Here.latLon)
        if corners != seen { seen = corners }
        let centre = Here.latLon(view.centerCoordinate)
        if centre != place { place = centre }
        if view.direction != direction { direction = view.direction }
    }

    /// My position, published when it moved by about a metre or more: the compass calls MapLibre's delegate many times a
    /// second with the same place, and each call drew the whole screen again, the round buttons included.
    func setMe(_ at: LatLon) {
        if let me, abs(me.lat - at.lat) < Here.step, abs(me.lon - at.lon) < Here.step { return }
        me = at
    }

    private static let step = 1e-5 // degrees: about 1.1 m

    /// The *My position* button: asks for the permission the first time, then centres the map on me.
    func recenter() {
        guard let map else { return }
        switch CLLocationManager().authorizationStatus {
        case .denied, .restricted:
            show(tr("ios_location_off"))
        case .notDetermined:
            Here.show(map) // MapLibre asks, with the sentence of the Info.plist
        default:
            Here.show(map)
            if let me = map.userLocation?.location, me.horizontalAccuracy >= 0 {
                map.setCenter(me.coordinate, animated: true)
            } else {
                show(tr("waiting_gps"))
            }
        }
    }

    /// My position on the map, with the cone of where the phone points (the compass).
    static func show(_ map: MLNMapView) {
        map.showsUserLocation = true
        map.showsUserHeadingIndicator = true
    }

    func show(_ text: String) {
        note = text
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.5) { [weak self] in
            if self?.note == text { self?.note = nil }
        }
    }
}

/// The roles of the panels over the map in a theme, from the core (`Design.panels`, the table of `docs/DESIGN.md`).
struct Palette {
    let panel: Color, raised: Color, ink: Color, muted: Color, line: Color, accent: Color, accentInk: Color, error: Color

    static func of(_ theme: MapTheme) -> Palette {
        let c = Design.shared.panels(theme: theme)
        return Palette(panel: Color(argb: c.panel), raised: Color(argb: c.raised), ink: Color(argb: c.ink),
                       muted: Color(argb: c.muted), line: Color(argb: c.line), accent: Color(argb: c.accent),
                       accentInk: Color(argb: c.accentInk), error: Color(argb: c.error))
    }
}

extension View {
    /// In red night every light is red (D-74), the system's sheets and lists included: what is not red goes dark.
    @ViewBuilder func redNight(_ theme: MapTheme) -> some View {
        if theme == .redNight {
            // The tint first: blue buttons would turn black under the red filter.
            tint(Palette.of(theme).ink).preferredColorScheme(.dark).colorMultiply(Color(argb: Design.shared.redNight.ink)).presentationBackground(.black)
        } else {
            self
        }
    }
}

/// Four short arms around an empty centre, dark with a light outline: visible on any map colour (F-03).
struct Crosshair: View {
    let theme: MapTheme

    var body: some View {
        // At night the light outline takes the theme's ink: no white light in red night.
        let light = theme == .day ? Color(argb: MapColours.shared.CROSSHAIR_LIGHT) : Palette.of(theme).ink
        ZStack {
            // Two shapes and not a `Canvas`, which rounded a little green and blue into red night's red (audit 9).
            Arms().stroke(light, style: StrokeStyle(lineWidth: CGFloat(Size.shared.CROSSHAIR_LIGHT_WIDTH), lineCap: .round))
            Arms().stroke(Color(argb: MapColours.shared.CROSSHAIR_DARK),
                          style: StrokeStyle(lineWidth: CGFloat(Size.shared.CROSSHAIR_DARK_WIDTH), lineCap: .round))
        }
        .frame(width: CGFloat(Size.shared.CROSSHAIR), height: CGFloat(Size.shared.CROSSHAIR))
        .allowsHitTesting(false)
    }

    private struct Arms: Shape {
        func path(in r: CGRect) -> Path {
            let c = CGPoint(x: r.midX, y: r.midY)
            let gap = 5.0, arm = r.width / 2
            var arms = Path()
            for (dx, dy) in [(0.0, -1.0), (0, 1), (-1, 0), (1, 0)] {
                arms.move(to: CGPoint(x: c.x + dx * gap, y: c.y + dy * gap))
                arms.addLine(to: CGPoint(x: c.x + dx * arm, y: c.y + dy * arm))
            }
            return arms
        }
    }
}

/// What *What is shown on the map* has switched on (D-76), saved under `shown-<item>` as on Android.
struct ShownChoice: DynamicProperty {
    @AppStorage("shown-ALTITUDE") private var altitude: Bool?
    @AppStorage("shown-FROM_ME") private var fromMe: Bool?
    @AppStorage("shown-BACK_BEARING") private var backBearing: Bool?
    @AppStorage("shown-SLOPE") private var slope: Bool?

    private func saved(_ item: ReadoutItem) -> AppStorage<Bool?> {
        [_altitude, _fromMe, _backBearing, _slope][Int(item.ordinal)]
    }

    func on(_ item: ReadoutItem) -> Bool {
        item.shown(saved: saved(item).wrappedValue.map { KotlinBoolean(value: $0) })
    }

    func toggle(_ item: ReadoutItem) {
        saved(item).wrappedValue = !on(item)
    }
}

/// The readout of the mock-up: the position in the chosen format in large, then the short reference when it is
/// unambiguous (F-15), then what Settings switched on, as on Android: the altitude, the distance and bearing from
/// me, the back bearing, the slope. Touching it opens the position in every format, to copy one or to show it (F-23).
struct ReadoutPanel: View {
    let readout: Readout
    let place: LatLon
    let theme: MapTheme
    /// The altitude under the crosshair, from the relief (D-19); `nil` without.
    var altitude: Double?
    /// My position, and the magnetic bearing from it to the crosshair; `nil` without a fix or without the compass.
    var me: LatLon?
    var bearing: Double?
    /// The slope under the crosshair, read only when it is shown; `nil` also where there is no relief.
    var slope: Slope?
    let angles: AngleUnit
    let shown: ShownChoice
    /// Opens the position formats panel (`PanelView`).
    let onTap: () -> Void

    static let formats: [(CoordinateFormat, String)] = [(.mgrs, tr("format_mgrs")), (.decimal, tr("format_decimal")), (.dms, tr("format_dms"))]

    var body: some View {
        let p = Palette.of(theme)
        Button(action: onTap) {
            VStack(alignment: .leading, spacing: 1) {
                Text(readout.full).font(.system(size: Look.big, weight: .bold))
                // The short reference when it is unambiguous (F-15), then the altitude, as on Android.
                let alt = shown.on(.altitude) ? altitude : nil
                let here = [readout.shortRef, alt.map { tr("altitude_short", Int($0.rounded())) }].compactMap { $0 }
                if !here.isEmpty { Text(here.joined(separator: " · ")).font(.system(size: Look.small)) }
                if let fromMe { Text(fromMe).font(.system(size: Look.small)) }
                // Back bearing and slope share a line (the sketch of ADR 0009).
                if !field.isEmpty { Text(field.joined(separator: " · ")).font(.system(size: Look.small)) }
            }
            .monospacedDigit() // a changing figure does not shift (D-76)
            .multilineTextAlignment(.leading)
            .foregroundStyle(p.ink)
            .padding(EdgeInsets(top: 5, leading: 14, bottom: 6, trailing: 12))
            .frame(minHeight: Look.button)
            .background(p.panel)
            .overlay(alignment: .leading) { p.accent.frame(width: 4) }
            .clipShape(UnevenRoundedRectangle(topLeadingRadius: Look.readoutEdgeCorner,
                                              bottomLeadingRadius: Look.readoutEdgeCorner,
                                              bottomTrailingRadius: Look.readoutCorner,
                                              topTrailingRadius: Look.readoutCorner))
        }
    }

    private var fromMe: String? {
        guard shown.on(.fromMe), let me else { return nil }
        let d = Search.shared.distanceText(meters: UtmProjection.shared.distanceMeters(a: me, b: place))
        return bearing.map { tr("from_me", d, angles.format(degrees: $0)) } ?? tr("ios_from_me_no_bearing", d)
    }

    private var field: [String] {
        var parts: [String] = []
        if shown.on(.backBearing), let bearing {
            parts.append(tr("back_bearing", angles.format(degrees: AngleUnit.companion.back(degrees: bearing))))
        }
        // "—" where there is no relief (ADR 0009); unbroken, so that a narrow readout wraps before it.
        if shown.on(.slope) {
            let text = [slope?.text() ?? "—", slope?.facing.map { tr("facing_\($0.name)") }].compactMap { $0 }.joined(separator: " ")
            parts.append(tr("slope", text).replacingOccurrences(of: " ", with: "\u{00A0}"))
        }
        return parts
    }

    /// The format saved under `name`, MGRS until changed.
    static func format(_ name: String) -> CoordinateFormat {
        formats.first { $0.0.name == name }?.0 ?? .mgrs
    }
}

/// My position (U4): a blue disc with a white ring in a pale halo, and a wedge toward where the top of the phone points
/// (the compass), in the theme's colours (no white in red night, D-74). Its numbers are the core's. The halo and the
/// wedge tell it from a plain point by shape. MapLibre calls `update` at each new position or heading.
final class Me: MLNUserLocationAnnotationView {
    private let dot = CAShapeLayer(), halo = CAShapeLayer(), wedge = CAShapeLayer()

    override init(reuseIdentifier: String?) {
        super.init(reuseIdentifier: reuseIdentifier)
        let core = MapColours.shared
        let centre = CGFloat(core.HEADING_TIP)
        frame = CGRect(x: 0, y: 0, width: 2 * centre, height: 2 * centre)
        func circle(_ r: Float) -> CGPath {
            UIBezierPath(ovalIn: CGRect(x: centre - CGFloat(r), y: centre - CGFloat(r), width: 2 * CGFloat(r), height: 2 * CGFloat(r))).cgPath
        }
        dot.path = circle(core.DOT_RADIUS)
        dot.lineWidth = CGFloat(core.DOT_RING)
        halo.path = circle(core.POSITION_HALO_RADIUS)
        halo.opacity = core.POSITION_HALO_OPACITY
        // A wedge above the dot, turned around the dot's centre.
        let w = UIBezierPath()
        let base = centre - CGFloat(core.HEADING_BASE), half = CGFloat(core.HEADING_HALF_WIDTH)
        w.move(to: CGPoint(x: centre, y: 0))
        w.addLine(to: CGPoint(x: centre + half, y: base))
        w.addLine(to: CGPoint(x: centre - half, y: base))
        w.close()
        wedge.path = w.cgPath
        wedge.frame = bounds
        layer.addSublayer(halo)
        layer.addSublayer(wedge)
        layer.addSublayer(dot)
    }

    required init?(coder: NSCoder) { fatalError("not used") }

    override func update() {
        let theme = Maps.theme
        let fill = Grid.screenColour(MapColours.shared.POSITION, theme)
        dot.fillColor = fill.cgColor
        dot.strokeColor = UIColor(argb: theme == .day ? MapColours.shared.CROSSHAIR_LIGHT : Design.shared.panels(theme: theme).ink).cgColor
        halo.fillColor = fill.cgColor
        wedge.fillColor = fill.cgColor
        // `trueHeading` is negative until the phone knows true north: the magnetic one then; none without a compass.
        // The launch argument `-heading 40` stands for a compass (screenshots on the simulator, which has none).
        let compass = userLocation?.heading.flatMap { $0.headingAccuracy >= 0 ? ($0.trueHeading >= 0 ? $0.trueHeading : $0.magneticHeading) : nil }
        guard let degrees = compass ?? UserDefaults.standard.string(forKey: "heading").flatMap(Double.init) else {
            wedge.isHidden = true
            return
        }
        wedge.isHidden = false
        wedge.setAffineTransform(CGAffineTransform(rotationAngle: (degrees - (mapView?.direction ?? 0)) * .pi / 180))
    }
}
