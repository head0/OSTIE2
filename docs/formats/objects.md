# Objects of a session, version 1

What a session holds: points, notes, tracks, lines, areas, placed measures, missions. This page says which kinds exist, which fields each one carries, how every value is written, and what private and shared mean. The file these objects are saved in is described in [`session-file.md`](session-file.md); this page is about what is inside the `fields` of its events.

A test (`ObjectsFormatDocTest`) reads this page and the code: a kind, field, visibility, colour or symbol that exists in the code without a table row here fails the build.

## How an object is built

An object is not stored as such. It is what remains once every event about it has been applied (D-05):

- `object.create` gives the first fields, among them `kind` and `visibility`;
- `object.update` gives new values for some fields; an empty value removes the field;
- `object.delete` removes the object for good, if the object's creator wrote it (see "Who decides").

For each field the value of the most recent event wins (the event with the highest stamp), whoever wrote it. The one exception is `visibility`, which only the creator of the object decides (see "Who decides"). Every value is text. A field or a kind a reader does not know is kept and passed on untouched, so a module or a newer version can add its own.

## Kinds

The `kind` field says what the object is. It is set at creation and never changes.

| Kind | What it is | Fields it uses |
| --- | --- | --- |
| `poi` | A point of interest (F-03). | `lat`, `lon`, `name`, `note`, `symbol`, `glyph`, `photo`, `rings`, `sector` |
| `note` | A text that is not a marked point. Declared; no screen writes it yet. | `note`, `name`; `lat` and `lon` if it is tied to a place |
| `track` | The path a device has travelled, recorded as it moves (F-02). | `name`, `path.<n>` |
| `measure` | A measure placed on the map (F8, D-108, D-111), added in December 2026: a start, maybe an end, circles round the start, maybe a point it is tied to. The measure being made, with the crosshair as its end, is not an object: it lives on the screen. A version that does not know the kind keeps the object and passes it on, and shows nothing. | `name`, `lat`, `lon`, `end`, `rings`, `tied` |
| `line` | A line drawn by hand: a route, a boundary (F-20). | `name`, `colour`, `note`, `path.<n>` |
| `area` | An area drawn by hand: a zone (F-20). A line whose last point joins the first. | `name`, `colour`, `note`, `path.<n>` |
| `mission` | A walk prepared in advance (F5, D-110, D-113), added in December 2026: a name and up to three kinds of itinerary, each one of the user's `line` objects, named by its id. It holds no points of its own: its points on the way are the user's points near its lines. The mission being followed (which itinerary, which way, the track) is the phone's own state, never in the session. A version that does not know the kind keeps the object and passes it on, and shows nothing. | `name`, `main`, `alt`, `return`, `leave`, `pace`, `note` |

Every kind also carries `kind` and `visibility`.

## Fields

