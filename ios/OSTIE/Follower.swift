import OstieCore
import SwiftUI

/// What the banner of a mission being followed shows (F6, D-113), as Android's `FollowInfo`.
struct FollowInfo: Equatable {
    var kind: ItineraryKind
    var reversed: Bool
    /// There is a fix: `false` until the first one, the banner then waits for the GPS.
    var fix: Bool
    /// Over 100 m from the way: the arrow then points at its nearest point.
    var off = false
    var offMetres = 0.0
    var arrived = false
    /// The bearing of the way 100 m ahead (or of its nearest point when off it): true, to turn the arrow with the phone's heading, and
    /// magnetic, to write (`nil` until the compass has given the declination).
    var trueBearing: Double?
    var magnetic: Double?
    var nextName: String?
    var nextMetres: Double?
    var leftMetres = 0.0
    /// `nil` where the relief does not cover the way.
    var leftMinutes: Int?
    /// Milliseconds since 1970; `nil` without a time of daylight or without the relief.
    var backAt: Int64?
    var darkAt: Int64?
    var turnBackAt: Int64?
    /// The time is the latest to leave the end of the main (the whole main fits), not a place to turn back at.
    var turnBackAtEnd = false
    /// Me to the nearest point of the way, for the dashed line; empty when on the way.
    var guide: [LatLon] = []
    /// The line followed, drawn thicker.
    var line: String?

    static func == (a: FollowInfo, b: FollowInfo) -> Bool {
        a.kind == b.kind && a.reversed == b.reversed && a.fix == b.fix && a.off == b.off && a.offMetres == b.offMetres && a.arrived == b.arrived
            && a.trueBearing == b.trueBearing && a.magnetic == b.magnetic && a.nextName == b.nextName && a.nextMetres == b.nextMetres
            && a.leftMetres == b.leftMetres && a.leftMinutes == b.leftMinutes && a.backAt == b.backAt && a.darkAt == b.darkAt
            && a.turnBackAt == b.turnBackAt && a.turnBackAtEnd == b.turnBackAtEnd && a.line == b.line
            && a.guide.map { [$0.lat, $0.lon] } == b.guide.map { [$0.lat, $0.lon] }
    }
}

/// The mission being followed (F6b), as Android's `Follower`: which itinerary, which way, since when, kept in the settings
/// (`following`, one line, not in the session) so that it comes back after the app was killed; `update` works `info` out from a fix.
/// The logic is the core's (`Following`, `Plan`). Main thread only, like the session.
final class Follower: ObservableObject {
    static let shared = Follower()

    @Published private(set) var state: Following.State?
    @Published private(set) var info: FollowInfo?
    /// The banner is tucked to the edge of the screen by its small arrow (D-113).
    @Published var tucked = false
    /// Moves on when what the map draws of it changes (the line followed, the guide): the map draws again, not at each fix.
    @Published private(set) var mapChanged = 0

    static let key = "following"
    private let notebook = Notebook.shared
    /// The distance done on the way, so that a way that passes twice by a place keeps the progress made.
    private var done: Double?
    private var plan: Plan?
    /// When the plan was last tried: the relief may not be read yet when following comes back at start.
    private var planTried = Date.distantPast
    private var lastMe: LatLon?
    /// Magnetic bearing from `a` to `b`; `nil` until the compass gave the declination.
    var magnetic: (LatLon, LatLon) -> Double? = { _, _ in nil }
    /// Runs when following ended by itself: the itinerary or the mission is no longer there (the screen says so).
    var onGone: () -> Void = {}

    private var objects: [AnyHashable: MapObject] { notebook.session.state().objects }

    /// The mission and the itinerary now followed, with its places in the direction walked.
    func way() -> (mission: Mission, itinerary: Itinerary, path: [LatLon])? {
        guard let s = state, let o = notebook.object("\(s.mission)"), o.kind == Kinds.shared.MISSION else { return nil }
        let m = Missions.shared.read(o: o, objects: objects)
        guard let it = m.itineraries.first(where: { "\($0.line)" == "\(s.line)" && !$0.missing }) else { return nil }
        return (m, it, s.reversed ? Following.shared.reversed(path: it.path) : it.path)
    }

    /// Starts following the main itinerary of `mission`; `false` when it has none.
    func start(_ mission: Any, now: Date = Date()) -> Bool {
        guard let o = notebook.object("\(mission)"), o.kind == Kinds.shared.MISSION,
              let main = Missions.shared.read(o: o, objects: objects).main else { return false }
        set(Following.State(mission: mission, line: main.line, reversed: false, startedAt: Self.millis(now)))
        // Starting on a loop one stands at its start: the end of it is not where one is.
        done = 0
        return true
    }

    /// After the app was killed: following goes on until it is ended, as long as the mission is still there.
    func restore() {
        guard let text = UserDefaults.standard.string(forKey: Self.key) else { return }
        guard let read = Following.State.companion.read(text: text) else { return UserDefaults.standard.removeObject(forKey: Self.key) }
        state = read
        if way() == nil { gone() } else { refreshPlan() }
    }

    private func gone() {
        end()
        onGone()
    }

    func end() {
        state = nil
        info = nil
        done = nil
        plan = nil
        UserDefaults.standard.removeObject(forKey: Self.key)
        mapChanged += 1
    }

