# ADR 0008 — How the iPhone version of OSTIE is made

**Status:** proposed · 12/12/2026 · to be validated by Hugo · study only, no code · builds on D-17, D-20, D-70

## In five lines

1. **Keep the shared Kotlin core and write the iPhone screens in Swift** (option A below). The core is already built for iPhone targets; the map library is the same as on Android (MapLibre Native) and reads the same files and styles.
2. **The iPhone code lives in this repository**, in a folder `ios/`, so one pull request can change the core and both apps, and the same CI checks both.
3. **Lowest iOS: 18.** Volume keys cannot be used on iPhone; the Action button, a gamepad and the screen stand in for them.
4. **First block (iP1):** the Luxembourg map shown offline with its style, relief, contours and the MGRS grid, on the simulator and on Hugo's iPhone. Before it, one click (iP0) checks the core on an iPhone simulator in CI.
5. **Each later feature costs about one more session per screen-heavy block**, much less for logic, because logic goes into the core first.

## Context

Hugo wants an iPhone version. The rules already written for it:

- **D-17:** the core is common Kotlin with no Android or Java API, "an iOS version reuses the core as is; only the platform layer and the UI are written again".
- **D-20:** crypto through Tink on Android and CryptoKit on iOS, behind core interfaces (team mode is shelved by D-67, so this is not needed now).
- **D-70:** one interface design for both platforms, same layout and words; the volume keys exist on Android only, so every action is also on screen.
- **D-18:** the iPhone 16e is one of the reference field devices.
- **`docs/adr/README.md`:** how Swift consumes the core "is decided when the iPhone app starts". This record proposes it.

Hugo has a MacBook Pro with Xcode (version not known), an Apple developer account, the repository on the Mac and `gh` signed in there. This study was written on the Windows PC without the Mac.

## What was checked, and when (12/12/2026)

| Subject | Where | What it says |
| --- | --- | --- |
| The core's build file | `core/build.gradle.kts` | Targets `jvm`, `iosArm64` (iPhone) and `iosSimulatorArm64` (simulator on an Apple-silicon Mac). Only dependency: `kotlinx-serialization-json`, which exists for iOS |
| JVM-only code in the core | `core/src/commonMain`, searched for `java.`, `javax.`, `System.`, `synchronized`, `expect`/`actual` | None. Imports are `kotlin.math` and `kotlinx.serialization` only. 4,776 lines in 41 files |
| The core on an iPhone simulator in CI | `.github/workflows/build.yml`, job `ios-core`; `gh run list` on `head0/OSTIE2` | The job exists, runs on demand only, and **has never been run** on `head0/OSTIE2` |
| Kotlin in the repository | `gradle/libs.versions.toml` | 2.1.0 |
| Latest Kotlin | kotlinlang.org/docs/releases.html | 2.5.0, 02/12/2026 |
| Swift export (Swift calling Kotlin directly) | kotlinlang.org/docs/native-swift-export.html | **Beta**; needs Kotlin 2.5.0, Xcode 16 and iOS 18 or later |
| Ways to put the core in an Xcode project | kotlinlang.org/docs/multiplatform/multiplatform-ios-integration-overview.html | A build-phase script (default), a local Swift package, CocoaPods, or a prebuilt XCFramework |
| Compose Multiplatform on iOS | kotlinlang.org/compose-multiplatform | Android, iOS and desktop "Stable" |
| MapLibre for Compose Multiplatform | maplibre.org/maplibre-compose | v0.20.0; "minor releases can contain breaking changes"; iOS 15.5; installed through CocoaPods |
| MapLibre Native iOS | `platform/ios/CHANGELOG.md` in `maplibre/maplibre-native` (first part read) | Latest listed 7.1.0. PMTiles (`pmtiles://`) since 6.10.0, the same release wave as Android 11.8.0 (the version OSTIE uses). Hillshade algorithms updated in 6.24.0; 7.0.0 rejects a raster-dem source with an invalid `encoding`; **7.0.0 raises the minimum to iOS 15.5**. Installed with Swift Package Manager (`maplibre/maplibre-gl-native-distribution`). Draws with Metal |
| Volume keys | Apple, `AVCaptureEventInteraction` (iOS 17.2) | "Only for capture use cases": events go only to apps actively using the camera. **An app like OSTIE cannot use the volume keys** |
| Location in the background | Apple, `allowsBackgroundLocationUpdates` | Needs the `location` background mode; the app keeps running while updates go on and the system shows the blue location indicator |
| Downloads in the background | Apple, `URLSessionConfiguration.background(withIdentifier:)` | Transfers go on while the app is suspended or ended by the system; **all are cancelled if the user swipes the app away** |
| Files shown in the Files app | Apple, `UIFileSharingEnabled`, `LSSupportsOpeningDocumentsInPlace` | The app's `Documents` folder is shared with the user; files can be opened in place |
| What uploads need | developer.apple.com/news/upcoming-requirements | Since 28/04/2026, built with **Xcode 26** and an iOS 26 SDK; since 09/09/2026, target iOS 13 or later |
| iOS versions in use | developer.apple.com/support/app-store | On 07/06/2026: iOS 26 on 79% of all iPhones, 86% of those from the last four years |
| Developer Program, TestFlight | developer.apple.com/programs, /testflight | 99 USD a year; up to 100 internal testers (members of the team) without review, 10,000 external testers after a review |
| CI on a Mac | docs.github.com, runner pricing and Actions billing | `head0/OSTIE2` is **public**: standard macOS runners are **free**. For a private repository: 0.062 USD a minute |

