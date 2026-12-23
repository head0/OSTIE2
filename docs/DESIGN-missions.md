# Missions: the design (F5, F6)

*19/12/2026. The design D-110 asks for before any code: drawings and this page, for Hugo to judge. Nothing here is decided until he answers the questions at the end; the drawings show the recommended answer each time. Decisions it starts from: D-76, D-91, D-92, D-110. Rules and values: [`DESIGN.md`](DESIGN.md).*

**The drawings:** [`mockup/shots-missions/`](mockup/shots-missions/README.md), 30 pictures in order, one line each. The page they come from: [`mockup/missions.html`](mockup/missions.html).

## What a mission is

A mission is a walk prepared in advance, then followed out there.

- It has a **name** and up to three kinds of **itinerary** (D-110): the **main** one (the way planned), **alternatives** (another way to the same end), and a **return** (the way to a known fallback point, a farm, a car, a camp).
- Each itinerary is **one of your lines**: drawn at the crosshair, edited point by point (F9), measured with its climb and profile (F7). Nothing new to learn.
- Its **points on the way** are your own points that lie on the itinerary (a parking, a spring, a pass): no second list to keep.
- Before leaving, the mission says the length, the climb, the walking time at your pace, and whether you are **back before dark**.
- **Start** records the track and guides you along the itinerary. From the guiding banner you can switch to the alternative, fall back to the return, or turn back the same way.
- A mission travels to another phone in the **text to paste**, like points and lines (D-92).

## The path through the screens

Numbers are the pictures.

