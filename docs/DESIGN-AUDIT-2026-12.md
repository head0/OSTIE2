# Design audit, 13/12/2026

*Asked by Hugo: where does the interface still look like what a model produces by default, and what would keep that out. Looked at: the code at `167f55e` (Android in `app/`, iPhone in `ios/`, the core), the mock-up and its screenshots, the decisions up to D-91, and some thirty screenshots (`docs/shots/`, `docs/img/`, `docs/mockup/shots/`, `screenshots-ip5` to `-ip7`). The reference written from it is [`DESIGN.md`](DESIGN.md). Numbers come from [`tools/design/colours.py`](../tools/design/colours.py).*

**Limits.** No phone in hand: emulator and simulator screenshots only, some older than the code; where a screenshot and the code disagree, the code was followed. Everything said about daylight is a model, not a measure. The distance between two colours (CIEDE2000) is made for patches side by side, not for thin lines on a map: read it as an order of size. Nothing here was decided by Hugo: the seven picks at the end are his.

## In short

The interface is sound: large targets, keys everywhere, three themes, opaque panels, plain words. It is not what people call slop. Where it still looks like a default, the cause is the same each time: a value was taken as it came (a tint, a stock colour, a habit of layout) and never looked at against what OSTIE is used for: the sun, the gloves, the red light, the map under it.

1. The two phones no longer show the same interface (finding 1).
2. One grey means three things on Android, and it disappears outdoors, as the iPhone's does (finding 2).
3. Nine of the colours drawn on the map are stock values taken as they came; several collide with the map or with each other, and the mock-up already had better answers (finding 4).
4. Red night's panels carry a little green and blue, and that little is most of what night vision gets from them (finding 9).
5. What reads as "made by a model" at first sight is small and cheap to remove: capitals, orange edges, numbers joined by dots (findings 3 and 7).

A design skill would not have caught most of this. Those written for web pages disagree with the brief on at least two points (they ask for a display font; one forbids system fonts and pure black), and none knows about a chest rig or a red light. What keeps defaults out is a page that names every value and its reason, read before a screen is touched: `DESIGN.md`.

## What holds

- Targets of 54, 56 and 68 dp almost everywhere; no slider, no drag; every action with the arrows.
- Three themes, a real night style for the map (D-77), red night with no other hue on screen.
- Opaque panels; secondary text nearly as bright as the text on Android; digits of one width.
- A crosshair that reads on any ground; NATO symbols in the standard's shapes and fills.
- Labels on one line in two languages on Android; names that say what the thing does.
- One shape to remember, the wheel, and everything acting at the crosshair.

## Findings

### 1. Two phones, two interfaces

D-70 and D-88 ask for one design. The iPhone screens were written after Android's, with no page naming the values, and each session typed its own.

| | Android | iPhone | The mock-up |
| --- | --- | --- | --- |
| Colours of the panels | 11 roles (`Theme.kt`) | 3 (`Palette`, `Position.swift`); the rest by about ten different opacities | — |
| Secondary text | `muted`: 12.3 to 1 by day | Ink at 60, 70 or 75 %: 6.3 to 9.3 | Ink |
| Sizes of text | 5: 13, 15, 16, 20, 22 | 10, from 13 to 26; a line is 18 | — |
| Corners | 6 in panels | 12 for panels, 8 inside, 12 again for the keys of a drawing | — |
| Titles of panels | Capitals | Sentence case | Capitals, spaced |
| The selected line, the chosen tab, the main button, *Delete*, a key that cannot act | See finding 2 | See finding 2 | See finding 2 |
| Map buttons | Zoom in, zoom out, My position bottom left; Menu, Search, Map, Actions in a column bottom right | No zoom buttons; Menu, Search, Maps in a row top right; My position bottom left; Actions bottom right | As Android |
| The wheel opens with | Actions, a long press on the map, Volume + held, the centre of the pad | Actions only (no long press found in `ios/OSTIE`) | A button or a long press on the map (D-71) |
| Icons | Its own set, drawn after the mock-up (17 files) | Apple's system symbols, other drawings: *Area* is a dashed square, close to Android's *Keep the map* | — |
| A bearing under 100 | *096°* in the readout and the lists, *96°* in the banners (`magnetic_bearing`) | *96°* | *096°* |
| Words | English and French | English only (known, `STATUS.md`) | Both |

