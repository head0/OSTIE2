# Block U2 on Android: before and after

Emulator with the Galaxy S7's screen (1440 × 2560), Android 12, landscape unless named *portrait*. `before/` is the APK of `main` (ec5a5b3), `after/` the APK of this branch; same data (two points at the crosshair, a blue line), same keys and touches (`day-`, `night-`, `red-night-`).

| Shot | What changed | Why |
| --- | --- | --- |
| `*-list` | The selected point is an inverted band over the whole width, its eye included (was a grey tint); the chosen tab *Points 2* has an accent outline and a bold label (was the same grey) | Audit 2, pick 1: a tint is gone outdoors; a state the eye finds at once |
| `*-lines` | Same, on the lines tab; the icon of the line in red night goes through `MapNight.overlay` (was under the old veil, with some green and blue) | Audit 2 and 9 |
| `*-delete` | *Delete* selected is a red band, black text; one red: `#FF5A4A` by day, `#E5503F` at night, `#FF0000` in red night (was a pale pink `#FFB4AB`) | Pick 1: the mock-up's red |
| `*-confirm` | *Cancel* selected is inverted; *Delete* is in the new red | Same |
| `*-draw` | *Add a point here* selected is inverted; *Undo* and *Done*, which cannot act yet, are whole at 35 % (were labels in `muted`, almost as bright as `ink`); the swatch *red* through `MapNight.overlay` | Audit 2: what cannot act must look it |
| `*-symbols` | The tiles are 48 dp (were 46); the chosen one has the `ink` ground (was grey) | Audit 6: whatever is touched is 48 or more |
| `*-search` | The readout is taken away while the search is open (its first letters showed at the left) | Audit 5: nothing half hidden |
| `*-wheel` | The readout is taken away while the wheel is open (*Copy position* covered it) | Audit 5 |
| `day-portrait-list` | As `day-list`, in portrait | |
| red night, every shot | Panels with no green and no blue: ink `#FF0000`, secondary `#F00000`, lines `#500000`, raised `#140000` (were `#E3251B`, `#A11C14`, `#4D0D09`, `#1C0403`) | Audit 9: the rods see green and blue far more than red |

Not changed by U2 (later blocks): capitals and wording (U3), the accent's edges under the wheel's actions (U3), icons and emoji (U5), lines on the map (U4). The symbols panel was already cut at its bottom on this screen in landscape, before and after.

## Red night, measured

Every pixel of the app's area in each red-night shot (under the status bar, left of the navigation bar: both are drawn by Android in its own grey and white, as is the keyboard of the search, left out), with `tools/design/red_night_pixels.py`:

```
before
red-night-confirm.png      (0, 96, 2392, 1440): 3214848 pixels, 182722 with green or blue, most green 37, most blue 27
red-night-delete.png       (0, 96, 2392, 1440): 3214848 pixels, 406033 with green or blue, most green 37, most blue 27
red-night-draw.png         (0, 96, 2392, 1440): 3214848 pixels, 653306 with green or blue, most green 37, most blue 27
red-night-lines.png        (0, 96, 2392, 1440): 3214848 pixels, 574859 with green or blue, most green 37, most blue 53
red-night-list.png         (0, 96, 2392, 1440): 3214848 pixels, 585660 with green or blue, most green 37, most blue 27
red-night-search.png       (0, 96, 2392, 620): 1253408 pixels, 761225 with green or blue, most green 37, most blue 27
red-night-symbols.png      (0, 96, 2392, 1440): 3214848 pixels, 47137 with green or blue, most green 37, most blue 27
red-night-wheel.png        (0, 96, 2392, 1440): 3214848 pixels, 156414 with green or blue, most green 37, most blue 27

after
red-night-confirm.png      (0, 96, 2392, 1440): 3214848 pixels, 0 with green or blue, most green 0, most blue 0
red-night-delete.png       (0, 96, 2392, 1440): 3214848 pixels, 0 with green or blue, most green 0, most blue 0
red-night-draw.png         (0, 96, 2392, 1440): 3214848 pixels, 0 with green or blue, most green 0, most blue 0
red-night-lines.png        (0, 96, 2392, 1440): 3214848 pixels, 0 with green or blue, most green 0, most blue 0
red-night-list.png         (0, 96, 2392, 1440): 3214848 pixels, 0 with green or blue, most green 0, most blue 0
red-night-search.png       (0, 96, 2392, 620): 1253408 pixels, 0 with green or blue, most green 0, most blue 0
red-night-symbols.png      (0, 96, 2392, 1440): 3214848 pixels, 0 with green or blue, most green 0, most blue 0
red-night-wheel.png        (0, 96, 2392, 1440): 3214848 pixels, 0 with green or blue, most green 0, most blue 0
```

After U2 no pixel of the app has any green or blue, map included.

## With the arrows only

`arrows/`: the menu opened with the gamepad's *Start* (`KEYCODE_BUTTON_START` over adb), then only ↓ and OK: the menu, then *All actions* (the older menu), ↓ five and ten times. The selected line stays on screen: the older menu now scrolls, so that its last line *Next map on top* comes into view when selected (on this screen it is under the panel's edge otherwise). The tour of the shots above also reached *Delete* in a point's sheet with ↓ only.