    /// *End the mission*: the track is stopped and kept, following ends, and what was walked is returned for the summary.
    func endMission() -> Panel? {
        guard let s = state else { return nil }
        let name = way()?.mission.name ?? ""
        let now = Date()
        let walked = Track.shared.walked()
        let saved = Track.shared.currentId.flatMap { notebook.object("\($0)")?.name }
        if Track.shared.recording { Track.shared.stop(saying: false) }
        end()
        return .followDone(name, walked, Int((Self.millis(now) - s.startedAt) / 60_000), Self.millis(now), saved)
    }

    func switchTo(_ line: Any) {
        guard let s = state else { return }
        set(Following.State(mission: s.mission, line: line, reversed: false, startedAt: s.startedAt))
        update(lastMe, now: Date())
    }

    /// The same itinerary the other way, from where one is.
    func turnBack() {
        guard let s = state else { return }
        set(Following.State(mission: s.mission, line: s.line, reversed: !s.reversed, startedAt: s.startedAt))
        update(lastMe, now: Date())
    }

    /// How far the nearest point of `line` is from the last fix, in metres; `nil` without a fix or a missing line.
    func distanceTo(_ line: Any) -> Double? {
        guard let me = lastMe, let m = way()?.mission,
              let path = m.itineraries.first(where: { "\($0.line)" == "\(line)" && !$0.missing })?.path else { return nil }
        return Following.shared.locate(path: path, me: me, near: nil)?.off
    }

    private func set(_ s: Following.State) {
        state = s
        done = nil
        UserDefaults.standard.set(s.write(), forKey: Self.key)
        refreshPlan()
    }

    /// The end of daylight and the latest time to turn back, from the time following started (D-113).
    private func refreshPlan() {
        planTried = Date()
        guard let s = state, let (m, _, _) = way() else { return }
        let start = m.main?.path.first
        guard let main = m.main, let start, let mainAlong = ReliefFiles.along(main.path) else {
            plan = nil
            // The relief may not be readable yet (the app has just opened): try again in 10 s, fix or no fix (standing still gives none).
            DispatchQueue.main.asyncAfter(deadline: .now() + 10.5) { [weak self] in
                guard let self, state != nil, plan == nil else { return }
                update(lastMe, now: Date())
            }
            return
        }
        plan = Plan.companion.of(leave: s.startedAt, main: mainAlong, ret: m.firstReturn.flatMap { ReliefFiles.along($0.path) }, pace: m.pace,
                                 dark: Self.dark(start, s.startedAt).map { KotlinLong(value: $0) })
    }

    /// Works `info` out for a fix.
    func update(_ me: LatLon?, now: Date) {
        guard let s = state else { return }
        lastMe = me
        guard let (m, it, path) = way() else { return gone() }
        let before = info
        defer { if info != before { publishMap(before) } }
        guard let me else {
            info = FollowInfo(kind: it.kind, reversed: s.reversed, fix: false, line: "\(it.line)")
            return
        }
        if plan == nil, now.timeIntervalSince(planTried) > 10 { refreshPlan() }
        guard let p = Following.shared.locate(path: path, me: me, near: done.map { KotlinDouble(value: $0) }) else { return }
        let off = Following.shared.offTheWay(p: p)
        if !off { done = p.along }
        let target = off ? p.nearest : Following.shared.ahead(path: path, p: p)
        let way = ReliefFiles.along(path)
        let minutes = way.map { Int(Following.shared.minutesLeft(way: $0, done: p.along, pace: m.pace)) }
        let next = Following.shared.next(points: Missions.shared.onTheWay(path: path, objects: Array(objects.values)), p: p)
        // Back by the return when following the main on, else by the end of this way.
        let ret = it.kind == .main && !s.reversed ? m.firstReturn.flatMap { ReliefFiles.along($0.path) } : nil
        let nowMs = Self.millis(now)
        let back = minutes.map { nowMs + Int64($0 + (ret.map { Int(Missions.shared.minutes(along: $0, pace: m.pace)) } ?? 0)) * 60_000 }
        let late = it.kind == .main && !s.reversed ? plan?.turnBack?.at?.int64Value : nil
        info = FollowInfo(
            kind: it.kind, reversed: s.reversed, fix: true, off: off, offMetres: p.off, arrived: Following.shared.arrived(path: path, p: p),
            trueBearing: UtmProjection.shared.bearingDegrees(a: me, b: target), magnetic: magnetic(me, target),
            nextName: next?.point.name, nextMetres: next.map { $0.along - p.along }, leftMetres: Following.shared.length(path: path) - p.along,
            leftMinutes: minutes, backAt: back, darkAt: plan?.dark?.int64Value, turnBackAt: late, turnBackAtEnd: plan?.turnBack?.atTheEnd == true,
            guide: off ? [me, p.nearest] : [], line: "\(it.line)")
    }

    /// The map draws again only when the line followed or the dashed line to the way changed.
    private func publishMap(_ before: FollowInfo?) {
        if before?.line != info?.line || before?.guide.map({ [$0.lat, $0.lon] }) != info?.guide.map({ [$0.lat, $0.lon] }) { mapChanged += 1 }
    }

    static func millis(_ d: Date) -> Int64 { Int64(d.timeIntervalSince1970 * 1000) }

    /// The end of daylight (civil twilight) at `place` on the local day of `at`; `nil` where the sun does not set.
    static func dark(_ place: LatLon, _ at: Int64) -> Int64? {
        let calendar = Calendar.current
        let start = calendar.startOfDay(for: Date(timeIntervalSince1970: Double(at) / 1000))
        let end = calendar.date(byAdding: .day, value: 1, to: start)!
        let day = SkyKt.skyDay(place: place, dayStart: millis(start), dayEnd: millis(end))
        return day.twilight.sets?.int64Value
    }
}
