# OSTIE for beginners

*[Version française](guide.fr.md). As of 2026-12-15: this guide describes what the app does today, not what is planned, on Android and on iPhone. Where the two phones differ, the guide says so; the list is in *Android and iPhone* at the end. Button names are the English ones; the app shows French names on a phone set to French.*

OSTIE is a map that works without a network. You download a region once; after that you can find your way, drop points, measure and record your track in airplane mode. Nothing leaves the phone.

## 1. Getting started

### Download for Android

**[Download OSTIE.apk](https://github.com/head0/OSTIE2/releases/latest/download/OSTIE.apk)** · Android 12 or later · no account

1. Open that link **on the phone**. The browser downloads `OSTIE.apk`: open it (from the notification, or from *Downloads*).
2. The first time, Android says the browser may not install apps: tap **Settings**, turn on **Allow from this source**, go back, then tap **Install**.
3. Open OSTIE. It opens **My maps** on **Download**: pick a country, then a region, preferably on Wi-Fi. There is no map file to fetch by hand. Later, the same place is **Menu** → **My maps** → **Download**.

On GitHub, **Code** → **Download ZIP** is the source code, with hundreds of pictures, not the app: do not use it to install OSTIE.
For a newer version, download the same link again and install it over the old one: maps, points and tracks stay.
Had a test version of OSTIE before (from GitHub *Actions*, or installed by cable)? It is signed with another key: follow *Moving from a test version* just below first.

### Moving from a test version

A test version of OSTIE (from GitHub *Actions*, or installed by cable) is signed with another key than the download: Android refuses to install one over the other (*App not installed*). It has to be uninstalled first, and **uninstalling deletes everything OSTIE kept**: maps, points, lines, tracks, sources, settings. Save what can be saved first:

1. In the old app: **Menu** → **Send or paste** → **Send everything**, then **Share in a message**, and send the text to yourself (an e-mail to yourself, or a notes app). Every point, line, area and track goes in it. Not in it: notes and photos of points; tracks come back lightened (every bend of more than 10 m is kept).
2. In **My maps**, write down what you had: the regions, and the address of each source you added by hand. Keep the original of each map file you imported. A cut from a source must be cut again.
3. Uninstall OSTIE: hold its icon → **App info** → **Uninstall**.
4. Install the download (*Download for Android*, at the top of this guide).
5. In the new app: copy the whole text you sent yourself, then **Menu** → **Send or paste** → **Paste a text** → **Add**.
6. Download your regions again (**Menu** → **My maps** → **Download**), add your sources again, import your map files again.

### First start

1. Install the app (see above; on iPhone, the README's *Getting it*) and open it.
2. At first launch it opens **My maps** on the regions, sorted by country: France, Benelux… Nothing is downloaded yet beyond the light world map that comes with the app. Press a country (**A · Open**) to see its regions, and **B · Back** to go up one level. Pick a region and download it, preferably over Wi-Fi: a region weighs 70 to 400 MB.
3. That is all. The map stays on the phone and never expires.

No network, or a map made elsewhere? On **My maps** the line **Import a map file…** takes a map file (`.pmtiles`) from the phone: one received from someone, or made on a computer with the scripts of the OSTIE-Maps repository. A map imported this way comes without its place names, relief and contour lines for now. Four ways to make your own map: *Your own maps, step by step* below.

### Several maps

Each map you download, open or cut is one more map on the phone: nothing is erased. **Maps** lists them under *On the phone*, in two groups: *Maps from the app* (the ready-made regions) and *My additions* (what you cut or opened from a file), the one drawn on top first. The map installed last goes on top.

Where two maps cover the same place, **one only is drawn**: the upper one hides the lower one over its whole rectangle, so that no road or name shows twice. Each map keeps its own hillshade and contour lines.

- **The order is the Map panel's** (below): *Show first* is gone, except on a map the safe start left out after a crash, to try it again.
- **X · Delete** removes a map with its place names, relief and contour lines, after asking. The other maps stay. A ready-made region can be downloaded again.
- A region you download again replaces its own copy and nothing else. A map opened from a file, or cut from a map server, is one more map, named after its date.
- The search reads the place names of every map (a place that is in two maps is listed once). The altitude, the profile and the line of sight come from the upper map that covers the point and has relief.
- A map that was on your phone before this version stays, listed under its date.
- Each map shows what its files weigh on the phone, and the top of the screen shows the free space left.
- **A download that did not finish** (you left the screen, the Wi-Fi went away): the map is there, and its line says what is missing, for example *Missing: contours*, even without a network. With a connection, **Y · Get what is missing** downloads only those files, not the map again; it tells you how many MB first.
- **The screen goes off during a download** (phone in a pocket): Android carries on with the transfer; OSTIE waits and does nothing with the map until you wake the phone. Then it installs the map, shows it and says so. The names, relief and contour lines of a region come after its map: if the map arrived with the screen off, they are fetched once the screen is on again.
- **Update available:** when you open the screen with a connection, a region whose files changed in the catalogue says so. **Y · Update** downloads the region again (the size is on the button) and replaces its own copy. Nothing is ever downloaded unless you press it.
- A map that was on your phone before this version, or that you opened from a file or cut yourself, never says *missing* or *update available*: the app does not know where it came from. Download its region again once and it will.
- The world map is under all of them and is not in the list.

### The Map panel: what I see

The **Map** button (the stacked sheets), a **long press on Volume −**, **Y** on a gamepad, or **Menu** → **Map view and layers** opens the Map panel. In landscape it sits on the right and the map narrows beside it, the crosshair still in the middle of what you see.

**What I see is a list of layers (D-104), the top line drawn on top:**
- **Map**: every drawn map. **Map lines**: the same maps as lines only (paths, roads, contour lines, rivers, names, and the buildings as their outline), to put over a photo. Then one line per source of photos (a map cut out of a photo or tile server), named after the source, listed only when its photos are on the screen.
- Each line has, from left to right: the **handle** (≡): hold it and drag the line up or down to change the order; the **name** and how much of the layer is seen (*100 %*); the **box**: ticked, the layer is drawn; **−** and **+**: by 10 %, from 10 to 100 %. With the keys: up and down choose a line, **OK** ticks or unticks the box, left and right change the percent. On iPhone the handle and the boxes are a full line high (54 points) and, with VoiceOver, the handle has the actions *Move up* and *Move down*; the panel scrolls when the list is long.
- A source that leaves the screen keeps its place and its settings for when you come back to it.
- A map seen at less than 100 % is see-through piece by piece: where two pieces of it overlap (the rounded ends of two streets at a crossing, a road over its edge), they show a little lighter or darker.
- The first time, the list is set up from the view you had: *Map*, *Photo*, *Lines over photo* or *See-through photo* (its percent goes to the photos).
- **Volume −** (a short press) puts on top in turn the map, the photos, then the map lines over the photos, and says which in a short message; without a photo on the screen it says so. The percents stay as you set them. The iPhone has no volume keys: the same is **Menu** → **All actions** → **Next view**.
- **Grid**, **Relief**, **Contour lines**: shown or not (*yes* / *no*).
- **Keep this area offline ›** and **All my maps ›** open *My maps*.

The list (or the view), the percents and the three switches are kept after a restart. Search, altitude, profile and line of sight do not change.

### A map from another server

OSTIE can also cut a map out of a map server you know, as long as it publishes its address in the usual form (with `{z}`, `{x}` and `{y}` in it).

Since the Map panel came (block I3) there is no expert mode: these lines are in **My maps** for everyone. Maps already cut or opened from a file stay on the phone.

1. **Maps** → **Add a map source…**: give it a name and paste its address. This is done once.
2. Put on screen the area you want, at the zoom you want to start from.
3. **Maps** → the line of your source (**Cut this view**) → **A · Cut**.
4. Choose the detail with the arrows (or ▲ ▼). The panel says what the map will show, from the view on screen (*From*) to the finest detail you ask for (*To*), and how many metres of ground one point of the image covers:

   | In the panel | What it shows |
   | --- | --- |
   | wide view | towns and main roads |
   | area | villages and roads |
   | terrain | tracks and buildings |
   | fine | houses and footpaths |
   | very fine | single trees and cars |

   It also says how many tiles and about how many MB. **A · Download**.

**A source from a file.** Mobile Atlas Creator and ATAK keep each map source in a small `.xml` file (a *customMapSource*: a name, zooms and an address). Send such a file to the phone (by mail, a messaging app or a USB cable), then tap it and choose **Open with OSTIE**, or use **Maps** → **Import a map file…**. Its line joins the sources of the Maps screen, with its zooms (*zooms 10 to 16*), and a cut then stays inside them.

The smallest such file, to write by hand with the address of a server you may use:

```xml
<customMapSource>
  <name>My server</name>
  <minZoom>10</minZoom>
  <maxZoom>17</maxZoom>
  <url>https://tiles.example.org/{$z}/{$x}/{$y}.png</url>
</customMapSource>
```

- A source with the same name is replaced by the one in the file: sending a corrected file again is how a source is fixed.
- An address that starts with `http://` is asked over `https://`, as for every source; a server that only answers `http` gives no tiles.
- OSTIE refuses, says why and adds nothing when the file is not a map source of these tools, has no name or no address, has zooms missing, reversed or outside 0 to 22, numbers its tiles in another way (Bing-like `{$q}`, rows counted from the south, a projection other than EPSG:3857), declares a DOCTYPE, or is larger than 64 KB. Only the *customMapSource* kind is read: the WMS and multi-layer sources of Mobile Atlas Creator are not.

Good to know:

- The server sees which area you ask for. Whether its maps may be kept offline is between you and its provider: **check its terms of use**.
- Such a map is made of images: it is drawn as it is, but the search cannot find its place names, and it has no relief.
- If the network drops during the cut, the tiles that did not arrive are tried once more at the end. If some are still missing, the map is installed anyway and OSTIE says *Map installed with holes: N of its M tiles are missing*: those parts stay blank. Delete it and cut it again with a network.
- More than 20,000 tiles at once is refused: ask for less detail, or a smaller area.
- **X · Forget** removes a source from the list. Maps already cut from it stay.

### A map made on a computer (MBTiles)

Mobile Atlas Creator, QGIS and GDAL can save a map as one **MBTiles** file (`.mbtiles`). Send it to the phone (mail, messaging app or USB cable into `Download/`), then tap it and choose **Open with OSTIE**, or use **Maps** → **Import a map file…**. OSTIE converts it on the phone into its own map file (*Converting … into a map… N %*; **BACK** cancels and leaves nothing) and installs it on top of the others, under the name written in the file.

- In Mobile Atlas Creator: *Atlas format* → **MBTiles SQLite**. In QGIS: *Processing* → **Generate XYZ tiles (MBTiles)**, in PNG or JPEG.
- Only image maps are read (PNG, JPEG or WebP, one kind per file). A vector MBTiles (`pbf`) is refused: OSTIE's style cannot draw another schema.
- The phone needs free space for about twice the file during the conversion; if it lacks it, OSTIE says so and adds nothing.
- On the test emulator a 43 MB file took about 2 seconds.
- OSTIE refuses, says why and adds nothing when the file is not an MBTiles, has no tiles, mixes image kinds, has zooms outside 0 to 22 or bounds outside the world, holds more than 500,000 tiles, or is damaged or cut short.
- Like a cut map, it is made of images: no place names to search, no relief.

### Your own maps, step by step

Four ways to get a map that is not in the list of regions, all in **My maps**. What OSTIE refuses, and why, is in the two parts just above.

| You want | Route | Needs |
| --- | --- | --- |
| A drawn map of an area of your choice, like the regions, built the same way | 1. A copy of `OSTIE-Maps` | A GitHub account, a web browser |
| A map made from your own data, or any picture of the ground | 2. QGIS | QGIS on a computer |
| A map from a server, made on a computer | 3. Mobile Atlas Creator | Mobile Atlas Creator (and Java) on a computer |
| Aerial photos | 4. An open source, cut on the phone | A network on the phone while cutting |

#### 1. Your own region, built like the others

The regions of the catalogue are built by the `OSTIE-Maps` repository on GitHub. A copy of it builds your own regions with the same tools and style.

1. On github.com, open `head0/OSTIE-Maps`. If it is not yours, click **Fork** (top right), then **Create fork**: you now have your own copy. In that copy, open the **Actions** tab and click **I understand my workflows, go ahead and enable them**.
2. Open the file `regions.json` and click the pencil (**Edit this file**).
3. Right after the line `"regions": [`, paste this block:

   ```json
       {
         "id": "my-area",
         "name": "My area",
         "group": ["france"],
         "maxzoom": 15,
         "osm": ["europe/france/lorraine"],
         "elevation": "rgealti",
         "polygon": [[6.15, 49.08], [6.25, 49.08], [6.25, 49.15], [6.15, 49.15], [6.15, 49.08]]
       },
   ```

   You should see your block above the `luxembourg` one, with the same indentation.
4. Change it to your area:
   - `id`: a short name in lowercase, with dashes, no spaces. `name`: the name shown in the app. `group`: where it goes in the app's list, the country or group from the top (`["france"]`, `["benelux"]`, `["benelux", "belgium"]`…).
   - `polygon`: the corners of your area, each as `[longitude, latitude]`, the last one the same as the first. On openstreetmap.org a right click → **Show address** gives *latitude, longitude* of a place (note the other order). Start small: 0.1° is about 7 to 11 km.
   - `osm`: the Geofabrik extract that covers the area (the path on download.geofabrik.de without `-latest.osm.pbf`), for the place names: `europe/luxembourg`, `europe/france/lorraine`, `europe/france/alsace`…
   - `elevation`: `rgealti` in France, `lidar-lu` in Luxembourg. The *Build one region* check below needs one of those two.
5. Click **Commit changes…**, choose **Create a new branch for this commit**, keep the name GitHub offers, then **Propose changes**. You do not need to open the pull request it offers.
6. Open **Actions** → **Build one region** (left) → **Run workflow**. In *Use workflow from*, pick your new branch; in *Id of the region*, type your `id`. Click the green **Run workflow**.
7. Wait. After a minute a line appears with a yellow dot; it turns into a green tick when the files are built (about 3 minutes for the example area, 7 km × 8 km, whose map weighs 6 MB). A red cross: click it, the step in red says why (often a typo in `regions.json`).
8. Click the run, scroll to the bottom: under **Artifacts**, click your `id` to download a zip. Unzip it on the computer: `my-area.pmtiles` is the map; the other files are its relief, contours and place names.
9. Send `my-area.pmtiles` to the phone (by a USB cable into `Download/`, or by mail).
10. In OSTIE: **Maps** → **Import a map file…** → pick it. You should see *Map installed*, and your area drawn, on top of the others.

Good to know:

- A map imported from a file comes **without** its place names, relief and contours for now, even though the zip has them.
- To have your copy publish its regions every month like the original, put your block on the main branch (in step 5, **Commit directly to the main branch**) and run **Actions** → **Publish maps** → **Run workflow**: it builds every region of the file (up to two hours) and puts them in **Releases**.
- The app only reads the catalogue of `head0/OSTIE-Maps`. For an app that lists the regions of your copy, one line of a copy of the OSTIE app must point to `https://github.com/<your account>/OSTIE-Maps/releases/latest/download/catalogue.json` (`CATALOGUE_URL` in `core/src/commonMain/kotlin/ostie/core/map/MapCatalogue.kt`), and that copy builds its own APK. The README of `OSTIE-Maps` explains the rest (other sources, relief, checks).

#### 2. QGIS to an MBTiles file

QGIS (free, qgis.org) draws any data you have and saves what it shows as an MBTiles file.

1. Install QGIS and open it with a new project.
2. Add what you want to see: your own files (drag them onto the window), or a picture of the ground from a server: in the **Browser** panel, right click **XYZ Tiles** → **New Connection…**, give a name, paste one of the addresses of route 4 in **URL**, **OK**, then double click the new line. Do not use the OpenStreetMap tile server for this: its rules forbid saving its tiles in bulk.
3. Move and zoom the map until your area fills the window.
4. Menu **Processing** → **Toolbox**. In its search field type `xyz`, then double click **Generate XYZ tiles (MBTiles)**.
5. Fill in: **Extent** → the arrow → **Use Current Map Canvas Extent**; **Minimum zoom** 10; **Maximum zoom** 16 (each step more is about four times the size); **Tile format** PNG or JPG; **Output file** → **Save to File…**, a name ending in `.mbtiles`.
6. Click **Run**. The bar fills; the log ends with the name of your file. A few minutes for a small area.
7. Send the file to the phone (USB cable into `Download/`, or mail).
8. Tap it and choose **Open with OSTIE**, or in OSTIE **Maps** → **Import a map file…**. You should see *Converting … into a map… N %*, then *Map installed*.

#### 3. Mobile Atlas Creator to an MBTiles file, or a source file

Mobile Atlas Creator (free, needs Java) downloads an area from a map server and packs it. Its map sources are small `.xml` files; the same files open in OSTIE as a source to cut from on the phone.

**An MBTiles file:**

1. Write a source file for the server (the example of *A source from a file* above, with an address of route 4) and put it in the `mapsources` folder of Mobile Atlas Creator. Start Mobile Atlas Creator: the source is in the **Map source** list. Pick it.
2. When it asks for a new atlas, choose the format **MBTiles SQLite** (later: menu **Atlas** → **Convert Atlas Format**).
3. Tick the zoom levels you want under **Zoom Levels** (for example 10 to 16).
4. On the map, drag a rectangle over your area. **Add selection**.
5. **Create atlas**. A window shows the download; at the end, **Open Atlas Folder** shows the `.mbtiles` file (in the `atlases` folder).
6. Send it to the phone and open it with OSTIE, as in steps 7 and 8 of route 2.

**A source file, to cut on the phone instead:**

1. Send the same `.xml` source file to the phone (mail or USB cable).
2. Tap it and choose **Open with OSTIE**, or **Maps** → **Import a map file…**. You should see its line among the sources of the Maps screen, with its zooms.
3. Go on as in steps 2 to 4 of *A map from another server* (put the area on screen, **Cut this view**, choose the detail, **Download**).

ATAK uses the same source files: one received from an ATAK user opens the same way.

#### 4. Aerial photos from an open source

OSTIE offers the open aerial photos of France and Luxembourg itself (D-103): **Maps** → **Download**, under *Open sources · France* and *Open sources · Luxembourg*, above *My sources*. Each line says who provides the images and under which licence. They need no key and no account, and nothing is downloaded until you choose a source and cut an area.

| In OSTIE | What it is | Licence | Provider's terms |
| --- | --- | --- | --- |
| **Aerial photos · France (IGN)** | IGN's aerial photos of France (BD ORTHO), 20 cm | Licence Ouverte 2.0 | [cartes.gouv.fr/cgu](https://cartes.gouv.fr/cgu/) |
| **IGN map (Plan IGN)** | IGN's own drawn map of France | Licence Ouverte 2.0 | [cartes.gouv.fr/cgu](https://cartes.gouv.fr/cgu/) |
| **Aerial photos · Luxembourg** | The latest aerial photos of Luxembourg (Orthophoto ACT), by the Administration du cadastre et de la topographie, 10 cm | CC0 1.0 | [data.public.lu](https://data.public.lu/en/datasets/bd-l-ortho-webservices-wms-et-wmts/) |

**Check the provider's terms of use** before keeping its images: OSTIE checked them when it added each source (December 2026) and promises neither that they stay the same nor that the service still answers.

1. Put your area on screen, at the zoom you want to start from.
2. **Maps** → **Download** → the line of the source → **A · Cut**. Choose the detail, then **Download**, as in steps 4 and 5 of *A map from another server*. A 10 km × 10 km area down to *fine* (zoom 17, 0.8 m per point) is about 3,400 tiles and 75 MB.
3. You should see *Map installed* and the photo on top. Its line in **My maps** says *Photo* and who provides it (*IGN – Géoplateforme*). To see the drawn map over it, *Seeing two maps at once* above.

Another server you know is still added by hand under *My sources* (**Add a map source…**, with a name).

### Keep OSTIE usable over the lock screen (Android)

**Menu** → **Settings** → **Over lock screen** (the line says *no*) turns it on; the same line turns it off again. The warning below is written right under the line. It is off at first and the choice is kept after a restart. The line is also in **All actions**.

When it is on, the screen still switches off as usual, and when you wake the phone you find OSTIE at once, without typing the password. **Whoever wakes the phone sees your map, your position and your points without the password.** The phone stays locked for everything else: pressing Home or opening another app asks for the password. Importing a map file opens the phone's file picker, which asks for the password first.

## 2. The screen

| Where | What |
| --- | --- |
| Centre | The **crosshair** (a small cross). Everything happens "where the crosshair is": you move the map under it, not the other way round. |
| Top left | The **position of the crosshair**, large, in MGRS. The line under it gives the short form ("92 99-6", easy to say aloud) and the **altitude** of the ground there ("524 m alt."); the next line, once the GPS has a fix, how far the crosshair is from you and in which direction ("From me: 1.9 km · 104° mag", a magnetic bearing). |
| Bottom left | Three round **buttons**: **zoom in** (+), **zoom out** (−) and **My position** (the target). In landscape they stand in a row along the bottom, in portrait one above the other. The map credits are in **Settings** → **About, licences** (D-90). |
| Right | A column along the right edge, from top to bottom: **Map** (the stacked sheets: it opens the Map panel, below), **Menu** (three lines), **Search** (the magnifier), and the large orange **Actions** button, which opens the wheel (below). While a gamepad is connected, the letter of the gamepad button that does the same is written in a small tag on the button; without a gamepad there is no letter anywhere. |
| On the map | The **grid**: thin dark lines with numbers (see below). |

Move the map with one finger and zoom with two, as everywhere, or with the + and − buttons.

### The action wheel

Eight large actions around the crosshair, each acting where the crosshair is: **Point**, **Go there**, **Measure**, **Line**, **Keep the map**, **Area**, **Track**, **Copy position**, clockwise from the top. Three ways to open it:

- the orange **Actions** button;
- a **long press on the map**: the crosshair jumps to where you pressed, then the wheel opens;
- a **long press on Volume +**, or the centre of the direction pad (**OK**, or Enter on a keyboard).

Touch an action to do it; touch the map around it, or **Back**, to close the wheel. With the keys, an arrow selects the action on its side of the wheel (press it again to go further round), **Volume +** and **Volume −** go round one action at a time, and **OK** (or **A**) does the action shown in orange.

| Action | What it does |
| --- | --- |
| **Point** | Opens the symbols with the plain point chosen: confirm once more for a plain point. With the crosshair on a point, it reads **Open the point** and opens the sheet of that point (see *My points and tracks*). |
| **Go there** | Starts the guiding to the crosshair; reads **Stop guiding** while you are guided. |
| **Measure** | Starts a measure from the crosshair; reads **End measure** during one. |
| **Line**, **Area** | Draws a line or an area at the crosshair, point by point: see *Lines and areas* (section 5). While a measure runs, **Line** reads **Keep as a line** (section 6). |
| **Keep the map** | *Keep this area offline*: **My maps** opens on the sources (the open sources, then yours) to pick one; then how much the area on screen weighs, with an orange frame around it on the map, then **Download**. |
| **Track** | Starts recording your track; reads **Stop track** while recording. |
| **Copy position** | Copies the position of the crosshair, in the format shown at the top left, ready to paste in a message. |

### The short menu

**Menu** opens a short menu of six lines: **Missions**, **My points and tracks**, **Send or paste**, **My maps**, **Settings** and **All actions**. In landscape the six lines fit without scrolling. **All actions** is the menu of every action, in its three groups (**Map**, **Points and measures**, **Settings**): in this guide, **Menu** → **Grid** means **Menu** → **All actions** → **Grid**. **Back** (or **B**) in it comes back to the short menu.

### Missions

**Menu** → **Missions** prepares an outing before you leave (block F5a). **New mission** makes *Mission 1*, *Mission 2*… and opens it.

- **Itineraries.** A mission has one **Main** itinerary, and as many **Alternatives** and **Returns** as you want. Each is one of your lines. **Add an itinerary**: choose the kind, then **Draw it at the crosshair** (the usual drawing, its line named after the mission) or **Take one of my lines**. A new main replaces the old one, which stays one of your lines.
- **An itinerary** opens its sheet: length, climb, walking time at the pace of the mission, and the profile of the ground, its steep parts (20 % and more over 100 m) hatched and the points of the way marked. Then **See on the map**, **Edit the points**, **Kind** (changes at each press; a line that becomes the main trades places with the old main, which takes its kind), **Reverse it**, the points within 50 m of the way, and **Take out of the mission** (the line stays in **My points and tracks**).
- **Leaving**: the **Day** and the **Time** (− and + change them by a day and by a quarter of an hour), and the **Pace** (slow, normal, fast). **On the phone** says whether your maps and your relief cover every itinerary.
- **Before you go** gives the answer first in words (*Back before dark*, or *Back after dark*, with the margin), then the times, and the latest time to head back before the end of daylight: when the whole main fits, **Leave the end by …** *by the return* (or *by the same way* with no return); when it does not, **Turn back by …** and how far out on the main, walking it back the way you came. Planned at the pace of the mission: going faster, turn back earlier. Then the figures of each itinerary.
- **On the map** the main is a solid line, an alternative dashed, a return dash and dot.
- **Start** follows the main itinerary and records your track under the mission's name and the date (a track already being recorded is renamed, and goes on). It needs a main itinerary; the position is asked if it was not.
- **Following**. A banner under the position shows the kind of itinerary and the bearing of the way about 100 m ahead (so it turns with the bends), with its arrow; the next point of the way and the distance along it; what is left and its walking time; *Back* by the return when you follow the main (else by the end of this itinerary) and the end of daylight, worked out again as you go; and the latest time: **Turn back by …** when the whole main does not fit, **Leave the end by …** when it does (worked out from the time you started; red once it is past).  The itinerary followed is drawn thicker. The small arrow at the right of the banner tucks it to the edge of the screen; the same arrow brings it back, and it turns red while you are off the way or past the time limit. Over 100 m  from the way, the banner turns red: **Off the way**, its arrow points to the nearest point of the way and a dashed red line joins you to it; it clears by itself when you are back. There is no sound. **Go there** pauses the mission's banner while it runs.
- **Touching the banner** (or **Menu** → **Missions** while a mission is followed) opens the mission: **Which way** (✓ on the one followed, with how far each is from you: touching *Alternative* guides you to it then along it; *Return* joins its nearest point in a straight line, since the app computes no route, then follows it), **Turn back** (the same itinerary the other way, from where you are; touched again, the first way) and **End the mission**. At the end of the itinerary the banner says so; touch it, then **End the mission**: the summary (what you walked, in how long, when) and the track saved.
- **The screen off, the app closed.** The track keeps recording with the screen off (see *Recording my track*). If the phone closes the app, the mission is still followed when you open it again, the same itinerary the same way, until you end it, on a loop too. On Android it is the same track; on iPhone the recording does not survive the app being closed, so when you open the app again it starts a new track under the same name, *mission · date* (a second track: the points of the first part not yet saved, up to 20, are lost). If the mission or the itinerary is deleted meanwhile, the app says so (*The itinerary is no longer there*) and following ends; the track goes on and is stopped by hand. While the app is closed nothing is computed or shown: the banner works again at the first position after you open it. On iPhone, with the screen locked or another app in front, the track goes on and the banner is not worked out; it is worked out again as soon as OSTIE is back on the screen.
- **Send the mission** (above **Rename**) copies a text holding the mission: its name, pace, leaving time, its itineraries (main, alternatives, returns) with their lines, and your points within 50 m of them. It is sent like any other (see *Sending points, lines and tracks to another phone*); on the other phone **Paste a text** says *To add: … 1 mission* and gives the mission back with the same itineraries and kinds. Pasting it a second time adds nothing, and a line the other phone already has is not made twice. A long mission takes several messages (three itineraries of 40 points: 7).
- **Rename** and **Delete** are at the bottom of the mission. Deleting a mission keeps its lines.

### My points and tracks

**Menu** → **My points and tracks**. Three tabs, **Points**, **Tracks** and **Lines** (lines and areas; left and right change tab). Each line gives the name and how far and in which magnetic bearing it is from the crosshair, the nearest first; a track or a line also gives its length first, an area its surface then its outline. The **eye** at the end of a line hides the object from the map, or shows it again (**X** on a gamepad); the last line hides or shows them all. For now what the eyes hide shows again when OSTIE restarts.

Touch a line (or **OK**) to open its sheet:

| Sheet of a point | Sheet of a track | Sheet of a line or an area |
| --- | --- | --- |
| **Go there**, **See on the map**, **Change the symbol**, **Rings**, **Sector**, **Rename**, **Move**, **Copy the position**, **On the map** *yes*/*no*, **Delete** | **On the map** *yes*/*no*, **See on the map**, **Rename**, **Delete** | **See on the map**, **Rename**, **Colour** (each press, the next colour), **On the map** *yes*/*no*, **Delete** |

The sheet of a point, a line or an area shows the **walking time** (*Walk ≈ 25 min*): from you to the point, along the line, around the area (see *Measuring*). The sheet of a line, and of a recorded track, also gives the **climb and descent** along it (*Up 420 m · down 380 m*) and its **elevation profile**, start on the left, read along the path itself, bend by bend. Where the relief does not cover the whole way, it says so and gives no figure. **Rings**, **Sector** and **Move** are explained in *Rings and sector* (section 5).

**Delete** asks first, on **Cancel**: move right to **Delete** and confirm. A track being recorded stops when it is deleted. **Rename** opens the keyboard; **OK** (or the keyboard's tick) keeps the new name. **Back** goes back one screen; the cross closes everything.

### Settings

**Menu** → **Settings** holds what has no other place (block I4). A tick marks the choice in use; a line with *yes* or *no* changes at each press.

- **Theme**: Day, Night, Red night (below).
- **Position format**: MGRS, Lat, lon, or D° M′ S″, each with the position of the crosshair written in it. It is the format shown at the top left.
- **Angles**: **Degrees**, or **Mils**, 6400 to the turn (90° reads 1600 mil). Every bearing in the app follows.
- **On the map**: Grid, *yes* or *no*. **Position, sun and moon ›** opens a page in two parts. **Under the position** says what the readout under the position holds: **Ground altitude** and **Distance and bearing** (*yes* at first), **Back bearing** and **Slope and facing** (*no* at first). **Sun and moon** chooses the pills of the sun and moon (see *Sun and moon*, after section 9).
- **This phone** (Android): Over lock screen, with what it gives away written under it (*Keep OSTIE usable over the lock screen*, above). On iPhone the same place has **Screen**: *Switches off normally*, or *Stays on while OSTIE is in front* (the default).
- **Volume keys ›** (Android): what Volume + and Volume − do, short and long. There is nothing to choose.
- **About, licences ›**: the version of OSTIE, its licence, where the map data comes from.
- **How OSTIE works ›**: the screen that explains the tools and the menus in a few lines each (the same one OSTIE shows the first time it starts, and once after an update that brings it).

The relief and the contour lines are in the Map panel. Every choice is kept after a restart, where it was kept before.

### Day, night, red night

**Menu** → **Settings** → **Theme**: **Day**, **Night** or **Red night**; the choice is kept after a restart. Since block I4 the theme is no longer a line of **All actions**. **Night** and **red night** change the map itself (block N1): at night it is drawn on a dark ground with light lines and names, in red night in reds only, for eyes used to the dark. The change is at once, where you are, with your points, tracks and lines on it. A photo map cannot be recoloured: it stays under a dark veil, the lines of the maps above it do not. The bar of the phone (time, battery) does not change.

## 3. The basics

| I want to… | I do |
| --- | --- |
| See where I am | The **My position** button (**A** on a gamepad). The first time, accept the location request. A blue dot appears; outdoors, allow up to 30 seconds. |
| Drop a point | Put the crosshair on the place, then press **Volume +** briefly (held longer, it opens the wheel). |
| Find a place | The **Search** button (**X** on a gamepad), then type a name, an address or coordinates. Touch a result: the map goes there. |
| Go somewhere | Put the crosshair on the destination, then **Go there** on the wheel, or **Menu** → **Go there** (**B** on a gamepad). An arrow, a bearing and a distance appear. The same line, now **Stop navigating**, ends it. |
| See the other map | **Menu** → **Next map on top** (Volume − now changes the view, see *The Map panel*). The map on top goes under the others, so each map you have comes up in turn (with two maps they swap). A short message says which map is now on top; with one map it says there is nothing to swap. Pressed several times fast, the map drawn follows the last press, and the message names the map on top now. The order is kept after a restart. |
| Everything, these included | **Menu**: every action is a line there, in three groups (**Map**, **Points and measures**, **Settings**), one line each. A setting shows its state on the right, in bold when it is on (**Grid** *on*). Arrows to choose (left and right jump to the next group), confirm (**A**) to do it, close (**B**) or **Menu** to close. |

## The grid

The grid is the MGRS grid, the one the position at the top left is written in. What it shows depends on the zoom:

| View | Lines |
| --- | --- |
| Wide | Every 10 km. Very wide: every 100 km, marked with the letters of the squares. From farther still: no grid. |
| Medium | 1 km squares, numbered like the short position: in "92 99-6", the square is right of line **92** and above line **99**. |
| Close | The same, and each square cut in nine by thinner lines. They are numbered like a phone keypad upside down: 1 2 3 at the bottom, 7 8 9 at the top. The "-6" of the position says which one. |

To hide it, or show it again: **Menu** → **Grid** (the line says *on* or *off*). The app remembers your choice.

The **thick line** marks the junction of two UTM zones (the 6° E meridian passes through Luxembourg, near Useldange). On either side the grids lean opposite ways, the lines stop at the thick line and the numbers change: that is normal, as on a paper map. Each line is numbered at the top edge of the screen (vertical lines) or the left edge (horizontal ones); a horizontal line that stops at the thick line is numbered there. The panels at the top left (position, navigation, measure) never hide a number: a number that would fall under them is written just past them, to their right for a horizontal line and below them for a vertical one.

## 4. Searching

In the search you can type:

- **a place**: `marseille`, `gap`;
- **an address**: `31 route de peppange bettembourg`. If the house number is not known, the app offers the street;
- **coordinates**, in the form you have: `32U KV 92814 99399`, `92 99-6`, `49.6116, 6.1319`, `49°36'42"N 6°07'55"E`. Dot or comma both work;
- **the name of one of your points**: `Point 3`.

The **123** button opens OSTIE's own digit pad, with keys big enough for gloves: the digits, the dot, a space and a key that rubs out the last sign. `92 99 6` (a space for the dash) and `49.6116 6.1319` are typed on it. In landscape the pad sits beside the results. **ABC** brings the phone's keyboard back.

Each result shows its distance. If it is huge, you probably made a typing mistake.

Places and addresses come from a file downloaded with the region. If the search finds no name at all, download your region again (**My maps**).

## 5. Points and their symbols

**Volume +** drops a plain point, in one press (or **Menu** → **Drop a point**).

For a point with a symbol: **Menu** → **Symbol point…**, choose, then **A · Drop**.

| Symbols | For |
| --- | --- |
| Everyday | Danger, rally point, resource, vehicle, person, water, medical, observation, **Base** (a house), **Camp** (a tent). |
| Hunt | High seat, hide, game seen, shot fired, blood, found. |
| NATO | Shape and colour say **who**: blue rectangle = friend, red diamond = hostile, green square = neutral, yellow quatrefoil = unknown. The drawing inside says **what**: empty = unit, X = infantry, oval = armour, upright cross = medical. |
| Custom | The pencil, last: type an emoji or 1 to 3 letters ("CP", "⛺"). |

Good to know:

- **Volume +** always drops a plain point: a symbol is always chosen on purpose, in the panel. The panel opens on the symbol chosen last, so ten points of the same kind are quick to drop.
- **Change or delete a point**: put the crosshair on it and open the same menu. The panel shows the point's name, with **A · Change** and **X · Delete**.
- **Saved at once:** a point dropped, changed or deleted is written to the phone right away. If OSTIE or the phone stops, it is there at the next start.

### Lines and areas

A **line** is a path drawn by hand: a route to follow, a limit, a stream. An **area** is closed: a field, a sector, a zone to search. Both are drawn at the crosshair, point by point, with no drag, so it works with gloves and with keys.

**By touch.** Open the wheel (orange **Actions** button), then **Line** or **Area**. A panel opens beside the map (landscape) or under it (portrait).
1. Move the map until the crosshair is on the first place, then **Add a point here**.
2. Move to the next place, **Add a point here** again. The line follows the crosshair; each point has a dot.
3. **Undo** takes back the last point. **Colour** goes to the next of eight colours (red, orange, yellow, green, blue, purple, black, white).
4. **Done** keeps it. A line needs 2 points, an area 3; before that, Done does nothing.

The top of the panel shows the number of points, the length and, for an area, its surface (m², ha, then km²).

**With keys only.** The arrows move the map one small step. **OK** presses the selected button (it starts on *Add a point here* and comes back to it). **Volume +** and **Volume −** move from button to button, to reach *Colour* and *Done*. **X** undoes. **Back** finishes: it keeps the shape if it has enough points, and keeps nothing otherwise.

Nothing is written before **Done**: a drawing not finished when OSTIE is closed or stopped is lost.

**Afterwards.** The shape is saved as *Line 1*, *Area 1*… It is drawn on the map under the points and above the tracks, an area with its name inside. It is in **Menu** → **My points and tracks**, tab **Lines**: rename it, change its colour, hide it or delete it there (see *My points and tracks*).

**Changing its points.** On the sheet of a line or an area, **Edit the points** takes the map to it and puts a dot on each of its points. Everything is done at the crosshair, as when drawing:
- Put the crosshair on a point: it gets a ring and the big button says **Take this point**. Press it, move the map, then **Put it here**.
- On a point, **Delete** removes it. A line keeps at least 2 points and an area 3: below that OSTIE says so and keeps the point.
- On a side between two points (for an area, the side from the last point back to the first too), the big button says **Add a point here**.
- Away from the line, it says **Go on from the end**: a new point after the last one. An area has no end: the button then says **Aim at a point or a side** and does nothing.
- **Undo** takes back one step at a time. **Done** keeps the new points, a point still taken where the crosshair is; the cross or **Back** leaves the line as it was (*Changes not kept*).

Name, colour and note stay; the length, the climb and the profile on its sheet follow the new points. With keys: the arrows move the map, **OK** presses the big button, **Volume −** reaches *Delete*, *Undo* and *Done*. A recorded track cannot be edited.

### Rings and sector

Every point has **Rings** and **Sector** in its sheet, after **Change the symbol**. (The *Stand* line of the menu is gone: drop a point, then open its sheet.)

- **Rings**: each press gives the next set of circles around the point: 50 and 100 m, 100 and 200 m, 100, 200 and 300 m, 200 and 400 m, 250 and 500 m, 500 m and 1 km, then none again. The sheet shows the set chosen.
- **Sector**: the map goes to the point and a panel opens. Move the map to the first edge, **Set this edge**; then to the second edge, at the range you want, **Set this edge** again. The sector is kept and drawn as a hatched wedge. The panel shows the distance and magnetic bearing from the point to the crosshair, and says, in bold, *A drawing, not a safety device.*
  - The sector takes the short way round between the two edges (180° or less), whichever edge you set first. For a wider one, press **Other side** before you set the second edge: the second edge then keeps the side shown.
  - **Undo** takes back the first edge, **No sector** removes the sector, **Cancel** leaves it as it was.
  - The sheet then reads, for example, *298° – 038° mag · 250 m*.
- **Move**: the map goes to the point and the panel says *Move the map to where the point goes, then put it there.* **Put it here** moves it to the crosshair; **Cancel** leaves it. Its rings and sector go with it.

## 6. Measuring

**Menu** → **Measure**. The start is under the crosshair. Then move the map: a line follows, with the distance and the bearing. Rings around the start give the scale; the panel says how far apart they are ("Rings every 500 m").

When the map stops moving, the panel adds what the ground does along that straight line:

- the **profile**: the ground seen from the side, start on the left;
- **Up / down**: what there is to climb and descend going straight;
- **In sight** or **Hidden at 1.2 km**: can someone standing at the start see someone standing at the end, and if not, how far away the ground cuts the view. Trees and buildings are not counted;
- **Walk ≈ 25 min**: the walking time by the hiking clubs' rule: 4 km/h on the flat, 300 m an hour up, 500 m an hour down. It is an estimate for a walker with a light bag on paths. Without relief there is no time. **Go there** shows the same walking time under the distance.

To finish without keeping it, press **End measure** in the bar at the bottom of the map (next to **Place the measure**). Without touch, the same two actions are bindable to a gamepad button (*Measure*, *Place the measure*) and are lines of **Menu** → **All actions**; the wheel's ruler places.

**Place a measure.** While a measure runs, **Place the measure** (in the bar at the bottom of the map, or the wheel's ruler, or **Menu** → **All actions** → **Place the measure**) leaves it on the map: its line, its distance and its circles stay, and you can start another at once, so several can stand together. A measure of no length is allowed: it is then just circles around its start. If the measure started on a point, the panel also offers **Place, tied to** that point; OSTIE never ties without that choice.

Placed measures are named *Measure 1*, *Measure 2*… and listed in **Menu** → **My points and tracks**, tab **Measures**. Their sheet has **See on the map**, **Circles** (each press gives the next set: the sets of a point's rings, then the automatic spacing of the screen), **Tie to the point at the crosshair** / **Untie**, **Rename**, **On the map** (yes or no) and **Delete**. A tied measure starts at its point and follows it when you move it; its other end stays. If the point is deleted, the measure stays where it was, untied. Placed measures are kept after a restart. They are not carried by the text of **Send or paste**.

**Keep a measure as a line.** While a measure runs, the wheel's **Line** reads **Keep as a line**. It keeps the straight line from the start to the crosshair as a line (*Line n*, red) and ends the measure. It is then in **Menu** → **My points and tracks**, tab **Lines**.

## 7. Recording my track

**Menu** → **Record my track**. Your way is drawn in blue and stays in the app after it is closed. To stop: same menu → **Stop the track**.

**Android:** the track goes on with the screen off, the phone locked or OSTIE behind another app, until you stop it. While it records, a notification *Recording your track* stays in the notification shade; touch it to come back to OSTIE. At the first track OSTIE asks for the position (*While using the app* is enough, OSTIE never asks for *All the time*) and, from Android 13, for notifications. Refused notifications: the track still records with the screen off, only without the notification. If Android ends OSTIE in the middle, the same track goes on; at most the last 20 points, about 200 m, can be lost.

**Battery (Android):** the GPS stays on while the track records, as on screen. Some phones (Samsung, Xiaomi, Huawei and others) still close apps in the background: in the phone's settings, **Apps** → **OSTIE** → **Battery**, choose **Unrestricted** (or *No restrictions*), and on a Samsung do not put OSTIE in *Sleeping apps*.

**iPhone:** the track goes on with the phone locked or OSTIE behind another app; iOS shows its blue location indicator. Allow the location *While Using the App* (OSTIE never asks for *Always*). If OSTIE is swiped away or closed by iOS, the recording stops; what was recorded is kept.

## 8. Giving my position to someone

Touch the position at the top left (or **Menu** → **Position formats**). The panel **Position formats** shows the same position written three ways, the format shown now ticked:

- **MGRS**: for someone with a military map or OSTIE;
- **latitude, longitude**: for emergency services, Google Maps and nearly everything else;
- **degrees, minutes, seconds**: for a hiking or marine GPS.

Touch a line, or move to it with the arrows, then **A · Copy** puts it in the clipboard, ready to paste in a message, and **X · Show** changes the format shown at the top left (as **Settings** → **Position format** does).

### Sending points, lines and tracks to another phone

**Menu** → **Send or paste** (also the last line of **My points and tracks**). OSTIE writes your points, lines, areas and tracks as a short text that any messaging app carries: SMS, WhatsApp, Signal, an e-mail. The other phone pastes it in OSTIE and gets them, same place, name, symbol and colour. Nothing goes through a server: you send the text yourself.

- **Send everything**: every point, line, area and track of the phone. **Choose what to send**: tick the ones you want (**A** ticks), then the last line sends them. A track goes lightened: every bend of more than 10 m is kept. Notes and photos stay on your phone.
- The text is copied at once, and the screen says how many messages it takes (*2 messages*: each one fits one SMS). **Share in a message** opens Android's list of apps. For a radio, each message has its own line: touch it to copy it alone, its share button (or **X**) to share it alone.
- **Paste a text** reads what you copied from the message. On a phone that received it as a share, **Share** → **OSTIE** does the same. If a message is missing, OSTIE says which one: copy it, then **Paste again**; the messages can come in any order.
- OSTIE then shows what it will add and what is already on the phone (skipped). **Add** adds them; they are yours, like your own points. Right after, **Undo** takes them all back.

The text looks like `OST1 1/2 EAE1 182000…2S87.`: capitals and digits only, so that an SMS, a messaging app or a hand copy cannot spoil it. Small letters, spaces, or `O` written for `0` are read all the same.

## 9. The bearing and the arrow

The bearing shown is **magnetic**: the figure a hand compass shows. For the arrow to be right, hold the phone **flat**, like a compass.

**North lock.** A long press on the map's compass locks the map with north up the screen, in portrait and in landscape: the compass is always on the screen, and a ring on it shows the lock; two fingers no longer turn the map. Another long press unlocks. A short press still turns the map back to north. The same switch is *North lock* in the menu, under *All actions*. It is kept after a restart. On iPhone, with VoiceOver, the compass has the action *North lock*, and the menu line works without touch.

The **back bearing** (*Back*, under the position) is the bearing from me plus or minus half a turn: the way back along the same line.

The **slope** is that of the ground under the crosshair, in degrees and percent, with the way it faces (N, NE… the way water would run, from true north). It needs the region's relief ("—" without it) and is read over 40 m: a short bank or a cliff is smoothed out.

OSTIE does not compute routes: the arrow shows the straight line, the way is yours to choose.

## Sun and moon

**Settings** → **Position, sun and moon** → **Sun and moon** puts them at the top right of the map (under the position in portrait), all off at first: **Sunrise** (↑), **Sunset** (↓), **End of daylight** (*Dusk*, the sun 6° under the horizon), **Light for hunting** and **Moon** (how much of it is lit). Touch a pill for today and tomorrow, with the moon's phase, rise and set; touch the sheet to close it.

**Light for hunting** is sunrise less a margin and sunset plus the same margin (±1 h; change it on the line under *Moon* to what your rules say, 0 to 2 h). **It is a time computed from the sun, not a permission**: the rules of the place, the season and the game are yours to check. A rule counted at another place (in France, the département's main town) can differ by a few minutes.

The times are **about**: computed without network for your position (for the crosshair until the phone has one), at the phone's clock and time zone. Hills and trees hide the sun earlier. Where the sun does not rise or set, the pill says so (*polar day*, *polar night*).

## 10. With a gamepad

Everything can be done without touching the screen, except typing text.

| Button | Action |
| --- | --- |
| Volume + | Short: drop a point. Long: open the action wheel. In the wheel: the action before |
| Volume − | Short: map, photos or map lines on top, in turn. Long: the Map panel. In the wheel: the next action |
| A | My position; in a panel: confirm |
| B | Go there / Stop navigating; in a panel: close |
| X | Search |
| Y | The Map panel |
| START | Menu (every action is in it) |
| SELECT | Position formats |
| Arrows | Move in a panel; in the menu, left and right change group; in the wheel, the action on that side |
| OK (centre of the arrows) | Open the action wheel; in the wheel: do the action chosen |

## 11. It does not work

| Problem | What to do |
| --- | --- |
| No blue dot | You may be indoors: go out, wait 30 seconds. Check that the phone's location is switched on. |
| The map is blurry when I zoom in | You are outside the downloaded region: only the world map is left, with little detail. |
| "No connection" in Maps | Downloading a region needs a network, once. Everything else works without. |
| The search does not find my address | Not every house number is in the data, especially in France. Search for the street alone. |
| No altitude and no shaded relief | The relief is a file downloaded with the region. Download your region again (**Maps**), or press **Y · Get what is missing** if the map's line says the relief is missing. |
| No contour lines | They show from zoom 11, only for the regions that have them (Luxembourg and the French regions built from BD TOPO), and come with a region downloaded since December 2026. Download your region again (**Maps**). |
| "This map file is damaged or incomplete: it was not installed" | The file was checked before being installed and does not hold together: a copy that stopped halfway, or a damaged file. Nothing was installed. Copy the file again from where it came from. |
| "Map … left out: OSTIE stopped while drawing it" | OSTIE closed while drawing that map, so at the next start it no longer draws it. Its file is kept. In **Maps** its line says *(left out)*: **Delete** removes it, **Show first** tries it again (if OSTIE closes again, the next start leaves it out again). |
| The arrow jumps around | Keep the phone away from metal and magnets (magnetic case, car) and hold it flat. |

## Android and iPhone

Both phones have the same screens and words. What differs today:

| | Android | iPhone |
| --- | --- | --- |
| Over lock screen, Volume keys, gamepad and direction pad | yes | no |
| Next layer on top (map, photos, map lines) | short Volume − | **Menu** → **All actions** → **Next view** |
| Screen: switches off normally, or stays on | no | yes |
| Track recorded with the phone locked | not yet | yes |
| A text shared to OSTIE from a messaging app | yes | no: copy it, then *Paste a text* |
| A cut from a map source when you leave OSTIE | goes on | waits, and goes on when OSTIE is back on screen |
| Magnetic bearings | at once | once the compass has given the declination here; until then the distance alone |
