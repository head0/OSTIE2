# Map catalogue (`catalogue.json`), version 1

The list of ready-made maps the app offers (D-23). Published with the map files by the [OSTIE maps](https://github.com/head0/OSTIE-Maps) repository; the app reads it from an address that is a setting, with this default (D-24):

```
https://github.com/head0/OSTIE-Maps/releases/latest/download/catalogue.json
```

A fork can publish its own catalogue in the same format and point its app to it.

## Content

```json
{
  "format": "ostie-map-catalogue",
  "version": "1",
  "build": "20261103",
  "attribution": "© OpenStreetMap contributors, ODbL",
  "regions": [
    {
      "id": "luxembourg",
      "name": "Luxembourg",
      "file": "luxembourg.pmtiles",
      "url": "https://github.com/head0/OSTIE-Maps/releases/download/maps-20261103-0317/luxembourg.pmtiles",
      "bytes": 126000000,
      "sha256": "…",
      "bbox": [5.60, 49.38, 6.60, 50.25],
      "maxzoom": 15,
      "group": ["benelux"]
    }
  ],
  "world": { "id": "world", "name": "World", "file": "world.pmtiles", "url": "…", "bytes": 15000000, "sha256": "…", "bbox": [-180, -85, 180, 85], "maxzoom": 5 }
}
```

| Key | Content |
| --- | --- |
| `format`, `version` | Always `ostie-map-catalogue` and `1` for this version. |
| `build` | Date (`YYYYMMDD`) of the OpenStreetMap data the maps were made from. |
| `attribution` | Credit to show with the maps. |
| `regions` | The maps offered. `id` is stable across builds; `name` is shown to the user. |
| `url` | Where to download the file: points to one release, so the catalogue and its files always match. |
| `bytes` | File size. Before downloading, the app shows the size of the map and of every file downloaded with it (`names`, `relief`, `contours`) added up. |
| `sha256` | Checksum of the file. The app checks it after downloading and keeps the file only if it matches. |
| `bbox` | Area covered: min longitude, min latitude, max longitude, max latitude (WGS84). |
| `maxzoom` | Most detailed zoom level in the file (15 ≈ 1:20,000). |
| `names` | Optional, for a region: its names file for the offline search (F-21), with `file`, `url`, `bytes`, `sha256` as above. Format: [`names-file.md`](names-file.md). Downloaded with the map. |
| `relief` | Optional, for a region: its elevation file (D-19), with `file`, `url`, `bytes`, `sha256` as above. Format: [`relief-file.md`](relief-file.md). Downloaded with the map. |
| `contours` | Optional, for a region: its contour lines file (D-31), with `file`, `url`, `bytes`, `sha256` as above. Format: [`contours-file.md`](contours-file.md). Downloaded with the map. |
| `attribution` (in a region) | Optional: the credit to show with that map when it is not made from OpenStreetMap (for example `© IGN, BD TOPO® 2026-09-15, Licence Ouverte 2.0`). Without it, the catalogue's `attribution` applies. Added 08/12/2026; older readers ignore it. |
| `group` (in a region) | Optional: where the region sits in the app's list of regions (D-82), as the ids of its groups from the top: `["france"]`, `["benelux"]`, `["benelux", "belgium"]`. The app shows the groups first, a press opens the next level; it names in French and English the ids it knows (`france`, `benelux`, `belgium`, `netherlands`, `luxembourg`, `germany`, `switzerland`, `italy`, `spain`) and shows any other id as written. A region without it (or with a blank id) shows on the first level. Added 11/12/2026 (block C5a); older readers ignore it and show a flat list. |
| `world` | The light world map, same keys. The app ships its own copy; this one is for updating it. |

Every map file is a PMTiles version 3 file. What a base map holds, whatever its source: [`map-tiles.md`](map-tiles.md).

## Rules

- Readers ignore keys they do not know; any other change makes a new version number.
- A map already downloaded is never removed or changed by a new catalogue: updating is the user's choice.
