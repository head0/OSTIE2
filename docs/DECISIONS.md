# Decisions

One entry per structural decision. An accepted entry is never edited: a new entry replaces it.

Statuses: **accepted**, **proposed** (to be validated), **replaced**.

---

### D-01 — GPL-3.0 licence · accepted · 02/11/2026
**Choice:** GPL-3.0.
**Why:** OSTIE uses the Meshtastic formats (GPL-3.0 protobufs) and targets OpenMANET (GPL-3.0). Every derivative stays open.
**Rejected:** Apache 2.0 (incompatible with the Meshtastic protobufs; would allow a closed derivative).

### D-02 — Android first, in Kotlin · accepted · 02/11/2026
**Choice:** native Android app in Kotlin; core in pure Kotlin, reusable on iPhone later.
**Why:** official language, maintained for the long term; physical buttons, USB, Bluetooth and gamepads natively. On iPhone, multicast needs an authorisation from Apple.
**Rejected:** Flutter, React Native (plugin ecosystems too volatile for a project maintained for years).

### D-03 — Start from scratch · accepted · 02/11/2026
**Choice:** new code; only the Meshtastic client of OmniTAK (Apache 2.0) may be reused.
**Why:** OmniTAK has 83,000 lines and 18 screens, reproduces ATAK and exchanges nothing without a TAK server.
**Rejected:** fork of OmniTAK, fork of ATAK-CIV.

### D-04 — No server, no account · accepted · 02/11/2026
**Choice:** no infrastructure to host; identity = a key pair generated on the phone.
**Why:** nothing to maintain, nothing to take down, no personal data collected.
**Consequence:** over the internet, traffic goes through interchangeable public relays (Nostr or Tor, see open questions).

### D-05 — Event journal (local-first) · accepted · 02/11/2026
**Choice:** a session is a journal of events; the state is rebuilt from it. Each field: the most recent value wins (hybrid logical clock). Deletion is final.
**Why:** solo is designed as already shared; duplicates and disorder have no effect, which radio requires.
**Rejected:** a "current state" database synchronised afterwards (turning solo into group would mean a rewrite).

### D-06 — Private by default · accepted · 02/11/2026
**Choice:** every object is private or shared, private by default. A private object never leaves the device.
**Why:** one explores and takes notes for oneself; sharing is a deliberate act.

### D-07 — Internal module registry, no public API before V1 · accepted · 02/11/2026
**Choice:** each function is a registered module (object kinds, actions, events); unknown events are kept and relayed.
**Why:** the structure of a plugin system without a contract to maintain; the public API will come once the registry has proved itself.
**Rejected:** a public plugin API from the start (contract frozen too early, security of positions).

### D-08 — One message format, several transports · accepted · 02/11/2026
**Choice:** the core produces messages, channels only see bytes; sending goes through the first available channel.
**Why:** adding a channel touches nothing else.

### D-09 — MapLibre + PMTiles map · accepted · 02/11/2026
**Choice:** one PMTiles file per area, placed on the phone; style inspired by the IGN Plan Classique; BD TOPO in France, OpenStreetMap elsewhere.
**Why:** offline, a single file, no import menu (counter-example: ATAK).

### D-10 — MGRS is the only reference system · accepted · 02/11/2026
**Choice:** MGRS is the one true grid. The short "47 12-7" grid (km square + 1–9 keypad) is only an optional display layer drawn on top, derived from MGRS, to make positions easy to say out loud. Full MGRS shown whenever the short form is ambiguous.
**Why:** one system underneath, nothing to keep in sync; the layer helps non-specialists without replacing the standard.

### D-11 — Everything in English · accepted · 02/11/2026
**Choice:** code, comments, docs and specification in English. Existing French files are translated when next edited.
**Why:** anyone can pick the project up.

### D-12 — Established libraries over custom code · accepted · 02/11/2026
**Choice:** kotlinx.serialization for formats, a maintained MGRS library (NGA mgrs-java, to be checked); keep in-house only what is specific to OSTIE.
**Why:** less code to maintain. Replaces the hand-written JSON and MGRS conversion of the skeleton.

### D-13 — UI in Jetpack Compose · accepted · 02/11/2026
**Choice:** Compose rather than the old Android view system.
**Why:** current standard, what an Android developer joining the project knows.

### D-14 — Standard symbols · accepted · 02/11/2026
**Choice:** a short set of map icons, each mapped to its NATO APP-6 / MIL-STD-2525 code.
**Why:** simple for non-specialists, correct for anyone using ATAK.

### D-15 — CoT for interop, compact format on the radio · accepted · 02/11/2026
**Choice:** Cursor on Target (CoT) for import/export with the TAK ecosystem; a compact binary format for radio messages.
**Why:** no invented exchange format; CoT XML does not fit a Meshtastic packet.

### D-16 — Scope = the common denominator of tactical map tools · accepted · 02/11/2026
**Choice:** offline map and layers, position and track, coordinates (show and type in), markers, measure, draw, navigate to, team positions, messages and alerts, standard import/export. Nothing else before V1.
**Rejected:** line of sight, elevation profiles, 3D, video, medevac forms, fire support, plugins.

### D-17 — Portable by design (Kotlin Multiplatform) · accepted · 02/11/2026
**Choice:** the core (events, sessions, MGRS, formats, module registry) is common Kotlin with no Android or Java APIs. Everything platform-specific (GPS, compass, buttons, storage, radios) sits behind small interfaces implemented once per platform. File and message formats are documented in `docs/formats/` so any other implementation can interoperate.
**Why:** an iOS version (solo mode first) reuses the core as is; only the platform layer and the UI are written again.
**Consequence:** exception to D-12 for MGRS: NGA mgrs-java is Java-only; unless a maintained multiplatform MGRS library turns up, our small, tested MGRS code stays in the common core.

### D-18 — Galaxy S7 is the performance floor · accepted · 02/11/2026
**Choice:** every performance budget is measured on a Samsung Galaxy S7 (2016, 4 GB RAM) running LineageOS 19.1 (Android 12L). Minimum supported Android version: 12 (API 31). Reference devices: Galaxy Tab Active5 (preparation tablet), Pixel 9a and iPhone 16e (field devices).
**Why:** if it is good enough on the S7, it is good on anything newer. Old-phone lag usually comes from rendering too much and loading over the network; OSTIE does neither.
**Consequences:** offline PMTiles only, never network tiles; a lean map style (few layers, no 3D, sparse labels); vector tiles capped at zoom 15 and over-zoomed beyond; satellite as pre-rendered raster tiles; Android baseline profiles for fast start-up; no decorative animation.

### D-19 — Map content: IGN-style topo, contours, hillshade · accepted · 02/11/2026
**Choice:** a topographic base in the style of the IGN map (BD TOPO in France, OpenStreetMap elsewhere, one style); contour lines as lightweight vector lines; hillshade as pre-rendered raster tiles. Elevation from the most precise open data available: IGN RGE ALTI in France, the Luxembourg LiDAR terrain model in Luxembourg, Copernicus 30 m elsewhere.
**Why:** enough to navigate on foot; contours as vectors and shading as images stay light on the Galaxy S7 (D-18).
**Missing features on the map** (a building, a track): the user draws them (F-20); they are ordinary session objects, private by default.

### D-20 — Privacy and security by design · accepted · 02/11/2026
**Choice:**
- *In transit:* every message is end-to-end encrypted with the group key using AES-256-GCM (encryption plus tamper detection) and signed by the sender's device key (Ed25519). An interceptor sees that data passes, its size and timing, but not its content or author. Applied on every channel, on top of whatever the channel already does (Meshtastic's own encryption is not authenticated).
- *At rest:* sessions live in the app's private storage, protected by the phone's own encryption. Exported `.ostie` files are encrypted (group key, or a passphrase in solo mode).
- *Private by default:* private objects never leave the device (D-06).
- *Keys:* the group key travels only in the invitation QR code or link; removing a member rotates the key.
- *No custom crypto:* standard primitives through maintained libraries (Google Tink on Android, CryptoKit on iOS); independent review before the first group release (V0.2).
**Limits:** traffic analysis (who talks when) is not hidden. Encryption is not allowed on amateur radio bands: the talkie transport (F-14) must be able to send in clear when the user is on a ham frequency, with a visible warning.

### D-21 — The core is single-threaded · accepted · 03/11/2026
**Choice:** the core (sessions, clocks, journal, transport router) has no locks. The app uses each session and the router from one thread only (the main thread in V0.1).
**Why:** locks are platform-specific (`@Synchronized` is JVM-only, D-17), and one thread is enough for a handful of people and a few messages per minute. Removes a class of bugs instead of guarding against it.
**Consequence:** when radios arrive (V0.2+), received bytes are handed to that one thread before touching a session. The queue may serve some messages first (SOS before positions) without changing this decision.
**Rejected:** locks (deadlock risk, needs a multiplatform library); an immutable session swapped on every change (more memory and work per change, heavy on the Galaxy S7). Either can replace this later without changing any file or message format.

### D-22 — Keep our MGRS code · accepted · 03/11/2026
**Choice:** the MGRS and UTM conversion stays our own common Kotlin code (as allowed by D-17).
**Why:** the one maintained multiplatform candidate found, GeoGeometry (jillesvangurp, MIT, releases in 2026), is published on its author's own Maven repository rather than Maven Central, is a large geometry library of which we would use one file, and its MGRS part started as a self-described untested draft. Ours is ~400 lines, tested against GeoTrans reference values, and handles the short-grid ambiguity at the 6° E zone boundary (F-15), which needs a projection into a forced zone.
**Revisit if:** a small, maintained multiplatform MGRS library appears on Maven Central.

### D-23 — Maps come from an OSTIE region catalogue, downloaded in the app · accepted · 03/11/2026
**Choice:** our GitHub job builds one map file per region (Luxembourg first, then French regions…) and publishes them with a small list. The app offers them at first launch (Luxembourg suggested); maps stay on the phone until the user deletes them, and updating is the user's choice. A light world map (zoom 5, measured at 15 MB) ships inside the app. Any PMTiles file, including the user's own maps, opens with "Open with OSTIE".
**Why:** no tools needed, no server of our own (any static host can replace GitHub), the host only sees which region was taken, and the phone works after months in a bag. The world map keeps the app useful offline from the first second; zoom 6 (45 MB) would break the 50 MB budget.
**Rejected:** cutting areas on the fly from Protomaps' daily builds (a third-party service, files deleted after a week, reveals the exact area); asking users to build maps; reading GeoTIFF or GeoPDF in the app (too heavy for the Galaxy S7: they are converted on a PC, recipe in `tools/map`).
**Later:** map sources added by address (F-24, satellite included) and cutting an area (F-25).
**Refines D-09:** downloading a region is not an import menu.

### D-24 — No outside address written in the code · accepted · 03/11/2026
**Choice:** every outside address (map catalogue, map sources, later relays) is a setting with a default value, kept in one place.
**Why:** a fork points to its own catalogue by changing one line, and a user can switch source without waiting for a new version. Nothing depends on a single host staying alive.

### D-25 — Map labels show local names · accepted · 03/11/2026
**Choice:** place, water and street names are shown as written on the spot (OpenStreetMap `name`), whatever the phone's language: Thionville stays Thionville on a German phone. Labels stay sparse (D-18): places by importance, water names from zoom 10, street names from zoom 15. Fonts (Noto Sans regular and italic, Latin, Greek and Cyrillic only) ship inside the app.
**Why:** the name on the map matches the signs, and everyone in a group sees the same name for the same place, which is what matters on the radio.
**Rejected:** names in the phone's language (two members could read two names for one place); downloading fonts (breaks offline use).

### D-26 — No what3words · accepted · 04/11/2026
**Choice:** OSTIE does not use what3words, neither to show nor to read positions.
**Why:** a closed, patented system (contrary to D-01 and the manifesto, points 8 and 10) whose conversion needs its online API or a paid offline kit (contrary to D-04 and point 2), whose owner has had an open implementation taken down; words misheard on the radio can point anywhere, with no hierarchy to notice it. The short grid reference ("47 12-7", D-10) already gives positions that are easy to say, on top of MGRS.
**Instead:** for emergency services, F-23 gives latitude/longitude. If an open short code is ever needed, Plus Codes (open source, computed offline) are the candidate.


### D-27 — Typing text: on-screen keyboard, driven with arrows once there are arrows · accepted · 14/11/2026
**Choice:** where text must be typed (search F-21, later point names F-03), OSTIE uses the phone's on-screen keyboard, by touch. When a case or sleeve with arrow keys exists, an on-screen keyboard will be driven with the arrows and a confirm button, like a keyboard on a game console with a gamepad.
**Why:** typing coordinates or a name needs a keyboard; the phone's own keyboard costs nothing and everyone knows it. An arrow-driven keyboard only makes sense once the hardware with arrows exists.
**Refines F-05:** for now, typing text is the one action that needs touch; everything else stays doable with buttons.

