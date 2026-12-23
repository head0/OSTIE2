# ADR 0006 — Elements as a text to paste

**Status:** accepted by Hugo on 11/12/2026 (D-80) · written 11/12/2026 · for F-30, D-75, D-78 (block X1)

## In one table

Hugo answered four questions on 11/12/2026 before this was written: positions to **1 m**, an element already on the phone is **skipped**, tracks go **lightened**, with two actions (*send everything* and *choose what to send*), and **notes stay** on the phone. What is left to pick:

| # | Question | Pick | Other options |
| --- | --- | --- | --- |
| 1 | What the text looks like | Capital letters and digits only, in a block that starts with `OST1` and ends with a full stop. Unreadable for a person, but no phone, app or hand copy can spoil it, and it can be read aloud letter by letter | Plain words and MGRS (readable, but two to three times longer for a line or a track and broken by some accents); letters of both cases (a sixth shorter, but a radio voice cannot say the case and some apps change it) |
| 2 | How compact | Positions to 1 m, each point written as its distance from the previous one; symbols and colours as numbers; names as they are | One block per element (a third longer for points); a home-made layout (7 % shorter, but code of our own, D-12) |
| 3 | Long texts | Cut in pieces of at most 160 characters: one piece is one SMS, one Rattlegram message, one mesh packet. Each piece says "2/3", carries a 4-letter check, and can be pasted in any order. A missing or damaged piece is named | One long block without checks; a 1-letter check (misses too much) |
| 4 | On import | A preview first, then *Add*; what is already on the phone is skipped; the pasted elements become the phone's own (it can edit and delete them); one *Undo* | Carry the element's identity to replace an older copy (+7 characters each; Hugo chose *skip*) |
| 5 | Left out | Notes, photos, times, the author, the private/shared mark | — |

**Sizes with the pick** (from the script, see "How it was checked"):

| What | Characters | SMS, Rattlegram messages or 172-byte mesh packets |
| --- | --- | --- |
| One point with a 12-letter name | 62 | 1 |
| **Ten points** | 290 | **2** |
| A line of 20 points | 190 | 2 |
| An area of 6 points | 94 | 1 |
| One hour of track, lightened to 57 points | 338 | 3 |

**What Hugo decides:** accept the five picks as a whole, or name the ones to change. Two open points at the end need a word too: the marker `OST1` if the app is renamed, and pasting a private element.

## Context

D-75: the user turns chosen elements into a text, carries it by any messaging app, and pasting it in OSTIE on another phone recreates them. No server, nothing live, not team mode (D-67). D-78: the text will travel by SMS, by Rattlegram over a walkie-talkie or by a mesh radio, so it must be short, survive an SMS and a hand copy, and be cut in checked pieces; the 172 bytes of the shelved protocol are the size of a piece. Nothing here changes format version 1 of the objects (`formats/objects.md`) or the protocol (`protocol/`).

What can spoil a text on its way:

- **SMS:** 160 characters if every character is in the GSM 7-bit set, only 70 if a single one is not (an emoji, `ê`, `ç`, a curly quote). Longer texts are cut by the phone into parts of 153.
- **Messaging apps:** wrap long lines, sometimes change quotes and dashes, turn `*word*` into bold, add a link preview. They do not change capital letters or digits.
- **A hand copy or a radio voice:** confuses `O` and `0`, `I`, `L` and `1`; cannot carry the case of a letter; groups letters in fives.
- **Rattlegram:** sends at most about 170 bytes of text per message (from its documentation, not measured here). **Mesh:** 172 bytes per packet for OSTIE (D-28, not confirmed on hardware).

## 1. The alphabet and the look