**Not readable or not found** (Apple's pages render with JavaScript; some were read through Apple's documentation data, some not): `CLBackgroundActivitySession`, Lock Screen and Control Center controls, the Action button, Live Activities, how long a TestFlight build lasts. What this record says about them comes from memory and is marked *(memory)*.

## What of today's code is reused

### The core (`core/`, 4,776 lines)

| Module | What it does | On iPhone |
| --- | --- | --- |
| `grid/` (MGRS, UTM, grid lines, short references, coordinate formats, range rings) | Every position shown, every grid line | **As is** |
| `map/` (catalogue, installed maps, PMTiles header and writer, upkeep, tile sources, cut detail, source files, MBTiles to PMTiles, relief and terrain maths) | What maps exist, which to download, checking files, converting imports, altitudes and line of sight from relief pixels | **As is.** The platform reads the bytes, the SQLite rows and decodes the PNG tiles, as on Android |
| `search/` (names, search) | How a typed text becomes a lookup in a names file | **As is.** The names file is SQLite with FTS4 (`docs/formats/names-file.md`): the iPhone queries it with the system SQLite. Whether Apple's SQLite has FTS4 on was *not checked* |
| `paste/` (the text to paste, ADR 0006) | Encoding and reading the text | **As is.** One code for both: a text made on Android reads on iPhone, byte for byte |
| Session, state, events, clock, identifiers, shapes, lines, symbols, point edits, `io/SessionFile` | Points, tracks, lines and areas, and the `.ostie` file | **As is** |
| `log/` (session log) | Team-mode log | As is, but shelved with team mode (D-68): not used |
| `crypto/` | Interfaces only | Shelved (D-67). If team mode ever returns: CryptoKit behind the same interfaces (D-20) |
| `module/` (registry) | List of modules | As is |

**Is the core really free of JVM-only code?** Yes for what was searched, and the compiler enforces it: because the iOS targets are declared, the common code is compiled against the common Kotlin library only, on every CI run. Two limits:

- **It has never run on an iPhone.** The `ios-core` job (core tests on an iPhone simulator) was written but never started on `head0/OSTIE2`. A behaviour difference (number formatting, rounding, text) would show only there. This is block iP0.
- **Some tests are JVM-only** (`core/src/jvmTest`): among them the MGRS table of 6,254 reference points, the relief fixture, the map check, the protocol vectors and the objects documentation. They read files with Java. They keep protecting the shared code from the JVM side; nothing forces moving them.

**How Swift calls the core.** Two ways today:

1. **Objective-C export** (mature, the default): Gradle builds an iPhone framework; Swift sees Kotlin classes through Objective-C. It works with every Kotlin version and every iOS version. Some Kotlin shapes look clumsy from Swift (sealed classes become class trees to test one by one, default arguments must be given, `List` comes as an array of objects). The Swift side writes a little more glue.
2. **Swift export** (Beta, Kotlin 2.5.0, iOS 18): Swift sees Kotlin directly and more naturally. Beta means it can change under us.

**Proposed:** Objective-C export now, built by the Xcode build-phase script (the default of the Kotlin documentation: Xcode runs Gradle, nothing to publish). Swift export later, when it is stable, as one change of its own.

**The Kotlin version.** The repository is on Kotlin 2.1.0 (December 2024); uploads need Xcode 26. Whether Kotlin 2.1.0 builds iPhone frameworks with Xcode 26 was *not checked*: it may need an update of Kotlin (and with it of the Android build). iP0 tells.

**Against rewriting the core in Swift.** The core is the part with the most tests (MGRS against 6,254 reference points, the paste format against its vectors, the catalogue, the session file). Rewritten in Swift, every one of these would need its Swift copy and every later change made twice, with the risk that an iPhone and an Android disagree on an MGRS reference or cannot read each other's text. The cost of keeping Kotlin is a Gradle step in the Xcode build and a little glue; the Mac needs a Java 17 for Gradle.

### What the Android app does itself (`app/`, 9,590 lines)

About 3,000 lines are Compose screens (wheel, menu, panels, lists), 1,700 the main activity that ties everything together; the rest is map drawing and platform work.

