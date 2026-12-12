# OSTIE project rules

OSTIE must stay simple to use, simple to read and simple to take over. These rules apply to every change; a change that breaks one is refused, however good it is otherwise.

## 1. KISS, verifiable

- **One sentence.** Every function can be explained in one sentence to someone who has never seen the app. Otherwise it is too complicated.
- **Budgets per version.** V0.1: 5 screens at most, 5 settings at most. Going over a budget means removing or merging something else.
- **One way to do each thing.** Not two paths to drop a point.
- **No "just in case" code.** We write what an F-xx requirement of the [specification](docs/specification.md) asks for, nothing else.

## 2. Written for whoever takes over

- Every structural decision has its entry in [docs/DECISIONS.md](docs/DECISIONS.md): what is chosen, why, what is rejected. A decision is only reversed by a new entry that replaces it.
- Comments explain **why**, never **what**.
- Everything in English: code, comments, docs and specification (D-11).
- File and message formats are documented in [docs/formats/](docs/formats/) (D-17).

## 3. Dependencies

- A recognised library rather than in-house code as soon as the problem is solved elsewhere.
- Every dependency is listed below with its reason. Adding one requires a decision entry.
- Versions pinned in `gradle/libs.versions.toml`, updated deliberately, one update per change.

| Dependency | Role | Reason |
| --- | --- | --- |
| Kotlin stdlib, kotlinx.serialization | Language, formats | Official JetBrains libraries, multiplatform |
| Jetpack Compose, AndroidX Activity | Interface | Current Android standard (D-13) |
| MapLibre Native Android | Offline map | Open source, PMTiles (D-09) |
| Noto Sans glyphs (Protomaps basemaps-assets) | Map labels | SIL Open Font License, bundled for offline use (D-25); licence in `app/src/main/assets/fonts/OFL.txt` |
| Meshtastic protobufs *(V0.3)* | Meshtastic format | Interoperability, GPL-3.0 |
| Google Tink *(tests only for now; in the app with V0.2)* | Checks the protocol test vectors | The crypto library of the Android app (D-20, D-32); no Google services needed |
| protobuf-java *(tests only)* | Decodes the messages of the test vectors | Google's reference implementation of Protocol Buffers (D-33) |
| Python `cryptography`, `protobuf`, `grpcio-tools` *(vectors script only, `tools/protocol/`)* | Make the protocol test vectors | Reference Python libraries, unrelated to Tink; `grpcio-tools` brings the `protoc` compiler |
| ktlint *(build only)* | Formatting | Kotlin standard style, checked in CI |
| `mgrs` 1.6.0 (NGA GEOTRANS) and GeographicLib `GeoConvert` *(reference table only, `tools/mgrs/`)* | The two independent sources our MGRS code is checked against | Not in the app or the build: only needed to regenerate the committed table |

MGRS: our own code, see D-17 and D-22; checked against the table of [tools/mgrs](tools/mgrs/README.md).

## 4. Tests

- Every F-xx requirement has at least one test whose name starts with its number (`F17_privateObjectIsNeverSent`).
- The core (`core/`) is tested without Android, on the JVM and on an iPhone simulator at every change.
- No change goes in if the build, the tests or the formatting check (ktlint) fail.

## 5. Measured budgets

Measured on the floor device, a Galaxy S7 (D-18); going over a budget blocks like a failing test.

| Budget | Threshold | Requirement |
| --- | --- | --- |
| Map display | < 3 s | F-01 |
| Map smoothness (pan, zoom) | ≥ 30 frames/s | F-01 |
| Memory | < 300 MB | — |
| Position message | Fits in one Meshtastic packet (≤ 200 bytes) | F-10 |
| App size | < 50 MB without maps | — |
| Battery | To be set after the first field measurement | — |

## 6. Formats and versions

- The `.ostie` file and the messages carry a version number from their first line. An older version must always remain readable.
- App versions are numbered (0.1.0, 0.2.0…), each listed in `CHANGELOG.md`.

## 7. Organisation

- At least two maintainers before V1.
- One change = one pull request, small, tied to a requirement or a bug. Reviewed by another maintainer.
