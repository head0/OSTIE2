# Block U3 on Android: before and after

Emulator with the Galaxy S7's screen (1440 × 2560), Android 12, landscape unless named *portrait*. `before/` is the APK of `main` (14d75f5), `after/` the APK of this branch; same data (two points, a blue line, a red area), same keys and touches. `en-` is the phone in English, `fr-` in French; `day-` and `red-night-`. Me is set south-west of the crosshair (058°), so that the *Go there* banner shows a bearing under 100.

| Shot | What changed | Why |
| --- | --- | --- |
| `*-layers` | *MAP*, *WHAT I SEE* → *Map*, *What I see* | Sentence case everywhere (D-93, pick 3): capitals lose the word's outline and take more room |
| `*-maps`, `*-download` | The headings (*My own maps*, *Ready-made regions*) lose their accent edge and their capitals, and become section labels: small, bold, `muted`, as *What I see*; a path inside the tree is no longer in capitals | The accent never decorates (pick 2); one kind of heading |
| `*-all` (the older menu) | The group titles are section labels in sentence case (were white capitals) | One kind of heading |
| `*-wheel` | No accent edge under each action | Pick 2: the accent marks the chosen action only |
| `*-lines`, `day-portrait-lines` | Under the name, what it measures, named: *Surface 44.82 km²*, *Length 14 km* (was *44.82 km² · 32 km · 0 m · 357° mag*); at the right of the line, where it is from the crosshair, distance over bearing (*0 m* / *357° mag*) | Finding 7: two numbers side by side each say what they are; where it is goes to the right, as in the search |
| `*-sheet` (an area) | *Surface 44.82 km² · perimeter 32 km* (was *44.82 km² · 32 km*); title *Area 1* (was *AREA 1*) | Finding 7 |
| `*-draw` | *1 point* (was *1 points*); the measures, named, go on their own line under the count | Finding 7: never more than two values joined by a dot |
| `*-go` | Unchanged: *058° mag* already had three figures (`AngleUnit.format`, the one place) | Checked, nothing to do |
| `fr-*` | *44,82 km²*: a decimal comma in French (a distance under 10 km, *1,9 km*, is covered by `NumbersTest`, not shot) | The decimal mark of the language of the words |
| `after/en-day-rim` | Actions has a 3 dp rim in the panel's colour; here over an orange road | Finding 3: orange alone measures 1.4 to 1 against an orange road |

Every label is on one line in both languages, as before. In French the older menu cuts *Sur écran verrouillé* short, before and after (not changed by U3). The names the app gives a new line or area are English in French too (*Line 1*, *Area 1*), before and after.

Not changed by U3: icons and emoji (U5), lines on the map (U4), the iPhone.
