# Block U3 on iPhone: after

iPhone 16e simulator, landscape, at half size. The `before` state is [`../screenshots-u2-iphone/after/`](../screenshots-u2-iphone/after/). Android is the model ([`../screenshots-u3/`](../screenshots-u3/README.md)).

| Shot | What changed | Why |
| --- | --- | --- |
| `day-lines`, `red-night-lines`, `day-points` | What a line or area measures is under its name, named (*Length 1.3 km*, *Surface 21.2 ha*); distance over bearing at the right. Was *21.2 ha · 1.9 km · 0 m · 010° mag* under the name | Audit 7: two numbers side by side each say what they are |
| `day-sheet` | *Surface 21.2 ha · perimeter 1.9 km* (was the two values unnamed) | Audit 7 |
| `day-draw` | *4 points*, then the named measures on their own line; the length is the core's `formatLength`, as on Android, cut down rather than rounded (hence 1.8 km while drawing, 1.9 km on the sheet) | Audit 7: never more than two values joined by a dot |
| `day-wheel`, `red-night-wheel` | No accent edge under each action | D-93, pick 2 |
| `day-map`, `red-night-map` | Actions has a 3 point rim in the panel's colour | Audit 3 |
| `day-maps`, `day-download` | The headings have no accent edge and no capitals: section labels | D-93, picks 2 and 3 |
| `day-shown` | The section label is in sentence case | D-93, pick 3 |

**Red night:** `tools/design/red_night_pixels.py` on the three full-size originals: 0 pixels with green or blue. The committed copies are half size.

**Decimals:** a point, because the words are English (see `docs/STATUS.md`).
