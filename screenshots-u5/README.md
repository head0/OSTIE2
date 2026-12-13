# Block U5 on Android: one set of drawings, with the symbols of F3

Emulator with the Galaxy S7's screen (1440 × 2560), Android 12; `l-` landscape, `p-` portrait; `fr-` with the phone in French. Only the result is shot, at half size, except `l-red-night-symbols-on-the-map`, at full size so that the shapes can be judged. The 14 symbols were dropped on the map from one text to paste, shared to the app.

| Shot | What changed | Why |
| --- | --- | --- |
| `l-day-symbols-on-the-map` | The eight everyday symbols (top row and the eye) and the six of the hunt (bottom row: high seat, hide, game seen, shot fired, blood, found) are one-colour drawings on a white disc; they were the system's emoji | Finding 8: an emoji is a different drawing on each phone, and most hunting symbols have none |
| `l-night-symbols-on-the-map` | The same, dimmed by `MapNight.overlay` | No light brighter than `#D8D8D8` at night |
| `l-red-night-symbols-on-the-map` (full size) | A dark red drawing on a bright red disc; each told by its shape | Rule 3: in red night the emoji's colours fell to reds of the same lightness and the walker could hardly be made out |
| `l-day-symbols-panel` | Four groups under section labels: *Everyday*, *Hunt*, *NATO units* (*Your own* further down); up to 9 a row in landscape; the buttons stay at the bottom, only the symbols scroll | The main button was cut off in landscape (U2 report); the hunt gets a group of its own (ADR 0009) |
| `l-fr-symbols-panel-scrolled` | The NATO units and *Le tien*; the empty tile of one's own symbol says *Aa* (was ✎, drawn as an emoji) | *Never* 12: no emoji in the interface |
| `l-fr-red-night-symbols-panel` | The symbols in the panel as on the map; the dark veil laid over them is gone | The veil dated from before the map had its own night colours; on top of them it darkened the symbols twice |
| `p-day-symbols-panel` | 6 a row in portrait, every group starting its own row | Up and down keep the column (`PointSymbols.move`) |
| `l-day-wheel` | The wheel's icons and the map buttons, now made at build time from `drawings/icons/` | One set of drawings for both phones; same paths as before, so no visible change |
| `l-fr-all-actions` | *Sur verrouillage* (was *Sur écran verrouillé*, cut) | A label fits on one line in both languages |

Not shot: a point's sheet and the lists of points with the new symbols (the same drawing code); the iPhone, which comes with its own U5.