| Field | Meaning | How the value is written |
| --- | --- | --- |
| `kind` | What the object is. | One of the kinds above, or a kind owned by a module. |
| `visibility` | Whether the object may leave the device. | `private` or `shared`, see below. Absent or unknown reads as `private`. Only the value written by the object's creator counts. |
| `name` | The one line of text shown with the object (the "one line of text" of F-03, the name of F-20). | Free text, UTF-8. One line by convention; the format does not forbid a line break. |
| `note` | A longer free text. | Free text, UTF-8. |
| `lat` | Latitude of a point, or of the start of a placed measure. | WGS84 decimal degrees as text, `.` as the decimal mark, south negative: `49.6116`. |
| `lon` | Longitude of a point, or of the start of a placed measure. | WGS84 decimal degrees as text, `.` as the decimal mark, west negative: `6.1319`. |
| `symbol` | The symbol of a point. | An id of the symbols table below. Absent or unknown: a plain point. |
| `glyph` | What a `custom` symbol draws. | An emoji, or 1 to 3 letters. Only read when `symbol` is `custom`. |
| `colour` | The colour of a line or an area. | A name of the colours table below. Absent or unknown: the default. |
| `rings` | The rings drawn around a point (F3, D-91 point 6), added in December 2026. A placed measure (F8) keeps its circles in the same field, the same way, round its start. | Radii in whole metres, from 1 to 20000, separated by one space, smallest first: `100 200`. At most four. Absent or empty: no rings. A reader skips what is not a whole number in range. A version that does not know the field keeps it and passes it on, as any field it does not know. |
| `sector` | The sector drawn from a point (F4, D-98), added in December 2026. A drawing, not a safety device. | Three numbers separated by one space: `from to range`, `300 20 250`. `from` and `to` are the two edges in degrees from **true** north, 0 to 360 (360 read as 0), at most one decimal with `.` as the decimal mark (`299.8`); the arc runs clockwise from `from` to `to`. `range` in whole metres, from 1 to 20000. One sector per point. Absent, empty, not three numbers in range, or `from` equal to `to`: no sector. The app shows the edges as magnetic bearings in the user's unit; the field stays true north, which does not change with place and years. A version that does not know the field keeps it and passes it on, as any field it does not know. |
| `photo` | The photo of a point. | The SHA-256 of the JPEG file: 64 hex digits, lowercase. See "Photo". |
| `end` | The other end of a placed measure (F8). | One `lat,lon` pair, as in a path chunk: `49.62,6.14`. Absent or unreadable: a measure of no length, circles round the start only. |
| `tied` | The point a placed measure follows (F8, D-111). | The object id of a point. The start of the measure is then where that point is, whatever `lat` and `lon` say (they keep its last place); the other end stays where it is. Absent or empty: not tied. An id that is no longer a point of the session reads as not tied. The app that deletes a point writes the point's last place in `lat` and `lon` of every measure tied to it and clears `tied`. |
| `main` | A mission's main itinerary, the way planned (F5). | The object id of a `line`. One; absent or empty: no main. An id that is not, or no longer, a line of the session reads as a missing itinerary: the mission says so and counts nothing for it. |
| `alt` | A mission's alternatives: other ways to the same end (F5). | Object ids of `line` objects separated by one space, in the order shown. Absent or empty: none. An id that is not a line reads as a missing itinerary, as for `main`. A line is one kind of itinerary at a time in a mission. |
| `return` | A mission's returns: ways to a known fallback point (F5). | As `alt`. *Before you go* counts the first one that is still a line. |
| `leave` | When a mission leaves (F5). | UTC time to the minute: `2026-12-20T07:30Z`. Absent, empty or anything else: not set, the phone takes the present time. |
| `pace` | A mission's walking pace (F5, D-113 pick 8). | `slow` (walking times + 25 %), `normal`, `fast` (− 20 %). Absent or unknown: `normal`. |
| `path.<n>` | The points of a track, a line or an area, in chunks numbered `path.0`, `path.1`… | `lat,lon` pairs separated by one space. See "Points of a track, a line, an area". |

## Symbols

A point without `symbol` is a plain point. The ids below are the whole set of version 1 (D-14).

| Symbol | What it marks |
| --- | --- |
| `point` | A plain point. Same as no symbol. |
| `danger` | A danger. |
| `rally` | A rallying point. |
| `resource` | A resource. |
| `vehicle` | A vehicle. |
| `person` | A person. |
| `water` | Water. |
| `medical` | Medical help. |
| `observation` | An observation post. |
| `custom` | The user's own symbol: the `glyph` field holds what to draw. |

NATO ground units are named `nato.<affiliation>.<function>`. Each carries its MIL-STD-2525C code, the one TAK tools read (D-15).

