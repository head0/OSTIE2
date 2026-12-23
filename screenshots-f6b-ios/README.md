# F6b, iPhone simulator (23/12/2026)

iPhone 16e simulator, Luxembourg maps and relief. The simulator has no walk: "me" is given by launch arguments (`-tool follow -followOps "heading:20;at:0.35;off:180"`,
see the comment in `MapScreen.swift`), and each picture is a run of its own from an empty session, with the mission of `-tool mission` started. The mission
panel, the tap on the banner's small arrow, *Turn back* and *End the mission* by touch are in `tools/ios-tap-probe/FollowTests.swift.txt`.
The compass gives no heading on the simulator: the arrow is shown with `heading:20`.

01 started (me at the start of the main); 02 on the way; 03 off the way (180 m): red banner, arrow to the nearest point, dashed red line; 04 tucked, the tab red;
05 the latest time to leave the end is past (*Leaving the end was due*); 06 the same tucked, tab red; 07 the mission panel; 08 turned back; 09 at the end; 10 the summary;
11 after a kill of the app (turned back, kept); 12 red night; 13, 14, 20 French; 15 to 21 portrait.
