# Interface design

*Written 13/12/2026 from the code at `167f55e`, the mock-up ([`mockup/index.html`](mockup/index.html), validated by D-73 and D-74) and the decisions up to D-91. Read this page before any task that changes a screen, on either phone: it stands in for reading the mock-up's code. What was found wrong that day, and what is proposed, is in [`DESIGN-AUDIT-2026-12.md`](DESIGN-AUDIT-2026-12.md).*

**How to read it.** A rule that names a decision is decided. A value in a table is what the Android code does today; it is the reference for both phones (D-70, D-88) until a block changes it. ***Open*** marks a point the audit asks Hugo to settle: until he does, do as the table says and do not spread the pattern any further. This page changes in the same pull request as the code it describes; a rule changes only with a decision entry.

Design skills written for web pages do not know this brief: they ask for a display font, and some forbid system fonts or pure black. Where one disagrees with this page, this page holds.

## What it is

A field instrument laid on a topographic map. The map is the subject. On it: a crosshair, one readout, a few round buttons, and one wheel of eight actions around the crosshair. Panels come and go beside it.

It is read in full sun, at arm's length on a chest rig (D-56), in gloves or with a direction pad (D-64), or in the dark by eyes used to the dark (D-74). It is used by someone who has never seen it (manifesto, 1).

So it is blunt where an app made for a sofa is subtle. Nothing is there to look good. The wheel is the one shape people remember; everything else stays quiet.

## Rules

Each has its reason. A screen that breaks one is not finished.

**1. The map is the subject.**
- Every action acts at the crosshair (D-71). A panel narrows the map instead of covering its middle, so the crosshair stays at the centre of what is seen (block I3).
- Panels are opaque (D-64, the mock-up): a page of text stays readable over a photo in the sun.
- The interface takes no colour the map already uses for something else, and what is drawn on the map is set off from it (*On the map*).
- Nothing is half hidden behind something else. A control that a panel or the wheel would cover is taken away while it is open. Since block U2 the readout is taken away while the search or the wheel is open (audit 5); on iPhone the banners, the pills and the map buttons with it.

**2. Blunt, not subtle.**
- A difference that matters is shown by size, weight, a word, a mark (✓, ›) or by swapping ink and ground. Never by a tint, a hairline or a fainter grey alone. In the audit's model of the Galaxy S7 at its brightest under an overcast sky, a 25 % tint keeps about 1.4 to 1 against its ground, where text keeps 5.8.
- Secondary text is smaller, not fainter (D-64, the mock-up).
- Two sizes of text in a panel (D-59); two weights in the whole app.
- Nothing moves for the sake of moving (D-18).

**3. Never colour alone.** Red night turns every colour into one red (D-74, `MapNight`), and about one man in twelve does not tell red from green. Each kind of thing is also told by its shape, its line, its casing or a word. Yes and no are words.

**4. Buttons over fingers** (manifesto, 5).
- Every action can be done with the arrows, OK and Back (D-44, D-64, F-05). The volume keys exist on Android only, so what they do is also on screen (D-70).
- Whatever is touched is at least 48 dp wide and high; a line is 54, a map button 56, the Actions button 68 (D-64 point 9, the mock-up).
- No slider, no drag, no small target, no fine gesture (D-64 point 9). A pinch is never required: the map has zoom buttons (the mock-up).
- A label fits on one line, in English and in French, in landscape and in portrait (D-59). Landscape first.

**5. One design, two phones** (D-70, D-88). Same layout, same words, same icons, same colours and sizes. A phone keeps only its safe areas, its back gesture and its font. A value is written once and named on this page. The icons and symbols are the drawings of `drawings/` on both (U5, see *Icons*). The iPhone's colours, sizes and corners are the core's since block U1; its zoom buttons, the places of its map buttons and its states are Android's since U2.* Both phones speak French or English, after the phone: the iPhone keeps Android's keys and words (`ios/OSTIE/*.lproj`, checked by `IphoneWordsTest`).