Without zoom buttons the iPhone needs a gesture to zoom, against D-64 point 9.

**Fix.** The values are written once, in the core, and both phones read them (D-88: "shared logic goes into the core so that it is written once"). A core test holds the contrast floors of `DESIGN.md` and fails when a colour is typed anywhere else in `app/` or `ios/`, the way a test already fails when a field of the objects format is not documented. The iPhone then takes Android's roles, sizes, corners and places for the buttons.

### 2. One grey for three things; states that vanish outdoors

On Android the same grey (`Look.SELECTED`) shows the line the keys are on (`Line`), the chosen tab (`Tab`) and the main button of a panel (`PanelButton(primary = true)`). In `docs/shots/l1b/lines-tab-p.png` the tab *Lines 7* and the line *Line 3* are the same grey for two different reasons. The mock-up Hugo validated used three signs: the line inverted, an accent outline, an accent ground (`DESIGN.md`, *States*). The grey comes from D-59, written before the mock-up.

That grey is a 25 % tint. Outdoors a tint is the first thing to go. Model of the Galaxy S7 at its brightest (855 nits, glass reflecting 4.6 %): the ratio that is left between two colours once the glass reflects the daylight onto both.

| Day theme | Indoors | Overcast, 10,000 lx | Daylight, 20,000 lx | Direct sun, 100,000 lx |
| --- | --- | --- | --- | --- |
| Text on the panel | 51 | 5.8 | 3.5 | 1.5 |
| Secondary text, Android (`muted`) | 39 | 4.7 | 2.9 | 1.4 |
| Secondary text, iPhone (ink at 60 %) | 19 | 2.7 | 1.9 | 1.2 |
| Selected line, Android (white at 25 %) | 5.3 | 1.4 | 1.2 | 1.0 |
| Picked line, iPhone (ink at 12 %) | 2.3 | 1.1 | 1.1 | 1.0 |
| Selected line inverted, as the mock-up | 51 | 5.8 | 3.5 | 1.5 |
| A ground filled with the accent | 21 | 2.9 | 2.0 | 1.2 |
| Surface of a button against its panel | 1.8 | 1.1 | 1.0 | 1.0 |

Someone who drives OSTIE with the keys must always see which line they are on. Under an overcast sky the grey line keeps 1.4 to 1 and the iPhone's 1.1; the inverted line keeps what text keeps.

Also:
- **A key that cannot act looks like one that can** on Android: its label goes from `ink` to `muted`, 1.3 to 1 between the two (`DrawPanel.kt`, *Undo* and *Done*). `muted` is nearly `ink` on purpose (D-64: secondary text in white); it cannot also mean "not now". The iPhone dims the label to 45 %.
- **In red night the least readable text is on the line being read**: secondary text on the selected line measures 1.95 to 1 (`docs/shots/i4/red-night-symbols-l.png`, *Point 6*). Inverted, the line is black on red at 4.6.
- **Delete has three colours**: Android's `#FFB4AB` is Material 3's stock error colour for dark themes, a pale pink; the iPhone's `#E5484D` is the colour of a plain point, and falls to 2.5 to 1 in red night; the mock-up's `#FF5A4A` measures 5.8 by day.
- Yes and no are plain words on both phones where the mock-up drew a pill. Keep the words: they need no colour (rule 3).

**Fix.** The states of the mock-up on both phones: the selected line inverted; an outline for the chosen tab, which keeps its bold label because the accent is half as strong as ink outdoors; the accent for the main button; the whole button at 35 % when it cannot act; one red for *Delete*.

### 3. The accent decorates

It is on the Actions button and the chosen action of the wheel, which is its job. It is also an edge under each of the eight actions of the wheel (`Wheel.kt`, `Wheel.swift`), beside the headings of the Maps screen (`MapChooser.kt`, `MapsPanel.swift`) and on the left of the position readout. With an edge lit under each, the chosen action is one orange mark among eight. The heading with its edge and its capitals is a third kind of heading on Android, after `Section` and the group title of the older menu.

