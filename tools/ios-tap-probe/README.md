# iOS tap probe (not part of the build)

Measures, on the simulator, whether the round map buttons run their action for every tap, and how often the screen is
drawn again. Written for the "zoom buttons are hard to press" report (STATUS, 15/12/2026).

From the repository root, on a clean tree:

```bash
git apply tools/ios-tap-probe/hooks.patch            # counters in MapScreen, a UI test target in the project
cp tools/ios-tap-probe/Probe.swift.txt ios/OSTIE/Probe.swift
mkdir ios/OSTIEUITests && cp tools/ios-tap-probe/TapTests.swift.txt ios/OSTIEUITests/TapTests.swift
cp tools/ios-tap-probe/DriftTests.swift.txt ios/OSTIEUITests/DriftTests.swift   # presses that drift, round buttons and the Map panel
cp tools/ios-tap-probe/ExplainTests.swift.txt ios/OSTIEUITests/ExplainTests.swift   # G1: the screen that explains the app
cp tools/ios-tap-probe/FollowTests.swift.txt ios/OSTIEUITests/FollowTests.swift   # F6b: following a mission (grant the location first: xcrun simctl privacy booted grant location org.ostie.app)
cp tools/ios-tap-probe/CompassTests.swift.txt ios/OSTIEUITests/CompassTests.swift   # F7: short and long press on the compass
cp tools/ios-tap-probe/MeasureTests.swift.txt ios/OSTIEUITests/MeasureTests.swift   # F8: frames of the measure panel and bar
cd ios && xcodebuild test -project OSTIE.xcodeproj -scheme OSTIEUITests \
  -destination 'platform=iOS Simulator,name=iPhone 16e' CODE_SIGNING_ALLOWED=NO | grep RESULT
```

Each `RESULT` line gives taps sent, actions run, screen redraws per second, the cost of one redraw and the main thread's
stalls (a 10 ms timer found more than 50 ms late). The launch arguments `-probeMe YES` (position and compass
callbacks at 50 Hz) and `-probeGlide YES` (the map gliding) simulate a phone in the hand. Undo with `git checkout ios`
and delete the two copied files. Kept as text files so that nothing here is compiled or run by CI.

`CompassTests` (F7, 16/12/2026) checks that a short press on the compass runs *North up* every time (20 taps, 10 quick
presses), that a long press locks and runs nothing else (10 of 10), and that the lock is kept after a restart. It reads
the compass button's accessibility value (*North lock* when locked).

`MeasureTests` (F8, 16/12/2026) reads the frames of the measure panel (`measure-panel`) and of the buttons *Place the measure*,
*Place, tied to…* and *End measure* in portrait and landscape, with *Go there* running (`-tool marks`) and with a measure
started on a point (`-tool tieRunning`), and fails if one reaches the 64 pt square round the crosshair (the map's middle) or if a
button is under 48 pt high. It also taps *End measure* and *Place the measure* once each.