| Part (Android files) | On iPhone | Work |
| --- | --- | --- |
| **Map display and style** (`MapStyle`, `MapNight`, `MapStack`, `Look`) | MapLibre Native iOS, same `style.json`, `night.json`, `contours-layers.json`, same PMTiles files | **Rewritten, or better moved.** The style is built in Kotlin with Android's `org.json`; this logic (which source, which layers, night colours, red night computed from them) is moved into the core with `kotlinx.serialization` once, then used by both apps. Map files are given to MapLibre as `pmtiles://file://…` on Android; the same on iPhone is *not checked* (block iP1) |
| **Fonts of the map** (`asset://fonts/…`) | The same glyph files in the app bundle | How MapLibre iOS resolves `asset://` was *not checked*; a `file://` path to the bundle is the fallback |
| **Relief and contours** | MapLibre iOS hillshade from the same `terrarium` relief file; contours are a vector layer | Same style. Hillshade looks were retuned upstream in 6.24.0: the 0.6 of D-49 may need another look |
| **Layers drawn on top** (`MapLayers`, `GridOverlay`, `Drawing`, symbols) | MapLibre iOS sources and layers | **Rewritten** (the calls); **which** grid lines and labels to draw (`gridFor`, `labelsFor`, the clipping) is pure logic and moves into the core first |
| **Downloads** (`MapDownloader`, Android's DownloadManager) | `URLSession` background session | **Rewritten** (about 200 lines); the catalogue and the SHA-256 check stay in the core |
| **Cut this view** (`AreaCutter`) | `URLSession` | **Rewritten** (network part); the tile list and weights stay in the core |
| **Imports** (`MbTilesImport`, opening a source file) | The Files app, AirDrop, "Open in OSTIE", a document picker; SQLite through the system library | **Rewritten** (file handling); the conversion stays in the core |
| **Storage** (`MapFiles`, `SessionStore`, the library index) | The app's folders; maps in `Documents`, shown in the Files app | **Rewritten**, small; the safe-save rule of `SessionStore` is kept |
| **Names search** (`NamesIndex`, 99 lines of SQLite) | System SQLite | **Rewritten**, small |
| **Altitudes from relief** (`ReliefFile`, PNG decoding) | ImageIO | **Rewritten** (decoding only) |
| **Compass, position** | Core Location (heading and location) | **Rewritten**, small |
| **Over the lock screen** (`setShowWhenLocked`) | **No equivalent** for an app like OSTIE | See "What Apple changes" |
| **Track recording** (`TrackRecorder`; today only while on screen, block 2 to come) | Core Location in the background | **Rewritten**, and simpler than the Android service to come |
| **Keys and gamepads** (`KeyMapping`, `Gamepad`) | No volume keys; gamepads through Apple's GameController framework *(memory)* | **Rewritten**, small |
| **Screens** (wheel, menu, panels, lists, settings, theme) | SwiftUI | **Rewritten** in option A, shared in option B |

**Rule proposed from now on, whatever the option:** any logic that is not drawing or platform goes into the core first (D-17 already says it). Every line moved there is a line the iPhone does not rewrite.

## The options

| | Option | Reused | Cost now | Cost at every later feature | Risks |
| --- | --- | --- | --- | --- | --- |
| **A** | **Shared Kotlin core, iPhone screens in SwiftUI, map with MapLibre Native iOS** | The whole core; the style files; the map files | A Gradle step in Xcode; about 9 blocks to reach today's Android (plan below) | Logic once, in the core, tested once. Each screen written twice (Compose and SwiftUI): about one more session for a block that is mostly screen, a fraction for a block that is mostly logic or maps | Two screen codes can drift apart; D-70 (same layout, same words) and the mock-up are the reference |
| **B** | **Shared screens too: Compose Multiplatform, map through `maplibre-compose`** | Core, and most of the 3,000 lines of screens | First a rework of the **working Android app**: its map code (written against MapLibre Android) moves to `maplibre-compose`, its screens to shared code, its keys and files behind interfaces. Every Android feature is re-checked on the Galaxy S7. Then the iPhone platform parts | Screens once. Platform parts (files, downloads, location, keys) still twice | `maplibre-compose` is version 0.20, with breaking changes between minor releases, and installs through CocoaPods; a map feature it lacks waits for it or needs a native bridge. Compose screens on iPhone do not look or behave quite like iPhone apps (back gesture, text fields) *(memory)* |
| **C** | **Everything in Swift** | The style files and map files only | The core rewritten in Swift with all its tests (about 4,800 lines and the reference tables), then everything of option A | Every feature twice, logic included | MGRS, the paste text and the session file could differ between the two phones; two test suites to keep equal |

**For a project where one person who does not code leads AI sessions:** what costs most is not lines but things that can silently differ and things that break what works. C makes the most important logic exist twice. B starts by reworking the Android app Hugo uses and checks on the phone, and leans on a young library for the hardest part (the map). A leaves Android untouched, uses for the map the same library as Android in its first-class form, and keeps one tested logic. Writing screens twice is the cheapest kind of double work for AI sessions: it is plain, visible, and Hugo checks it with his eyes.

**Proposed: A.** B can be reconsidered if `maplibre-compose` reaches 1.0 and the screens become the main cost.

## The map on iPhone

**MapLibre Native iOS** (BSD licence, same project as the Android library, Metal drawing, installed with Swift Package Manager). It reads PMTiles since 6.10.0 (January 2025), draws vector styles, raster-dem hillshade and the same style specification as Android. With it:

- the same `style.json`, `night.json` and `contours-layers.json`, copied into the app;
- the same map, contours, relief and names files from the catalogue, untouched;
- offline: nothing goes to the network unless a style or source names an address, and ours name only files.

What is **not known until block iP1**: that `pmtiles://file://` opens a local file on iOS as on Android; how `asset://` glyph addresses resolve; how the hillshade looks against Android after the 6.24.0 change. MapLibre iOS 7 also changed its header name and raised its minimum to iOS 15.5: nothing to adapt, since no iPhone code exists yet.

**Missing compared with Android:** nothing found in the changelog for what OSTIE draws (vector layers, hillshade, symbols, lines, PMTiles). The version numbers differ (Android 11.x, iOS 6.x/7.x) but they are released from the same code. The Android app uses MapLibre Android 11.8.0, older than the iOS 7.1.0 the iPhone would start with; a difference seen on the iPhone may be an Android update to make, not an iPhone problem.

## What Apple changes

**Volume keys.** An app that is not taking photos cannot get the volume keys (checked: `AVCaptureEventInteraction` serves camera capture only). D-70 already makes every action reachable on screen, and Hugo asked on 11/12/2026 for a test that no action needs a volume key on Android: the iPhone depends on that test. What stands in:

- **The Action button** (iPhone 15 Pro and later, the iPhone 16e included *(memory)*): the user can bind it to an action the app publishes (App Intents) *(memory, page not readable)*, for example *Drop a point*. One action only, chosen by the user in Settings.
- **A gamepad** (Bluetooth or USB-C, through GameController *(memory)*): arrows, confirm, close, menu, as D-44 and D-64 describe. This is the gloves route on iPhone.
- **The screen**: the wheel and the large buttons of the mock-up.

**Over the lock screen.** Android shows OSTIE over the lock screen (`setShowWhenLocked`). An iPhone app cannot *(memory)*. What stands in:

- **The screen stays on** while OSTIE is open (`isIdleTimerDisabled`): no lock to go through while walking with the phone in hand.
- **A Live Activity** *(memory)*: a small panel on the Lock Screen and in the Dynamic Island, updated by the app, for example the MGRS reference and the distance walked while a track records. A later block, not needed for the first ones.
- The Action button opens OSTIE from the locked phone after Face ID or the code.

**Location in the background and the track.** With the `location` background mode and `allowsBackgroundLocationUpdates`, Core Location keeps the app running while recording and shows the blue indicator (checked). Whether "While Using the App" permission is enough for this, without asking "Always", is what the documentation suggests but does not state plainly: to try in the track block. Proposed: ask "While Using" only, as Android does.

**Large map files.** A region is up to about 1.3 GB (Grand Est: 696 + 177 + 410 + 29 MB). Files are kept in the app's `Documents` folder, shared with the Files app (checked), so the user sees them, can copy a map from a Mac with Finder or AirDrop, and can delete one. They should be left out of iCloud backup *(memory: a flag on the file)*. Imports come through the Files app and "Open in OSTIE" (D-50 already names Files, AirDrop and Finder).

**Downloads of 1 GB in the background.** A background `URLSession` goes on while the app is in the background or ended by the system, and the app finds the result when it comes back (checked). It is **cancelled if the user swipes OSTIE away** in the app switcher (checked): the app must say so and offer to resume. Downloads from GitHub release files over HTTPS need nothing more.

**Night and red light.** The night and red-night styles are the same files and the same computed colours (once the style logic is in the core). The iPhone also has a system red tint (Accessibility, Colour Filters, assignable to a triple press of the side button) that also turns the status bar and the keyboard red *(memory)*: worth one line in the guide.

**Permissions and their wording.** Each permission needs a sentence in the app, shown by iOS when it asks. Proposed:

- Location, while using: "OSTIE shows where you are on the map and records your track. Your position never leaves the phone."
- (Only if "While Using" proves not enough for the track) Location always: "To go on recording your track with the screen off."
- No permission is needed for files the user picks, for the network, or for the compass.

**Licence.** OSTIE is GPL-3.0. Putting GPL software on Apple's stores has been disputed when the code belongs to others; Hugo publishing his own code is the simple case. Every dependency of option A is under a permissive licence (MapLibre BSD, Kotlin and kotlinx Apache 2.0, Noto fonts OFL). TestFlight for his own use raises no question. Before the App Store, a look at contributions from others is needed (not legal advice).

**Never Google.** Nothing in this plan touches Google: Apple's location service, MapLibre, GitHub release files.

## Distribution and tools

**What the Mac needs.** Xcode 26 (uploads require it); the macOS version Xcode 26 asks for (macOS 15 Sequoia or later *(memory)*); a Java 17 for Gradle (the same as on the PC); about 40 GB free for Xcode and a simulator *(memory)*. **The chip matters:** the core is built today for Apple-silicon simulators only (`iosSimulatorArm64`). On an Intel Mac, one line adds the Intel simulator (`iosX64`).

**Lowest iOS version: 18.** iOS 26 is on 79% of iPhones (June 2026) and the iPhone 16e came with iOS 18 *(memory)*. iOS 18 keeps the door open to Swift export (which requires it) and to the newer SwiftUI, and costs nothing next to iOS 26. Lower (MapLibre allows 15.5) means more versions to test for few phones.

**Signing.** In Xcode, *Automatically manage signing* with Hugo's team: Xcode makes the certificate and the profile itself. Hugo does this once on the Mac, signed in to Xcode with his Apple account. No session sees or handles his credentials.

**On Hugo's iPhone.** Two ways: by cable or Wi-Fi from Xcode (the iPhone in developer mode, a setting Hugo switches on once), or through TestFlight (an upload from Xcode, then the TestFlight app on the iPhone). The first is enough for the first blocks; TestFlight when the app should install without the Mac or on other phones (a TestFlight build expires after 90 days *(memory)*).

**What Hugo does himself in his Apple account** (never a session): sign in to Xcode; create the app record in App Store Connect (name, bundle identifier, for example `org.ostie.app`); accept the agreements Apple shows; switch on developer mode on the iPhone; invite testers if he wants any. If one day CI uploads to TestFlight on its own, Hugo creates an App Store Connect API key and puts it in the repository's secrets himself; not proposed now.

**CI.** The repository is public, so GitHub's standard macOS runners cost nothing. Proposed: a job that builds the iPhone app for the simulator and runs its tests on every pull request that touches `ios/` or `core/`, and the existing `ios-core` job on the same condition instead of on demand only. It can also start the app in the simulator and keep a screenshot, which Hugo can look at from the PC. CI does not sign or upload: that stays on the Mac.

**Where the iPhone code lives: in this repository**, folder `ios/`, with the Xcode project. One pull request can then change the core and both apps together; CI checks them together; `docs/` stays the single place for decisions. Another repository would need the core published as a versioned package for every change, and two pull requests for one feature.

**Where the iPhone sessions run.** A session on the PC can write Swift but cannot build it: each try waits for CI (about 10 minutes *(estimate)*) and nobody sees the simulator. A Claude Code session **on the Mac** builds and runs the simulator itself, as sessions on the PC build the APK. Proposed: iPhone blocks run in a session on the Mac, in its own worktree as on the PC.

## Plan in small blocks

Each block is one session and one pull request, and ends in something Hugo sees. "Mac" says whether the block needs it.

| Block | What | Hugo checks | Mac |
| --- | --- | --- | --- |
| **iP0** | Run the existing `ios-core` job: the core's tests on an iPhone simulator. If Kotlin 2.1.0 does not build with the runner's Xcode, the block is the Kotlin update (Android APK checked unchanged). Add `iosX64` if the Mac is an Intel one | A green run of *Build and test* with the `ios-core` job | **No** (one click on GitHub, or the orchestrator) |
| **iP1** | `ios/`: a SwiftUI app with MapLibre iOS and the core framework. Luxembourg (map, relief, contours) copied into the app's folder with Finder; the day style with that file put in by a few lines of Swift (marked as a shortcut until iP2); the MGRS grid lines and labels from the core; landscape first. CI builds it for the simulator | In airplane mode, on the simulator then on his iPhone: Luxembourg with relief, contours, place names and the grid, moving and zooming | **Yes** |
| **iP2** | The style logic (`MapStyle`, `MapNight`, grid line choice) moved from the Android app into the core; both apps use it. Several maps stacked; day, night, red night on iPhone | Android: APK unchanged on the Galaxy S7. iPhone: the three themes, two maps stacked | Yes (the iPhone part) |
| **iP3** | Position, compass, crosshair with its MGRS reference and the position formats; the screen stays on; the location permission and its sentence | On his iPhone, outside: his position, the heading, the reference under the crosshair | Yes |
| **iP4** | The catalogue and the regions tree; downloads in the background, resumed after the app was swiped away; maps in the Files app; importing a PMTiles, MBTiles or source file from Files or AirDrop | Downloads Luxembourg on the iPhone, locks it during the download, opens a map sent by AirDrop | Yes |
| **iP5** | Search of names and of positions (the numeric pad) | Finds a village, a street and a house number in airplane mode | Yes |
| **iP6** | The interface of the mock-up: wheel, short menu, my points and tracks, points, lines and areas, measure; the text to paste. Cut into two or three blocks when it comes | Each block against the mock-up and the Android app side by side | Yes |
| **iP7** | The track recorded in the background with the blue indicator; then, if wanted, a Live Activity and the Action button (*Drop a point*) | Walks with the phone locked; the track is complete | Yes |
| **iP8** | First TestFlight build | Installs from TestFlight on his iPhone | Yes (upload from Xcode) |

iP0 and iP1 prove the hard part: the core runs on iPhone, Swift calls it, MapLibre iOS opens our files and our style offline. If iP1 fails on the map, option A is not the problem: every option uses MapLibre Native iOS under the map.

**Order with Android (D-41, one workstream at a time).** Proposed: iP0 and iP1 now, as a proof, then the Android order as it is (C5, C3, C9, block 2…), with iP2 onwards between Android blocks when Hugo wants. Each Android block that moves logic into the core makes the iPhone blocks smaller.

## Risks

- **Kotlin and Xcode versions.** Kotlin 2.1.0 with Xcode 26 is not checked; an update of Kotlin also touches the Android build. Known at iP0.
- **MapLibre iOS and our files.** Local PMTiles addresses, `asset://` fonts and the hillshade look are not checked on iOS. Known at iP1.
- **System SQLite and FTS4** for the names files: not checked. Known at iP5; if missing, a SQLite package with FTS is added.
- **The two screen codes drift apart.** The mock-up, D-70 and side-by-side checks are the guard.
- **AI sessions are weaker at Swift and Xcode projects than at Kotlin** *(estimate)*: the Xcode project file is easy to break by hand. Proposed: let Xcode keep folders in step with the disk (Xcode 16 and later *(memory)*) so that adding a file does not touch the project file.
- **Apple's rules change every year** (the Xcode required for uploads changes each spring): one update a year at least.
- **Hugo's Mac**: its chip, macOS version and free disk are not known.

## What could not be verified

- Anything on a Mac or an iPhone: nothing was built or run.
- Apple's pages on Lock Screen and Control Center controls, the Action button, Live Activities, `CLBackgroundActivitySession`, TestFlight build expiry (not readable): marked *(memory)*.
- Whether "While Using" location permission is enough for a track with the screen locked.
- The end of the MapLibre iOS changelog (only its first part was read in full).
- The macOS version Xcode 26 needs, and the disk it takes.

## Questions for Hugo

1. **How the iPhone app is made.** *Recommended:* option A, the shared Kotlin core and iPhone screens written in Swift, in this repository (folder `ios/`). *Other choices:* B, shared screens too: first a rework of the Android app you use, and the map through a library still at version 0.20; C, everything in Swift: the MGRS, the text to paste and the maps logic exist twice, and the two phones may disagree.
2. **Where the iPhone sessions run.** *Recommended:* in Claude Code on the Mac, which builds the app and runs the simulator itself. *Other choice:* sessions on the PC that wait for GitHub to build each try (about 10 minutes each) and never see the app; you then do every check on the Mac yourself.
3. **Lowest iOS version.** *Recommended:* iOS 18. *Other choices:* iOS 26 only (a little simpler, leaves out iPhones not updated, about one in five in June 2026); iOS 15.5, the lowest the map library allows (more phones, more versions to test).
4. **When.** *Recommended:* iP0 (one click) and iP1 (Luxembourg with the grid) now, then back to the Android order, with the iPhone blocks between Android blocks when you want. *Other choice:* the iPhone after the Android plan, which keeps the hard part unknown longer.

**Not a choice, just to tell the next session:** which MacBook Pro (Apple chip or Intel), its macOS version and free disk; which iPhone and its iOS version.
