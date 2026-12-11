# OSTIE brief

*One page. Rewritten 10/12/2026 for the course of D-67, with Hugo's answers of the same day (D-68, D-69). Nothing here overrides `DECISIONS.md`.*

## What it is

OSTIE (*Open Source Terrain & Information Engine*; the name stays, its meaning changed with D-81) is an open-source **offline map app**, the best one we can make: the most detail possible, the tools that go with a map, and one's own maps. In Hugo's words: "en gros OSM en plus performant et avec ses propres cartes", what the OpenStreetMap-based map apps do, but faster and with one's own maps. Simple enough to use without training, with gloves or the direction pad. Android first; the core stays portable to iOS. GPL-3.0.

## Rules that settle trade-offs

1. **KISS.** A ten-year-old can use it. No feature without a real use (`CONTRIBUTING.md`).
2. **Offline first.** Maps are on the device before going out; everything works in airplane mode (D-09, D-23, D-29).
3. **No account, no server of our own.** Nothing to sign up for, nothing to host. Maps come from the OSTIE catalogue, built in `head0/OSTIE-Maps` and published as files.
4. **Never Google**, in the app, the guides or anywhere else (D-29, D-65).
5. **No tile server address in the code**, tests or fixtures. The guides list the open ones; the user pastes one at their own risk, the app never fills one in (D-65, D-66).
6. **Landscape first**, then portrait.
7. **Gloves and direction pad.** Large targets, everything reachable with the arrows and buttons; no slider to drag, no fine gesture (D-44, D-64).
8. **MGRS is the reference grid.** Other formats are display only (D-10, F-23).
9. **Maintained libraries over home-made code** (D-12), checked before adoption. Recorded exception: MGRS (D-22).
10. **Floor device: Galaxy S7, LineageOS 19.1, no Google services** (D-18). Every block is seen on it.
11. **Portable core.** Logic that is not UI is common Kotlin with no Android API (D-17).
12. **English everywhere** in the repo (D-11).

## Scope

| Part | Content | State |
| --- | --- | --- |
| 1. Foundations | Map pipeline, MGRS, data model, formats | Done on 08/12/2026 (`PLAN-phase1.md`) |
| 2. The map app | Several maps, style, relief and contours, one's own maps (done); the track with the screen off; France by regions, other countries; then routing and search by kind of place | In progress: [`PLAN-phase2.md`](PLAN-phase2.md) |
| Interface rethink | From Hugo's own design (D-62, D-64) | Mock-up drawn (`mockup/index.html`, D-70 to D-72); waits for Hugo's validation, no block before it |

## Shelved and parked

- **Shelved by D-67: team mode.** Shared positions, groups, chat, SOS, encryption on the wire, push-to-talk, mesh and LoRa radios, walkie-talkie audio, radio silence, and with them the private/shared switch and the session log (D-68). Their specifications, formats (`docs/protocol/`, `docs/formats/`) and test vectors stay as they are; no code is written for them. Reason: TacSync covers that ground.
- **Parked by D-68** (in `BACKLOG.md`, not refused): lines and areas, several sessions, giving a session as a file, GPX/KML/GeoJSON import and export.

## How we work

- Every task ends in something Hugo can verify: a passing test, a map that opens on the phone, a conversion matching reference values. No check, no task.
- One block is one session and one pull request, test first; CI builds the APK Hugo installs.
- Decisions that are expensive to reverse are written down with options and a pick, and wait for Hugo's OK before any code depends on them.
- One workstream at a time; sub-agents only for read-only search, on a smaller model (D-41). The rules Claude reads at every session are in `CLAUDE.md`.
- `docs/STATUS.md`: done, how it was verified, what is next, open questions. `docs/BACKLOG.md`: parked ideas, never in code.
