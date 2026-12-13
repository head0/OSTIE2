# ADR 0009 — Field tools: hunting, hiking, reconnaissance

**Status:** proposed · written 13/12/2026 · for D-76 and the backlog line *Tools for hunting and the outdoors* (Hugo, 13/12/2026). Nothing is coded from it before Hugo picks.

## In one table

| Block | What it brings | Cost | Both phones? | Checked how |
| --- | --- | --- | --- | --- |
| **F1** | Angles in mils, back bearing, slope and which way it faces at the crosshair; the *What is shown on the map* page of Settings | Small | Yes, logic in the core | Airplane mode: 90° reads 1600 mil; the back bearing is the bearing ± 180°; on a known steep slope the slope matches the measure's profile |
| **F2** | Sunrise, sunset, end of daylight, moon (phase, rise, set) as status pills; the *light for hunting* pill (one hour around sunrise and sunset, offset chosen) | Medium | Yes, logic in the core | Airplane mode: the times match an almanac for the same day and place within 2 minutes |
| **F3** | Walking time (measure, line sheet, Go there); perimeter of an area; hunting symbols (high seat, hide, game seen, shot, blood, found, vehicle); rings around a point | Small to medium | Yes | Airplane mode: a stand with 100 and 200 m rings; a 6 km line with 400 m of climb reads about 2 h; a plot reads its perimeter and hectares |
| **F4** | A sector drawn from a point (two bearings and a distance): the shooting sector of a stand | Medium | Yes | Airplane mode: a sector 300° to 020°, 250 m, drawn and kept after a restart |
| **F5, F6** | Missions, prepared then followed (D-76), with the walking time and *back before dark* | Large (two blocks) | Yes | Airplane mode: a mission of three legs prepared, started, followed to the end |
| Later | Bearings from two landmarks (find where I am, or where the animal fell); offline magnetic declination on iPhone; a steepness layer; what can be seen from a stand; data layers (land parcels, reserves) | Medium to large | — | Each its own block or study when Hugo wants it |
| Out | Wind and scent forecast, weather, game activity, hunting seasons and opening days, live sharing, ballistics | — | — | Needs the network, a licence nobody named, or is not a map tool |

**What Hugo decides:** the questions at the end (seven, each with a pick).

## Context

D-76 drew, in the validated mock-up, readouts "useful on a hike, a hunt or a reconnaissance": slope at the crosshair, back bearing, angles in mils, sunrise, sunset, moon, estimated walking time, each off until chosen; and missions, prepared then followed. Drawing them did not put them in the plan. On 13/12/2026 Hugo asked when they come, and that they go through a design study first, then blocks.

What both phones already have, and what these tools stand on:

- **The readout** at the crosshair: position, ground altitude, distance and bearing from me (core: `Readout`, `UtmProjection.bearingDegrees`).
- **The relief** read in the core: `ReliefReader.elevation` and `profile`; `Relief` gives the climb and the line of sight. Only regions with a relief file have it (Luxembourg and the French regions published).
- **The measure**: length, bearing, profile, climb, line of sight, rings (`RangeRings`).
- **Go there**, **tracks** (`TrackRecorder`), **points with symbols** (`PointSymbols`), **lines and areas** with their surface (`Shapes`, `formatSurface`), **the wheel** (eight fixed actions), **Settings** (`Settings.kt` in the core), **the text to paste** (ADR 0006).
- **Not built yet**, though drawn in the mock-up: the status pills (top right), the *What is shown on the map* page, the degrees or mils choice, missions.
- **Magnetic north:** Android has an offline model of the Earth's field (`GeomagneticField`); the iPhone waits for its compass to know the declination (`ios/OSTIE/Position.swift`).

The rules that bind every tool here: one design for both phones (D-70), logic in the core so it is written once (D-88), the wheel keeps its eight actions (D-71), each readout off until chosen (D-76), landscape first, nothing needs the network once out.

## 1. What the field needs that OSTIE does not do yet

Kind: **maths** = pure maths on what the phone has; **data** = needs data the maps do not carry yet; **network** = needs the network, so out.

### From D-76