| | Option | For | Against |
| --- | --- | --- | --- |
| A | Plain words: `P 31UFQ1234567890 danger Source;` | A person can read it and type it | Two to three times longer for a line or a track (15 characters per position); a name with `ê` or an emoji makes the SMS fall to 70 characters; a messaging app may change its punctuation |
| **B** | **Crockford base32**: `0-9` and `A-Z` without `I`, `L`, `O`, `U` | Every character is in GSM 7-bit and in every keyboard; case does not matter; a hand copy writing `O` for `0` or `I`/`L` for `1` still reads; each character can be spelled on a radio; names with accents or emoji cost nothing extra in the SMS | A person cannot read the content; 1.6 characters per byte |
| C | Base64 (both cases, digits, `-` `_`) | A sixth shorter than B (ten points: 208 symbols instead of 250) | The case is lost on a radio and by some apps' auto-capitals; `-` and `_` get changed or eaten by formatting |

**Pick B.** The person reads the preview on the receiving phone, not the text.

**How OSTIE finds it in a message with other words around:** a piece is

```
OST1 1/2 EAE1 182000000490EM31…2WM 2S87.
```

- `OST1`: the marker and the version of this format. The letter `O` never appears in base32, so the marker cannot turn up inside the data. A newer version (`OST2`) is shown as "made by a newer OSTIE, update it".
- `1/2`: piece 1 of 2.
- `EAE1`: the text's identity, 4 symbols. All pieces of one text carry the same; it also checks the whole text once put back together (see 3).
- the data, any length.
- `2S87`: the check of this piece, the last 4 symbols.
- `.`: the end of the piece. Anything after it is ignored.

The reader is lenient: capitals or not, spaces, dashes and line breaks anywhere inside the data (a hand copy in groups of five reads), `O` read as `0`, `I` and `L` as `1`. It finds every piece in what is pasted, whatever comes before, between or after.

## 2. How compact

**Positions.** Whole hundred-thousandths of a degree: 1.1 m north–south, 0.7 m east–west at 49° N. Rounded half away from zero from the decimal text of format version 1. The first point of the text is written in full; every other point as its difference from the previous point of the text, across elements. Ten points spread over 3 km then cost 4 bytes each instead of 8. At 10 m the text is barely shorter (ten points: 138 bytes instead of 156, still 2 SMS), which is why 1 m was proposed and Hugo took it. MGRS digits (option A) are not used: 15 characters for each position, and a line written in MGRS is mostly repeated zone letters.

**Names** go as they are (UTF-8): an accent costs one more byte, not the whole SMS. **Symbols and colours** are numbers in a fixed table, in the order of `formats/objects.md` (`point` 0, `danger` 1 … `custom` 9, then the sixteen NATO symbols, then the six hunting symbols of F3, 26 to 31, added in December 2026; `red` 0 … `white` 7). A new symbol or colour is added at the end, never in between; a number the reader does not know reads as a plain point or as red, like an unknown value in format version 1. A `custom` symbol carries its glyph.

**The layout.**

| | Option | Ten points | Line of 20 | For | Against |
| --- | --- | --- | --- | --- | --- |
| B1 | Protocol Buffers, one message per element | 200 bytes, 3 SMS | 90 bytes | The most usual way to write a protobuf schema | Each point pays about 4 bytes of tags and lengths: one SMS more for ten points |
| **B2** | **Protocol Buffers, one message in columns** (all kinds, then all names, all symbols, all coordinates) | **156 bytes, 2 SMS** | 93 bytes | Within 8 % of the smallest; a standard format any protobuf library reads, the same family as the shelved protocol (ADR 0004); a field added later is skipped by an older reader | Columns are less natural to read than one block per element |
| C | A home-made byte layout | 145 bytes, 2 SMS | 84 bytes | The smallest | Our own format code, against D-12; no room for a later field without a new version |
| A | Plain words and MGRS | 347 characters, 3 SMS | 347 characters, 3 SMS | Readable | See 1 |

**Pick B2.** The schema:

```proto
syntax = "proto3";

// The whole text to paste, before it is cut in pieces. Every repeated number is packed.
message Paste {
  repeated uint32 kind  = 1; // one per element: 0 point, 1 line, 2 area, 3 track, 4 mission (F6c); left out when all are points
  repeated string name  = 2; // one per element, in order: the number of names is the number of elements
  repeated uint32 style = 3; // one per element: the symbol of a point, the colour of the others; left out when all are 0
  repeated uint32 count = 4; // one per element that is not a point: its number of points (a mission: 0; with a mission it is written even if every count is 0)
  repeated sint32 coord = 5; // latitude then longitude of every point, in 1/100000 degree, each minus the previous one of its axis (the first minus 0)
  repeated string glyph = 6; // one per point whose symbol is custom, in order
  repeated uint32 rings = 7; // per point, in order: its number of rings, then each radius in metres; left out when no point has rings
  repeated uint32 sectors = 8; // per point, in order: its number of sectors (0 or 1), then for each its two edges in tenths of a degree from true north (0 to 3599) and its range in metres; left out when no point has a sector
  repeated uint32 route = 9; // F6c, per mission in order: its pace (0 slow, 1 normal, 2 fast), its number of itineraries, then for each its kind (0 main, 1 alternative, 2 return) and the place of its line among the elements of the text (counted from 0, in the order written); written whenever a mission is there (a slow mission with no itinerary is all zeros), left out otherwise
  repeated uint32 leave = 10; // F6c, one per mission in order: when it leaves, in minutes since 1970 (0: not set); left out when no mission has a time
}
```

**A mission** (kind 4, fields 9 and 10, F6c, December 2026, D-92). A mission is one element with no points: its name, a style of 0 and a count of 0 (so a reader that does not know the kind stays in step with the columns), and its places in fields 9 and 10. Sending a mission sends its itineraries' lines as elements of the same text, the user's points within 50 m of them (the points of the way), and the mission last; the mission points at its lines by their place among the elements. The reader gives the mission the pace, the leaving time and the itineraries (kind and line) in the order written; a place that is not a line of the text (unreadable, out of range, a point, a second main) is no itinerary. A text with only a mission still reads. A reader never loops as long as a number in the text says: a count of rings, sectors or itineraries stops where its column ends; a leaving time outside the years 2000 to 2100 reads as not set.

**What a version before F6c does with it** (tested in `PasteMissionTest` and `tools/paste/make_vectors.py`, `decoded_by_a_version_before_missions`): kind 4 is a kind it does not know, so it skips the element (it takes its count of 0) and counts it with the elements that cannot be drawn (*1 could not be drawn*); fields 9 and 10 are fields it does not know and drops. It reads and adds every line and every point of the text. It never breaks.

**Pasting a mission** (the rule for objects of 4 applies): it is *already there* when a mission of the same name has the same itineraries, in order and by kind, each one a line equal (same kind, name, number of points and positions to 1/100000 degree) to the pasted one. Its pace and leaving time are not compared and never overwrite. Otherwise it is added, and its lines are looked up on the phone first: a pasted line equal to one the phone has is that one, never a second copy; one it does not have is created. So pasting twice adds nothing, pasting a mission whose lines are already there adds only the mission, and a pasted mission never points at a line that is not there. A mission of the same name with other itineraries is another mission. *Undo* removes what was added.

**Rings around a point** (field 7, F3, December 2026). Written only when at least one point of the text has rings, so a text without rings is byte for byte what it was. A version that knows field 7 reads, for each point, a count then that many radii (whole metres, 1 to 20 000, at most four: what `PointRings` keeps); a column cut short leaves the points after it without rings. An older version skips the unknown field (a decoder must skip any field number it does not know): the points, their names and symbols arrive, the rings alone are lost. Worked example and its reading by an older version: `rings` in `tools/paste/vectors.json`.

**Sector from a point** (field 8, F4, D-98, December 2026). Written only when at least one point of the text has a sector, so a text without one is byte for byte what it was. For each point a count, then that many sectors of three numbers: the edge where the arc starts, the edge where it ends (clockwise), both in tenths of a degree from true north (0 to 3599), and the range in whole metres (1 to 20 000). Today a point has at most one sector and a reader keeps the first that reads; the count leaves room for more without a new field. A column cut short leaves the points after it without a sector. An older version skips field 8: the points arrive, the sectors alone are lost. Worked example and its reading by an older version: `sector` in `tools/paste/vectors.json`.