A coloured edge on one side of a box is one of the things every list of model defaults names. Here it has one honest use. On the night map the readout has no outline of its own: its panel (`#0A0C0D`) and the map's ground (`#0C1013`) are the same black, 1.03 to 1. The edge is what finds it. It is also the one signature of the *Instrument* look.

**Proposed.** The accent never decorates. The edges of the wheel and of the headings go; the edge of the readout stays, alone.

Smaller, to judge outdoors: the Actions button is the weakest thing on the day map. Orange measures 2.5 to 1 against the map's ground, 1.4 against an orange road, 1.1 against a motorway; the dark buttons beside it measure 6 to 17. A rim of 2 or 3 dp in the panel's colour would give its edge what the others have.

### 4. On the map: stock colours, and things that take each other's place

Where the colours come from: the eight drawing colours are Material Design's 2014 palette, value for value (six at shade 600, its grey 900 and grey 50 for black and white); the plain point is Radix's red 9. Each was the first reasonable value to hand. None was looked at against the map or against the others.

| Pair | Distance | Why it matters |
| --- | --- | --- |
| My track / a stream on the map | 7.0 | The same width at zoom 15 and closer (3 px), no casing on either: a track along a stream |
| Measure / the grid | 7.3 | D-58 left it for Hugo to judge. In red night both become exactly `#760000` |
| Target / an orange road | 9.2 | A disc on the road it stands on |
| Frame of *Keep the map* / a line drawn in orange | 7.5 | |
| A line drawn in blue / a stream | 4.9 | The casing is what tells them apart |
| A line drawn in black / a path | 4.8 | The map's paths have a white edge too |
| A line drawn in red / one drawn in green | 68, but 5.2 for the commonest colour blindness | About one man in twelve |

About 2 is the smallest difference seen side by side; under about 10, two thin lines apart on a busy map are easily taken for each other. In red night the track, a red line, a blue line, a plain point and a green line fall within some twenty levels of the same red: there, only shape tells. And on Android my position, the target and a plain point have one shape, a disc of the same size with the same ring: in red night nothing tells where I am from where I am going but a lighter red (`#8D0000` for me, `#C50000` for the target, about `#A00000` for a point). The iPhone gives my position the map library's heading mark.

The mock-up had the answers and they were not coded: the measure in black on a white casing, its rings dashed; tracks on a white casing, a saved one dotted, the one being recorded solid; the frame dashed; my position with a mark for where the phone points. Each gives one kind of thing a line of its own (rule 3), and the black measure leaves magenta to the grid.

The same values are typed on both sides: `MainActivity.kt` and `Tools.swift` (track, measure, target, frame), `GridOverlay.kt` and `Grid.swift`, `SymbolIcons.kt` and `Symbols.swift`, `Look.kt` and `Relief.swift` (line of sight).

**Proposed.** As the mock-up: the measure, the tracks, the frame and my position's mark. One more thing the mock-up did not draw: the target in the accent instead of a second orange, as a ring, so that it is not one more disc. All to judge on the phone, by day and in red night. The eight drawing colours stay for now: the usual set made for colour blindness (Okabe and Ito), put under the same eight names, doubles the worst pair (10.9 for 5.2) but its red drifts to orange beside the contours. That needs eyes on a phone, not a table: one line for `BACKLOG.md`.

### 5. Things half hidden

- **The search panel covers the readout**, leaving a strip of it: `docs/shots/i4/search-pad-l.png` shows *32*, *95 4*, *Fror* at its left. The panel is centred at the top (`MapScreen.kt`, up to 520 dp) and the readout stays. The same on iPhone (`MapScreen.swift`, up to 640 points; `screenshots-ip5/3-address-list.png`).
- **The wheel covers the readout** on a screen 640 dp wide: *Copy position* sits at x 183 to 263, y 74 to 138; the readout reaches x 226, y 97 (`docs/img/action-wheel.png`).

**Fix.** While the search or the wheel is open, the readout is taken away, as the map buttons already are on Android (on iPhone they stay, and show around the search panel). After *Copy position* the app says what it copied.

### 6. Targets under 48