| Tool | Why | Kind |
| --- | --- | --- |
| Slope at the crosshair, and which way it faces | Steep ground is where one slips, where game climbs, where snow slides above 30°; the facing tells sun and wind side | Maths, where the region has relief |
| Back bearing | To walk back on a line, or tell someone where you are from a landmark | Maths |
| Angles in mils | Soldiers, reservists and many hunters read bearings in mils (6400 to the circle, NATO); a mil is about 1 m at 1 km | Maths |
| Sunrise, sunset | How much light is left; the hunting day is counted from them | Maths |
| Moon (phase, rise, set) | Night light for walking back, night watching, some game moves with it | Maths |
| Walking time | Plan a hike or the walk back; the mock-up uses 4 km/h plus 1 h per 600 m of climb | Maths, better with relief |
| Missions | Prepare a route and its points at home, follow them out there with the track running | Maths, reuses what exists |

### Added by this study

| Tool | Why | Kind |
| --- | --- | --- |
| End of daylight (civil dusk) | Sunset is not dark: civil dusk is when one stops reading the ground; hikers plan on it | Maths |
| Light for hunting | Many rules count the hunting day from sunrise and sunset with an offset (in France: one hour before sunrise to one hour after sunset). A pill showing both times saves the sum | Maths; the app shows times, never says "allowed" (part 3) |
| Hunting symbols: high seat, hide, game seen, shot fired, blood, found, vehicle | A stand is the point a hunter goes back to; the others mark a hunt and a search | Maths (symbols only) |
| Rings around a point | From a stand: how far is that edge of wood, that path. Rings exist in the measure, not around a kept point | Maths, `RangeRings` exists |
| Sector from a point | The angle a stand may shoot into, drawn on the map so everyone sees the paths and houses inside it | Maths |
| Perimeter of an area | Fencing a plot, walking around it; the surface is already shown, in hectares it is what owners speak | Maths, `Shapes` exists |
| Blood trail | Follow a wounded animal: a track plus points dropped on the way (blood, lost, found). Needs only the hunting symbols and the existing track and quick point | Maths, nothing new beyond symbols |
| Back before dark | In Go there and a mission: walking time back compared with the end of daylight | Maths, once walking time and sun exist |
| Bearings from two landmarks | Find where one is from two bearings on known points (resection), or where a far thing is from two places (intersection: where the animal fell, seen from two stands). Works with no GPS | Maths |
| Offline magnetic declination on iPhone | Bearings in mils and back bearings must be magnetic as soon as the app opens, not once the compass has run; the world magnetic model is public | Maths (a small table of coefficients in the core) |
| What can be seen from a stand | Line of sight in every direction, not one line: the ground one covers | Maths, but heavy on the Galaxy S7 |
| Steepness on the map (slopes above 30° coloured) | See avalanche and fall ground at a glance | Data: a layer built with the relief in `OSTIE-Maps` |
| Land parcels, hunting territories, reserves, protected areas | Who owns the plot, where one may not go | Data, each with a named source and licence (part 3); France's land parcels are open data, others to check |
| Wind and scent | Wind decides where game smells the hunter. A forecast needs the network: **out**. A wind typed by hand (felt, or seen with powder) could draw the scent cone downwind of the hunter: maths, later if Hugo wants it | Network (forecast); maths (typed by hand) |
| Weather, game activity forecast, seasons and opening days, live sharing with the group | Need the network, a source with a licence, or team mode (shelved, D-67) | **Out** |
| Ballistics (drop, drift) | Not a map tool, and a safety matter for the weapon's own tools | **Out** |

Already in the plan elsewhere: water points, huts and shelters (places by kind, P0, P1), the route along paths (R0, R1).

## 2. Where each tool shows, what it costs, what it reuses

Cost: **small** = part of a block; **medium** = one block; **large** = more than one block. Every readout and pill is off until chosen in *Settings › What is shown on the map*, as the mock-up draws it. The wheel stays at eight actions: no tool here takes a place on it.

### The map screen in landscape

```
┌──────────────────────────────────────────────────────────────────────┐
│ 31U GV 92 99 6 · 412 m          [GPS ±4 m] [↑ 08:21] [↓ 16:38] [☾ 62%]│
│ 1.2 km · 4520 mil from me                                            │
│ Back 1320 mil · Slope 18° NE                                         │
│ [+]                              ╋                              [Menu]│
│ [−]                                                           [Search]│
│ [◎]                                                              [Map]│
│                                                             [Actions] │
└──────────────────────────────────────────────────────────────────────┘
```

