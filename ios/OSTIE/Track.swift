import CoreLocation
import OstieCore
import UIKit

/// Records where I go as a track of the session (F-02), with the core's `TrackRecorder` as on Android: a point kept
/// every 10 m, saved every 20 points and at the stop. Unlike Android today (D-88), it goes on with the phone locked
/// or OSTIE behind another app: Core Location keeps OSTIE running and iOS shows its blue indicator (ADR 0008, iP7).
/// Location is asked "While Using the App" only, never "Always". All on the main thread.
final class Track: NSObject, ObservableObject, CLLocationManagerDelegate {
    static let shared = Track()

    @Published private(set) var recording = false
    /// Changes at each point drawn: the map draws the tracks again.
    @Published private(set) var changes = 0
    /// The name the next track takes: a mission's, when *Start* began it (F6); cleared when the position is refused.
    var nextName: String?
    /// What to say on the map (*Track started*).
    var say: (String) -> Void = { _ in }

    private let manager = CLLocationManager()
    private var since = Date()
    private var waitingForPermission: LatLon??
    private lazy var recorder = TrackRecorder(
        session: { Notebook.shared.session },
        save: { Notebook.shared.save() },
        onChange: { [weak self] in self?.changes += 1 }
    )

    override init() {
        super.init()
        manager.delegate = self
        // As Android's GPS: the best fixes the phone gives, each one; the recorder keeps a point every 10 m.
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = kCLDistanceFilterNone
        // Android never stops its GPS on its own: neither does a recording here, even standing still.
        manager.pausesLocationUpdatesAutomatically = false
        manager.activityType = .fitness
        // Points not yet in a chunk are written when OSTIE leaves the screen, as Android's onPause.
        NotificationCenter.default.addObserver(forName: UIApplication.didEnterBackgroundNotification, object: nil, queue: .main) { [weak self] _ in
            self?.recorder.flush()
        }
        NotificationCenter.default.addObserver(forName: UIApplication.willTerminateNotification, object: nil, queue: .main) { [weak self] _ in
            self?.stop(saying: false)
        }
    }

    /// *Track* of the wheel: starts a new track, from `here` when my position is known, or stops the one recording.
    func toggle(_ here: LatLon?) {
        if recording { return stop(saying: true) }
        switch manager.authorizationStatus {
        case .notDetermined:
            waitingForPermission = .some(here)
            manager.requestWhenInUseAuthorization()
        case .denied, .restricted:
            nextName = nil
            say(tr("ios_location_off"))
        default:
            start(here)
        }
    }

    /// The track being recorded, by its id (`nil` when none).
    var currentId: Any? { recorder.current }

    /// The mission started on a track already recording: the track is renamed and goes on (F6).
    func rename(_ name: String) {
        guard let id = recorder.current else { return }
        Notebook.shared.points.update(id: id, fields: [Fields.shared.NAME: name])
    }

    /// How far the track being recorded went, in metres.
    func walked() -> Double? { recorder.recordingLine().map { Following.shared.length(path: $0) } }

    /// The track being recorded, if it is this one (a track deleted while recording stops it, as on Android).
    func isRecording(_ id: Any) -> Bool {
        guard let current = recorder.current else { return false }
        return "\(current)" == "\(id)"
    }

    func stop(saying: Bool) {
        guard recording else { return }
        manager.stopUpdatingLocation()
        manager.allowsBackgroundLocationUpdates = false
        recorder.stop()
        recording = false
        changes += 1
        if saying { say(tr("track_stopped")) }
    }

    /// Every track of the session as a line, not those whose eye is shut; the one being recorded last, up to its last
    /// point, and marked (U4: solid where a saved one is dotted).
    func lines(hidden: Set<AnyHashable>) -> [(line: [LatLon], recording: Bool)] {
        let current = recorder.current.map { $0 as! AnyHashable }
        let saved = recorder.lines(hidden: hidden.union(current.map { [$0] } ?? [])).map { (line: $0, recording: false) }
        guard let current, !hidden.contains(current), let line = recorder.recordingLine() else { return saved }
        return saved + [(line: line, recording: true)]
    }

    private func start(_ here: LatLon?) {
        let count = Notebook.shared.session.state().objects.values.filter { $0.kind == Kinds.shared.TRACK }.count + 1
        recorder.start(name: nextName ?? tr("track_name", count), here: here)
        nextName = nil
        since = Date()
        // Goes on in the background: OSTIE keeps running and iOS shows the blue indicator (`location` background mode).
        manager.allowsBackgroundLocationUpdates = true
        manager.showsBackgroundLocationIndicator = true
        manager.startUpdatingLocation()
        recording = true
        changes += 1
        say(tr("track_started"))
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        guard let here = waitingForPermission else { return }
        switch manager.authorizationStatus {
        case .notDetermined: return
        case .authorizedWhenInUse, .authorizedAlways: start(here)
        default:
            nextName = nil
            say(tr("ios_location_off"))
        }
        waitingForPermission = nil
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        // A fix iOS kept from before the start is not where I went since: only fresh ones, as Android's GPS gives.
        for fix in locations where fix.horizontalAccuracy >= 0 && fix.timestamp >= since {
            recorder.record(fix: LatLon(lat: fix.coordinate.latitude, lon: fix.coordinate.longitude))
        }
    }
}