### D-28 — MeshCore is a radio channel like Meshtastic · accepted · 15/11/2026
**Choice:** MeshCore joins the LoRa channels, at the same rank as Meshtastic: one more transport behind the same interface (D-08), reached over Bluetooth through MeshCore's companion protocol. The compact radio message (D-15) belongs to OSTIE and depends on neither radio: it must fit in the smaller packet of the two, and each transport only wraps it. OSTIE does not write an ATAK plugin for MeshCore: the bridge to the TAK world stays the CoT import/export (D-15).
**Why:** MeshCore is spreading next to Meshtastic and has no ATAK plugin; an OSTIE that speaks both, and exports CoT, is the building block between them. MeshCore is MIT-licensed, compatible with GPL-3.0 (D-01). Its binary datagrams carry no sender and no time: OSTIE messages are already signed and stamped (D-20).
**To check on real hardware before anything is frozen:** the usable payload of a MeshCore packet (sources read on 15/11/2026 give 172 or 184 bytes), and the state of the companion protocol, whose documentation says it is still moving. A Kotlin Multiplatform library exists (MeshCoreKmp): to assess, licence included.
**When:** with the other transports (V0.3). Nothing is coded before.

### D-29 — Getting maps: one "Maps" screen, four ways in, no map server of our own · accepted · 16/11/2026
**Choice:** getting maps stays in OSTIE, on one "Maps" screen whose only job is to put map files in the maps folder; the rest of the app only reads that folder. Four ways in, all ending in the same kind of file:
1. **Import a file** made elsewhere (Android: "Open with OSTIE"; iPhone: Files app, AirDrop or Finder), with the full procedure in the guide and the `OSTIE-Maps` scripts to make one's own maps on a computer.
2. **Download a ready-made region** from a catalogue (the `OSTIE-Maps` one by default, any address, D-24).
3. **Add a map source by its address** and cut an area from it (F-24 + F-25), ATAK style: OSTIE fetches the tiles of the area and stores them offline. OSTIE ships no address but its own catalogue; a source added by the user is the user's choice, shown with one short line: "check the provider's terms of use".
4. **At first launch**, offer to download the area around the user, after asking, saying that the server will see the area asked for.
**Why:** a region built in advance for every area does not scale, and a planet hosted by us would be one more thing to run. Sources added by address serve their own tiles, so there is nothing to host. Keeping it in one app avoids a second app on two platforms (an iPhone app cannot read another app's files without a shared container). The split is kept in the code instead: if a store ever objects to sources added by hand, the "Maps" screen can become an app of its own.
**Limits:** most sources added by address give images, not vector maps: search by name only works on OSTIE's vector regions (names file). Google's terms forbid storing its tiles offline; OSTIE never ships its address.
**Refines F-24, F-25:** both move to V0.1, in the order of the list above. The warnings of F-25 shrink to the size estimate and the one line on terms of use.
**Rejected:** a separate "OSTIE Maps" app (two apps on two platforms for one job); hosting a copy of the planet (not needed with sources by address, can come back if vector maps for any area are wanted).

### D-30 — Maps are built from any source into one tile schema · accepted · 08/12/2026
**Choice:** every source (OpenStreetMap, IGN BD TOPO, later others) is converted into the tile layers `style.json` already reads; Planetiler with one mapping file per source; OpenStreetMap regions keep the Protomaps extract. Luxembourg stays on OpenStreetMap.
**Full record:** [`adr/0001-map-build-pipeline.md`](adr/0001-map-build-pipeline.md). **Refines** D-09, D-19, D-23.

### D-31 — Contours are built in advance; elevation from the finest open source · accepted · 08/12/2026
**Choice:** one vector contours file per region, listed in the catalogue; elevation through GDAL from the Luxembourg LiDAR, IGN RGE ALTI or Copernicus; the relief file format does not change. The hillshade is drawn on the phone from the relief file (this replaces "pre-rendered raster tiles" in D-19).
**Full record:** [`adr/0002-contours-and-elevation-sources.md`](adr/0002-contours-and-elevation-sources.md). **Refines** D-19.

### D-32 — Crypto envelope: sign, then seal · accepted · 08/12/2026
**Choice:** Ed25519 signature inside AES-256-GCM, random 96-bit nonce, HKDF-SHA256 sub-keys from the invitation secret, PBKDF2 for a solo passphrase; Tink and CryptoKit through their raw primitives; test vectors checked in CI with Tink.
**Full record:** [`adr/0003-crypto-envelope.md`](adr/0003-crypto-envelope.md). **Refines** D-20.

### D-33 — Radio messages are Protocol Buffers · accepted · 08/12/2026
**Choice:** proto3, one `ostie.proto` versioned with the protocol spec.
**Full record:** [`adr/0004-message-encoding.md`](adr/0004-message-encoding.md). **Refines** D-15.

### D-34 — Way of working from 08/12/2026 · accepted · 08/12/2026
**Choice (Hugo):** work is planned in `docs/PLAN-*.md` and approved once; independent workstreams then run in parallel, each on its own branch and pull request with written acceptance tests. Claude reviews and merges when CI is green, and reports what changed. `docs/STATUS.md` is the current state (it takes over from `NEXT.md`, kept as history), `docs/BACKLOG.md` holds parked ideas, long decision records live in `docs/adr/` with a pointer here.
**Replaces** the step-by-step validation and "Hugo merges" rules of `HANDOFF.md`. Decisions that are expensive to reverse still wait for Hugo's OK.
**Also confirmed by Hugo on 08/12/2026:** D-22 stands (own MGRS code, now checked against two reference libraries); the name is *Exchange*; phase-1 gaps come first, and solo-mode app work is allowed when it moves things forward.

### D-35 — Un-sharing reaches the others · accepted · 08/12/2026
**Choice (Hugo):** when a shared object is made private again, the others are told and it disappears from their phones; the owner keeps their copy.
**Why:** before, the others kept the object for ever and never learned it was withdrawn: a group could walk to a camp that no longer exists.
**Limit:** this is cleaning up, not erasing. Someone may already have seen or copied it, and a phone that is off learns it later.
**Rejected:** leaving it and only warning "others keep their copy".

### D-36 — Who decides what is shared: the creator, and the leader above everyone · accepted · 08/12/2026
**Choice (Hugo):** roles are set once, when the group is created (F-06). A member shares their own points and takes their own back, and cannot change anyone else's. The leader can withdraw any shared object from the group; it changes on every phone and nobody can undo it. Solo, you are the leader of your own session. Creating a point never shares it: sharing is always a deliberate action, in a group too (D-06 unchanged), so that personal reminders do not clutter the others' maps.
**Why:** before, visibility was merged like any other field: a phone still holding a point as shared could flip it back to shared on its owner's phone, and what the owner had written while it was private went out. One clear rule, checkable because every message is signed (D-20).
**Limit:** a private object never leaves its phone, so the leader has no power over what is private on someone else's phone.
**Now and later:** the creator rule is built in the core now. The leader rule needs the group roster and comes with group mode. Handing leadership over (a QR code scanned on the leader's unlocked phone; a deputy for when that phone is lost) is in the backlog.
**Rejected:** visibility decided on each phone separately ("shared" would stop meaning the same thing for everyone); un-sharing by making a private copy (two points with one name).

### D-37 — The session log is cut into 8-hour pieces · accepted · 08/12/2026
**Choice (Hugo):** every 8 hours a new log starts next to the previous one. Earlier pieces are kept and opened from a list. About three days are kept (9 pieces, about 11 MB at the busiest). Before anything old is deleted a warning is shown, and nothing is dropped until the user has chosen: let the oldest go from now on, or save everything and start fresh.
**Why:** simpler than one big text with a size limit: each piece is a small file (about 1.2 MB at the busiest) that is never rewritten. The log still never rolls over silently.
**Refines** F-22. **Rejected:** a hard limit that drops the oldest lines by itself (loses lines without asking).

### D-38 — The log formats its own dates · accepted · 08/12/2026
**Choice:** the UTC date and time of a log line is written by 20 lines of our own code in the core (`UtcTime.kt`), checked against the JDK on 20,000 random instants.
**Why:** exception to D-12. The Kotlin version in use has no common date type, and a whole date library on Android and iPhone for one small function costs more than it saves.
**Revisit if:** the Kotlin standard library gains a stable common date type, or the core needs dates for anything else.

### D-39 — The signature names the group · accepted · 08/12/2026
**Choice:** what a device signs is `header ‖ group tag ‖ author ‖ message`. The group tag is known to both sides and not sent, so no byte is added on the air.
**Why:** a flaw in ADR 0003 as first accepted, found while writing the spec: the signature did not say which group a message was for, so someone in two groups with the same person could re-send that person's message from one group into the other, validly signed. Nothing was shipped.
**Refines** D-32; amendment in [`adr/0003-crypto-envelope.md`](adr/0003-crypto-envelope.md), spec in [`protocol/README.md`](protocol/README.md).

### D-40 — Tools and libraries used only for checks · accepted · 08/12/2026
**Choice:** these enter the project for tests and reference data only, never in the app: Google Tink and protobuf-java (JVM test of the protocol vectors, D-32); the Python packages `cryptography`, `protobuf` and `grpcio-tools` (vectors script); `mgrs` 1.6.0 and GeographicLib's `GeoConvert` (MGRS reference table, D-22). `mgrs` is pinned to 1.6.0 because later versions are no longer the NGA code itself.
**Why:** CONTRIBUTING asks for a decision entry for every dependency.

### D-41 — Work budget: one workstream at a time, small models for sub-agents · accepted · 08/12/2026
**Choice (Hugo):** one workstream at a time, in the order of the plan, and one task per session. Sub-agents only for read-only exploration, on an explicitly smaller model than the session's; no implementer or reviewer agent per task. Questions are asked once, before a task starts. The rules are in [`../CLAUDE.md`](../CLAUDE.md), which Claude Code reads at the start of every session.
**Why:** on 08/12/2026 the parallel workstreams of D-34, each running on the session's model, used up Hugo's plan limit in about 25 minutes.
**Replaces** the "independent workstreams then run in parallel" part of D-34. The rest of D-34 stands: an approved plan, a branch and a pull request with written acceptance tests, Claude merges when CI is green.
**Revisit if:** the plan limit stops being the constraint.

### D-42 — Only the creator or the leader deletes a shared object · accepted · 08/12/2026
**Choice (Hugo):** a deletion of a shared object counts only when it comes from its creator or from the leader. Anyone else's has no effect.
**Why:** before, any member could delete a shared object for everyone, for good: more power than the leader's own (D-36). Same rule for sharing and for deleting: "my point, my choice", and the leader above everyone.
**Consequence:** a member cannot remove someone else's shared point from their own map; hiding it on one's own phone would be a separate, local thing (backlog).
**Now and later:** the creator rule is built in the core now; the leader part comes with group roles, like D-36.

### D-43 — Elevation profile and line of sight stay, inside Measure · accepted · 08/12/2026
**Choice (Hugo):** the profile, the height gain and loss and the line of sight shipped in pull request #14 stay, as lines of the Measure panel. No screen of their own, no 3D, no visibility computed over an area.
**Why:** they cost one panel and no setting, they come from the relief file the region already carries, and they answer a field question ("can I be seen from there?").
**Refines** D-16, whose rejected list named line of sight and elevation profiles. The rest of D-16 stands.

### D-44 — Four commands reach everything; the other buttons are shortcuts · accepted · 08/12/2026
**Choice (Hugo):** every action of the app is a line of the menu, and the menu is driven with four commands: arrows, confirm, close, menu. Any other bound button (Volume +, X, Y, SELECT…) is a shortcut to something the menu also offers, never the only way.
**Why:** this is the "four-button rule" `STATUS.md` asked about, which was written nowhere. A phone in a sleeve with four controls can do everything; a gamepad only goes faster. A new feature adds a menu line, not a button.
**Consequence:** on 08/12/2026 the menu lacks My position, Go to, Search and Maps; they are added in block 1 of `PLAN-phase2.md`. Typing text still needs touch (D-27).
**Refines** F-05.

### D-45 — First launch offers the catalogue regions only · accepted · 08/12/2026
**Choice (Hugo):** the fourth way of D-29 (offering the area around the user at first launch) is dropped. At first launch the app offers the regions of the catalogue, as it does today.
**Why:** no source can serve it. D-23 rejected cutting on the fly from Protomaps' daily builds, and there is no server of our own (D-04). Outside the published regions the three other ways remain: a file, a region, a source added by address.
**Replaces** way 4 of D-29. The rest of D-29 stands.

### D-46 — Phase 2: the order, and a real phone after every block · accepted · 08/12/2026
**Choice (Hugo):** phase 2 (solo mode in the app) runs in this order, one block per session: MGRS grid lines; track recorded with the screen off; several maps on the phone at once; private or shared switch; session log screen; lines and areas; several sessions (F-16); export and import. Each block ends with the CI APK installed by Hugo on a real phone, starting with the contours APK.
**Why:** what serves alone in the field comes before what prepares sharing. A track that stops in the pocket and a cut area that erases the region are the two traps of today's app. Nothing has run on a real phone yet, and eight blocks should not rest on a defect a phone would have shown.
**Not decided:** the floor device. D-18 stands; until Hugo chooses, the tests are made on the phone he has and the budgets of D-18 stay unmeasured.
**Plan:** [`PLAN-phase2.md`](PLAN-phase2.md).

### D-47 — Export is two things: giving first, backup later · accepted · 08/12/2026
**Choice (Hugo):** F-18 is split in two.
- *Giving:* a session file holding the shared objects only, plus GPX, KML and GeoJSON. Built in phase 2. The file is in clear: what is shared is meant to be given, and GPX and KML cannot be sealed anyway.
- *Backup:* everything, private objects included, with the identity of the device so that the creator rules (D-36, D-42) still hold after a restore, sealed with a passphrase (D-20, D-32). It waits for the crypto envelope to exist in the app.
**Why:** in solo everything is private by default, so "the shared objects" and "a copy of all my work" are two different needs. The second one needs encryption and the identity to travel (the import blocker of `STATUS.md`); the first needs neither.
**Limit:** until backup exists, a lost phone loses its private objects.
**Consequence:** the private or shared switch and several sessions come before export in phase 2. Before import exists, the app's delete action must check `Session.mayDecide` (backlog).
**Refines** F-18 and D-20: a given file is not encrypted until the envelope is in the app; in a group it will be sealed with the group key.

### D-48 — The grid is shown by default; one menu line hides it · accepted · 08/12/2026
**Choice (Hugo):** the MGRS grid is drawn as soon as the app opens. One menu line hides it and shows it again; the choice is kept after a restart. It counts as one of the five settings of V0.1.
**Why:** the grid is what makes a position sayable out loud (F-15), so it must be there without being asked for; but on a dense map, or when reading contours, one wants the map alone.
**Rejected:** always shown, no way to hide it (unlike contours, the grid is not part of the terrain); hidden by default (a newcomer would never find it).

### D-49 — Contours every 5 m in the close view; a stronger hillshade · accepted · 08/12/2026
**Choice (Hugo, after seeing the contours on the Galaxy S7):**
- The contours file gains a line every 5 m in its finest tiles (zoom 14, over-zoomed beyond) for the regions built from the Luxembourg LiDAR or IGN RGE ALTI. Zooms 11 to 13 do not change: every 50 m, then every 10 m. A region built from Copernicus stays at 10 m: a 30 m grid does not hold 5 m lines.
- The hillshade is drawn stronger than today (`hillshade-exaggeration` 0.35). The value is tuned by Hugo on the phone.
**Why:** in gentle relief, which is most of Luxembourg, lines every 10 m leave small slopes blank. At 5 m they are kept to the zoom where the screen can tell them apart; from zoom 13 down they would merge on a steep slope. The app needs no change for the lines: it already draws every line of the tile it shows.
**Cost accepted:** a larger contours file. Luxembourg is 17 MB today; ADR 0002 aimed under 30 MB. The new size is measured and reported, and the map is tried again on the Galaxy S7.
**Refines** D-31 and ADR 0002 (interval of 10 m). The contours file becomes version 2 (`formats/contours-file.md`, updated when the first such file is published).

### D-50 — Maps first: whole regions with relief, BD TOPO tried in France, maps from outside tools · accepted · 09/12/2026
**Context:** Hugo downloaded Metz – Luxembourg and found no contours: only Luxembourg has them. He wants to be able to get about any map, satellite included. Cutting the exact area from a third-party service tells that service where the user is.
**Choice (Hugo):**
- The catalogue grows the way OsmAnd's does: whole regions, never the user's own area. Every region comes with hillshade and contours by default. One line at download says that the host sees which region is taken. D-23 stands.
- Order: France by regions and Luxembourg first, with fine contours (RGE ALTI, LiDAR); then Germany, Italy, Spain and the Benelux with base map and hillshade; a short read-only study picks the elevation source for contours outside France and Luxembourg.
- The base map drawn from BD TOPO is tried on Thionville – Metz, with hillshade and contours, and judged on the Galaxy S7. The look Hugo wants is the 1:25,000 topographic map (reference: the QGIS project of geotribu.fr, 28/05/2021). Whether BD TOPO becomes the base map of the French regions, and how far the style moves towards that look, is decided after the trial.
- No map-making tool of our own. "Advanced" maps are made with what exists: a copy of `OSTIE-Maps` with its own list of regions, with a how-to a newcomer can follow; and the app opens maps made by outside tools, first of them Mobile Atlas Creator. The catalogue holds open data only; what a user does with another source is on them, and the app says so.
- The maps chapter comes before block 2 of phase 2.
**Why:** a map without relief is half a map on a phone; a region tells the host little, an exact rectangle tells it where you stand; the outside tools exist and are better than what we would write.
**Dropped:** cutting any area from Protomaps on the phone (the orchestrator's proposal; it breaks D-23) and an HTML page that downloads tiles (browsers refuse most tile servers).
**Refines** D-46 (the order), D-29 (ways to get a map) and D-45.

### D-51 — First launch asks solo or team; an expert switch holds the advanced map settings · accepted · 09/12/2026
**Choice (Hugo):**
- At the first launch only, one screen asks what the user came for: on their own (pick a region of the catalogue, as today) or with a team (join a group). After that the app always opens on the map.
- Team mode must be easy to find at any time afterwards, not only on that first screen: a menu line near the top. Its wording and place are settled when phase 3 starts.
- An expert switch, off by default, on the first screen and in the menu. Off: getting a map is the list of regions and nothing else. On: the other ways show up (a map file of one's own, tile sources, a map made with an outside tool, a catalogue of one's own).
**Why:** a newcomer should meet one choice and one list (manifesto, point 1), and what D-50 adds for advanced maps needs a place that does not clutter that. A mode screen at every start would put a step before the map.
**When:** the expert switch comes with the maps chapter. The solo or team choice waits for phase 3: no team code before two real devices (`BRIEF.md`).
**Refines** D-29 (the ways other than the catalogue move behind the expert switch) and D-45 (the first launch gains the team choice). The expert switch counts as a setting (see D-48).

### D-52 — BD TOPO is the base map in France; the style moves towards the 1:25,000 map · accepted · 09/12/2026
**Choice (Hugo, after seeing the Thionville – Metz trial on the Galaxy S7):**
- The French regions are drawn from BD TOPO. It is precise, and smooth enough on the Galaxy S7.
- The style moves towards the 1:25,000 topographic map he is used to (reference: the QGIS render of geotribu.fr, 28/05/2021): black buildings, tracks and paths as black dashes, light green woods, place names in black and bolder, contours in brown.
**Consequences:**
- There is one style for every map (D-19, D-30), so the maps drawn from OpenStreetMap change with it, Luxembourg included.
- A French region covers several départements, and a region across a border needs BD TOPO on one side and OpenStreetMap on the other: neither is built yet (backlog). Until then only Thionville – Metz is drawn from BD TOPO.
- The credit line of a BD TOPO map must name IGN (backlog) before such regions are offered more widely.
**Confirms** D-09 and D-19, which named BD TOPO for France before any region was built from it. **Settles** the third point of D-50.

### D-53 — Several maps on the phone: the last one goes on top, the user can change the order; updates are announced, never fetched alone · accepted · 09/12/2026
**Context:** block C2 lets several maps stay on the phone. The regions of the catalogue overlap (Luxembourg, Metz – Luxembourg, Thionville – Metz), and BD TOPO and OpenStreetMap do not fall exactly on each other: two maps drawn over the same place show every road and every name twice.
**Choice (Hugo):**
- Where two installed maps cover the same place, one only is drawn there: the upper map hides the lower one over its whole rectangle.
- The map installed last goes on top. The Maps screen lists the installed maps in that order, and a line "Put on top" changes it.
- The Maps screen says when an installed map has a newer version in the catalogue, and offers to download it again. Nothing is downloaded without the user asking (D-23).
**Why:** an automatic rule (the smallest map on top) fails today: Thionville – Metz is empty outside Moselle, and its empty corner would hide the south of the Luxembourg map with nothing the user could do about it.
**Dropped:** drawing every map over the others without hiding anything (doubled roads and names).
**The orchestrator's defaults, which Hugo did not have to settle and may change:**
- The search reads the names of every installed map, and a place found in two maps is listed once. The altitude of a point comes from the uppermost map that covers it and has relief.
- A region downloaded again replaces its own earlier copy and nothing else. Deleting a map asks for a confirmation.
- A map opened from a file, or cut from a tile source, is one more map in the list, named after its date.
- The world map stays under everything and is not in the list. The map already on a phone before this block has no known region: it is listed under its date and can be deleted.
- A region that misses its names, relief or contours says so, and they are fetched only when the user asks.
**In two sessions:** C2a (several maps kept, drawn, ordered, searched, deleted) and C2b (what a region is missing, updates, sizes).
**Refines** D-23 and D-29: until now a new map replaced the previous one.

### D-54 — One's own maps and imagery come next; a source file and an MBTiles file open in the app · proposed · 09/12/2026
**Context:** Hugo, 09/12/2026, before leaving the orchestrator to run the blocks: push the workflow for one's own maps and for satellite images, and look at maps taken from Google Maps the way ATAK does. The study is [ADR 0005](adr/0005-maps-from-outside.md).
**Choice (Hugo):** after C2b the maps chapter goes on with one's own maps and imagery (C6, C7a, C7b, C8), before the other regions (C3, C5, C9).
**Proposed by the orchestrator, to be validated by Hugo:**
- "Open with OSTIE" on a source file of Mobile Atlas Creator or ATAK (`customMapSource`) adds the source (C7a).
- A map made on a computer comes in as an MBTiles file, converted on the phone into the usual map file (C7b). This is the "map made with an outside tool" of D-50.
- Imagery comes from open sources added by their address (IGN and Luxembourg aerial photos answer without a key, checked on 09/12/2026). No imagery file in the catalogue for now.
- Nothing is built for Google, and OSTIE still ships and names no Google address (D-29 stands).
**Why built before Hugo's answer:** C7a and C7b are small, sit behind the expert switch, are easy to remove, and stay inside D-29 and D-50. Each is still judged by Hugo on the phone.
**Open:** whether the guide may name the open addresses as examples (D-24, D-29).

### D-55 — Two maps can be superposed: an image map seen through, a drawn map as lines only · accepted · 09/12/2026
**Context:** aerial photos carry no names, paths or contours, and the drawn map does not show the real ground. Hugo wants both at once, with one layer over another and not ATAK's layer manager.
**Choice (Hugo):**
- No layer manager. The list of installed maps of D-53 stays, and a map gets one display setting.
- **An image map** (aerial photos) can be see-through, so that the map under it shows: three fixed steps, and a fourth whose value the user sets in the settings, kept as a fallback when none of the three suits.
- **A drawn map** can be shown as lines only: roads, paths, contours, names and grid, without its ground colours, so that the photo under it shows. No true transparency for a drawn map.
- When lines only is built, it is looked at on the phone over different grounds (bare ground, Central European forest): what must be made stronger or weaker for the lines to stand out is tuned then.
- Expert mode only (D-51).
- One layer over another and no more: nothing is built for stacks of see-through maps. The points stay above everything.
**Why:** a drawn map is some sixty layers, and the map engine makes each one transparent on its own, not the whole: the result is muddy. Lines only is what the "hybrid" view of other map apps does. (The engine's limit is the orchestrator's knowledge of MapLibre; the block confirms it.)
**The orchestrator's defaults, which Hugo may change:** the fixed steps are opaque, 60 % and 30 %, tuned on the phone; lines only also drops the hillshade, since a photo has its own shadows; the block is C2c and runs after C6, which brings the expert switch it sits behind.
**Parked:** choosing the step from a wheel shown while two maps are superposed, and a wheel for the menus in general (backlog, to discuss).
**Refines** D-53: the upper map no longer always hides the lower one.

### D-56 — In expert mode, OSTIE can stay usable over the lock screen · accepted · 09/12/2026
**Context (Hugo):** the phone is worn on a chest rig, as an end-user device. The screen may switch off, but typing the password at every look at the map is not wanted.
**Choice (Hugo):** one setting in the expert settings, off by default. The screen switches off as usual, and waking the phone shows OSTIE at once, without the password.
**How (the orchestrator, to be confirmed in the block):** Android lets an app show itself over the lock screen, as a camera or a navigation app does. The phone stays locked: leaving OSTIE for anything else asks for the password. The phone's own security settings are not touched, and no permission is asked.
**Consequence, said in one line next to the setting:** whoever picks up the phone sees the map, the points and, later, the team, without the password.
**Caution:** the Galaxy S7 froze twice while waking up with OSTIE in front (`STATUS.md`). This setting acts at that very moment, so it gets a block of its own (C6b), and the wake-up test is run with the setting off and on.

### D-57 — After C2c: the measure panel, then maps from everywhere with the relief fix · accepted · 09/12/2026
**Context:** Hugo used the measure on the Galaxy S7 on 09/12/2026: the grid numbers of the top and left edges slide under the measure panel, and the panel is magenta, the colour of the grid since block C4. Block C2c found the cause of the hillshade bands past a map's edge: the relief tiles are padded outside a region by repeating the edge pixel, which is done in `OSTIE-Maps`; nothing in the app can hide it.
**Choice (Hugo):** the next block is the measure panel (1b): the grid numbers stay readable while measuring, and the panel takes another colour. Then comes the workflow "maps from everywhere": the relief fix in `OSTIE-Maps` (M4), a map source file of Mobile Atlas Creator or ATAK (C7a), an MBTiles file (C7b), the how-to (C8). The other regions (C3, C5, C9) come after, in an order that is still the orchestrator's draft.
**Not decided:** the colour of the panel (the orchestrator proposes the dark translucent grey of the position panel; Hugo judges on the APK); fixing the measure once the point is found (backlog, to discuss); the three questions of ADR 0005.
**Reminder:** M4 changes how the relief files are built. Publishing the rebuilt files waits for Hugo's explicit agreement, as every publication does; the phones then say *Update available* (D-53).
**Refines** D-54: the order after C2c.

### D-58 — Measure panel: the grid numbers move clear of the panels; the panel is dark grey · accepted · 09/12/2026
**Context:** block 1b (D-57). At the top left of the screen the position panel, the navigation panel and the measure panel are stacked; the numbers of the vertical grid lines are written at the top of the screen and those of the horizontal lines at its left edge, so they slide under that stack.
**Choice (Hugo, on the orchestrator's four proposals):**
- A grid number that would fall under a panel is written just past it, on its own line: to the right of the panel for a horizontal line, below it for a vertical one. The panels do not move. The rule holds for the three panels, in landscape and in portrait.
- The measure panel takes the dark translucent grey of the position panel.
- The measure line and its rings on the map keep their dark red for now; Hugo judges on the phone whether it is too close to the grid's magenta.
- The content and the size of the measure panel are not touched.
**Not chosen:** moving the measure panel to the bottom left (the position panel would still hide numbers); numbers on the four edges, as on a paper map (the buttons on the right hide some).
**Not in the block:** fixing the measure once the point is found (backlog, to discuss).
**Settles** what D-57 left open on the panel's colour.

### D-59 — Buttons and menu: three groups, one line per label, three map buttons, one dark look; Volume − swaps the top map · accepted · 09/12/2026
**Context:** Hugo on the Galaxy S7, 09/12/2026: the buttons and the menu are confusing, not logical and ugly, labels wrap on two lines, and Volume − only says "Map / relief / satellite modes: coming". What the code shows: the menu is one flat list of 12 lines in two narrow columns, mixing actions, screens and settings; the five buttons on the map carry gamepad letters; the menu and the other panels are white and blue while the panels on the map are dark grey.
**Choice (Hugo, on the orchestrator's six proposals, all taken):**
1. The menu has three titled groups, in the order of use. *Map*: My position, Search, Maps, Grid. *Points and measures*: Drop a point, Point with a symbol, Go there / Stop navigating, Measure, Track. *Settings*: Position formats, Expert mode, Over lock screen (expert mode only, D-56).
2. A label always fits on one line, in landscape and in portrait, in English and in French: the menu takes the width it needs and the labels are shortened. A setting shows its state on the right ("Grid: on") instead of changing its verb.
3. Three buttons on the map instead of five: My position, Search, Menu. Go there and Maps stay in the menu and on the gamepad.
4. The gamepad letters (A, B, X, Y, START, SELECT) are shown only while a gamepad is connected.
5. One look: the menu and the panels (search, position formats, symbols, maps) take the dark translucent grey and white text of the panels on the map, with two font sizes only and one colour for the selected line.
6. Volume − puts the map under the top one on top (map and photo swap), which is what the key announced. With one map it does nothing and says so. It is also a menu line (D-44). With more than two maps: settled in the block (proposed: each press brings the next one up, in turn).
**Kept:** D-44. Every action is still a menu line; the buttons and keys are shortcuts.
**Blocks (the orchestrator's cut):** 1c, the menu, the map buttons and Volume − (points 1 to 4 and 6); 1d, the one look (point 5).
**Not decided:** where 1c and 1d go in the order of D-57 (the orchestrator proposes: next, before M4, while Hugo is testing on the phone). The wheel menu stays in the backlog.
**Replaces** the "display modes" placeholder of Volume − (`NEXT_MODE`); takes "one key that swaps the map and the imagery" out of the backlog (ADR 0005, option E).

### D-60 — Solo mode is finished before anything else: its scope, its order, and a full code audit · accepted · 09/12/2026
**Context (Hugo, 09/12/2026):** he wants solo mode complete before the radio parts are started, with map import clean and the ergonomics right, "even if we work on nothing else", and a large code review with every tool at hand (Graphify, Ponytail and the others).
**Choice (Hugo, on the orchestrator's proposals):**
- **Scope of "solo mode complete":** the ergonomics (1c, 1d, D-59); map import (M4, C7a, C7b, C8); the audit and the fixes Hugo picks from it; then blocks 2, 4, 5, 6, 7, 8 and 9 of `PLAN-phase2.md`. Each is seen on the Galaxy S7.
- **Not in that scope:** the other regions (C3, C5, C9). They are content, not a function, and map import covers "maps from everywhere". They come after, in an order still to be given.
- **Nothing else before:** no radio, team or mesh work, specs included, until that scope is done.
- **The audit runs right after 1d**, before the seven remaining functions are added: the main screen's code sits in one large file (backlog), and what the audit asks for is cheaper to do before than after.
- **Form of the audit:** one session that reads and changes nothing. It runs the tools one after the other, never in parallel (D-41): Graphify for the structure, the Ponytail audit, the code review, the security review. It ends in one report, ranked by severity and explained in plain words, kept in `docs/`. Hugo then picks what is fixed, and each pick becomes a block.
- **Model of the audit: Fable**, for this session only (Hugo). The blocks stay on Sonnet.
**Order:** 1c, 1d, the audit, its fixes, M4, C7a, C7b, C8, then 2, 4, 5, 6, 7, 8, 9.
**Not decided:** whether the audit also covers `OSTIE-Maps` (the orchestrator proposes the app repository first, the maps repository in a second pass if the first one pays).
**Refines** D-50 and D-57: the other regions no longer come before block 2. **Keeps** D-41, except for the model of the audit.

### D-61 — The audit covers the app repository first · accepted · 09/12/2026
**Choice (Hugo, "deal" on the orchestrator's proposal):** the audit of D-60 reads `head0/OSTIE` (app, core, transport, tools). `OSTIE-Maps` gets a second pass only if the first one pays.
**Settles** what D-60 left open.

### D-62 — The interface is rethought from Hugo's own design; two small fixes do not wait · accepted · 09/12/2026
**Choice (Hugo, after trying blocks 1c and 1d on the Galaxy S7):**
1. The interface is rethought as a whole: the logic of the menu and the names of its groups, how things line up, what expert mode brings on screen, where superposed maps are set. Hugo draws it himself. No interface block runs before his design, and the block that follows starts from a mock-up he validates before any code.
2. [`INTERFACE-today.md`](INTERFACE-today.md) lists every screen and action of the app as it is today, with what each one does: the base he draws from.
3. Two remarks do not wait for the rethink and make one small block, 1e, after the audit's fixes: a thinner, softer pale edge under the lines of a drawn map shown as *lines only* (D-55; over a photo he found it thick and harsh), and the detail of a cut said in words and metres per point instead of zoom numbers.
**Why:** blocks 1c and 1d were built from a proposal of the orchestrator accepted in words and judged only once built; part of them will be redone. A design seen first costs less.
**Keeps** D-44 (every action is a menu line) and D-59 until the design replaces it.

### D-63 — All the fix blocks of the audit run, A2 to A7, before the rest of solo mode · accepted · 09/12/2026
**Choice (Hugo, "all of them", on the report of block A1):** the six fix blocks proposed by [`AUDIT-2026-12.md`](AUDIT-2026-12.md) run, in its order: A2 (a bad map file cannot lock OSTIE out), A3 (points saved at once), A4 (no map work while the screen is off), A5 (cut maps without silent holes), A6 (one map change at a time, file reads off the main thread), A7 (build hygiene). A3 and A4 are an hour each and touch the same file: they share one session. Then block 1e (D-62), then M4 and the rest of D-60's order.
**Why:** the orchestrator advised A2, A3 and A4 first; Hugo wants a clean base before seven more functions are built on it.
**Left for later, as the report says:** asking before an opened file is installed, the session that replays everything (with block 2), the MapLibre update (sooner if A4 does not cure the freeze of the Galaxy S7), the release key (before real use), the emulator test in CI, the split of `MainActivity`.

### D-64 — Interface rethink: a menu in two groups, one chosen view for the maps, short and long presses on the volume keys · accepted · 09/12/2026
**Choice (Hugo, in a discussion session on the interface, from [`INTERFACE-today.md`](INTERFACE-today.md) and from ideas of a friend which he calls "ideas, not a finished product"):** nine points, each picked by him among two to four options. They are the base of the mock-up D-62 asks for; nothing is coded from them before he validates that mock-up.
1. The menu has two groups, **Actions** and **My data** (*Actions*, *Mes données*). Actions: Go there, Drop a point, Measure, Record my track. My data: My points, My tracks, Maps, Settings, and Expert. My points and My tracks are two new screens (a list, then a sheet with a short list of actions).
2. Expert mode shows as one menu line, **Expert ›**, only while the mode is on. It opens one screen that holds everything expert: Cut, Import, Sources, Over lock screen. No third column in the menu.
3. **My position** and **Search** leave the menu and stay buttons on the map. My position stays reachable with the keys (confirm on the map, as A today). Search is no longer reachable by the four commands.
4. One line, **Drop a point**: it opens the grid of symbols with the plain point already chosen, so confirming a second time drops a plain point. With the reticle on a point, the same line opens the sheet of that point. *Symbol point…* goes as a line.
5. Maps: the user chooses **what is seen**; "above" and "under" go. Where two drawn maps cover the same place the app decides alone (the more detailed, then the more recent); in expert mode an action *Show first* on a map forces it.
6. The views **Map** and **Photo** are for everyone; **Lines over photo** and **See-through photo** are expert only. The Maps panel is narrow, on one side, with the map visible: the view (left and right to change it), the see-through value in steps of 10 % (only in *See-through photo*), the grid, and *Add or delete…*.
7. Short and long presses on the two volume keys, from now on: Volume + short drops a plain point, long opens the symbols; Volume − short goes to the next view, long opens the Maps panel. With no photo on the phone, Volume − short changes nothing and says so. The SOS (F-09) gets a gesture of its own later.
8. Tracks: the map shows the track being recorded and the tracks the user picks, with a switch *On the map: yes / no* per track in My tracks; a track just finished stays shown until it is hidden.
9. A constraint Hugo recalled at the end: everything is handled with gloves, or with the direction pad. So large targets for the finger, and everything done with the arrows: no slider to drag, no small target, no fine gesture.

**What it changes in earlier decisions, once the mock-up is validated and coded.** Until then the app stays as D-44, D-51, D-53, D-55 and D-59 describe it.
- D-44: My position and Search have no menu line. Search has no path by the four commands (typing text needs the screen anyway, D-27). An action reached through two or three screens from the menu (Expert › Cut) is taken as meeting D-44.
- D-59: two groups instead of three; *Next map on top* goes; Volume − goes to the next view instead of swapping the pile.
- D-53 and D-55: the pile ordered by hand and the look set per map give way to one view chosen for the whole map; the order becomes automatic, with *Show first* in expert mode; *Put on top* goes. A deep change, whose cost in the code is not assessed.
- D-51 and D-55: seeing the photo alone is no longer for expert mode only; getting a photo still is.
- F-09: its "long press on a button" cannot be a plain long press on a volume key.

**Open, to settle on the mock-up or on the phone:** the long press on the volume keys must be tried on the Galaxy S7, lock screen included, before anything counts on it; the gesture of the SOS (both volume keys held together was mentioned, not chosen); which of two photos over the same place is shown; portrait, which was not discussed; the exact content of Settings and of the Expert screen, and where *Show first* sits; the width of the menu in landscape (*Record my track* is the longest label, and Android's bar takes about 48 dp of 640); the height of My data with six lines once Session is added; how a map left out by the safe start (block A2) is tried again once *Put on top* is gone.

**Proposed by the discussion session, not validated by Hugo; to see on the mock-up:** a one-line banner per running activity (navigation, measure, track) under the position panel, which itself does not change; the state of the GPS on the My position button; a track named by its date and started at once, without asking for a name; My points without a search field, with the distance from the reticle on each line; the sheet of a point (Go there first, See on the map, Change the symbol, Rename, Copy the position, Delete with a confirmation) and of a track (On the map yes / no, Rename, Delete, later Export); the grid in the Maps panel; Settings holding Position formats and Expert mode; one screen with one list to add or delete maps; lines 48 to 56 dp tall, the chosen line inverted over its whole width, secondary text in white, an opaque background, a badge only for what needs attention (Incomplete, Update available), three kinds of lines told apart at a glance (action, yes / no switch, opening ›); and room for what comes: lines and areas as a fifth line of Actions, Session as a line of My data, private or shared on the sheet of a point, export on the sheets.

### D-65 — The guide may name the open addresses of aerial photos; the app never fills one in · accepted · 10/12/2026
**Context:** D-54 left open whether the guide may name the open addresses of aerial photos (IGN, Luxembourg) as examples of sources. Block C8, the how-to for one's own maps, needs the answer.
**Choice (Hugo):** the guide may name them, as examples. The app never puts one in the address field: no address is shipped, pre-filled, suggested or offered in a list. A user who wants one copies it from the guide and pastes it, and answers for that choice.
**Why:** naming an address in a how-to informs; filling it in would make OSTIE the one that chose the source. With a copy and paste the choice stays the user's, as D-29 wants, next to the line "check the provider's terms of use".
**Limits:** only open sources that answer without a key. Never a Google address, in the guide or anywhere else (D-29 stands). Code, tests and fixtures still carry no real tile server address.
**Settles** the open point of D-54; its other proposals stay to be judged on the phone.

### D-66 — The guide lists every open address we know, pasted at the user's own risk · accepted · 10/12/2026
**Context:** D-65 let the guide name the open addresses of aerial photos. Block C8 also wrote the address of IGN Plan, a drawn map, which D-65 did not cover.
**Choice (Hugo):** the guide lists all the open addresses we know, maps as well as photos, and says that the user pastes one at their own risk.
**Limits, unchanged from D-65:** only sources that answer without a key (IGN SCAN 25 asks for one and is not listed); never a Google address; the app never fills an address in; code, tests and fixtures carry no real tile server address.
**Widens D-65.**

---

# ⬇ The fork: OSTIE, second version (from D-67, 10/12/2026)

**Above this line:** the first OSTIE, a team app (shared positions, radio, voice), kept as it was in `head0/OSTIE`.
**Below this line:** the best offline map app, team mode shelved (D-67), in `head0/OSTIE2` since D-81.

---

### D-67 — New course: the best offline map app, team mode shelved · accepted · 10/12/2026
**Context:** on 10/12/2026 Hugo found TacSync, an existing app whose feature list covers almost all of OSTIE's team mode (shared positions, markers, chat, LoRa radios, sessions joined by a code) on Android, iPhone and the web. Read on its site only, not tried. What it does not show: the IGN map, French LiDAR, one's own base maps, use with no account and no server.
**Choice (Hugo):** OSTIE becomes the best offline map app: the most detail possible, the tools that go with a map, and one's own maps. In his words: "en gros OSM en plus performant et avec ses propres cartes" (read here as: what the OpenStreetMap-based map apps do, but faster and with its own maps).
**Same repository:** OSTIE changes course; no new repository, no new name.
**Team mode is shelved:** shared positions, push-to-talk and the mesh radio leave the plan. Their specifications, formats and test vectors stay in the repository as they are, so that coming back costs nothing. No code is written for them.
**What it changes:** `docs/BRIEF.md`, `docs/specification.md` and `docs/PLAN-phase2.md` still describe the former course; they are rewritten in a block of their own, which Hugo validates. The blocks about the map, one's own maps and the track stay valid.

### D-68 — What stays of solo mode under the new course: the map tools and the track; four functions parked · accepted · 10/12/2026
**Context:** D-67 left the list of "tools that go with a map" to settle while `BRIEF.md`, `specification.md` and `PLAN-phase2.md` were rewritten. The rewriting session proposed a list from the specification and the backlog.
**Choice (Hugo, on a question card):**
- **Kept:** the tools already done (measure, bearing, elevation profile, line of sight, points and symbols, search, grid, one's own maps) and **the track recorded with the screen off, then shown again** (block 2, F-02).
- **Parked, to `BACKLOG.md`:** lines and areas (block 6, F-20), several sessions (block 7, F-16), giving a session as a file (block 8, F-18), GPX/KML/GeoJSON import and export (block 9, F-18). Not refused: each comes back with a word from Hugo.
- **Shelved with team mode (D-67):** the private or shared switch (block 4, F-17) and the session log screen (block 5, F-22), which served sharing and radio traffic first. Their formats and core code stay.
**What it changes:** D-60's scope of "solo mode complete" (blocks 2, 4 to 9) becomes block 2 alone. The first-launch choice between solo and team of D-51 has nothing left to choose and is dropped; the expert switch of D-51 stays.

### D-69 — Order of the new course: the track, then more map, then routing and places by kind · accepted · 10/12/2026
**Choice (Hugo, on a question card):**
1. Block 2 (the track) first; then the other regions, C5 (France by regions), C3 (Metz – Luxembourg and Provence relief), C9 (other countries) (F-27).
2. Nothing more for now; **after that, routing (F-28) and places found by kind (F-29)**, Hugo's "a puis B + C".
3. Routing and places each start with a study ending in an ADR (engine, data, size, speed on the Galaxy S7); Hugo picks before any code.
**Refines** D-16, which kept route calculation out: a route along paths and roads computed on the phone is now in scope, after C9. **Replaces** the order of D-60. The interface rethink (D-62, D-64) keeps waiting for Hugo's mock-up and goes in at the next free place once he validates it.

### D-70 — One interface design for Android and iPhone · accepted · 10/12/2026
**Choice (Hugo):** the interface is designed once for both platforms: same layout, same words. Each platform keeps its own safe areas and its own back gesture. The physical keys of D-64 (volume keys) exist on Android only, so every action is also reachable on screen.
**Scope:** design only. No iPhone code is planned; the design must simply not block it.

### D-71 — Actions start from a wheel at the crosshair; the menu keeps the lists · accepted · 10/12/2026
**Context:** D-62 asked for a mock-up before any interface code; D-64 gave it a menu in two groups. After D-67 Hugo asked to redo the menus from the best ideas of TacSync and of the offline map apps.
**Choice (Hugo, among three: the wheel, the list menu of D-64, a fixed toolbar):** one large button, or a long press on the map, opens a wheel of eight large actions around the crosshair: Point, Go there, Measure, Line, Keep the map, Area, Track, Copy position. The menu keeps what is a list or a setting: my points, tracks and drawings, my maps, import and export, lock the screen, settings, guide.
**What it changes, once the mock-up is validated and coded** (until then the app stays as it is):
- D-44: an action no longer needs a menu line; it is on the wheel, which the direction pad and the volume keys also drive.
- D-64, point 1: the two groups *Actions* and *My data* give way to the wheel and a short menu. Point 4: *Point* on the wheel opens the symbols with the plain point chosen, or the sheet of the point under the crosshair. Point 7: a long press on Volume + opens the wheel instead of the symbols; the rest stays.
- D-64, points 3, 5, 6, 8 and 9 stay: My position and Search are map buttons, one chosen view for the maps, the narrow Map panel, tracks shown by choice, everything usable with gloves or the direction pad.
**Mock-up:** [`mockup/index.html`](mockup/index.html), described in [`INTERFACE-mockup.md`](INTERFACE-mockup.md). Nothing was coded from it before his validation.
**First look by Hugo, 10/12/2026:** the wheel is kept, with the map under it darkened more; the style is *Instrument* for its shapes and colours, with the plain font of the other style, which reads better (done in the mock-up).
**Validated by Hugo on 10/12/2026**, the word *Mission* included ("le reste c'est bon"). Left to try on a phone: the eight actions of the wheel and the red night theme; see D-76 for the mission and the readouts, D-73 and D-74 for the validation.

### D-72 — Expert mode goes; the mock-up also draws four tools not coded yet · accepted · 10/12/2026
**Choice (Hugo):**
1. Expert mode is removed. Since D-67 one's own maps are the heart of the app: keeping an area, opening a map file and the map sources are visible to everyone, in *My maps*. The four views of the maps are for everyone. *Over the lock screen* becomes a setting (Android only).
2. The mock-up draws four tools that are not coded: lines and areas (F-20), import and export of GPX, KML and GeoJSON (F-18), a screen lock against touches in a pocket, and a compass ring with status pills chosen by the user.
**What it changes:** D-51 and D-64, point 2 (the expert switch and the *Expert ›* line); D-64, point 6 (two views were expert only). Drawing a tool in the mock-up gives it a place in the interface; it does not put it in the plan, and D-68 still decides what is coded and when.

### D-73 — The interface takes the *Instrument* style · accepted · 10/12/2026
**Choice (Hugo, on the mock-up of D-71):** of the two styles drawn, *Instrument* is kept; *Plain* is dropped.
**Still open on the mock-up:** which eight actions sit on the wheel; the red night theme. Nothing is coded from the mock-up before Hugo validates the whole.

### D-74 — The interface mock-up is validated; it is coded next, and lines and areas come back · accepted · 10/12/2026
**Choice (Hugo, 10/12/2026 in the evening):** the *Instrument* style (D-73), the night themes and the eight actions of the wheel are good: the mock-up of D-71 is validated as a whole. "On peut y aller."
**What it starts:** the interface is coded from the mock-up, as the next blocks of the plan, before block 2. The changes D-71 and D-72 announced "once the mock-up is validated and coded" (to D-44, D-51 and D-64) apply block by block as the code lands.
**Lines and areas come back (the orchestrator's reading, for Hugo to reverse with a word):** the wheel he validated carries *Line* and *Area*, which D-68 had parked (F-20). A wheel with two dead buttons makes no sense, so F-20 returns to the plan as a block right after the interface blocks. The other tools the mock-up draws without code (import and export, screen lock, compass ring and pills, route along paths, places by kind) stay where D-68, D-69 and D-72 put them.
**That night only:** Hugo asked the orchestrator to chain the blocks without waiting for his word for each ("avance au max"). One block at a time, each in its pull request, emulator only, merged by the orchestrator when CI is green. Anything expensive to reverse still waits for him.

### D-75 — Mission elements go from one phone to another as a text to paste · accepted · 10/12/2026
**Choice (Hugo):** plan a way to export and import the elements of a mission, "genre un texte à coller et zou": the app turns chosen elements (points, then lines and areas once they exist) into one block of text; the user copies it or sends it through any messaging app; on the other phone, pasting it in OSTIE recreates the elements.
**Limits:** no server, no account, nothing sent by the app itself: the user carries the text. It is not team mode (D-67): nothing is live, nothing is synchronised.
**Requirement:** F-30. **Place in the plan:** a block after lines and areas (L1). Its format (how compact, how it is recognised, what happens to an element already on the phone) is settled in a short study at the start of the block; Hugo picks before any code. The file exports of F-18 (GPX, KML, GeoJSON) stay parked.

### D-76 — The mock-up draws a mission, prepared on the phone then followed; field readouts; a chosen accent colour · accepted · 10/12/2026
**Choice (Hugo, after his first look at the mock-up):**
1. A mission is prepared on the phone, then followed. The word is **Mission** in both languages (his pick among four; *Sortie* / *Outing* did not convince him). Preparing: a name, a route (one of the user's lines), its points, and a plain line saying whether the map of the area is on the phone, so that nothing depends on the network once out. Following: **Start** begins the track and guides from leg to leg, with the next point, its bearing and distance, what is left, the climb and the estimated arrival.
2. The readouts are those useful on a hike, a hunt or a reconnaissance: slope at the crosshair, back bearing, angles in mils, sunrise, sunset, moon, estimated walking time. Each is off until chosen.
3. The accent colour can be chosen among five. In his words it is a gadget: it sits at the very bottom of Settings.
**Scope:** drawn in the mock-up and validated with it. A mission is close to the sessions of F-16, which D-68 parks: drawing it does not put it in the plan.

### D-77 — A real map style for the night · accepted · 11/12/2026
**Context:** block I1 gave the night and red night themes a dark veil over the day map; in red night the map's details are faint. Two other ways were on the table: night colours in the map style, or a colour filter on the map view (slower, not measured on the Galaxy S7).
**Choice (Hugo):** "on va faire un vrai style pour la nuit": the map gets its own night colours, in the style. The veil stays until that block lands.
**What it means:** a block N1 in the plan. The style is one (D-52), so its night colours are copied to `OSTIE-Maps` like block M3 did. Red night is drawn from the same night style. Image maps (photos) cannot be recoloured and keep a veil.

### D-78 — The text to paste is made to travel by SMS, Rattlegram or a mesh later · accepted · 11/12/2026
**Context:** D-75 plans mission elements exported and imported as a text to paste (F-30, block X1), with a study of the format first.
**Choice (Hugo):** the text will end up carried by SMS, by Rattlegram over a walkie-talkie or by a mesh radio. The study of X1 takes this as a constraint from the start: short, plain characters that survive an SMS and a copy by hand, cut in numbered pieces when it is long, each piece checked. The message size of the shelved protocol (172 bytes, `docs/protocol/`) is the reference for a piece.
**Limits:** this is a constraint on the format only. No transport is coded: the user carries the text (D-75), team mode stays shelved (D-67).

### D-79 — The default map: regions picked in a list, six countries to start, the most detail, contours every 5 m where possible · accepted · 11/12/2026
**Choice (Hugo):**
1. Maps are got by **picking regions in a list**, country by country, as the OpenStreetMap-based apps do. That list is the default way to have a map.
2. **To start with:** France, Benelux (Belgium, the Netherlands, Luxembourg), Germany, Switzerland, Italy, Spain.
3. Every region is the **OSTIE topographic map**: the most detail the open data allows, in the one style already set (D-52), with hillshade and **contours every 5 m where an open elevation model allows it, every 10 m otherwise**. Source of the base map: BD TOPO in France, OpenStreetMap elsewhere, or better open national data where a study finds some.
4. **One's own maps come second:** whoever wants adds their own (F-24 to F-26), but the default is this map.
**What it changes:** F-27 names the six countries and the contour rule. Blocks C5 (France), C3 and C9 (other countries) carry it; C9 starts with a study per country (elevation source and its licence, contour interval reached, size and build time of a region, how regions are cut), and Hugo picks before the builds. The order of D-69 is unchanged until he says otherwise.

### D-80 — The format of the text to paste is accepted (ADR 0006) · accepted · 11/12/2026
**Choice (Hugo):** the five picks of [ADR 0006](adr/0006-text-to-paste.md) are accepted as a whole, with his answers of the same day (positions to 1 m, an element already on the phone is skipped, notes stay on the phone, tracks go lightened, two actions *send everything* and *choose what to send*). "Valide le code": the second half of block X1, the code, can start.
**With it (the orchestrator's reading of the ADR's two open points, for Hugo to reverse with a word):** the marker `OST1` is the name of the format and stays whatever the app is called; an element marked private can be pasted, the mark being ignored while F-17 is shelved (D-68).

### D-81 — OSTIE now means *Open Source Terrain & Information Engine*, and lives in `head0/OSTIE2` · accepted · 11/12/2026
**Choice (Hugo, 11/12/2026):**
1. The name stays **OSTIE**. It now stands for *Open Source Terrain & Information Engine*; it used to stand for *Open Source Tactical and Informational Exchange*. The proposals of 10/12/2026 (Jalon, Vallon, Ubac) are not taken.
2. The course of D-67 lives in a new repository, **`head0/OSTIE2`**, which carries the whole history of `head0/OSTIE`. It was created on 11/12/2026 and its `main` was brought to the same commit as OSTIE's (dc69030, after #112) before anything else was merged in it.
3. **`head0/OSTIE` stays where it is**, frozen at that commit: not archived, not deleted, description unchanged. Nothing more is merged there.
4. `head0/OSTIE-Maps` keeps its name.
**What it changes:** D-67 said "same repository, no new name": the repository changes, the name does not. `CLAUDE.md` names the new repository. Pull request numbers written before this entry (#1 to #112 in `STATUS.md`, `PLAN-phase2.md` and the decisions) are those of `head0/OSTIE`; numbers start again at #1 in `head0/OSTIE2`. Older pages (`NEXT.md`, `HANDOFF.md`, earlier decisions) keep the old repository and the old meaning as they were written.

### D-82 — The maps come first; the list of regions is a tree by country · accepted · 11/12/2026
**Choice (Hugo):**
1. **Order:** the maps first, starting with C5 (France), then the other countries of D-79. The night style (N1) and the track with the screen off (block 2) are less urgent; the track is the least urgent of all.
2. **The list of regions is a tree:** a first level of countries or groups (France, Benelux, Germany…), and under each a sub-menu. France opens on its regions. Benelux opens on its countries; a country too heavy for one download is cut further (Belgium into Flanders, Wallonia and Brussels, for example). The same rule for Germany and the others.
3. **Nothing is installed at the start beyond the light world map:** the user picks what they need, region by region.
**What it changes:** replaces the order of D-69 for what is left (C5, C3, C9, then N1, then block 2; routing and places by kind after, as before). The catalogue (`OSTIE-Maps`) must carry the tree (country or group, then region, then sub-region when a region is cut), and the app's list must show it; how the catalogue file says it is settled in block C5, keeping older app versions able to read the list.

### D-83 — Other countries: Belgium first, then the German Länder along the border; ADR 0007 accepted · accepted · 11/12/2026
**Context:** [ADR 0007](adr/0007-elevation-sources-other-countries.md) proposes an open terrain model per country of D-79 and asks four questions: the order of the countries, TINITALY for Italy outside the regional LiDAR, contours every 5 m in the flat Netherlands, and contours every 5 m above 2,000 m.
**Choice (Hugo, answered in the former orchestrator session and relayed word for word):** "l'ordre / belgique / landerlimitrophe de l'allemagne le reste m'en fout de l'ordre / le reste oui".
1. **Order:** Belgium first, then the German Länder along the border. The rest in whatever order is practical.
2. **Italy** outside the regional LiDAR: TINITALY (10 m) rather than Copernicus.
3. **Netherlands:** contours every 5 m are kept, the same rule everywhere.
4. **Above 2,000 m:** contours every 5 m are kept.
**The orchestrator's reading, for Hugo to reverse with a word:** "the Länder along the border" are those that touch Belgium, Luxembourg and France (North Rhine-Westphalia, Rhineland-Palatinate, Saarland, Baden-Württemberg), next to the regions OSTIE already covers.
**What it changes:** ADR 0007 is accepted with its sources. Block C9 starts with Belgium (Wallonia MNT 2021-2022, Flanders and Brussels DHMV II), after the French regions of C5. France stays first (D-82). No map is published without Hugo's go.

### D-84 — Order of the French regions: Provence-Alpes-Côte d'Azur, Grand Est, the north, the Alps, then the rest · accepted · 11/12/2026
**Context:** block C5b measured one whole French region (Grand Est, 5 h 35 of build) and proposed France as its 13 regions. Hugo lives in Luxembourg: what matters most to him is the Greater Region around it, then France.
**Choice (Hugo):** "on va faire d'abord la région PACA, la région Grand Est, Champagne-Ardenne, enfin tout le nord de la France, les Alpes, et puis après on peut se taper l'Aquitaine et tout le reste."
1. Luxembourg is the first region tried with each change of the build method (same method, same data as today).
2. France, in this order: Provence-Alpes-Côte d'Azur; Grand Est (Champagne-Ardenne is part of it); the north of France; the Alps; then Nouvelle-Aquitaine and everything else.
**The orchestrator's reading, for Hugo to reverse with a word:** "the north" is Hauts-de-France, then Normandie and Île-de-France; "the Alps" is Auvergne-Rhône-Alpes (Provence-Alpes-Côte d'Azur already holds the southern Alps).
**What it changes:** the order in which the regions of C5 are built and published. It fits D-83 (Belgium, then the German Länder along the border). No map is published without Hugo's go.

### D-85 — The maps are built on Hugo's PC; GitHub keeps the checks and the publication · accepted · 11/12/2026
**Context:** block C5b measured Grand Est on a GitHub runner: 5 h 35 min of a 6 h limit, 15.8 GB of memory of 16, and everything downloaded again at each build. On 11/12/2026 the runners were refused several times by the server of the OpenStreetMap extracts, in the middle of a build.
**Choice (Hugo):** "ce serait pas plus simple qu'on télécharge toutes les cartes OSM sur mon ordinateur et qu'on construise de là"; "mon pc il est allumé h24". His PC becomes the workshop: Ryzen 5 7600X (12 threads), 32 GB of RAM, Linux under WSL (Ubuntu 24.04, installed by him the same day). The downloads are fetched once and kept on drive H:, the builds run on drive D: (SSD).
**What it changes:** the regions of C5 and C9 are built on the PC, in the order of D-84 and D-83, Luxembourg first. GitHub keeps the checks of each pull request, the small trial builds, and the release that phones read. The faster elevation steps of block C5c serve the PC as well. Sending finished maps to a release is a step still to write, and it stays on Hugo's go each time: no map is published without it.
**Limits:** nothing is installed on Windows itself beyond WSL's own settings file; no session asks for or stores Hugo's Linux password. Everything can be undone by removing the Linux distribution and two folders (`docs/WORKSHOP.md`, block W1).

### D-86 — The iPhone version: shared Kotlin core, Swift screens, sessions on the Mac, iOS 18; ADR 0008 accepted · accepted · 12/12/2026
**Context:** [ADR 0008](adr/0008-iphone-app.md) studies how the iPhone version is made and ends with four questions, each with a recommended answer.
**Choice (Hugo):** "Oui aux quatre".
1. **How it is made:** the shared Kotlin core, with iPhone screens written in Swift, in the folder `ios/` of this repository.
2. **Where the iPhone sessions run:** in Claude Code on Hugo's Mac, which builds the app and runs the simulator itself.
3. **Lowest iOS version:** iOS 18.
4. **When:** iP0 (the core's tests on an iPhone simulator in CI) and iP1 (Luxembourg offline with its style, relief, contours and the grid) now, then back to the Android order; the later iPhone blocks go between Android blocks when Hugo wants.
**What it changes:** ADR 0008 is accepted. Blocks iP0 and iP1 can start, each on Hugo's word as every block. One design for both phones stays the rule (D-70).

### D-87 — A region built on the PC is published as soon as its checks pass · accepted · 12/12/2026
**Context:** D-85 kept the sending of finished maps to a release on Hugo's go each time. Since `send.py` (`OSTIE-Maps` #18) five French regions went out that way, each waiting for his word while the build queue ran on.
**Choice (Hugo):** "publie toutes les régions des que disponible".
**What it changes:** replaces the last sentence of D-85 for the regions of the build queue. A region whose build ended and whose checks pass is sent with `send.py` without asking, and the downloads table of `OSTIE-Maps` is updated in the same go. A region whose checks fail is never sent. Anything else that changes what phones download (removing a region, a new catalogue format, another country's first region) still waits for Hugo's word.

### D-88 — The iPhone catches up with Android first; then every feature goes on both phones · accepted · 12/12/2026
**Context:** on 12/12/2026 Hugo saw block iP1 on his own iPhone (Luxembourg with relief, contours and the grid, portrait and landscape). D-86 had put the later iPhone blocks between Android blocks, when he wants. He uses an iPhone every day.
**Choice (Hugo):** "Lance l'iPhone qu'on arrive au même niveau qu'android asap. Dans un monde parfait, à chaque fois qu'on va faire un build ou un push sur une fonction de l'iPhone, il faudra le dupliquer sur l'Android. Et inversement. Au quotidien, j'utilise un iPhone, donc c'est plutôt sur l'iPhone que je vais sûrement débugger."
**What it changes:** replaces point 4 of D-86. The iPhone blocks of ADR 0008 (iP2 onwards) run one after the other until the iPhone app does what the Android app does. With one workstream at a time (D-41), the Android blocks left (block 2, then R0, R1, P0, P1) wait until then, unless Hugo says otherwise. Once both are level, a feature made on one phone is made on the other before the next feature starts; shared logic goes into the core so that it is written once. Hugo tries things on his iPhone first; the Galaxy S7 stays the Android check. The maps workshop (D-85, D-87) goes on as it is.

### D-89 — One *Screen* setting with three choices, on both phones · accepted · 12/12/2026
**Context:** block iP3 keeps the iPhone's screen on while OSTIE is in front (asked by ADR 0008); the Android app lets the screen switch off as usual and has a separate setting *Over lock screen* (D-56). One phone should follow the other (D-88).
**Choice (Hugo):** first "les deux allumés en permanence", then: "Ou plutôt 3 réglage 1. L'écran s'éteint normalement 2. L'écran s'éteint mais pas de code pour se rallumer juste toucher 3. Tjs allumé".
**What it changes:** Settings gets one line, *Screen*, with three choices: (1) the screen switches off as the phone decides; (2) the screen switches off and waking the phone shows OSTIE without the code; (3) the screen stays on while OSTIE is in front. On Android, choice 2 is what *Over lock screen* does today (D-56, with its warning): that line becomes this choice. **On iPhone, choice 2 does not exist:** iOS lets no app show itself without the code, so the iPhone offers choices 1 and 3 only. Until the setting is built, the iPhone stays as iP3 made it (always on) and Android as it is. The default is choice 3, always on (Hugo, asked for the default: first "Par défaut c'est comportement normal", then "Non je change d'avis", "Tjs allumé"). The setting is built with the iPhone interface block (iP6) and on Android when its blocks resume (D-88); no code depends on it before.

### D-90 — No MapLibre logo and no (i) button on the map; credits in the repository and in About · accepted · 12/12/2026
**Context:** on his iPhone Hugo found the MapLibre logo and its (i) button too large on the map; in red night the (i) turned blue when touched, against D-74. Both are the library's defaults, shown on Android too; MapLibre's licence does not ask for them on the map.
**Choice (Hugo):** "Si Maplibre n'oblige pas alors on ne le met pas sur la carte en revanche on peut créditer tout le monde sur le git et dans les "a propos" au fond des réglages."
**What it changes:** the logo and the (i) button are hidden on the map, on both phones. Everyone is credited in two places: the repository, and *Settings › About, licences* in the app (MapLibre and the other libraries, and the map data: IGN, OpenStreetMap and the others). Android has that page already: MapLibre is added to it if missing. The iPhone gets it with its Settings (iP6).

### D-91 — Field tools for hunting, hiking and reconnaissance: blocks F1 to F6, the seven picks of ADR 0009 · accepted · 13/12/2026
**Context:** Hugo asked when the tools for hunting and the outdoors come ("les outils \"chasses / outoor etc c'est pour quand ?\""), then asked for a design study before building ("une réflexion design puis mise en prod"). The study is [`adr/0009-field-tools.md`](adr/0009-field-tools.md); D-76 had drawn part of these tools in the mock-up without putting them in the plan.
**Choice (Hugo):** asked whether he takes the seven picks of the study's part 5 as they are: "Oui, tous".
1. F1 to F3 are built now, before the routing study R0; the missions (F5, F6) after F3, then R0.
2. Mils are 6400 to the circle.
3. Walking time follows the hiking clubs' rule (4 km/h on the flat, 300 m an hour up, 500 m an hour down, the longer of flat and climb plus half the shorter), not the mock-up's.
4. A *light for hunting* pill: sunrise − 1 h and sunset + 1 h, the offset changeable, never worded as "allowed"; off until chosen.
5. The sector drawn from a stand (F4) is kept, after F3, with the line "a drawing, not a safety device".
6. Rings and sector are saved on the point (a new optional field of the objects format), not shown only while its sheet is open.
7. Nothing of the study's *later* list goes in the plan now (bearings from two landmarks, offline declination on iPhone, view from a stand, steepness layer, land parcels); the iPhone declination comes first when one is wanted.
**What it changes:** rows F1 to F6 in [`PLAN-phase2.md`](PLAN-phase2.md), before R0. The app informs and never says what is permitted (ADR 0009, part 3). Each block covers both phones, the logic in the core.

### D-92 — Order after F1: F2 to F4, the interface review, then missions designed for phone and tablet together, then the tablet · accepted · 13/12/2026
**Context:** Hugo started an independent review of the interface, whose recommendations he will send ("il faudra sûrement mettre en place ou du moins en discuter"). He also wants, in time, a version for iPad and Android tablets with the accent on planning missions: "On planifie sur la tablette et puis après on balance sur l'iPhone avec le système de partage." The orchestrator proposed an order; Hugo answered "okay".
**Choice (Hugo):** F1 to F4 now (small readouts the review should not put into question in depth); then the interface review, put in place or discussed; then the missions (F5, F6), designed for the phone and the tablet together, the mission travelling in the text to paste (D-75); then the tablet version.
**What it changes:** point 1 of D-91 for the missions only: F5 and F6 wait for the review and are designed with the tablet. The tablet version is not a block of the plan yet: it starts with a study. R0, R1, P0 and P1 stay after the field tools, as D-91 says.

### D-93 — The interface audit of 13/12/2026: its seven picks, and `docs/DESIGN.md` as the reference of both phones · accepted · 13/12/2026
**Context:** Hugo asked for an independent review of the interface. It gave `docs/DESIGN.md` (rules, values, parts), `docs/DESIGN-AUDIT-2026-12.md` (nine findings, seven picks, five fixes) and `tools/design/colours.py` (its numbers). Nothing in the audit was measured on a phone.
**Choice (Hugo):** "Oui, tous", and "urgent". (1) The selected line is inverted, as in the mock-up, instead of the grey of D-59; the other states follow the mock-up on both phones. (2) The accent never decorates: no edge under the actions of the wheel nor beside the headings; the edge of the readout stays. (3) Sentence case everywhere, no capitals. (4) On the map as the mock-up drew it: the measure in black on white, tracks on white with the saved ones dotted, the frame dashed, a mark on my position, the target as an accent ring; judged on the phone before it is kept. (5) One set of drawn icons and symbols for both phones; the emoji go with F3. (6) Every colour and size written once in the core, with a test, `docs/DESIGN.md` as the reference of both phones, and this before more iPhone screens are written. (7) Red night in reds with no green and no blue, in the panels as on the map; judged at night before it is kept.
**What it changes:** D-59 for the selected line and the capitals; the mock-up validated by D-73 and D-74 on picks 2, 3 and 7; D-92's order: the review came before F3, so fix 1 (pick 6) is built before F3's iPhone screens. The ***open*** marks of `docs/DESIGN.md` are settled by this entry; the page is updated by the block that builds each fix. The five fixes are blocks U1 to U5 of `docs/PLAN-phase2.md`; their place among F3 and F4 is the orchestrator's proposal until Hugo confirms it.

### D-94 — Order of the interface fixes: U1, U2, U3, then F3 with U5, U4, F4 · accepted · 13/12/2026
**Context:** D-93 left the place of blocks U2 to U5 among F3 and F4 as the orchestrator's proposal.
**Choice (Hugo):** "oui cet ordre": U1 (the values in the core), U2 (states, red night's reds, targets, zoom buttons on iPhone), U3 (words and numbers, sentence case, the accent's edges), then F3 with U5 (one set of drawn icons and symbols, the seven hunting symbols drawn once), then U4 (on the map), then F4.
**What it changes:** D-92's order between F2 and F4. After F4 nothing changes: the missions designed with the tablet, then the tablet.

### D-95 — C3 is closed without a build: the published regions cover it · accepted · 13/12/2026
**Context:** C3 asked for contours and hillshade for Metz – Luxembourg, then Provence, and figures to decide Normandie. The map workshop found on 13/12/2026 that Normandie is built and published; that the old `provence` map (relief only) is covered by the published BD TOPO regions with their contours (PACA, Occitanie for its western edge); and that Metz – Luxembourg, the one map without contours, is in the test group since that day, while the published Luxembourg and Grand Est maps have contours on each side of the border. Building it would need a change in `elevation.py` to take two height sources.
**Choice (Hugo):** "Non, c'est pas la peine du coup": nothing is built, C3 is closed.
**What it changes:** the C3 row of `docs/PLAN-phase2.md`. Not checked by anyone: how the contours of the two maps look stacked at the border, and Provence's western edge (read from the regions' boxes, not seen on a map).

### D-96 — Railways and motorways drawn too heavy: treated with U4 · accepted · 13/12/2026
**Context:** two notes of `docs/BACKLOG.md` about the map's own style: motorways and their slip roads too thick, and railways merging into a black mass in a station or a yard at a middle zoom (Hugo on his iPhone, Luxembourg). U4 already changes what is drawn on the map and is judged by Hugo on the phone.
**Choice (Hugo):** "oui pour les rails avec U4", to the orchestrator's proposal that named both.
**What it changes:** U4 also covers the map style for railways and motorways, in the day and night styles, the same on both phones. The two backlog rows leave the backlog when U4 is merged.

### D-97 — The iPhone in French now; one session on the PC and one on the Mac at the same time · accepted · 13/12/2026
**Context:** each block is built on the PC (core and Android), then on the Mac (iPhone). While the PC builds U5 the Mac has nothing in the order of D-94. The iPhone app is in English only, which the interface audit counts as a gap between the two phones (finding 1).
**Choice (Hugo):** "Fais des session sur les deux machine en même temps à la limite si c'est possible", and to the orchestrator's proposal to put the Mac on the French translation of the iPhone meanwhile: "Oui lance".
**What it changes:** D-41's one workstream at a time, for this case: one working session per machine, never two in the same files. A block *iPhone in French* is added to `docs/PLAN-phase2.md`, outside the order of D-94, with Android's words as the reference.

### D-98 — F4: how a sector is saved on a point and carried in the text to paste · accepted · 13/12/2026
**Context:** F4 draws a sector from a stand. The plan and the field-tools study left open how it is saved on the point and written in the text to paste, a choice that is hard to reverse once phones exchange it. The PC session proposed a form before writing any code.
**Choice (Hugo):** "Je valide f4", to the proposal as put to him: an optional `sector` field on a point, written "from to range", the two edges in degrees from true north to one decimal, the arc running clockwise from the first to the second, the range in whole metres from 1 to 20000; on screen the edges are magnetic bearings in the user's unit, like every other bearing; one sector per point for now; in the text to paste a new packed field 8 giving, for each point, its number of sectors then each sector's edges in tenths of a degree and its range, written only when some point has a sector; set from the point's sheet like the measure, the panel saying "A drawing, not a safety device."
**What it changes:** F4 is built on this form on both phones. An older version reads the point as a plain point and drops only the sector; older texts are unchanged. The per-point count leaves room for several sectors later without a new field; showing more than one is not built.

### D-99 — Panels: a section header is not a row, the title matches its buttons; About shows the build · accepted · 13/12/2026
**Context:** testing both phones on 13/12/2026, Hugo could not tell categories from rows in Settings, found the panel title too small beside its buttons, and could not tell which build was on his Android phone: every build says 0.1.0-dev.
**Choice (Hugo):** "UI pas claire, on sait pas qu'est ce qui est une catégorie et ce qui est un sous menu, le mot réglage est disproportionnellement petit par rapport aux boutons (gros c'est voulu je sais pour les gants)"; of Android: "ça reste confusing"; and "ok ajoute le numéro de commit dans À propos".
**What it changes:** `docs/DESIGN.md` has one rule for every panel on both phones: title, section header with a rule above, row, scroll hint; touch targets stay large. About shows the short commit and the build date, and says when the files differ from the commit. Done on iPhone by #69, on Android by #72.

### D-100 — After the first evening on both phones: a quieter map, and what was missing · accepted · 14/12/2026
**Context:** on 13/12/2026 Hugo tried the S7 and the iPhone indoors with everything up to F4.
**Choice (Hugo):** "les chemins un poil plus gris ou alors un poil plus fin car ça ressort vraiment trop"; "la couleur des rivières est différente des points d'eau"; "J'ai du mal avec les bâtiments en noir, peut-être garder gris c'est pas si mal"; "marquer un petit peu plus les ombres"; "il faut pouvoir nommer les zones"; "on peut pas déplacer un point tout court"; "on ne peut pas faire pivoter la carte" (iPhone); "les deux apps gardent quand tu ferme mais rouvrent pas au même endroit que tu as quitté"; "Le mode nuit sur le s7 conserve une bande grise lumineuse en haut ainsi que la boussole qui change pas".
**What it changes:** by day paths are greyer and thinner, buildings grey, rivers and water bodies one blue, relief shading stronger (this replaces the black buildings of the earlier map look). A point can be moved from its sheet; an area shows its name on the map; the iPhone map turns with two fingers; both apps reopen at the place, zoom and bearing they were left at (core setting `LastView`); at night the phone's bars and the compass follow the theme. Done by #77 (Android, core, map style) and #76 (iPhone).
**Left open, Hugo to decide:** a tint by altitude; a rework of *All actions*; red night ("difficile si t'es pas absolument dans le noir"); "Pouvoir ajouter plusieurs sources de carte"; the iPhone has neither *All actions* nor the Map panel of Android. **Not in the apps:** "La mer en bleu": the map files carry no sea from zoom 10, to fix in `OSTIE-Maps`.

### D-101 — Four choices left open by D-100 · accepted · 14/12/2026
**Context:** D-100 left four questions open. The orchestrator put them to Hugo with options; he answered "a b a a".
**Choice (Hugo):** 1 (altitude) a: nothing more, the stronger shading is judged first; no tint by altitude. 2 (*All actions*) b: the screen is kept, with group titles that stand out clearly from the lines. 3 (red night) a: left as it is, it is a mode for full darkness; night serves in between. 4 (several map sources) a: several sources can be saved, and the user chooses which one cuts a map; no two sources drawn on top of each other.
**What it changes:** *All actions* gets marked group titles on both phones, as a rule in `docs/DESIGN.md`. The sources screen keeps a list and the cut asks which source to use. No work on an altitude tint or on red night until Hugo asks again.

### D-102 — The sea in the French maps comes from OpenStreetMap; a *Stand* entry in the short menu · accepted · 14/12/2026
**Context:** the BD TOPO maps carried no sea from zoom 10, so the sea showed white (D-100). `OSTIE-Maps` #26 writes it from OpenStreetMap's water polygons (ODbL), a new source in the French maps, credited beside the IGN. Separately, Hugo found no hunting tools on either phone: they sit only inside a point's sheet.
**Choice (Hugo):** to "Je publie la Provence avec la mer, puis les autres régions côtières dès que chacune passe ses contrôles ?": "Oui". To an entry in the short menu that drops a point at the crosshair and opens its sheet on Rings and Sector: "Oui mais on doit trouver un autre nom plus évocateur que poste (y compris en anglais)", then "Va pour affut / stand même si on le changera plus tard je pense".
**What it changes:** the coastal French regions are rebuilt with the sea and sent under D-87 as each passes its checks. The short menu gets *Stand* (*Affût*) on both phones; the name may change, so it lives in the strings only.

### D-103 — The app offers the open aerial photos of France and Luxembourg; a sector takes the short way · accepted · 14/12/2026
**Context:** D-65 and D-66 kept every tile address out of the app: the guide lists the open ones and the user pastes one. Testing on 14/12/2026, Hugo looked for the IGN photos in the app and did not find them. The orchestrator reminded him of D-65 and gave three options (keep the rule; a button that opens the guide; the app offers a list).
**Choice (Hugo):** "on va les trucs open source sur lesquels on a le droit, ou du moins ça laisse présager qu'on a le droit de télécharger, garder hors ligne pour un usage personnel [...] Proposons France et Luxembourg. [...] Et en plus, la possibilité de rajouter des cartes perso [...] il faut pouvoir les nommer [...] Oui, je reviens sur moi, mais j'avais pas compris ça. [...] il faut que ce soit bien rangé, que ce soit clair dans le menu".
**What it changes:** replaces, for these sources only, the sentence of D-65 "the app never puts one in the address field" and the matching limit of D-66. The app offers the open sources of France and Luxembourg whose terms allow keeping tiles offline for personal use, each with its attribution and licence, apart from the user's own sources, which always carry a name. The list is kept once, in the core; no real tile address appears anywhere else in code, tests or fixtures. Unchanged: never a Google address, never a source that needs a key (D-29), the guide still lists the other open addresses, nothing is downloaded before the user chooses a source and an area. Another country is a new decision.
**Also (same day):** Hugo set the right edge of a sector first and got the large arc: "Bug si tu déposes d'abord le coin droit du poste (ou voulu ?)". A sector now takes the side of 180° or less whichever edge is set first, with *Other side* for the rare wider one; the stored form of D-98 is unchanged (#87).

### D-104 — The Map panel becomes a list of layers the user orders; tunnels are told apart · accepted · 15/12/2026
**Context:** after a first try on both phones, Hugo found that *Show first* gives no order one can see. It only moves a map among the drawn maps, or a photo among the photos; the view (*Map*, *Photo*, *Lines over photo*, *See-through photo*) decides which kind is above. He drew a list of layers, each with a box, a handle and its own transparency. The orchestrator proposed the list below.
**Choice (Hugo):** "oui stp" to the layers in place of the four views and to a trial of the tunnels on a small area first; for the order, "poignée + fleche : la poignée met l'ordre la fleche affiche".
1. One list of layers, the top line drawn on top. Each line has its place, shown or not, and its transparency by - and +.
2. All the drawn maps are one line, *Map*; the same maps as lines only are another, *Map lines* (it replaces *Lines over photo*), with buildings as an outline. Photos and image maps have one line per source, only when they cover what is on the screen.
3. The order is set by dragging a large handle.
4. *Official maps* and *My own maps* become *Maps from the app* (ready-made regions) and *My additions* (cuts and imported files), on the same screen.
5. Roads in tunnels are drawn apart from open roads. A trial on a small area comes before any region is rebuilt.
**What it changes:** D-64, points 5 and 6, and the four views of D-72, point 1: the user sets the order again. D-64, point 9 ("no slider to drag, no fine gesture"): this one drag is allowed, with a handle large enough for gloves.
**Settled the same day:** the arrow was a misunderstanding. Hugo agreed ("voila parfait") to the simple line: the handle for the order, a box to show or hide, - and + for the transparency, no arrow. Up and down buttons may come later if dragging with gloves proves hard.
**Open:** how a transparent drawn map looks where its own parts overlap is to be tried before it is promised.

### D-105 — The iPhone app goes to TestFlight · accepted · 15/12/2026

Hugo asked on 15/12/2026 to send the iPhone app to TestFlight, for himself as an internal tester first.

1. A placeholder icon ("OS" on the panel grey) until Hugo's own logo replaces `icon-1024.png`.
2. Export compliance answer: no non-exempt encryption (`ITSAppUsesNonExemptEncryption = NO`). The app only uses the system's HTTPS and a SHA-256 check of downloads; the core's `Sealer` and `Signer` have no implementation in the app while team mode is shelved (D-67). To be asked again when team mode comes back.
3. Hugo's Apple team id (`DEVELOPMENT_TEAM`) is written in the project in the repository, by his yes of 15/12/2026, so that a pull no longer clashes with his local signing. It is not a secret: every signed app carries it.
4. The build number is the date and time (`ios/set-build-number.sh`), undone after each upload.
5. Creating the app in App Store Connect, signing and the upload stay Hugo's alone (his Apple account and keychain).

### D-106 — The app icon · accepted · 15/12/2026

Replaces point 1 of D-105. The icon is the one Hugo chose on 15/12/2026: contour lines round a summit with its triangle, a dashed trail, a faint grid, on cream paper. It is the same on both phones. On the iPhone in dark mode it is the same drawing in inverted colours (iOS 18 dark appearance), at Hugo's request; Android has the light one only. `tools/icon/icon.py` draws all of them, one drawing with two palettes. On Android, an adaptive icon shrinks the drawing so that the dark contour, the summit and the triangle stay inside the safe circle of any launcher's mask.

### D-107 — A public download of the Android app, signed with Hugo's own key · accepted · 15/12/2026

Agreed by Hugo on 15/12/2026. A tester could not find how to install the app and probably took GitHub's *Download ZIP* of the source: its pictures went into his phone's gallery. So:

1. One link, no account: `https://github.com/head0/OSTIE2/releases/latest/download/OSTIE.apk`, at the top of the README and of both guides. A GitHub release, made by a workflow started by hand from `main` only (`.github/workflows/release.yml`), whose one file is always `OSTIE.apk`.
2. It is signed with a key only Hugo holds, made once by `tools/release/set-up-release-key.ps1` outside the repository and given to the workflow as secrets. The build refuses to make a release without it and never signs one with the test key of the repository, which is public. Losing the key or its password means no update can ever install over the app again.
3. versionCode is the number of commits of `main`, so each release installs over the one before; versionName is `0.1.<that number>-<date>`. Only ARM phones (arm64-v8a, armeabi-v7a), no shrinking yet.
4. The test builds of *Actions* keep the test key. The two do not install over each other: whoever has a test build saves their points with *Send everything*, uninstalls, installs the download and pastes them back (the guides give the steps). Notes, photos of points, the full detail of tracks, maps, sources and settings are not carried over.
5. An empty `.nomedia` at the root of the repository keeps the pictures of an unzipped source out of Android galleries.
6. Google's developer verification of apps installed outside the Play Store is to cover every install source from 2027; no date was given for France or Luxembourg on 15/12/2026. It is not built for now; a free *limited distribution* account (up to 50 devices, no identity paper) exists if it comes to that.

### D-108 — Climb and profile along a line, north lock, measures that stay; *Stand* leaves the menu · accepted · 16/12/2026

**Context:** only the straight measure shows the climb and the profile; a measure is lost, or kept as a plain line with no circles, when the next one starts. D-107 is taken by the Android download (#108).
**Choice (Hugo, "mets les deux lots dans OSTIE 2"):** two blocks, on both phones.

1. **F7.** The sheet of a line, and of a recorded track, gives the climb and the descent along it and its elevation profile, next to its length and walking time. Where the relief does not cover the whole line, the app says so and gives no figure. A long press on the compass locks the map with north up the screen, in portrait and in landscape; another one unlocks it.
2. **F8.** A measure can be placed and stays on the map with its circles while another is made; several at once. It can be tied to a point. Placed measures are kept apart from points. *Stand* leaves the short menu: every point already has *Rings* and *Sector*.

**What it changes:** D-102's *Stand* entry in the short menu. Recording a track does not change.
**Open, to settle before F8:** what tying means when the point is moved or deleted, whether *Stand* stays in *All actions*, and the circles' distances offered.

### D-109 — A drawn line can be edited; no drawing with a finger · accepted · 16/12/2026

**Choice (Hugo):**

1. **F9**, after F8: the points of a line already drawn can be changed ("pouvoir modifier une ligne aussi").
2. Drawing a line freehand, with a finger, is left aside: a finger already moves the map, so it needs a mode of its own, and Hugo finds that too complicated ("trop compliqué, on laisse de côté"). It is in the backlog.

**Proposed by the orchestrator, for Hugo to correct:** editing is done at the crosshair, with no drag: move, delete or add a point, go on from the end, undo, done. Areas get the same. Recorded tracks are not edited.

### D-110 — Missions carry itineraries of three kinds · accepted · 16/12/2026

**Context:** D-76 drew a mission as a name, one route and its points, prepared then followed. Hugo described on 16/12/2026 what he wants of an itinerary, and chose to have it in OSTIE ("dans ostie").
**Choice (Hugo):**

1. Three kinds of itinerary: **main**, the way planned; **alternative**, another way to the destination; **return / exit**, the way to a known fallback point.
2. For each: total distance, climb and descent, an estimated time that can be adjusted, waypoints, difficulties of the ground, following it in reverse, and whether the maps it needs are on the phone.
3. Several can be prepared in advance without starting any.

**Proposed by the orchestrator, to settle with Hugo when F5 is designed:** a line style per kind; a pace for the time (slow, normal, fast); difficulties as the steep parts worked out from the relief, streams crossed if the map's data allows it, and notes the user puts along the way, since the app cannot know the state of a path; a *Fallback* button while following, in a straight line to the return itinerary, as the app computes no route before R1.
**What it changes:** D-76's mission of one route. F5 and F6 come after F9, since a way has to be corrected to be prepared well; they are designed first, then built, and may take more than two blocks.

### D-111 — F8 settled; two new symbols, Base and Camp · accepted · 16/12/2026

**Context:** D-108 left three points open before F8. Hugo accepted the orchestrator's three answers ("lance") and added two symbols.
**Choice (Hugo):**

1. A placed measure tied to a point follows it when the point is moved. When the point is deleted the measure stays, no longer tied.
2. *Stand* leaves the short menu and *All actions*. The *Hide* symbol of the hunt stays, and every point keeps *Rings* and *Sector*.
3. The circles of a placed measure offer the same sets as a point's rings, from 50 m to 1 km, and the automatic spacing of today's measure for long distances.
4. Two symbols for points: a house, **Base**, and a tent, **Camp**, the same words in both languages, on both phones.

**What it changes:** closes the open part of D-108; D-102's *Stand* entry goes everywhere.

### D-112 — The round buttons on the right: Map, Menu, Search, then Actions · accepted · 16/12/2026

**Choice (Hugo, on a screenshot of his iPhone):** from top to bottom, the column of round buttons is **Map** (the stacked sheets), **Menu**, **Search**, then the orange **Actions** button, which stays at the bottom. Before: Menu, Search, Map, Actions. The same on both phones, portrait and landscape.

**What it changes:** the order only; what each button does, its size and its gamepad letter stay.

### D-113 — The mission design is accepted, with two additions · accepted · 19/12/2026

**Context:** D-110 asked for a design before any code. It is drawn ([`DESIGN-missions.md`](DESIGN-missions.md), 30 pictures); Hugo saw it and said to build it ("oui fait le bloc").
**Choice (Hugo):**

1. The design as drawn, with its twelve picks: an itinerary is one of the user's lines; the words *Principal*, *Variante*, *Repli*; *Missions* first in the short menu.
2. Added: **the latest time to turn back**, so as to be back before dark, shown before leaving and while following ("rajoute l'heure limite").
3. Added: **the mission banner can be tucked to the side** by a small arrow, and comes back by the same arrow ("une petite flèche et ça se range, tu recliques sur la flèche ça ressort").

**Proposed by the orchestrator, not objected to:** *off the way* at 100 m, not 50, since the Galaxy S7's position wanders under trees; the track recorded with the screen off on Android (block 2) before the block that follows a mission (F6a), since a mission of several hours cannot be followed with the screen on.
**What it changes:** F5 and F6 are built in the order F5a, F5b, block 2, F6a, F6b, F6c.

### D-114 — A screen that explains the app, at first start and in the settings · accepted · 19/12/2026

**Choice (Hugo):** a screen shown the first time the app starts, and readable again from the settings, which explains everything: the tools and the menus. Both phones. It is built last, after the missions, in a session of its own.
**What it changes:** one more block at the end of the plan (G1).
