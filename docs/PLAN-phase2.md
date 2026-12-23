# Phase 2 plan: the offline map app

*Approved by Hugo on 08/12/2026 (D-46); rewritten on 10/12/2026 for the course of D-67 (the best offline map app, team mode shelved) and Hugo's answers of the same day (D-68, D-69). One block is one session and one pull request, in this order, never two at once (D-41). The prompt of each block is written by the orchestrator session when the block starts; this page is the list. What each done block did and how it was checked is in [`STATUS.md`](STATUS.md).*

## Rules of a block

- It works in its own worktree and branch (`CLAUDE.md`).
- Test first. ktlint, core tests and app tests are green. The pull request carries the `docs/STATUS.md` update and, when the user sees a change, both guides.
- It ends with the CI APK, which Hugo installs on a real phone, and with the check written below. A block is done when Hugo says the check passed.
- Every new action is reachable with the keys (D-44, D-64). Landscape first; gloves and direction pad.
- What a block finds and does not do goes to `BACKLOG.md`, not into code.
- A block that needs a choice expensive to reverse (an engine, a data source, a file format) starts with a study that ends in an ADR; Hugo picks before any code.

## Next, in this order (D-69, then D-82)

**Since D-88 (12/12/2026): the iPhone blocks of [ADR 0008](adr/0008-iphone-app.md) (iP2 onwards) run first, until the iPhone app is level with Android; the blocks left below wait until then.**

**Order since D-82 (11/12/2026), which replaces the order of the rows below for what is left:** C5, C3, C9 (the maps first), then N1, then block 2 (the least urgent), then R0, R1, P0, P1. Blocks I1 to I4, L1 and X1 are done in code.

**Since D-91 (13/12/2026):** the field tools F1 to F6 come before R0. How each F block is built (the orchestrator's way of working, not a decision of Hugo's): first the core and Android on the PC, seen on the emulator, then the iPhone on the Mac on top of the merged pull request.

**The interface first (D-74), split on 10/12/2026 by block I1.** Each block is shippable alone: after it the app is fully usable and every action of today is still reachable, by the wheel, a map button or the menu (D-44 until the wheel and the short menu replace it). Each restyles in the *Instrument* look the screens it touches; the others keep their look until their block.

