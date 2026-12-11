# OSTIE — specification

*Open Source Terrain & Information Engine* (D-81; formerly *Open Source Tactical and Informational Exchange*)

First version 2 November 2026; rewritten 10 December 2026 for the course of D-67 (the best offline map app, team mode shelved) and Hugo's answers of the same day (D-68, D-69). Requirement numbers never change: a requirement that leaves the course is marked, not deleted.

## Purpose

OSTIE is an open source Android app that shows the most detailed map possible with no network, with the tools that go with a map and with one's own maps: what the OpenStreetMap-based map apps do, but faster and with one's own maps (D-67). It is meant for people who are not operators: someone who has never seen it must be able to use it without training, with gloves or the direction pad.

## What it does

- Shows an offline map from the moment it opens: a light world map built in, and the detailed maps of your regions, downloaded once, with hillshade and contours.
- Holds several maps at once, drawn together, updated on request, and one's own maps: a map made on a computer, a map source of another tool, an area cut from an open source.
- Gives my position, my heading, my track (recorded with the screen off), and the distance, bearing, profile and line of sight to any point.
- Records points with a symbol, finds places and addresses offline, shows the MGRS grid.
- Can be driven entirely with physical buttons or a gamepad, without touching the screen.
- Later: routes along paths and roads, and finds places by kind (D-69).

## What it does not do

- **No team mode** for now (D-67): no shared positions, chat, voice, mesh or radio. Its specifications stay below, marked *Shelved (D-67)*.
- **No server**: nothing to host.
- **No account**: no email, no phone number, no sign-up.
- **No online map**: a map source is cut into a file before use; nothing is streamed while the map moves (ADR 0005).
- **No Google**, and no tile server address in the app (D-29, D-65, D-66).
- **No video**, no 3D.
- **No public plugin API** before V1: functions are internal modules, registered in a registry that can evolve freely.

## Guiding principles

A function that breaks one does not go in.

1. **No server of our own.** Nothing to host or maintain. Maps are files published by `head0/OSTIE-Maps`.
2. **No account.**
3. **Open source, GPL-3.0 licence.**
4. **Offline first.** Everything works without any network; the network only fetches maps.
5. **Everything recorded as an event journal**, every object with a unique id, an author and a date (D-05). Kept as it is: it costs nothing solo and keeps the way back to sharing open.
6. **Usable without touching the screen.** Every screen can be navigated with arrows and buttons, one item selected at a time, with gloves. Touch remains possible, never required.
7. **Modules, an internal registry.** No public API before V1.
8. **Simple and maintainable for the long term.** An official language, few dependencies, a core testable on its own.

## Main functions

Each requirement has a number and a verifiable criterion: it is done when the criterion passes on an ordinary Android phone. State: *Kept* (in the course), *New* (added on 10/12/2026), *Parked (D-68)* (out of the plan, in `BACKLOG.md`), *Shelved (D-67)* (team mode: spec kept, no code).

### In the course

