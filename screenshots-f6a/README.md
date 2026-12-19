# F6a: following a mission (Android, emulator)

Emulator `emulator-5554` only, API 37, airplane mode, the Corsica map and relief of release `maps-20261215-1401` of `OSTIE-Maps` near Corte, positions by `adb emu geo fix`. Landscape is 1280 × 720 px, portrait 720 × 1280.

| File | What it shows |
| --- | --- |
| `01-mission-start-landscape` | The mission with *Start* live (main 830 m, alternative, return) |
| `02-following-banner-landscape` | Just started: kind and bearing, next point, what is left, back and dark, latest time to turn back (the line wraps in this build; shortened since) |
| `04-off-the-way-landscape` | 199 m from the way: red banner, arrow to its nearest point, dashed red line |
| `05-tucked-landscape` | The banner tucked: only the small arrow is left, at the edge |
| `06-mission-panel-landscape`, `07-switch-to-return-panel-landscape` | The panel while following: which way (✓), distance of each, turn back, end |
| `08-return-off-the-way-landscape` | After switching to the return, 329 m from it: the return drawn thicker, the guide to it |
| `09-arrived-landscape`, `10-end-mission-line-landscape`, `11-mission-done-landscape` | The end of the itinerary, the line *End the mission*, the summary |
| `12-turned-back-landscape` | After *Turn back* (title wrapped in this build; shortened since) |
| `13-after-screen-off-landscape` | Screen off, five fixes sent, screen on: the banner is right |
| `14-after-process-killed-landscape` | `kill -9` of the process: the app opens on the same mission, same direction |
| `23` | After `kill -9`: the times are back within 10 s |
| `24` | Banner tucked while off the way: the tab is red |
| `15` to `19` | Portrait: off the way, banner, tucked, the panel, the end |
| `20` to `22` | French |

`fixture.sh` writes the session (a mission and two points at 42.30 N 9.15 E) for the phone's author; `reset.sh` puts it on the emulator and starts the app; `route.sh` walks north-east (`SLEEP=0.3` for a fast walk); `a.sh` taps, takes screenshots and sends a position. None touches a real phone.
