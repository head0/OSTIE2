# U2 on iPhone: before and after

iPhone 16e simulator, landscape unless named *portrait*. `before/` is `main` at `11cf780` (the core's new colours already in it), `after/` is this block. Same launch arguments for both; `*-maps` is only in `after/`.

| Shot | What changed | Why |
| --- | --- | --- |
| `*-map`, `day-portrait-map` | Zoom in, zoom out and My position bottom left (a row, a column in portrait); Menu, Search, Maps, Actions in a column bottom right; the pills of the sun and moon stay top right, left of that column, and are 48 high | Audit 1: Android's places; audit 6: 48 |
| `*-list` | The line last touched is inverted over its whole width (was `ink` at 12 %) | Audit 2: a tint is gone outdoors |
| `*-tabs`, `*-maps` | The chosen tab has an accent outline and a bold label (was an accent ground) | Audit 2: as the mock-up and Android |
| `*-draw` | *Add a point here*, the main button, on the accent; *Undo* and *Done*, which cannot act yet, whole at 35 % | Audit 2 |
| `*-delete`, `*-maps` | *Delete* has the red label, never the accent ground (the confirmations, the Maps screen, the symbols) | One red for what destroys |
| `*-symbols` | The chosen tile has the `ink` ground (was `ink` at 20 %) | Audit 2 |
| `*-search`, `*-wheel` | Readout, banners, pills and map buttons are taken away | Audit 5: nothing half hidden |
| any panel open | The map buttons are taken away (My position stayed, bottom left) | As Android |
| red night | A red with no green and no blue is given to the screen as Display P3 red; the map's layer likewise | Audit 9 |

## Red night, measured

Every pixel of each red-night shot, with `python3 -I tools/design/red_night_pixels.py <folder>`: **0 pixels with any green or blue**, in `before/` (8 shots) and in `after/` (9 shots). `before/` is already at 0 because `main` had the core's new reds; the screenshots of U1 had green up to 37.

**What this proves, and what it does not.** A simulator screenshot is saved as sRGB. It proves that no pixel OSTIE draws asks for green or blue in sRGB terms. It cannot prove that the iPhone's screen lights its red subpixels alone: an sRGB red and the screen's own (Display P3) red both come out as 255, 0, 0 in the file, and on a P3 screen the first one lights a little green and blue. The code asks for the P3 red; whether the screen obeys can only be checked on the real iPhone. Not covered either: the system's keyboard, file picker, share sheet and home indicator.