| No. | Function | Requirement | Acceptance criterion | State |
| --- | --- | --- | --- | --- |
| F-01 | Map | Topographic map available offline. A light world map (zoom 5, about 1:10,000,000: countries, coasts, large cities, main roads) ships inside the app, so it never opens on an empty screen. At first launch, the user picks a region from the OSTIE catalogue (Luxembourg suggested) and downloads it once over Wi-Fi or mobile data; a map file received from someone else opens with "Open with OSTIE". Once on the phone, a map never expires and needs no network. Relief (hillshade, contours) is part of the region maps; satellite comes through map sources (F-24). Several maps are drawn at once (D-53) | Airplane mode on: the map shows in under 3 s after opening; getting a region map takes one choice and one button | Kept, V0.1 |
| F-02 | Position | My position, my heading, my track. The track keeps recording with the screen off and the phone in a pocket; recorded tracks can be listed and shown again (D-64, point 8) | Position shown outdoors in under 30 s after the GPS starts; ten minutes of walking with the phone locked give a track without a hole | Kept, V0.1 |
| F-03 | Point of interest | Drop a point here or at the centre of the map, with a type, one line of text and a photo. A light crosshair marks the centre of the map; its position (full MGRS, plus the short reference when unambiguous, F-15) is shown in a corner and follows the map. Altitude joins it once maps carry elevation data (D-19) | Point dropped with 1 button press, without touching the screen | Kept, V0.1 |
| F-04 | Navigation | To a chosen point (search result, own point or the crosshair): an arrow that turns with the phone, the bearing in magnetic degrees (the figure a hand compass shows; declination from the World Magnetic Model, computed offline), the straight-line distance; height gain and loss on the straight line once maps carry elevation (D-19). Degrees only. A route along paths and roads is F-28 (D-69) | Distance and bearing update continuously while moving; the bearing matches a hand compass within 2° | Kept, V0.1 |
| F-05 | Controls | The whole app with buttons or a gamepad | Every screen can be navigated with arrows and buttons; no action requires touch | Kept, V0.1 |
| F-15 | Grid | MGRS always in the background. Adaptive display: wide view = full MGRS, 10 km lines; medium view = 1 km squares in short reference ("47 12"); close view = sub-squares numbered 1 to 9, Squad style ("47 12-7"). Full reference shown as soon as there is an ambiguity (change of 100 km square or of UTM zone) | A short reference converts to full MGRS without error; a point given as "47 12-7" is found on the map in under 10 s | Kept, V0.1 |
| F-19 | Measure | Distance and bearing between two points; range rings around a point; elevation profile and line of sight along the measure (D-43) | Distance within 1 % and bearing within 1° of a reference tool; done with buttons only | Kept, V0.1 |
| F-21 | Search and go to | A magnifier opens a search that reads, typed or pasted: full MGRS, the short reference near the current view, decimal latitude/longitude, degrees-minutes-seconds; and names: the user's own points, then the places of the downloaded regions (towns, villages, summits…) from a names file published with each region map. The same file holds the streets and house numbers of the region, so an address is found too ("31 route de Peppange à Bettembourg"; added 15/11/2026). Offline only: no online search, nothing leaves the phone. The chosen result centres the map under the crosshair | Map centred on the right point; an ambiguous short form lists its candidates; a place of the region is found by name in airplane mode; an address of the region is found in airplane mode, or its street when the house number is not in the data | Kept, V0.1 |
| F-23 | Coordinate formats | Choose how positions are shown: MGRS (default), decimal latitude/longitude, degrees-minutes-seconds. From any point, copy or share its position in any of these formats. MGRS stays the reference grid (D-10): the setting only changes the text shown | A point's position is copied or shared in any of the three formats in two button presses; the three formats designate the same place within 1 m | Kept, V0.1 |
| F-24 | Map sources | Add a map source by its server address (satellite, other open data), or from a map source file of Mobile Atlas Creator or ATAK (D-54). The app ships with no address (D-65); the OSTIE region catalogue is only the default source. Expert mode (D-51) | A source added by address or by file shows its tiles once cut (F-25); removing it leaves already downloaded maps in place | Kept, V0.1 (D-29) |
| F-25 | Cut an area | Draw a rectangle and download only that area from a source, up to the most detailed level the source has; or cut a piece of a map already on the phone to give to someone. Before downloading, show the estimated size and the warnings: the source sees the exact area, rights depend on the source, the source may disappear (what is downloaded stays) | A 10 km × 10 km area is cut and shown offline; the size estimate is within 20 % of the real size | Kept, V0.1 (D-29) |
| F-26 | One's own maps | A map made on a computer opens on the phone: an MBTiles file of image tiles (Mobile Atlas Creator, QGIS, GDAL) is converted into the usual map file, offline; a PMTiles file opens as it is. The guides explain the routes step by step (D-54, ADR 0005, C7b, C8). Expert mode | An MBTiles file made on the PC shows on the phone, offline, beside the other maps | New (done in code, C7b) |
| F-27 | Map coverage | The most detail possible where the data is open. France by regions drawn from BD TOPO with hillshade and contours from RGE ALTI (D-52); Luxembourg from its LiDAR; other countries from OpenStreetMap in the same style, with the best open elevation found for each. To start with: France, Belgium, the Netherlands, Luxembourg, Germany, Switzerland, Italy, Spain. Contours every 5 m where an open elevation model allows it, every 10 m otherwise. The catalogue lists regions grouped by country; this list is the default way to have a map, one's own maps come second (D-79) | A French region outside Moselle and a region of another country are picked in the list and come with their relief | New |
| F-28 | Routing | A route along paths and roads from the position or the crosshair to a chosen point, computed on the phone with no network, shown on the map with its length and its climb; it can be followed like F-04. Engine and data to be chosen in a study, with Hugo's OK before any code (D-69) | In airplane mode, a route of 10 km on paths is computed in under 10 s on the Galaxy S7 and follows real paths | New, after F-27 (D-69) |
| F-29 | Places by kind | Find places of a kind around the crosshair, offline: summits, huts and shelters, water points, car parks, viewpoints… The list of kinds and where the data comes from (the names file of each region, from BD TOPO and OpenStreetMap) are settled in a study (D-69) | In airplane mode, the water points within 5 km are listed with their distance and bearing; choosing one centres the map on it | New, after F-27 (D-69) |
| F-30 | Elements as a text to paste | Chosen elements of a mission (points, lines, areas) are turned into one block of text, copied or sent by any messaging app; pasting it in OSTIE on another phone recreates them. No server, nothing live (D-75) | Ten points copied on one phone and pasted on another, in airplane mode on the receiving side: the ten points are there, same place, name and symbol | New, after lines and areas (D-75) |

