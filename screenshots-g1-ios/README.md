# G1 on the iPhone: the screen that explains the app

Simulator iPhone 16e, Debug build. Pictures 01 and 03 to 08 come from `tools/ios-tap-probe/ExplainTests.swift.txt` (UI test).
The simulator already had a map, so the test passes `-explain YES` (shows the screen as at a first start) and `-explainOffer YES`
(opens the first-map list even though a map is installed, as the code does when none is).

1. `01` first start, landscape, English: the screen opens by itself; *Got it* stays under the scroll.
2. `02` scrolled to its end (`-explainEnd YES`): the last section (*Licences*, the iPhone's own title) and *Got it* still in sight.
3. `03` *Got it*: the first-map list (*Maps › Download*) is offered.
4. `04` a second start: the map, no explanation.
5. `05`, `06` Settings: *How OSTIE works* is its last line; it opens the screen; back returns to Settings (checked by the test).
6. `07`, `08` first start in French, portrait, at the top and scrolled to the end: *Compris* in sight.
7. `09`, `10` the bare map screen, landscape and portrait: readout top left (the short form only in landscape), zoom in, zoom out and My position bottom left, compass top right.