1. **Menu › Missions** (1): the list (2, 3), each with its main length and its number of itineraries.
2. **A mission** (4 to 6): its itineraries first, then the day and time of leaving, the pace, whether the maps and the relief cover every itinerary; at the bottom *Before you go* and **Start**. *Send the mission*, *Rename*, *Delete* lower in the list. In F5a **Start** is there but greyed (*Cannot act now*, DESIGN.md); touched, a short message says following comes in the next version. *Send the mission* is built in F6c (the line above *Rename*; see *As built in F6c*).
3. **Add an itinerary** (7): its kind, then *Draw it at the crosshair* (8, 9: the drawing panel the app already has) or *Take one of my lines*.
4. **An itinerary** (10, 11): length, climb, walking time, profile with the steep parts hatched and the points marked, *Edit the points* (F9), its kind, *Reverse it*, the points on the way, *Take out of the mission*.
5. **Before you go** (12 to 15): the answer first, in words: *Back before dark, 4 h 15 to spare*, or *Back after dark, 1 h 15 too late* (14). Then the main itinerary (length, walking time, climb, leaving and arriving), the return, the maps, the alternative.
   Under the answer, **the latest time to turn back** on the main (D-113). When the whole main is in time: *Leave the end by 15:58 at the latest*, then *by the return* (the end of daylight less the first return's walking time) or *by the same way* (the main walked back) with no return. When it is not: *Turn back by 15:45 at the latest*, then *2.4 km out on the main*, walking the main back the same way. It holds for someone at the planned pace or slower, not for someone ahead of it. *Plan* in the core defines it and its tests hold the cases (no return, already dark when leaving, no end of daylight).
6. **Following** (16 to 19): the map follows you; the readout as always; under it **the mission banner**, which is the *Go there* banner with two more lines:
   - the kind (*Main*), the arrow and the bearing of the way about 100 m ahead, so that it turns with the bends;
   - the next point and its distance along the way (*Source in 830 m*);
   - what is left to the end, with its walking time (*End 5.3 km · ≈ 2 h 25*);
   - *Back 13:03 · dark 17:02*, worked out again as you go, and the latest time to turn back (D-113).
   A small arrow on its side tucks the banner to the edge of the screen, and brings it back (D-113, F6a).
   The itinerary followed is drawn thicker; the others stay. Your track is the blue line of a track being recorded. The round buttons are those of the map, unchanged (D-112).
7. **Off the way** (20): over 100 m from the itinerary (D-113: quieter under trees where the GPS wanders) the banner says *Off the way*, its arrow points to the nearest point of the way, a dashed line joins them.
8. **Touching the banner** (21 to 23) opens the mission: the itineraries as a choice (✓ on the one followed), *Turn back*, the track, **End the mission**.
   - *Alternative* (24): guided to it, then along it.
   - *Return* (25): a straight dashed line to the nearest point of the return, then along it to the fallback point. Straight, because there is no routing before R1.
   - *Turn back* (26): the same itinerary, in reverse, from where you are.
9. **The end** (27, 28): what was walked, in how long, when you were back; the track saved under the mission's name and date.
10. **Received** (29): a pasted text holding a mission shows it before *Add*, as for points and lines (ADR 0006).
11. **Tablet** (30): the same parts, wider: the mission beside the map, the profile of the chosen itinerary under it. Drawn so that the phone design holds on a tablet (D-92); the tablet version itself stays a later study.

## As built in F5a

What the app does differently from the drawings, and why:

- An itinerary drawn from a mission is named after it and its kind (*Mission 1 – Return*), so that it is found again in **My points and tracks** › **Lines**.
- The kind of an itinerary changes at each press of its line (*Main*, *Alternative*, *Return*), as the settings lines do: no list screen for three words.
- One line style per kind on the map, as pictures 4 and 5 draw it: the main solid, an alternative in dashes, a return in dash and dot (`MapColours.WAY_*`). A line that is the main of one mission and the return of another is drawn as a main. The thicker line of the itinerary followed waits for F6a.
- The kind of a line changes at each press, and never takes a line out of the mission: a line that becomes the main trades places with the old main, which takes the kind and the place the line had (`Missions.setKind`), and a short message says so. *Add an itinerary* still replaces the main, since its line says so (*there is one already: replace it*).
- The leaving day and time change by − and + (a day, a quarter of an hour), the keys left and right doing the same on the line selected. With no time set, *Before you go* takes the next quarter hour.

## As built in F6c

- **Send the mission** is a line of the mission panel above *Rename*: it copies the text (the mission, its lines, the user's points within 50 m of them) and opens the message screen of *Send or paste*; back returns to the mission. *Send everything* and *Choose what to send* do not carry missions.
- **The format** is the one proposed above (kind `4`, fields `9` and `10`); the details and the rule for pasting twice are in ADR 0006. On the iPhone the same: the line sits above *Rename* in the mission panel, the paste preview counts missions, and the words are Android's. Measured: three itineraries of 40 points, 7 messages; the fixture mission (11 line points, two points) 3 messages.

## As built in F6a

What the app does differently from the drawings, and why:

- **Off the way at 100 m, the latest time to turn back and the banner that tucks** are as D-113 says. The tab is a small arrow on the right of the banner (pointing left to tuck, right to bring back); tucked, only the tab stays, at the left edge. While tucked, the tab turns red (the colour of errors) while you are off the way, and once the latest time to turn back or to leave the end is past, so that a tucked banner never hides the alarm; nothing else about it changes.

- **The banner's lines** are the kind and the bearing of the way about 100 m ahead (the arrow turns with it), a *Turned back* line after a turn back, the next point and its distance along the way, what is left and its walking time, *Back* and the end of daylight, then the latest time (shown only on the main, forward, worked out from the time *Start* was touched): *Turn back by …* when the whole main does not fit, *Leave the end by …* when it does (the same words as *Before you go*: the time to leave the end of the main, by the return when there is one); both turn red once past.
 *Back* is now plus what is left plus the first return when following the main, and now plus what is left alone on any other way. Everything that needs the relief (times, *Back*, the latest time to turn back) is missing where the relief does not cover the way; the distances stay.
- **The mission panel while following** has one line for each itinerary (✓ on the one followed, how far it is from you), then *Turn back* and *End the mission*. Following the *Alternative* or the *Return* is the same thing as following any way: off it, the banner points to its nearest point and a dashed line joins you to it (no routing). *Turn back* toggles: the same itinerary the other way from where you are, the progress counted from the new start of the way; touched again it goes back to the planned way. In landscape the last two lines are under a scroll.
- **The end:** within 30 m of the end of the itinerary followed the banner says so and does nothing else; *End the mission* stops the track and shows what was walked (the length of the track), the time since *Start*, the time, and the track kept as *mission · date*. A track already recording at *Start* is renamed, not started again, and its whole length counts; *End the mission* stops it.
- **Go there** hides the mission banner while it runs (pick 10) and brings it back.
- **After a kill of the process**, the mission is followed again when the app opens: the phone keeps the mission, the itinerary, the direction and the start time in the small file `files/following`, next to the track's `files/recording`. It is not in the session and not in any format shared between phones. Following does not depend on the track: stopping the track by hand leaves the mission followed. While the app is not on screen nothing is shown; the track goes on in the service.
- **Where you are on a way** is the nearest point of it. A way that passes twice by the same ground (out and back) keeps the progress made: among the places within 10 m of the nearest, the one closest to the distance already done is taken.

## As built in F6b (iPhone)

The same screens and words as F6a. What differs on the iPhone:

- **The banner is 290 pt wide** (Android 230 dp): the iPhone's readout font is larger and the lines would wrap. Its arrow is the true bearing of the way ahead less where the phone points; without a heading (the compass has not answered) there is no arrow, as on Android.
- **The panel** is a panel of the short menu's kind (a side panel in landscape, from the bottom in portrait) with no ‹: its ✕ closes it; Menu › Missions while following opens it.
- **The banner is worked out at each fix of the map's position and when the session changes** (not at a clock tick); where the relief could not be read at the start, it is tried again every 10 s even when no fix comes.
- **Following state** is one line in the app's settings (`following`), not a file.
- **With the app not on screen** (screen locked, another app in front) the track goes on and the banner is not worked out; see `STATUS.md`.

## What is reused as it is

| Need | Already in the app |
| --- | --- |
| An itinerary, its drawing, colour, editing | Lines (L1), *Edit the points* (F9), the drawing panel |
| Length, climb, profile | `PathRelief.along` (F7), the profile of a line's sheet |
| Walking time | `Walking` (D-91 point 3), with a pace factor |
| Back before dark | End of daylight from `Sky` (F2) |
| Guiding | *Go there*: `NavPanel`, the target ring, the magnetic bearing |
| The track | `TrackRecorder`, started by *Start*, saved by *End* |
| Maps on the phone | The coverage checks of *Keep the map* and of the relief |
| Sending | The text to paste (X1, ADR 0006) |
| Points on the way, notes, dangers | The user's points and their symbols (a *Danger* point on the way is a difficulty) |

## What is new (a proposal)

**In the core:**
- `Missions`: reads the missions from the session; for each itinerary its line, its figures (length, up, down, walking time at the pace, steep parts of 20 % and more over 100 m), its points on the way (the user's points within 50 m of it, in order along it).
- `Plan`: leaving time, arriving, back by the return, end of daylight, the margin or the lateness.
- `Following`: from a position and an itinerary in a direction: the distance done along it, the point 100 m ahead, the next point on the way, what is left, off the way or not, the nearest point of another itinerary. Pure maths, tested without a phone.

**In the objects format** ([`formats/objects.md`](formats/objects.md)), one new kind:

| Kind | Fields |
| --- | --- |
| `mission` | `name`, `main` (the id of a line), `alt` and `return` (ids of lines, separated by one space), `leave` (UTC time, `2026-12-20T07:30Z`, optional), `pace` (`slow`, `normal`, `fast`; absent: normal), `note` |

A version that does not know the kind keeps it and passes it on, as the format says. An id that is no longer a line reads as a missing itinerary (the mission says so). The mission running (which itinerary, which way, the track) is the phone's own state, kept in its settings, not in the session.

**In the text to paste** ([ADR 0006](adr/0006-text-to-paste.md)): sending a mission sends its lines and its points on the way, plus one element of a new kind, `4` mission, with no points (count 0) and its name; a new column, field 9, per mission: its pace, its number of itineraries, then for each its kind (0 main, 1 alternative, 2 return) and the place of its line among the elements of the text; field 10, its leaving time in minutes since 1970 (0: none). An older OSTIE skips kind 4 and field 9 and 10, as ADR 0006 asks: it gets the lines and the points, without the mission. The example of the drawings (three lines of 8 to 14 points, four points) would be about 4 SMS: an estimate, not measured.

## Left out on purpose

- Routing along the paths: the return is joined in a straight line (R1 comes later).
- Streams crossed: the app would have to read the map's water lines, new machinery for a guess.
- Sound or vibration at a point or off the way, voice: none in the app today; to ask for later.
- Guiding with the screen off: it follows block 2 (the track with the screen off).
- Editing an itinerary while it is followed; two missions running at once.
- The tablet version itself (D-92: a study first).
- Anything live between phones (D-67).

## Blocks, each ending in something Hugo checks

As every F block: the core and Android first, on the PC, then the iPhone on the Mac on top of the merged pull request. Order (D-113): F5a, F5b, block 2 on Android (the track with the screen off), F6a, F6b, F6c.

| Block | What | Hugo checks |
| --- | --- | --- |
| **F5a** | Core (`Missions`, `Plan`), the format entry, Android: Menu › Missions, a mission, add an itinerary, an itinerary's sheet, *Before you go* | In airplane mode: a mission with a main and a return drawn at the crosshair, *Before you go* says back before dark, with the latest time to turn back; still there after a restart |
| **F5b** | The same on the iPhone | The same on the iPhone |
| **F6a** | Core (`Following`), Android: *Start*, the banner (tucks to the side), off the way at 100 m, the mission panel (alternative, return, turn back), the end | In airplane mode, walking near home (or on the emulator with a played walk): started, followed to the end, then followed in reverse; the track saved |
| **F6b** | The same on the iPhone | The same on the iPhone |
| **F6c** | A mission in the text to paste, both phones | Send a mission to yourself by SMS, paste it: its three itineraries come back |

Size: F5a and F6a are large (each about a block of F7's size), F5b and F6b medium, F6c small.

## Questions for Hugo

Answered by D-113: as drawn, every pick taken, with the three changes written above (the latest time to turn back, the banner that tucks to the side, off the way at 100 m) and block 2 before F6a. Kept as they were asked.

Most important first. Each has my pick, drawn in the pictures, and its price.

1. **An itinerary is one of your lines** (pick), not an object of the mission's own. *Price of the other:* drawing, editing, profile and sending written a second time.
2. **The words: Principal, Variante, Repli** (in English main, alternative, return). *Other:* *Retour* instead of *Repli*; I avoided it because *Faire demi-tour* sits right under it.
3. **Missions is the first line of the short menu** (pick, picture 1). Six lines of 48 fill the Galaxy S7 in landscape exactly, so a seventh would need scrolling. *Other:* a fifth tab in *My points and tracks*: no space problem, but harder to find.
4. **The banner's arrow shows where the way goes about 100 m ahead** (pick), and the distance to the next point is along the way. *Other:* the arrow straight to the next point, like *Go there*: simpler, but wrong on a winding path.
5. **Points on the way are your points lying within 50 m of the itinerary** (pick): nothing to keep in step. *Other:* points chosen one by one in the mission: one more list screen and one more field.
6. **Off the way at 50 m** (pick). *Other:* 100 m, quieter under trees where the GPS wanders.
7. **Difficulties are the steep parts (20 % and more) worked out from the relief, and your Danger points on the way** (pick). Streams crossed are left out (above).
8. **The pace in three steps: slow (+25 %), normal, fast (−20 %)** (pick). *Other:* the time typed in by hand: a digit field, and a time that no longer follows the itinerary when it is edited.
9. **The return is joined in a straight line** (pick, picture 25), the only way before R1. When it is far, *Turn back* is often shorter: the panel shows both distances.
10. **Go there during a mission pauses the mission's guiding** (pick): one banner at a time; ending it brings the mission back. *Other:* two banners side by side, which fills the map in landscape.
11. **A mission travels in the text to paste as a new kind and two new fields** (pick), older versions getting the lines and points without it. *Other:* send only the lines, and rebuild the mission by hand.
12. **The order F5a, F5b, F6a, F6b, F6c** (pick; D-113 puts block 2, the track with the screen off, before F6a). *Other:* the paste text before following (F6c after F5b), if planning on one phone and following on another comes first for you.

## What these drawings do not show or prove

- They are HTML drawn at the Galaxy S7's size in a desktop browser, not the app: the red night of the map is an imitation of `MapNight`, the fonts are the PC's.
- The iPhone is not drawn apart: one design, two phones (DESIGN.md, rule 5).
- The tablet size (1280 × 800 dp) is a choice; no tablet was looked at.
- The figures come from a drawn ground, not a real relief; the walking rule is the app's.
- Nothing was tried with gloves, the direction pad, or in the sun.