- **Under the position** (top left, the readout): back bearing, slope and facing, each a line the user turns on. Shown "—" where the region has no relief.
- **Status pills** (top right): sunrise, sunset, end of daylight, light for hunting, moon. Computed for the crosshair's place, or the phone's position when it has one, on today's date; touching a pill opens a small sheet with tomorrow too.

### Settings

```
Settings › What is shown on the map
  Under the position     Ground altitude ............ yes
                         Distance and bearing ....... yes
                         Back bearing ............... no
                         Slope and facing ........... no
  Status pills           GPS · Battery · Time ....... yes
                         Sunrise · Sunset ........... no
                         End of daylight ............ no
                         Light for hunting  −1 h / +1 h  no
                         Moon ....................... no
Settings › Angles        [ Degrees | Mils ]
```

### A point's sheet

```
┌ High seat "Big oak" ─────────────────────── ✕ ┐
│ 31U GV 9201 9934 · 398 m                      │
│ 640 m · 0924 mil from me · walk ≈ 12 min      │
│ Go there     Rings  100 · 200 m           ›   │
│ Sector       5330 – 0360 mil · 250 m      ›   │
│ Rename   Symbol   Colour   On the map         │
└───────────────────────────────────────────────┘
```

### The tools one by one

| Tool | Where | Cost | Reuses in the core | New in the core |
| --- | --- | --- | --- | --- |
| Mils | Settings › Angles; every bearing shown (readout, lists, Go there, measure, sheets) | Small, but touches every place a bearing is written | — | One angle formatter (6400 mils), so both phones write bearings the same way |
| Back bearing | Readout line | Small | `UtmProjection.bearingDegrees`, the declination | The readout lines as a list built in the core from the chosen settings |
| Slope and facing | Readout line | Small | `ReliefReader.elevation` | Slope from the ground around the crosshair (about 20 m each side, so one noisy cell does not count); degrees and percent, facing as N, NE… |
| Sun times, end of daylight, light for hunting | Pills | Medium (the pills row is new on both phones) | — | Sun position from the date and place (the standard almanac formulas, about a minute of accuracy); days with no sunset or sunrise named as such |
| Moon | Pill | Small, with the sun | — | Moon phase, rise and set (a lower-accuracy almanac, a few minutes) |
| Walking time | Measure panel, line and area sheets, Go there, point sheet | Small | `Relief.climb`, `Shapes.length` | One rule from length, climb and descent (question 3) |
| Perimeter | Area sheet, area list line | Small | `Shapes.length` of the closed outline, `formatSurface` | Nothing beyond a call |
| Hunting symbols | Drop a point (a fourth group *Hunt*), point sheet | Small | `PointSymbols`; the paste format writes symbols as numbers, new ones go at the end so older texts still read | Seven ids and their drawings on both phones |
| Blood trail | Wheel › Track, then Volume + short or Point for each mark | Nothing beyond the symbols | `TrackRecorder`, the quick point | — |
| Rings around a point | Point sheet › Rings | Small to medium | `RangeRings` | The point keeps its ring distances: one optional field in `formats/objects.md`, ignored by older versions |
| Sector | Point sheet › Sector: two bearings and a distance, set at the crosshair like the measure | Medium | `UtmProjection.destination`, the area drawing | The sector as an outline; its two bearings and distance kept on the point (same kind of optional field) |
| Back before dark | Go there and mission lines: "back at 16:10, dark at 17:02" | Small once F2 and F3 exist | Walking time, sun times | — |
| Missions | Menu › Missions (prepare); a line on the map while following, as guiding does | Large | Lines, Go there, `TrackRecorder`, profile, walking time, sun times | The mission and its legs as objects; leg-to-leg guiding |
| Bearings from two landmarks | Measure panel, a second page *From two bearings* | Medium | `UtmProjection` | The crossing of two bearing lines |
| Offline declination on iPhone | Nothing visible: bearings are magnetic at once | Medium | — | The world magnetic model in the core, also usable by Android instead of its own |
| What can be seen from a stand | Point sheet | Large | `ReliefReader`, line of sight | To be measured on the Galaxy S7 first |
| Steepness layer | Map panel, a switch like contours | Large | — | Built in `OSTIE-Maps` with the relief |