**6. Plain words** (manifesto, 1).
- A name says what the thing does: *Keep the map*, *Go there*. The same thing has the same name on every screen and on both phones.
- A number always has its unit. Two numbers side by side each say what they are (*Surface 1.7 km² · perimeter 6.4 km*). A bearing has three digits (*096° mag*; mils keep four), written in one place, the core's `AngleUnit.format`.
- A decimal is written as the phone's language writes it: *1.9 km* in English, *1,9 km* in French (the core's `Numbers`, set by each phone from the language of its words). Text that is read back (the text to paste, coordinates, the short reference) keeps its point.
- Sentence case everywhere: titles, section labels, headings, in both languages (D-93, pick 3). No capitals, no spaced letters.

**7. One accent, for what is active** (the mock-up): the Actions button, the action chosen on the wheel, the main button of a panel, the chosen tab, the frame of what will be kept. It never decorates (D-93, pick 2): the edge of the position readout is its one edge, because on the night map the readout's panel and the map's ground are the same black. `OneLookTest` (on iPhone, `IphoneOneLookTest` in the core) lists every file that draws with it, and why. Actions has a 3 dp rim in the panel's colour, so that its orange keeps an edge over an orange road (`Size.ACTIONS_RIM`).

## Colours of the panels

`core/…/design/Design.kt` (`Design.day`, `night`, `redNight`), mapped to Compose by `Theme.kt`. Day is the default. Night is darker, with dimmer inks, so that the screen does not glare. In red night every light on the screen is red (D-74, D-90): since block U2 the reds of this table have no green and no blue at all, like those of the map (audit 9). Secondary text there is smaller, not fainter (rule 2). On iPhone a colour with no green and no blue is given to the screen in Display P3 (`Look.swift`, and the map's layer in `Grid.swift`): written as sRGB, a P3 screen would light some green and blue for it.

| Role | For | Day | Night | Red night |
| --- | --- | --- | --- | --- |
| `panel` | Panels, the readout, map buttons | `#14181B` | `#0A0C0D` | `#000000` |
| `raised` | Buttons, tabs and fields inside a panel | `#232A2F` | `#15191C` | `#140000` |
| `ink` | Text and icons; the ground of the selected line | `#F4F1E8` | `#C9C4B6` | `#FF0000` |
| `muted` | Secondary text, section labels | `#DAD6CC` | `#959184` | `#F00000` |
| `line` | The rule between two lines of a list | `#374047` | `#272D32` | `#500000` |
| `accent` | What is active (rule 7); the main button; the outline of the chosen tab | `#FF7A1A` | `#C8600E` | `#FF0000` |
| `accentInk` | Text and icon on the accent | `#14181B` | `#0A0C0D` | `#000000` |
| `error` | *Delete* and messages of failure: one red | `#FF5A4A` | `#E5503F` | `#FF0000` |

`Palette` has two more fields that are not roles: `button`, the same value as `panel`, and `mapFilter`, which tells the crosshair it is night. A point symbol shown in a panel is drawn as on the map, in the theme's colours, with no veil on top (U5). The swatch of a drawing and the icon of a line or an area go through `MapNight.overlay`, like the map (U2). A button that cannot act is drawn whole at 35 % (`Design.DISABLED_ALPHA`).

Fixed, outside the themes: the veil under the wheel (black at 73 %), the ring around an action of the wheel (ink at 33 %), the ground of the terrain profile (ink at 40 %), and its line of sight (`#7CFC9A` clear, `#FFD166` blocked; ink and muted in red night).

Text on its panel measures 15.8 to 1 by day, 11.3 at night and 5.25 in red night, where pure red on black cannot go above 5.25 (secondary `#F00000`: 4.7). Floors for a new colour: text on its ground at 4.5 to 1 or more, in every theme; a shape that carries a meaning at 3. It comes with its three values and its measure (`tools/design/colours.py`). `DesignTest` in the core holds these floors for every theme: `ink`, `muted` and `error` on `panel` and on `raised`; `panel` on `ink` (the selected line) and on `error`; `accentInk` on `accent`; `accent` against `raised` (the outline of the chosen tab). Since block U2 it lists no exception: the night accent went from `#B9590C` to `#C8600E` so that `accentInk` holds 4.5 on it.

## Type

The system font of each phone (D-71: the plain font reads better): nothing is shipped for the interface. The map's own labels and the grid numbers are in Noto Sans (D-25). Sizes are in sp on Android, so they follow the phone's text size, and in points on iPhone.

| Role (`TextSize`, read through `Look.kt`) | Size | Weight | Where |
| --- | --- | --- | --- |
| `BIG` | 20 | Bold | The position, first line of the readout |
| `FIGURE` | 22 | Bold | The main figure of a banner: a bearing, a distance |
| `READOUT` | 15 | Regular | The other lines of a banner |
| `TITLE` | 20 | Bold | The title of a panel (see *Parts*) |
| `LINE` | 16 | Regular; bold for buttons and values | Lines, buttons, fields |
| `SMALL` | 13 | Regular; bold for labels | Text under a label, section labels, labels of the wheel, the lower lines of the readout |

Digits keep one width, so that a changing figure does not shift (D-76): `tnum` on Android, `monospacedDigit()` on iPhone. Never a monospace font (tried, dropped at Hugo's first look, D-71).

## Shape and size

| Shape | For |
| --- | --- |
| Circle, 56 dp; 68 dp for Actions | Buttons that float on the map; icon 26 dp, 34 dp for Actions; shadow |
| 16 dp corners, 80 × 64 dp | An action of the wheel; icon 26 dp over a label on two lines at most; shadow |
| 6 dp corners | Panels and everything inside them: buttons, tabs, fields, the selected line |
| 4 dp on the side of its edge, 12 dp on the other | The position readout only |

Heights: line 54; header 52, with back and close 52 square; whatever is touched 48 or more, from one value (`Size.BUTTON`, `touchable()` on Android; audit 6, settled in U2); the keys of a drawing 54, its main key 64; a key of the digit pad 56; the eye of a list 60 wide. Margins: 8 between and around what floats on the map; 14 inside a panel. A side panel is 360 wide in landscape; in portrait a panel rises from the bottom and takes at most 72 % of the height. A shadow only under what floats on the map; none inside a panel.

## States

What the mock-up shows (D-64's proposals, kept by D-74, settled by D-93), and what each phone does today. Both phones do the mock-up since block U2 (audit 2).

| State | The mock-up | Android today | iPhone today |
| --- | --- | --- | --- |
| The line the keys are on (in a list with buttons under it, the line last touched) | Inverted over its whole width: `ink` ground, `panel` text | As the mock-up; on *Delete*, `error` ground | As Android (it has no keys: the line last touched) |
| The value chosen in a set (a tab, a view, a theme) | An accent outline of 3 px | ✓ at the right of a line; for a tab, an accent outline of 3 dp, label in bold | As Android |
| On or off | A pill with the word, filled with the accent for *yes* | The word at the right, in bold | The word at the right, in bold |
| The main button of a panel | `accent` ground, `accentInk` text | As the mock-up | As the mock-up |
| Cannot act now | The whole button at 35 % | As the mock-up | As the mock-up |
| Destroys something | Label in red (`#FF5A4A`), and a question first (*Delete for good?*) | Label in `error` (`#FF5A4A` by day), and the question | Label in `error`, and the question |
| Hidden on the map (the eye of a list) | The eye at 35 % | The eye at 35 % | The eye at 35 % |

Three kinds of lines are told apart at a glance (D-64): an action has nothing at its right, a switch has its word, a line that opens a screen has ›.

## On the map

What the map already uses, by day (`assets/map/style.json`, `contours-layers.json`): dark grey for paths (`#4A4A4A`, dashed, 0.6 to 1.6 px), near black for railways, mid grey for buildings (`#8A8A8A` to `#A8A8A8`); one blue for all water, rivers, streams, lakes and the sea alike (`#7CBCEB`, lakes edged `#5AA5DC`); green for woods; brown for contours; yellow, orange and salmon for roads; a greyed purple for boundaries; the relief shading at 0.75 (0.55 at night). At night the same in darker values (`night.json`, D-77). Hugo's remarks of 13/12/2026 set the paths, the water, the buildings and the shading as they are now. Around the map: the phone's status and navigation bars take the panels' colour in each theme, and the map's compass (shown once the map is turned; a touch turns it back to north) is drawn in the theme's colours: panel ground, `ink` north half, `muted` south half. A drawn area shows its name inside it, in its colour on its casing.

What OSTIE draws over it today: the values are in `MapColours` (`core/…/design/Design.kt`), drawn on Android by `MainActivity.kt`, `GridOverlay.kt`, `MapLayers.kt`, `SymbolIcons.kt`; the iPhone reads the same ones in `ios/OSTIE/Tools.swift`, `Position.swift`, `Grid.swift` and `Symbols.swift`. Widths are in the map library's pixels, which follow the screen's density:

| Thing | Colour | Drawn as |
| --- | --- | --- |
| Crosshair | Black on white; on the theme's ink at night | 32 dp across: four arms around an empty centre, a black line of 1.5 dp over a light one of 4 dp |
| MGRS grid | `#C2006B` | Lines 1.2 px at 65 %, finer ones 0.8 px at 50 %; numbers 14 px with a white halo, kept clear of the panels (D-58) |
| My position | `#1E6FD9` | Disc of radius 7, white ring, in a halo of radius 14 at 25 %; while the compass runs, a wedge where the phone points, turned to true north: its tip 28 dp above the centre, its base 11 dp above, 20 dp wide (U4; the iPhone's `Me` draws the same wedge) |
| My track | `#1E6FD9` | Line 3 px on a white casing of 6 px; the one being recorded solid, a saved one dotted (U4, as the mock-up) |
| Measure | `#141414` | Line 2.5 px on a white casing of 5.5 px (U4, as the mock-up): black leaves magenta to the grid; in red night `#460000` against the grid's `#760000` |
| Rings of the measure | `#141414` | Dashed 1.5 px, 10 on, 4 off, on a white casing of 4 px; no numbers. Told from a point's rings by dashes three times as long and no numbers, from the map's paths by dashes twice as long (U4) |
| Target of *Go there* | `#FF7A1A`, the accent | A ring: radius 10, 3 px, on a white casing of 6 px, nothing inside (U4): no longer a second orange disc. In red night my position, the target and a plain point differ by shape: disc with halo and wedge, ring, small disc |
| Frame of *Keep the map* | `#FF7A1A` | Line 3 px, dashed 3 on, 2 off (U4, as the mock-up) |
| A line or an area | One of eight (`MapColours.DRAWING`): red `#E53935`, orange `#FB8C00`, yellow `#FDD835`, green `#43A047`, blue `#1E88E5`, purple `#8E24AA`, black `#212121`, white `#FAFAFA` | Line 3 px over a casing of 6 px at 50 %, white under black, blue and purple, black under the others; an area filled at 18 % |
| A plain point | `#E5484D` | Disc of radius 7, white ring |
| A symbol of the app (eight everyday, six of the hunt) | Its drawing in `#222222`, one colour | On a white disc of 36 dp with a ring in `#222222`; the drawing 20 dp across; all three through `MapNight.overlay`, so in red night a dark red drawing on a bright red disc, told by its shape (rule 3, U5) |
| Sector from a point (F4, D-98) | `#B3261E` over a white casing | A closed wedge from the point: outline 2.5 px on a white casing of 5.5 px; inside, diagonal lines 1 px on a white casing of 3 px, 14 px apart, so the houses and paths inside stay seen; under the points; all through `MapNight.overlay`. Told from the measure (one open line), from the rings (dashed circles with numbers) and from a drawn area (an even see-through fill) by its shape and its hatching, also in red night, where it is `#7E0000` near the grid's `#760000` (rule 3). While it is set: the line from the point to the crosshair, then the wedge to the crosshair; the point's saved sector gives way to it |
| Rings around a point (F3) | `#222222` over a white casing | Dashed line 1.5 px (3 on, 2 off) over a white line of 4 px, under the points; its distance (*100 m*) at its top, 13 px with a white halo; all through `MapNight.overlay`. Told from the measure's rings by the dashes, the casing and the colour (rule 3) |
| One's own symbol | Letters or an emoji in `#222222` | On the same disc; the user's own, so the one place an emoji may be drawn |
| A NATO unit | The standard's fills: friend `#80E0FF`, hostile `#FF8080`, neutral `#AAFFAA`, unknown `#FFFF80` | The standard's frames, black line of 2 dp (D-14) |

Rules for whatever is added:
- It takes a hue the map does not use for a line of the same width, or it carries a casing; and it differs from the other things of this table by more than its colour (rule 3).
- At night no light is brighter than `#D8D8D8`; in red night it becomes the red of its own lightness. Both come from `MapNight.overlay` in the core: never a second table.
- A photo cannot be recoloured: it keeps a veil at night (black at 55 %) and in red night (`#4A0000` at 80 %).

## Parts

Use these. A new kind of line, button or heading is a change to this page first.

- **Layers**, from the bottom: the map; what is drawn on it; the crosshair; the readout, the banners and the map buttons; one panel at most; the wheel on its veil.
- **Readout.** Top left, 8 from the edges, 48 high or more. The position in the chosen format, then the short reference and the altitude, then the distance and bearing from me. Touching it opens the position formats. Taken away while the search or the wheel is open, never left half hidden (audit 5). Its 4 dp accent edge is the one mark of that kind in the app.
- **Banner.** One per running activity (guiding, measure), under the readout, side by side; `FIGURE` then `READOUT`. Taken away while a panel is open (D-76).
- **Map buttons.** Bottom left: zoom in, zoom out, My position (a row in landscape, a column in portrait). Bottom right, in a column: Menu, Search, Map, then Actions, with a 3 dp rim in the panel's colour. While a gamepad is connected, each carries the letter of its button (D-59). On iPhone they are taken away while a panel, the search or the wheel is open, or a line is drawn.
- **Short menu.** Behind Menu: *My points and tracks*, *Stand*, *Send or paste*, *My maps*, *Settings*, *All actions*. In landscape its six lines show without scrolling on the smallest screen, the Galaxy S7's 360 dp less its 24 dp status bar (Hugo, 14/12/2026): header and lines at the touch minimum, 48 (`Size.SHORT_MENU_HEADER`, `SHORT_MENU_LINE`), and no gap above or below the panel (`SHORT_MENU_GAP` 0), so 48 + 6 × 48 = 336 (`SMALLEST_LANDSCAPE`). Nothing is left to spare: a seventh line would scroll again, and goes elsewhere rather than under 48. In portrait it keeps the 52 header and 54 lines of *Panel*. *Stand* (Hugo, 14/12/2026, "on le changera plus tard": its words live in the strings `hunt_point` alone) drops a point at the crosshair with the hunt's *hide* symbol and opens its sheet with **Rings** and **Sector** first; the same line is in *All actions* under *Points and measures*. It is the way to the hunting tools, which were only inside a point's sheet.
- **Wheel.** Eight actions, clockwise from the top: Point, Go there, Measure, Line, Keep the map, Area, Track, Copy position (D-71, D-74). Opened by Actions, a long press on the map, a long press on Volume + or the centre of the pad. An arrow selects the action on its side. Spread a little wider than high. An action already running says how to stop it. The chosen action is filled with the accent; the others have no accent mark (audit 3).
- **Panel.** Header (back ‹, title, close ✕), then lines; buttons that act on the selected line sit under the list, outside the scroll. The four parts below are the same on both phones and in every panel (from Hugo's iPhone, 13/12/2026: it was not clear what was a category and what a line, nor that a panel went on below).
  - **Title.** `TITLE`, bold, as prominent as ‹ and ✕ beside it and centred on them. A long one takes two lines rather than shrink or be cut.
  - **Section header.** A label that cannot be touched: `SMALL`, bold, `muted`, sentence case, set 8 from the edge (`Size.SECTION_INSET`) where a line's words are at 14. Above it a rule in `line`, 1 thick, with 14 over the rule and 8 under it; 2 between the label and its first line. **No rule above the first header** of a panel.
  - **Group title** (D-101). *All actions* alone is made of blocks side by side, each with its own background, where a section header did not stand out from the lines (Hugo, 14/12/2026: "on fait pas la distinction"). There each block opens with a group title: `TITLE`, bold, `ink`, 10 from the top of the block (`Size.GROUP_TITLE_ABOVE`), set in like a section header; 8 under the words (`GROUP_TITLE_BELOW`) a rule in `muted` 2 thick (`GROUP_RULE`) across the block, right over its first line. It differs from a line by three things at once: size, weight and the rule, so that it holds in red night, where ink and muted are nearly one red (rule 2). Not touched, never selected; the lines under it keep their 48 or more.
  - **Line.** As below; 54 high, never under 48. A line that opens a panel keeps its ›, a choice its ✓.
  - **Scroll hint.** When the content is longer than the panel, a bar 4 wide in `muted` at the right edge, its length the share that is seen and at least 24 (`Size.SCROLL_BAR`, `SCROLL_BAR_MIN`). It stays as long as there is more to see, not only while a finger moves. No fade: no gradient (*Never* 9).
- **Line.** Label; under it at most one line of secondary text; at its right a value in bold, a word, ✓ or ›. No rule under it: in a list the one rule is the one above a section header. In a list of things on the map, what the thing measures is under its name, each value named (*Length 3.7 km*); where it is, distance and bearing from the crosshair, is at its right (*3.9 km · 289° mag*), as in the search results.
- **Section label.** The section header of *Panel*. It is not a line: never selected, does nothing. It is the one kind of heading inside a panel, but for the group titles of *All actions* (above): the headings of the Maps screen are section labels too (`Section`).
- **Tabs.** A row of two or three. The tab of a list says how many it holds (*Points 9*).
- **Step buttons.** − and + instead of a slider, in fixed steps (see-through: 10 %).
- **Digit pad.** Ten digits, dot, space, rub out, for a reference typed with gloves; *ABC* brings the phone's keyboard back.
- **Icons and symbols** (U5, audit 8). One set of one-colour drawings for both phones, kept once in `drawings/` as SVG: the 17 icons of the interface (`icons/ic_*.svg`, after the mock-up) and the 14 symbols of the app (`symbols/sym_*.svg`: the eight everyday ones and six of the hunt; the hunt's vehicle is the everyday one). Drawn on a 24 grid, lines of 2 with round ends, `path` elements only, in black; a filled part says `fill="#000"`. Android makes its drawables from them at each build (task `drawables` in `app/build.gradle.kts`, white, tinted in code); `DrawingsTest` checks that each symbol of the core has its drawing and that the files keep these rules. The symbols panel shows them in four groups under section labels: *Everyday*, *Hunt*, *NATO units*, *Your own*. The iPhone takes the folder itself into its bundle and draws the same files at run time (`ios/OSTIE/Drawings.swift`; the core's `Drawing.parse` reads the SVG, and `EveryDrawingReadsTest` reads every file of the folder with it). No system symbol is left in `ios/OSTIE` (`IphoneOneLookTest`); the marks written as text (‹ ✕ › ✓) are characters of the font.

## Never

Each of these is what a model, or a designer in a hurry, does by default. Here is why not in OSTIE.

1. A state shown by a tint alone: gone outdoors (rule 2).
2. Fainter text for "less important": smaller instead (rule 2).
3. A colour typed in a screen's file. A colour is a role in the tables of this page.
4. A colour taken from a stock palette by habit. It has not been looked at against the map.
5. The accent as decoration: an edge, an underline, a stripe, a dot (rule 7).
6. More than two values joined by a middle dot; two values in the same unit with no word to tell them apart (rule 6).
7. A whole label in capitals, or letters spaced out (rule 6).
8. A monospace font, a font shipped for the interface, a third weight, a new size (*Type*).
9. Gradients, glows, blur, glass, see-through panels, a shadow as the only separation: decoration indoors, nothing outdoors (rules 1 and 2).
10. Animation for its own sake (D-18).
11. A panel made of cards inside cards: a panel is one surface, its lines separated by a rule.
12. An emoji as part of the interface: a button, a label, a state, a symbol of the app. The user's own symbol may be one: it is theirs.
13. A control half hidden behind another (rule 1).
14. A slider, a drag, a swipe as the only way (rule 4).
15. "Tactical" dress: neon green on black, stencil letters, cut corners, brackets around figures, scan lines. OSTIE is for people, not operators (manifesto, 1); its character comes from the map and from the conditions it is read in, not from a costume.

## Before a screen is called done

1. Seen in landscape, then portrait; in day, night and red night; at the Galaxy S7's size and on the iPhone. Screenshots in the pull request, as today.
2. Done with the arrows, OK and Back only; the selected line never leaves the screen.
3. Nothing touched is under 48; nothing is half hidden; every label is on one line in both languages.
4. No state depends on a tint: an opacity on a ground that carries a meaning is a finding.
5. Red night: nothing on screen that is not red; on the map, no green and no blue at all.
6. No colour, size or corner that is not in the tables above; the same values on the other phone.
7. Every number has its unit; the words are those the other screens use.

## Where the values live

| What | Android | iPhone | Shared |
| --- | --- | --- | --- |
| Colours of the panels | Read from the core by `Theme.kt`, then `Look.kt` | `Position.swift` (`Palette`, the roles read from the core) | `core/…/design/Design.kt`: `Design.day`, `night`, `redNight`, and the fixed values (`VEIL`, `SIGHT_CLEAR`…) |
| Sizes of text, corners, heights, margins | Read from the core by `Look.kt` and the screens | Read from the core by `Look.swift` and the views | `Design.kt`: `TextSize`, `Size` |
| Colours and widths on the map | Read from the core by `MainActivity.kt`, `GridOverlay.kt`, `MapLayers.kt`, `SymbolIcons.kt` | Read from the core by `Tools.swift`, `Position.swift`, `Grid.swift`, `Symbols.swift`; the eight drawing colours through `colourHex` | `Design.kt`: `MapColours`; `colourHex` (`core/…/app/Drawn.kt`) reads `MapColours.DRAWING` |
| Night and red night | — | — | `core/…/map/MapNight.kt`, `assets/map/night.json` |
| The map's own style | — | — | `assets/map/style.json`, `contours-layers.json`, `core/…/map/MapStyle.kt` |
| Icons and point symbols | Made at build time from `drawings/` (`app/build.gradle.kts`); the symbols drawn by `SymbolIcons.kt` | The same files, read from the bundle by `Drawings.swift`; the symbols drawn by `Symbols.swift` | `drawings/icons/*.svg`, `drawings/symbols/*.svg`; the symbols, their groups and order in `core/…/PointSymbols.kt` |
| Words | `res/values/strings.xml`, `values-fr/` | `ios/OSTIE/en.lproj`, `fr.lproj`, with Android's keys and words (`IphoneWordsTest`) | — |

Since block U1 (fix 1 of the audit, D-93) every colour of both phones, and every size this page names, is in `Design.kt` (spacings it does not name, such as 4, 10 or 12 between parts, stay in the screens), and `ColoursOnlyInTheCoreTest` (core, `jvmTest`) fails on a colour typed in `app/src/main` or `ios/OSTIE`: a hex colour, `Color(0x…)`, `Color.rgb(…)`, `Color(red:…)` or a named colour. Its allow-list is empty since U5: Android's drawn icons are made from `drawings/` at build time, outside the folders it reads. On the iPhone, red night lays a filter that keeps only red over the system's own sheets. The test does not see a text size or a corner typed in a view.
