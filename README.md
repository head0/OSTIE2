<div align="center">

# OSTIE

**Open Source Terrain & Information Engine**

*An offline topographic map app: the most detail the open data allows, your own maps,<br>no account, no server, no network needed, usable with gloves.*

[![Build and test](https://github.com/head0/OSTIE2/actions/workflows/build.yml/badge.svg)](https://github.com/head0/OSTIE2/actions/workflows/build.yml)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3ddc84)
![Works offline](https://img.shields.io/badge/works-offline-2b6cb0)
![Licence GPL-3.0](https://img.shields.io/badge/licence-GPL--3.0-b07a45)

<img src="docs/img/map-day.jpg" alt="The map screen in landscape, day theme: MGRS grid, a point, the crosshair, the position panel and the round buttons" width="820">

*The map screen in landscape, day theme: MGRS grid, the position under the crosshair with its altitude, distance and bearing, and the round buttons.*

</div>

You download a region once. After that the phone is a topographic map that works in airplane mode: where you are, where to go, what you marked, how far and how steep. Nothing leaves the device.

Android first, tested on a 2016 Galaxy S7. iPhone later, with the same interface.

## Screens

The app is used in landscape most of the time, so these are landscape first. They are captures from the Android emulator.

| | |
| --- | --- |
| <img src="docs/img/action-wheel.png" alt="The action wheel open around the crosshair" width="400"> | <img src="docs/img/map-panel.png" alt="The Map panel beside the map" width="400"> |
| The action wheel around the crosshair: open the point, go there, measure, line, keep the map, area, track, copy the position. | The Map panel beside the map: see-through photo at 30 %, grid, relief. |
| <img src="docs/img/night-line.png" alt="Night theme while drawing a line" width="400"> | <img src="docs/img/red-night-points.png" alt="Red night theme with the list of points" width="400"> |
| Night theme, drawing a line: three points, 3.7 km. | Red night theme, *My points and tracks*: each point with its distance and magnetic bearing, and an eye to hide it. |

The night themes have their own map colours (block N1): the same place, forest with paths and contour lines.

| Day | Night | Red night |
| --- | --- | --- |
| <img src="docs/img/map-style-day.jpg" alt="The same place by day" width="270"> | <img src="docs/img/map-style-night.jpg" alt="The same place at night: dark ground, light lines" width="270"> | <img src="docs/img/map-style-red-night.jpg" alt="The same place in red night: reds only" width="270"> |

<div align="center">
<img src="docs/img/area-portrait.png" alt="Drawing an area in portrait" width="300">

*Drawing an area in portrait: four points, 7.65 km², 11.5 km around.*
</div>

## What it does today

The up-to-date state, with how each part was checked, is always [`docs/STATUS.md`](docs/STATUS.md).

- **Maps by region** from the [OSTIE maps](https://github.com/head0/OSTIE-Maps) catalogue, with hillshade and contour lines (every 5 m where the elevation data allows it). Several maps on the phone at once, and several views: map, photo, lines over photo, see-through photo.
- **Your own maps:** a map source file, an MBTiles file made on a computer, or an area cut from a tile source you add.
- **MGRS grid** drawn on the map, and the position in MGRS, latitude and longitude, or degrees, minutes and seconds.
- **Points** with everyday or NATO symbols; **lines and areas** with their length and surface.
- **Measure** with an elevation profile and line of sight; **go there** with an arrow, bearing and distance.
- **Search** places, addresses and coordinates, offline.
- **Track** recording.
- **Pass points, lines and areas from phone to phone** as a short text to copy and paste, by any messaging app: no server, nothing sent by the app itself.
- **Three themes:** day, night and red night.

The new interface (the map screen, the action wheel, the Map panel, lines and areas, the text to paste) was written in December 2026 and checked on the emulator; it is being tried on the phone now.

**Next** ([plan](docs/PLAN-phase2.md)):

- A real map style for the night.
- The track recorded with the screen off, the phone in a pocket.
- France by regions, then Belgium, the Netherlands, Luxembourg, Germany, Switzerland, Italy and Spain.
- Routing along paths and roads, and places by kind (water points, for example).

## Why this fork

OSTIE started in [`head0/OSTIE`](https://github.com/head0/OSTIE) as a shared map for a small group: positions, chat, radio. In December 2026 we found that existing apps already cover that team side well. Rather than compete there, we chose to make the best offline map app we can make ([D-67](docs/DECISIONS.md)).

This repository starts from the full history of OSTIE 1. The team specifications, formats and test vectors are kept here as they are, shelved, with no code written for them. OSTIE 1 stays where it is, frozen at the fork point. The name stays too; only its meaning changed (it used to be *Open Source Tactical and Informational Exchange*).

## Try it

1. **The app:** *Actions* tab → latest [*Build and test*](https://github.com/head0/OSTIE2/actions/workflows/build.yml) run → `ostie-debug-apk`. Unzip, copy the APK to the phone, open it.
2. **A map:** at first launch the app offers the regions of the catalogue. Pick one, on Wi-Fi. It never expires.
3. **The guide:** [OSTIE for beginners](docs/guide.md) · [OSTIE pour les nuls](docs/guide.fr.md).

Read the [manifesto](MANIFESTO.md) for what OSTIE stands for.

## Where things are

| | |
| --- | --- |
| [`docs/STATUS.md`](docs/STATUS.md) | What is done, how it was checked, what is next |
| [`docs/PLAN-phase2.md`](docs/PLAN-phase2.md) | The current plan, block by block |
| [`docs/DECISIONS.md`](docs/DECISIONS.md) | Every structural decision and its reason |
| [`docs/specification.md`](docs/specification.md) | The requirements (F-xx) |
| [`docs/formats/`](docs/formats) · [`docs/protocol/`](docs/protocol) | File formats and the shelved team protocol, so that anyone can interoperate |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | The project rules |

| Folder | Content |
| --- | --- |
| `core/` | Common Kotlin (Kotlin Multiplatform), no Android API: MGRS, map files, relief, search, points and lines, the text to paste. Runs unchanged on iOS |
| `transport/` | The interface of the channels (team mode, shelved) |
| `app/` | The Android app (Jetpack Compose, MapLibre) |
| `tools/` | Reference values and test vectors, map recipes |

## Build and test

Nothing to install: GitHub Actions builds and tests every change. With a local Android SDK:

```bash
./gradlew ktlintCheck                      # formatting
./gradlew :core:build :transport:build     # core tests, without Android
./gradlew :app:assembleDebug               # test APK
```

## Licence and credits

Code: GPL-3.0. See [LICENSE](LICENSE).

Maps: © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors (ODbL), tiles made with [Protomaps](https://protomaps.com). French regions: BD TOPO and RGE ALTI, IGN (Licence Ouverte 2.0). Elevation of Luxembourg: LiDAR terrain model, Administration du cadastre et de la topographie (CC0). Details in [OSTIE maps](https://github.com/head0/OSTIE-Maps). Maps drawn with [MapLibre Native](https://maplibre.org) (BSD 2-Clause).
