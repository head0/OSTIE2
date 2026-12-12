# Contours file (`<region>.contours.pmtiles`), versions 1 and 2

The contour lines of one region (D-19, D-31): lines of equal altitude, drawn over the map and its hillshade. Published next to each region map by the [OSTIE maps](https://github.com/head0/ostie-maps) repository (`contours.py`) for the regions built from a named elevation source, listed in the map catalogue (`contours` key), downloaded with the map. A region without this file simply shows no contour lines.

## Content

A [PMTiles version 3](https://github.com/protomaps/PMTiles/blob/main/spec/v3/spec.md) file of vector tiles:

| What | Value |
| --- | --- |
| Tiles | [Mapbox Vector Tiles](https://github.com/mapbox/vector-tile-spec), gzip (tile type 1, tile compression 2), Web Mercator. |
| Layer | One, named `contours`. Lines only. |
| `ele` | Altitude of the line in metres above sea level: a whole number. Version 1: always a multiple of 10. Version 2: a multiple of 5; the lines that are not multiples of 10 are only in the tiles of zoom 14. |
| `index` | `true` for an index line, one line in five: exactly when `ele` is a multiple of 50. Otherwise `false`. |
| Zooms | 11 to 14. Beyond 14 the map over-zooms the tiles of zoom 14. |
| Zooms 11 and 12 | Only the index lines (every 50 m). |
| Zoom 13 | Every line of 10 m. |
| Zoom 14 | Version 1: every line of 10 m. Version 2: a line every 5 m. |
| Metadata | `format` = `ostie-contours`, `version` = `1` and `interval` = `10`, or `version` = `2` and `interval` = `5`, `attribution` (credit of the elevation source), `name`, `vector_layers`. |

Any tool that reads PMTiles and vector tiles reads this file; MapLibre uses it directly as a `vector` source.

## Versions

- **Version 1:** a line every 10 m at zooms 13 and 14. Regions built from Copernicus, whose 30 m grid does not hold finer lines.
- **Version 2 (D-49):** the same, plus a line every 5 m in the tiles of zoom 14, for the regions built from the Luxembourg LiDAR or IGN RGE ALTI. Zooms 11 to 13 are the same as in version 1. The 5 m lines are ordinary lines (`index` false), so a reader written for version 1 draws a version 2 file without change. First published on 08/12/2026: Luxembourg, 25.5 MB (17.2 MB in version 1).

## Why these zooms

At zoom 12 a pixel of the screen is about 20 m of ground: on a slope of one in three, lines every 10 m would be less than two pixels apart and merge into a brown smear, so only the 50 m lines are kept there. Between 20 m and 50 m, 50 m was picked because the index lines must stay the same lines at every zoom (a 20 m step has no line at 50 or 150 m). From zoom 13 (about 10 m per pixel) the 10 m lines can be told apart: this is where a 1:25,000 map starts.

## How the lines are made

From the region's elevation grid (5 m per pixel from the Luxembourg LiDAR or IGN RGE ALTI, 15 m from Copernicus), with GDAL and tippecanoe:

1. The grid is blurred a little (Gaussian, 15 m wide) so that a line does not follow every pixel.
2. `gdal_contour` draws a line every 10 m, and a line every 5 m for the zoom-14 tiles of a version 2 file.
3. Closed lines shorter than 60 m are dropped (a bump or a hole a few metres wide), and points less than 1.5 m off the line are removed.
4. tippecanoe cuts the lines into tiles. Nothing is dropped to fit a size limit.

A line is a smoothed reading of the ground: it can be a few metres away from where a surveyor would draw it, and a summit a little narrower than the blur can lose its last line. The altitude of a place is read in the relief file, not here.

## Drawing

The layers that draw this file are in `app/src/main/assets/map/contours-layers.json`: thin bistre (brown) lines from zoom 13, thicker dark-brown index lines from zoom 11, and the altitude written in brown along the index lines from zoom 13. They read a source named `contours` and go just above the hillshade, under the water, the roads and the names. They are kept out of `style.json` because the app copies every layer of that file onto each map file it has; the style code (`core/src/commonMain/kotlin/ostie/core/map/MapStyle.kt`, since block iP2) adds the `contours` source and these layers only when the region map on the phone has a contours file. The app stores it next to the map as `<map>.contours` and shows it by default, with no switch: contours are the base of a topographic map (Hugo, 08/12/2026).

## Rules

- Readers ignore attributes, layers and metadata keys they do not know; any other change makes a new version number.
- Altitudes are those of the elevation source (national height systems, within half a metre of each other in our regions).
- Data: see the `attribution` in the file. Luxembourg: LiDAR terrain model of the Administration du cadastre et de la topographie (CC0). France: IGN RGE ALTI (Licence Ouverte Etalab 2.0). Elsewhere, and across a border where the finer source stops: Copernicus DEM GLO-30, which follows the top of forests and buildings, not the ground.
