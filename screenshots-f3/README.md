# Block F3 on Android: walking time, perimeter, rings around a point

Emulator with the Galaxy S7's screen (1440 × 2560), Android 12, in English; `l-` landscape, `p-` portrait. Only the result is shot, at half size, except the night and red night ones, at full size so that the rings can be judged.

| Shot | What changed | Why |
| --- | --- | --- |
| `l-day-point-sheet` | A point's sheet: *Walk ≈ 7 h* from me under the distance; a new line *Rings*, here *100 · 200 m* | ADR 0009, F3: walking time on a point's sheet; rings saved on the point (D-91 point 6) |
| `l-day-rings` | The high seat's rings: dashed, dark over a white casing, their distance at the top | *On the map*: told from the measure's solid red rings and the map's black paths by the dashes and the casing |
| `l-night-rings` (full size) | The same through `MapNight.overlay` | No light brighter than the night's ink |
| `l-rednight-rings` (full size) | The same in red night | Told by the dashes and the casing, not the colour (rule 3) |
| `p-day-rings` | The rings in portrait | — |
| `l-day-go-there` | *Go there*: *Walk ≈ 7 h* under the distance | ADR 0009: walking time in *Go there* |
| `l-day-measure` | The measure: *Walk ≈ 7 min* under the climb (402 m, 10 m up) | ADR 0009: walking time in the measure; 6 min flat + 2 min up / 2 = 7 min by hand |
| `l-day-line-sheet` | A line's sheet: *Walk ≈ 3 h 55* along it | ADR 0009: walking time on a line's sheet |
| `l-day-area-sheet` | An area's sheet: surface and perimeter (from U3), *Walk ≈ 9 h 05* around it | ADR 0009: perimeter and walking time on an area's sheet |

Not shot: French (the words are in `values-fr`); the list of lines, unchanged (the perimeter was tried there and cut, so it stays on the sheet).
