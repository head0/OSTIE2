import OstieCore
import SwiftUI

/// The pills chosen in Settings (block F2), saved under `pill-<name>` and `huntingOffset` as on Android; all off
/// until chosen.
struct SkyChoice: DynamicProperty {
    @AppStorage("pill-SUNRISE") private var sunrise = false
    @AppStorage("pill-SUNSET") private var sunset = false
    @AppStorage("pill-END_OF_DAYLIGHT") private var endOfDaylight = false
    @AppStorage("pill-HUNTING_LIGHT") private var huntingLight = false
    @AppStorage("pill-MOON") private var moon = false
    /// Minutes before sunrise and after sunset, for the light for hunting.
    @AppStorage("huntingOffset") var offset = Int(SkyKt.DEFAULT_HUNTING_OFFSET)

    private var saved: [AppStorage<Bool>] { [_sunrise, _sunset, _endOfDaylight, _huntingLight, _moon] }

    func on(_ pill: SkyPill) -> Bool { saved[Int(pill.ordinal)].wrappedValue }

    func toggle(_ pill: SkyPill) { saved[Int(pill.ordinal)].wrappedValue.toggle() }

    var none: Bool { !saved.contains { $0.wrappedValue } }

    func nextOffset() { offset = Int(SkyKt.nextHuntingOffset(minutes: Int32(offset))) }
}

/// The pills of the sun and moon (block F2), as Android's `SkyPills.kt`; touching one opens today and tomorrow in
/// their place. All of it is computed by the core (`ostie.core.sky`), in the phone's time zone. It permits nothing.
struct SkyPills: View {
    let place: LatLon
    /// `place` is the phone's position, or else the crosshair's.
    let atMe: Bool
    let theme: MapTheme
    let choice: SkyChoice
    let side: HorizontalAlignment
    @Binding var open: Bool

    var body: some View {
        // Looked at every minute, so that they change day at midnight.
        TimelineView(.everyMinute) { context in
            let days = Self.days(place, now: context.date)
            if open { sheet(days) } else { pills(days[0]) }
        }
        .foregroundStyle(Palette.of(theme).ink)
        .monospacedDigit()
        .fixedSize()
    }

    static func label(_ pill: SkyPill) -> String {
        switch pill {
        case .sunrise: tr("sky_sunrise")
        case .sunset: tr("sky_sunset")
        case .endOfDaylight: tr("sky_dusk")
        case .huntingLight: tr("sky_hunting")
        default: tr("sky_moon")
        }
    }

    private static let phases = (0 ..< 8).map { tr("moon_phase_\($0)") }

    private static var last: (lat: Double, lon: Double, start: Date, zone: TimeZone, days: [SkyDay])?

    /// Today and tomorrow between the phone's midnights, kept: the map draws this again at each frame of a move.
    private static func days(_ place: LatLon, now: Date) -> [SkyDay] {
        let calendar = Calendar.current
        let start = calendar.startOfDay(for: now)
        if let last, last.lat == place.lat, last.lon == place.lon, last.start == start, last.zone == calendar.timeZone {
            return last.days
        }
        let midnights = (0 ... 2).map { n in
            Int64(calendar.startOfDay(for: calendar.date(byAdding: .day, value: n, to: start)!).timeIntervalSince1970 * 1000)
        }
        let days = (0 ... 1).map { SkyKt.skyDay(place: place, dayStart: midnights[$0], dayEnd: midnights[$0 + 1]) }
        last = (place.lat, place.lon, start, calendar.timeZone, days)
        return days
    }

    /// Two short rows, so that they stay narrow: the sun's times, then the light for hunting and the moon.
    private func pills(_ today: SkyDay) -> some View {
        VStack(alignment: side, spacing: 6) {
            ForEach([[SkyPill.sunrise, .sunset, .endOfDaylight], [.huntingLight, .moon]], id: \.self) { row in
                HStack(spacing: 6) {
                    ForEach(row.filter(choice.on), id: \.name) { pill($0, today) }
                }
            }
        }
    }

    private func pill(_ pill: SkyPill, _ today: SkyDay) -> some View {
        let value = value(pill, today)
        let text = switch pill {
        case .sunrise: "↑ \(value)"
        case .sunset: "↓ \(value)"
        case .endOfDaylight: tr("sky_dusk_short", value)
        case .huntingLight: tr("sky_hunting_value", value)
        default: "☾ \(value)"
        }
        return Button { open = true } label: {
            Text(text).font(.system(size: Look.small, weight: .bold))
                .padding(.horizontal, 9).frame(minHeight: Look.button)
                .background(Palette.of(theme).panel, in: RoundedRectangle(cornerRadius: Look.corner))
        }
        // An arrow says little to a screen reader.
        .accessibilityLabel("\(Self.label(pill)) \(value)")
    }

