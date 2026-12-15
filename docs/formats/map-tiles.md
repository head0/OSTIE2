# Map tiles (the base map), version 1

What a base map file must hold so that the app's one style (`app/src/main/assets/map/style.json`) draws it, whatever the data it was made from (D-30, [ADR 0001](../adr/0001-map-build-pipeline.md)). OpenStreetMap maps cut from a Protomaps build already have this shape; any other source (IGN BD TOPO first) is converted into it by a mapping file in the [OSTIE maps](https://github.com/head0/ostie-maps) repository (`sources/`).

- **Container:** one PMTiles version 3 file of vector tiles (Mapbox Vector Tile), zoom 0 to 15 at most (D-18); the app over-zooms beyond.
- **Schema:** the [Protomaps basemap](https://docs.protomaps.com/basemaps/layers) layers, version 4, **restricted to what the style reads**. A file may hold more (a Protomaps extract also has `pois`, house numbers, many more `kind` values): the style ignores it, and a new source does not have to provide it.
- **Machine-readable list:** [`map-tiles.json`](map-tiles.json), written by `check_schema.py --print-schema` in the maps repository from `style.json` itself. The maps repository keeps a copy (`schema.json`) with a copy of the style; its checks fail when the two differ, so a style that starts reading a new layer or value cannot go unnoticed by the mapping files.

## Layers and attributes

| Tile layer | Geometry | Attributes read | Drawn as (style layers) |
| --- | --- | --- | --- |
| `earth` | areas | none | Land (`earth`). Every zoom needs at least this. |
| `landcover` | areas | `kind` = `forest` | Light green wood (`forest`). In Protomaps files it only exists up to zoom 7. |
| `landuse` | areas | `kind` = `wood`, `forest`, `park`, `nature_reserve` | Light green wood, same colour (`landuse`). |
| `water` | areas and lines | `name` (optional) | Blue lakes and wide rivers with a darker blue outline (`water`), streams and river axes (`waterways`); names in blue italics, of areas from zoom 10 (`water-names`), of lines from zoom 12 (`waterway-names`). |
| `buildings` | areas | none | Buildings from zoom 14 (`buildings`): light grey at zoom 14, black while small on screen (zoom 15), then medium grey (`#7A7A7A`) with a darker thin outline from zoom 16, so that neither a town seen from afar nor a village seen close is a black block. |
| `roads` | lines | `kind`, `kind_detail`, `name` (optional), `service` (optional), `is_tunnel` (optional) | See below. Names from zoom 15 (`road-names`). |
| `boundaries` | lines (areas are drawn by their outline) | none | Administrative limits: one thin pale line (`boundaries`). BD TOPO draws each commune limit twice (once for each side), so the line must stay discreet and solid. |
| `places` | points | `kind` = `locality`, `region`, `country`; `name`; `population_rank` (optional, 0 when absent) | Place names: `locality` at every zoom, black with a white halo, bigger and first when `population_rank` is higher (2 = 11 px, 6 = 16 px, 12 = 28 px; the app has no bold font, so size and halo do the work); `region` from zoom 5 to 8; `country` up to zoom 7. |

### Roads

| `kind` | `kind_detail` | Drawn as |
| --- | --- | --- |
| `highway` | `motorway_link` | Slip road, the motorway's colours at the width of a yellow road (`highway-links`, `highway-links-casing`; U4: as wide as the motorway they hid the junctions). |
| `highway` | anything else | Motorway, pale red with a thin grey edge, a little wider than an orange road (`highways`, `highways-casing`). |
| `major_road` | `secondary`, `secondary_link`, `tertiary`, `tertiary_link` | Pale yellow road with a thin grey edge (`roads-yellow`, `roads-yellow-casing`). |
| `major_road` | anything else (`trunk`, `primary`…) | Pale orange road with a thin grey edge (`roads-orange`, `roads-orange-casing`). |
| `minor_road`, `other` | any | White street with a thin grey edge (`roads-minor`, `roads-minor-casing`). |
| `path` | any (tracks, footpaths, steps) | Black dashes (`paths`) over a pale halo (`paths-halo`), drawn above every road: the paths are the main thing on this map. One pattern for every path: the tile files do not say a track from a footpath (backlog). |
| `rail` | any, without `service` | Dark dashed line, heavier than a path (`rail`): the main lines, and the tracks of a station when the source does not mark them. |
| `rail` | any, with `service` (`yard`, `siding`, `spur`, `crossover`) | From zoom 14 only, a thin pale solid line (`rail-service`): a yard no longer turns into a black mass at a middle zoom (U4). `service` is optional: OpenStreetMap maps cut from a Protomaps build have it; the BD TOPO mapping does not write it yet, so in those maps every track is drawn as a main line. |

A feature with another `kind`, or in another layer, is not drawn.

`is_tunnel` (Boolean, optional, D-104): `true` on a road, rail or path that runs in a tunnel. A road in a tunnel keeps its colour and width but has a dashed edge (`…-tunnel-casing`, one per road layer above) and a paler fill; a rail or a path in a tunnel is paler. Absent or `false` means open air, drawn exactly as before: the maps built before this key, and the sources that do not write it, look the same. OpenStreetMap maps cut from a Protomaps build have it; the BD TOPO mapping is to write it too. The tunnel style layers are empty in a map without tunnels.

## Names

`name` is the name as written on the spot (D-25). The style reads no translated name.

## How a file is checked

`check_schema.py MAP.pmtiles` (maps repository) decodes every tile, applies the style's own filters and counts what each style layer would draw. A style layer that finds nothing fails the check unless it is explicitly allowed to be empty for that area and source. Known and accepted today:

| Style layer | Empty in | Why |
| --- | --- | --- |
| `water-names` | Protomaps files | Protomaps 4 puts the names of lakes on separate points, not on the areas: this style layer never finds anything in an OpenStreetMap map. To fix in the style, not in the data. |
| `places-region` | Protomaps files | No `kind` = `region` in `places` in the tiles checked (Schengen area, build of 08/12/2026). |
| `places-country` | BD TOPO files | BD TOPO describes France only and has no country object. |

## Rules

- Readers ignore layers and attributes they do not know.
- Adding a layer, an attribute or a value the style reads changes `map-tiles.json` and therefore every mapping file: it is a new version of this page.
