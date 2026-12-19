<div align="center">

# OSTIE

**[⬇ Download for Android](https://github.com/head0/OSTIE2/releases/latest/download/OSTIE.apk)** · Android 12 or later · *[how to install](#download-for-android)*

**Open Source Terrain & Information Engine**

*An offline topographic map app for the field, hunting first: the most detail the open data allows, your own maps,<br>no account, no server, no network needed, usable with gloves.*

[![Build and test](https://github.com/head0/OSTIE2/actions/workflows/build.yml/badge.svg)](https://github.com/head0/OSTIE2/actions/workflows/build.yml)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3ddc84)
![iOS 18+](https://img.shields.io/badge/iOS-18%2B-555555)
![Works offline](https://img.shields.io/badge/works-offline-2b6cb0)
![Licence GPL-3.0](https://img.shields.io/badge/licence-GPL--3.0-b07a45)

<img src="screenshots-remarks-android/2-village-day-after.png" alt="The map screen in landscape, day theme: MGRS grid, the crosshair, the position panel and the round buttons" width="820">

*The map screen in landscape (Android): MGRS grid, the position under the crosshair with its altitude, distance and bearing from you, and the round buttons.*

</div>

## Download for Android

**[Download OSTIE.apk](https://github.com/head0/OSTIE2/releases/latest/download/OSTIE.apk)** · Android 12 or later · no account

1. Open that link **on the phone**. The browser downloads `OSTIE.apk`: open it (from the notification, or from *Downloads*).
2. The first time, Android says the browser may not install apps: tap **Settings**, turn on **Allow from this source**, go back, then tap **Install**.
3. Open OSTIE. It opens **My maps** on **Download**: pick a country, then a region, preferably on Wi-Fi. There is no map file to fetch by hand. Later, the same place is **Menu** → **My maps** → **Download**.

On GitHub, **Code** → **Download ZIP** is the source code, with hundreds of pictures, not the app: do not use it to install OSTIE.
For a newer version, download the same link again and install it over the old one: maps, points and tracks stay.
Had a test version of OSTIE before (from GitHub *Actions*, or installed by cable)? It is signed with another key: follow *Moving from a test version* in the [guide](docs/guide.md#moving-from-a-test-version) first.

## What OSTIE is

OSTIE is a map app for people who go where there is no network: hunters first, and anyone who walks off the paths. You download a region once, at home on Wi-Fi. After that the phone is a topographic map that works in airplane mode: where you are, where to go, what you marked, how far, how steep, how long on foot. Nothing leaves the phone.

- **Offline first.** Everything works without a network once the map is on the phone.
- **No account, no server of our own.** The maps are files published in [`head0/OSTIE-Maps`](https://github.com/head0/OSTIE-Maps).
- **Gloves and keys.** Large targets, no fine gesture, no slider to drag. On Android everything can also be done with the volume keys, a direction pad or a gamepad.
- **Landscape first**, then portrait.
- **Android and iPhone**, with one shared core, the same screens and the same words, in English and French.

The rules behind these choices are in [`docs/BRIEF.md`](docs/BRIEF.md).

## What it does today

The detailed state, with how each part was checked and what is still to check on a real phone, is [`docs/STATUS.md`](docs/STATUS.md). Most of it was checked on the Android emulator and the iPhone simulator; checks on real phones go on.

**Maps**

- **Regions to download** from the [OSTIE maps catalogue](https://github.com/head0/OSTIE-Maps): Luxembourg and the regions of France, in a tree by country. Each region comes with its relief (hillshade), contour lines (every 5 m where the elevation data allows it) and its place names for the search.
- **Several maps at once**, stacked; a light world map under them all.
- **Your own maps:** a map file (`.pmtiles`), an MBTiles file made on a computer, a map source file of Mobile Atlas Creator or ATAK, or an area cut from a map server you add yourself.
- **Open sources of France and Luxembourg** (D-103): *Aerial photos · France (IGN)* (BD ORTHO), *IGN map (Plan IGN)* and *Aerial photos · Luxembourg* (the cadastre's orthophoto), cut on the phone for the area you choose, with the provider's attribution kept.
- **The Map panel:** a list of layers you order by a handle (the map, the map as lines, one line per source of photos), each with a box and its percent; grid, relief and contour lines on or off.
- **Three themes:** day, night and red night. The night themes have their own map colours, not a dark film.

**Position and grid**

- The **MGRS grid** drawn on the map; the position under the crosshair in MGRS, latitude and longitude, or degrees, minutes and seconds.
- Under the position, by choice: ground altitude, distance and magnetic bearing from you, back bearing, slope and the way it faces. Bearings in degrees or mils.
- **Search** offline: places, addresses, coordinates in any of these forms, your own points.

**Points, lines, areas, tracks**

- **Points** with everyday, hunting, NATO or your own symbols. Move a point, rename it, hide it.
- **Lines and areas** drawn point by point at the crosshair, in eight colours, with their length, surface and perimeter.
- **Track** recording. On iPhone it goes on with the phone locked; on Android only while OSTIE is on screen, for now.
- **My points and tracks:** every object with its distance and bearing from you, an eye to hide it, its sheet to act on it.

**Field tools**

- **Measure:** distance and bearing, range rings, the ground's profile, climb and descent, line of sight, and the **walking time** (the hiking clubs' rule). **Go there:** an arrow, the bearing, the distance and the walking time to a place.
- **Stand** (*Affût*), in the short menu: drops a point with the hunt's *Hide* symbol and opens it on **Rings** (circles at set distances around it) and **Sector** (a wedge between two edges, the short way round, or the other side on request). The sector is *a drawing, not a safety device*.
- **Sun and moon:** sunrise, sunset, end of daylight, **light for hunting** (sunrise and sunset with a margin you set) and the moon, as small pills on the map. A time computed from the sun, not a permission: the rules of the place are yours to check.

**Sharing without a server**

- **Send or paste:** points, lines, areas and tracks become a short text that any messaging app or an SMS carries. The other phone, Android or iPhone, pastes it and gets them. OSTIE itself sends nothing.

| | | |
| --- | --- | --- |
| <img src="screenshots-short-menu-fits/1-s7-landscape-day.png" alt="The short menu beside the map, six lines" width="270"> | <img src="screenshots-sector-short-way/2-other-side.png" alt="Setting a sector from a stand, the other side shown" width="270"> | <img src="screenshots-f3/l-day-measure.png" alt="A measure with its profile and walking time" width="270"> |
| The short menu: *My points and tracks*, *Stand*, *Send or paste*, *My maps*, *Settings*, *All actions*. | Setting a sector from a stand, *Other side* pressed. | A measure: profile, climb, line of sight, walking time. |
| <img src="screenshots-open-sources-names/1-english.png" alt="Maps, Download: the open sources of France and Luxembourg, then my sources" width="270"> | <img src="screenshots-map-layers/1-panel.png" alt="The Map panel: a list of layers, each with a handle, a box and its percent" width="270"> | <img src="screenshots-stand-iphone/2-stand-sheet.png" alt="iPhone: the sheet of a stand, Rings and Sector first" width="270"> |
| *Maps › Download*: the open sources, then your own. | The Map panel: layers in the order you drag them. | iPhone: the sheet of a stand. |

Screens from the Android emulator at the Galaxy S7's size, and the iPhone 16e simulator.

## What it does not do

- **No team mode.** Shared positions, groups, chat, SOS, push-to-talk, mesh and LoRa radios are **shelved** since December 2026 ([D-67](docs/DECISIONS.md)): existing apps cover that ground. Their specifications, formats and test vectors stay in the repository; no code is written for them.
- **No routing** along paths and roads yet: *Go there* shows the straight line. Routing and places by kind (water points, for example) are planned ([plan](docs/PLAN-phase2.md)).
- **No GPX, KML or GeoJSON** import or export for now (parked, D-68). A whole session cannot be given as a file.
- **No Google**, anywhere (D-29, D-65), and no tile server address built into the app but those of the open sources of France and Luxembourg it offers (D-103); any other source is one you add yourself.
- **Not a safety device.** Rings, sectors, sight lines and sun times are drawings and estimates. The rules of the hunt, the place and the season are yours to check.

## Getting it

There is no store version yet, on either phone.

**Android (12 or later).** See *[Download for Android](#download-for-android)* at the top. GitHub Actions also builds a test APK on every change (*Actions* → *Build and test* → *Artifacts*, signed in to GitHub): it is signed with the repository's test key, so it does not install over the download, nor the download over it.

**iPhone (iOS 18 or later).** The app is built and installed from Xcode on a Mac, signed with your own Apple account.

1. On the iPhone: *Settings → Privacy & Security → Developer Mode* on (the iPhone restarts). Connect it to the Mac by cable and trust the Mac.
2. In Xcode: *Xcode → Settings → Accounts*, sign in with your Apple account.
3. Open `ios/OSTIE.xcodeproj` from a copy of this repository. Project *OSTIE* → target *OSTIE* → *Signing & Capabilities*: tick *Automatically manage signing* and pick your team. If the bundle identifier `org.ostie.app` is taken, change it to one of your own, on your Mac only.
4. Pick your iPhone as destination and press ▶ (Run). The first build takes a few minutes (Gradle builds the shared core; it needs Java 17). The first launch may ask you to trust your developer certificate: *Settings → General → VPN & Device Management*.
5. In OSTIE: the maps button → *Download*, pick a region, on Wi-Fi.

## User manual

The full guide, screen by screen, is in two languages:

- **[OSTIE for beginners](docs/guide.md)** (English)
- **[OSTIE pour les nuls](docs/guide.fr.md)** (français)

The first ten minutes:

1. **Get a map:** *Menu* → *My maps* → *Download*, open a country, pick a region, *Download*. Wait for *Map installed*.
2. **Find yourself:** the round *My position* button (the target). The first time, allow the location. Outdoors, allow up to 30 seconds.
3. **Everything happens at the crosshair.** Move the map under the cross in the middle, not the other way round. The position under it is written at the top left.
4. **The orange button** opens the action wheel around the crosshair: *Point*, *Go there*, *Measure*, *Line*, *Keep the map*, *Area*, *Track*, *Copy position*. A long press on the map does the same, at the place pressed.
5. **Menu** opens the short menu: *My points and tracks*, *Stand*, *Send or paste*, *My maps*, *Settings*, *All actions*. *All actions* lists every action of the app, in three groups.
6. **The map button** (stacked sheets) opens the Map panel: the view, grid, relief, contour lines.
7. **At night:** *Settings* → *Theme* → *Night* or *Red night*.
8. **A stand:** *Menu* → *Stand*, then *Rings* to put circles around it, or *Sector* to draw the arc you watch.
9. **Before you go out:** put the phone in airplane mode once at home and check that your region is drawn, searched and shaded.

The guide also covers your own maps step by step (a copy of `OSTIE-Maps`, QGIS, Mobile Atlas Creator, the open sources), the gamepad and volume keys on Android, and what to do when something does not work.

## For contributors

**How the project works.** One task per session and one pull request, test first; CI builds the APK and the iPhone app on every pull request. The project rules are in [`CONTRIBUTING.md`](CONTRIBUTING.md); the rules Claude Code follows in this repository are in [`CLAUDE.md`](CLAUDE.md). The repository is English only (D-11); the app and the guide are in English and French.

**Layout of the repository**

| Folder | Content |
| --- | --- |
| [`core/`](core) | The shared code, Kotlin Multiplatform, no Android API: MGRS and the grid, map files, the map style, relief, search, points, lines, sectors and rings, walking time, sun and moon, the text to paste, the design values. Runs on Android and, as a framework, on iOS |
| [`app/`](app) | The Android app (Jetpack Compose, MapLibre Native) |
| [`ios/`](ios) | The iPhone app (SwiftUI, MapLibre Native), Xcode project `ios/OSTIE.xcodeproj` |
| [`transport/`](transport) | The interface of the channels of the shelved team mode |
| [`tools/`](tools) | Reference values and test vectors (MGRS, the text to paste, the protocol), map recipes, the design colour checks |
| [`drawings/`](drawings) | The icons and symbols, as drawings |
| [`docs/`](docs) | Brief, specification, plans, decisions, design rules, formats, guides |
| `screenshots-*/` | Screenshots of each block, with a README saying what each shows |

**Build and test**

Nothing to install to contribute: GitHub Actions builds and tests every change. Locally, with Java 17 and an Android SDK:

```bash
./gradlew ktlintCheck                      # formatting
./gradlew :core:build :transport:build     # core tests, without Android
./gradlew :app:assembleDebug               # test APK (CI builds it on every pull request)
```

On a Mac with Xcode, `./gradlew :core:iosX64Test` (Intel) or `:core:iosSimulatorArm64Test` (Apple silicon) runs the core's tests on the iPhone simulator; Xcode builds the iPhone app.

**Where things are written**

| | |
| --- | --- |
| [`docs/STATUS.md`](docs/STATUS.md) | What is done, how it was checked, what is next |
| [`docs/BRIEF.md`](docs/BRIEF.md) | The project on one page |
| [`docs/specification.md`](docs/specification.md) | The requirements (F-xx) |
| [`docs/PLAN-phase2.md`](docs/PLAN-phase2.md) | The current plan, block by block ([phase 1](docs/PLAN-phase1.md) is done) |
| [`docs/DECISIONS.md`](docs/DECISIONS.md) | Every structural decision and its reason (D-xx); a decision is only changed by a new one |
| [`docs/adr/`](docs/adr) | The longer studies behind some decisions (maps, elevation, the text to paste, the iPhone app, the field tools) |
| [`docs/DESIGN.md`](docs/DESIGN.md) | The interface rules, values and parts, for both phones |
| [`docs/formats/`](docs/formats) · [`docs/protocol/`](docs/protocol) | File formats, and the shelved team protocol, so that anyone can interoperate |
| [`docs/BACKLOG.md`](docs/BACKLOG.md) | Ideas parked, never in code |
| [`docs/WORKSHOP.md`](docs/WORKSHOP.md) | The PC that builds the large map regions |

## Why this fork

OSTIE started in [`head0/OSTIE`](https://github.com/head0/OSTIE) as a shared map for a small group: positions, chat, radio. In December 2026 we found that existing apps already cover that team side well. Rather than compete there, we chose to make the best offline map app we can make ([D-67](docs/DECISIONS.md)). This repository starts from the full history of OSTIE 1; OSTIE 1 is frozen at the fork point. The name stays; only its meaning changed (it used to be *Open Source Tactical and Informational Exchange*). The [manifesto](MANIFESTO.md) was written for that first, team version.

## Licence and credits

Code: GPL-3.0. See [LICENSE](LICENSE).

Maps: © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors (ODbL), tiles made with [Protomaps](https://protomaps.com). French regions: BD TOPO and RGE ALTI, IGN (Licence Ouverte 2.0); their sea from OpenStreetMap. Elevation of Luxembourg: LiDAR terrain model, Administration du cadastre et de la topographie (CC0). Elsewhere: Copernicus DEM and the Terrain Tiles. Details in [OSTIE maps](https://github.com/head0/OSTIE-Maps). A map cut from an open source keeps its provider's attribution (*IGN – Géoplateforme*, *ACT – geoportail.lu*). Maps drawn with [MapLibre Native](https://maplibre.org) (BSD 2-Clause). The full list is in the app, *Settings › About, licences*.