    /// What a sun or moon line says for one day.
    private func value(_ pill: SkyPill, _ day: SkyDay) -> String {
        switch pill {
        case .sunrise: return time(day.sun.rises, day.sun, tr("sky_polar_day"), tr("sky_polar_night"))
        case .sunset: return time(day.sun.sets, day.sun, tr("sky_polar_day"), tr("sky_polar_night"))
        case .endOfDaylight: return time(day.twilight.sets, day.twilight, tr("sky_no_night"), tr("sky_no_daylight"))
        case .huntingLight:
            let light = day.huntingLight(offsetMinutes: Int32(choice.offset))
            let from = time(light.rises, light, tr("sky_polar_day"), tr("sky_polar_night"))
            if light.noTime != .noneToday { return from }
            return "\(from)–\(time(light.sets, light, tr("sky_polar_day"), tr("sky_polar_night")))"
        default: return "\(day.moonLit) %"
        }
    }

    /// A time, or what the core says there is instead.
    private func time(_ at: KotlinLong?, _ passage: Passage, _ upAllDay: String, _ downAllDay: String) -> String {
        guard let at = at?.int64Value else {
            return passage.noTime == .upAllDay ? upAllDay : passage.noTime == .downAllDay ? downAllDay : "—"
        }
        let offset = TimeZone.current.secondsFromGMT(for: Date(timeIntervalSince1970: Double(at) / 1000))
        return SkyKt.clockText(at: at, utcOffsetSeconds: Int32(offset))
    }

    /// Today and tomorrow, for what is shown as pills; a touch closes it.
    private func sheet(_ days: [SkyDay]) -> some View {
        Button { open = false } label: {
            VStack(alignment: .leading, spacing: 3) {
                row("", tr("sky_today"), tr("sky_tomorrow"), bold: true)
                ForEach(SkyPill.entries.filter(choice.on), id: \.name) { pill in
                    let name = pill == .huntingLight
                        ? "\(Self.label(pill)) \(SkyKt.offsetText(minutes: Int32(choice.offset)))" : Self.label(pill)
                    row(name, value(pill, days[0]), value(pill, days[1]))
                    if pill == .moon {
                        // Across the two days' columns, so that *Gibbeuse décroissante* fits on its line.
                        let today = Self.phases[Int(days[0].moonPhase.ordinal)], next = Self.phases[Int(days[1].moonPhase.ordinal)]
                        if today == next {
                            phase("", today)
                        } else {
                            phase(tr("sky_today"), today)
                            phase(tr("sky_tomorrow"), next)
                        }
                        row(tr("sky_moonrise"), moon(days[0].moon.rises, days[0]), moon(days[1].moon.rises, days[1]))
                        row(tr("sky_moonset"), moon(days[0].moon.sets, days[0]), moon(days[1].moon.sets, days[1]))
                    }
                }
                Text(tr(atMe ? "sky_at_me" : "sky_at_crosshair"))
                    // As wide as the three columns.
                    .frame(width: 356, alignment: .leading)
            }
            .font(.system(size: Look.small))
            .multilineTextAlignment(.leading)
            .padding(8)
            .background(Palette.of(theme).panel, in: RoundedRectangle(cornerRadius: Look.corner))
        }
    }

    private func moon(_ at: KotlinLong?, _ day: SkyDay) -> String { time(at, day.moon, tr("sky_moon_up"), tr("sky_moon_down")) }

    private func phase(_ name: String, _ words: String) -> some View {
        HStack(alignment: .top, spacing: 6) {
            Text(name).bold().frame(width: 180, alignment: .leading)
            Text(words).frame(width: 170, alignment: .leading)
        }
    }

    private func row(_ name: String, _ today: String, _ tomorrow: String, bold: Bool = false) -> some View {
        HStack(alignment: .top, spacing: 6) {
            Text(name).bold().frame(width: 180, alignment: .leading)
            Text(today).bold(bold).frame(width: 82, alignment: .leading)
            Text(tomorrow).bold(bold).frame(width: 82, alignment: .leading)
        }
    }
}
