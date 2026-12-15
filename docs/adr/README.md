# Architecture decision records

Longer records for decisions that are expensive to reverse: options, trade-offs, a pick. Each one is proposed until Hugo accepts it; once accepted it gets a one-line D-xx entry in [`../DECISIONS.md`](../DECISIONS.md) pointing here, so that file stays the single list. No code depends on a proposed record.

## The four topics of the brief of 08/12/2026

| Topic | Where it stands |
| --- | --- |
| Map renderer | **Already accepted:** MapLibre Native (D-09), in use since pull request #2. Not reopened. |
| Package format | **Already accepted:** PMTiles files listed by a catalogue (D-09, D-23, `formats/map-catalogue.md`). What is still open is how the files are *built* from other sources and where contours go: [0001](0001-map-build-pipeline.md), [0002](0002-contours-and-elevation-sources.md). |
| How the iOS-portable core is shared | **Already accepted:** Kotlin Multiplatform common code (D-17), compiled for iOS at every build. How Swift consumes it (framework packaging) is decided when the iPhone app starts: accepted in [0008](0008-iphone-app.md). |
| Crypto library | **Accepted in principle:** Google Tink on Android, CryptoKit on iOS, behind core interfaces (D-20). What is still open is the exact envelope both must produce: [0003](0003-crypto-envelope.md), and how the message inside is encoded: [0004](0004-message-encoding.md). |

## Accepted on 08/12/2026 (D-30 to D-33)

| No. | Decision | Pick |
| --- | --- | --- |
| [0001](0001-map-build-pipeline.md) | Building map files from any source | One tile schema (the Protomaps one the style already reads); Planetiler with one mapping file per source |
| [0002](0002-contours-and-elevation-sources.md) | Contours and elevation sources | Contours built in advance as a vector file per region; GDAL for elevation; relief file format unchanged |
| [0003](0003-crypto-envelope.md) | Crypto envelope | Sign, then seal: Ed25519 inside AES-256-GCM, random nonce, HKDF-SHA256 for sub-keys; byte layout both libraries produce natively |
| [0004](0004-message-encoding.md) | Encoding of radio messages | Protocol Buffers (proto3) |

## Proposed on 09/12/2026

| No. | Decision | Proposal |
| --- | --- | --- |
| [0005](0005-maps-from-outside.md) | Maps from outside the catalogue: imagery, other servers, maps made on a computer | Open aerial photos already work as a source added by its address; build the opening of a source file and of an MBTiles file; no imagery in the catalogue; nothing for Google |

## Proposed on 11/12/2026

| No. | Decision | Proposal |
| --- | --- | --- |
| [0006](0006-text-to-paste.md) | Elements as a text to paste (F-30, D-75, D-78) | Capitals and digits (Crockford base32) after the marker `OST1`; Protocol Buffers in columns, positions to 1 m as differences; pieces of at most 160 characters (one SMS), each with a 4-symbol check; preview, duplicates skipped, the receiving phone is the creator |
| [0007](0007-elevation-sources-other-countries.md) | Elevation sources for the other countries of D-79 (block C9) | Switzerland swissALTI3D, Netherlands AHN, Wallonia MNT 2021-2022, Flanders and Brussels DHMV II, Spain MDT02/MDT05, Germany the DGM1 of each Land: all open, 5 m contours; Italy only regional LiDAR (Alto Adige, Tuscany), else 10 m. Order: Switzerland, Benelux, Spain, Germany, Italy |

## Proposed on 12/12/2026

| No. | Decision | Proposal |
| --- | --- | --- |
| [0008](0008-iphone-app.md) | How the iPhone version is made | The shared Kotlin core called from Swift, iPhone screens in SwiftUI, the map with MapLibre Native iOS (same files and styles); code in `ios/` of this repository; iOS 18 and later; first block: Luxembourg offline with its style and the grid |

## Proposed on 13/12/2026

| No. | Decision | Proposal |
| --- | --- | --- |
| [0009](0009-field-tools.md) | Field tools for hunting, hiking and reconnaissance (D-76) | Pure maths first, both phones, logic in the core: F1 mils, back bearing, slope at the crosshair; F2 sun and moon pills; F3 walking time, perimeter, hunting symbols, rings around a point; F4 a sector from a stand; F5–F6 missions. The app informs, never permits; weather, wind forecast and seasons are out |

## Proposed on 15/12/2026

| No. | Decision | Proposal |
| --- | --- | --- |
| [0010](0010-app-lock-and-erase-code.md) | A lock for the app, and a code that erases what is personal (Hugo's question of 15/12/2026) | Inventory of what OSTIE keeps per phone; three options: A the phone's own check at start and after a few minutes, app-switcher cover, no backups of the journal (1 block per phone); B plus OSTIE's own code and an erase code that deletes the files; C plus the journal encrypted with a device-only key that the erase code destroys. Recommended: A, then B; C only if leftovers on flash matter. Honest limits and the wording the app shows, in English and French |