### Parked by D-68

Not in the plan for now; each entry is in `BACKLOG.md` and comes back with a word from Hugo.

| No. | Function | Requirement | Acceptance criterion | State |
| --- | --- | --- | --- | --- |
| F-16 | Sessions | Create, name, resume several sessions (area, map, points, notes, tracks, measures); everything is recorded as an event journal. Today the app keeps one session | App killed then restarted: the session comes back identical | Parked (D-68) |
| F-18 | Export / import | Session exported as one file, imported by someone else; GPX, KML, GeoJSON import and export | A file sent by messaging app recreates the session identically at the recipient's | Parked (D-68) |
| F-20 | Draw | A line or an area with a name and a colour (route, boundary, danger zone) | A 4-point area drawn in under 30 s; exported to KML and GPX without loss | Parked (D-68) |

### Shelved by D-67: team mode

Kept as written so that coming back costs nothing. No code is written for them. F-17 and F-22 serve sharing and radio traffic first, and go with them (D-68).

| No. | Function | Requirement | Acceptance criterion | State |
| --- | --- | --- | --- | --- |
| F-06 | Group | Turn a session into a group, invite by QR code or link, assign leader and member roles | A new member joins in under 1 minute, without creating an account, and receives the shared history | Shelved (D-67); was V0.2 |
| F-07 | Positions | Members' positions live | A member's position visible to the others in under 10 s on local Wi-Fi | Shelved (D-67); was V0.2 |
| F-09 | SOS | Priority alert with position, sent on every channel at once | 1 long press on a button triggers the alert at every reachable member | Shelved (D-67); was V0.2 |
| F-11 | Encryption | Every message encrypted with the group key | A relay or a third party on the network reads neither position nor text | Shelved (D-67); was V0.2 |
| F-08 | Collaboration and chat | Live shared map (everyone's points, tracks, notes), text messages with read receipt | A point dropped by a member appears at the others'; two simultaneous edits do not overwrite each other | Shelved (D-67); was V0.3 |
| F-10 | Transports | Sending through the first available channel: local Wi-Fi or OpenMANET mesh, mobile network, Meshtastic or MeshCore (D-28) | Cutting a channel in use loses no message, which goes out through the next one | Shelved (D-67); was V0.3 |
| F-12 | PTT | Live voice on the OpenMANET mesh, voice messages over the internet | Speech heard by the group as long as the PTT button is held | Shelved (D-67); was V0.4 |
| F-13 | Radio silence | A switch cuts every transmission of the app | Switch on: no packet sent by the app | Shelved (D-67); was V0.4 |
| F-14 | Walkie-talkie | Text and positions through a walkie-talkie's audio, Rattlegram style | Message received between two phones each connected to a walkie-talkie | Shelved (D-67); was later |
| F-17 | Visibility | Every object is private or shared; private by default | A private object is never sent, whatever the channel | Shelved (D-67, D-68); was V0.1 |
| F-22 | Session log | Timestamped, readable log of everything that happened: object changes (before → after, rebuilt from the event journal) and radio traffic (sent/received, type, channel, size, from whom). Shown in the session menu, exportable as text for debriefing. Stays on the device. Size-capped: when nearly full, a warning offers two choices: keep rolling (oldest entries overwritten) or save to a file and start fresh. Never rolls over silently. Clearing the log never touches the session itself. Its format and core code are done (phase 1, `formats/session-log.md`); the screen is not | Any change or packet appears in the log within 1 s; a full day of logging stays under 5 MB on the Galaxy S7 | Shelved (D-67, D-68); was V0.1 (changes), V0.2 (radio) |

## Technical choices

| Topic | Choice | Why |
| --- | --- | --- |
| Language | Kotlin, Android first | Official Android language, maintained for the long term; physical buttons, Bluetooth, USB and gamepads natively |
| Core | Common Kotlin module (Kotlin Multiplatform): event journal, sessions, grid, maps, search, module registry | Testable on its own; reusable on iPhone |
| Map | MapLibre, one PMTiles file per map | Open source, offline, one file to copy |
| Base map | BD TOPO in France (D-52), OpenStreetMap elsewhere (Protomaps), one tile schema and one style for both | Most detail where the data is open; the border is invisible on screen; BD TOPO under the open Etalab 2.0 licence (SCAN 25 is not open) |
| Relief | Most precise open elevation data: IGN RGE ALTI, Luxembourg LiDAR, Copernicus elsewhere; hillshade and contours generated once (D-19, D-49) | Open data |
| Imagery | Cut by the user from open sources listed in the guides (D-65, D-66); none in the catalogue for now | The user chooses the source; nothing to host |
| Map style | Towards the 1:25,000 map (D-52, block C4) | Clean, readable rendering |
| Symbols | Short icon set (danger, rally point, resource, vehicle, person, water…), each mapped to its NATO APP-6 / MIL-STD-2525 equivalent | Simple on screen |
| Rejected | Flutter, React Native | Plugin ecosystems that move too fast for a project maintained for years |

## Hardware

OSTIE runs on any recent Android phone with GPS and compass. The floor is the Galaxy S7 (D-18). Controls can step up from the phone's keys:

| Step | Hardware | Controls |
| --- | --- | --- |
| 1 | Off-the-shelf Android phone (GPS, compass) | Volume keys + screen |
| 2 | Same phone + a gamepad that clamps around it (Razer Kishi type, €80 to €150) | 2 sticks, A/B/X/Y |
| 3 | Phone in a home-made rugged grip: Raspberry Pi Pico + GP2040-CE, Hall-effect sticks, IP67 push buttons, built-in battery. Postponed | 2 sticks, A/B/X/Y, back, home, fn |

## Order

The order is in [`PLAN-phase2.md`](PLAN-phase2.md) (D-68, D-69):

1. **Done:** map, several maps, style, relief and contours, measure with profile and line of sight, points and symbols, search, grid, one's own maps.
2. **The track** recorded with the screen off, and shown again (F-02).
3. **More map:** France by regions, the border region with relief, other countries (F-27).
4. **Routing and places by kind** (F-28, F-29), each after a study Hugo picks from.
5. **Later, unordered:** the parked functions (F-16, F-18, F-20), iPhone, and team mode if it ever comes back.

## Team mode reference (shelved by D-67)

Kept as written on 02/11/2026; nothing below is planned.

### Limits

| Topic | Limit | Consequence for OSTIE |
| --- | --- | --- |
| Internet without a server | Two phones on 4G cannot reach each other directly | Through public Nostr relays: no server of our own, messages unreadable by the relay. Alternative: peer-to-peer Tor, slower |
| Meshtastic throughput | A few hundred bytes per message, a few messages per minute | Positions and short text only, no voice or photo |
| HaLow EU | 25 mW, 1 MHz channels, 2.8 % transmit time per node | Positions, text and a little PTT; sparing traffic required |
| Voice | Live voice needs throughput and low latency | Live PTT on the mesh only; voice messages over the internet; nothing on Meshtastic |
| Android | An app cannot turn off the system's 4G or Wi-Fi | Radio silence limited to the app's own transmissions; true airplane mode only on a rooted phone |
| iPhone | Multicast needs a special authorisation from Apple | Android first; iPhone afterwards, if the authorisation is granted |
| Walkie-talkies | The choice of radio and band is the user's | The app shows a reminder (a Baofeng is not PMR446-approved) without imposing anything |
| Battery | GPS and radio running continuously drain a phone in a few hours | Adjustable position send rate; power-saving mode |

### Architecture

Every function produces the same short message, encrypted with the group key; the core sends it through the first available channel, in this order of preference:

1. Local Wi-Fi, MANET mesh: positions, chat, live PTT.
2. Mobile network, Nostr: positions, chat, voice messages.
3. Meshtastic or MeshCore LoRa (D-28): positions, short text.
4. Walkie-talkie audio: text and positions, slow.

Adding a channel touches nothing else. The group invitation (QR or link) carries the key and the channel settings.

**Event journal.** A session is a sequence of events signed by their author (create, edit, delete an object). The displayed state is rebuilt from the journal. Receiving the same event twice, or receiving events out of order, does not change the result: that is what makes synchronisation reliable over radio. Catching up on a full history goes through Wi-Fi or the internet; Meshtastic only carries live traffic.

**Module registry.** Every function registers at start-up with its object kinds, its layers, its button actions and its message types. An unknown event type is kept and relayed without being understood.

**Formats.** CoT for import and export with ATAK; a compact format over the radio (`docs/protocol/`, ADR 0003, ADR 0004). OmniTAK-Android (Apache 2.0) was the candidate for the Meshtastic client.

### Former versions

V0.2 Group (group, invitation, roles, positions, SOS, encryption); V0.3 Collaboration (shared map, chat, channels); V0.4 Voice and discretion (PTT, radio silence); later: walkie-talkie modem, commander mode (a group of leaders that sees the other groups through their leaders).

### Open questions left with it

- Meshtastic-style QR invitation: include the group settings (channels, grid layer)?
- Nostr or Tor for the mobile network?
- Walkie-talkie ↔ phone cable: which connectors (Kenwood 2-pin, jack), and VOX or PTT driven by the app?

## Open questions

- Local session storage: one file per session (today) or an SQLite database? Only matters if several sessions (F-16) come back.

## Sources

- [OmniTAK-Android](https://github.com/engindearing-projects/OmniTAK-Android), [TAKAware](https://github.com/flighttactics/TAKAware)
- [Meshtastic on OpenWrt](https://meshtastic.org/docs/meshtasticd/openwrt/)
- [OpenMANET](https://openmanet.github.io/docs) and its repositories (openmanetd, firmware, enclosures), read on 02/11/2026
