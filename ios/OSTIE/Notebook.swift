import MapLibre
import OstieCore
import SwiftUI

/// The session of the phone (F-16): my points, saved at once in the same `.ostie` files as Android's
/// (`SessionStore.kt`), one per session, in the app's own folder. A save never damages the previous file
/// (written aside, then swapped in), and a file that cannot be read is never deleted nor replaced.
final class Notebook: ObservableObject {
    static let shared = Notebook()

    let session: Session
    /// What the user does to a point, each followed by a save (the core's `PointEdits`).
    private(set) var points: PointEdits!
    /// The objects whose eye is closed: for the screen only, as on Android.
    @Published var hidden = Set<AnyHashable>()
    /// Moves on at each change, for the lists and the map to draw again.
    @Published private(set) var changes = 0
    /// Says a short line over the map (*Point 3 · …*, a save that failed).
    var say: (String) -> Void = { _ in }
    /// The pieces of a text pasted so far (they can come one message at a time), and what the last paste gave.
    let reader = PasteReader()
    var pasted: (PasteResult, PasteObjects.Preview?)?
    /// How many newer files could not be read when OSTIE opened.
    let unreadable: Int

    private static let folder = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        .appendingPathComponent("sessions")
    // One for the whole app: files are written one after the other, in the order asked.
    private static let queue = DispatchQueue(label: "sessions")

    private init() {
        let defaults = UserDefaults.standard
        let author = defaults.string(forKey: "author") ?? {
            let created = Sessions.shared.doNewAuthor()
            defaults.set(created, forKey: "author")
            return created
        }()
        let clock = Sessions.shared.clock(author: author) { KotlinLong(value: Int64(Date().timeIntervalSince1970 * 1000)) }
        let files = FileManager.default
        try? files.createDirectory(at: Self.folder, withIntermediateDirectories: true)
        func modified(_ url: URL) -> Date {
            (try? url.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate) ?? .distantPast
        }
        let saved = ((try? files.contentsOfDirectory(at: Self.folder, includingPropertiesForKeys: [.contentModificationDateKey])) ?? [])
            .filter { $0.pathExtension == "ostie" }
            .sorted { modified($0) > modified($1) }
        var found: Session?
        var skipped = 0
        for url in saved {
            if let text = try? String(contentsOf: url, encoding: .utf8),
               let session = try? Sessions.shared.read(text: text, author: author, clock: clock) {
                found = session
                break
            }
            skipped += 1
        }
        unreadable = skipped
        session = found ?? Sessions.shared.create(name: tr("default_session_name"), author: author, clock: clock)
        points = PointEdits(session: { [unowned self] in session }, save: { [unowned self] in save() })
    }

    /// The points of the session, those whose eye is open.
    var shownPoints: [MapObject] {
        session.state().objects.values.filter { $0.kind == Kinds.shared.POI && !hidden.contains($0.id as! AnyHashable) }
    }

    /// Where an object is: a point's place, a track's or line's points, a placed measure's start (where the point it is
    /// tied to is, now) then its end. Everywhere a measure can be shown goes through here: the core's one-argument
    /// `placesOf` does not follow the tied point.
    func places(_ o: MapObject) -> [LatLon] { LibraryKt.placesOf(o: o, objects: session.state().objects) }

    func object(_ id: String) -> MapObject? {
        session.state().objects.values.first { "\($0.id)" == id }
    }

    /// Drops a point under the crosshair, plain unless `fields` give its symbol, and says where (Android's
    /// `dropPointAtCenter`).
    @discardableResult
    func drop(at place: LatLon, fields: [String: String] = [:], readout: Readout?) -> String {
        let number = LibraryKt.nextPointNumber(session: session)
        let id = points.drop(fields: [
            Fields.shared.NAME: tr("point_name", number),
            Fields.shared.LAT: "\(place.lat)",
            Fields.shared.LON: "\(place.lon)",
        ].merging(fields) { $1 })
        say(([tr("point_name", number)] + [readout?.shortRef, readout?.full].compactMap { $0 }).joined(separator: " · "))
        return "\(id)"
    }

    /// Opens or closes an object's eye.
    func eye(_ id: Any) {
        let key = id as! AnyHashable
        if hidden.contains(key) { hidden.remove(key) } else { hidden.insert(key) }
    }

    /// Queues a save: the text is made here, on the main thread (the session is not thread-safe, D-21), the file
    /// is written off it.
    func save() {
        changes += 1
        let text = SessionFile.shared.backup(session: session)
        let url = Self.folder.appendingPathComponent(Sessions.shared.fileName(session: session))
        Self.queue.async {
            do {
                try Data(text.utf8).write(to: url, options: .atomic)
            } catch {
                DispatchQueue.main.async { self.say(tr("session_save_failed")) }
            }
        }
    }

    /// The points on the map, each with its symbol in the theme's colours, as Android's `addPoints`.
    static func addLayer(_ style: MLNStyle, _ theme: MapTheme) -> MLNShapeSource {
        for symbol in PointSymbols.shared.all { style.setImage(SymbolIcons.image(symbol.id, glyph: nil, theme: theme), forName: symbol.id) }
        let source = MLNShapeSource(identifier: "ostie-points", shape: nil)
        style.addSource(source)
        let layer = MLNSymbolStyleLayer(identifier: "ostie-points-layer", source: source)
        layer.iconImageName = NSExpression(forKeyPath: "icon")
        // Points are the user's own marks: never hidden to make room for another.
        layer.iconAllowsOverlap = NSExpression(forConstantValue: true)
        layer.iconIgnoresPlacement = NSExpression(forConstantValue: true)
        style.addLayer(layer)
        return source
    }

    /// The points with the name of their image; the image of a custom symbol is drawn when first met.
    func features(_ style: MLNStyle?, _ theme: MapTheme) -> MLNShapeCollectionFeature {
        MLNShapeCollectionFeature(shapes: shownPoints.compactMap { o in
            guard let at = places(o).first else { return nil }
            let glyph = o.fields[Fields.shared.GLYPH]
            let icon = PointSymbols.shared.imageName(symbol: o.fields[Fields.shared.SYMBOL], glyph: glyph)
            if let style, style.image(forName: icon) == nil {
                style.setImage(SymbolIcons.image(PointSymbols.shared.CUSTOM, glyph: glyph, theme: theme), forName: icon)
            }
            let point = MLNPointFeature()
            point.coordinate = CLLocationCoordinate2D(latitude: at.lat, longitude: at.lon)
            point.attributes = ["icon": icon]
            return point
        })
    }

    /// The point drawn within 24 points of the crosshair, the nearest (Android's `pointUnderCrosshair`).
    func pointUnder(_ map: MLNMapView) -> MapObject? {
        let centre = CGPoint(x: map.bounds.midX, y: map.bounds.midY)
        return shownPoints.compactMap { o -> (MapObject, CGFloat)? in
            guard let at = places(o).first else { return nil }
            let p = map.convert(CLLocationCoordinate2D(latitude: at.lat, longitude: at.lon), toPointTo: map)
            return (o, hypot(p.x - centre.x, p.y - centre.y))
        }
        .filter { $0.1 <= 24 }
        .min { $0.1 < $1.1 }?.0
    }
}