| Symbol | 2525C code | What it marks |
| --- | --- | --- |
| `nato.friend.unit` | `SFGPU----------` | Friend, unit |
| `nato.friend.infantry` | `SFGPUCI--------` | Friend, infantry |
| `nato.friend.armour` | `SFGPUCA--------` | Friend, armour |
| `nato.friend.medical` | `SFGPUSM--------` | Friend, medical |
| `nato.hostile.unit` | `SHGPU----------` | Hostile, unit |
| `nato.hostile.infantry` | `SHGPUCI--------` | Hostile, infantry |
| `nato.hostile.armour` | `SHGPUCA--------` | Hostile, armour |
| `nato.hostile.medical` | `SHGPUSM--------` | Hostile, medical |
| `nato.neutral.unit` | `SNGPU----------` | Neutral, unit |
| `nato.neutral.infantry` | `SNGPUCI--------` | Neutral, infantry |
| `nato.neutral.armour` | `SNGPUCA--------` | Neutral, armour |
| `nato.neutral.medical` | `SNGPUSM--------` | Neutral, medical |
| `nato.unknown.unit` | `SUGPU----------` | Unknown, unit |
| `nato.unknown.infantry` | `SUGPUCI--------` | Unknown, infantry |
| `nato.unknown.armour` | `SUGPUCA--------` | Unknown, armour |
| `nato.unknown.medical` | `SUGPUSM--------` | Unknown, medical |

Hunting symbols (F3, ADR 0009), added in December 2026. They mark places only. A version that does not know them shows a plain point, as for any unknown id; nothing else in the format changes. In the text to paste they are numbers 26 to 31, after the NATO symbols (ADR 0006: new symbols go at the end).

| Symbol | What it marks |
| --- | --- |
| `high-seat` | A high seat: a stand one goes back to. |
| `hide` | A hide on the ground. |
| `game-seen` | Where game was seen. |
| `shot` | Where a shot was fired. |
| `blood` | Blood found on a search. |
| `found` | Where the animal was found. |

Two symbols for everyone (D-111, F8), in the general group of the panel. A version that does not know them shows a plain point, as for the hunting symbols; nothing else in the format changes. In the text to paste they are numbers 32 and 33, after the hunting symbols (ADR 0006). The drawings are `drawings/symbols/sym_base.svg` and `sym_camp.svg`, read by both phones.

| Symbol | What it marks |
| --- | --- |
| `base` | A base: a house. |
| `camp` | A camp: a tent. |

## Colours

A short list of names, not free RGB: each platform draws a name in the shade that reads well on its map, and an export to another tool turns a name into that tool's own colour.

| Colour | Note |
| --- | --- |
| `red` | The default: what an object without `colour`, or with a name the reader does not know, is drawn in. |
| `orange` | |
| `yellow` | |
| `green` | |
| `blue` | |
| `purple` | |
| `black` | |
| `white` | |

An unknown value is not an error and is not rewritten: it stays in the journal, so a newer version that knows it shows it.

## Points of a track, a line, an area

The points are kept in fields named `path.0`, `path.1`, `path.2`… Each one is a chunk of the line:

```
"path.0": "49.6116,6.1319 49.6117,6.132"
```

- A pair is `latitude,longitude` in WGS84 decimal degrees, rounded to a millionth of a degree (about 0.1 m). Pairs are separated by one space.
- The line is every chunk read in the order of its number. The numbers need not follow each other without gaps; the next chunk takes the highest number plus one.
- A pair that cannot be read is skipped, the rest of the line is kept.
- **A track only grows:** recording adds a new `path.<n>` in an `object.update` now and then, and never writes an old chunk again. A long track costs many small events instead of one event rewritten again and again.
- **A line or an area can be corrected:** writing a `path.<n>` again replaces that chunk (the most recent value wins, as for every field), and writing it empty removes it.
- **An area is closed by its kind**, not by its points: the first point is not written a second time at the end, the reader joins the last point to the first. An area needs three points to enclose anything.

Limit of version 1: if two devices each add the chunk with the same number to the same object without having seen each other, only the more recent of the two chunks is shown. Both events stay in the journal.

## Photo

The journal never holds an image. A point's `photo` field holds the SHA-256 of the JPEG file, as 64 lowercase hex digits; the file itself is kept beside the session under the name `<sha-256>.jpg`.