## 3. Legal and safety limits

- **The app informs, it never permits.** It shows times, distances, bearings and drawings. It never says that hunting, shooting or entering a place is allowed. The pill is named *light for hunting* with its two times, not "hunting allowed"; the user sets the offset to what their rules say. Sun times are computed at the place on the map: a rule counted at another place (in France, the département's main town) can differ by a few minutes.
- **A sector is a drawing, not a safety device.** Its sheet says so in one line. The rules of a hunt (the angle to keep from the neighbours, where not to shoot) are the organiser's and the law's; the app checks nothing.
- **No data about game, seasons, opening days, private land, territories or reserves** enters the app unless a source and its licence are named and Hugo accepts them, through the map build like any other data, with its credit in *About* (D-90).
- **Nothing leaves the phone by itself:** stands, tracks and blood trails stay on the phone; the text to paste (ADR 0006) is carried by the user only.
- **Walking time is an estimate**, said as "≈"; the moon and sun times as "about" in the guide.

## 4. Proposed order

Each block ends in something Hugo checks on a phone in airplane mode; the logic is in the core with its tests, both phones in the same block (D-88). Cheapest pure maths first.

1. **F1 — Angles and the ground at the crosshair.** The *What is shown on the map* page (readout part), degrees or mils, back bearing, slope and facing. *Check:* airplane mode, mils on: due east reads 1600 mil and its back bearing 4800 mil; slope on a known steep side matches the measure's profile there; a region with no relief shows "—".
2. **F2 — Sun and moon.** The pills row and its settings, sunrise, sunset, end of daylight, light for hunting, moon. *Check:* the times for Luxembourg on the day of the check match a printed or saved almanac within 2 minutes; the core tests compare with reference values for several places and seasons, a polar day included.
3. **F3 — Walking, plots and stands.** Walking time, perimeter, hunting symbols, rings around a point. *Check:* a high seat dropped with 100 and 200 m rings, kept after a restart; a known 6 km line with 400 m of climb reads about 2 h; a plot reads its perimeter and hectares; a blood trail as a track with *blood* and *found* points.
4. **F4 — Sector from a point** (if Hugo keeps it, question 5). *Check:* a sector drawn from a stand, kept after a restart, shown in the text to paste preview.
5. **F5, F6 — Missions** (D-76): prepare (name, route from a line, points, map on the phone or not, length, climb, walking time), then follow (track starts, guiding leg to leg, what is left, arrival, back before dark). *Check:* a mission of three legs, followed to the end in airplane mode.
6. **Later, each on Hugo's word:** bearings from two landmarks, offline declination on iPhone, what can be seen from a stand, the steepness layer, data layers (each data layer a study like P0).

Where it fits in `PLAN-phase2.md` is question 1; this study does not change the plan.

## 5. Questions for Hugo

1. **When:** F1 to F3 right after the iPhone catches up with Android (D-88), before the routing study R0; missions (F5, F6) after F3, then R0? — *Pick: yes.*
2. **Mils:** 6400 to the circle (NATO, French army)? — *Pick: yes, 6400.*
3. **Walking time rule:** the mock-up's (4 km/h plus 1 h per 600 m of climb), or the hiking clubs' rule (4 km/h on the flat, 300 m an hour up, 500 m an hour down, the longer of flat and climb plus half the shorter), which counts descent? — *Pick: the hiking clubs' rule.*
4. **Light for hunting:** a pill with sunrise − 1 h and sunset + 1 h, offset changeable, named without "allowed"? — *Pick: yes, off until chosen.*
5. **Sector from a stand (F4):** keep it, with the line "a drawing, not a safety device"? — *Pick: yes, after F3.*
6. **Rings and sector kept on the point** (a new optional field in the objects format) rather than shown only while the sheet is open? — *Pick: kept on the point.*
7. **Later list:** which, if any, to put in the plan now (two landmarks, iPhone declination, view from a stand, steepness layer, land parcels)? — *Pick: none now; the iPhone declination first when one is wanted.*
