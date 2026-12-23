# F6c on the iPhone: a mission in the text to paste

Simulator iPhone 16e, landscape, English, Debug build. The demo mission is the one of `-tool mission` (F5b).
Launch arguments used here are simulator helpers: `-exchange paste -pasteText <text>` and `-pasteDo add|undo|mission`.

1. `01`: *Send the mission* touched: *Copied · 3 messages*, the first message below.
2. `02`: the session emptied, the text pasted: *To add: 3 points, 3 lines, 1 mission*.
3. `03`: *Add* done, the mission opened: Mission 1 with Main 2.0 km, Alternative 1.7 km, Return 794 m, as sent.
4. `04`: the same text pasted again: *Nothing new*, 7 skipped.
5. `05`: *Add* then *Undo*: the session is empty again.
6. `06`, `07`: the text of `tools/paste/vectors.json` → `mission` → `pieces` (written by the Android side) pasted on the iPhone: the preview, then Mission 1 with its three itineraries (Main 283 m, Alternative 391 m, Return 281 m).