A kind the reader does not know is skipped with its points (every kind but a point has a count, so the rest still reads). Which Kotlin library writes it is chosen with the code; the wire format is small enough to write by hand, as the script does.

## 3. Pieces

The bytes are cut every 86 bytes; each part becomes 138 symbols at most, and with its head and check a piece is **at most 160 characters**: one SMS in GSM 7-bit, under Rattlegram's 170 bytes, under the 172 of a mesh packet. A text has at most 99 pieces (8.5 kB, about 500 points); above that the export asks to choose fewer elements.

| | Option for the check | Against |
| --- | --- | --- |
| a | None per piece, one at the end | A damaged SMS is found only once everything is pasted, and nobody knows which one to send again |
| b | Crockford's own check symbol (1 character) | Misses about one damaged piece in 37 |
| **c** | **4 symbols per piece**: the first 20 bits of the SHA-256 of `OST1`, `k/n`, the identity and the data, written without spaces | 6 characters per piece (space and check) |

**Pick c.** A damaged piece goes unnoticed about once in a million. The text's identity is the first 20 bits of the SHA-256 of the whole text: once the pieces are put back together, it is computed again, so the whole text is checked too.

**On the receiving phone:** the pieces can be pasted one by one, in any order, or all at once with words around them. OSTIE keeps the pieces it has until it has them all and says what is missing: "Piece 2 of 3 is missing" or "Piece 2 of 3 is damaged, ask for it again". Pieces of two different texts are kept apart by their identity.

**On the sending phone:** one text holding all the pieces, one per line, for the share sheet (an SMS app sends it as one long message, any messaging app as one), and each piece on its own with a *Copy* button, for Rattlegram or a radio.

## 4. On import

| | Option | Pick |
| --- | --- | --- |
| Identity | (i) The element's id travels (26 characters) or a short tag (7): a newer version replaces the older one. (ii) No id: a pasted element is a new one, and one equal to an element already on the phone is skipped. (iii) No id, always a new copy | **(ii)**, Hugo's pick. *Equal* means: same kind, same name, same number of points, and the phone's own points rounded to 1/100000 degree give the same numbers. Pasting the same text twice adds nothing. A moved point arrives as a new one; the user deletes the old one |
| Creator | The pasted element keeps its sender as creator, or the receiving phone is its creator | **The receiving phone** writes the `object.create`, so it is the creator: under D-42 it can rename, move and delete what it received. Nothing in format version 1 changes. The text does not say who sent it |
| Visibility | — | Private, like every new object (D-06) |
| Preview | Add at once, or show first | **Show first:** the map moves to the pasted elements, drawn but not yet added, with a list: "4 elements: 3 points, 1 line. 1 already on your phone. *Add* / *Cancel*". If no installed map covers them, it says so |
| Undo | — | After *Add*, one *Undo* removes exactly what was added (the phone is their creator, so it may) |

Elements that cannot be drawn are skipped and counted in the preview: a line under 2 points, an area under 3, a position outside ±90° / ±180°. A track arrives as a track, with its name; it does not grow afterwards.

## 5. What is in, what is left out, what comes later

**In (Hugo, 11/12/2026):** two actions. *Send everything*: every point, line, area and track on the phone. *Choose*: tick points, lines, areas and tracks. A track is lightened before it goes: Douglas-Peucker with a 10 m tolerance, which keeps every bend wider than 10 m (a synthetic hour of walking, 720 fixes, becomes 57 points and 3 SMS).

**Left out on purpose:** notes (Hugo), photos (one photo is thousands of SMS), the times of a track, the author, the private/shared mark, the *On the map* eye, ids. Requirement F-17 (a private object never leaves the phone) is shelved with team mode (D-67, D-68): pasting is the user's own act on elements they chose, so the private/shared mark is not looked at. To revisit if team mode comes back.

