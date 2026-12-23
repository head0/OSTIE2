# F6c: a mission in the text to paste (Android, emulator)

Emulator `emulator-5554` only, API 37, airplane mode, the Corsica map and relief near Corte, landscape (1280 × 720 px). `fixture.sh`, `reset.sh` and `a.sh` are those of `screenshots-f6a/` (a mission with a main, an alternative and a return, two points); none touches a real phone.

| File | What it shows |
| --- | --- |
| `01-start` | The fixture session: the three itineraries drawn (main solid red, alternative dashed green, return dash and dot blue) and two points |
| `02-menu`, `03-mission`, `04-mission-lines` | Menu › Missions › Mission 1, down to the new line *Send the mission*, above *Rename* |
| `05-sent` | *Send the mission* touched: *Copied · 3 messages*, the usual message screen |
| `06-empty-session-menu` | The session emptied (session file removed, app restarted): *Send everything, 0 elements* |
| `07-paste-preview` | *Paste a text*: *To add: 2 points, 3 lines, 1 mission* |
| `08-added`, `08b-closed` | *Added: 6* with *Undo*; the map with the three line styles back |
| `09-mission-back` | Menu › Missions › Mission 1: main 830 m, alternative 1.2 km, return 1.2 km, as sent |
| `10-paste-again` | The same text pasted a second time: *Nothing new: everything is already on the phone. Skipped: 6* |