- Android: `PanelButton` (`FormatsPanel.kt`) has no minimum height: 16 sp of text and 10 dp of padding, about 38 dp in `docs/shots/i4/search-pad-l.png` (*ABC*, ✕). It is used 21 times: the Maps screen, the symbols, the search. The tiles of the symbols are 46 dp (`SymbolPanel.kt`). The lines of the older menu, still behind *All actions*, are 44 dp in landscape and 27 in portrait (`MenuPanel.kt`; already in `BACKLOG.md`).
- iPhone: tabs of 44 points (`Things.swift`, `MapsPanel.swift`); the close of the drawing panel, 54 × 44 (`Tools.swift`).

**Fix.** One minimum, in one place, for whatever is touched.

### 7. Words and numbers

- **Numbers without names.** `docs/shots/l1b/lines-tab-p.png`: *Line 3: 3.7 km · 3.4 km · 331° mag*; *Area 2: 1.7 km² · 6.4 km · 3.9 km · 289° mag*. On iPhone: *Area 1: 2.6 ha · 662 m · 0 m* (`screenshots-ip6c/6-lines-red-night.png`). `STATUS.md` has to explain it ("the length first, then how far it is from the crosshair"). **Fix:** what the thing measures stays under its name; where it is, distance and bearing from the crosshair, goes to the right of the line, where the search results already put it.
- **Capitals.** Titles on Android, section labels on both phones, and in the mock-up with spaced letters. A word in capitals loses its outline and takes more room, which is why road signs went to lower case; and D-59 asks that a label fit on one line in French too. The iPhone's titles are in sentence case. **Proposed:** sentence case everywhere; a section label is told by being small, bold and above its lines.
- **A bearing** has three digits in the mock-up and in the readout, one to three in the banners and on iPhone.
- **French decimals.** *1.9 km* comes from the core as it is; French writes *1,9 km*, as the mock-up did. Small.

### 8. Icons and symbols

- **Two sets of icons** (finding 1). The eight drawings of the wheel are the face of the app; they should be the same on both phones and in the guide.
- **Emoji as symbols.** The eight everyday symbols are the system's emoji on a white disc. They are not the same drawing on an iPhone, a Samsung and LineageOS. In red night their colours fall to reds of the same lightness as their disc: in `docs/shots/i4/red-night-symbols-l.png` the walker can hardly be made out. The mock-up drew its symbols as one-colour signs.
- **F3 is about to add seven hunting symbols** (high seat, hide, game seen, shot, blood, found, vehicle), and ADR 0009 plans "their drawings on both phones": drawn twice, and there is no emoji for most of them.

**Proposed.** One set of one-colour drawings, kept as SVG files in the repository and used by both phones: the 17 icons, the eight everyday symbols, the seven of F3. The emoji go when F3 draws its own; one's own emoji or letters stay.

### 9. Red night's panels are not quite red

The map's reds have no green and no blue: `MapNight.red` says so and does it. The panels' reds have a little of both: ink `#E3251B`, secondary `#A11C14`, lines `#4D0D09`, as the mock-up had them. They read as red. But the point of a red light is that the cells of night vision, the rods, hardly see it, and they see green and blue very well: for the same brightness by day, 20 to 45 times better for a screen's green light than for its red one, and some hundreds of times for its blue.

An estimate, with the screen's three lights taken as bell-shaped spectra and three guesses for the red one: 70 to 85 % of what the rods get from the ink comes from its green and blue. The ink weighs 3.5 to 6.5 times more on night vision than the same red alone, and about 3 to 5 times more than pure `#FF0000`, which is also easier to read (5.3 to 1 on black, for 4.6). No screen was measured; the direction does not depend on the guesses. The first lever stays the brightness of the screen, which is the user's.

Smaller, on Android: the swatch of a colour and the icon of a line or an area in a panel still go under the old red veil, which lets about a quarter of their own colour through (`likeTheMap`, `Look.kt`). A blue one comes out at `#441F35` and a white one at `#783B3B` (`docs/shots/l1/ligne-fr-red-night-p.png`). The iPhone passes them through the core's night colours, which is right.

**Proposed.** The panels' reds with no green and no blue, as the map's: for instance ink `#F00000` (4.7 to 1), secondary `#B00000`, lines `#500000`, raised `#1C0000`. To judge at night. On the iPhone, check that a red written the usual way reaches the screen as red alone: its screen shows a wider range of colours and brings a standard red back into it with a little green and blue, so the colour may have to be given in the screen's own space (Display P3). Not checked here.