**What a later transport reuses as it is:** the piece. An SMS, a Rattlegram message and a mesh text message each carry one piece unchanged, and the receiving OSTIE reads it with the same reader, whether it was pasted or received. A transport adds nothing to the format; sealing the pieces (ADR 0003) would be a decision of that transport, with team mode.

## Worked example

Three points and one line, near Luxembourg:

| Element | Kind | Name | Symbol or colour | Points |
| --- | --- | --- | --- | --- |
| 1 | point | Parking | vehicle | 49.611600, 6.131900 |
| 2 | point | Source | water | 49.614210, 6.135530 |
| 3 | point | Falaise | danger | 49.618050, 6.129870 |
| 4 | line | Montée | blue | 49.611600, 6.131900 · 49.612480, 6.133010 · 49.613350, 6.134720 · 49.614210, 6.135530 · 49.616020, 6.133100 · 49.618050, 6.129870 |

Encoded: 91 bytes, more than the 86 of one piece, so two pieces (2 SMS):

```
OST1 1/2 EAE1 182000000490EM31E9NPJVK728356VVNE9HPA4G78SGPRRB9EDJH41TDDXQ79GX9CMD081060422408658KS1KPX0J6ETJMA0KB0B006XC48J2MP0ER03QG1NR0XC0NC06H03TG2WM 2S87.
OST1 2/2 EAE1 0EB07185 AXP4.
```

Pasted on another phone, they give back the four elements with every position rounded to 1/100000 degree (`49.6116`, `6.1319`…); "Montée" keeps its accent.

**Test vectors:** [`tools/paste/vectors.json`](../../tools/paste/vectors.json), made by [`tools/paste/make_vectors.py`](../../tools/paste/make_vectors.py). A future implementation must reproduce, for the example: the 91 bytes (`payload_hex`), the identity `EAE1`, the two pieces above, the same text cut every 40 bytes (`pieces_of_40_bytes`, three pieces), and the decoded elements; and the symbol, colour and kind tables in their order. CI runs `make_vectors.py --check`, so the file is always what the script makes.

## How it was checked

`python tools/paste/make_vectors.py` (standard library only) encodes every case with the pick, cuts it, then for each one:

- reads the pieces back pasted in reverse order, inside a French sentence, with the last piece in small letters, grouped in fives, `0` written `o` and `1` written `l`: same bytes, same elements;
- reads the first piece alone: the missing piece 2 is named;
- changes one symbol of a piece: that piece is reported damaged;
- decodes and compares with the elements rounded to 1/100000 degree.

The sizes of options A, B1, C, base64 and 10 m come from the same script and the same data: ten points spread over about 3 km with names of 3 to 12 letters (one with an emoji glyph), a line of 20 points 100 m apart, an area of 6 points 300 m apart, an hour of track made of a fix every 5 seconds at 4 km/h along a wandering path. Real tracks bend differently: the 57 points of the hour are an estimate.

Not checked: a real SMS between two phones, Rattlegram, a mesh radio, a messaging app's handling of the text. Those are tests for the block's code.

## Open points

1. **The marker `OST1` if the app is renamed** (Jalon, Vallon, Ubac are proposed). It is a format name, not the app's name: the proposal is to keep it whatever the app is called, so that texts already sent still read. Changing it is free until code exists.
2. **Pasting a private element** (see 5): the pick ignores the private/shared mark while F-17 is shelved. It needs a line in `DECISIONS.md` with this record.
3. **Rattlegram's 170 bytes and the mesh's 172** are not measured. The reader accepts pieces of any length, so if a transport needs smaller pieces, only the writer's cut changes (the script's `pieces_of_40_bytes` shows it).
4. **Which protobuf library** writes it in the app (D-12): chosen with the code. The wire format is about sixty lines by hand.