| # | Repo | Block | What Hugo checks | State |
| --- | --- | --- | --- | --- |
| I1 | OSTIE | The map screen: the *Instrument* look and the three themes (day, night, red night; chosen with a menu line until Settings come in I4); the map buttons (zoom in, zoom out, My position on the left; Menu, Search, Map, Actions on the right); the readout panel (position, altitude, distance and bearing from me); the action wheel of eight actions, opened by its button, a long press on the map, a long press on Volume + or the centre of the direction pad, driven by the arrows and the volume keys. *Line* and *Area* say they are coming; *Keep the map* opens the Maps screen with the sources. The menu of D-59 stays as it is | In landscape then portrait, in the three themes: the buttons are large enough with gloves; the wheel opens all three ways, each action does what it says, the arrows reach all eight; Volume + short still drops a point, long opens the wheel | **Done** (#102) |
| I2 | OSTIE | The short menu (My points, My tracks, My maps, Settings, Guide; *Grid* and *Over lock screen* stay in it until I3 and I4 give them their place) and the lists of D-64 point 8: my points and my tracks with distance and bearing from the crosshair, an eye per line, a sheet per object (Go there, See on the map, Change the symbol, Rename, Copy the position, Delete). *Point* on the wheel opens the sheet of the point under the crosshair. The symbols panel in the new look. Overlaps block 2's first list of tracks: whichever comes second builds on the other | Every line of today's menu is found again (wheel, button or short menu); a point renamed and deleted from its sheet; a track hidden and shown again | **Done** (#103) |
| I3 | OSTIE | The Map panel beside the map (the four views, see-through in steps of 10 %, grid, relief, contours) and *My maps* without expert mode (D-72): sources, map files and *Keep this area* for everyone, *Show first* instead of *Put on top*; Volume − short goes to the next view, long opens the panel (D-64, point 7). *Keep the map* on the wheel opens *Keep this area* with its frame on the map. The expert switch goes; *Over lock screen* waits in the menu for Settings | A photo seen through the map in three presses; a source added and an area kept without any switch; Volume − short and long | **Done** (#104) |
| I4 | OSTIE | Search, Settings (theme, position format, what the map shows, volume keys, over the lock screen on Android, about), the position formats, and the first start, in the new look; the theme line leaves the menu | Search a place with gloves (big digits); change the theme and the format in Settings; a fresh install opens *My maps* on the regions | **Done** (#105): Settings and the position formats are screens of the I2 panel; the search keeps its logic, with its own digit pad; the first start already opened My maps (tested). Not coded: language, mils, accent, pills, readouts (D-72, D-76) |
| L1 | OSTIE | Lines and areas (F-20, D-74): *Line* and *Area* on the wheel draw at the crosshair point by point (no drag), with name, colour and surface; a measure kept as a line; both in the lists of I2. May take two blocks | A line of five points and an area drawn with the arrows only, kept after a restart, shown in the list with length or surface | L1a **Done** (#106); L1b **Now** (lists, sheets, measure kept as a line) |
| X1 | OSTIE | Elements as a text to paste (F-30, D-75): starts with a short study of the format, Hugo picks before any code. The format is made to travel later by SMS, Rattlegram or a mesh: short, plain characters, cut in checked pieces (D-78) | Hugo reads the study and picks the format | [ADR 0006](adr/0006-text-to-paste.md) accepted (D-80); X1a (the format in `core`) merged; X1b (the screens) done in code |
| N1 | OSTIE, OSTIE-Maps | A real map style for the night (D-77): night colours in the style, red night drawn from them, the copy in `OSTIE-Maps`; photos keep a veil | In the dark on the Galaxy S7: roads, paths, contours and names readable in night and in red night, without glare | **Done in code** (#11) |
| 2 | OSTIE | The track is recorded with the screen off and the phone in a pocket (F-02); a finished track is kept and can be shown again (a first, plain list of tracks; the screen of D-64, point 8, comes with the interface rethink) | Ten minutes of walking, phone locked in a pocket: the track has no hole. Stopping the track removes the notification. The track is still there after a restart and can be shown | Done in code on Android (19/12/2026), checked on the emulator; the list of tracks came with I2. Ten minutes in a pocket on a real phone not checked |
| C5 | OSTIE-Maps, OSTIE | **Next (D-82).** The list of regions as a tree: countries or groups first (France, Benelux, Germany…), a sub-menu of regions under each, a country too heavy cut further; nothing installed at the start beyond the world map. May take several blocks (the tree in the catalogue and in the app; then the French regions built). France by regions in the catalogue, drawn from BD TOPO (several départements in one region, D-52), with RGE ALTI relief and contours; the list of the app grouped by country (F-27) | Pick a French region outside Moselle in the list; it comes with its relief and contours | **C5a done in code** (the tree in the catalogue and the app, with today's regions, `OSTIE-Maps` #12); **C5b measured** (Grand Est from BD TOPO in 5 h 35 min, nothing published, `OSTIE-Maps` #13; the proposal for the rest of France waits for Hugo, see *Open questions* in `STATUS.md`); **C5c done in code** (the elevation grid fetched 3 blocks at a time, the contours in strips, `OSTIE-Maps` #14; Grand Est contours to be measured on the PC); next: the build of the French regions, one job per region and only what changed |
| C3 | OSTIE-Maps | Contours and hillshade for Metz – Luxembourg (LiDAR and RGE ALTI in one grid), then Provence; sizes and build times measured; Normandie decided on these figures (F-27) | Download each region again: contours on both sides of the border | Closed without a build (D-95): covered by the regions of C5 |
| C9 | OSTIE-Maps | Other countries from OpenStreetMap in the same style, with base map and hillshade: Belgium, the Netherlands, Germany, Switzerland, Italy, Spain (D-79). Starts with a study per country (elevation source and licence, contours at 5 m or 10 m, size and build time of a region, how regions are cut); Hugo picks before the builds. Study of the elevation sources: [ADR 0007](adr/0007-elevation-sources-other-countries.md) (11/12/2026, proposed). Several blocks (F-27) | A German or Belgian region in the list, with its relief | To do |
| F1 | OSTIE | Field tools (D-91, ADR 0009): angles in mils (6400), back bearing, slope and which way it faces at the crosshair; the *What is shown on the map* page of Settings; each off until chosen. Both phones | Airplane mode: due east reads 1600 mil and its back bearing 4800 mil; the slope on a known steep side matches the measure's profile | Done in code on both phones (13/12/2026) |
| F2 | OSTIE | Sunrise, sunset, end of daylight, moon as pills; the *light for hunting* pill (± 1 h, offset changeable, off until chosen). Both phones | Airplane mode: the times for the day and the place match an almanac within 2 minutes | Done in code on both phones (13/12/2026) |
| F3 | OSTIE | Walking time (hiking clubs' rule), perimeter of an area, hunting symbols, rings around a point saved on the point. Both phones | A high seat with 100 and 200 m rings kept after a restart; a 6 km line with 400 m of climb reads about 2 h; a plot reads its perimeter and hectares | Done in code on both phones (13/12/2026) |
| U1 | OSTIE | Interface, fix 1 of the audit (D-93, pick 6): every colour and size once in the core, read by both phones, with a test; the iPhone takes Android's roles, sizes and corners | Nothing changes on Android; on iPhone secondary text is brighter; one colour changed in the core changes on both phones | Done in code on both phones (13/12/2026) |
| U2 | OSTIE | Fix 2 (picks 1, 7): states as the mock-up, red night's reds, targets of 48 or more, nothing half hidden, zoom buttons and Android's places for the buttons on iPhone | Outdoors with gloves the selected line is found at once; at night the panel reads and the dark is still there when looking up | Done in code on both phones (13/12/2026) |
| U3 | OSTIE | Fix 3 (picks 2, 3): words and numbers, sentence case, the accent's edges | The list of lines reads without explanation; no capitals; three digits for a bearing | Done in code on both phones (13/12/2026) |
| U5 | OSTIE | Fix 5 (pick 5): one set of drawn icons and symbols for both phones | The same drawings on both phones; a symbol made out in red night | Done in code on both phones, with the symbols of F3 (13/12/2026) |
| U4 | OSTIE | Fix 4 (pick 4): on the map as the mock-up drew it; and the map's own style: railways in stations and yards, motorways and slip roads, less heavy at a middle zoom (D-96) | A track along a stream, a measure across the grid, the same in red night | Done in code on both phones, with the shared style (13/12/2026) |
| F4 | OSTIE | A sector drawn from a point (two bearings and a distance), saved on the point, with "a drawing, not a safety device". Both phones | A sector 300° to 020°, 250 m, drawn and kept after a restart | Done in code on both phones (13/12/2026, format D-98) |
| iFR | OSTIE | The iPhone in French (D-97): every word in English and in French, Android's words as the reference; French decimals | iPhone set to French: every screen reads in French, with the words of the S7; no label cut | Done in code (#65 merged 13/12/2026) |
| F7 | OSTIE | Climb, descent and profile along a line or a recorded track; north lock by a long press on the compass (D-108). Both phones | Airplane mode: a drawn line with a known climb reads it, with its profile; the map no longer turns while locked, in landscape too | Done in code on both phones (16/12/2026) |
| F8 | OSTIE | Measures placed on the map with their circles, several at once, tied to a point if wanted; *Stand* leaves the menus; the symbols *Base* (a house) and *Camp* (a tent) (D-108, D-111). Both phones | Two measures with different circles on the map at once, kept after a restart | Done in code on both phones (16/12/2026) |
| F9 | OSTIE | Edit a drawn line or area at the crosshair: move, delete or add a point, go on from the end, undo (D-109). Both phones | A line of five points, one moved, one added, one deleted: its length and climb follow, and it is the same after a restart | Done in code on both phones (16/12/2026) |
| F5, F6 | OSTIE | Missions, prepared then followed (D-76), with itineraries of three kinds, main, alternative and return (D-110), the walking time and *back before dark*. Both phones; designed with the tablet, the mission travelling in the text to paste (D-92) | In airplane mode: a mission with a main and a return itinerary prepared without starting it, then started, followed to the end, and followed in reverse | Designed and accepted (D-113, [`DESIGN-missions.md`](DESIGN-missions.md)). Order: F5a, F5b, block 2 on Android, F6a, F6b, F6c. F5a and F5b done in code (19/12/2026); F6a (core `Following`, Android: Start, the banner, off the way, the mission panel, the end) done in code (19/12/2026); F6b (the same on the iPhone) done in code (23/12/2026); F6c (the mission in the text to paste) done in code on the core and Android (23/12/2026), the iPhone to follow |
| G1 | OSTIE | A screen that explains the app: the tools and the menus, shown at first start and readable again from the settings (D-114). Both phones | A fresh install opens on it; it is found again in the settings; every tool and menu of the app is in it | Done in code on the core and Android (23/12/2026), the iPhone to follow on the Mac |
| R0 | OSTIE | Routing study (F-28, D-69): which offline routing engine and which data (from the region files or a file of its own per region), size per region, speed on the Galaxy S7, licence. Ends in an ADR with options and a pick | Hugo reads the ADR and picks | To do |
| R1 | OSTIE, OSTIE-Maps | Routing (F-28), as picked in R0: a route along paths and roads from the position or the crosshair to a chosen point, with its length and climb, followed like *Go there*. May take more than one block; R0 says how many | In airplane mode on the Galaxy S7: a route of about 10 km on paths, in under 10 s, along real paths | After R0 |
| P0 | OSTIE, OSTIE-Maps | Places by kind, study (F-29, D-69): which kinds, from which data (BD TOPO, OpenStreetMap), how the names file carries them | Hugo reads the ADR, picks the kinds | To do |
| P1 | OSTIE-Maps, OSTIE | Places by kind (F-29), as picked in P0 | In airplane mode: the water points within 5 km, with distance and bearing; choosing one centres the map | After P0 |

**Interface rethink (D-62, D-64):** the mock-up (`mockup/index.html`, D-70 to D-72) is validated (D-73, D-74): its blocks I1 to I4 run now, before block 2, and lines and areas (L1, F-20) follow them (table above).

## Not in the plan now

**Parked by D-68** (in `BACKLOG.md`; each comes back with a word from Hugo):

| # | Block | Requirement |
| --- | --- | --- |
| 6 | Lines and areas | F-20 |
| 7 | Several sessions: create, name, open | F-16 |
| 8 | Giving a session as one `.ostie` file (D-47) | F-18 |
| 9 | GPX, KML and GeoJSON, in and out | F-18, F-20 |

**Shelved by D-67** (team mode: specs kept, no code; `specification.md`, *Shelved by D-67*):

| # | Block | Requirement |
| --- | --- | --- |
| 4 | Private or shared switch on a point (D-35, D-36) | F-17 |
| 5 | Session log screen (D-37) | F-22 |
| — | Everything of the former phase 3: group, positions, SOS, encryption, chat, transports, push-to-talk, radio silence, walkie-talkie | F-06 to F-14 |

**Also not in phase 2:** backup of everything with the device identity (D-47); measuring the budgets of D-18 (no new floor device chosen, D-46); a block of its own to split `MainActivity.kt` (backlog).

## Done

Detail and checks in [`STATUS.md`](STATUS.md). "Done in code" means CI is green and the emulator check passed; Hugo's check on the Galaxy S7 is listed there when still to do.

| # | Repo | Block | State |
| --- | --- | --- | --- |
| 0 | OSTIE | Contours on the map | Done (#37); seen on the Galaxy S7 |
| M1 | OSTIE-Maps | Release clean-up of *Publish maps* | Done (OSTIE-Maps #6) |
| M2 | OSTIE-Maps | Contours every 5 m (D-49) | Done (OSTIE-Maps #7), published |
| 1 | OSTIE | MGRS grid, menu, hillshade (F-15, D-44, D-48, D-49) | Done (#44); seen on the Galaxy S7 |
| C1 | OSTIE-Maps | Thionville – Metz from BD TOPO | Done (OSTIE-Maps #8); seen on the Galaxy S7 (D-52) |
| C4 | OSTIE | Style towards the 1:25,000 map (D-52) | Done (#51); approved on the Galaxy S7 |
| M3 | OSTIE-Maps | Style copy follows C4 | Done (OSTIE-Maps #9) |
| C2a | OSTIE | Several maps on the phone (D-53; was block 3) | Done in code |
| C2b | OSTIE | What a region is missing, updates, sizes (D-53) | Done in code |
| C6 | OSTIE | Expert switch (D-51) | Done in code (#63) |
| C6b | OSTIE | Usable over the lock screen (D-56) | Done in code |
| C2c | OSTIE | Two maps superposed (D-55) | Done in code (#66) |
| 1b | OSTIE | Measure panel and grid numbers (D-57, D-58) | Done in code |
| 1c | OSTIE | Menu, map buttons, Volume − (D-59) | Done in code (#72) |
| 1d | OSTIE | One look (D-59) | Done in code |
| A1 | OSTIE | Code audit (D-60, D-61) | Done (#76) |
| A2 to A7 | OSTIE | The audit's fixes (D-63) | Done in code |
| 1e | OSTIE | Lines-only edge, cut detail in words (D-62) | Done in code |
| M4 | OSTIE-Maps | Relief padded flat past a region's edge | Done (OSTIE-Maps #10), published |
| C7a | OSTIE | A map source from a file (D-54) | Done in code (#91) |
| C7b | OSTIE | A map made on a computer, MBTiles (D-54, F-26) | Done in code (#92) |
| C8 | OSTIE-Maps, OSTIE | How-to: your own maps | Done (#93); Hugo to follow it |