## Seven picks for Hugo

Each with the answer this audit recommends. Picks 2, 3 and 7 change something he validated on the mock-up.

1. **The selected line is inverted**, as in the mock-up, instead of the grey of D-59; the other states follow the mock-up on both phones (finding 2). *Recommended: yes.*
2. **The accent never decorates**: no edge under the actions of the wheel nor beside the headings; the edge of the readout stays (finding 3). *Recommended: yes.*
3. **Sentence case everywhere**, no capitals (finding 7). *Recommended: yes.*
4. **On the map, as the mock-up drew it**: the measure in black on white, tracks on white with the saved ones dotted, the frame dashed, a mark on my position; and the target as an accent ring (finding 4). *Recommended: yes, judged on the phone before it is kept.*
5. **One set of drawn icons and symbols for both phones**; the emoji go with F3 (finding 8). *Recommended: yes.*
6. **Every colour and size written once in the core, with a test**, `DESIGN.md` as the reference of both phones (finding 1), and this before more iPhone screens are written. *Recommended: yes.*
7. **Red night in reds with no green and no blue**, in the panels as on the map (finding 9). *Recommended: yes, judged at night before it is kept.*

## Fixes, in a proposed order

The cut into blocks is the orchestrator's. Each covers both phones (D-88).

| # | Fix | Needs | What Hugo checks |
| --- | --- | --- | --- |
| 1 | The values in the core, read by both phones; the test; the iPhone takes Android's roles, sizes and corners | Pick 6 | Nothing changes on Android. On iPhone secondary text is brighter. Change one colour in the core: both phones follow |
| 2 | States; red night's reds; targets of 48 or more; nothing half hidden; zoom buttons and Android's places for the buttons on iPhone | Picks 1, 7; findings 5, 6 | Outdoors with gloves: the selected line is found at once. At night, eyes used to the dark: the panel reads, and the dark is still there when looking up |
| 3 | Words and numbers; the edges | Picks 2, 3; finding 7 | The list of lines reads without explanation; no capitals; three digits for a bearing |
| 4 | On the map | Pick 4 | A track along a stream; a measure across the grid; the same in red night |
| 5 | Icons and symbols, with F3 or just before it | Pick 5 | The same drawings on both phones; a symbol made out in red night |

Fix 1 is the one that stops the drift: until it is done, each new iPhone screen types its own values.

## Considered and not proposed

- **White on black for the day theme.** In the model it gains about a sixth under an overcast sky (6.8 for 5.8). Small, against colours Hugo validated (D-73).
- **Light panels by day.** That was the *Plain* style, dropped by D-73; in the model, light on dark and dark on light keep the same ratio.
- **A font of our own.** Weight in the app, nothing gained in reading; both system fonts have digits of one width.
- **New values for the eight drawing colours.** See finding 4.

## Numbers

Made by `tools/design/colours.py` (standard library only): `python3 tools/design/colours.py` prints every table; with a colour (`'#1E6FD9'`) it measures that colour against the map and against what is drawn on it. Contrast is the WCAG ratio, 4.5 for text and 3 for a shape that carries a meaning. Colour blindness is simulated with the matrices of Machado, Oliveira and Fernandes (2009). What the rods get is weighed with the CIE tables of day vision (1924) and night vision (1951). The model of daylight adds to both colours the light the glass reflects, taken as spread evenly, which is rough for a glossy screen; 855 nits and 4.6 % are the figures DisplayMate published for the Galaxy S7.

| Contrast | Day | Night | Red night |
| --- | --- | --- | --- |
| Text on its panel | 15.8 | 11.3 | 4.6 |
| Secondary text on its panel | 12.3 | 6.2 | 2.7 |
| Text on the selected line | 7.0 | 7.5 | 3.3 |
| Secondary text on the selected line | 5.4 | 4.2 | 1.95 |
| *Delete*, Android | 10.5 | 8.1 | 4.6 |
| *Delete*, iPhone | 4.6 | 4.6 | 2.5 |
| The selected line against the panel, Android | 2.3 | 1.5 | 1.4 |
| The picked line against the panel, iPhone | 1.4 | 1.2 | 1.1 |