- A device refuses to write a value that is not 64 lowercase hex digits. The value becomes a file name, so nothing else may pass.
- A malformed value received from elsewhere reads as "no photo".
- One photo per point. An empty value removes it.
- The reference follows the rule of its object: the `photo` of a private point never leaves the device, and neither may its file.

Not defined in version 1: in which folder the files are kept, and how a file reaches another device.

## Private and shared

| Visibility | Meaning |
| --- | --- |
| `private` | The object never leaves the device: no event about it is sent or exported, whatever the channel (F-17). The default (D-06). |
| `shared` | Every event about the object may be sent to the members of the session and written in an export. |

### Who decides

Only the **creator** of an object decides its visibility (D-36). The creator is the author of its `object.create` event.

- `visibility` is the one field that does not follow "the most recent value wins, whoever wrote it": only the values written by the creator count, and among them the most recent wins. A `visibility` written by anyone else stays in the journal and has no effect.
- A device refuses to write the visibility of an object it did not create.
- As long as the `object.create` event of an object has not arrived, nobody decides: the object is private, is not shown and is not passed on.
- If two `object.create` events exist for one object, the creator is the author of the earlier one.
- **Deleting follows the same rule (D-42):** an `object.delete` only counts when the creator wrote it. A deletion written by anyone else stays in the journal and has no effect, on any device. A device refuses to delete an object it did not create. A deletion that counts is final: nothing written afterwards brings the object back.
- As long as the `object.create` event has not arrived, a deletion has no effect either. Once it is there the result is the same whatever the order of arrival.
- **Leader (not built yet):** D-36 and D-42 also let the leader of a group take back or delete any shared object, for everyone. Groups and their roles do not exist in version 1. The rule will be added in one place, the function `hasAuthority` of `SessionState.kt`: "or the author is the leader".

### Taking an object back

When the creator makes a shared object private again, the others are told and the object disappears from their devices; the creator keeps it (D-35).

- The `object.update` that holds `visibility: private` and nothing else is the **withdrawal**. It is the only event of a private object that may ever leave a device, and only for an object its creator had shared before.
- A device writes a change of visibility in an event of its own, apart from any other field changed at the same time, so that a withdrawal never carries anything else.
- On every device but the creator's, a private object is **withdrawn**: it is not shown and nothing of it is passed on, except the withdrawal itself, so that devices out of the creator's reach learn it too.
- The events received earlier stay in the journal of the others, and in their backups. What has been sent cannot be taken back; the withdrawal only stops it from being shown and passed on by devices that follow this page.
- Sharing the object again sends its whole history, and it comes back on the other devices.

### What is sendable

`Session.shareableEvents()`, which `SessionFile.export` and every transport go through:

- The visibility looked at is the **current** one of the object, not the one it had when each event was written.
- If it is `shared`, every event of the object is sendable, from its creation on.
- If it is `private`, none is, except the withdrawal described above.
- Events that concern no object (the session's name, events of a module without an object) are always sendable.
- A full backup (`SessionFile.backup`) holds everything, private objects included. It is for oneself only.

### What each transition sends

"Sendable" is what `shareableEvents()` contains about the object right after the transition. "Owner" is the creator's device, "the others" every other device. One test per row, in `SharingTransitionsTest`.

| # | Transition | Sendable events of the object afterwards | What the others end up with |
| --- | --- | --- | --- |
| 1 | Created private | None | Nothing. |
| 2 | Created shared | Its creation | The object. |
| 3 | Private → shared | The whole history: creation, every edit made while private, the change of visibility | The object as it is now, and all it has been. What was written while private leaves too. |
| 4 | Shared → private | The withdrawal only | The object disappears. The owner keeps it. |
| 5 | Edit while private (never shared) | None | Nothing. |
| 6 | Edit while shared | The whole history, the edit included | The edit. |
| 7 | Delete while shared | The whole history and the deletion | The object is removed there too. |
| 8 | Delete while private (never shared) | None | Nothing. They never had the object. |
| 9 | Edit after shared → private | The withdrawal only | Nothing of the edit. |
| 10 | Delete after shared → private | The withdrawal only; the deletion is not sent | Nothing more is needed: the object is already gone there. A device that missed the withdrawal can still get it. |
| 11 | Shared → private → shared again | The whole history, edits made while private included | The object comes back, as it is now. |
| 12 | Someone else writes the visibility of the object | Unchanged: that event has no effect | Unchanged. Nobody but the creator shares an object or takes it back. |
| 13 | A withdrawal received by another device | That device passes on the withdrawal only | Devices that never hear the owner directly lose the object too. |
| 14 | A withdrawal reaching a device that never had the object | None from that device | Nothing shown. It learns that an object it never saw was taken back, by whom and when; no content. |
| 15 | Events arriving in any order, the creation last | None from the receiving device as long as the creation is missing | The same result whatever the order. If the withdrawal is lost, they keep the object. |
| 16 | Taken back and edited in one go | The withdrawal only: the visibility is written apart from the edit | The object disappears; nothing of the edit. |
| 17 | `private` written again on an object never shared | None | Nothing: no withdrawal for what was never shared. |
| 18 | Someone else deletes a shared object | Unchanged: the whole history, that deletion included, which has no effect | Unchanged: the object stays, on every device. Nobody but the creator deletes an object. |
| 19 | Someone else deletes an object that was taken back | Unchanged: the withdrawal only | Unchanged. The owner keeps the object. |
| 20 | A deletion arriving before the creation | Nothing of the object from the receiving device as long as the creation is missing | No effect until the creation is known, then the same result whatever the order: deleted if the creator wrote it, kept if not. |
| 21 | Anything written after the creator's deletion | The whole history if the object was shared | The object stays deleted: a deletion by the creator is final. |

### Limits of version 1

- **Authors are not checked yet.** The author of an event is what the event says. Until events are signed (D-20), a device that lies about the author, or forges an earlier `object.create`, gets around the rule "only the creator decides". The rule protects against devices that are honest but not up to date.
- **A backup opened under another device identity.** The creator is a device id. Private objects of a backup opened on a device with a new id are made by "someone else": they are not shown, and their visibility can no longer be changed. A backup must be restored together with its identity.
- **No way yet to hide someone else's object on one's own map.** Since only the creator deletes (D-42), a member can no longer remove a shared object made by someone else, not even from their own device. Hiding it locally would be a separate thing, kept on the device and never sent; it does not exist in version 1.

## Changes

- **Version 1, missions (F5, D-110, D-113):** the kind `mission` and its fields `main`, `alt`, `return`, `leave`, `pace` added. Nothing existing changes: a file written before opens as it was, and a version without missions keeps them and passes them on (tested in `MissionsTest`). A mission travels in the text to paste since F6c (kind 4, fields 9 and 10 of [ADR 0006](../adr/0006-text-to-paste.md)): its name, pace, leaving time and itineraries with their lines; a text pasted twice never duplicates a line or a mission, and a version before F6c reads the lines and the points of such a text and skips the mission (counted as one element that could not be drawn).
- **Version 1, placed measures and two symbols (F8, D-111):** the kind `measure` gets fields (`end`, `tied`, and `lat`, `lon`, `rings`, `name` as for a point); symbols `base` and `camp` added at the end. Nothing existing changes: a file written before opens as it was. A measure is not carried by the text to paste (ADR 0006), which has no place for circles or a tie; the file and the backup keep it.
- **Version 1, deletion rule (D-42):** only the creator's `object.delete` counts. The layout and the field values are unchanged.
- **Version 1, sharing rules (D-35, D-36):** only the creator's `visibility` counts; taking a shared object back sends a withdrawal and the object disappears from the other devices. The layout and the field values are unchanged. The two open questions of the first text of this page are closed by these decisions.
- **Version 1:** first version of this page. Kinds `line` and `area`, fields `colour` and `photo` added; the rest was described in `session-file.md` until then.
