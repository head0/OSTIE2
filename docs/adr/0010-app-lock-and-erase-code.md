# ADR 0010 — A lock for the app, and a code that erases what is personal

**Status:** proposed · written 15/12/2026 · Hugo's question of 15/12/2026: Face ID or a code to open the app, plus a second code that, typed in, erases points, lines and the rest and leaves only the topographic map. Nothing is decided or coded from this.

Marks: **[code]** read in this repository on 15/12/2026 (`origin/main` 3d3056f). **[doc]** from the official Apple or Android page linked. **[not verified]** an assumption or a forum report, to check before building on it.

## 1. What OSTIE keeps that is personal

| What | Android | iPhone | What it reveals |
| --- | --- | --- | --- |
| **Session journal**: points (name, note, symbol, position, rings, sector), lines, areas, measures, tracks | `files/sessions/<id>.ostie`, one JSON line per event [code] | `Application Support/sessions/` [code] | Every place marked and every way walked, with times. **It is a journal: a point deleted in the app keeps its creation line (name, note, position) in the file** ([`session-file.md`](../formats/session-file.md)) [code]. Older sessions stay as separate files [code] |
| **A track being recorded** | Same journal, saved as it grows [code] | Same [code] | Where the phone is going right now |
| **Photos of points** | None: the format has a photo reference (`PhotoRef`, a SHA-256) but no screen takes photos yet [code] | None [code] | — |
| **Line or area being drawn** | `files/drawing` [code] | in memory [not verified] | The shape in progress |
| **Last view** (centre, zoom, bearing) | `SharedPreferences "ostie"`, key of `LastView` [code] | `UserDefaults`, same key [code] | Where the map was last looked at: the first thing shown at start |
| **Author identity** | `SharedPreferences "ostie"`, `author` [code] | [not verified] | Ties this phone to what it sent |
| **Settings** (theme, grid, formats, hunting offset, pills, layers) | small files in `files/` and `SharedPreferences` [code] | `UserDefaults` / `@AppStorage` [code] | Little; the hunting offset and the *Stand* tools say what the phone is used for |
| **Own sources** (name and address of a tile server) | `SharedPreferences` (`SourceStore`) [code] | [not verified] | Which services the owner uses |
| **Maps** (regions, cuts, imported files) and their list | `Android/data/ostie.app/files/maps/` with `index.json` [code] | `Documents/maps/` with `index.json`, **visible in the Files app and in Finder** (`UIFileSharingEnabled`, `LSSupportsOpeningDocumentsInPlace`) [code] | Regions show the area of interest; **a cut of photos or an imported file shows a precise area**, and its default name is the date and time of the cut [code] |
| **Downloads in progress** | `files/downloads/`, `incoming.*`, `area.*` [code] | `Application Support/downloads/` [code] | The region being fetched |
| **Notifications** | Android's download manager shows the region being downloaded (`VISIBILITY_VISIBLE`) [code] | none [code] | The region's name, on the lock screen |
| **Clipboard** | *Copy position*, *Send or paste* put positions and whole sessions in it [code] | Same (`UIPasteboard`) [code] | Positions, readable by the next app that pastes. Android clears the clipboard after a while from Android 13 only ([secure clipboard](https://developer.android.com/privacy-and-security/risks/secure-clipboard-handling)) [doc]: **not on the S7 (Android 12)** |
| **What was sent** | Texts shared to messaging apps (`ACTION_SEND`) [code] | Same [code] | Lives on in the messaging app and on the other phone, out of OSTIE's reach |
| **App switcher thumbnail** | Not hidden: no `FLAG_SECURE` [code] | Not hidden [code]; iOS keeps a snapshot of the last screen [not verified] | The last map screen, with its points, in the app switcher |
| **Logs** | OSTIE logs no positions [code]. **On Hugo's S7, permanent logging is on since 09/12/2026** (`persist.logd.logpersistd`, files in `/data/misc/logd`): what MapLibre writes there, tile addresses included, is not known [not verified] | none from OSTIE [code] | Possibly the tiles looked at, that is the places |
| **System backups** | `allowBackup="false"` [code]: no Google backup, no adb backup; but on some makers' phones Android 12 and later still copy the app in a **device-to-device transfer** unless `dataExtractionRules` excludes it ([Android 12 changes](https://developer.android.com/about/versions/12/behavior-changes-12#backup-restore)) [doc] | `Documents` and `Application Support` go into **iCloud and computer backups** by default ([iCloud backup](https://developer.apple.com/documentation/foundation/optimizing-your-app-s-data-for-icloud-backup)) [doc]; `isExcludedFromBackup` is only a hint to the system, and Apple advises against it for user documents ([isExcludedFromBackup](https://developer.apple.com/documentation/foundation/urlresourcevalues/isexcludedfrombackup)) [doc] | A full copy of the journal elsewhere, out of reach of any erase code |
| **Caches** | `cacheDir` (MapLibre) [code] | `Caches/style.json` [code] | Tiles recently drawn [not verified] |

Both systems already encrypt the app's private files at rest, with keys freed by the phone's own unlock ([Android file-based encryption](https://source.android.com/docs/security/features/encryption/file-based), [Apple Data Protection](https://support.apple.com/guide/security/data-protection-sece8608431d/web)) [doc]. A locked phone in someone's hand is therefore already closed; the question here is **an unlocked phone**, or one opened under pressure.

## 2. The lock

**Two ways to check who opens OSTIE:**
- **The phone's own check**: the system dialog of Face ID, Touch ID, fingerprint, or the phone's code as fallback. Android: `BiometricPrompt` with `BIOMETRIC_STRONG | DEVICE_CREDENTIAL` (API 30 and later) ([biometric dialog](https://developer.android.com/identity/sign-in/biometric-auth)) [doc]. iPhone: `LAContext` with `.deviceOwnerAuthentication`, which falls back to the passcode ([Face ID login](https://developer.apple.com/documentation/localauthentication/logging-a-user-into-your-app-with-face-id-or-touch-id)) [doc]; Face ID needs a usage text in the app [not verified]. Nothing new to remember; a key in the Keystore or the Keychain can be tied to this check.
- **OSTIE's own code**: digits on OSTIE's own large keypad. Its use: someone who knows the phone's code (a family member, a colleague) still cannot open OSTIE. Needed anyway if there is an erase code (section 3), since a fingerprint cannot be "the other finger" reliably.

**When it locks:** at start, and when OSTIE comes back after more than N minutes behind other apps or with the screen off (N = 0, 1, 5 or 15; 5 suggested). Not while the screen stays on in front.

**What stays possible while locked:**
- **Recording a track** goes on (iPhone in the background [code]; Android only while OSTIE is on screen today [code]). The lock screen of OSTIE shows nothing of the map behind it.
- **Over the lock screen (D-56, Android)**: the two collide. Suggested: when the app lock is on, OSTIE over the lock screen shows the map and the position but **hides points, lines and tracks** until unlocked.
- **A file opened with OSTIE** (a map, a source, a pasted text): it waits behind the lock, then is handled.
- **The app switcher** gets a plain cover (Android `FLAG_SECURE` makes screenshots blank ([LayoutParams](https://developer.android.com/reference/android/view/WindowManager.LayoutParams)) [doc]; that it also blanks the recents thumbnail is [not verified]; iPhone: a cover view when the scene goes inactive).

**Field cost:**
| Situation | System biometrics | OSTIE's code |
| --- | --- | --- |
| Gloves | Fingerprint fails; Face ID works | Works with large keys (OSTIE's own keypad, F-05) |
| Red night | **The system dialog is drawn by the system, in its own colours: likely white or grey, which spoils night vision** [not verified] | Drawn by OSTIE in red |
| A quick look | ~1 s for Face ID; a fallback code is slower | 4 to 6 digits, ~2 s |
| Wet finger, balaclava, camouflage paint | Fingerprint and Face ID often fail; then the phone's code | Works |
| Forgotten code | The phone's code opens it | **With OSTIE's code only, what is personal is lost for good** (no recovery without a server or a backdoor). Suggested: the phone's own check always opens it too, unless the user chooses "OSTIE's code only" |

## 3. The erase code

**What it erases:** every session journal (points, lines, areas, tracks, the track being recorded), the drawing in progress, the last view (reset to the country), the author identity (a new one is made), the clipboard if it holds OSTIE's text, notifications of OSTIE, and the cuts and imported maps (optional, see questions). **What stays:** the downloaded regions, the world map, the app itself, settings that say nothing (theme, grid). **Afterwards** OSTIE looks like a phone that has the maps and was never used in the field: an empty *My points and tracks*, the map centred on the country.

**Deleting files versus destroying a key:**
- **Deleting the files** is simple, but on flash storage the old blocks may remain until the storage controller reuses them, and they are encrypted only with the phone's own keys, which an unlocked phone has. Neither Apple nor Android promises that one deleted file is unrecoverable; both erase a whole device by **destroying keys**, not by overwriting ([Apple Data Protection](https://support.apple.com/guide/security/data-protection-sece8608431d/web), [Android FBE](https://source.android.com/docs/security/features/encryption/file-based)) [doc].
- **Encrypting OSTIE's personal files with a key of its own, then destroying the key**: the key lives in the Android Keystore or the iPhone Keychain, kept on this device only (not in backups, not synced). Erasing = deleting that key (one call, near instant), then deleting the files at leisure. What remains on flash is ciphertext whose key is gone. Standard primitives only, as DECISIONS asks (*no custom crypto*, Tink on Android, CryptoKit on iOS): AES-256-GCM per file, a fresh key at first use. Android Keystore keys can be "rollback resistant" where the hardware supports it ([Android FBE](https://source.android.com/docs/security/features/encryption/file-based)) [doc]; the S7's support is [not verified]. A Keychain item may survive the app being uninstalled [not verified], so the erase code must delete it explicitly.
- **Cost on the S7:** a session journal is a few hundred kB at most; AES-GCM on that is a few milliseconds even on the S7 [not verified, to measure]. Maps (hundreds of MB) are not encrypted: they are public data, and decrypting them on each draw would cost too much.
- **Migrating existing data:** at the first start of the version that encrypts, OSTIE encrypts the existing journals, checks it can read them back, and only then deletes the plain copies (whose blocks may remain on flash, as above: say so once).

**If OSTIE is killed halfway:** the erase writes a one-line marker first, then destroys the key, then deletes. At every start, before anything is shown, a marker found means: finish the erase. With the key approach the dangerous step (the key) is atomic; the rest is cleanup.

**Against doing it by accident, and still quick:**
- The erase code is set on purpose, in Settings, twice, and cannot equal or start like the unlock code.
- No confirmation question after it is typed: a question would show what is happening. It looks exactly like a correct unlock, with an empty notebook.
- Settings says plainly, when it is set: "This code erases your points, lines and tracks for good. There is no undo."
- **Wrong-code limit:** suggested as a delay (30 s after 5 wrong codes, growing), **not** as an automatic erase: an automatic erase can be set off by a child or by someone trying codes, and would lose data far more often than it would protect it.

## 4. Honest limits

- **A face or a finger can be forced**; a code can be demanded. Biometrics protect against a stranger finding the phone, not against someone holding the owner.
- **Copies elsewhere survive:** iCloud or computer backups, a device-to-device transfer, texts sent in messaging apps, the other phone that received them, a screenshot.
- **The erasing can be noticed.** A forensic tool, or someone who knows OSTIE, may see that a map was used but the notebook is empty, that the author identity is new, that maps were downloaded for an area with no point in it, or find leftovers on flash.
- **Being seen erasing can itself be dangerous, or an offence** (destroying evidence, obstruction) in some places and situations.
- OSTIE must never present this as protection for someone searched by armed people.

**Wording the app shows** (in Settings, above both codes; and in the guides):

> **What this lock does and does not do.** It keeps your points, lines and tracks from someone who picks up your unlocked phone. It does not protect you if someone forces you to unlock it. The erase code deletes them from this phone only: copies in backups, in messages you sent, or on other phones remain, and a specialist may tell that something was erased. Erasing data can be illegal or dangerous in some situations. Do not rely on OSTIE to protect you in danger.

> **Ce que ce verrou fait, et ne fait pas.** Il protège tes points, lignes et traces de quelqu'un qui prend ton téléphone déverrouillé. Il ne te protège pas si on te force à le déverrouiller. Le code d'effacement les efface de ce téléphone seulement : les copies dans les sauvegardes, dans les messages que tu as envoyés ou sur d'autres téléphones restent, et un spécialiste peut voir que quelque chose a été effacé. Effacer des données peut être illégal ou dangereux dans certaines situations. Ne compte pas sur OSTIE pour te protéger en cas de danger.

## 5. Options

| Option | What | Size | Risk of losing data, ordinary users | Core | Each app |
| --- | --- | --- | --- | --- | --- |
| **A. Lock with the phone's own check** | System biometrics or phone code at start and after N minutes; app-switcher cover; over-lock-screen hides personal layers; journal excluded from backups and transfers; OSTIE's clipboard marked sensitive | 1 block per phone | None (the phone's code always opens) | When to lock (timer, states), what is hidden while locked | System dialog, cover, backup rules |
| **B. A + OSTIE's own code + erase code by deleting files** | OSTIE's keypad (red at night, gloves); a second code that deletes the personal files, marker for a kill halfway; delay after wrong codes | A + 1 block per phone | Low, from a mistaken erase code; none from forgetting if the phone's check stays allowed | Code rules (length, not equal, not a prefix), code hashing with a standard KDF, wrong-code delay, the erase list and marker | Keypad screen, file deletion |
| **C. B + personal files encrypted, erase by destroying the key** | As B, but the journal is encrypted with a device-only key; the erase deletes the key first | B + 1 to 2 blocks per phone, plus migration | Low, but a lost key (a broken Keystore after a system update, a restore to a new phone) loses the notebook: a backup path is then needed [not verified how often] | Encrypted journal format, migration rules | Keystore / Keychain key, Tink / CryptoKit |

**Recommendation: A first, then B if Hugo still wants the erase code; C only if leftovers on flash matter to the people who would use it.** A costs little, loses nothing, and closes the commonest case (the phone picked up unlocked, the app switcher, backups). B gives Hugo's erase code with the plain field keypad. C is the only one that makes the erase thorough, at the cost of a format change and a new way to lose data.

## Questions for Hugo

1. **Who is this for?** A hunter who does not want his stands seen, or someone who could be searched? *Suggested: the first; OSTIE says plainly it is not for the second (section 4).*
2. **May the phone's own code always open OSTIE?** *Suggested: yes, by default; "OSTIE's code only" as a choice, with the warning that a forgotten code loses the notebook.*
3. **Should the erase code also erase your cuts of photos and imported maps,** which show precise areas? *Suggested: yes; the downloaded regions stay.*
4. **Over the lock screen (D-56) with the lock on:** map and position only, points hidden? *Suggested: yes.*
5. **Wrong codes:** a growing delay, never an automatic erase? *Suggested: yes.*
