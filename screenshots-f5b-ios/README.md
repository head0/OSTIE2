# F5b, iPhone simulator (19/12/2026)

iPhone 16e simulator, Luxembourg relief and maps. Each screen is a run of its own from an empty session, opened by launch arguments
(`-tool mission -missionPanel open|list|way|before|add|draw|none`: a mission with a main of six points, a return of three, an alternative and
three points on the way, leaving tomorrow at 08:00). The mission made *by touch* (a main and a return drawn at the crosshair, *Before you go*, a restart) is
the UI test `tools/ios-tap-probe/MissionTests.swift.txt`, `testDrawMainAndReturn`.

- 01, 02: the short menu, *Missions* first; its six lines fit in landscape.
- 03 to 08: the list, a mission (English, French, red night).
- 09, 10: *Add an itinerary*. 11, 12: the drawing panel for a return.
- 13 to 15: an itinerary's sheet: figures, profile with the steep parts hatched (a bar under each), the points on the way marked.
- 16 to 21: *Before you go* (back before dark, the latest time to leave the end, by the return), in French and red night, and with no return (by the same way).
- 22: one line style per kind on the map: the main solid, the alternative in dashes, the return in dash and dot.
